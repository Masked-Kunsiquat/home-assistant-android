package io.homeassistant.companion.android.shortcuts.action

import app.cash.turbine.test
import io.homeassistant.companion.android.database.shortcut.ActionShortcutDao
import io.homeassistant.companion.android.database.shortcut.ActionShortcutEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val SHORTCUT_ID = "ha_action_1"
private const val OTHER_SHORTCUT_ID = "ha_action_2"

/** In-memory [ActionShortcutDao] so the repository is exercised against real behavior, not a mock. */
private class FakeActionShortcutDao : ActionShortcutDao {
    private val stored = MutableStateFlow<Map<String, ActionShortcutEntity>>(emptyMap())

    override suspend fun get(shortcutId: String): ActionShortcutEntity? = stored.value[shortcutId]

    override suspend fun upsert(entity: ActionShortcutEntity) {
        stored.value = stored.value + (entity.shortcutId to entity)
    }

    override suspend fun delete(shortcutId: String) {
        stored.value = stored.value - shortcutId
    }

    override fun getAllFlow(): Flow<List<ActionShortcutEntity>> = stored.map { it.values.toList() }
}

class ActionShortcutRepositoryTest {

    private val repository = ActionShortcutRepository(FakeActionShortcutDao())

    private fun shortcut(
        shortcutId: String = SHORTCUT_ID,
        action: String = "turn_off",
        requireAuthentication: Boolean = false,
    ) = ActionShortcutEntity(
        shortcutId = shortcutId,
        serverId = 0,
        domain = "light",
        action = action,
        actionData = """{"entity_id":"light.kitchen"}""",
        label = "Kitchen off",
        requireAuthentication = requireAuthentication,
    )

    @Test
    fun `Given no stored shortcut when getting it then returns null`() = runTest {
        assertNull(repository.get(SHORTCUT_ID))
    }

    @Test
    fun `Given a saved shortcut when getting it then returns the stored action`() = runTest {
        repository.save(shortcut())

        val stored = repository.get(SHORTCUT_ID)

        assertEquals("light", stored?.domain)
        assertEquals("turn_off", stored?.action)
        assertEquals("""{"entity_id":"light.kitchen"}""", stored?.actionData)
    }

    @Test
    fun `Given a shortcut id already used when saving again then the action is replaced`() = runTest {
        repository.save(shortcut(action = "turn_off"))
        repository.save(shortcut(action = "turn_on"))

        assertEquals("turn_on", repository.get(SHORTCUT_ID)?.action)
    }

    @Test
    fun `Given a saved shortcut when deleting it then it is no longer stored`() = runTest {
        repository.save(shortcut())

        repository.delete(SHORTCUT_ID)

        assertNull(repository.get(SHORTCUT_ID))
    }

    @Test
    fun `Given an unknown shortcut id when deleting it then stored shortcuts are untouched`() = runTest {
        repository.save(shortcut())

        repository.delete(OTHER_SHORTCUT_ID)

        assertEquals(SHORTCUT_ID, repository.get(SHORTCUT_ID)?.shortcutId)
    }

    @Test
    fun `Given authentication is requested when saving then the choice is stored as given`() = runTest {
        repository.save(shortcut(requireAuthentication = true))
        repository.save(shortcut(shortcutId = OTHER_SHORTCUT_ID))

        assertTrue(repository.get(SHORTCUT_ID)?.requireAuthentication == true)
        assertFalse(repository.get(OTHER_SHORTCUT_ID)?.requireAuthentication == true)
    }

    @Test
    fun `Given shortcuts are observed when they change then the flow emits the current set`() = runTest {
        repository.getAllFlow().test {
            assertEquals(emptyList<ActionShortcutEntity>(), awaitItem())

            repository.save(shortcut())
            assertEquals(listOf(SHORTCUT_ID), awaitItem().map { it.shortcutId })

            repository.delete(SHORTCUT_ID)
            assertEquals(emptyList<ActionShortcutEntity>(), awaitItem())

            cancelAndConsumeRemainingEvents()
        }
    }
}
