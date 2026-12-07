package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.ExchangeRateFetchResult
import app.pfm.finance.domain.model.ExchangeRateSnapshot
import app.pfm.finance.domain.model.OnlineErrorReason
import app.pfm.finance.domain.repository.ExchangeRateRepository
import app.pfm.finance.domain.repository.PreferencesRepository
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

class RefreshExchangeRatesUseCase @Inject constructor(
    private val exchangeRateRepository: ExchangeRateRepository,
    private val preferencesRepository: PreferencesRepository,
) {
    suspend operator fun invoke(
        now: Instant = Clock.System.now(),
        forceSecondary: Boolean = false,
    ): ExchangeRateFetchResult {
        val today = now.toLocalDateTime(TimeZone.currentSystemDefault()).date
        val currentPrefs = preferencesRepository.observePreferences().first()
        val result = exchangeRateRepository.fetchLatestRates()
        return when {
            result !is ExchangeRateFetchResult.Success -> result
            !isValidSnapshot(result.snapshot) ->
                ExchangeRateFetchResult.Failure(OnlineErrorReason.INVALID_RESPONSE)
            else -> {
                val incoming = result.snapshot
                val skipSecondaryToday = !forceSecondary &&
                    currentPrefs.secondaryRatesLastAttemptDate == today
                val effectiveSnapshot = if (skipSecondaryToday) {
                    incoming.copy(
                        jpyPerMxn = currentPrefs.jpyPerMxn,
                        cadPerMxn = currentPrefs.cadPerMxn,
                        hkdPerMxn = currentPrefs.hkdPerMxn,
                        sgdPerMxn = currentPrefs.sgdPerMxn,
                    )
                } else {
                    incoming
                }
                val usdToMxnRate = BigDecimal.ONE.divide(
                    effectiveSnapshot.usdPerMxn,
                    EXCHANGE_RATE_SCALE,
                    RoundingMode.HALF_UP,
                )
                val secondaryAttemptDate = if (!skipSecondaryToday && hasMissingSecondary(incoming)) {
                    today
                } else {
                    currentPrefs.secondaryRatesLastAttemptDate
                }
                preferencesRepository.updateExchangeRateSnapshot(
                    snapshot = effectiveSnapshot,
                    usdToMxnRate = usdToMxnRate,
                    updatedAt = now,
                    secondaryAttemptDate = secondaryAttemptDate,
                )
                ExchangeRateFetchResult.Success(effectiveSnapshot)
            }
        }
    }

    private fun isValidSnapshot(snapshot: ExchangeRateSnapshot): Boolean =
        snapshot.base.equals(BASE_CURRENCY, ignoreCase = true) &&
            snapshot.usdPerMxn > BigDecimal.ZERO &&
            isPositiveOrNull(snapshot.jpyPerMxn) &&
            isPositiveOrNull(snapshot.cadPerMxn) &&
            isPositiveOrNull(snapshot.hkdPerMxn) &&
            isPositiveOrNull(snapshot.sgdPerMxn)

    private fun isPositiveOrNull(value: BigDecimal?): Boolean =
        value == null || value > BigDecimal.ZERO

    private fun hasMissingSecondary(snapshot: ExchangeRateSnapshot): Boolean =
        snapshot.jpyPerMxn == null ||
            snapshot.cadPerMxn == null ||
            snapshot.hkdPerMxn == null ||
            snapshot.sgdPerMxn == null

    companion object {
        private const val BASE_CURRENCY = "MXN"
        private const val EXCHANGE_RATE_SCALE = 4
    }
}
