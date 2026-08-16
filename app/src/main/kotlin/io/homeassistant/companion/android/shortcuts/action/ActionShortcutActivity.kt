package io.homeassistant.companion.android.shortcuts.action

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.homeassistant.companion.android.BaseActivity
import io.homeassistant.companion.android.common.compose.theme.HATheme
import io.homeassistant.companion.android.database.shortcut.ActionShortcutEntity
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * Configuration flow for a shortcut that runs a Home Assistant action.
 *
 * Opened either from the launcher's shortcut picker (`ACTION_CREATE_SHORTCUT`), or from the action
 * shortcut list in settings. Only the picker expects a shortcut back, so the result is set for that
 * case alone.
 */
@AndroidEntryPoint
class ActionShortcutActivity : BaseActivity() {

    private val viewModel: ActionShortcutConfigureViewModel by viewModels()

    @Inject
    internal lateinit var actionShortcutManager: ActionShortcutManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.savedShortcut.collect(::publishShortcut)
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.closeScreen.collect { finish() }
            }
        }

        // Back has to ask about unsaved changes too, not just the close button.
        onBackPressedDispatcher.addCallback(this) { viewModel.onCloseRequested() }

        setContent {
            HATheme {
                ActionShortcutScreen(viewModel = viewModel)
            }
        }
    }

    /**
     * Stores the configured action, publishes it, and hands it back when the launcher asked for a
     * shortcut. Opened from settings there is nothing to hand back, so it just closes.
     */
    private suspend fun publishShortcut(shortcut: ActionShortcutEntity) {
        val shortcutInfo = actionShortcutManager.save(shortcut)

        if (intent?.action == Intent.ACTION_CREATE_SHORTCUT) {
            setResult(Activity.RESULT_OK, ShortcutManagerCompat.createShortcutResultIntent(this, shortcutInfo))
        }
        finish()
    }
}
