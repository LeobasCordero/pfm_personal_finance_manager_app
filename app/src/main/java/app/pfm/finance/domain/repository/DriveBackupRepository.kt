package app.pfm.finance.domain.repository

import app.pfm.finance.domain.model.DriveDeleteResult
import app.pfm.finance.domain.model.DriveDownloadResult
import app.pfm.finance.domain.model.DriveFileMetadata
import app.pfm.finance.domain.model.DriveFilesResult
import app.pfm.finance.domain.model.DriveUploadResult

interface DriveBackupRepository {
    suspend fun listBackupFiles(accessToken: String): DriveFilesResult
    suspend fun uploadBackupFile(
        accessToken: String,
        fileName: String,
        payload: String,
    ): DriveUploadResult

    suspend fun deleteBackupFile(accessToken: String, fileId: String): DriveDeleteResult
    suspend fun downloadBackupFile(
        accessToken: String,
        file: DriveFileMetadata,
    ): DriveDownloadResult
}
