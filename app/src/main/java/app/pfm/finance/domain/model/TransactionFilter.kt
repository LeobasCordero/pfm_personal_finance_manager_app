package app.pfm.finance.domain.model

import app.pfm.finance.core.util.CurrencyCode
import java.math.BigDecimal
import kotlinx.datetime.LocalDate

data class TransactionFilter(
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val accountId: Long? = null,
    val categoryId: Long? = null,
    val type: TransactionType? = null,
    val minAmount: BigDecimal? = null,
    val maxAmount: BigDecimal? = null,
    val conceptQuery: String? = null,
    val currencyForAmountRange: CurrencyCode = CurrencyCode.MXN,
)
