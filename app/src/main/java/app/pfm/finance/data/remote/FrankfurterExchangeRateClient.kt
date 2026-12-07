package app.pfm.finance.data.remote

import app.pfm.finance.domain.model.ExchangeRateFetchResult
import app.pfm.finance.domain.model.ExchangeRateSnapshot
import app.pfm.finance.domain.model.OnlineErrorReason
import app.pfm.finance.domain.repository.ExchangeRateRepository
import java.io.IOException
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

class FrankfurterExchangeRateClient internal constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val baseUrl: String,
) : ExchangeRateRepository {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        json: Json,
    ) : this(
        okHttpClient = okHttpClient,
        json = json,
        baseUrl = FRANKFURTER_BASE_URL,
    )

    override suspend fun fetchLatestRates(): ExchangeRateFetchResult = withContext(Dispatchers.IO) {
        val url = buildLatestRatesUrl()
            ?: return@withContext ExchangeRateFetchResult.Failure(OnlineErrorReason.INVALID_RESPONSE)
        val request = Request.Builder()
            .url(url)
            .get()
            .build()
        try {
            okHttpClient.newCall(request).execute().use { response ->
                mapResponse(code = response.code, isSuccessful = response.isSuccessful, body = response.body?.string())
            }
        } catch (_: IOException) {
            ExchangeRateFetchResult.Failure(OnlineErrorReason.NETWORK)
        }
    }

    private fun buildLatestRatesUrl() =
        baseUrl.toHttpUrlOrNull()
            ?.newBuilder()
            ?.addPathSegment(PATH_LATEST)
            ?.addQueryParameter(QUERY_FROM, BASE_CURRENCY)
            ?.addEncodedQueryParameter(QUERY_TO, TARGET_CURRENCIES)
            ?.build()

    private fun mapResponse(
        code: Int,
        isSuccessful: Boolean,
        body: String?,
    ): ExchangeRateFetchResult = when {
        code in HTTP_SERVER_ERROR_START..HTTP_SERVER_ERROR_END ->
            ExchangeRateFetchResult.Failure(OnlineErrorReason.SERVICE_UNAVAILABLE)
        !isSuccessful || body.isNullOrBlank() ->
            ExchangeRateFetchResult.Failure(OnlineErrorReason.INVALID_RESPONSE)
        else -> parsePayload(body)
    }

    private fun parsePayload(body: String): ExchangeRateFetchResult {
        val dto = try {
            json.decodeFromString<FrankfurterResponseDto>(body)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
        val snapshot = dto?.toSnapshotOrNull()
        return if (snapshot != null) {
            ExchangeRateFetchResult.Success(snapshot)
        } else {
            ExchangeRateFetchResult.Failure(OnlineErrorReason.INVALID_RESPONSE)
        }
    }

    private fun FrankfurterResponseDto.toSnapshotOrNull(): ExchangeRateSnapshot? {
        val parsedDate = runCatching { LocalDate.parse(date) }.getOrNull()
        val usdRate = rates[CURRENCY_USD]?.takeIf { it.isFinite() && it > MIN_RATE }
        val jpyRate = rates[CURRENCY_JPY]?.takeIf { it.isFinite() && it > MIN_RATE }
        val cadRate = rates[CURRENCY_CAD]?.takeIf { it.isFinite() && it > MIN_RATE }
        val hkdRate = rates[CURRENCY_HKD]?.takeIf { it.isFinite() && it > MIN_RATE }
        val sgdRate = rates[CURRENCY_SGD]?.takeIf { it.isFinite() && it > MIN_RATE }
        val isValid = base.isNotBlank() && parsedDate != null && usdRate != null
        return if (isValid) {
            ExchangeRateSnapshot(
                base = base,
                date = parsedDate,
                usdPerMxn = BigDecimal.valueOf(usdRate),
                jpyPerMxn = jpyRate?.let { BigDecimal.valueOf(it) },
                cadPerMxn = cadRate?.let { BigDecimal.valueOf(it) },
                hkdPerMxn = hkdRate?.let { BigDecimal.valueOf(it) },
                sgdPerMxn = sgdRate?.let { BigDecimal.valueOf(it) },
            )
        } else {
            null
        }
    }

    @Serializable
    private data class FrankfurterResponseDto(
        val base: String = "",
        val date: String = "",
        val rates: Map<String, Double> = emptyMap(),
    )

    companion object {
        const val FRANKFURTER_BASE_URL = "https://api.frankfurter.app"
        private const val PATH_LATEST = "latest"
        private const val QUERY_FROM = "from"
        private const val QUERY_TO = "to"
        private const val BASE_CURRENCY = "MXN"
        private const val CURRENCY_USD = "USD"
        private const val CURRENCY_JPY = "JPY"
        private const val CURRENCY_CAD = "CAD"
        private const val CURRENCY_HKD = "HKD"
        private const val CURRENCY_SGD = "SGD"
        private const val TARGET_CURRENCIES = "USD,JPY,CAD,HKD,SGD"
        private const val HTTP_SERVER_ERROR_START = 500
        private const val HTTP_SERVER_ERROR_END = 599
        private const val MIN_RATE = 0.0
    }
}
