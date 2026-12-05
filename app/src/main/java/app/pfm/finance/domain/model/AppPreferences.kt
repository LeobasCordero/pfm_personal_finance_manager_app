package app.pfm.finance.domain.model

import java.math.BigDecimal
import kotlinx.datetime.Instant

data class AppPreferences(
    val themeMode: AppThemeMode = AppThemeMode.PAPER,
    val monthlyIncome: BigDecimal = BigDecimal.ZERO,
    val usdToMxnRate: BigDecimal = DEFAULT_USD_TO_MXN_RATE,
    val lastExchangeRateUpdate: Instant? = null,
    val lastReconciledMonth: YearMonthKey? = null,
) {
    companion object {
        val DEFAULT_USD_TO_MXN_RATE: BigDecimal = BigDecimal("20.00")
    }
}
