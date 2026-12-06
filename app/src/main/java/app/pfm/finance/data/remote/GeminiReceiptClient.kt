package app.pfm.finance.data.remote

import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.domain.model.ReceiptDraft
import app.pfm.finance.domain.model.ReceiptExtractionSource
import app.pfm.finance.domain.model.ReceiptScanResult
import app.pfm.finance.domain.model.ScannerErrorReason
import app.pfm.finance.domain.repository.ReceiptAnalysisRepository
import app.pfm.finance.domain.usecase.ReceiptTextParser
import java.io.IOException
import java.math.BigDecimal
import java.util.Base64
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class GeminiReceiptClient internal constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val baseUrl: String = GEMINI_BASE_URL,
    private val model: String = DEFAULT_GEMINI_MODEL,
) : ReceiptAnalysisRepository {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        json: Json,
    ) : this(
        okHttpClient = okHttpClient,
        json = json,
        baseUrl = GEMINI_BASE_URL,
        model = DEFAULT_GEMINI_MODEL,
    )

    override suspend fun analyzeReceiptImage(
        apiKey: String,
        jpegBytes: ByteArray,
        mimeType: String,
    ): ReceiptScanResult = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        when {
            trimmedKey.isEmpty() -> ReceiptScanResult.Failure(ScannerErrorReason.NO_API_KEY)
            jpegBytes.isEmpty() -> ReceiptScanResult.Failure(ScannerErrorReason.INVALID_IMAGE)
            else -> executeGenerateContent(
                apiKey = trimmedKey,
                jpegBytes = jpegBytes,
                mimeType = mimeType,
            )
        }
    }

    private fun executeGenerateContent(
        apiKey: String,
        jpegBytes: ByteArray,
        mimeType: String,
    ): ReceiptScanResult {
        val url = buildGenerateContentUrl(apiKey)
            ?: return ReceiptScanResult.Failure(ScannerErrorReason.INVALID_RESPONSE)
        val requestBody = buildRequestPayload(jpegBytes = jpegBytes, mimeType = mimeType)
            .toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()
        return try {
            okHttpClient.newCall(request).execute().use { response ->
                mapResponse(
                    code = response.code,
                    isSuccessful = response.isSuccessful,
                    body = response.body?.string(),
                )
            }
        } catch (_: IOException) {
            ReceiptScanResult.Failure(ScannerErrorReason.NETWORK)
        }
    }

    private fun buildGenerateContentUrl(apiKey: String) =
        baseUrl.toHttpUrlOrNull()
            ?.newBuilder()
            ?.addPathSegment(PATH_API_VERSION)
            ?.addPathSegment(PATH_MODELS)
            ?.addPathSegment("$model$PATH_GENERATE_CONTENT_SUFFIX")
            ?.addQueryParameter(QUERY_KEY, apiKey)
            ?.build()

    private fun buildRequestPayload(jpegBytes: ByteArray, mimeType: String): String {
        val base64Image = Base64.getEncoder().encodeToString(jpegBytes)
        val payload = buildJsonObject {
            put(
                FIELD_CONTENTS,
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put(
                                FIELD_PARTS,
                                buildJsonArray {
                                    add(buildJsonObject { put(FIELD_TEXT, RECEIPT_EXTRACTION_PROMPT) })
                                    add(
                                        buildJsonObject {
                                            put(
                                                FIELD_INLINE_DATA,
                                                buildJsonObject {
                                                    put(FIELD_MIME_TYPE, mimeType)
                                                    put(FIELD_DATA, base64Image)
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                        },
                    )
                },
            )
        }
        return json.encodeToString(JsonObject.serializer(), payload)
    }

    private fun mapResponse(
        code: Int,
        isSuccessful: Boolean,
        body: String?,
    ): ReceiptScanResult = when {
        code in HTTP_SERVER_ERROR_START..HTTP_SERVER_ERROR_END ->
            ReceiptScanResult.Failure(ScannerErrorReason.SERVICE_UNAVAILABLE)
        !isSuccessful || body.isNullOrBlank() ->
            ReceiptScanResult.Failure(ScannerErrorReason.INVALID_RESPONSE)
        else -> parseResponsePayload(body)
    }

    private fun parseResponsePayload(body: String): ReceiptScanResult {
        val dto = try {
            json.decodeFromString<GeminiResponseDto>(body)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
        return if (dto == null) {
            ReceiptScanResult.Failure(ScannerErrorReason.INVALID_RESPONSE)
        } else {
            val candidateText = dto.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.firstOrNull()
                ?.text
                ?.trim()
                .orEmpty()
            extractDraftFromCandidate(candidateText)
        }
    }

    private fun extractDraftFromCandidate(candidateText: String): ReceiptScanResult {
        if (candidateText.isEmpty()) {
            return ReceiptScanResult.Failure(ScannerErrorReason.NO_DATA_EXTRACTED)
        }
        val draft = parseJsonDraft(candidateText)
            ?: ReceiptTextParser.parse(candidateText, ReceiptExtractionSource.GEMINI)
        val hasUsefulData = draft.amount != null || draft.date != null || draft.concept != null
        return if (hasUsefulData) {
            ReceiptScanResult.Success(draft)
        } else {
            ReceiptScanResult.Failure(ScannerErrorReason.NO_DATA_EXTRACTED)
        }
    }

    private fun parseJsonDraft(candidateText: String): ReceiptDraft? {
        val cleaned = stripCodeFences(candidateText)
        val jsonObject = try {
            json.parseToJsonElement(cleaned) as? JsonObject
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
        return jsonObject?.let { obj ->
            val rawAmount = (obj[FIELD_AMOUNT] as? JsonPrimitive)?.contentOrNull
            val rawDate = (obj[FIELD_DATE] as? JsonPrimitive)?.contentOrNull
            val rawConcept = (obj[FIELD_CONCEPT] as? JsonPrimitive)?.contentOrNull
            ReceiptDraft(
                amount = parsePositiveAmount(rawAmount),
                date = rawDate?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    runCatching { LocalDate.parse(it) }.getOrNull()
                },
                concept = rawConcept
                    ?.replace(WHITESPACE_REGEX, " ")
                    ?.trim()
                    ?.take(CaptureLimits.CONCEPT_MAX)
                    ?.ifEmpty { null },
                rawText = candidateText,
                source = ReceiptExtractionSource.GEMINI,
            )
        }
    }

    private fun stripCodeFences(rawText: String): String {
        val trimmed = rawText.trim()
        return if (trimmed.startsWith(CODE_FENCE)) {
            trimmed
                .removePrefix(CODE_FENCE)
                .removePrefix(JSON_FENCE_LANG)
                .removePrefix(JSON_FENCE_LANG_UPPER)
                .trimStart()
                .removeSuffix(CODE_FENCE)
                .trim()
        } else {
            trimmed
        }
    }

    private fun parsePositiveAmount(rawAmount: String?): BigDecimal? {
        val normalized = rawAmount
            ?.replace(",", "")
            ?.replace("$", "")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val parsed = normalized?.let { runCatching { BigDecimal(it) }.getOrNull() }
        return parsed?.takeIf { it > BigDecimal.ZERO }
    }

    @Serializable
    private data class GeminiResponseDto(
        val candidates: List<GeminiCandidateDto> = emptyList(),
    )

    @Serializable
    private data class GeminiCandidateDto(
        val content: GeminiContentDto? = null,
    )

    @Serializable
    private data class GeminiContentDto(
        val parts: List<GeminiPartDto> = emptyList(),
    )

    @Serializable
    private data class GeminiPartDto(
        val text: String? = null,
    )

    companion object {
        const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com"
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
        private const val PATH_API_VERSION = "v1beta"
        private const val PATH_MODELS = "models"
        private const val PATH_GENERATE_CONTENT_SUFFIX = ":generateContent"
        private const val QUERY_KEY = "key"
        private const val FIELD_CONTENTS = "contents"
        private const val FIELD_PARTS = "parts"
        private const val FIELD_TEXT = "text"
        private const val FIELD_INLINE_DATA = "inline_data"
        private const val FIELD_MIME_TYPE = "mime_type"
        private const val FIELD_DATA = "data"
        private const val FIELD_AMOUNT = "amount"
        private const val FIELD_DATE = "date"
        private const val FIELD_CONCEPT = "concept"
        private const val CODE_FENCE = "```"
        private const val JSON_FENCE_LANG = "json"
        private const val JSON_FENCE_LANG_UPPER = "JSON"
        private const val HTTP_SERVER_ERROR_START = 500
        private const val HTTP_SERVER_ERROR_END = 599
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val WHITESPACE_REGEX = Regex("""\s+""")
        private const val RECEIPT_EXTRACTION_PROMPT =
            "Extract receipt data and return only compact JSON " +
                """{"amount":"123.45","date":"YYYY-MM-DD","concept":"..."} """ +
                "using null for any field not present."
    }
}
