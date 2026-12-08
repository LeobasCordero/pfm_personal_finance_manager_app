package app.pfm.finance.domain.model

import app.pfm.finance.core.util.CurrencyCode
import java.math.BigDecimal
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

sealed interface ReportPeriod {
    val year: Int

    fun startDate(): LocalDate

    fun endDate(): LocalDate

    fun previous(): ReportPeriod

    fun next(): ReportPeriod

    fun fileSlug(): String

    data class Monthly(
        override val year: Int,
        val month: Int,
    ) : ReportPeriod {
        init {
            require(month in JANUARY..DECEMBER) { "Month must be between 1 and 12" }
        }

        override fun startDate(): LocalDate = LocalDate(year, month, FIRST_DAY)

        override fun endDate(): LocalDate =
            startDate().plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)

        override fun previous(): ReportPeriod = if (month == JANUARY) {
            Monthly(year = year - 1, month = DECEMBER)
        } else {
            Monthly(year = year, month = month - 1)
        }

        override fun next(): ReportPeriod = if (month == DECEMBER) {
            Monthly(year = year + 1, month = JANUARY)
        } else {
            Monthly(year = year, month = month + 1)
        }

        override fun fileSlug(): String =
            "${year.toString().padStart(YEAR_PAD_LENGTH, '0')}-${month.toString().padStart(MONTH_PAD_LENGTH, '0')}"
    }

    data class Annual(
        override val year: Int,
    ) : ReportPeriod {
        override fun startDate(): LocalDate = LocalDate(year, JANUARY, FIRST_DAY)

        override fun endDate(): LocalDate = LocalDate(year, DECEMBER, LAST_DAY_OF_DECEMBER)

        override fun previous(): ReportPeriod = Annual(year = year - 1)

        override fun next(): ReportPeriod = Annual(year = year + 1)

        override fun fileSlug(): String = year.toString().padStart(YEAR_PAD_LENGTH, '0')
    }

    private companion object {
        const val JANUARY = 1
        const val DECEMBER = 12
        const val FIRST_DAY = 1
        const val LAST_DAY_OF_DECEMBER = 31
        const val YEAR_PAD_LENGTH = 4
        const val MONTH_PAD_LENGTH = 2
    }
}

data class ReportMovementRow(
    val id: Long,
    val date: LocalDate,
    val type: TransactionType,
    val accountName: String,
    val targetAccountName: String?,
    val categoryName: String,
    val concept: String,
    val amount: BigDecimal,
    val currency: CurrencyCode,
    val amountMxn: BigDecimal,
)

enum class HealthTipSeverity {
    POSITIVE,
    ADVISORY,
    WARNING,
}

sealed interface MonthlyHealthTip {
    val severity: HealthTipSeverity

    data class DeficitSpending(
        val deficitMxn: BigDecimal,
        val topCategoryName: String?,
        val topCategorySharePercent: Int?,
    ) : MonthlyHealthTip {
        override val severity: HealthTipSeverity = HealthTipSeverity.WARNING
    }

    data class HighCategoryConcentration(
        val categoryName: String,
        val sharePercent: Int,
        val amountMxn: BigDecimal,
    ) : MonthlyHealthTip {
        override val severity: HealthTipSeverity = HealthTipSeverity.ADVISORY
    }

    data class HighDebtLoad(
        val debtMxn: BigDecimal,
        val liquidityMxn: BigDecimal,
    ) : MonthlyHealthTip {
        override val severity: HealthTipSeverity = HealthTipSeverity.WARNING
    }

    data class LowSavingsRate(
        val currentRatePercent: Int,
        val suggestedSavingsMxn: BigDecimal,
    ) : MonthlyHealthTip {
        override val severity: HealthTipSeverity = HealthTipSeverity.ADVISORY
    }

    data class HealthySurplusForGoals(
        val surplusMxn: BigDecimal,
        val activeGoalsCount: Int,
    ) : MonthlyHealthTip {
        override val severity: HealthTipSeverity = HealthTipSeverity.POSITIVE
    }

    data class StrongFinancialHealth(
        val savingsRatePercent: Int,
    ) : MonthlyHealthTip {
        override val severity: HealthTipSeverity = HealthTipSeverity.POSITIVE
    }

    data object NoMonthlyMovements : MonthlyHealthTip {
        override val severity: HealthTipSeverity = HealthTipSeverity.ADVISORY
    }
}

data class FinancialReport(
    val period: ReportPeriod,
    val totalIncomeMxn: BigDecimal,
    val totalExpenseMxn: BigDecimal,
    val netPeriodMxn: BigDecimal,
    val totalLiquidityMxn: BigDecimal,
    val totalDebtMxn: BigDecimal,
    val usdExchangeRate: BigDecimal,
    val expenseByCategory: List<CategorySpending>,
    val activeAccounts: List<Account>,
    val movements: List<ReportMovementRow>,
    val healthTips: List<MonthlyHealthTip> = emptyList(),
)
