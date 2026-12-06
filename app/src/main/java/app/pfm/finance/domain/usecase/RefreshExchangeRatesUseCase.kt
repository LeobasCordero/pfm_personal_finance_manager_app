package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.ExchangeRateFetchResult
import app.pfm.finance.domain.model.ExchangeRateSnapshot
import app.pfm.finance.domain.model.OnlineErrorReason
import app.pfm.finance.domain.repository.ExchangeRateRepository
import app.pfm.finance.domain.repository.PreferencesRepository
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

class RefreshExchangeRatesUseCase @Inject constructor(
    private val exchangeRateRepository: ExchangeRateRepository,
    private val preferencesRepository: PreferencesRepository,
) {
    suspend operator fun invoke(now: Instant = Clock.System.now()): ExchangeRateFetchResult {
        val result = exchangeRateRepository.fetchLatestRates()
        return when {
            result !is ExchangeRateFetchResult.Success -> result
            !isValidSnapshot(result.snapshot) ->
                ExchangeRateFetchResult.Failure(OnlineErrorReason.INVALID_RESPONSE)
            else -> {
                val snapshot = result.snapshot
                val usdToMxnRate = BigDecimal.ONE.divide(
                    snapshot.usdPerMxn,
                    EXCHANGE_RATE_SCALE,
                    RoundingMode.HALF_UP,
                )
                preferencesRepository.updateExchangeRateSnapshot(
                    snapshot = snapshot,
                    usdToMxnRate = usdToMxnRate,
                    updatedAt = now,
                )
                ExchangeRateFetchResult.Success(snapshot)
            }
        }
    }

    private fun isValidSnapshot(snapshot: ExchangeRateSnapshot): Boolean =
        snapshot.base.equals(BASE_CURRENCY, ignoreCase = true) &&
            snapshot.usdPerMxn > BigDecimal.ZERO &&
            snapshot.jpyPerMxn > BigDecimal.ZERO &&
            snapshot.cadPerMxn > BigDecimal.ZERO

    companion object {
        private const val BASE_CURRENCY = "MXN"
        private const val EXCHANGE_RATE_SCALE = 4
    }
}
