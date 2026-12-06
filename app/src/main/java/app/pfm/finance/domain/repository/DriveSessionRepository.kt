package app.pfm.finance.domain.repository

interface DriveSessionRepository {
    suspend fun getAccessToken(): String?
    suspend fun saveAccessToken(token: String)
    suspend fun clearAccessToken()
    suspend fun hasActiveSession(): Boolean
}
