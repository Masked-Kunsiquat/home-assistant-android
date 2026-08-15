package io.homeassistant.companion.android.shortcuts.action

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.compose.composable.HAAccentButton
import io.homeassistant.companion.android.common.compose.composable.HALabel
import io.homeassistant.companion.android.common.compose.composable.HASettingsCard
import io.homeassistant.companion.android.common.compose.composable.LabelSize
import io.homeassistant.companion.android.common.compose.theme.HADimens
import io.homeassistant.companion.android.common.compose.theme.HATextStyle
import io.homeassistant.companion.android.common.compose.theme.HAThemeForPreview

private val MaxContentWidth = 600.dp

@Composable
internal fun ActionShortcutListScreen(
    viewModel: ActionShortcutListViewModel,
    onCreateClick: () -> Unit,
    onEditClick: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ActionShortcutListContent(
        state = state,
        onCreateClick = onCreateClick,
        onEditClick = onEditClick,
        onDeleteClick = viewModel::onDeleteRequested,
        onDeleteConfirm = viewModel::onDeleteConfirmed,
        onDeleteCancel = viewModel::onDeleteCancelled,
    )
}

/** Stateless list of the configured action shortcuts. */
@Composable
internal fun ActionShortcutListContent(
    state: ActionShortcutListState,
    onCreateClick: () -> Unit,
    onEditClick: (String) -> Unit,
    onDeleteClick: (String) -> Unit,
    onDeleteConfirm: () -> Unit,
    onDeleteCancel: () -> Unit,
) {
    state.pendingDelete?.let { pending ->
        ActionShortcutConfirmDialog(
            message = stringResource(commonR.string.action_shortcut_delete_confirm, pending.label),
            confirmLabel = stringResource(commonR.string.delete),
            onConfirm = onDeleteConfirm,
            onDismiss = onDeleteCancel,
        )
    }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(HADimens.SPACE4)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(HADimens.SPACE3),
    ) {
        if (state.isEmpty) {
            Text(
                text = stringResource(commonR.string.action_shortcuts_empty),
                style = HATextStyle.BodyMedium,
                modifier = Modifier.contentWidth(),
            )
        } else if (state.maxShortcuts > 0) {
            Text(
                text = stringResource(
                    commonR.string.action_shortcuts_used,
                    state.shortcuts.size,
                    state.maxShortcuts,
                ),
                style = HATextStyle.BodyMedium,
                modifier = Modifier.contentWidth(),
            )
        }

        state.shortcuts.forEach { shortcut ->
            ActionShortcutRow(
                shortcut = shortcut,
                onEditClick = { onEditClick(shortcut.shortcutId) },
                onDeleteClick = { onDeleteClick(shortcut.shortcutId) },
            )
        }

        if (state.isAtLimit) {
            Text(
                text = stringResource(commonR.string.action_shortcuts_limit_reached, state.maxShortcuts),
                style = HATextStyle.BodyMedium,
                modifier = Modifier.contentWidth(),
            )
        }

        HAAccentButton(
            text = stringResource(commonR.string.action_shortcut_create),
            onClick = onCreateClick,
            modifier = Modifier.contentWidth(),
            // At the limit the launcher drops the least recently used shortcut, which would take
            // an existing one away from routines without saying so.
            enabled = !state.isAtLimit,
        )
    }
}

@Composable
private fun ActionShortcutRow(shortcut: ActionShortcutListItem, onEditClick: () -> Unit, onDeleteClick: () -> Unit) {
    HASettingsCard(modifier = Modifier.contentWidth().clickable(role = Role.Button, onClick = onEditClick)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HADimens.SPACE2),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(HADimens.SPACE1),
            ) {
                Text(text = shortcut.label, style = HATextStyle.Body)
                Text(text = shortcut.action, style = HATextStyle.BodyMedium)
                if (shortcut.requiresAuthentication) {
                    HALabel(
                        text = stringResource(commonR.string.action_shortcut_requires_authentication),
                        size = LabelSize.SMALL,
                    )
                }
            }
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(commonR.string.action_shortcut_delete),
                )
            }
        }
    }
}

private fun Modifier.contentWidth(): Modifier = this
    .widthIn(max = MaxContentWidth)
    .fillMaxWidth()

@Preview
@Composable
private fun ActionShortcutListEmptyPreview() {
    HAThemeForPreview {
        ActionShortcutListContent(
            state = ActionShortcutListState(isLoading = false, maxShortcuts = 15),
            onCreateClick = {},
            onEditClick = {},
            onDeleteClick = {},
            onDeleteConfirm = {},
            onDeleteCancel = {},
        )
    }
}

@Preview
@Composable
private fun ActionShortcutListPreview() {
    HAThemeForPreview {
        ActionShortcutListContent(
            state = ActionShortcutListState(
                shortcuts = listOf(
                    ActionShortcutListItem("1", "Ceiling off", "light.turn_off", requiresAuthentication = false),
                    ActionShortcutListItem("2", "Unlock door", "lock.unlock", requiresAuthentication = true),
                ),
                maxShortcuts = 15,
                isLoading = false,
            ),
            onCreateClick = {},
            onEditClick = {},
            onDeleteClick = {},
            onDeleteConfirm = {},
            onDeleteCancel = {},
        )
    }
}
