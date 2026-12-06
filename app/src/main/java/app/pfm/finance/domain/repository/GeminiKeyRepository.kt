package app.pfm.finance.domain.repository

interface GeminiKeyRepository {
    suspend fun getApiKey(): String?
    suspend fun saveApiKey(apiKey: String)
    suspend fun clearApiKey()
    suspend fun hasApiKey(): Boolean
}
