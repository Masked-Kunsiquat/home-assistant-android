package io.homeassistant.companion.android.shortcuts.action

import io.homeassistant.companion.android.database.shortcut.ActionShortcutDao
import io.homeassistant.companion.android.database.shortcut.ActionShortcutEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Single source of truth for the Home Assistant actions bound to launcher shortcuts.
 *
 * The dispatch path resolves an incoming shortcut id through [get]; the configuration screen uses
 * [save] and [delete]. Storage lives behind this class so it can change without touching callers.
 */
@Singleton
internal class ActionShortcutRepository @Inject constructor(private val actionShortcutDao: ActionShortcutDao) {

    /** Returns the action bound to [shortcutId], or `null` when the id is unknown. */
    suspend fun get(shortcutId: String): ActionShortcutEntity? = actionShortcutDao.get(shortcutId)

    /** Stores [shortcut], replacing any action already bound to the same shortcut id. */
    suspend fun save(shortcut: ActionShortcutEntity) = actionShortcutDao.upsert(shortcut)

    /** Removes the action bound to [shortcutId]; does nothing when the id is unknown. */
    suspend fun delete(shortcutId: String) = actionShortcutDao.delete(shortcutId)

    /** Emits every stored action, re-emitting whenever they change. */
    fun getAllFlow(): Flow<List<ActionShortcutEntity>> = actionShortcutDao.getAllFlow()
}
