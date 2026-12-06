package app.pfm.finance.domain

import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.ChartRange
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.ReportPeriod
import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.usecase.AddTransactionUseCase
import app.pfm.finance.domain.usecase.ApplyTransactionTemplateUseCase
import app.pfm.finance.domain.usecase.DeactivateTransactionTemplateUseCase
import app.pfm.finance.domain.usecase.ObserveDashboardSummaryUseCase
import app.pfm.finance.domain.usecase.ObserveFinancialChartsUseCase
import app.pfm.finance.domain.usecase.ObserveFinancialReportUseCase
import app.pfm.finance.domain.usecase.ObserveTransactionTemplatesUseCase
import app.pfm.finance.domain.usecase.SaveTransactionTemplateUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class TransactionTemplatesUseCasesTest {
    private val sampleDate = LocalDate(2026, 4, 15)
    private val sampleMonth = YearMonthKey(year = 2026, month = 4)

    @Test
    fun loanUpdatesDebitBalanceButIsExcludedFromOperatingIncomeWhileSaleAndBonusCount() = runTest {
        val fixture = createFixture()
        val debitId = fixture.saveDebit(balance = "1000.00")
        val incomeCategoryId = fixture.saveCategory(CategoryType.INCOME)

        val loanResult = fixture.addTransaction(
            Transaction(
                date = sampleDate,
                accountId = debitId,
                categoryId = incomeCategoryId,
                concept = "Prestamo familiar",
                amount = BigDecimal("5000.00"),
                type = TransactionType.INCOME,
                kind = TransactionKind.LOAN,
            ),
        )
        val saleResult = fixture.addTransaction(
            Transaction(
                date = sampleDate,
                accountId = debitId,
                categoryId = incomeCategoryId,
                concept = "Venta bicicleta",
                amount = BigDecimal("1200.00"),
                type = TransactionType.INCOME,
                kind = TransactionKind.SALE,
            ),
        )
        val bonusResult = fixture.addTransaction(
            Transaction(
                date = sampleDate,
                accountId = debitId,
                categoryId = incomeCategoryId,
                concept = "Bono trimestral",
                amount = BigDecimal("800.00"),
                type = TransactionType.INCOME,
                kind = TransactionKind.BONUS,
            ),
        )

        assertIs<DomainResult.Success<Long>>(loanResult)
        assertIs<DomainResult.Success<Long>>(saleResult)
        assertIs<DomainResult.Success<Long>>(bonusResult)

        // All three increase the debit balance: 1000 + 5000 + 1200 + 800 = 8000
        assertEquals(
            BigDecimal("8000.00"),
            fixture.accountRepository.getById(debitId)?.currentBalance,
        )

        // Operating income only counts SALE + BONUS = 2000.00 (excludes LOAN = 5000.00)
        val report = fixture.observeReport(
            ReportPeriod.Monthly(year = sampleMonth.year, month = sampleMonth.month),
        ).first()
        assertEquals(BigDecimal("2000.00"), report.totalIncomeMxn)

        val charts = fixture.observeCharts(ChartRange.SIX_MONTHS, sampleMonth).first()
        val aprilCashFlow = charts.monthlyCashFlow.first { it.month == sampleMonth }
        assertEquals(BigDecimal("2000.00"), aprilCashFlow.incomeMxn)

        val dashboard = fixture.observeDashboard(sampleDate).first()
        assertEquals(BigDecimal("2000.00"), dashboard.monthlyIncomeMxn)
    }

    @Test
    fun saveTemplateAcceptsRecurringWithDayFifteenAndRejectsInvalidInputs() = runTest {
        val fixture = createFixture()
        val debitId = fixture.saveDebit(balance = "1000.00")
        val expenseCategoryId = fixture.saveCategory(CategoryType.EXPENSE)

        val validRecurring = TransactionTemplate(
            name = "Renta departamento",
            type = TransactionType.EXPENSE,
            frequency = TemplateFrequency.RECURRING,
            accountId = debitId,
            categoryId = expenseCategoryId,
            concept = "Renta mensual",
            amount = BigDecimal("8500.00"),
            dayOfMonth = 15,
        )
        val savedResult = fixture.saveTemplate(validRecurring)
        val savedId = assertIs<DomainResult.Success<Long>>(savedResult).value
        assertEquals(15, fixture.templateRepository.getTemplateById(savedId)?.dayOfMonth)

        val invalidDayResult = fixture.saveTemplate(validRecurring.copy(dayOfMonth = 35))
        assertEquals(
            DomainResult.Failure(DomainError.InvalidDayOfMonth(DomainField.TEMPLATE_DAY_OF_MONTH)),
            invalidDayResult,
        )

        val longNameResult = fixture.saveTemplate(
            validRecurring.copy(name = "a".repeat(CaptureLimits.NAME_MAX + 1)),
        )
        assertEquals(
            DomainResult.Failure(
                DomainError.CaptureValidation(DomainField.TEMPLATE_NAME, CaptureIssue.TextTooLong),
            ),
            longNameResult,
        )

        val zeroAmountResult = fixture.saveTemplate(validRecurring.copy(amount = BigDecimal.ZERO))
        assertEquals(DomainResult.Failure(DomainError.NonPositiveAmount), zeroAmountResult)

        val negativeAmountResult = fixture.saveTemplate(
            validRecurring.copy(amount = BigDecimal("-10.00")),
        )
        assertEquals(
            DomainResult.Failure(DomainError.NegativeAmount(DomainField.AMOUNT)),
            negativeAmountResult,
        )
    }

    @Test
    fun applyOneTimeDeactivatesTemplateWhileFrequentStaysActive() = runTest {
        val fixture = createFixture()
        val debitId = fixture.saveDebit(balance = "1000.00")
        val expenseCategoryId = fixture.saveCategory(CategoryType.EXPENSE)

        val oneTimeId = assertIs<DomainResult.Success<Long>>(
            fixture.saveTemplate(
                TransactionTemplate(
                    name = "Compra unica",
                    type = TransactionType.EXPENSE,
                    frequency = TemplateFrequency.ONE_TIME,
                    accountId = debitId,
                    categoryId = expenseCategoryId,
                    concept = "Escritorio",
                    amount = BigDecimal("300.00"),
                ),
            ),
        ).value
        val frequentId = assertIs<DomainResult.Success<Long>>(
            fixture.saveTemplate(
                TransactionTemplate(
                    name = "Cafe diario",
                    type = TransactionType.EXPENSE,
                    frequency = TemplateFrequency.FREQUENT,
                    accountId = debitId,
                    categoryId = expenseCategoryId,
                    concept = "Americano",
                    amount = BigDecimal("50.00"),
                ),
            ),
        ).value

        val oneTimeTemplate = requireNotNull(fixture.templateRepository.getTemplateById(oneTimeId))
        val frequentTemplate = requireNotNull(fixture.templateRepository.getTemplateById(frequentId))

        val oneTimeApply = fixture.applyTemplate(oneTimeTemplate, sampleDate)
        assertIs<DomainResult.Success<Long>>(oneTimeApply)
        assertEquals(
            BigDecimal("700.00"),
            fixture.accountRepository.getById(debitId)?.currentBalance,
        )
        assertFalse(fixture.templateRepository.getTemplateById(oneTimeId)?.isActive ?: true)

        val frequentApply = fixture.applyTemplate(frequentTemplate, sampleDate)
        assertIs<DomainResult.Success<Long>>(frequentApply)
        assertEquals(
            BigDecimal("650.00"),
            fixture.accountRepository.getById(debitId)?.currentBalance,
        )
        assertTrue(fixture.templateRepository.getTemplateById(frequentId)?.isActive ?: false)

        val activeTemplates = fixture.observeTemplates().first()
        assertEquals(listOf(frequentId), activeTemplates.map { it.id })

        fixture.deactivateTemplate(frequentId)
        assertTrue(fixture.observeTemplates().first().isEmpty())
    }

    private fun createFixture(): Fixture {
        val accountRepository = FakeAccountRepository()
        val categoryRepository = FakeCategoryRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository)
        val preferencesRepository = FakePreferencesRepository()
        val templateRepository = FakeTransactionTemplateRepository()
        val addTransaction = AddTransactionUseCase(
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            transactionRepository = transactionRepository,
        )
        return Fixture(
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            templateRepository = templateRepository,
            addTransaction = addTransaction,
            observeReport = ObserveFinancialReportUseCase(
                accountRepository = accountRepository,
                categoryRepository = categoryRepository,
                transactionRepository = transactionRepository,
                preferencesRepository = preferencesRepository,
            ),
            observeCharts = ObserveFinancialChartsUseCase(
                accountRepository = accountRepository,
                transactionRepository = transactionRepository,
                categoryRepository = categoryRepository,
                preferencesRepository = preferencesRepository,
            ),
            observeDashboard = ObserveDashboardSummaryUseCase(
                accountRepository = accountRepository,
                transactionRepository = transactionRepository,
                preferencesRepository = preferencesRepository,
            ),
            observeTemplates = ObserveTransactionTemplatesUseCase(templateRepository),
            saveTemplate = SaveTransactionTemplateUseCase(
                accountRepository = accountRepository,
                categoryRepository = categoryRepository,
                templateRepository = templateRepository,
            ),
            deactivateTemplate = DeactivateTransactionTemplateUseCase(templateRepository),
            applyTemplate = ApplyTransactionTemplateUseCase(
                addTransactionUseCase = addTransaction,
                templateRepository = templateRepository,
            ),
        )
    }

    private class Fixture(
        val accountRepository: FakeAccountRepository,
        val categoryRepository: FakeCategoryRepository,
        val templateRepository: FakeTransactionTemplateRepository,
        val addTransaction: AddTransactionUseCase,
        val observeReport: ObserveFinancialReportUseCase,
        val observeCharts: ObserveFinancialChartsUseCase,
        val observeDashboard: ObserveDashboardSummaryUseCase,
        val observeTemplates: ObserveTransactionTemplatesUseCase,
        val saveTemplate: SaveTransactionTemplateUseCase,
        val deactivateTemplate: DeactivateTransactionTemplateUseCase,
        val applyTemplate: ApplyTransactionTemplateUseCase,
    ) {
        suspend fun saveDebit(balance: String): Long =
            accountRepository.save(
                Account(
                    name = "Debito",
                    alias = "Nomina",
                    type = AccountType.DEBIT,
                    currency = CurrencyCode.MXN,
                    initialBalance = BigDecimal(balance),
                    currentBalance = BigDecimal(balance),
                ),
            )

        suspend fun saveCategory(type: CategoryType): Long =
            categoryRepository.save(
                Category(
                    name = "General",
                    iconName = "wallet",
                    type = type,
                ),
            )
    }
}
