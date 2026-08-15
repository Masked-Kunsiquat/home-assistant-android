package io.homeassistant.companion.android.shortcuts.action

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import dagger.hilt.android.AndroidEntryPoint
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.compose.theme.HATheme

/** Settings entry listing the configured action shortcuts. */
@AndroidEntryPoint
class ActionShortcutsSettingsFragment : Fragment() {

    private val viewModel: ActionShortcutListViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return ComposeView(requireContext()).apply {
            setContent {
                HATheme {
                    ActionShortcutListScreen(
                        viewModel = viewModel,
                        onCreateClick = { openConfiguration(shortcutId = null) },
                        onEditClick = { shortcutId -> openConfiguration(shortcutId) },
                    )
                }
            }
        }
    }

    /** Opens the configuration screen, for a new shortcut or to change [shortcutId]. */
    private fun openConfiguration(shortcutId: String?) {
        startActivity(
            Intent(requireContext(), ActionShortcutActivity::class.java).apply {
                shortcutId?.let { putExtra(EXTRA_SHORTCUT_ID, it) }
            },
        )
    }

    override fun onResume() {
        super.onResume()
        activity?.title = getString(commonR.string.action_shortcuts_title)
    }
}
