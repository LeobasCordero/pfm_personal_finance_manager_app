package app.pfm.finance.data.remote

import app.pfm.finance.domain.model.ClosedEducationalCatalog
import app.pfm.finance.domain.model.EducationalArticle
import app.pfm.finance.domain.model.EducationalReadResult
import app.pfm.finance.domain.model.EducationalSource
import app.pfm.finance.domain.model.OnlineErrorReason
import app.pfm.finance.domain.repository.EducationalReaderRepository
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody

class AllowlistedEducationalReaderClient internal constructor(
    private val okHttpClient: OkHttpClient,
    private val allowedHosts: Set<String>,
    private val validateCatalogMembership: Boolean,
    private val nowProvider: () -> Instant,
) : EducationalReaderRepository {
    @Inject
    constructor(okHttpClient: OkHttpClient) : this(
        okHttpClient = okHttpClient,
        allowedHosts = ClosedEducationalCatalog.allowedHosts,
        validateCatalogMembership = true,
        nowProvider = { Clock.System.now() },
    )

    override suspend fun readSource(source: EducationalSource): EducationalReadResult {
        val parsedUrl = validateAndParseUrl(source)
            ?: return EducationalReadResult.Failure(OnlineErrorReason.NOT_ALLOWED)
        return withContext(Dispatchers.IO) {
            executeFetch(source = source, parsedUrl = parsedUrl)
        }
    }

    private fun validateAndParseUrl(source: EducationalSource): HttpUrl? {
        val catalogOk = !validateCatalogMembership || ClosedEducationalCatalog.isAllowedSource(source)
        val parsedUrl = source.url.toHttpUrlOrNull()
        val hostAllowed = parsedUrl != null &&
            parsedUrl.host in allowedHosts &&
            source.host == parsedUrl.host
        return if (catalogOk && hostAllowed) parsedUrl else null
    }

    private fun executeFetch(
        source: EducationalSource,
        parsedUrl: HttpUrl,
    ): EducationalReadResult {
        val request = Request.Builder()
            .url(parsedUrl)
            .header(HEADER_USER_AGENT, USER_AGENT)
            .get()
            .build()
        return try {
            okHttpClient.newCall(request).execute().use { response ->
                mapResponse(
                    source = source,
                    code = response.code,
                    isSuccessful = response.isSuccessful,
                    body = response.body,
                )
            }
        } catch (_: IOException) {
            EducationalReadResult.Failure(OnlineErrorReason.NETWORK)
        }
    }

    private fun mapResponse(
        source: EducationalSource,
        code: Int,
        isSuccessful: Boolean,
        body: ResponseBody?,
    ): EducationalReadResult = when {
        code in HTTP_SERVER_ERROR_START..HTTP_SERVER_ERROR_END ->
            EducationalReadResult.Failure(OnlineErrorReason.SERVICE_UNAVAILABLE)
        !isSuccessful || body == null ->
            EducationalReadResult.Failure(OnlineErrorReason.INVALID_RESPONSE)
        else -> parseArticle(source = source, html = readLimitedBody(body))
    }

    private fun parseArticle(
        source: EducationalSource,
        html: String,
    ): EducationalReadResult {
        val extracted = HtmlTextExtractor.extract(html)
        return if (extracted.excerpt.isBlank()) {
            EducationalReadResult.Failure(OnlineErrorReason.INVALID_RESPONSE)
        } else {
            val resolvedTitle = extracted.title.ifBlank { source.publisher }
            EducationalReadResult.Success(
                EducationalArticle(
                    sourceId = source.id,
                    url = source.url,
                    publisher = source.publisher,
                    title = resolvedTitle,
                    excerpt = extracted.excerpt,
                    fetchedAt = nowProvider(),
                ),
            )
        }
    }

    private fun readLimitedBody(body: ResponseBody): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(READ_BUFFER_BYTES)
        var remaining = MAX_BODY_BYTES
        body.byteStream().use { input ->
            while (remaining > 0) {
                val maxRead = minOf(buffer.size, remaining)
                val read = input.read(buffer, 0, maxRead)
                if (read <= 0) break
                output.write(buffer, 0, read)
                remaining -= read
            }
        }
        return output.toString(Charsets.UTF_8.name())
    }

    companion object {
        private const val HEADER_USER_AGENT = "User-Agent"
        private const val USER_AGENT = "PersonalFinancialManager/1.0"
        private const val MAX_BODY_BYTES = 256 * 1024
        private const val READ_BUFFER_BYTES = 8 * 1024
        private const val HTTP_SERVER_ERROR_START = 500
        private const val HTTP_SERVER_ERROR_END = 599
    }
}
