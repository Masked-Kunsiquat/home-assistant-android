package io.homeassistant.companion.android.shortcuts.action

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.homeassistant.companion.android.BaseActivity
import io.homeassistant.companion.android.R
import io.homeassistant.companion.android.common.compose.theme.HATheme
import io.homeassistant.companion.android.database.shortcut.ActionShortcutEntity
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * Configuration flow for a shortcut that runs a Home Assistant action.
 *
 * Reached through the launcher's shortcut picker (`ACTION_CREATE_SHORTCUT`) rather than from the
 * app's settings, which keeps it independent of the shortcuts settings screens.
 */
@AndroidEntryPoint
class ActionShortcutActivity : BaseActivity() {

    private val viewModel: ActionShortcutConfigureViewModel by viewModels()

    @Inject
    internal lateinit var actionShortcutRepository: ActionShortcutRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.savedShortcut.collect(::publishShortcut)
            }
        }

        setContent {
            HATheme {
                ActionShortcutScreen(viewModel = viewModel, onClose = ::finish)
            }
        }
    }

    /**
     * Stores the configured action and hands the shortcut back to the launcher.
     *
     * The action is stored before returning so it is already resolvable by the time the launcher
     * can run the shortcut.
     */
    private suspend fun publishShortcut(shortcut: ActionShortcutEntity) {
        actionShortcutRepository.save(shortcut)

        val intent = Intent(this, ActionShortcutDispatchActivity::class.java).apply {
            // Exported targets are matched strictly, so the action has to be set explicitly.
            action = Intent.ACTION_VIEW
            // Start in its own task, otherwise the shortcut brings the app's existing task forward
            // and leaves the frontend on screen instead of running without any UI.
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
            putExtra(EXTRA_SHORTCUT_ID, shortcut.shortcutId)
        }
        val shortcutInfo = ShortcutInfoCompat.Builder(this, shortcut.shortcutId)
            .setShortLabel(shortcut.label)
            .setLongLabel(shortcut.label)
            .setIcon(IconCompat.createWithResource(this, R.mipmap.ic_launcher))
            .setIntent(intent)
            .build()

        // Also published as a dynamic shortcut so it is reachable by long pressing the app icon,
        // and visible to anything that enumerates the app's shortcuts rather than the launcher's
        // pinned ones. The platform drops the least recently used one when the limit is reached.
        ShortcutManagerCompat.pushDynamicShortcut(this, shortcutInfo)

        setResult(Activity.RESULT_OK, ShortcutManagerCompat.createShortcutResultIntent(this, shortcutInfo))
        finish()
    }
}
