package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategorySpending
import app.pfm.finance.domain.model.SavingsSuggestionSummary
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionFilter
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.CategoryRepository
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

class GenerateSavingsSuggestionsUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val preferencesRepository: PreferencesRepository,
) {
    operator fun invoke(
        today: LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault()),
    ): Flow<SavingsSuggestionSummary> {
        val monthStart = LocalDate(today.year, today.monthNumber, 1)
        val monthEnd = monthStart.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
        val currentMonth = YearMonthKey(year = today.year, month = today.monthNumber)
        val monthFilter = TransactionFilter(startDate = monthStart, endDate = monthEnd)

        return combine(
            accountRepository.observeActiveAccounts(),
            categoryRepository.observeActiveCategories(),
            transactionRepository.observeFiltered(monthFilter),
            preferencesRepository.observePreferences(),
        ) { activeAccounts, categories, monthTransactions, preferences ->
            buildSummary(
                currentMonth = currentMonth,
                activeAccounts = activeAccounts,
                categories = categories,
                monthTransactions = monthTransactions,
                preferences = preferences,
            )
        }
    }

    private fun buildSummary(
        currentMonth: YearMonthKey,
        activeAccounts: List<Account>,
        categories: List<Category>,
        monthTransactions: List<Transaction>,
        preferences: AppPreferences,
    ): SavingsSuggestionSummary {
        val usdRate = preferences.usdToMxnRate
        val accountsById = activeAccounts.associateBy { it.id }
        val categoryNames = categories.associate { it.id to it.name }

        val expensesByCategory = mutableMapOf<Long, BigDecimal>()
        var monthlyExpenses = ZERO_MXN
        for (transaction in monthTransactions) {
            if (transaction.type == TransactionType.EXPENSE) {
                val currency = accountsById[transaction.accountId]?.currency ?: CurrencyCode.MXN
                val amountMxn = toMxn(transaction.amount, currency, usdRate)
                monthlyExpenses = monthlyExpenses.add(amountMxn)
                val previous = expensesByCategory[transaction.categoryId] ?: ZERO_MXN
                expensesByCategory[transaction.categoryId] = previous.add(amountMxn)
            }
        }

        val totalMinimumPayments = sumMinimumPayments(activeAccounts, usdRate)
        val monthlyIncome = preferences.monthlyIncome.setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val scaledExpenses = monthlyExpenses.setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val viableSavings = monthlyIncome
            .subtract(scaledExpenses)
            .subtract(totalMinimumPayments)
            .coerceAtLeast(ZERO_MXN)
            .setScale(MXN_SCALE, RoundingMode.HALF_UP)

        val topCategories = buildCategoryBreakdown(
            expensesByCategory = expensesByCategory,
            categoryNames = categoryNames,
            totalExpensesMxn = scaledExpenses,
        )

        return SavingsSuggestionSummary(
            currentMonth = currentMonth,
            monthlyIncomeMxn = monthlyIncome,
            monthlyExpensesMxn = scaledExpenses,
            totalMinimumPaymentsMxn = totalMinimumPayments,
            viableSavingsMxn = viableSavings,
            isIncomeConfigured = preferences.monthlyIncome > BigDecimal.ZERO,
            topExpenseCategories = topCategories,
        )
    }

    private fun sumMinimumPayments(
        activeAccounts: List<Account>,
        usdRate: BigDecimal,
    ): BigDecimal {
        var total = ZERO_MXN
        for (account in activeAccounts) {
            val minPayment = account.minimumMonthlyPayment
            if (account.type.isLiability && account.currentDebt > BigDecimal.ZERO && minPayment != null) {
                total = total.add(toMxn(minPayment, account.currency, usdRate))
            }
        }
        return total.setScale(MXN_SCALE, RoundingMode.HALF_UP)
    }

    private fun buildCategoryBreakdown(
        expensesByCategory: Map<Long, BigDecimal>,
        categoryNames: Map<Long, String>,
        totalExpensesMxn: BigDecimal,
    ): List<CategorySpending> = expensesByCategory
        .entries
        .sortedWith(
            compareByDescending<Map.Entry<Long, BigDecimal>> { it.value }
                .thenBy { it.key },
        )
        .map { (categoryId, amount) ->
            val scaledAmount = amount.setScale(MXN_SCALE, RoundingMode.HALF_UP)
            val sharePercent = if (totalExpensesMxn > BigDecimal.ZERO) {
                scaledAmount
                    .multiply(HUNDRED)
                    .divide(totalExpensesMxn, 0, RoundingMode.HALF_UP)
                    .toInt()
                    .coerceIn(0, MAX_PERCENT)
            } else {
                0
            }
            CategorySpending(
                categoryId = categoryId,
                categoryName = categoryNames[categoryId].orEmpty(),
                amountMxn = scaledAmount,
                sharePercent = sharePercent,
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
        const val MAX_PERCENT = 100
        val MXN_SCALE: Int = CurrencyCode.MXN.minorUnitScale
        val ZERO_MXN: BigDecimal = BigDecimal.ZERO.setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val HUNDRED: BigDecimal = BigDecimal(MAX_PERCENT)
    }
}
