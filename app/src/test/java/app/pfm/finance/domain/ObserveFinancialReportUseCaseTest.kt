package app.pfm.finance.domain

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.ReportPeriod
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.usecase.ObserveFinancialReportUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.testng.annotations.BeforeMethod
import org.testng.annotations.Test

class ObserveFinancialReportUseCaseTest {

    private lateinit var accountRepository: FakeAccountRepository
    private lateinit var categoryRepository: FakeCategoryRepository
    private lateinit var transactionRepository: FakeTransactionRepository
    private lateinit var preferencesRepository: FakePreferencesRepository
    private lateinit var useCase: ObserveFinancialReportUseCase

    @BeforeMethod
    fun setUp() {
        accountRepository = FakeAccountRepository()
        categoryRepository = FakeCategoryRepository()
        transactionRepository = FakeTransactionRepository(accountRepository)
        preferencesRepository = FakePreferencesRepository()
        useCase = ObserveFinancialReportUseCase(
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            transactionRepository = transactionRepository,
            preferencesRepository = preferencesRepository,
        )
    }

    @Test
    fun monthlyReportExcludesTransfersFromTotalsAndConvertsUsdExpenses() = runTest {
        preferencesRepository.updateUsdExchangeRate(BigDecimal("20.00"), Instant.fromEpochSeconds(0L))
        val debit = saveAccount("Debit MXN", AccountType.DEBIT, CurrencyCode.MXN, balance = "15000.00")
        val usdCard = saveAccount("USD Card", AccountType.CREDIT_CARD, CurrencyCode.USD, debt = "100.00")
        val closedCash = saveAccount("Old Cash", AccountType.CASH, CurrencyCode.MXN, balance = "999.00", active = false)

        val salaryCatId = saveCategory("Salary", CategoryType.INCOME)
        val foodCatId = saveCategory("Food", CategoryType.EXPENSE)
        val travelCatId = saveCategory("Travel", CategoryType.EXPENSE)
        val transferCatId = saveCategory("Transfer", CategoryType.EXPENSE)

        record(LocalDate(2026, 5, 1), debit, null, salaryCatId, "May paycheck", "10000.00", TransactionType.INCOME)
        record(LocalDate(2026, 5, 5), closedCash, null, foodCatId, "Groceries", "1000.00", TransactionType.EXPENSE)
        record(LocalDate(2026, 5, 10), usdCard, null, travelCatId, "Hotel", "150.00", TransactionType.EXPENSE)
        record(
            date = LocalDate(2026, 5, 15),
            source = debit,
            target = usdCard,
            categoryId = transferCatId,
            concept = "Card payment",
            amount = "2000.00",
            type = TransactionType.TRANSFER,
        )

        val report = useCase(ReportPeriod.Monthly(year = 2026, month = 5)).first()

        assertEquals(BigDecimal("10000.00"), report.totalIncomeMxn)
        assertEquals(BigDecimal("4000.00"), report.totalExpenseMxn)
        assertEquals(BigDecimal("6000.00"), report.netPeriodMxn)
        assertEquals(BigDecimal("15000.00"), report.totalLiquidityMxn)
        assertEquals(BigDecimal("2000.00"), report.totalDebtMxn)
        assertEquals(2, report.activeAccounts.size)
        assertEquals(4, report.movements.size)

        val transferRow = report.movements.first { it.type == TransactionType.TRANSFER }
        assertEquals("Debit MXN", transferRow.accountName)
        assertEquals("USD Card", transferRow.targetAccountName)

        val closedAccountRow = report.movements.first { it.concept == "Groceries" }
        assertEquals("Old Cash", closedAccountRow.accountName)
        assertNull(closedAccountRow.targetAccountName)

        assertEquals(2, report.expenseByCategory.size)
        assertEquals("Travel", report.expenseByCategory[0].categoryName)
        assertEquals(BigDecimal("3000.00"), report.expenseByCategory[0].amountMxn)
        assertEquals(75, report.expenseByCategory[0].sharePercent)
        assertEquals("Food", report.expenseByCategory[1].categoryName)
        assertEquals(BigDecimal("1000.00"), report.expenseByCategory[1].amountMxn)
        assertEquals(25, report.expenseByCategory[1].sharePercent)
    }

    @Test
    fun annualReportSpansFullYearAndExcludesOtherYears() = runTest {
        val account = saveAccount("Checking", AccountType.DEBIT, CurrencyCode.MXN, balance = "5000.00")
        val incomeCatId = saveCategory("Bonus", CategoryType.INCOME)
        val expenseCatId = saveCategory("Utilities", CategoryType.EXPENSE)

        record(LocalDate(2025, 12, 31), account, null, incomeCatId, "Prior year", "9000.00", TransactionType.INCOME)
        record(LocalDate(2026, 1, 1), account, null, incomeCatId, "New year bonus", "4000.00", TransactionType.INCOME)
        record(
            date = LocalDate(2026, 12, 31),
            source = account,
            target = null,
            categoryId = expenseCatId,
            concept = "Year end bill",
            amount = "1200.00",
            type = TransactionType.EXPENSE,
        )
        record(LocalDate(2027, 1, 1), account, null, expenseCatId, "Next year", "800.00", TransactionType.EXPENSE)

        val report = useCase(ReportPeriod.Annual(year = 2026)).first()

        assertEquals(BigDecimal("4000.00"), report.totalIncomeMxn)
        assertEquals(BigDecimal("1200.00"), report.totalExpenseMxn)
        assertEquals(BigDecimal("2800.00"), report.netPeriodMxn)
        assertEquals(2, report.movements.size)
        assertTrue(report.movements.all { it.date.year == 2026 })
    }

    @Test
    fun emptyPeriodReturnsZerosAndEmptyLists() = runTest {
        val report = useCase(ReportPeriod.Monthly(year = 2026, month = 8)).first()

        assertEquals(BigDecimal("0.00"), report.totalIncomeMxn)
        assertEquals(BigDecimal("0.00"), report.totalExpenseMxn)
        assertEquals(BigDecimal("0.00"), report.netPeriodMxn)
        assertEquals(BigDecimal("0.00"), report.totalLiquidityMxn)
        assertEquals(BigDecimal("0.00"), report.totalDebtMxn)
        assertTrue(report.expenseByCategory.isEmpty())
        assertTrue(report.activeAccounts.isEmpty())
        assertTrue(report.movements.isEmpty())
    }

    @Test
    fun reportPeriodNavigationAndBoundariesWorkCorrectly() {
        val jan = ReportPeriod.Monthly(year = 2026, month = 1)
        assertEquals(LocalDate(2026, 1, 1), jan.startDate())
        assertEquals(LocalDate(2026, 1, 31), jan.endDate())
        assertEquals("2026-01", jan.fileSlug())
        assertEquals(ReportPeriod.Monthly(year = 2025, month = 12), jan.previous())
        assertEquals(ReportPeriod.Monthly(year = 2026, month = 2), jan.next())

        val dec = ReportPeriod.Monthly(year = 2026, month = 12)
        assertEquals(LocalDate(2026, 12, 1), dec.startDate())
        assertEquals(LocalDate(2026, 12, 31), dec.endDate())
        assertEquals("2026-12", dec.fileSlug())
        assertEquals(ReportPeriod.Monthly(year = 2026, month = 11), dec.previous())
        assertEquals(ReportPeriod.Monthly(year = 2027, month = 1), dec.next())

        val leapFeb = ReportPeriod.Monthly(year = 2024, month = 2)
        assertEquals(LocalDate(2024, 2, 29), leapFeb.endDate())

        val annual = ReportPeriod.Annual(year = 2026)
        assertEquals(LocalDate(2026, 1, 1), annual.startDate())
        assertEquals(LocalDate(2026, 12, 31), annual.endDate())
        assertEquals("2026", annual.fileSlug())
        assertEquals(ReportPeriod.Annual(year = 2025), annual.previous())
        assertEquals(ReportPeriod.Annual(year = 2027), annual.next())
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
