package app.pfm.finance.data.repository

import app.pfm.finance.data.security.AndroidKeystoreSecretStore
import app.pfm.finance.domain.repository.DriveSessionRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class KeystoreDriveSessionRepository @Inject constructor(
    private val secretStore: AndroidKeystoreSecretStore,
) : DriveSessionRepository {
    override suspend fun getAccessToken(): String? = withContext(Dispatchers.IO) {
        secretStore.getSecret(KEY_DRIVE_OAUTH_ACCESS_TOKEN)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    override suspend fun saveAccessToken(token: String) = withContext(Dispatchers.IO) {
        val sanitized = token.trim()
        if (sanitized.isEmpty()) {
            secretStore.clearSecret(KEY_DRIVE_OAUTH_ACCESS_TOKEN)
        } else {
            secretStore.saveSecret(KEY_DRIVE_OAUTH_ACCESS_TOKEN, sanitized)
        }
    }

    override suspend fun clearAccessToken() = withContext(Dispatchers.IO) {
        secretStore.clearSecret(KEY_DRIVE_OAUTH_ACCESS_TOKEN)
    }

    override suspend fun hasActiveSession(): Boolean = getAccessToken() != null

    companion object {
        private const val KEY_DRIVE_OAUTH_ACCESS_TOKEN = "drive_oauth_access_token"
    }
}
