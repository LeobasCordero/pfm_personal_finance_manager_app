package app.pfm.finance.data.remote

import app.pfm.finance.domain.model.BackupErrorReason
import app.pfm.finance.domain.model.DriveFileMetadata
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal sealed interface FolderLookupResult {
    data class Found(val folderId: String) : FolderLookupResult
    data object NotFound : FolderLookupResult
    data class Failure(val reason: BackupErrorReason) : FolderLookupResult
}

@Serializable
internal data class DriveFilesListDto(
    val files: List<DriveFileDto> = emptyList(),
)

@Serializable
internal data class DriveFileDto(
    val id: String = "",
    val name: String = "",
)

@Serializable
internal data class CreateFolderRequestDto(
    val name: String,
    val mimeType: String,
)

@Serializable
internal data class UploadMetadataDto(
    val name: String,
    val parents: List<String>,
)

internal fun mapDriveHttpFailureReason(code: Int): BackupErrorReason = when (code) {
    HTTP_UNAUTHORIZED -> BackupErrorReason.UNAUTHORIZED
    HTTP_NOT_FOUND -> BackupErrorReason.NOT_FOUND
    in HTTP_SERVER_ERROR_START..HTTP_SERVER_ERROR_END -> BackupErrorReason.SERVICE_UNAVAILABLE
    else -> BackupErrorReason.SERVICE_UNAVAILABLE
}

internal fun buildDriveMultipartRelatedBody(
    boundary: String,
    metadataJson: String,
    payload: String,
): String = buildString {
    append("--").append(boundary).append(CRLF)
    append("Content-Type: application/json; charset=UTF-8").append(CRLF)
    append(CRLF)
    append(metadataJson).append(CRLF)
    append("--").append(boundary).append(CRLF)
    append("Content-Type: application/json; charset=UTF-8").append(CRLF)
    append(CRLF)
    append(payload).append(CRLF)
    append("--").append(boundary).append("--").append(CRLF)
}

internal fun parseDriveFolderLookup(json: Json, body: String?): FolderLookupResult {
    val files = parseDriveFileList(json, body)
    val folder = files?.firstOrNull { it.id.isNotBlank() }
    return when {
        files == null -> FolderLookupResult.Failure(BackupErrorReason.SERVICE_UNAVAILABLE)
        folder != null -> FolderLookupResult.Found(folder.id)
        else -> FolderLookupResult.NotFound
    }
}

internal fun parseDriveFileList(json: Json, body: String?): List<DriveFileMetadata>? =
    body?.let { raw ->
        runCatching {
            json.decodeFromString(DriveFilesListDto.serializer(), raw)
                .files
                .filter { it.id.isNotBlank() && it.name.isNotBlank() }
                .map { DriveFileMetadata(id = it.id, name = it.name) }
        }.getOrNull()
    }

internal fun parseDriveFileMetadata(json: Json, body: String?): DriveFileMetadata? =
    body?.let { raw ->
        runCatching {
            val dto = json.decodeFromString(DriveFileDto.serializer(), raw)
            if (dto.id.isNotBlank() && dto.name.isNotBlank()) {
                DriveFileMetadata(id = dto.id, name = dto.name)
            } else {
                null
            }
        }.getOrNull()
    }

private const val CRLF = "\r\n"
private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_NOT_FOUND = 404
private const val HTTP_SERVER_ERROR_START = 500
private const val HTTP_SERVER_ERROR_END = 599
