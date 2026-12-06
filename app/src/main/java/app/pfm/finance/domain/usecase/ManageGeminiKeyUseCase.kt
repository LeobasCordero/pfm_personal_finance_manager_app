package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.repository.GeminiKeyRepository
import javax.inject.Inject

class ManageGeminiKeyUseCase @Inject constructor(
    private val geminiKeyRepository: GeminiKeyRepository,
) {
    suspend fun hasKey(): Boolean = geminiKeyRepository.hasApiKey()

    suspend fun saveKey(rawKey: String): Boolean {
        val trimmed = rawKey.trim()
        return if (trimmed.isEmpty()) {
            false
        } else {
            geminiKeyRepository.saveApiKey(trimmed)
            true
        }
    }

    suspend fun clearKey() {
        geminiKeyRepository.clearApiKey()
    }
}
