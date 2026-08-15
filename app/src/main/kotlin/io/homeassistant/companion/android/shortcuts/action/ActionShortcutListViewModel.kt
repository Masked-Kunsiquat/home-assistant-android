package io.homeassistant.companion.android.shortcuts.action

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One configured action, with everything the row shows already resolved. */
@Stable
internal data class ActionShortcutListItem(
    val shortcutId: String,
    val label: String,
    /** The action in `domain.action` form, as it is written in Home Assistant. */
    val action: String,
    val requiresAuthentication: Boolean,
)

@Stable
internal data class ActionShortcutListState(
    val shortcuts: List<ActionShortcutListItem> = emptyList(),
    /** How many shortcuts the launcher will publish; the rest stop appearing in routine apps. */
    val maxShortcuts: Int = 0,
    val isLoading: Boolean = true,
    /** The shortcut awaiting delete confirmation, if the user asked to remove one. */
    val pendingDelete: ActionShortcutListItem? = null,
) {
    val isEmpty = !isLoading && shortcuts.isEmpty()

    val isAtLimit = maxShortcuts > 0 && shortcuts.size >= maxShortcuts
}

@HiltViewModel
internal class ActionShortcutListViewModel @Inject constructor(
    private val actionShortcutManager: ActionShortcutManager,
    actionShortcutRepository: ActionShortcutRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ActionShortcutListState())
    val state: StateFlow<ActionShortcutListState> = _state.asStateFlow()

    // The mapping below stays on the caller's dispatcher: the list is bounded by the platform
    // shortcut limit, so it is a handful of items rather than a server's full entity list.
    init {
        viewModelScope.launch {
            val maxShortcuts = actionShortcutManager.maxShortcutCount()
            actionShortcutRepository.getAllFlow()
                .map { shortcuts ->
                    shortcuts.map {
                        ActionShortcutListItem(
                            shortcutId = it.shortcutId,
                            label = it.label,
                            action = "${it.domain}.${it.action}",
                            requiresAuthentication = it.requireAuthentication,
                        )
                    }
                }
                .collect { items ->
                    _state.update {
                        it.copy(shortcuts = items, maxShortcuts = maxShortcuts, isLoading = false)
                    }
                }
        }
    }

    /** Asks to remove [shortcutId]; nothing is deleted until it is confirmed. */
    fun onDeleteRequested(shortcutId: String) {
        _state.update { current ->
            current.copy(pendingDelete = current.shortcuts.firstOrNull { it.shortcutId == shortcutId })
        }
    }

    fun onDeleteConfirmed() {
        val pending = _state.value.pendingDelete ?: return
        _state.update { it.copy(pendingDelete = null) }
        viewModelScope.launch { actionShortcutManager.delete(pending.shortcutId) }
    }

    fun onDeleteCancelled() {
        _state.update { it.copy(pendingDelete = null) }
    }
}
