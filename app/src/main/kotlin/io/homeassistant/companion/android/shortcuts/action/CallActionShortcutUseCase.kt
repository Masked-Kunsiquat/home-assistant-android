package io.homeassistant.companion.android.shortcuts.action

import io.homeassistant.companion.android.common.data.servers.ServerManager
import javax.inject.Inject
import timber.log.Timber

/**
 * Runs the Home Assistant action bound to a launcher shortcut.
 *
 * Does nothing when [shortcutId] is unknown, which happens when a shortcut outlives the
 * configuration that created it. Failures reaching the server are thrown for the caller to report.
 */
internal class CallActionShortcutUseCase @Inject constructor(
    private val actionShortcutRepository: ActionShortcutRepository,
    private val serverManager: ServerManager,
) {
    /** @return whether an action was found and called. */
    suspend operator fun invoke(shortcutId: String): Boolean {
        val shortcut = actionShortcutRepository.get(shortcutId)
        if (shortcut == null) {
            Timber.w("No action stored for shortcut $shortcutId, ignoring")
            return false
        }

        // Validated before it was stored, so this only fails if the row was written some other way.
        val actionData = shortcut.actionData.decodeActionDataOrNull()
        if (actionData == null) {
            Timber.e("Stored action data for shortcut $shortcutId is unreadable, not calling")
            return false
        }

        serverManager.integrationRepository(shortcut.serverId)
            .callAction(shortcut.domain, shortcut.action, actionData)
        return true
    }
}
