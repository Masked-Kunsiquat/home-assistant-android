package io.homeassistant.companion.android.shortcuts.action

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.compose.composable.HADropdownItem
import io.homeassistant.companion.android.common.compose.theme.HAThemeForPreview
import io.homeassistant.companion.android.common.data.integration.display.EntityDisplay
import io.homeassistant.companion.android.common.data.integration.display.EntityDisplayState
import io.homeassistant.companion.android.util.compose.HAPreviews

class ActionShortcutScreenScreenshotTest {

    @PreviewTest
    @HAPreviews
    @Composable
    fun `Configuration is loading`() {
        HAThemeForPreview {
            ActionShortcutScreenContent(state = ActionShortcutConfigureState())
        }
    }

    @PreviewTest
    @HAPreviews
    @Composable
    fun `Configuration with an action chosen`() {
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
                    selectedIconName = "mdi:lightbulb",
                    label = "Lights off",
                    requireAuthentication = true,
                ),
            )
        }
    }

    @PreviewTest
    @HAPreviews
    @Composable
    fun `Configuration with unreadable data`() {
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
                    label = "Lights off",
                    additionalData = "not json",
                    additionalDataError = commonR.string.action_shortcut_data_invalid,
                ),
            )
        }
    }
}

/** Renders the screen with every interaction ignored, which is all a rendered image needs. */
@Composable
private fun ActionShortcutScreenContent(state: ActionShortcutConfigureState) {
    ActionShortcutScreenContent(
        state = state,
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
