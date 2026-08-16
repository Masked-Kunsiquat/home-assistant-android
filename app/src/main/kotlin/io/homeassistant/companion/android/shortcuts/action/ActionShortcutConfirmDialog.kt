package io.homeassistant.companion.android.shortcuts.action

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.compose.composable.HAPlainButton
import io.homeassistant.companion.android.common.compose.theme.HATextStyle
import io.homeassistant.companion.android.common.compose.theme.HAThemeForPreview

/**
 * Confirmation for something that cannot be undone, such as deleting a shortcut or leaving the
 * configuration screen with unsaved changes.
 *
 * @param confirmLabel Label of the confirming action, which names what will happen rather than
 * saying "OK", so the choice is readable without the message.
 */
@Composable
internal fun ActionShortcutConfirmDialog(
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text = message, style = HATextStyle.Body) },
        confirmButton = { HAPlainButton(confirmLabel, onConfirm) },
        dismissButton = { HAPlainButton(stringResource(commonR.string.cancel), onDismiss) },
    )
}

@Preview
@Composable
private fun ActionShortcutConfirmDialogPreview() {
    HAThemeForPreview {
        ActionShortcutConfirmDialog(
            message = "Delete “Ceiling off”? Any copy on your home screen stops working.",
            confirmLabel = "Delete",
            onConfirm = {},
            onDismiss = {},
        )
    }
}
