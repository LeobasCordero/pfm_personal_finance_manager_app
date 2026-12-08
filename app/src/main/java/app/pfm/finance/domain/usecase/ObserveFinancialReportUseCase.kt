package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategorySpending
import app.pfm.finance.domain.model.FinancialReport
import app.pfm.finance.domain.model.ReportMovementRow
import app.pfm.finance.domain.model.ReportPeriod
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionFilter
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.CategoryRepository
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.domain.repository.SavingsGoalRepository
import app.pfm.finance.domain.repository.TransactionRepository
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

class ObserveFinancialReportUseCase private constructor(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val preferencesRepository: PreferencesRepository,
    private val savingsGoalRepository: SavingsGoalRepository?,
    private val generateMonthlyHealthTipsUseCase: GenerateMonthlyHealthTipsUseCase,
    @Suppress("UnusedPrivateProperty") marker: Unit,
) {
    @Inject
    constructor(
        accountRepository: AccountRepository,
        categoryRepository: CategoryRepository,
        transactionRepository: TransactionRepository,
        preferencesRepository: PreferencesRepository,
        savingsGoalRepository: SavingsGoalRepository,
        generateMonthlyHealthTipsUseCase: GenerateMonthlyHealthTipsUseCase,
    ) : this(
        accountRepository = accountRepository,
        categoryRepository = categoryRepository,
        transactionRepository = transactionRepository,
        preferencesRepository = preferencesRepository,
        savingsGoalRepository = savingsGoalRepository,
        generateMonthlyHealthTipsUseCase = generateMonthlyHealthTipsUseCase,
        marker = Unit,
    )

    internal constructor(
        accountRepository: AccountRepository,
        categoryRepository: CategoryRepository,
        transactionRepository: TransactionRepository,
        preferencesRepository: PreferencesRepository,
    ) : this(
        accountRepository = accountRepository,
        categoryRepository = categoryRepository,
        transactionRepository = transactionRepository,
        preferencesRepository = preferencesRepository,
        savingsGoalRepository = null,
        generateMonthlyHealthTipsUseCase = GenerateMonthlyHealthTipsUseCase(),
        marker = Unit,
    )

    operator fun invoke(period: ReportPeriod): Flow<FinancialReport> {
        val filter = TransactionFilter(
            startDate = period.startDate(),
            endDate = period.endDate(),
        )
        val activeGoalsFlow = savingsGoalRepository?.observeActiveGoals() ?: flowOf(emptyList())
        return combine(
            accountRepository.observeAllAccounts(),
            categoryRepository.observeActiveCategories(),
            transactionRepository.observeFiltered(filter),
            preferencesRepository.observePreferences(),
            activeGoalsFlow,
        ) { allAccounts, categories, transactions, preferences, activeGoals ->
            buildReport(
                period = period,
                allAccounts = allAccounts,
                categories = categories,
                transactions = transactions,
                preferences = preferences,
                activeGoalsCount = activeGoals.size,
            )
        }
    }

    @Suppress("LongParameterList")
    private fun buildReport(
        period: ReportPeriod,
        allAccounts: List<Account>,
        categories: List<Category>,
        transactions: List<Transaction>,
        preferences: AppPreferences,
        activeGoalsCount: Int,
    ): FinancialReport {
        val usdRate = preferences.usdToMxnRate
        val activeAccounts = allAccounts.filter { it.isActive }
        val (totalLiquidity, totalDebt) = computeAccountTotals(activeAccounts, preferences)

        val accountsById = allAccounts.associateBy { it.id }
        val categoryNames = categories.associate { it.id to it.name }
        val aggregation = aggregateMovements(
            transactions = transactions,
            accountsById = accountsById,
            categoryNames = categoryNames,
            preferences = preferences,
        )

        val scaledIncome = aggregation.totalIncomeMxn.setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val scaledExpense = aggregation.totalExpenseMxn.setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val netPeriod = scaledIncome.subtract(scaledExpense).setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val expenseByCategory = buildCategoryBreakdown(
            expensesByCategory = aggregation.expensesByCategory,
            categoryNames = categoryNames,
            totalExpensesMxn = scaledExpense,
        )

        val healthTips = if (period is ReportPeriod.Monthly) {
            generateMonthlyHealthTipsUseCase(
                totalIncomeMxn = scaledIncome,
                totalExpenseMxn = scaledExpense,
                totalLiquidityMxn = totalLiquidity,
                totalDebtMxn = totalDebt,
                expenseByCategory = expenseByCategory,
                activeGoalsCount = activeGoalsCount,
            )
        } else {
            emptyList()
        }

        return FinancialReport(
            period = period,
            totalIncomeMxn = scaledIncome,
            totalExpenseMxn = scaledExpense,
            netPeriodMxn = netPeriod,
            totalLiquidityMxn = totalLiquidity,
            totalDebtMxn = totalDebt,
            usdExchangeRate = usdRate,
            expenseByCategory = expenseByCategory,
            activeAccounts = activeAccounts,
            movements = aggregation.rows,
            healthTips = healthTips,
        )
    }

    private fun computeAccountTotals(
        activeAccounts: List<Account>,
        preferences: AppPreferences,
    ): Pair<BigDecimal, BigDecimal> {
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
        return totalLiquidity.setScale(MXN_SCALE, RoundingMode.HALF_UP) to
            totalDebt.setScale(MXN_SCALE, RoundingMode.HALF_UP)
    }

    private fun aggregateMovements(
        transactions: List<Transaction>,
        accountsById: Map<Long, Account>,
        categoryNames: Map<Long, String>,
        preferences: AppPreferences,
    ): MovementAggregation {
        var totalIncome = ZERO_MXN
        var totalExpense = ZERO_MXN
        val expensesByCategory = mutableMapOf<Long, BigDecimal>()
        val rows = ArrayList<ReportMovementRow>(transactions.size)

        for (transaction in transactions) {
            val sourceAccount = accountsById[transaction.accountId]
            val currency = sourceAccount?.currency ?: CurrencyCode.MXN
            val amountMxn = convertToMxn(transaction.amount, currency, preferences)
            val categoryName = categoryNames[transaction.categoryId].orEmpty()
            val targetAccountName = transaction.targetAccountId?.let { accountsById[it]?.name }

            when (transaction.type) {
                TransactionType.INCOME -> {
                    if (transaction.isOperatingIncome) {
                        totalIncome = totalIncome.add(amountMxn)
                    }
                }

                TransactionType.EXPENSE -> {
                    totalExpense = totalExpense.add(amountMxn)
                    val previous = expensesByCategory[transaction.categoryId] ?: ZERO_MXN
                    expensesByCategory[transaction.categoryId] = previous.add(amountMxn)
                }

                TransactionType.TRANSFER,
                TransactionType.SAVINGS,
                -> Unit
            }

            rows += ReportMovementRow(
                id = transaction.id,
                date = transaction.date,
                type = transaction.type,
                accountName = sourceAccount?.name.orEmpty(),
                targetAccountName = targetAccountName,
                categoryName = categoryName,
                concept = transaction.concept,
                amount = transaction.amount.setScale(currency.minorUnitScale, RoundingMode.HALF_UP),
                currency = currency,
                amountMxn = amountMxn,
            )
        }

        return MovementAggregation(
            totalIncomeMxn = totalIncome,
            totalExpenseMxn = totalExpense,
            expensesByCategory = expensesByCategory,
            rows = rows,
        )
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

    private data class MovementAggregation(
        val totalIncomeMxn: BigDecimal,
        val totalExpenseMxn: BigDecimal,
        val expensesByCategory: Map<Long, BigDecimal>,
        val rows: List<ReportMovementRow>,
    )

    private companion object {
        const val MAX_PERCENT = 100
        val MXN_SCALE: Int = CurrencyCode.MXN.minorUnitScale
        val ZERO_MXN: BigDecimal = BigDecimal.ZERO.setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val HUNDRED: BigDecimal = BigDecimal(MAX_PERCENT)
    }
}
