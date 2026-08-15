package io.homeassistant.companion.android.shortcuts.action

import io.homeassistant.companion.android.common.util.MapAnySerializer
import io.homeassistant.companion.android.common.util.kotlinJsonMapper
import timber.log.Timber

/**
 * Decodes action data held as a JSON object, or `null` when [this] is not one. A blank string
 * decodes to no data.
 *
 * Used both to validate what the user types and to read back what was stored, so the two agree on
 * what counts as acceptable.
 */
internal fun String.decodeActionDataOrNull(): Map<String, Any?>? {
    if (isBlank()) return emptyMap()
    return try {
        kotlinJsonMapper.decodeFromString(MapAnySerializer, this)
    } catch (e: IllegalArgumentException) {
        // MapAnySerializer rejects valid JSON that is not an object with a plain
        // IllegalArgumentException, and SerializationException extends it, so this covers
        // malformed input as well.
        Timber.w(e, "Action data is not a JSON object")
        null
    }
}

/** Encodes action data for storage. */
internal fun Map<String, Any?>.encodeActionData(): String = kotlinJsonMapper.encodeToString(MapAnySerializer, this)

internal const val ENTITY_ID_KEY = "entity_id"

/** Stored action data split back into the parts the configuration screen edits separately. */
internal data class ActionDataParts(val entityIds: List<String>, val additionalData: String)

/**
 * Splits stored action data into its targets and whatever else it carries, so an existing shortcut
 * can be reopened with its entities shown as targets rather than as raw JSON.
 *
 * Data that cannot be read is handed back untouched for the user to fix rather than discarded.
 */
internal fun String.splitActionData(): ActionDataParts {
    val data = decodeActionDataOrNull() ?: return ActionDataParts(emptyList(), this)
    val target = data[ENTITY_ID_KEY]
    val entityIds = when {
        target is String && target.isNotBlank() -> listOf(target)
        target is List<*> && target.isNotEmpty() && target.all { it is String } -> target.filterIsInstance<String>()
        else -> emptyList()
    }
    // Only take entity_id out of the additional data when every target was understood. Anything
    // else stays visible for the user to correct rather than disappearing on the next save.
    val remaining = if (target == null || entityIds.isNotEmpty()) data - ENTITY_ID_KEY else data
    return ActionDataParts(
        entityIds = entityIds,
        additionalData = if (remaining.isEmpty()) "" else remaining.encodeActionData(),
    )
}
