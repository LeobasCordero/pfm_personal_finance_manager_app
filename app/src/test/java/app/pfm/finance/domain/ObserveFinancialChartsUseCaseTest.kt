package app.pfm.finance.domain

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.ChartRange
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.usecase.ObserveFinancialChartsUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.testng.annotations.BeforeMethod
import org.testng.annotations.Test

class ObserveFinancialChartsUseCaseTest {

    private lateinit var accountRepository: FakeAccountRepository
    private lateinit var transactionRepository: FakeTransactionRepository
    private lateinit var categoryRepository: FakeCategoryRepository
    private lateinit var preferencesRepository: FakePreferencesRepository
    private lateinit var useCase: ObserveFinancialChartsUseCase

    @BeforeMethod
    fun setUp() {
        accountRepository = FakeAccountRepository()
        transactionRepository = FakeTransactionRepository(accountRepository)
        categoryRepository = FakeCategoryRepository()
        preferencesRepository = FakePreferencesRepository()
        useCase = ObserveFinancialChartsUseCase(
            accountRepository = accountRepository,
            transactionRepository = transactionRepository,
            categoryRepository = categoryRepository,
            preferencesRepository = preferencesRepository,
        )
    }

    @Test
    fun emptyDatabaseReturnsNoDataFlagsAndZeroPoints() = runTest {
        val referenceMonth = YearMonthKey(year = 2026, month = 6)

        val data = useCase(ChartRange.SIX_MONTHS, referenceMonth).first()

        assertEquals(ChartRange.SIX_MONTHS, data.range)
        assertEquals(referenceMonth, data.referenceMonth)
        assertFalse(data.hasData)
        assertFalse(data.hasCashFlowData)
        assertFalse(data.hasBalanceOrDebtData)
        assertEquals(6, data.monthlyCashFlow.size)
        assertEquals(YearMonthKey(year = 2026, month = 1), data.monthlyCashFlow.first().month)
        assertEquals(YearMonthKey(year = 2026, month = 6), data.monthlyCashFlow.last().month)
        assertTrue(data.monthlyCashFlow.all {
            it.incomeMxn == BigDecimal("0.00") && it.expenseMxn == BigDecimal("0.00")
        })
        assertTrue(data.topExpenseCategories.isEmpty())
        assertEquals(BigDecimal("0.00"), data.balanceVsDebt.liquidityMxn)
        assertEquals(BigDecimal("0.00"), data.balanceVsDebt.debtMxn)
        assertEquals(BigDecimal("0.00"), data.balanceVsDebt.netWorthMxn)
    }

    @Test
    fun sixMonthsCashFlowExcludesTransfersAndConvertsUsd() = runTest {
        preferencesRepository.updateUsdExchangeRate(BigDecimal("20.00"), Instant.fromEpochSeconds(0L))
        val debitMxn = saveAccount("Debit MXN", AccountType.DEBIT, CurrencyCode.MXN)
        val usdCard = saveAccount("USD Card", AccountType.CREDIT_CARD, CurrencyCode.USD)
        val closedUsd = saveAccount("Old USD", AccountType.CASH, CurrencyCode.USD, active = false)

        val salaryCat = saveCategory("Salary", CategoryType.INCOME)
        val foodCat = saveCategory("Food", CategoryType.EXPENSE)
        val transferCat = saveCategory("Transfer", CategoryType.EXPENSE)

        record(LocalDate(2025, 12, 31), debitMxn, null, salaryCat, "Prior range", "9000.00", TransactionType.INCOME)
        record(LocalDate(2026, 1, 10), debitMxn, null, salaryCat, "Jan pay", "10000.00", TransactionType.INCOME)
        record(LocalDate(2026, 1, 15), usdCard, null, foodCat, "Jan USD meal", "50.00", TransactionType.EXPENSE)
        record(LocalDate(2026, 3, 5), closedUsd, null, salaryCat, "Mar USD bonus", "100.00", TransactionType.INCOME)
        record(LocalDate(2026, 6, 12), debitMxn, usdCard, transferCat, "Card pay", "4000.00", TransactionType.TRANSFER)
        record(LocalDate(2026, 6, 20), debitMxn, null, foodCat, "Jun groceries", "1500.00", TransactionType.EXPENSE)
        record(LocalDate(2026, 7, 1), debitMxn, null, foodCat, "Next range", "800.00", TransactionType.EXPENSE)

        val data = useCase(ChartRange.SIX_MONTHS, YearMonthKey(year = 2026, month = 6)).first()

        assertTrue(data.hasCashFlowData)
        assertFalse(data.hasBalanceOrDebtData)
        assertTrue(data.hasData)
        assertEquals(6, data.monthlyCashFlow.size)

        val byMonth = data.monthlyCashFlow.associateBy { it.month }
        assertEquals(BigDecimal("10000.00"), byMonth.getValue(YearMonthKey(2026, 1)).incomeMxn)
        assertEquals(BigDecimal("1000.00"), byMonth.getValue(YearMonthKey(2026, 1)).expenseMxn)
        assertEquals(BigDecimal("0.00"), byMonth.getValue(YearMonthKey(2026, 2)).incomeMxn)
        assertEquals(BigDecimal("0.00"), byMonth.getValue(YearMonthKey(2026, 2)).expenseMxn)
        assertEquals(BigDecimal("2000.00"), byMonth.getValue(YearMonthKey(2026, 3)).incomeMxn)
        assertEquals(BigDecimal("0.00"), byMonth.getValue(YearMonthKey(2026, 3)).expenseMxn)
        assertEquals(BigDecimal("0.00"), byMonth.getValue(YearMonthKey(2026, 6)).incomeMxn)
        assertEquals(BigDecimal("1500.00"), byMonth.getValue(YearMonthKey(2026, 6)).expenseMxn)
    }

    @Test
    fun twelveMonthsCashFlowSpansAcrossYearBoundaryInChronologicalOrder() = runTest {
        preferencesRepository.updateUsdExchangeRate(BigDecimal("18.50"), Instant.fromEpochSeconds(0L))
        val debit = saveAccount("Checking", AccountType.DEBIT, CurrencyCode.MXN)
        val usdCash = saveAccount("USD Wallet", AccountType.CASH, CurrencyCode.USD)
        val incomeCat = saveCategory("Income", CategoryType.INCOME)
        val expenseCat = saveCategory("Bills", CategoryType.EXPENSE)
        val transferCat = saveCategory("Move", CategoryType.EXPENSE)

        record(LocalDate(2025, 3, 31), debit, null, incomeCat, "Out before", "5000.00", TransactionType.INCOME)
        record(LocalDate(2025, 4, 1), debit, null, incomeCat, "Apr income", "3000.00", TransactionType.INCOME)
        record(LocalDate(2025, 12, 15), usdCash, null, expenseCat, "Dec USD bill", "100.00", TransactionType.EXPENSE)
        record(LocalDate(2026, 2, 10), debit, usdCash, transferCat, "Transfer", "1000.00", TransactionType.TRANSFER)
        record(LocalDate(2026, 3, 31), debit, null, expenseCat, "Mar bill", "750.00", TransactionType.EXPENSE)
        record(LocalDate(2026, 4, 1), debit, null, expenseCat, "Out after", "600.00", TransactionType.EXPENSE)

        val data = useCase(ChartRange.TWELVE_MONTHS, YearMonthKey(year = 2026, month = 3)).first()

        assertEquals(12, data.monthlyCashFlow.size)
        assertEquals(YearMonthKey(year = 2025, month = 4), data.monthlyCashFlow.first().month)
        assertEquals(YearMonthKey(year = 2026, month = 3), data.monthlyCashFlow.last().month)

        val byMonth = data.monthlyCashFlow.associateBy { it.month }
        assertEquals(BigDecimal("3000.00"), byMonth.getValue(YearMonthKey(2025, 4)).incomeMxn)
        assertEquals(BigDecimal("1850.00"), byMonth.getValue(YearMonthKey(2025, 12)).expenseMxn)
        assertEquals(BigDecimal("0.00"), byMonth.getValue(YearMonthKey(2026, 2)).expenseMxn)
        assertEquals(BigDecimal("750.00"), byMonth.getValue(YearMonthKey(2026, 3)).expenseMxn)
    }

    @Test
    fun topExpenseCategoriesSortedDescendingWithPercentagesAndFallbackName() = runTest {
        preferencesRepository.updateUsdExchangeRate(BigDecimal("20.00"), Instant.fromEpochSeconds(0L))
        val debit = saveAccount("Debit", AccountType.DEBIT, CurrencyCode.MXN)
        val usdCard = saveAccount("USD Card", AccountType.CREDIT_CARD, CurrencyCode.USD)

        val rentCat = saveCategory("Rent", CategoryType.EXPENSE)
        val foodCat = saveCategory("Food", CategoryType.EXPENSE)
        val transferCat = saveCategory("Transfer", CategoryType.EXPENSE)
        val missingCategoryId = 999L

        record(LocalDate(2026, 4, 1), debit, null, rentCat, "Rent Apr", "3000.00", TransactionType.EXPENSE)
        record(LocalDate(2026, 5, 1), debit, null, rentCat, "Rent May", "3000.00", TransactionType.EXPENSE)
        record(LocalDate(2026, 5, 10), usdCard, null, foodCat, "Food USD", "100.00", TransactionType.EXPENSE)
        record(LocalDate(2026, 6, 2), debit, null, missingCategoryId, "Misc", "1000.00", TransactionType.EXPENSE)
        record(LocalDate(2026, 6, 5), debit, usdCard, transferCat, "Payment", "5000.00", TransactionType.TRANSFER)

        val data = useCase(ChartRange.SIX_MONTHS, YearMonthKey(year = 2026, month = 6)).first()

        assertEquals(3, data.topExpenseCategories.size)

        val first = data.topExpenseCategories[0]
        assertEquals(rentCat, first.categoryId)
        assertEquals("Rent", first.categoryName)
        assertEquals(BigDecimal("6000.00"), first.amountMxn)
        assertEquals(BigDecimal("66.7"), first.percentage)

        val second = data.topExpenseCategories[1]
        assertEquals(foodCat, second.categoryId)
        assertEquals("Food", second.categoryName)
        assertEquals(BigDecimal("2000.00"), second.amountMxn)
        assertEquals(BigDecimal("22.2"), second.percentage)

        val third = data.topExpenseCategories[2]
        assertEquals(missingCategoryId, third.categoryId)
        assertEquals("", third.categoryName)
        assertEquals(BigDecimal("1000.00"), third.amountMxn)
        assertEquals(BigDecimal("11.1"), third.percentage)
    }

    @Test
    fun balanceVsDebtCountsActiveAccountsOnlyAndConvertsUsd() = runTest {
        preferencesRepository.updateUsdExchangeRate(BigDecimal("20.00"), Instant.fromEpochSeconds(0L))
        saveAccount("Debit MXN", AccountType.DEBIT, CurrencyCode.MXN, balance = "5000.00")
        saveAccount("Cash USD", AccountType.CASH, CurrencyCode.USD, balance = "100.00")
        saveAccount("Broker", AccountType.INVESTMENT, CurrencyCode.MXN, balance = "3000.00")
        saveAccount("Inactive Debit", AccountType.DEBIT, CurrencyCode.MXN, balance = "9999.00", active = false)

        saveAccount("Card USD", AccountType.CREDIT_CARD, CurrencyCode.USD, debt = "150.00")
        saveAccount("Loan MXN", AccountType.LOAN, CurrencyCode.MXN, debt = "2000.00")
        saveAccount("Mortgage", AccountType.MORTGAGE, CurrencyCode.MXN, debt = "1000.00")
        saveAccount("Inactive Loan", AccountType.LOAN, CurrencyCode.MXN, debt = "8888.00", active = false)

        val data = useCase(ChartRange.SIX_MONTHS, YearMonthKey(year = 2026, month = 6)).first()

        assertFalse(data.hasCashFlowData)
        assertTrue(data.hasBalanceOrDebtData)
        assertTrue(data.hasData)
        assertEquals(BigDecimal("10000.00"), data.balanceVsDebt.liquidityMxn)
        assertEquals(BigDecimal("6000.00"), data.balanceVsDebt.debtMxn)
        assertEquals(BigDecimal("4000.00"), data.balanceVsDebt.netWorthMxn)
    }

    @Test
    fun singleMonthRangeBuildsDailyCashFlowAndExcludesSavings() = runTest {
        val debit = saveAccount("Debit", AccountType.DEBIT, CurrencyCode.MXN)
        val vault = saveAccount("Vault", AccountType.INVESTMENT, CurrencyCode.MXN)
        val incomeCat = saveCategory("Salary", CategoryType.INCOME)
        val foodCat = saveCategory("Food", CategoryType.EXPENSE)

        record(LocalDate(2026, 4, 1), debit, null, incomeCat, "Pay", "8000.00", TransactionType.INCOME)
        record(LocalDate(2026, 4, 10), debit, null, foodCat, "Lunch", "350.00", TransactionType.EXPENSE)
        record(LocalDate(2026, 4, 10), debit, vault, foodCat, "Save", "1000.00", TransactionType.SAVINGS)
        record(LocalDate(2026, 3, 25), debit, null, foodCat, "Prior month", "500.00", TransactionType.EXPENSE)

        val data = useCase(ChartRange.SINGLE_MONTH, YearMonthKey(year = 2026, month = 4)).first()

        assertEquals(1, data.monthlyCashFlow.size)
        assertEquals(30, data.dailyCashFlow.size)
        assertEquals(BigDecimal("8000.00"), data.dailyCashFlow[0].incomeMxn)
        assertEquals(BigDecimal("0.00"), data.dailyCashFlow[0].expenseMxn)
        assertEquals(BigDecimal("350.00"), data.dailyCashFlow[9].expenseMxn)
        assertEquals(1, data.topExpenseCategories.size)
        assertEquals(BigDecimal("350.00"), data.topExpenseCategories.single().amountMxn)
    }

    @Test
    fun projectionIsLockedUnderThreeMonthsAndUnlockedAtThreeOrMoreMonths() = runTest {
        val debit = saveAccount("Debit", AccountType.DEBIT, CurrencyCode.MXN)
        val incomeCat = saveCategory("Salary", CategoryType.INCOME)
        val foodCat = saveCategory("Food", CategoryType.EXPENSE)

        record(LocalDate(2026, 1, 15), debit, null, incomeCat, "Jan", "9000.00", TransactionType.INCOME)
        record(LocalDate(2026, 1, 20), debit, null, foodCat, "Jan exp", "3000.00", TransactionType.EXPENSE)
        record(LocalDate(2026, 2, 15), debit, null, incomeCat, "Feb", "9000.00", TransactionType.INCOME)
        record(LocalDate(2026, 2, 20), debit, null, foodCat, "Feb exp", "3000.00", TransactionType.EXPENSE)

        val locked = assertNotNull(
            useCase(ChartRange.SIX_MONTHS, YearMonthKey(year = 2026, month = 3)).first().projection,
        )
        assertFalse(locked.isUnlocked)
        assertEquals(2, locked.recordedMonths)
        assertTrue(locked.projectedPoints.isEmpty())

        record(LocalDate(2026, 3, 15), debit, null, incomeCat, "Mar", "9000.00", TransactionType.INCOME)
        record(LocalDate(2026, 3, 20), debit, null, foodCat, "Mar exp", "3000.00", TransactionType.EXPENSE)

        val unlocked = assertNotNull(
            useCase(ChartRange.SIX_MONTHS, YearMonthKey(year = 2026, month = 3)).first().projection,
        )
        assertTrue(unlocked.isUnlocked)
        assertEquals(3, unlocked.recordedMonths)
        assertEquals(BigDecimal("9000.00"), unlocked.avgMonthlyIncomeMxn)
        assertEquals(BigDecimal("3000.00"), unlocked.avgMonthlyExpenseMxn)
        assertEquals(BigDecimal("6000.00"), unlocked.avgMonthlyNetMxn)
        assertEquals(BigDecimal("18000.00"), unlocked.projected3MonthsNetMxn)
        assertEquals(BigDecimal("36000.00"), unlocked.projected6MonthsNetMxn)
        assertEquals(6, unlocked.projectedPoints.size)
        assertEquals(YearMonthKey(2026, 4), unlocked.projectedPoints.first().month)
        assertEquals(BigDecimal("6000.00"), unlocked.projectedPoints.first().projectedCumulativeNetMxn)
        assertEquals(YearMonthKey(2026, 9), unlocked.projectedPoints.last().month)
        assertEquals(BigDecimal("36000.00"), unlocked.projectedPoints.last().projectedCumulativeNetMxn)
    }

    private suspend fun saveCategory(name: String, type: CategoryType): Long =
        categoryRepository.save(Category(name = name, iconName = "category", type = type))

    private suspend fun saveAccount(
        name: String,
        type: AccountType,
        currency: CurrencyCode,
        balance: String = "0.00",
        debt: String = "0.00",
        active: Boolean = true,
    ): Account {
        val id = accountRepository.save(
            Account(
                name = name,
                alias = name,
                type = type,
                currency = currency,
                currentBalance = BigDecimal(balance),
                currentDebt = BigDecimal(debt),
                isActive = active,
            ),
        )
        return accountRepository.getById(id)!!
    }

    @Suppress("LongParameterList")
    private suspend fun record(
        date: LocalDate,
        source: Account,
        target: Account?,
        categoryId: Long,
        concept: String,
        amount: String,
        type: TransactionType,
    ) {
        transactionRepository.recordTransaction(
            transaction = Transaction(
                date = date,
                accountId = source.id,
                targetAccountId = target?.id,
                categoryId = categoryId,
                concept = concept,
                amount = BigDecimal(amount),
                type = type,
            ),
            updatedSource = source,
            updatedTarget = target,
        )
    }
}
