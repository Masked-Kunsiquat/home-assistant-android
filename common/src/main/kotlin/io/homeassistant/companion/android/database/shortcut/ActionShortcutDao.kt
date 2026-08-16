package io.homeassistant.companion.android.database.shortcut

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ActionShortcutDao {
    /** Returns the action stored for [shortcutId], or `null` when no shortcut carries that id. */
    @Query("SELECT * FROM action_shortcuts WHERE shortcut_id = :shortcutId")
    suspend fun get(shortcutId: String): ActionShortcutEntity?

    /** Stores [entity], replacing any action already held under the same shortcut id. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ActionShortcutEntity)

    /** Removes the action stored for [shortcutId]; does nothing when the id is unknown. */
    @Query("DELETE FROM action_shortcuts WHERE shortcut_id = :shortcutId")
    suspend fun delete(shortcutId: String)

    /** Emits every stored action, re-emitting whenever the table changes. */
    @Query("SELECT * FROM action_shortcuts ORDER BY label COLLATE NOCASE, shortcut_id")
    fun getAllFlow(): Flow<List<ActionShortcutEntity>>
}
