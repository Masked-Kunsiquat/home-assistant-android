package io.homeassistant.companion.android.shortcuts.action

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.compose.composable.ButtonSize
import io.homeassistant.companion.android.common.compose.composable.HAAccentButton
import io.homeassistant.companion.android.common.compose.composable.HACheckbox
import io.homeassistant.companion.android.common.compose.composable.HADropdownItem
import io.homeassistant.companion.android.common.compose.composable.HADropdownMenu
import io.homeassistant.companion.android.common.compose.composable.HAFilledButton
import io.homeassistant.companion.android.common.compose.composable.HAInputChip
import io.homeassistant.companion.android.common.compose.composable.HATextField
import io.homeassistant.companion.android.common.compose.composable.HATopBar
import io.homeassistant.companion.android.common.compose.theme.HADimens
import io.homeassistant.companion.android.common.compose.theme.HATextStyle
import io.homeassistant.companion.android.common.compose.theme.HAThemeForPreview
import io.homeassistant.companion.android.common.data.integration.display.EntityDisplay
import io.homeassistant.companion.android.common.data.integration.display.EntityDisplayState
import io.homeassistant.companion.android.common.util.mdiName
import io.homeassistant.companion.android.util.compose.HomeAssistantAppTheme
import io.homeassistant.companion.android.util.compose.entity.EntityPicker
import io.homeassistant.companion.android.util.icondialog.IconDialog

private val MaxFormWidth = 600.dp

@Composable
internal fun ActionShortcutScreen(viewModel: ActionShortcutConfigureViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(Unit) {
        viewModel.errors.collect { resId ->
            snackbarHostState.showSnackbar(resources.getString(resId))
        }
    }

    ActionShortcutScreenContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onClose = viewModel::onCloseRequested,
        onDiscardConfirm = viewModel::onDiscardConfirmed,
        onDiscardCancel = viewModel::onDiscardCancelled,
        onServerSelected = viewModel::onServerSelected,
        onDomainSelected = viewModel::onDomainSelected,
        onActionSelected = viewModel::onActionSelected,
        onEntityAdded = viewModel::onEntityAdded,
        onEntityRemoved = viewModel::onEntityRemoved,
        onIconSelected = viewModel::onIconSelected,
        onLabelChanged = viewModel::onLabelChanged,
        onAdditionalDataChanged = viewModel::onAdditionalDataChanged,
        onRequireAuthenticationChanged = viewModel::onRequireAuthenticationChanged,
        onCreateClick = viewModel::onSaveClicked,
    )
}

/** Stateless configuration screen for an action shortcut. */
@Composable
internal fun ActionShortcutScreenContent(
    state: ActionShortcutConfigureState,
    snackbarHostState: SnackbarHostState,
    onClose: () -> Unit,
    onDiscardConfirm: () -> Unit,
    onDiscardCancel: () -> Unit,
    onServerSelected: (Int) -> Unit,
    onDomainSelected: (String) -> Unit,
    onActionSelected: (String) -> Unit,
    onEntityAdded: (String?) -> Unit,
    onEntityRemoved: (String) -> Unit,
    onIconSelected: (String?) -> Unit,
    onLabelChanged: (String) -> Unit,
    onAdditionalDataChanged: (String) -> Unit,
    onRequireAuthenticationChanged: (Boolean) -> Unit,
    onCreateClick: () -> Unit,
) {
    if (state.showDiscardConfirmation) {
        ActionShortcutConfirmDialog(
            message = stringResource(commonR.string.action_shortcut_discard_confirm),
            confirmLabel = stringResource(commonR.string.action_shortcut_discard),
            onConfirm = onDiscardConfirm,
            onDismiss = onDiscardCancel,
        )
    }

    Scaffold(
        topBar = {
            HATopBar(
                title = { Text(stringResource(commonR.string.action_shortcut_title)) },
                onCloseClick = onClose,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(HADimens.SPACE4)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(HADimens.SPACE4),
        ) {
            ServerSelector(
                items = state.serversDropdownItems,
                selectedServerId = state.selectedServerId,
                showServerSelector = state.showServerSelector,
                onServerSelected = onServerSelected,
            )
            ActionSelector(
                catalogState = state.actionCatalogState,
                selectedDomain = state.selectedDomain,
                selectedAction = state.selectedAction,
                onDomainSelected = onDomainSelected,
                onActionSelected = onActionSelected,
            )
            EntityTargets(
                displayState = state.entityDisplayState,
                selectedEntityIds = state.selectedEntityIds,
                onEntityAdded = onEntityAdded,
                onEntityRemoved = onEntityRemoved,
            )
            IconSelector(
                selectedIconName = state.selectedIconName,
                onIconSelected = onIconSelected,
            )
            HATextField(
                value = state.label,
                onValueChange = onLabelChanged,
                label = { Text(stringResource(commonR.string.action_shortcut_label)) },
                modifier = Modifier.formControlWidth(),
            )
            AdditionalDataField(
                additionalData = state.additionalData,
                errorRes = state.additionalDataError,
                onAdditionalDataChanged = onAdditionalDataChanged,
            )
            AuthenticationOption(
                requireAuthentication = state.requireAuthentication,
                onRequireAuthenticationChanged = onRequireAuthenticationChanged,
            )
            HAAccentButton(
                text = stringResource(state.saveButtonLabel),
                onClick = onCreateClick,
                modifier = Modifier.formControlWidth(),
                enabled = state.isSaveEnabled,
            )
        }
    }
}

@Composable
private fun ServerSelector(
    items: List<HADropdownItem<Int>>,
    selectedServerId: Int,
    showServerSelector: Boolean,
    onServerSelected: (Int) -> Unit,
) {
    if (!showServerSelector) return

    HADropdownMenu(
        items = items,
        selectedKey = selectedServerId,
        onItemSelected = onServerSelected,
        label = stringResource(commonR.string.server_select),
        placeholder = stringResource(commonR.string.server_select),
        modifier = Modifier.formControlWidth(),
    )
}

/** Integration and action pickers, disabled until the server has returned its catalog. */
@Composable
private fun ActionSelector(
    catalogState: ActionCatalogState,
    selectedDomain: String?,
    selectedAction: String?,
    onDomainSelected: (String) -> Unit,
    onActionSelected: (String) -> Unit,
) {
    val loaded = catalogState as? ActionCatalogState.Loaded

    // Both pickers are wrapped: a composable emitting several things at its top level leaves the
    // caller unable to place them, which Compose lint rejects.
    Column(verticalArrangement = Arrangement.spacedBy(HADimens.SPACE4)) {
        HADropdownMenu(
            items = loaded?.domainItems.orEmpty(),
            selectedKey = selectedDomain,
            onItemSelected = onDomainSelected,
            label = stringResource(commonR.string.action_shortcut_domain),
            placeholder = stringResource(commonR.string.action_shortcut_domain),
            enabled = loaded != null,
            modifier = Modifier.formControlWidth(),
        )
        HADropdownMenu(
            items = loaded?.actionItems.orEmpty(),
            selectedKey = selectedAction,
            onItemSelected = onActionSelected,
            label = stringResource(commonR.string.action_shortcut_action),
            placeholder = stringResource(commonR.string.action_shortcut_action),
            enabled = selectedDomain != null,
            modifier = Modifier.formControlWidth(),
        )
    }
}

/**
 * Targets of the action, as a chip per chosen entity above the picker.
 *
 * The picker is always given an empty selection so its add button stays available, which is what
 * lets several entities be chosen one after another.
 */
@Composable
private fun EntityTargets(
    displayState: EntityDisplayState<EntityDisplay>,
    selectedEntityIds: List<String>,
    onEntityAdded: (String?) -> Unit,
    onEntityRemoved: (String) -> Unit,
) {
    Column(
        modifier = Modifier.formControlWidth(),
        verticalArrangement = Arrangement.spacedBy(HADimens.SPACE2),
    ) {
        if (selectedEntityIds.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(HADimens.SPACE2),
                verticalArrangement = Arrangement.spacedBy(HADimens.SPACE2),
            ) {
                selectedEntityIds.forEach { entityId ->
                    HAInputChip(
                        text = entityId,
                        onClick = { onEntityRemoved(entityId) },
                        selected = true,
                        trailingIcon = Icons.Default.Close,
                        trailingIconContentDescription = stringResource(commonR.string.action_shortcut_remove_target),
                    )
                }
            }
        }
        EntityPicker(
            displayState = displayState,
            selectedEntityId = null,
            onSelectionChanged = onEntityAdded,
            addButtonText = stringResource(commonR.string.action_shortcut_add_target),
        )
    }
}

/**
 * Picks the icon the launcher shows, falling back to the app icon when none is chosen.
 */
@Composable
private fun IconSelector(selectedIconName: String?, onIconSelected: (String?) -> Unit) {
    var showIconDialog by remember { mutableStateOf(false) }

    if (showIconDialog) {
        // TODO Migrate IconDialog to Material 3 https://github.com/home-assistant/android/issues/7156
        HomeAssistantAppTheme {
            IconDialog(
                onSelect = { icon ->
                    onIconSelected(icon.mdiName)
                    showIconDialog = false
                },
                onDismissRequest = { showIconDialog = false },
            )
        }
    }

    Row(
        modifier = Modifier.formControlWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HADimens.SPACE2),
    ) {
        HAFilledButton(
            text = stringResource(commonR.string.action_shortcut_icon),
            onClick = { showIconDialog = true },
            size = ButtonSize.SMALL,
        )
        if (selectedIconName != null) {
            HAInputChip(
                text = selectedIconName,
                onClick = { onIconSelected(null) },
                selected = true,
                trailingIcon = Icons.Default.Close,
                trailingIconContentDescription = stringResource(commonR.string.action_shortcut_icon_clear),
            )
        }
    }
}

@Composable
private fun AdditionalDataField(additionalData: String, errorRes: Int?, onAdditionalDataChanged: (String) -> Unit) {
    HATextField(
        value = additionalData,
        onValueChange = onAdditionalDataChanged,
        label = { Text(stringResource(commonR.string.action_shortcut_data)) },
        isError = errorRes != null,
        supportingText = errorRes?.let { { Text(stringResource(it)) } },
        modifier = Modifier.formControlWidth(),
    )
}

/**
 * Authentication opt-in, with the consequence of leaving it off stated next to it so the choice is
 * informed rather than incidental.
 */
@Composable
private fun AuthenticationOption(requireAuthentication: Boolean, onRequireAuthenticationChanged: (Boolean) -> Unit) {
    Column(
        modifier = Modifier.formControlWidth(),
        verticalArrangement = Arrangement.spacedBy(HADimens.SPACE1),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = requireAuthentication,
                    onValueChange = onRequireAuthenticationChanged,
                    role = Role.Checkbox,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HADimens.SPACE2),
        ) {
            HACheckbox(checked = requireAuthentication, onCheckedChange = onRequireAuthenticationChanged)
            Text(
                text = stringResource(commonR.string.action_shortcut_require_authentication),
                style = HATextStyle.Body,
            )
        }
        Text(
            text = if (requireAuthentication) {
                stringResource(commonR.string.action_shortcut_require_authentication_summary)
            } else {
                stringResource(commonR.string.action_shortcut_unauthenticated_warning)
            },
            style = HATextStyle.BodyMedium,
        )
    }
}

private fun Modifier.formControlWidth(): Modifier = this
    .widthIn(max = MaxFormWidth)
    .fillMaxWidth()

@Preview
@Composable
private fun ActionShortcutScreenLoadingPreview() {
    HAThemeForPreview {
        ActionShortcutScreenContent(
            state = ActionShortcutConfigureState(),
            snackbarHostState = SnackbarHostState(),
            onClose = {},
            onDiscardConfirm = {},
            onDiscardCancel = {},
            onServerSelected = {},
            onDomainSelected = {},
            onActionSelected = {},
            onEntityAdded = {},
            onEntityRemoved = {},
            onIconSelected = {},
            onLabelChanged = {},
            onAdditionalDataChanged = {},
            onRequireAuthenticationChanged = {},
            onCreateClick = {},
        )
    }
}

@Preview
@Composable
private fun ActionShortcutScreenConfiguredPreview() {
    HAThemeForPreview {
        ActionShortcutScreenContent(
            state = ActionShortcutConfigureState(
                actionCatalogState = ActionCatalogState.Loaded(
                    domainItems = listOf(HADropdownItem("light", "light")),
                    actionItems = listOf(HADropdownItem("turn_off", "turn_off")),
                ),
                selectedDomain = "light",
                selectedAction = "turn_off",
                entityDisplayState = EntityDisplayState.Loaded(emptyList<EntityDisplay>()),
                selectedEntityIds = listOf("light.ceiling", "light.nightstand"),
                label = "Kitchen off",
                requireAuthentication = true,
            ),
            snackbarHostState = SnackbarHostState(),
            onClose = {},
            onDiscardConfirm = {},
            onDiscardCancel = {},
            onServerSelected = {},
            onDomainSelected = {},
            onActionSelected = {},
            onEntityAdded = {},
            onEntityRemoved = {},
            onIconSelected = {},
            onLabelChanged = {},
            onAdditionalDataChanged = {},
            onRequireAuthenticationChanged = {},
            onCreateClick = {},
        )
    }
}
