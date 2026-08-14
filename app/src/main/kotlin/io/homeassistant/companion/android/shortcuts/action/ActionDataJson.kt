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
