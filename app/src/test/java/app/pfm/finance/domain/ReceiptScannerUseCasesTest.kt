package app.pfm.finance.domain

import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.domain.model.ReceiptDraft
import app.pfm.finance.domain.model.ReceiptExtractionSource
import app.pfm.finance.domain.model.ReceiptScanResult
import app.pfm.finance.domain.model.ScannerErrorReason
import app.pfm.finance.domain.usecase.AnalyzeReceiptWithGeminiUseCase
import app.pfm.finance.domain.usecase.ManageGeminiKeyUseCase
import app.pfm.finance.domain.usecase.ParseReceiptTextUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class ReceiptScannerUseCasesTest {
    @Test
    fun parseReceiptTextExtractsTotalDmyDateAndTruncatedConcept() = runTest {
        val longMerchant = "Supermercado   Central   " + "A".repeat(130)
        val rawText = """
            TICKET
            RFC: XAXX010101000
            $longMerchant
            FECHA: 15/04/2026
            SUBTOTAL $1,000.00
            IVA $160.00
            TOTAL $1,160.00
        """.trimIndent()
        val useCase = ParseReceiptTextUseCase()

        val result = useCase(rawText)

        val success = assertIs<ReceiptScanResult.Success>(result)
        assertEquals(BigDecimal("1160.00"), success.draft.amount)
        assertEquals(LocalDate(2026, 4, 15), success.draft.date)
        assertEquals(ReceiptExtractionSource.LOCAL_OCR, success.draft.source)
        val concept = success.draft.concept
        assertTrue(concept != null && concept.length == CaptureLimits.CONCEPT_MAX)
        assertTrue(concept.startsWith("Supermercado Central A"))
    }

    @Test
    fun parseReceiptTextExtractsIsoDateAndLargestPositiveFallbackAmount() = runTest {
        val rawText = """
            Cafeteria La Parroquia
            2026-03-22
            Descuento -50.00
            Cafe Americano 45.00
            Combo Desayuno 185.50
            Ajuste 0.00
        """.trimIndent()
        val useCase = ParseReceiptTextUseCase()

        val result = useCase(rawText)

        val success = assertIs<ReceiptScanResult.Success>(result)
        assertEquals(BigDecimal("185.50"), success.draft.amount)
        assertEquals(LocalDate(2026, 3, 22), success.draft.date)
        assertEquals("Cafeteria La Parroquia", success.draft.concept)
    }

    @Test
    fun parseReceiptTextRejectsBlankOrUnusableText() = runTest {
        val useCase = ParseReceiptTextUseCase()

        assertEquals(
            ReceiptScanResult.Failure(ScannerErrorReason.NO_DATA_EXTRACTED),
            useCase("   \n  "),
        )
        assertEquals(
            ReceiptScanResult.Failure(ScannerErrorReason.NO_DATA_EXTRACTED),
            useCase("TICKET\nRECIBO\n32/13/2026\n-40.00\n0.00"),
        )
    }

    @Test
    fun analyzeReceiptWithGeminiValidatesImageKeyAndDelegates() = runTest {
        val emptyKeyRepo = FakeGeminiKeyRepository(initialKey = null)
        val analysisRepo = FakeReceiptAnalysisRepository()
        val withoutKeyUseCase = AnalyzeReceiptWithGeminiUseCase(emptyKeyRepo, analysisRepo)

        val invalidImageResult = withoutKeyUseCase(ByteArray(0))
        assertEquals(ReceiptScanResult.Failure(ScannerErrorReason.INVALID_IMAGE), invalidImageResult)
        assertEquals(0, analysisRepo.callCount)

        val sampleBytes = byteArrayOf(0x01, 0x02, 0x03)
        val noKeyResult = withoutKeyUseCase(sampleBytes)
        assertEquals(ReceiptScanResult.Failure(ScannerErrorReason.NO_API_KEY), noKeyResult)
        assertEquals(0, analysisRepo.callCount)

        val expectedDraft = ReceiptDraft(
            amount = BigDecimal("420.75"),
            date = LocalDate(2026, 4, 18),
            concept = "Farmacia del Ahorro",
            source = ReceiptExtractionSource.GEMINI,
        )
        val configuredKeyRepo = FakeGeminiKeyRepository(initialKey = "  test-gemini-key  ")
        val configuredAnalysisRepo = FakeReceiptAnalysisRepository(
            nextResult = ReceiptScanResult.Success(expectedDraft),
        )
        val configuredUseCase = AnalyzeReceiptWithGeminiUseCase(configuredKeyRepo, configuredAnalysisRepo)

        val successResult = configuredUseCase(sampleBytes)
        assertEquals(ReceiptScanResult.Success(expectedDraft), successResult)
        assertEquals(1, configuredAnalysisRepo.callCount)
        assertEquals("test-gemini-key", configuredAnalysisRepo.lastApiKey)
        assertEquals("image/jpeg", configuredAnalysisRepo.lastMimeType)
        assertEquals(3, configuredAnalysisRepo.lastByteCount)
    }

    @Test
    fun manageGeminiKeyRejectsBlankSavesTrimmedAndClears() = runTest {
        val keyRepo = FakeGeminiKeyRepository()
        val useCase = ManageGeminiKeyUseCase(keyRepo)

        assertFalse(useCase.hasKey())
        assertFalse(useCase.saveKey("   "))
        assertFalse(useCase.hasKey())
        assertNull(keyRepo.getApiKey())

        assertTrue(useCase.saveKey("  AIzaSy-sample-key  "))
        assertTrue(useCase.hasKey())
        assertEquals("AIzaSy-sample-key", keyRepo.getApiKey())

        useCase.clearKey()
        assertFalse(useCase.hasKey())
        assertNull(keyRepo.getApiKey())
    }
}
