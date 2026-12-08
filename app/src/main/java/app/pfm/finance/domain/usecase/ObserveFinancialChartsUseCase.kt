package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.BalanceVsDebtPoint
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryExpensePoint
import app.pfm.finance.domain.model.ChartRange
import app.pfm.finance.domain.model.DailyCashFlowPoint
import app.pfm.finance.domain.model.FinancialChartsData
import app.pfm.finance.domain.model.FinancialProjection
import app.pfm.finance.domain.model.MonthlyCashFlowPoint
import app.pfm.finance.domain.model.ProjectionMonthPoint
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
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

class ObserveFinancialChartsUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val preferencesRepository: PreferencesRepository,
) {
    operator fun invoke(
        range: ChartRange,
        referenceMonth: YearMonthKey,
    ): Flow<FinancialChartsData> {
        val referenceMonthStart = LocalDate(referenceMonth.year, referenceMonth.month, 1)
        val rangeStartDate = referenceMonthStart.minus(range.monthCount - 1, DateTimeUnit.MONTH)
        val rangeEndDate = referenceMonthStart.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
        val months = buildMonths(rangeStartDate, range.monthCount)
        val filter = TransactionFilter(
            startDate = rangeStartDate,
            endDate = rangeEndDate,
        )

        return combine(
            accountRepository.observeAllAccounts(),
            transactionRepository.observeFiltered(filter),
            transactionRepository.observeFiltered(TransactionFilter()),
            categoryRepository.observeActiveCategories(),
            preferencesRepository.observePreferences(),
        ) { allAccounts, transactions, historicalTransactions, categories, preferences ->
            buildChartsData(
                range = range,
                referenceMonth = referenceMonth,
                referenceMonthStart = referenceMonthStart,
                daysInReferenceMonth = rangeEndDate.dayOfMonth,
                months = months,
                allAccounts = allAccounts,
                transactions = transactions,
                historicalTransactions = historicalTransactions,
                categories = categories,
                preferences = preferences,
            )
        }
    }

    private fun buildMonths(
        rangeStartDate: LocalDate,
        monthCount: Int,
    ): List<YearMonthKey> = (0 until monthCount).map { offset ->
        val date = rangeStartDate.plus(offset, DateTimeUnit.MONTH)
        YearMonthKey(year = date.year, month = date.monthNumber)
    }

    @Suppress("LongParameterList")
    private fun buildChartsData(
        range: ChartRange,
        referenceMonth: YearMonthKey,
        referenceMonthStart: LocalDate,
        daysInReferenceMonth: Int,
        months: List<YearMonthKey>,
        allAccounts: List<Account>,
        transactions: List<Transaction>,
        historicalTransactions: List<Transaction>,
        categories: List<Category>,
        preferences: AppPreferences,
    ): FinancialChartsData {
        val activeAccounts = allAccounts.filter { it.isActive }
        val balanceVsDebt = computeBalanceVsDebt(activeAccounts, preferences)

        val accountsById = allAccounts.associateBy { it.id }
        val categoryNames = categories.associate { it.id to it.name }
        val aggregation = aggregateTransactions(
            months = months,
            transactions = transactions,
            accountsById = accountsById,
            preferences = preferences,
        )

        val monthlyCashFlow = months.map { month ->
            MonthlyCashFlowPoint(
                month = month,
                incomeMxn = (aggregation.incomeByMonth[month] ?: ZERO_MXN)
                    .setScale(MXN_SCALE, RoundingMode.HALF_UP),
                expenseMxn = (aggregation.expenseByMonth[month] ?: ZERO_MXN)
                    .setScale(MXN_SCALE, RoundingMode.HALF_UP),
            )
        }

        val dailyCashFlow = if (range == ChartRange.SINGLE_MONTH) {
            buildDailyCashFlow(
                referenceMonth = referenceMonth,
                daysInMonth = daysInReferenceMonth,
                transactions = transactions,
                accountsById = accountsById,
                preferences = preferences,
            )
        } else {
            emptyList()
        }

        val topExpenseCategories = buildCategoryExpenses(
            expensesByCategory = aggregation.expensesByCategory,
            categoryNames = categoryNames,
            totalExpenseMxn = aggregation.totalExpenseMxn.setScale(MXN_SCALE, RoundingMode.HALF_UP),
        )

        val projection = computeProjection(
            referenceMonthStart = referenceMonthStart,
            historicalTransactions = historicalTransactions,
            accountsById = accountsById,
            preferences = preferences,
        )

        val hasCashFlowData = monthlyCashFlow.any { point ->
            point.incomeMxn > BigDecimal.ZERO || point.expenseMxn > BigDecimal.ZERO
        }
        val hasBalanceOrDebtData =
            balanceVsDebt.liquidityMxn > BigDecimal.ZERO || balanceVsDebt.debtMxn > BigDecimal.ZERO

        return FinancialChartsData(
            range = range,
            referenceMonth = referenceMonth,
            monthlyCashFlow = monthlyCashFlow,
            topExpenseCategories = topExpenseCategories,
            balanceVsDebt = balanceVsDebt,
            hasCashFlowData = hasCashFlowData,
            hasBalanceOrDebtData = hasBalanceOrDebtData,
            hasData = hasCashFlowData || hasBalanceOrDebtData,
            dailyCashFlow = dailyCashFlow,
            projection = projection,
        )
    }

    private fun buildDailyCashFlow(
        referenceMonth: YearMonthKey,
        daysInMonth: Int,
        transactions: List<Transaction>,
        accountsById: Map<Long, Account>,
        preferences: AppPreferences,
    ): List<DailyCashFlowPoint> {
        val incomeByDay = mutableMapOf<Int, BigDecimal>()
        val expenseByDay = mutableMapOf<Int, BigDecimal>()

        for (transaction in transactions) {
            if (
                transaction.date.year != referenceMonth.year ||
                transaction.date.monthNumber != referenceMonth.month
            ) {
                continue
            }
            val currency = accountsById[transaction.accountId]?.currency ?: CurrencyCode.MXN
            val amountMxn = convertToMxn(transaction.amount, currency, preferences)
            val day = transaction.date.dayOfMonth
            when (transaction.type) {
                TransactionType.INCOME -> {
                    if (transaction.isOperatingIncome) {
                        incomeByDay[day] = (incomeByDay[day] ?: ZERO_MXN).add(amountMxn)
                    }
                }

                TransactionType.EXPENSE -> {
                    expenseByDay[day] = (expenseByDay[day] ?: ZERO_MXN).add(amountMxn)
                }

                TransactionType.TRANSFER,
                TransactionType.SAVINGS,
                -> Unit
            }
        }

        return (1..daysInMonth).map { day ->
            DailyCashFlowPoint(
                dayOfMonth = day,
                incomeMxn = (incomeByDay[day] ?: ZERO_MXN).setScale(MXN_SCALE, RoundingMode.HALF_UP),
                expenseMxn = (expenseByDay[day] ?: ZERO_MXN).setScale(MXN_SCALE, RoundingMode.HALF_UP),
            )
        }
    }

    private fun computeProjection(
        referenceMonthStart: LocalDate,
        historicalTransactions: List<Transaction>,
        accountsById: Map<Long, Account>,
        preferences: AppPreferences,
    ): FinancialProjection {
        val activeMonths = mutableSetOf<YearMonthKey>()
        var totalIncome = ZERO_MXN
        var totalExpense = ZERO_MXN

        for (transaction in historicalTransactions) {
            val currency = accountsById[transaction.accountId]?.currency ?: CurrencyCode.MXN
            val amountMxn = convertToMxn(transaction.amount, currency, preferences)
            val monthKey = YearMonthKey(transaction.date.year, transaction.date.monthNumber)
            when (transaction.type) {
                TransactionType.INCOME -> {
                    if (transaction.isOperatingIncome) {
                        totalIncome = totalIncome.add(amountMxn)
                        activeMonths += monthKey
                    }
                }

                TransactionType.EXPENSE -> {
                    totalExpense = totalExpense.add(amountMxn)
                    activeMonths += monthKey
                }

                TransactionType.TRANSFER,
                TransactionType.SAVINGS,
                -> Unit
            }
        }

        val recordedMonths = activeMonths.size
        if (recordedMonths < REQUIRED_PROJECTION_MONTHS) {
            return buildLockedProjection(recordedMonths)
        }

        val divisor = BigDecimal(recordedMonths)
        val avgIncome = totalIncome.divide(divisor, MXN_SCALE, RoundingMode.HALF_UP)
        val avgExpense = totalExpense.divide(divisor, MXN_SCALE, RoundingMode.HALF_UP)
        val avgNet = avgIncome.subtract(avgExpense).setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val projected3 = avgNet.multiply(BigDecimal(PROJECTION_THREE_MONTHS))
            .setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val projected6 = avgNet.multiply(BigDecimal(PROJECTION_SIX_MONTHS))
            .setScale(MXN_SCALE, RoundingMode.HALF_UP)

        return FinancialProjection(
            recordedMonths = recordedMonths,
            requiredMonths = REQUIRED_PROJECTION_MONTHS,
            isUnlocked = true,
            avgMonthlyIncomeMxn = avgIncome,
            avgMonthlyExpenseMxn = avgExpense,
            avgMonthlyNetMxn = avgNet,
            projected3MonthsNetMxn = projected3,
            projected6MonthsNetMxn = projected6,
            projectedPoints = buildProjectionPoints(referenceMonthStart, avgNet),
        )
    }

    private fun buildLockedProjection(recordedMonths: Int): FinancialProjection =
        FinancialProjection(
            recordedMonths = recordedMonths,
            requiredMonths = REQUIRED_PROJECTION_MONTHS,
            isUnlocked = false,
            avgMonthlyIncomeMxn = ZERO_MXN,
            avgMonthlyExpenseMxn = ZERO_MXN,
            avgMonthlyNetMxn = ZERO_MXN,
            projected3MonthsNetMxn = ZERO_MXN,
            projected6MonthsNetMxn = ZERO_MXN,
            projectedPoints = emptyList(),
        )

    private fun buildProjectionPoints(
        referenceMonthStart: LocalDate,
        avgNet: BigDecimal,
    ): List<ProjectionMonthPoint> =
        (1..PROJECTION_SIX_MONTHS).map { offset ->
            val futureDate = referenceMonthStart.plus(offset, DateTimeUnit.MONTH)
            ProjectionMonthPoint(
                month = YearMonthKey(year = futureDate.year, month = futureDate.monthNumber),
                projectedCumulativeNetMxn = avgNet
                    .multiply(BigDecimal(offset))
                    .setScale(MXN_SCALE, RoundingMode.HALF_UP),
            )
        }

    private fun computeBalanceVsDebt(
        activeAccounts: List<Account>,
        preferences: AppPreferences,
    ): BalanceVsDebtPoint {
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
        val scaledLiquidity = totalLiquidity.setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val scaledDebt = totalDebt.setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val netWorth = scaledLiquidity.subtract(scaledDebt).setScale(MXN_SCALE, RoundingMode.HALF_UP)
        return BalanceVsDebtPoint(
            liquidityMxn = scaledLiquidity,
            debtMxn = scaledDebt,
            netWorthMxn = netWorth,
        )
    }

    private fun aggregateTransactions(
        months: List<YearMonthKey>,
        transactions: List<Transaction>,
        accountsById: Map<Long, Account>,
        preferences: AppPreferences,
    ): TransactionAggregation {
        val monthSet = months.toSet()
        val incomeByMonth = months.associateWith { ZERO_MXN }.toMutableMap()
        val expenseByMonth = months.associateWith { ZERO_MXN }.toMutableMap()
        val expensesByCategory = mutableMapOf<Long, BigDecimal>()
        var totalExpense = ZERO_MXN

        for (transaction in transactions) {
            val monthKey = YearMonthKey(
                year = transaction.date.year,
                month = transaction.date.monthNumber,
            )
            if (monthKey !in monthSet) continue

            val currency = accountsById[transaction.accountId]?.currency ?: CurrencyCode.MXN
            val amountMxn = convertToMxn(transaction.amount, currency, preferences)

            when (transaction.type) {
                TransactionType.INCOME -> {
                    if (transaction.isOperatingIncome) {
                        val previous = incomeByMonth[monthKey] ?: ZERO_MXN
                        incomeByMonth[monthKey] = previous.add(amountMxn)
                    }
                }

                TransactionType.EXPENSE -> {
                    val previousMonth = expenseByMonth[monthKey] ?: ZERO_MXN
                    expenseByMonth[monthKey] = previousMonth.add(amountMxn)
                    totalExpense = totalExpense.add(amountMxn)
                    val previousCategory = expensesByCategory[transaction.categoryId] ?: ZERO_MXN
                    expensesByCategory[transaction.categoryId] = previousCategory.add(amountMxn)
                }

                TransactionType.TRANSFER,
                TransactionType.SAVINGS,
                -> Unit
            }
        }

        return TransactionAggregation(
            incomeByMonth = incomeByMonth,
            expenseByMonth = expenseByMonth,
            expensesByCategory = expensesByCategory,
            totalExpenseMxn = totalExpense,
        )
    }

    private fun buildCategoryExpenses(
        expensesByCategory: Map<Long, BigDecimal>,
        categoryNames: Map<Long, String>,
        totalExpenseMxn: BigDecimal,
    ): List<CategoryExpensePoint> = expensesByCategory
        .entries
        .sortedWith(
            compareByDescending<Map.Entry<Long, BigDecimal>> { it.value }
                .thenBy { it.key },
        )
        .map { (categoryId, amount) ->
            val scaledAmount = amount.setScale(MXN_SCALE, RoundingMode.HALF_UP)
            val percentage = if (totalExpenseMxn > BigDecimal.ZERO) {
                scaledAmount
                    .multiply(HUNDRED)
                    .divide(totalExpenseMxn, PERCENTAGE_SCALE, RoundingMode.HALF_UP)
            } else {
                ZERO_PERCENT
            }
            CategoryExpensePoint(
                categoryId = categoryId,
                categoryName = categoryNames[categoryId].orEmpty(),
                amountMxn = scaledAmount,
                percentage = percentage,
            )
        }

    private data class TransactionAggregation(
        val incomeByMonth: Map<YearMonthKey, BigDecimal>,
        val expenseByMonth: Map<YearMonthKey, BigDecimal>,
        val expensesByCategory: Map<Long, BigDecimal>,
        val totalExpenseMxn: BigDecimal,
    )

    private companion object {
        const val PERCENTAGE_SCALE = 1
        const val REQUIRED_PROJECTION_MONTHS = 3
        const val PROJECTION_THREE_MONTHS = 3
        const val PROJECTION_SIX_MONTHS = 6
        val MXN_SCALE: Int = CurrencyCode.MXN.minorUnitScale
        val ZERO_MXN: BigDecimal = BigDecimal.ZERO.setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val ZERO_PERCENT: BigDecimal = BigDecimal.ZERO.setScale(PERCENTAGE_SCALE, RoundingMode.HALF_UP)
        val HUNDRED: BigDecimal = BigDecimal(100)
    }
}
