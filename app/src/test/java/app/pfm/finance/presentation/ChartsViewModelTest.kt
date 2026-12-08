package app.pfm.finance.presentation

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.FakeAccountRepository
import app.pfm.finance.domain.FakeCategoryRepository
import app.pfm.finance.domain.FakePreferencesRepository
import app.pfm.finance.domain.FakeTransactionRepository
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.ChartRange
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.usecase.ObserveFinancialChartsUseCase
import app.pfm.finance.presentation.charts.ChartsViewModel
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChartsViewModelTest : MainDispatcherRule() {
    @Test
    fun emitsEmptyStateWhenNoAccountsOrMovementsExist() = runTest(dispatcher) {
        val env = TestEnv()
        val viewModel = env.createViewModel(referenceMonth = YearMonthKey(2026, 3))

        val state = viewModel.uiState.first { !it.isLoading }
        val data = assertNotNull(state.data)

        assertEquals(ChartRange.SIX_MONTHS, state.selectedRange)
        assertFalse(data.hasData)
        assertFalse(data.hasCashFlowData)
        assertFalse(data.hasBalanceOrDebtData)
        assertEquals(6, data.monthlyCashFlow.size)
        assertTrue(data.topExpenseCategories.isEmpty())
    }

    @Test
    fun emitsPopulatedChartsDataExcludingTransfers() = runTest(dispatcher) {
        val env = TestEnv()
        env.seedSampleData()
        val viewModel = env.createViewModel(referenceMonth = YearMonthKey(2026, 3))

        val state = viewModel.uiState.first { !it.isLoading }
        val data = assertNotNull(state.data)

        assertEquals(ChartRange.SIX_MONTHS, state.selectedRange)
        assertTrue(data.hasData)
        assertTrue(data.hasCashFlowData)
        assertTrue(data.hasBalanceOrDebtData)
        assertEquals(BigDecimal("20000.00"), data.balanceVsDebt.liquidityMxn)
        assertEquals(BigDecimal("3000.00"), data.balanceVsDebt.debtMxn)
        assertEquals(BigDecimal("17000.00"), data.balanceVsDebt.netWorthMxn)

        val marchPoint = data.monthlyCashFlow.last()
        assertEquals(YearMonthKey(2026, 3), marchPoint.month)
        assertEquals(BigDecimal("15000.00"), marchPoint.incomeMxn)
        assertEquals(BigDecimal("4000.00"), marchPoint.expenseMxn)

        assertEquals(2, data.topExpenseCategories.size)
        assertEquals("Vivienda", data.topExpenseCategories[0].categoryName)
        assertEquals(BigDecimal("4000.00"), data.topExpenseCategories[0].amountMxn)
        assertEquals("Alimentos", data.topExpenseCategories[1].categoryName)
        assertEquals(BigDecimal("1500.00"), data.topExpenseCategories[1].amountMxn)
    }

    @Test
    fun switchingRangeFromSixToTwelveMonthsLoadsExtendedWindow() = runTest(dispatcher) {
        val env = TestEnv()
        env.seedSampleData()
        val viewModel = env.createViewModel(referenceMonth = YearMonthKey(2026, 3))

        val sixMonthState = viewModel.uiState.first { !it.isLoading }
        val sixMonthData = assertNotNull(sixMonthState.data)
        assertEquals(ChartRange.SIX_MONTHS, sixMonthState.selectedRange)
        assertEquals(6, sixMonthData.monthlyCashFlow.size)
        assertEquals(BigDecimal("4000.00"), sixMonthData.topExpenseCategories[0].amountMxn)

        viewModel.onSelectRange(ChartRange.TWELVE_MONTHS)
        val twelveMonthState = viewModel.uiState.first {
            !it.isLoading && it.selectedRange == ChartRange.TWELVE_MONTHS
        }
        val twelveMonthData = assertNotNull(twelveMonthState.data)

        assertEquals(ChartRange.TWELVE_MONTHS, twelveMonthState.selectedRange)
        assertEquals(12, twelveMonthData.monthlyCashFlow.size)
        val mayPoint = twelveMonthData.monthlyCashFlow.first { it.month == YearMonthKey(2025, 5) }
        assertEquals(BigDecimal("10000.00"), mayPoint.incomeMxn)
        assertEquals(BigDecimal("3500.00"), mayPoint.expenseMxn)
        assertEquals(BigDecimal("7500.00"), twelveMonthData.topExpenseCategories[0].amountMxn)
    }

    @Test
    fun singleMonthModeEmitsDailyCashFlowAndNavigatesMonths() = runTest(dispatcher) {
        val env = TestEnv()
        env.seedSampleData()
        val viewModel = env.createViewModel(referenceMonth = YearMonthKey(2026, 3))

        viewModel.onSelectRange(ChartRange.SINGLE_MONTH)
        val marchState = viewModel.uiState.first {
            !it.isLoading && it.selectedRange == ChartRange.SINGLE_MONTH
        }
        val marchData = assertNotNull(marchState.data)

        assertEquals(YearMonthKey(2026, 3), marchState.selectedMonth)
        assertEquals(31, marchData.dailyCashFlow.size)
        assertEquals(BigDecimal("15000.00"), marchData.dailyCashFlow[0].incomeMxn)
        assertEquals(BigDecimal("4000.00"), marchData.dailyCashFlow[4].expenseMxn)
        assertTrue(assertNotNull(marchData.projection).isUnlocked)

        viewModel.onPreviousMonth()
        val febState = viewModel.uiState.first {
            !it.isLoading && it.selectedMonth == YearMonthKey(2026, 2)
        }
        val febData = assertNotNull(febState.data)
        assertEquals(28, febData.dailyCashFlow.size)
        assertEquals(BigDecimal("1500.00"), febData.dailyCashFlow[13].expenseMxn)

        viewModel.onNextMonth()
        val backToMarch = viewModel.uiState.first {
            !it.isLoading && it.selectedMonth == YearMonthKey(2026, 3)
        }
        assertEquals(YearMonthKey(2026, 3), backToMarch.selectedMonth)
    }

    private class TestEnv {
        val accountRepository = FakeAccountRepository()
        val categoryRepository = FakeCategoryRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository)
        val preferencesRepository = FakePreferencesRepository()

        fun createViewModel(referenceMonth: YearMonthKey): ChartsViewModel = ChartsViewModel(
            observeFinancialChartsUseCase = ObserveFinancialChartsUseCase(
                accountRepository = accountRepository,
                transactionRepository = transactionRepository,
                categoryRepository = categoryRepository,
                preferencesRepository = preferencesRepository,
            ),
            referenceMonth = referenceMonth,
        )

        suspend fun seedSampleData() {
            val debit = saveAccount(
                Account(
                    name = "Nomina",
                    alias = "Nomina",
                    type = AccountType.DEBIT,
                    currency = CurrencyCode.MXN,
                    lastFourDigits = "1234",
                    initialBalance = BigDecimal("20000.00"),
                    currentBalance = BigDecimal("20000.00"),
                ),
            )
            val credit = saveAccount(
                Account(
                    name = "Tarjeta",
                    alias = "Tarjeta",
                    type = AccountType.CREDIT_CARD,
                    currency = CurrencyCode.MXN,
                    lastFourDigits = "5678",
                    initialDebt = BigDecimal("3000.00"),
                    currentDebt = BigDecimal("3000.00"),
                ),
            )
            val incomeCat = categoryRepository.save(
                Category(name = "Salario", type = CategoryType.INCOME, iconName = "work"),
            )
            val housingCat = categoryRepository.save(
                Category(name = "Vivienda", type = CategoryType.EXPENSE, iconName = "home"),
            )
            val foodCat = categoryRepository.save(
                Category(name = "Alimentos", type = CategoryType.EXPENSE, iconName = "restaurant"),
            )
            val transferCat = categoryRepository.save(
                Category(name = "Traspasos", type = CategoryType.EXPENSE, iconName = "swap"),
            )

            record(LocalDate(2026, 3, 1), debit, null, incomeCat, "Quincena", "15000.00", TransactionType.INCOME)
            record(LocalDate(2026, 3, 5), debit, null, housingCat, "Renta", "4000.00", TransactionType.EXPENSE)
            record(LocalDate(2026, 3, 10), debit, credit, transferCat, "Pago TDC", "2000.00", TransactionType.TRANSFER)
            record(LocalDate(2026, 2, 14), debit, null, foodCat, "Despensa", "1500.00", TransactionType.EXPENSE)
            record(LocalDate(2025, 5, 1), debit, null, incomeCat, "Bono", "10000.00", TransactionType.INCOME)
            record(LocalDate(2025, 5, 15), debit, null, housingCat, "Renta mayo", "3500.00", TransactionType.EXPENSE)
        }

        private suspend fun saveAccount(account: Account): Account {
            val id = accountRepository.save(account)
            return account.copy(id = id)
        }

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
}
