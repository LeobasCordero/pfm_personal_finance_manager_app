package app.pfm.finance.presentation

import app.pfm.finance.domain.FakeGeminiKeyRepository
import app.pfm.finance.domain.usecase.ManageGeminiKeyUseCase
import app.pfm.finance.presentation.options.GeminiKeyViewModel
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.testng.annotations.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GeminiKeyViewModelTest : MainDispatcherRule() {
    @Test
    fun saveValidKeyClearsInputAndMarksHasKeyAndSavedFeedback() = runTest(dispatcher) {
        val repository = FakeGeminiKeyRepository()
        val viewModel = GeminiKeyViewModel(ManageGeminiKeyUseCase(repository))
        advanceUntilIdle()

        assertFalse(viewModel.state.value.hasKey)

        viewModel.onKeyInputChange("  AIza-local-device-key  ")
        viewModel.onSaveKey()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.hasKey)
        assertEquals("", state.keyInput)
        assertFalse(state.keyError)
        assertTrue(state.savedFeedback)
        assertEquals("AIza-local-device-key", repository.getApiKey())
    }

    @Test
    fun saveBlankKeySetsKeyError() = runTest(dispatcher) {
        val repository = FakeGeminiKeyRepository()
        val viewModel = GeminiKeyViewModel(ManageGeminiKeyUseCase(repository))
        advanceUntilIdle()

        viewModel.onKeyInputChange("   ")
        viewModel.onSaveKey()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.hasKey)
        assertTrue(state.keyError)
        assertFalse(state.savedFeedback)
        assertNull(repository.getApiKey())
    }

    @Test
    fun clearKeyResetsStateAndRemovesStoredKey() = runTest(dispatcher) {
        val repository = FakeGeminiKeyRepository(initialKey = "AIza-existing-key")
        val viewModel = GeminiKeyViewModel(ManageGeminiKeyUseCase(repository))
        advanceUntilIdle()

        assertTrue(viewModel.state.value.hasKey)

        viewModel.onClearKey()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.hasKey)
        assertEquals("", state.keyInput)
        assertFalse(state.keyError)
        assertFalse(state.savedFeedback)
        assertNull(repository.getApiKey())
    }
}
