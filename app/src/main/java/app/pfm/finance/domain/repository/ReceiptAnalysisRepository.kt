package app.pfm.finance.domain.repository

import app.pfm.finance.domain.model.ReceiptScanResult

interface ReceiptAnalysisRepository {
    suspend fun analyzeReceiptImage(
        apiKey: String,
        jpegBytes: ByteArray,
        mimeType: String = "image/jpeg",
    ): ReceiptScanResult
}
