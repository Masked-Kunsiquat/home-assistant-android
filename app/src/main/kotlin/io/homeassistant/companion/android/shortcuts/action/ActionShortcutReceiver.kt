package io.homeassistant.companion.android.shortcuts.action

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import dagger.hilt.android.AndroidEntryPoint
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.util.launchAsync
import io.homeassistant.companion.android.database.shortcut.ActionShortcutEntity
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import timber.log.Timber

private const val ACTION_RUN_SHORTCUT = "io.homeassistant.companion.android.RUN_ACTION_SHORTCUT"
private const val ACTION_RUN_AUTHENTICATED_SHORTCUT =
    "io.homeassistant.companion.android.RUN_AUTHENTICATED_ACTION_SHORTCUT"

/**
 * Runs an action shortcut off the launcher's activity lifecycle.
 *
 * [ActionShortcutDispatchActivity] finishes as soon as it has broadcast, so the call cannot run
 * there: its scope would be cancelled immediately. `launchAsync` keeps the process alive through
 * `goAsync` until the call completes, subject to its 30 second budget.
 */
@AndroidEntryPoint
class ActionShortcutReceiver : BroadcastReceiver() {

    @Inject
    internal lateinit var actionShortcutRepository: ActionShortcutRepository

    @Inject
    internal lateinit var callActionShortcut: CallActionShortcutUseCase

    private val receiverScope = CoroutineScope(Dispatchers.Default + Job())

    override fun onReceive(context: Context, intent: Intent) {
        val shortcutId = intent.getStringExtra(EXTRA_SHORTCUT_ID)
        if (shortcutId == null) {
            Timber.w("Received an action shortcut broadcast without a shortcut id")
            return
        }

        when (intent.action) {
            ACTION_RUN_SHORTCUT -> launchAsync(receiverScope) { runOrAuthenticate(context, shortcutId) }
            // Already authenticated, so the stored choice is not consulted again.
            ACTION_RUN_AUTHENTICATED_SHORTCUT -> launchAsync(receiverScope) { run(context, shortcutId) }
            else -> Timber.w("Ignoring unknown action shortcut broadcast ${intent.action}")
        }
    }

    private suspend fun runOrAuthenticate(context: Context, shortcutId: String) {
        val shortcut = actionShortcutRepository.get(shortcutId)
        if (shortcut == null) {
            Timber.w("No action stored for shortcut $shortcutId, nothing to authenticate or run")
            return
        }

        if (requiresAuthentication(shortcut)) {
            withContext(Dispatchers.Main) {
                context.startActivity(ActionShortcutAuthActivity.newInstance(context, shortcutId))
            }
        } else {
            run(context, shortcutId)
        }
    }

    /**
     * Whether [shortcut] must be authenticated before it runs.
     *
     * The only place the stored choice is read on the dispatch path. A policy such as always
     * requiring it for some integrations belongs here and nowhere else.
     */
    private fun requiresAuthentication(shortcut: ActionShortcutEntity): Boolean = shortcut.requireAuthentication

    private suspend fun run(context: Context, shortcutId: String) {
        try {
            callActionShortcut(shortcutId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Could not run action shortcut $shortcutId")
            withContext(Dispatchers.Main) {
                // A headless dispatch has no Snackbar host, so a toast is the only feedback here.
                Toast.makeText(context, commonR.string.action_failure, Toast.LENGTH_LONG).show()
            }
        }
    }

    companion object {
        /** Intent that, when broadcast, runs the action bound to [shortcutId]. */
        internal fun runIntent(context: Context, shortcutId: String): Intent =
            Intent(context, ActionShortcutReceiver::class.java).apply {
                action = ACTION_RUN_SHORTCUT
                putExtra(EXTRA_SHORTCUT_ID, shortcutId)
            }

        /** Intent that runs [shortcutId] once the user has authenticated. */
        internal fun runAuthenticatedIntent(context: Context, shortcutId: String): Intent =
            Intent(context, ActionShortcutReceiver::class.java).apply {
                action = ACTION_RUN_AUTHENTICATED_SHORTCUT
                putExtra(EXTRA_SHORTCUT_ID, shortcutId)
            }
    }
}
