package io.homeassistant.companion.android.shortcuts.action

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.mikepenz.iconics.typeface.IIcon
import com.mikepenz.iconics.typeface.library.community.material.CommunityMaterial
import dagger.hilt.android.qualifiers.ApplicationContext
import io.homeassistant.companion.android.R
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.util.getIconByMdiName
import io.homeassistant.companion.android.database.shortcut.ActionShortcutEntity
import io.homeassistant.companion.android.util.icondialog.toAdaptiveIcon
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps stored action shortcuts and the launcher's view of them in step.
 *
 * Shortcuts are published as dynamic shortcuts because that is what makes them visible to routine
 * apps such as Samsung Modes and Routines; a shortcut that is only pinned is not offered there.
 */
@Singleton
internal class ActionShortcutManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val actionShortcutRepository: ActionShortcutRepository,
) {

    /**
     * Builds the launcher entry for [shortcut].
     *
     * The intent carries only the shortcut id, so the exported dispatch activity is never told
     * which action to run.
     */
    fun buildShortcutInfo(shortcut: ActionShortcutEntity): ShortcutInfoCompat {
        val intent = Intent(context, ActionShortcutDispatchActivity::class.java).apply {
            // Exported targets are matched strictly, so the action has to be set explicitly.
            action = Intent.ACTION_VIEW
            // Start in its own task, otherwise the shortcut brings the app's existing task forward
            // and leaves the frontend on screen instead of running without any UI.
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
            putExtra(EXTRA_SHORTCUT_ID, shortcut.shortcutId)
        }
        return ShortcutInfoCompat.Builder(context, shortcut.shortcutId)
            .setShortLabel(shortcut.label)
            .setLongLabel(shortcut.label)
            .setIcon(shortcut.icon()?.toAdaptiveIcon(context) ?: defaultIcon())
            .setIntent(intent)
            .build()
    }

    /**
     * Stores [shortcut] and publishes it, replacing any earlier version of the same shortcut.
     *
     * Storing happens first so the action is resolvable as soon as the launcher can run it.
     * The platform drops the least recently used dynamic shortcut once the limit is reached.
     */
    suspend fun save(shortcut: ActionShortcutEntity): ShortcutInfoCompat {
        actionShortcutRepository.save(shortcut)
        val shortcutInfo = buildShortcutInfo(shortcut)
        ShortcutManagerCompat.pushDynamicShortcut(context, shortcutInfo)
        return shortcutInfo
    }

    /** Resolves the stored icon name, or `null` when none was chosen or it is no longer known. */
    private fun ActionShortcutEntity.icon(): IIcon? = iconName?.let { CommunityMaterial.getIconByMdiName(it) }

    private fun defaultIcon(): IconCompat = IconCompat.createWithResource(context, R.mipmap.ic_launcher)

    /**
     * How many shortcuts the launcher will publish for this app.
     *
     * Beyond this the platform keeps dropping the least recently used one, so the surplus quietly
     * stops appearing in routine apps.
     */
    fun maxShortcutCount(): Int = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context)

    /**
     * Forgets [shortcutId] everywhere it is known.
     *
     * A copy the user pinned cannot be removed by the app, so it is disabled instead and explains
     * itself when tapped rather than silently doing nothing.
     */
    suspend fun delete(shortcutId: String) {
        actionShortcutRepository.delete(shortcutId)
        val ids = listOf(shortcutId)
        ShortcutManagerCompat.removeDynamicShortcuts(context, ids)
        ShortcutManagerCompat.disableShortcuts(
            context,
            ids,
            context.getString(commonR.string.action_shortcut_deleted),
        )
    }
}
