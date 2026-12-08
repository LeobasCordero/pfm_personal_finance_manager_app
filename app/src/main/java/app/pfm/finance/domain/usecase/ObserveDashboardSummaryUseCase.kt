package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.DashboardSummary
import app.pfm.finance.domain.model.LiabilityPaymentSummary
import app.pfm.finance.domain.model.MinimumPaymentStatus
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionFilter
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.TransferLeg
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
                    convertToMxn(account.currentBalance, account.currency, preferences),
                )

                AccountType.CREDIT_CARD,
                AccountType.LOAN,
                AccountType.MORTGAGE,
                -> totalDebt = totalDebt.add(
                    convertToMxn(account.currentDebt, account.currency, preferences),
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
                        monthlyIncome = monthlyIncome.add(
                            convertToMxn(transaction.amount, currency, preferences),
                        )
                    }
                }

                TransactionType.EXPENSE -> {
                    monthlyExpense = monthlyExpense.add(
                        convertToMxn(transaction.amount, currency, preferences),
                    )
                }

                TransactionType.TRANSFER,
                TransactionType.SAVINGS,
                -> Unit
            }
        }

        val liabilityPayments = computeLiabilityPayments(activeAccounts, monthTransactions)

        return DashboardSummary(
            totalLiquidityMxn = totalLiquidity.setScale(MXN_SCALE, RoundingMode.HALF_UP),
            totalDebtMxn = totalDebt.setScale(MXN_SCALE, RoundingMode.HALF_UP),
            netBalanceMxn = totalLiquidity.subtract(totalDebt).setScale(MXN_SCALE, RoundingMode.HALF_UP),
            monthlyIncomeMxn = monthlyIncome.setScale(MXN_SCALE, RoundingMode.HALF_UP),
            monthlyExpenseMxn = monthlyExpense.setScale(MXN_SCALE, RoundingMode.HALF_UP),
            usdExchangeRate = usdRate,
            activeAccounts = activeAccounts,
            currentMonth = currentMonth,
            liabilityPayments = liabilityPayments,
        )
    }

    private fun computeLiabilityPayments(
        activeAccounts: List<Account>,
        monthTransactions: List<Transaction>,
    ): Map<Long, LiabilityPaymentSummary> = activeAccounts
        .filter { it.type.isLiability }
        .associate { account ->
            val paid = monthTransactions
                .filter { tx -> isPaymentTowardAccount(tx, account.id) }
                .fold(BigDecimal.ZERO) { acc, tx -> acc.add(tx.amount) }
                .setScale(account.currency.minorUnitScale, RoundingMode.HALF_UP)
            val status = resolveMinimumPaymentStatus(account, paid)
            account.id to LiabilityPaymentSummary(paidThisMonth = paid, status = status)
        }

    private fun isPaymentTowardAccount(transaction: Transaction, accountId: Long): Boolean = when {
        transaction.type == TransactionType.INCOME && transaction.accountId == accountId -> true
        transaction.type == TransactionType.TRANSFER &&
            transaction.transferLeg == TransferLeg.INFLOW &&
            transaction.accountId == accountId -> true
        transaction.type == TransactionType.TRANSFER &&
            transaction.transferLeg == null &&
            transaction.targetAccountId == accountId -> true
        else -> false
    }

    private fun resolveMinimumPaymentStatus(
        account: Account,
        paid: BigDecimal,
    ): MinimumPaymentStatus? {
        val minPay = account.minimumMonthlyPayment?.takeIf { it > BigDecimal.ZERO }
        val noInterest = account.noInterestPayment?.takeIf { it > BigDecimal.ZERO }
        val fullTarget = noInterest ?: minPay ?: return null
        return when {
            paid <= BigDecimal.ZERO -> MinimumPaymentStatus.UNPAID
            paid >= fullTarget -> MinimumPaymentStatus.PAID_NO_INTEREST
            else -> MinimumPaymentStatus.PARTIAL
        }
    }

    private companion object {
        val MXN_SCALE: Int = CurrencyCode.MXN.minorUnitScale
        val ZERO_MXN: BigDecimal = BigDecimal.ZERO.setScale(MXN_SCALE, RoundingMode.HALF_UP)
    }
}
