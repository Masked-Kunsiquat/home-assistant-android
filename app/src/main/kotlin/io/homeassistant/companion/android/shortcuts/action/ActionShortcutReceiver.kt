package io.homeassistant.companion.android.shortcuts.action

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import dagger.hilt.android.AndroidEntryPoint
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.util.launchAsync
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import timber.log.Timber

private const val ACTION_RUN_SHORTCUT = "io.homeassistant.companion.android.RUN_ACTION_SHORTCUT"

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
    internal lateinit var callActionShortcut: CallActionShortcutUseCase

    private val receiverScope = CoroutineScope(Dispatchers.Default + Job())

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_RUN_SHORTCUT) return
        val shortcutId = intent.getStringExtra(EXTRA_SHORTCUT_ID)
        if (shortcutId == null) {
            Timber.w("Received an action shortcut broadcast without a shortcut id")
            return
        }

        launchAsync(receiverScope) {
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
    }

    companion object {
        /** Intent that, when broadcast, runs the action bound to [shortcutId]. */
        internal fun runIntent(context: Context, shortcutId: String): Intent =
            Intent(context, ActionShortcutReceiver::class.java).apply {
                action = ACTION_RUN_SHORTCUT
                putExtra(EXTRA_SHORTCUT_ID, shortcutId)
            }
    }
}
