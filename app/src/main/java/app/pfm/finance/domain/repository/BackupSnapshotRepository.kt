package app.pfm.finance.domain.repository

import app.pfm.finance.domain.model.BackupSnapshot
import kotlinx.datetime.Instant

interface BackupSnapshotRepository {
    suspend fun exportSnapshotJson(now: Instant): String
    suspend fun validateAndParseSnapshot(payload: String): BackupSnapshot?
    suspend fun restoreSnapshot(snapshot: BackupSnapshot)
    suspend fun resetLocalDatabase()
}
