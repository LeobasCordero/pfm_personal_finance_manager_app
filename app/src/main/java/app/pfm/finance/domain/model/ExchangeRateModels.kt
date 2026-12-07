package app.pfm.finance.domain.model

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

enum class OnlineErrorReason {
    NETWORK,
    SERVICE_UNAVAILABLE,
    INVALID_RESPONSE,
    NOT_ALLOWED,
}

data class ExchangeRateSnapshot(
    val base: String,
    val date: LocalDate,
    val usdPerMxn: BigDecimal,
    val jpyPerMxn: BigDecimal? = null,
    val cadPerMxn: BigDecimal? = null,
    val hkdPerMxn: BigDecimal? = null,
    val sgdPerMxn: BigDecimal? = null,
)

sealed interface ExchangeRateFetchResult {
    data class Success(val snapshot: ExchangeRateSnapshot) : ExchangeRateFetchResult
    data class Failure(val reason: OnlineErrorReason) : ExchangeRateFetchResult
}
