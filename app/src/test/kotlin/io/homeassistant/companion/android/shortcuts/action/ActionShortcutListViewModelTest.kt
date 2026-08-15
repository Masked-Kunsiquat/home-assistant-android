package io.homeassistant.companion.android.shortcuts.action

import io.homeassistant.companion.android.database.shortcut.ActionShortcutEntity
import io.homeassistant.companion.android.testing.unit.MainDispatcherJUnit5Extension
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

private const val SHORTCUT_ID = "ha_action_1"
private const val MAX_SHORTCUTS = 15

@ExtendWith(MainDispatcherJUnit5Extension::class)
class ActionShortcutListViewModelTest {

    private val actionShortcutManager = mockk<ActionShortcutManager>(relaxed = true) {
        every { maxShortcutCount() } returns MAX_SHORTCUTS
    }
    private val actionShortcutRepository = mockk<ActionShortcutRepository>()

    private fun shortcut(shortcutId: String = SHORTCUT_ID, label: String = "Ceiling off") = ActionShortcutEntity(
        shortcutId = shortcutId,
        serverId = 0,
        domain = "light",
        action = "turn_off",
        actionData = """{"entity_id":"light.ceiling"}""",
        label = label,
    )

    private fun runListTest(
        stored: List<ActionShortcutEntity> = listOf(shortcut()),
        body: suspend TestScope.(ActionShortcutListViewModel) -> Unit,
    ) = runTest {
        every { actionShortcutRepository.getAllFlow() } returns flowOf(stored)
        body(ActionShortcutListViewModel(actionShortcutManager, actionShortcutRepository))
        advanceUntilIdle()
    }

    @Test
    fun `Given stored shortcuts when the screen opens then they are listed with their action`() = runListTest { viewModel ->
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf("light.turn_off"), state.shortcuts.map { it.action })
        assertEquals(MAX_SHORTCUTS, state.maxShortcuts)
    }

    @Test
    fun `Given no stored shortcuts when the screen opens then it reports being empty`() = runListTest(stored = emptyList()) { viewModel ->
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isEmpty)
    }

    @Test
    fun `Given a delete was requested when it is not confirmed then nothing is removed`() = runListTest { viewModel ->
        advanceUntilIdle()

        viewModel.onDeleteRequested(SHORTCUT_ID)

        assertEquals("Ceiling off", viewModel.state.value.pendingDelete?.label)
        coVerify(exactly = 0) { actionShortcutManager.delete(any()) }
    }

    @Test
    fun `Given a delete was requested when it is cancelled then nothing is removed`() = runListTest { viewModel ->
        advanceUntilIdle()
        viewModel.onDeleteRequested(SHORTCUT_ID)

        viewModel.onDeleteCancelled()

        assertNull(viewModel.state.value.pendingDelete)
        coVerify(exactly = 0) { actionShortcutManager.delete(any()) }
    }

    @Test
    fun `Given a delete was requested when it is confirmed then the shortcut is removed`() = runListTest { viewModel ->
        advanceUntilIdle()
        viewModel.onDeleteRequested(SHORTCUT_ID)

        viewModel.onDeleteConfirmed()
        advanceUntilIdle()

        assertNull(viewModel.state.value.pendingDelete)
        coVerify { actionShortcutManager.delete(SHORTCUT_ID) }
    }

    @Test
    fun `Given nothing was requested when confirming then nothing is removed`() = runListTest { viewModel ->
        advanceUntilIdle()

        viewModel.onDeleteConfirmed()
        advanceUntilIdle()

        coVerify(exactly = 0) { actionShortcutManager.delete(any()) }
    }
}
