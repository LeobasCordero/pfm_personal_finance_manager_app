package app.pfm.finance.data.repository

import app.pfm.finance.data.security.AndroidKeystoreSecretStore
import app.pfm.finance.domain.repository.GeminiKeyRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class KeystoreGeminiKeyRepository @Inject constructor(
    private val secretStore: AndroidKeystoreSecretStore,
) : GeminiKeyRepository {
    override suspend fun getApiKey(): String? = withContext(Dispatchers.IO) {
        secretStore.getSecret(KEY_GEMINI_API_KEY)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    override suspend fun saveApiKey(apiKey: String) = withContext(Dispatchers.IO) {
        val sanitized = apiKey.trim()
        if (sanitized.isEmpty()) {
            secretStore.clearSecret(KEY_GEMINI_API_KEY)
        } else {
            secretStore.saveSecret(KEY_GEMINI_API_KEY, sanitized)
        }
    }

    override suspend fun clearApiKey() = withContext(Dispatchers.IO) {
        secretStore.clearSecret(KEY_GEMINI_API_KEY)
    }

    override suspend fun hasApiKey(): Boolean = getApiKey() != null

    companion object {
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
    }
}
