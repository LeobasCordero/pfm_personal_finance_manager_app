package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.ReceiptExtractionSource
import app.pfm.finance.domain.model.ReceiptScanResult
import app.pfm.finance.domain.model.ScannerErrorReason
import javax.inject.Inject

class ParseReceiptTextUseCase @Inject constructor() {
    operator fun invoke(rawText: String): ReceiptScanResult {
        val result: ReceiptScanResult = if (rawText.isBlank()) {
            ReceiptScanResult.Failure(ScannerErrorReason.NO_DATA_EXTRACTED)
        } else {
            val draft = ReceiptTextParser.parse(rawText, ReceiptExtractionSource.LOCAL_OCR)
            if (draft.amount == null && draft.date == null && draft.concept == null) {
                ReceiptScanResult.Failure(ScannerErrorReason.NO_DATA_EXTRACTED)
            } else {
                ReceiptScanResult.Success(draft)
            }
        }
        return result
    }
}
