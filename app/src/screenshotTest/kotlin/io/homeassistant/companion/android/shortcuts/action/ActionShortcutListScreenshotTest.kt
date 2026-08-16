package io.homeassistant.companion.android.shortcuts.action

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.homeassistant.companion.android.common.compose.theme.HAThemeForPreview
import io.homeassistant.companion.android.util.compose.HAPreviews

private const val MAX_SHORTCUTS = 15

class ActionShortcutListScreenshotTest {

    private fun shortcut(shortcutId: String, label: String, action: String, requiresAuthentication: Boolean = false) =
        ActionShortcutListItem(
            shortcutId = shortcutId,
            label = label,
            action = action,
            requiresAuthentication = requiresAuthentication,
        )

    @PreviewTest
    @HAPreviews
    @Composable
    fun `List is empty`() {
        HAThemeForPreview {
            ActionShortcutListContent(
                state = ActionShortcutListState(isLoading = false, maxShortcuts = MAX_SHORTCUTS),
            )
        }
    }

    @PreviewTest
    @HAPreviews
    @Composable
    fun `List with shortcuts`() {
        HAThemeForPreview {
            ActionShortcutListContent(
                state = ActionShortcutListState(
                    shortcuts = listOf(
                        shortcut("1", "Lights off", "light.turn_off"),
                        shortcut("2", "Unlock door", "lock.unlock", requiresAuthentication = true),
                        shortcut("3", "Bedtime", "script.turn_on"),
                    ),
                    maxShortcuts = MAX_SHORTCUTS,
                    isLoading = false,
                ),
            )
        }
    }

    @PreviewTest
    @HAPreviews
    @Composable
    fun `List at the limit`() {
        HAThemeForPreview {
            ActionShortcutListContent(
                state = ActionShortcutListState(
                    shortcuts = List(MAX_SHORTCUTS) { shortcut("$it", "Shortcut $it", "light.turn_off") },
                    maxShortcuts = MAX_SHORTCUTS,
                    isLoading = false,
                ),
            )
        }
    }
}

/** Renders the list with every interaction ignored, which is all a rendered image needs. */
@Composable
private fun ActionShortcutListContent(state: ActionShortcutListState) {
    ActionShortcutListContent(
        state = state,
        onCreateClick = {},
        onEditClick = {},
        onDeleteClick = {},
        onDeleteConfirm = {},
        onDeleteCancel = {},
    )
}
