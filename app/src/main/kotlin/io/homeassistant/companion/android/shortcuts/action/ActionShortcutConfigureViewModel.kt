package io.homeassistant.companion.android.shortcuts.action

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.compose.composable.HADropdownItem
import io.homeassistant.companion.android.common.data.integration.Action
import io.homeassistant.companion.android.common.data.integration.display.EntitiesForDisplayManager
import io.homeassistant.companion.android.common.data.servers.ServerManager
import io.homeassistant.companion.android.database.shortcut.ActionShortcutEntity
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/** The parts of the form a user can change, compared to decide whether anything would be lost. */
private data class FormSnapshot(
    val serverId: Int = ServerManager.SERVER_ID_ACTIVE,
    val domain: String? = null,
    val action: String? = null,
    val entityIds: List<String> = emptyList(),
    val label: String = "",
    val iconName: String? = null,
    val additionalData: String = "",
    val requireAuthentication: Boolean = false,
) {
    constructor(state: ActionShortcutConfigureState) : this(
        serverId = state.selectedServerId,
        domain = state.selectedDomain,
        action = state.selectedAction,
        entityIds = state.selectedEntityIds,
        label = state.label,
        iconName = state.selectedIconName,
        additionalData = state.additionalData,
        requireAuthentication = state.requireAuthentication,
    )
}

/** Prefix identifying shortcuts created by this feature, so other shortcut types can be told apart. */
internal const val ACTION_SHORTCUT_ID_PREFIX = "ha_action_"

@HiltViewModel
internal class ActionShortcutConfigureViewModel @Inject constructor(
    private val serverManager: ServerManager,
    private val entitiesForDisplayManager: EntitiesForDisplayManager,
    private val actionShortcutRepository: ActionShortcutRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** Set when an existing shortcut is being changed, so saving keeps its id. */
    private val editedShortcutId: String? = savedStateHandle[EXTRA_SHORTCUT_ID]

    private val _state = MutableStateFlow(ActionShortcutConfigureState())
    val state: StateFlow<ActionShortcutConfigureState> = _state.asStateFlow()

    private val _errors = MutableSharedFlow<Int>(replay = 1)

    /** Errors to surface to the user, as string resources. */
    val errors: SharedFlow<Int> = _errors.asSharedFlow()

    private val _savedShortcut = MutableSharedFlow<ActionShortcutEntity>()

    /** Emits once the user has configured a shortcut, for the caller to publish. */
    val savedShortcut: SharedFlow<ActionShortcutEntity> = _savedShortcut.asSharedFlow()

    private val _closeScreen = MutableSharedFlow<Unit>()

    /** Emits when the screen should close, once any unsaved changes have been dealt with. */
    val closeScreen: SharedFlow<Unit> = _closeScreen.asSharedFlow()

    /** The form as it was last saved or loaded, to tell real edits from an untouched screen. */
    private var savedForm = FormSnapshot()

    /** Every action the selected server offers, keyed by integration. Kept out of the state. */
    private var actionsByDomain: Map<String, List<String>> = emptyMap()

    private var loadActionsJob: Job? = null
    private var loadEntitiesJob: Job? = null

    init {
        viewModelScope.launch {
            serverManager.serversFlow.collect { servers ->
                _state.update { current ->
                    current.copy(
                        serversDropdownItems = servers.map { HADropdownItem(key = it.id, label = it.friendlyName) },
                    )
                }
            }
        }
        viewModelScope.launch {
            restoreEditedShortcut()
            resolveActiveServer()
            loadServer(_state.value.selectedServerId)
        }
    }

    /** Fills the form from the shortcut being changed, if there is one. */
    private suspend fun restoreEditedShortcut() {
        val existing = editedShortcutId?.let { actionShortcutRepository.get(it) } ?: return
        val (entityIds, additionalData) = existing.actionData.splitActionData()
        _state.update { current ->
            current.copy(
                selectedServerId = existing.serverId,
                selectedDomain = existing.domain,
                selectedAction = existing.action,
                selectedEntityIds = entityIds,
                label = existing.label,
                selectedIconName = existing.iconName,
                additionalData = additionalData,
                requireAuthentication = existing.requireAuthentication,
                isEditing = true,
            )
        }
        savedForm = FormSnapshot(_state.value)
    }

    /**
     * Asks to leave the screen, confirming first when there is something to lose.
     */
    fun onCloseRequested() {
        if (FormSnapshot(_state.value) == savedForm) {
            viewModelScope.launch { _closeScreen.emit(Unit) }
        } else {
            _state.update { it.copy(showDiscardConfirmation = true) }
        }
    }

    fun onDiscardConfirmed() {
        _state.update { it.copy(showDiscardConfirmation = false) }
        viewModelScope.launch { _closeScreen.emit(Unit) }
    }

    fun onDiscardCancelled() {
        _state.update { it.copy(showDiscardConfirmation = false) }
    }

    /**
     * Replaces the "active server" placeholder with the id of the server it currently resolves to.
     *
     * A shortcut has to remember the server it was built against; storing the placeholder would
     * make it follow whichever server happens to be active when it runs.
     */
    private suspend fun resolveActiveServer() {
        if (_state.value.selectedServerId != ServerManager.SERVER_ID_ACTIVE) return
        val activeServerId = serverManager.getServer()?.id ?: return
        _state.update { it.copy(selectedServerId = activeServerId) }
    }

    fun onServerSelected(serverId: Int) {
        if (serverId == _state.value.selectedServerId) return
        _state.update { it.changeServer(serverId) }
        loadServer(serverId)
    }

    fun onDomainSelected(domain: String) {
        if (domain == _state.value.selectedDomain) return
        _state.update { current ->
            current.copy(
                selectedDomain = domain,
                selectedAction = null,
                actionCatalogState = current.actionCatalogState.withActionsFor(domain),
            )
        }
    }

    fun onActionSelected(action: String) {
        _state.update { it.copy(selectedAction = action) }
    }

    /** Adds [entityId] to the targets, ignoring a repeat of one already chosen. */
    fun onEntityAdded(entityId: String?) {
        if (entityId.isNullOrBlank()) return
        _state.update { current ->
            if (entityId in current.selectedEntityIds) {
                current
            } else {
                current.copy(selectedEntityIds = current.selectedEntityIds + entityId)
            }
        }
    }

    fun onEntityRemoved(entityId: String) {
        _state.update { it.copy(selectedEntityIds = it.selectedEntityIds - entityId) }
    }

    /**
     * Sets the icon shown in the launcher.
     *
     * Takes the Material Design Icons name rather than an icon object, so the view model stays free
     * of drawable types.
     */
    fun onIconSelected(iconName: String?) {
        _state.update { it.copy(selectedIconName = iconName) }
    }

    fun onLabelChanged(label: String) {
        _state.update { it.copy(label = label) }
    }

    fun onAdditionalDataChanged(additionalData: String) {
        _state.update {
            it.copy(
                additionalData = additionalData,
                additionalDataError = commonR.string.action_shortcut_data_invalid
                    .takeIf { _ -> additionalData.decodeActionDataOrNull() == null },
            )
        }
    }

    fun onRequireAuthenticationChanged(requireAuthentication: Boolean) {
        _state.update { it.copy(requireAuthentication = requireAuthentication) }
    }

    /**
     * Builds the shortcut from the current selections and emits it on [savedShortcut].
     *
     * Does nothing when the selections are incomplete; the caller is expected to keep the action
     * disabled until [ActionShortcutConfigureState.isSaveEnabled] is true.
     */
    fun onSaveClicked() {
        val current = _state.value
        val domain = current.selectedDomain
        val action = current.selectedAction
        if (!current.isSaveEnabled || domain == null || action == null) return

        viewModelScope.launch {
            _savedShortcut.emit(
                ActionShortcutEntity(
                    shortcutId = editedShortcutId ?: "$ACTION_SHORTCUT_ID_PREFIX${UUID.randomUUID()}",
                    serverId = current.selectedServerId,
                    domain = domain,
                    action = action,
                    actionData = buildActionData(current),
                    label = current.label,
                    iconName = current.selectedIconName,
                    requireAuthentication = current.requireAuthentication,
                ),
            )
        }
    }

    private fun loadServer(serverId: Int) {
        loadActions(serverId)
        loadEntities(serverId)
    }

    private fun loadActions(serverId: Int) {
        loadActionsJob?.cancel()
        loadActionsJob = viewModelScope.launch {
            val actions = try {
                serverManager.integrationRepository(serverId).getServices()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Unable to load actions for server $serverId")
                null
            }
            if (actions == null) {
                _errors.emit(commonR.string.action_shortcut_actions_unavailable)
                _state.update { it.copy(actionCatalogState = ActionCatalogState.Error) }
                return@launch
            }
            // Grouping the full catalog can be expensive on large instances, so it stays off Main.
            actionsByDomain = withContext(Dispatchers.Default) { actions.groupByDomain() }
            _state.update { current ->
                val loaded = ActionCatalogState.Loaded(
                    domainItems = actionsByDomain.keys.map { HADropdownItem(key = it, label = it) },
                    actionItems = emptyList(),
                )
                // An edited shortcut already has an integration, so offer its actions right away.
                current.copy(
                    actionCatalogState = current.selectedDomain?.let { loaded.withActionsFor(it) } ?: loaded,
                )
            }
        }
    }

    private fun loadEntities(serverId: Int) {
        loadEntitiesJob?.cancel()
        loadEntitiesJob = viewModelScope.launch {
            entitiesForDisplayManager.observe(serverId).collect { displayState ->
                _state.update { it.copy(entityDisplayState = displayState) }
            }
        }
    }

    private fun ActionCatalogState.withActionsFor(domain: String): ActionCatalogState = when (this) {
        is ActionCatalogState.Loaded -> copy(
            actionItems = actionsByDomain[domain].orEmpty().map { HADropdownItem(key = it, label = it) },
        )

        ActionCatalogState.Loading, ActionCatalogState.Error -> this
    }

    /**
     * Merges the chosen targets into the action data.
     *
     * A single target is sent as a plain entity id and several as a list, which is what Home
     * Assistant expects. With no target chosen, any `entity_id` written by hand is left as it is.
     */
    private fun buildActionData(state: ActionShortcutConfigureState): String {
        val additional = state.additionalData.decodeActionDataOrNull().orEmpty()
        val entityIds = state.selectedEntityIds
        val data = when (entityIds.size) {
            0 -> additional
            1 -> additional + (ENTITY_ID_KEY to entityIds.single())
            else -> additional + (ENTITY_ID_KEY to entityIds)
        }
        return data.encodeActionData()
    }
}

private fun List<Action>.groupByDomain(): Map<String, List<String>> = groupBy(Action::domain)
    .mapValues { (_, actions) -> actions.map(Action::action).sorted() }
    .toSortedMap()
