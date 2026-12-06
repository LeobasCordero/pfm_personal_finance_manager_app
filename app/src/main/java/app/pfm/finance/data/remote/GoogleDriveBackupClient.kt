package app.pfm.finance.data.remote

import app.pfm.finance.domain.model.BACKUP_FILE_SUFFIX
import app.pfm.finance.domain.model.BackupErrorReason
import app.pfm.finance.domain.model.DRIVE_BACKUP_FOLDER_NAME
import app.pfm.finance.domain.model.DriveDeleteResult
import app.pfm.finance.domain.model.DriveDownloadResult
import app.pfm.finance.domain.model.DriveFileMetadata
import app.pfm.finance.domain.model.DriveFilesResult
import app.pfm.finance.domain.model.DriveUploadResult
import app.pfm.finance.domain.repository.DriveBackupRepository
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class GoogleDriveBackupClient internal constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val baseUrl: String = GOOGLE_APIS_BASE_URL,
) : DriveBackupRepository {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        json: Json,
    ) : this(
        okHttpClient = okHttpClient,
        json = json,
        baseUrl = GOOGLE_APIS_BASE_URL,
    )

    override suspend fun listBackupFiles(accessToken: String): DriveFilesResult =
        withContext(Dispatchers.IO) {
            when (val folderLookup = findBackupFolderId(accessToken)) {
                is FolderLookupResult.Failure -> DriveFilesResult.Failure(folderLookup.reason)
                FolderLookupResult.NotFound -> DriveFilesResult.Success(emptyList())
                is FolderLookupResult.Found -> listFilesInFolder(accessToken, folderLookup.folderId)
            }
        }

    override suspend fun uploadBackupFile(
        accessToken: String,
        fileName: String,
        payload: String,
    ): DriveUploadResult = withContext(Dispatchers.IO) {
        val folderResult = when (val lookup = findBackupFolderId(accessToken)) {
            is FolderLookupResult.Found -> lookup
            is FolderLookupResult.Failure -> lookup
            FolderLookupResult.NotFound -> createBackupFolder(accessToken)
        }
        when (folderResult) {
            is FolderLookupResult.Failure -> DriveUploadResult.Failure(folderResult.reason)
            FolderLookupResult.NotFound -> DriveUploadResult.Failure(BackupErrorReason.SERVICE_UNAVAILABLE)
            is FolderLookupResult.Found -> executeMultipartUpload(
                accessToken = accessToken,
                folderId = folderResult.folderId,
                fileName = fileName,
                payload = payload,
            )
        }
    }

    override suspend fun deleteBackupFile(
        accessToken: String,
        fileId: String,
    ): DriveDeleteResult = withContext(Dispatchers.IO) {
        val url = buildDriveFilesUrl(fileId)
            ?: return@withContext DriveDeleteResult.Failure(BackupErrorReason.SERVICE_UNAVAILABLE)
        val request = Request.Builder()
            .url(url)
            .header(HEADER_AUTHORIZATION, "$BEARER_PREFIX$accessToken")
            .delete()
            .build()
        executeCall(
            request = request,
            onError = DriveDeleteResult::Failure,
        ) { code, _ ->
            when (code) {
                HTTP_OK, HTTP_NO_CONTENT, HTTP_NOT_FOUND -> DriveDeleteResult.Success
                else -> DriveDeleteResult.Failure(mapDriveHttpFailureReason(code))
            }
        }
    }

    override suspend fun downloadBackupFile(
        accessToken: String,
        file: DriveFileMetadata,
    ): DriveDownloadResult = withContext(Dispatchers.IO) {
        val url = buildDriveFilesUrl(file.id)
            ?.newBuilder()
            ?.addQueryParameter(QUERY_ALT, ALT_MEDIA)
            ?.build()
            ?: return@withContext DriveDownloadResult.Failure(BackupErrorReason.SERVICE_UNAVAILABLE)
        val request = Request.Builder()
            .url(url)
            .header(HEADER_AUTHORIZATION, "$BEARER_PREFIX$accessToken")
            .get()
            .build()
        executeCall(
            request = request,
            onError = DriveDownloadResult::Failure,
        ) { code, body ->
            when {
                code in HTTP_SUCCESS_START..HTTP_SUCCESS_END && !body.isNullOrBlank() ->
                    DriveDownloadResult.Success(file = file, payload = body)
                code in HTTP_SUCCESS_START..HTTP_SUCCESS_END ->
                    DriveDownloadResult.Failure(BackupErrorReason.INVALID_BACKUP)
                else -> DriveDownloadResult.Failure(mapDriveHttpFailureReason(code))
            }
        }
    }

    private fun findBackupFolderId(accessToken: String): FolderLookupResult {
        val url = buildDriveFilesUrl()
            ?.newBuilder()
            ?.addQueryParameter(QUERY_Q, FOLDER_LOOKUP_QUERY)
            ?.addQueryParameter(QUERY_FIELDS, FIELDS_FILES_ID_NAME)
            ?.build()
            ?: return FolderLookupResult.Failure(BackupErrorReason.SERVICE_UNAVAILABLE)
        val request = Request.Builder()
            .url(url)
            .header(HEADER_AUTHORIZATION, "$BEARER_PREFIX$accessToken")
            .get()
            .build()
        return executeCall(
            request = request,
            onError = FolderLookupResult::Failure,
        ) { code, body ->
            if (code in HTTP_SUCCESS_START..HTTP_SUCCESS_END) {
                parseDriveFolderLookup(json, body)
            } else {
                FolderLookupResult.Failure(mapDriveHttpFailureReason(code))
            }
        }
    }

    private fun createBackupFolder(accessToken: String): FolderLookupResult {
        val url = buildDriveFilesUrl()
            ?.newBuilder()
            ?.addQueryParameter(QUERY_FIELDS, FIELDS_ID_NAME)
            ?.build()
            ?: return FolderLookupResult.Failure(BackupErrorReason.SERVICE_UNAVAILABLE)
        val requestPayload = json.encodeToString(
            CreateFolderRequestDto.serializer(),
            CreateFolderRequestDto(name = DRIVE_BACKUP_FOLDER_NAME, mimeType = DRIVE_FOLDER_MIME_TYPE),
        )
        val request = Request.Builder()
            .url(url)
            .header(HEADER_AUTHORIZATION, "$BEARER_PREFIX$accessToken")
            .post(requestPayload.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return executeCall(
            request = request,
            onError = FolderLookupResult::Failure,
        ) { code, body ->
            if (code in HTTP_SUCCESS_START..HTTP_SUCCESS_END) {
                val created = parseDriveFileMetadata(json, body)
                if (created != null) {
                    FolderLookupResult.Found(created.id)
                } else {
                    FolderLookupResult.Failure(BackupErrorReason.SERVICE_UNAVAILABLE)
                }
            } else {
                FolderLookupResult.Failure(mapDriveHttpFailureReason(code))
            }
        }
    }

    private fun listFilesInFolder(accessToken: String, folderId: String): DriveFilesResult {
        val query = "'$folderId' in parents and trashed = false"
        val url = buildDriveFilesUrl()
            ?.newBuilder()
            ?.addQueryParameter(QUERY_Q, query)
            ?.addQueryParameter(QUERY_FIELDS, FIELDS_FILES_ID_NAME)
            ?.build()
            ?: return DriveFilesResult.Failure(BackupErrorReason.SERVICE_UNAVAILABLE)
        val request = Request.Builder()
            .url(url)
            .header(HEADER_AUTHORIZATION, "$BEARER_PREFIX$accessToken")
            .get()
            .build()
        return executeCall(
            request = request,
            onError = DriveFilesResult::Failure,
        ) { code, body ->
            if (code in HTTP_SUCCESS_START..HTTP_SUCCESS_END) {
                val files = parseDriveFileList(json, body)
                if (files != null) {
                    DriveFilesResult.Success(files.filter { it.name.endsWith(BACKUP_FILE_SUFFIX) })
                } else {
                    DriveFilesResult.Failure(BackupErrorReason.SERVICE_UNAVAILABLE)
                }
            } else {
                DriveFilesResult.Failure(mapDriveHttpFailureReason(code))
            }
        }
    }

    private fun executeMultipartUpload(
        accessToken: String,
        folderId: String,
        fileName: String,
        payload: String,
    ): DriveUploadResult {
        val url = baseUrl.toHttpUrlOrNull()
            ?.newBuilder()
            ?.addPathSegment(PATH_UPLOAD)
            ?.addPathSegment(PATH_DRIVE)
            ?.addPathSegment(PATH_V3)
            ?.addPathSegment(PATH_FILES)
            ?.addQueryParameter(QUERY_UPLOAD_TYPE, UPLOAD_TYPE_MULTIPART)
            ?.build()
            ?: return DriveUploadResult.Failure(BackupErrorReason.SERVICE_UNAVAILABLE)
        val metadataJson = json.encodeToString(
            UploadMetadataDto.serializer(),
            UploadMetadataDto(name = fileName, parents = listOf(folderId)),
        )
        val multipartBody = buildDriveMultipartRelatedBody(
            boundary = MULTIPART_BOUNDARY,
            metadataJson = metadataJson,
            payload = payload,
        )
        val request = Request.Builder()
            .url(url)
            .header(HEADER_AUTHORIZATION, "$BEARER_PREFIX$accessToken")
            .post(multipartBody.toRequestBody(MULTIPART_RELATED_MEDIA_TYPE))
            .build()
        return executeCall(
            request = request,
            onError = DriveUploadResult::Failure,
        ) { code, body ->
            if (code in HTTP_SUCCESS_START..HTTP_SUCCESS_END) {
                val uploaded = parseDriveFileMetadata(json, body)
                if (uploaded != null) {
                    DriveUploadResult.Success(uploaded)
                } else {
                    DriveUploadResult.Failure(BackupErrorReason.SERVICE_UNAVAILABLE)
                }
            } else {
                DriveUploadResult.Failure(mapDriveHttpFailureReason(code))
            }
        }
    }

    private fun buildDriveFilesUrl(fileId: String? = null): HttpUrl? {
        val builder = baseUrl.toHttpUrlOrNull()
            ?.newBuilder()
            ?.addPathSegment(PATH_DRIVE)
            ?.addPathSegment(PATH_V3)
            ?.addPathSegment(PATH_FILES)
            ?: return null
        if (fileId != null) {
            builder.addPathSegment(fileId)
        }
        return builder.build()
    }

    private fun <T> executeCall(
        request: Request,
        onError: (BackupErrorReason) -> T,
        onResponse: (Int, String?) -> T,
    ): T = try {
        okHttpClient.newCall(request).execute().use { response ->
            onResponse(response.code, response.body?.string())
        }
    } catch (_: IOException) {
        onError(BackupErrorReason.NETWORK)
    }

    companion object {
        const val GOOGLE_APIS_BASE_URL = "https://www.googleapis.com"
        private const val PATH_UPLOAD = "upload"
        private const val PATH_DRIVE = "drive"
        private const val PATH_V3 = "v3"
        private const val PATH_FILES = "files"
        private const val QUERY_Q = "q"
        private const val QUERY_FIELDS = "fields"
        private const val QUERY_UPLOAD_TYPE = "uploadType"
        private const val QUERY_ALT = "alt"
        private const val UPLOAD_TYPE_MULTIPART = "multipart"
        private const val ALT_MEDIA = "media"
        private const val FIELDS_FILES_ID_NAME = "files(id,name)"
        private const val FIELDS_ID_NAME = "id,name"
        private const val DRIVE_FOLDER_MIME_TYPE = "application/vnd.google-apps.folder"
        private const val FOLDER_LOOKUP_QUERY =
            "mimeType = '$DRIVE_FOLDER_MIME_TYPE' and name = '$DRIVE_BACKUP_FOLDER_NAME' and trashed = false"
        private const val HEADER_AUTHORIZATION = "Authorization"
        private const val BEARER_PREFIX = "Bearer "
        private const val MULTIPART_BOUNDARY = "pfm_backup_boundary"
        private const val HTTP_OK = 200
        private const val HTTP_NO_CONTENT = 204
        private const val HTTP_SUCCESS_START = 200
        private const val HTTP_SUCCESS_END = 299
        private const val HTTP_NOT_FOUND = 404
        private val JSON_MEDIA_TYPE = "application/json; charset=UTF-8".toMediaType()
        private val MULTIPART_RELATED_MEDIA_TYPE =
            "multipart/related; boundary=$MULTIPART_BOUNDARY".toMediaType()
    }
}
