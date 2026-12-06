package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.ReceiptScanResult
import app.pfm.finance.domain.model.ScannerErrorReason
import app.pfm.finance.domain.repository.GeminiKeyRepository
import app.pfm.finance.domain.repository.ReceiptAnalysisRepository
import javax.inject.Inject

class AnalyzeReceiptWithGeminiUseCase @Inject constructor(
    private val geminiKeyRepository: GeminiKeyRepository,
    private val receiptAnalysisRepository: ReceiptAnalysisRepository,
) {
    suspend operator fun invoke(
        jpegBytes: ByteArray,
        mimeType: String = "image/jpeg",
    ): ReceiptScanResult {
        if (jpegBytes.isEmpty()) {
            return ReceiptScanResult.Failure(ScannerErrorReason.INVALID_IMAGE)
        }
        val apiKey = geminiKeyRepository.getApiKey()?.trim()
        return if (apiKey.isNullOrEmpty()) {
            ReceiptScanResult.Failure(ScannerErrorReason.NO_API_KEY)
        } else {
            receiptAnalysisRepository.analyzeReceiptImage(
                apiKey = apiKey,
                jpegBytes = jpegBytes,
                mimeType = mimeType,
            )
        }
    }
}
