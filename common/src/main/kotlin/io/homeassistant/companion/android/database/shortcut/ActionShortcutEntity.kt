package io.homeassistant.companion.android.database.shortcut

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A Home Assistant action stored against a launcher shortcut.
 *
 * The shortcut `Intent` carries only [shortcutId]; the action itself is resolved from this table at
 * dispatch time. Keeping the payload out of the intent prevents another application from invoking
 * an arbitrary action through the exported dispatch activity.
 */
@Entity(tableName = "action_shortcuts")
data class ActionShortcutEntity(
    @PrimaryKey
    @ColumnInfo(name = "shortcut_id")
    val shortcutId: String,
    @ColumnInfo(name = "server_id")
    val serverId: Int,
    @ColumnInfo(name = "domain")
    val domain: String,
    @ColumnInfo(name = "action")
    val action: String,
    /** Action data as a JSON object, decoded with `MapAnySerializer` when the action is called. */
    @ColumnInfo(name = "action_data")
    val actionData: String,
    @ColumnInfo(name = "label")
    val label: String,
    /** Material Design Icons name, for example `mdi:lightbulb`, or `null` for the launcher icon. */
    @ColumnInfo(name = "icon_name")
    val iconName: String? = null,
    /**
     * Whether the user asked for device authentication before this action runs.
     *
     * Stored as the user's own choice and never derived, so changing the policy later cannot leave
     * existing shortcuts on a stale rule.
     */
    @ColumnInfo(name = "require_authentication", defaultValue = "0")
    val requireAuthentication: Boolean = false,
)
