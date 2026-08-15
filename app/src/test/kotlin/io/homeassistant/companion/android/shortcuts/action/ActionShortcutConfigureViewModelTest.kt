package io.homeassistant.companion.android.shortcuts.action

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.data.integration.Action
import io.homeassistant.companion.android.common.data.integration.ActionData
import io.homeassistant.companion.android.common.data.integration.IntegrationRepository
import io.homeassistant.companion.android.common.data.integration.display.EntitiesForDisplayManager
import io.homeassistant.companion.android.common.data.integration.display.EntityDisplayState
import io.homeassistant.companion.android.common.data.servers.ServerManager
import io.homeassistant.companion.android.database.shortcut.ActionShortcutEntity
import io.homeassistant.companion.android.testing.unit.MainDispatcherJUnit5Extension
import io.homeassistant.companion.android.util.mockServer
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

private const val LABEL = "Kitchen off"

@ExtendWith(MainDispatcherJUnit5Extension::class)
class ActionShortcutConfigureViewModelTest {

    private val integrationRepository = mockk<IntegrationRepository>()
    private val entitiesForDisplayManager = mockk<EntitiesForDisplayManager> {
        every { observe(any(), any()) } returns emptyFlow()
    }
    private val actionShortcutRepository = mockk<ActionShortcutRepository>()
    private val serverManager = mockk<ServerManager> {
        every { serversFlow } returns flowOf(emptyList())
        coEvery { integrationRepository(any()) } returns integrationRepository
        coEvery { getServer(any<Int>()) } returns null
    }

    private fun action(domain: String, action: String) = Action(domain, action, ActionData(fields = emptyMap()))

    /**
     * Runs [body] with a view model built on [actions], draining the scheduler afterwards.
     *
     * The view model launches work from `init` on `viewModelScope`, so a test that ends with
     * coroutines still queued leaks them into whichever test runs next, once the Main dispatcher
     * has been reset.
     */
    private fun runViewModelTest(
        actions: List<Action>? = listOf(
            action("light", "turn_on"),
            action("light", "turn_off"),
            action("lock", "unlock"),
        ),
        editing: ActionShortcutEntity? = null,
        body: suspend TestScope.(ActionShortcutConfigureViewModel) -> Unit,
    ) = runTest {
        coEvery { integrationRepository.getServices() } returns actions
        coEvery { actionShortcutRepository.get(any()) } returns editing
        val savedStateHandle = SavedStateHandle(
            editing?.let { mapOf(EXTRA_SHORTCUT_ID to it.shortcutId) }.orEmpty(),
        )
        body(
            ActionShortcutConfigureViewModel(
                serverManager,
                entitiesForDisplayManager,
                actionShortcutRepository,
                savedStateHandle,
            ),
        )
        advanceUntilIdle()
    }

    private fun storedShortcut(
        actionData: String = """{"entity_id":["light.ceiling","light.nightstand"],"transition":2}""",
    ) = ActionShortcutEntity(
        shortcutId = "ha_action_existing",
        serverId = 0,
        domain = "light",
        action = "turn_off",
        actionData = actionData,
        label = "Ceiling off",
        requireAuthentication = true,
    )

    @Test
    fun `Given an existing shortcut when the screen opens then the form is filled from it`() = runViewModelTest(editing = storedShortcut()) { viewModel ->
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals("light", state.selectedDomain)
        assertEquals("turn_off", state.selectedAction)
        assertEquals(listOf("light.ceiling", "light.nightstand"), state.selectedEntityIds)
        assertEquals("Ceiling off", state.label)
        assertEquals("""{"transition":2}""", state.additionalData)
        assertTrue(state.requireAuthentication)
        assertTrue(state.isEditing)
    }

    @Test
    fun `Given an existing shortcut when the screen opens then its integration offers its actions`() = runViewModelTest(editing = storedShortcut()) { viewModel ->
        advanceUntilIdle()

        val catalog = viewModel.state.value.actionCatalogState as ActionCatalogState.Loaded
        assertEquals(listOf("turn_off", "turn_on"), catalog.actionItems.map { it.key })
    }

    @Test
    fun `Given an existing shortcut when saving then the same shortcut is replaced`() = runViewModelTest(editing = storedShortcut()) { viewModel ->
        advanceUntilIdle()
        viewModel.onLabelChanged("Renamed")

        viewModel.savedShortcut.test {
            viewModel.onSaveClicked()

            val saved = awaitItem()
            assertEquals("ha_action_existing", saved.shortcutId)
            assertEquals("Renamed", saved.label)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `Given the active server when saving then the shortcut stores that server rather than the placeholder`() = runViewModelTest { viewModel ->
        coEvery { serverManager.getServer(any<Int>()) } returns mockServer(url = null, name = "Home", serverId = 3)
        advanceUntilIdle()
        viewModel.onDomainSelected("light")
        viewModel.onActionSelected("turn_off")
        viewModel.onLabelChanged(LABEL)

        viewModel.savedShortcut.test {
            viewModel.onSaveClicked()

            assertEquals(3, awaitItem().serverId)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `Given a slow server when another is selected then its catalog does not replace the new one`() = runTest {
        val slowRepository = mockk<IntegrationRepository> {
            coEvery { getServices() } coAnswers {
                delay(1.seconds)
                listOf(action("fan", "toggle"))
            }
        }
        coEvery { serverManager.getServer(any<Int>()) } returns null
        coEvery { serverManager.integrationRepository(1) } returns slowRepository
        coEvery { serverManager.integrationRepository(2) } returns integrationRepository
        coEvery { integrationRepository.getServices() } returns listOf(action("light", "turn_off"))

        val viewModel = ActionShortcutConfigureViewModel(
            serverManager,
            entitiesForDisplayManager,
            actionShortcutRepository,
            SavedStateHandle(),
        )
        viewModel.onServerSelected(1)
        viewModel.onServerSelected(2)
        advanceUntilIdle()

        val catalog = viewModel.state.value.actionCatalogState as ActionCatalogState.Loaded
        assertEquals(listOf("light"), catalog.domainItems.map { it.key })
    }

    @Test
    fun `Given nothing was changed when leaving then the screen closes without asking`() = runViewModelTest { viewModel ->
        advanceUntilIdle()

        viewModel.closeScreen.test {
            viewModel.onCloseRequested()

            awaitItem()
            cancelAndConsumeRemainingEvents()
        }
        assertFalse(viewModel.state.value.showDiscardConfirmation)
    }

    @Test
    fun `Given an existing shortcut was only opened when leaving then the screen closes without asking`() = runViewModelTest(editing = storedShortcut()) { viewModel ->
        advanceUntilIdle()

        viewModel.closeScreen.test {
            viewModel.onCloseRequested()

            awaitItem()
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `Given the form was changed when leaving then it asks before discarding`() = runViewModelTest { viewModel ->
        advanceUntilIdle()
        viewModel.onLabelChanged("Something")

        viewModel.onCloseRequested()

        assertTrue(viewModel.state.value.showDiscardConfirmation)
    }

    @Test
    fun `Given discarding was confirmed when leaving then the screen closes`() = runViewModelTest { viewModel ->
        advanceUntilIdle()
        viewModel.onLabelChanged("Something")
        viewModel.onCloseRequested()

        viewModel.closeScreen.test {
            viewModel.onDiscardConfirmed()

            awaitItem()
            cancelAndConsumeRemainingEvents()
        }
        assertFalse(viewModel.state.value.showDiscardConfirmation)
    }

    @Test
    fun `Given a server offering actions when the screen opens then integrations are listed`() = runViewModelTest { viewModel ->
        advanceUntilIdle()

        val catalog = viewModel.state.value.actionCatalogState as ActionCatalogState.Loaded

        assertEquals(listOf("light", "lock"), catalog.domainItems.map { it.key })
        assertTrue(catalog.actionItems.isEmpty())
    }

    @Test
    fun `Given integrations are listed when one is selected then only its actions are offered`() = runViewModelTest { viewModel ->
        advanceUntilIdle()

        viewModel.onDomainSelected("light")

        val catalog = viewModel.state.value.actionCatalogState as ActionCatalogState.Loaded
        assertEquals(listOf("turn_off", "turn_on"), catalog.actionItems.map { it.key })
    }

    @Test
    fun `Given an integration is selected when a different one is selected then the action is cleared`() = runViewModelTest { viewModel ->
        advanceUntilIdle()
        viewModel.onDomainSelected("light")
        viewModel.onActionSelected("turn_off")

        viewModel.onDomainSelected("lock")

        assertNull(viewModel.state.value.selectedAction)
    }

    @Test
    fun `Given the server cannot list actions when the screen opens then an error is surfaced`() = runViewModelTest(actions = null) { viewModel ->

        viewModel.errors.test {
            assertEquals(commonR.string.action_shortcut_actions_unavailable, awaitItem())
            cancelAndConsumeRemainingEvents()
        }
        assertEquals(ActionCatalogState.Error, viewModel.state.value.actionCatalogState)
    }

    @Test
    fun `Given additional data is not a JSON object when it changes then saving is blocked`() = runViewModelTest { viewModel ->
        advanceUntilIdle()
        viewModel.onDomainSelected("light")
        viewModel.onActionSelected("turn_off")
        viewModel.onLabelChanged(LABEL)

        viewModel.onAdditionalDataChanged("not json")

        assertEquals(commonR.string.action_shortcut_data_invalid, viewModel.state.value.additionalDataError)
        assertFalse(viewModel.state.value.isSaveEnabled)
    }

    @Test
    fun `Given a complete configuration when saving then the shortcut carries the merged action data`() = runViewModelTest { viewModel ->
        advanceUntilIdle()
        viewModel.onDomainSelected("light")
        viewModel.onActionSelected("turn_off")
        viewModel.onLabelChanged(LABEL)
        viewModel.onEntityAdded("light.kitchen")
        viewModel.onAdditionalDataChanged("""{"transition":2}""")
        viewModel.onRequireAuthenticationChanged(true)

        viewModel.savedShortcut.test {
            viewModel.onSaveClicked()

            val saved = awaitItem()
            assertTrue(saved.shortcutId.startsWith(ACTION_SHORTCUT_ID_PREFIX))
            assertEquals("light", saved.domain)
            assertEquals("turn_off", saved.action)
            assertEquals(LABEL, saved.label)
            assertTrue(saved.requireAuthentication)
            assertTrue(saved.actionData.contains(""""entity_id":"light.kitchen""""))
            assertTrue(saved.actionData.contains(""""transition":2"""))
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `Given several targets when saving then they are sent as a list`() = runViewModelTest { viewModel ->
        advanceUntilIdle()
        viewModel.onDomainSelected("light")
        viewModel.onActionSelected("turn_off")
        viewModel.onLabelChanged(LABEL)
        viewModel.onEntityAdded("light.ceiling")
        viewModel.onEntityAdded("light.nightstand")
        viewModel.onEntityAdded("light.ceiling")

        viewModel.savedShortcut.test {
            viewModel.onSaveClicked()

            val saved = awaitItem()
            assertEquals(
                """{"entity_id":["light.ceiling","light.nightstand"]}""",
                saved.actionData,
            )
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `Given a target is removed when saving then it is not sent`() = runViewModelTest { viewModel ->
        advanceUntilIdle()
        viewModel.onDomainSelected("light")
        viewModel.onActionSelected("turn_off")
        viewModel.onLabelChanged(LABEL)
        viewModel.onEntityAdded("light.ceiling")
        viewModel.onEntityAdded("light.nightstand")

        viewModel.onEntityRemoved("light.ceiling")

        viewModel.savedShortcut.test {
            viewModel.onSaveClicked()

            assertEquals("""{"entity_id":"light.nightstand"}""", awaitItem().actionData)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `Given no label when saving then nothing is emitted`() = runViewModelTest { viewModel ->
        advanceUntilIdle()
        viewModel.onDomainSelected("light")
        viewModel.onActionSelected("turn_off")

        viewModel.savedShortcut.test {
            viewModel.onSaveClicked()
            advanceUntilIdle()

            expectNoEvents()
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `Given entities are still loading when the screen opens then the picker shows the loading state`() = runViewModelTest { viewModel ->

        assertEquals(EntityDisplayState.Loading, viewModel.state.value.entityDisplayState)
    }
}
