package app.pfm.finance.presentation

import app.pfm.finance.mcp.LocalMcpController
import app.pfm.finance.mcp.LocalMcpStatus
import app.pfm.finance.presentation.options.LocalMcpViewModel
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.testng.annotations.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LocalMcpViewModelTest : MainDispatcherRule() {
    @Test
    fun initialStateIsAvailableAndStopped() = runTest(dispatcher) {
        val controller = FakeLocalMcpController(available = true)
        val viewModel = LocalMcpViewModel(controller)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.isAvailable)
        assertFalse(state.isRunning)
        assertNull(state.deviceToken)
        assertNull(state.clientSnippet)
        assertFalse(state.copiedFeedback)
    }

    @Test
    fun toggleServerOnStartsServerAndExposesEndpointTokenAndSnippet() = runTest(dispatcher) {
        val controller = FakeLocalMcpController(available = true)
        val viewModel = LocalMcpViewModel(controller)
        advanceUntilIdle()

        viewModel.onToggleServer(true)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.isRunning)
        assertEquals("http://127.0.0.1:8765/mcp", state.endpointUrl)
        val token = assertNotNull(state.deviceToken)
        val snippet = assertNotNull(state.clientSnippet)
        assertTrue(snippet.contains(token))
        assertFalse(state.startFailed)
    }

    @Test
    fun regenerateTokenUpdatesTokenAndClearsCopiedFeedback() = runTest(dispatcher) {
        val controller = FakeLocalMcpController(available = true)
        val viewModel = LocalMcpViewModel(controller)
        advanceUntilIdle()

        viewModel.onToggleServer(true)
        advanceUntilIdle()
        val initialToken = assertNotNull(viewModel.state.value.deviceToken)

        viewModel.onSnippetCopied()
        assertTrue(viewModel.state.value.copiedFeedback)

        viewModel.onRegenerateToken()
        advanceUntilIdle()

        val state = viewModel.state.value
        val updatedToken = assertNotNull(state.deviceToken)
        val updatedSnippet = assertNotNull(state.clientSnippet)
        assertNotEquals(initialToken, updatedToken)
        assertFalse(state.copiedFeedback)
        assertTrue(updatedSnippet.contains(updatedToken))
    }

    @Test
    fun toggleServerOffStopsServerAndClearsTokenAndSnippet() = runTest(dispatcher) {
        val controller = FakeLocalMcpController(available = true)
        val viewModel = LocalMcpViewModel(controller)
        advanceUntilIdle()

        viewModel.onToggleServer(true)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.isRunning)

        viewModel.onToggleServer(false)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isRunning)
        assertNull(state.deviceToken)
        assertNull(state.clientSnippet)
        assertFalse(state.copiedFeedback)
    }

    @Test
    fun releaseModeRemainsUnavailable() = runTest(dispatcher) {
        val controller = FakeLocalMcpController(available = false)
        val viewModel = LocalMcpViewModel(controller)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isAvailable)
        assertFalse(state.isRunning)
        assertNull(state.deviceToken)
        assertNull(state.clientSnippet)
    }
}

private class FakeLocalMcpController(
    private val available: Boolean,
) : LocalMcpController {
    private var tokenCounter = 0

    override val isAvailable: Boolean = available

    private val _status = MutableStateFlow(
        LocalMcpStatus(
            isAvailable = available,
            isRunning = false,
        ),
    )
    override val status: StateFlow<LocalMcpStatus> = _status.asStateFlow()

    override fun start() {
        if (!available) return
        tokenCounter += 1
        _status.value = _status.value.copy(
            isRunning = true,
            deviceToken = "token-$tokenCounter",
            startFailed = false,
        )
    }

    override fun stop() {
        _status.value = _status.value.copy(
            isRunning = false,
            deviceToken = null,
            startFailed = false,
        )
    }

    override fun regenerateToken() {
        if (!available || !_status.value.isRunning) return
        tokenCounter += 1
        _status.value = _status.value.copy(
            deviceToken = "token-$tokenCounter",
        )
    }

    override fun buildClientConfigSnippet(): String? {
        val current = _status.value
        val token = current.deviceToken
        return if (available && current.isRunning && token != null) {
            """{"url":"${current.endpointUrl}","token":"$token"}"""
        } else {
            null
        }
    }
}
