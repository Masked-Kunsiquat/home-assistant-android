package io.homeassistant.companion.android.shortcuts.action

import io.homeassistant.companion.android.common.data.integration.IntegrationRepository
import io.homeassistant.companion.android.common.data.servers.ServerManager
import io.homeassistant.companion.android.database.shortcut.ActionShortcutEntity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val SHORTCUT_ID = "ha_action_1"
private const val SERVER_ID = 3

class CallActionShortcutUseCaseTest {

    private val integrationRepository = mockk<IntegrationRepository>(relaxed = true)
    private val serverManager = mockk<ServerManager> {
        coEvery { integrationRepository(any()) } returns this@CallActionShortcutUseCaseTest.integrationRepository
    }
    private val actionShortcutRepository = mockk<ActionShortcutRepository>()

    private val callActionShortcut = CallActionShortcutUseCase(actionShortcutRepository, serverManager)

    private fun shortcut(actionData: String = """{"entity_id":"light.kitchen"}""") = ActionShortcutEntity(
        shortcutId = SHORTCUT_ID,
        serverId = SERVER_ID,
        domain = "light",
        action = "turn_off",
        actionData = actionData,
        label = "Kitchen off",
    )

    @Test
    fun `Given a stored shortcut when it runs then the action is called on its own server`() = runTest {
        coEvery { actionShortcutRepository.get(SHORTCUT_ID) } returns shortcut()

        assertTrue(callActionShortcut(SHORTCUT_ID))

        coVerify { serverManager.integrationRepository(SERVER_ID) }
        coVerify {
            integrationRepository.callAction("light", "turn_off", mapOf("entity_id" to "light.kitchen"))
        }
    }

    @Test
    fun `Given an unknown shortcut id when it runs then no action is called`() = runTest {
        coEvery { actionShortcutRepository.get(SHORTCUT_ID) } returns null

        assertFalse(callActionShortcut(SHORTCUT_ID))

        coVerify(exactly = 0) { integrationRepository.callAction(any(), any(), any()) }
    }

    @Test
    fun `Given stored action data that is unreadable when it runs then no action is called`() = runTest {
        coEvery { actionShortcutRepository.get(SHORTCUT_ID) } returns shortcut(actionData = "not json")

        assertFalse(callActionShortcut(SHORTCUT_ID))

        coVerify(exactly = 0) { integrationRepository.callAction(any(), any(), any()) }
    }

    @Test
    fun `Given the server rejects the action when it runs then the failure is propagated`() = runTest {
        coEvery { actionShortcutRepository.get(SHORTCUT_ID) } returns shortcut()
        coEvery { integrationRepository.callAction(any(), any(), any()) } throws IllegalStateException("offline")

        val thrown = runCatching { callActionShortcut(SHORTCUT_ID) }.exceptionOrNull()

        assertTrue(thrown is IllegalStateException)
    }
}
