package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.repository.BackupSnapshotRepository
import javax.inject.Inject

class ResetLocalDatabaseUseCase @Inject constructor(
    private val backupSnapshotRepository: BackupSnapshotRepository,
) {
    suspend operator fun invoke() {
        backupSnapshotRepository.resetLocalDatabase()
    }
}
