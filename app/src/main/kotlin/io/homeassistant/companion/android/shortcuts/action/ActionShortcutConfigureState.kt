package io.homeassistant.companion.android.shortcuts.action

import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.compose.composable.HADropdownItem
import io.homeassistant.companion.android.common.data.integration.display.EntityDisplay
import io.homeassistant.companion.android.common.data.integration.display.EntityDisplayState
import io.homeassistant.companion.android.common.data.servers.ServerManager

/** The actions a server offers, as display-ready dropdown items. */
@Stable
internal sealed interface ActionCatalogState {
    /** The catalog is being retrieved. */
    data object Loading : ActionCatalogState

    /** The catalog could not be retrieved, for example because the server is unreachable. */
    data object Error : ActionCatalogState

    /**
     * The catalog is available. [actionItems] holds the actions of the currently selected
     * integration only, so the UI never filters the full catalog itself.
     */
    data class Loaded(val domainItems: List<HADropdownItem<String>>, val actionItems: List<HADropdownItem<String>>) :
        ActionCatalogState
}

@Stable
internal data class ActionShortcutConfigureState(
    val selectedServerId: Int = ServerManager.SERVER_ID_ACTIVE,
    val serversDropdownItems: List<HADropdownItem<Int>> = emptyList(),
    val actionCatalogState: ActionCatalogState = ActionCatalogState.Loading,
    val selectedDomain: String? = null,
    val selectedAction: String? = null,
    val entityDisplayState: EntityDisplayState<EntityDisplay> = EntityDisplayState.Loading,
    val selectedEntityIds: List<String> = emptyList(),
    val label: String = "",
    /** Material Design Icons name, for example `mdi:lightbulb`, or null for the app icon. */
    val selectedIconName: String? = null,
    val additionalData: String = "",
    /**
     * Set when [additionalData] is not a JSON object. Computed when the text changes rather than
     * on read, so Compose never parses JSON during recomposition.
     */
    @StringRes val additionalDataError: Int? = null,
    val requireAuthentication: Boolean = false,
    /** True when an existing shortcut is being changed rather than a new one created. */
    val isEditing: Boolean = false,
    /** Set when leaving was requested with changes that have not been saved. */
    val showDiscardConfirmation: Boolean = false,
) {
    val showServerSelector = serversDropdownItems.size > 1 ||
        serversDropdownItems.none { it.key == selectedServerId }

    @StringRes
    val saveButtonLabel = if (isEditing) {
        commonR.string.action_shortcut_save
    } else {
        commonR.string.action_shortcut_create
    }

    val isSaveEnabled = selectedDomain != null &&
        selectedAction != null &&
        label.isNotBlank() &&
        additionalDataError == null

    /** Resets the selections that only make sense for the previously selected server. */
    fun changeServer(serverId: Int) = copy(
        selectedServerId = serverId,
        actionCatalogState = ActionCatalogState.Loading,
        selectedDomain = null,
        selectedAction = null,
        entityDisplayState = EntityDisplayState.Loading,
        selectedEntityIds = emptyList(),
    )
}
