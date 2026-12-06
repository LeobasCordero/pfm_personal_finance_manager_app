package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.DashboardSummary
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionFilter
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.domain.repository.TransactionRepository
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

class ObserveDashboardSummaryUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    private val preferencesRepository: PreferencesRepository,
) {
    operator fun invoke(
        today: LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault()),
    ): Flow<DashboardSummary> {
        val monthStart = LocalDate(today.year, today.monthNumber, 1)
        val monthEnd = monthStart.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
        val currentMonth = YearMonthKey(year = today.year, month = today.monthNumber)
        val monthFilter = TransactionFilter(startDate = monthStart, endDate = monthEnd)

        return combine(
            accountRepository.observeActiveAccounts(),
            transactionRepository.observeFiltered(monthFilter),
            preferencesRepository.observePreferences(),
        ) { activeAccounts, monthTransactions, preferences ->
            buildSummary(
                activeAccounts = activeAccounts,
                monthTransactions = monthTransactions,
                preferences = preferences,
                currentMonth = currentMonth,
            )
        }
    }

    private fun buildSummary(
        activeAccounts: List<Account>,
        monthTransactions: List<Transaction>,
        preferences: AppPreferences,
        currentMonth: YearMonthKey,
    ): DashboardSummary {
        val usdRate = preferences.usdToMxnRate
        val accountsById = activeAccounts.associateBy { it.id }

        var totalLiquidity = ZERO_MXN
        var totalDebt = ZERO_MXN
        for (account in activeAccounts) {
            when (account.type) {
                AccountType.DEBIT,
                AccountType.CASH,
                AccountType.INVESTMENT,
                -> totalLiquidity = totalLiquidity.add(
                    toMxn(account.currentBalance, account.currency, usdRate),
                )

                AccountType.CREDIT_CARD,
                AccountType.LOAN,
                AccountType.MORTGAGE,
                -> totalDebt = totalDebt.add(
                    toMxn(account.currentDebt, account.currency, usdRate),
                )
            }
        }

        var monthlyIncome = ZERO_MXN
        var monthlyExpense = ZERO_MXN
        for (transaction in monthTransactions) {
            val currency = accountsById[transaction.accountId]?.currency ?: CurrencyCode.MXN
            when (transaction.type) {
                TransactionType.INCOME -> {
                    if (transaction.isOperatingIncome) {
                        monthlyIncome = monthlyIncome.add(toMxn(transaction.amount, currency, usdRate))
                    }
                }

                TransactionType.EXPENSE -> {
                    monthlyExpense = monthlyExpense.add(toMxn(transaction.amount, currency, usdRate))
                }

                TransactionType.TRANSFER -> Unit
            }
        }

        return DashboardSummary(
            totalLiquidityMxn = totalLiquidity.setScale(MXN_SCALE, RoundingMode.HALF_UP),
            totalDebtMxn = totalDebt.setScale(MXN_SCALE, RoundingMode.HALF_UP),
            netBalanceMxn = totalLiquidity.subtract(totalDebt).setScale(MXN_SCALE, RoundingMode.HALF_UP),
            monthlyIncomeMxn = monthlyIncome.setScale(MXN_SCALE, RoundingMode.HALF_UP),
            monthlyExpenseMxn = monthlyExpense.setScale(MXN_SCALE, RoundingMode.HALF_UP),
            usdExchangeRate = usdRate,
            activeAccounts = activeAccounts,
            currentMonth = currentMonth,
        )
    }

    private fun toMxn(
        amount: BigDecimal,
        currency: CurrencyCode,
        usdExchangeRate: BigDecimal,
    ): BigDecimal = when (currency) {
        CurrencyCode.USD -> amount.multiply(usdExchangeRate).setScale(MXN_SCALE, RoundingMode.HALF_UP)
        else -> amount.setScale(MXN_SCALE, RoundingMode.HALF_UP)
    }

    private companion object {
        val MXN_SCALE: Int = CurrencyCode.MXN.minorUnitScale
        val ZERO_MXN: BigDecimal = BigDecimal.ZERO.setScale(MXN_SCALE, RoundingMode.HALF_UP)
    }
}
