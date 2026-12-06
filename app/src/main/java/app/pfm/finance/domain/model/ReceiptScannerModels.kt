package app.pfm.finance.domain.model

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

enum class ReceiptExtractionSource {
    LOCAL_OCR,
    GEMINI,
}

enum class ScannerErrorReason {
    NO_API_KEY,
    INVALID_IMAGE,
    NETWORK,
    SERVICE_UNAVAILABLE,
    INVALID_RESPONSE,
    NO_DATA_EXTRACTED,
}

data class ReceiptDraft(
    val amount: BigDecimal? = null,
    val date: LocalDate? = null,
    val concept: String? = null,
    val rawText: String? = null,
    val source: ReceiptExtractionSource = ReceiptExtractionSource.LOCAL_OCR,
)

sealed interface ReceiptScanResult {
    data class Success(val draft: ReceiptDraft) : ReceiptScanResult
    data class Failure(val reason: ScannerErrorReason) : ReceiptScanResult
}
