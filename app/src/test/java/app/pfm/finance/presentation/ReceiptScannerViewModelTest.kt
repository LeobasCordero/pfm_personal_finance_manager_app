package app.pfm.finance.presentation

import app.pfm.finance.domain.model.ReceiptDraft
import app.pfm.finance.domain.model.ReceiptExtractionSource
import app.pfm.finance.domain.model.ReceiptScanResult
import app.pfm.finance.domain.model.ScannerErrorReason
import app.pfm.finance.domain.repository.GeminiKeyRepository
import app.pfm.finance.domain.repository.ReceiptAnalysisRepository
import app.pfm.finance.domain.usecase.AnalyzeReceiptWithGeminiUseCase
import app.pfm.finance.domain.usecase.ManageGeminiKeyUseCase
import app.pfm.finance.domain.usecase.ParseReceiptTextUseCase
import app.pfm.finance.presentation.scanner.ReceiptScannerViewModel
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReceiptScannerViewModelTest : MainDispatcherRule() {
    @Test
    fun extractLocalTextExtractsDraftAndEmptyTextMarksNoData() = runTest(dispatcher) {
        val viewModel = createViewModel()

        viewModel.onOcrTextChange("")
        viewModel.onExtractLocalText()
        assertNull(viewModel.state.value.extractedDraft)
        assertEquals(ScannerErrorReason.NO_DATA_EXTRACTED, viewModel.state.value.errorReason)

        viewModel.onOcrTextChange("Cafe Central\n2026-04-12\nTOTAL $185.50")
        viewModel.onExtractLocalText()

        val state = viewModel.state.value
        assertNull(state.errorReason)
        val draft = assertNotNull(state.extractedDraft)
        assertEquals(ReceiptExtractionSource.LOCAL_OCR, draft.source)
        assertEquals(BigDecimal("185.50"), draft.amount)
        assertEquals(LocalDate.parse("2026-04-12"), draft.date)
        assertEquals("Cafe Central", draft.concept)
    }

    @Test
    fun analyzeWithGeminiRejectsMissingKeyAndSucceedsWithConfiguredKey() = runTest(dispatcher) {
        val keyRepository = FakeGeminiKeyRepository(storedKey = null)
        val analysisRepository = FakeReceiptAnalysisRepository(
            nextResult = ReceiptScanResult.Success(
                ReceiptDraft(
                    amount = BigDecimal("420.00"),
                    date = LocalDate.parse("2026-04-15"),
                    concept = "Farmacia del Ahorro",
                    source = ReceiptExtractionSource.GEMINI,
                ),
            ),
        )
        val viewModel = createViewModel(keyRepository, analysisRepository)
        viewModel.refreshGeminiAvailability()
        advanceUntilIdle()
        assertFalse(viewModel.state.value.hasGeminiKey)

        viewModel.onImageCapturedInMemory(byteArrayOf(1, 2, 3, 4))
        assertTrue(viewModel.state.value.hasInMemoryImage)

        viewModel.onAnalyzeWithGemini()
        advanceUntilIdle()
        assertEquals(ScannerErrorReason.NO_API_KEY, viewModel.state.value.errorReason)
        assertEquals(0, analysisRepository.callCount)

        keyRepository.saveApiKey("test-gemini-key")
        viewModel.refreshGeminiAvailability()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.hasGeminiKey)

        viewModel.onAnalyzeWithGemini()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isAnalyzing)
        assertNull(state.errorReason)
        assertEquals(1, analysisRepository.callCount)
        val draft = assertNotNull(state.extractedDraft)
        assertEquals(ReceiptExtractionSource.GEMINI, draft.source)
        assertEquals(BigDecimal("420.00"), draft.amount)
        assertEquals(LocalDate.parse("2026-04-15"), draft.date)
        assertEquals("Farmacia del Ahorro", draft.concept)
    }

    @Test
    fun clearInMemorySessionResetsImageDraftTextAndErrors() = runTest(dispatcher) {
        val viewModel = createViewModel()
        viewModel.onImageCapturedInMemory(byteArrayOf(9, 8, 7))
        viewModel.onOcrTextChange("Panaderia Sol\n2026-04-18\nTOTAL $65.00")
        viewModel.onExtractLocalText()
        assertTrue(viewModel.state.value.hasInMemoryImage)
        assertNotNull(viewModel.state.value.extractedDraft)

        viewModel.clearInMemorySession()

        val state = viewModel.state.value
        assertFalse(state.hasInMemoryImage)
        assertEquals("", state.ocrTextInput)
        assertNull(state.extractedDraft)
        assertNull(state.errorReason)
        assertFalse(state.isAnalyzing)
    }

    private fun createViewModel(
        keyRepository: GeminiKeyRepository = FakeGeminiKeyRepository(storedKey = null),
        analysisRepository: ReceiptAnalysisRepository = FakeReceiptAnalysisRepository(
            nextResult = ReceiptScanResult.Failure(ScannerErrorReason.NO_DATA_EXTRACTED),
        ),
    ): ReceiptScannerViewModel {
        return ReceiptScannerViewModel(
            manageGeminiKeyUseCase = ManageGeminiKeyUseCase(keyRepository),
            parseReceiptTextUseCase = ParseReceiptTextUseCase(),
            analyzeReceiptWithGeminiUseCase = AnalyzeReceiptWithGeminiUseCase(
                geminiKeyRepository = keyRepository,
                receiptAnalysisRepository = analysisRepository,
            ),
        )
    }

    private class FakeGeminiKeyRepository(
        private var storedKey: String?,
    ) : GeminiKeyRepository {
        override suspend fun getApiKey(): String? = storedKey

        override suspend fun saveApiKey(apiKey: String) {
            storedKey = apiKey
        }

        override suspend fun clearApiKey() {
            storedKey = null
        }

        override suspend fun hasApiKey(): Boolean = !storedKey.isNullOrBlank()
    }

    private class FakeReceiptAnalysisRepository(
        private val nextResult: ReceiptScanResult,
    ) : ReceiptAnalysisRepository {
        var callCount: Int = 0
            private set

        override suspend fun analyzeReceiptImage(
            apiKey: String,
            jpegBytes: ByteArray,
            mimeType: String,
        ): ReceiptScanResult {
            callCount += 1
            return nextResult
        }
    }
}
