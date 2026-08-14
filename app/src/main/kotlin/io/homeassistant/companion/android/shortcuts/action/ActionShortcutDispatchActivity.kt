package io.homeassistant.companion.android.shortcuts.action

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import timber.log.Timber

/** Key holding the shortcut whose action should run. */
internal const val EXTRA_SHORTCUT_ID = "shortcut_id"

/**
 * Entry point for a launcher shortcut that runs a Home Assistant action.
 *
 * This activity is exported, so it must treat its intent as untrusted: it forwards the shortcut id
 * and nothing else. The action itself is resolved from local storage by [ActionShortcutReceiver],
 * which means another application can at most re-run a shortcut the user already created, never
 * describe an arbitrary action to run.
 *
 * It shows no UI and finishes immediately; the work continues in the receiver.
 */
class ActionShortcutDispatchActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val shortcutId = intent?.getStringExtra(EXTRA_SHORTCUT_ID)
        if (shortcutId != null) {
            sendBroadcast(ActionShortcutReceiver.runIntent(this, shortcutId))
        } else {
            Timber.w("Action shortcut launched without a shortcut id, ignoring")
        }
        finish()
    }
}
