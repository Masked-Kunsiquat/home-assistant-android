package io.homeassistant.companion.android.shortcuts.action

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import io.homeassistant.companion.android.authenticator.Authenticator
import io.homeassistant.companion.android.authenticator.Authenticator.Companion.AuthenticationResult
import io.homeassistant.companion.android.common.R as commonR
import timber.log.Timber

/**
 * Asks for the device unlock before an action shortcut runs.
 *
 * Only reached for shortcuts the user marked as requiring authentication. Because a prompt needs a
 * visible activity, such a shortcut cannot run without interaction — which is why automation
 * routines cannot trigger one, and why the configuration screen says so.
 */
class ActionShortcutAuthActivity : AppCompatActivity() {

    private var authenticating = false

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // The prompt can only be raised once the window has focus, and the flag stops it being
        // raised again every time focus returns.
        if (hasFocus && !isFinishing && !authenticating) {
            Authenticator(this, ::onAuthenticationResult)
                .authenticate(getString(commonR.string.biometric_set_title))
            authenticating = true
        }
    }

    private fun onAuthenticationResult(result: AuthenticationResult) {
        when (result) {
            AuthenticationResult.SUCCESS -> {
                val shortcutId = intent?.getStringExtra(EXTRA_SHORTCUT_ID)
                if (shortcutId != null) {
                    sendBroadcast(ActionShortcutReceiver.runAuthenticatedIntent(this, shortcutId))
                } else {
                    Timber.w("Authenticated an action shortcut without a shortcut id, ignoring")
                }
            }

            AuthenticationResult.CANCELED -> Timber.d("Action shortcut authentication canceled")

            AuthenticationResult.ERROR -> Toast.makeText(
                applicationContext,
                // Wording is not specific to widgets, so the existing string is reused rather than
                // adding a duplicate for translators to carry.
                commonR.string.widget_error_authenticating,
                Toast.LENGTH_LONG,
            ).show()
        }
        finishAffinity()
    }

    companion object {
        /** Intent that asks the user to authenticate before [shortcutId] runs. */
        internal fun newInstance(context: Context, shortcutId: String): Intent =
            Intent(context, ActionShortcutAuthActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
                putExtra(EXTRA_SHORTCUT_ID, shortcutId)
            }
    }
}
