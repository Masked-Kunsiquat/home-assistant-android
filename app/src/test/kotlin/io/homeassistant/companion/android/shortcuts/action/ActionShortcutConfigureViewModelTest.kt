package io.homeassistant.companion.android.shortcuts.action

import app.cash.turbine.test
import io.homeassistant.companion.android.common.R as commonR
import io.homeassistant.companion.android.common.data.integration.Action
import io.homeassistant.companion.android.common.data.integration.ActionData
import io.homeassistant.companion.android.common.data.integration.IntegrationRepository
import io.homeassistant.companion.android.common.data.integration.display.EntitiesForDisplayManager
import io.homeassistant.companion.android.common.data.integration.display.EntityDisplayState
import io.homeassistant.companion.android.common.data.servers.ServerManager
import io.homeassistant.companion.android.testing.unit.MainDispatcherJUnit5Extension
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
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
    private val serverManager = mockk<ServerManager> {
        every { serversFlow } returns flowOf(emptyList())
        coEvery { integrationRepository(any()) } returns integrationRepository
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
        body: suspend TestScope.(ActionShortcutConfigureViewModel) -> Unit,
    ) = runTest {
        coEvery { integrationRepository.getServices() } returns actions
        body(ActionShortcutConfigureViewModel(serverManager, entitiesForDisplayManager))
        advanceUntilIdle()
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
