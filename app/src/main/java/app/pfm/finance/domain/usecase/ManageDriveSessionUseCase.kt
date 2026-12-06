package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.repository.DriveSessionRepository
import javax.inject.Inject

class ManageDriveSessionUseCase @Inject constructor(
    private val driveSessionRepository: DriveSessionRepository,
) {
    suspend fun hasSession(): Boolean = driveSessionRepository.hasActiveSession()

    suspend fun saveToken(rawToken: String): Boolean {
        val trimmed = rawToken.trim()
        return if (trimmed.isEmpty()) {
            false
        } else {
            driveSessionRepository.saveAccessToken(trimmed)
            true
        }
    }

    suspend fun disconnect() {
        driveSessionRepository.clearAccessToken()
    }
}
