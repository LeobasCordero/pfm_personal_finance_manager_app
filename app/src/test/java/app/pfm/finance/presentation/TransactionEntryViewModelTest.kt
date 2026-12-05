package app.pfm.finance.presentation

import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.FakeAccountRepository
import app.pfm.finance.domain.FakeCategoryRepository
import app.pfm.finance.domain.FakeTransactionRepository
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.usecase.AddTransactionUseCase
import app.pfm.finance.domain.usecase.QueryTransactionsUseCase
import app.pfm.finance.presentation.transactions.TransactionEntryViewModel
import app.pfm.finance.presentation.transactions.TransactionFilterAction
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionEntryViewModelTest : MainDispatcherRule() {
    @Test
    fun savingExpenseRecordsTransactionUpdatesAccountAndClearsForm() = runTest(dispatcher) {
        val fixture = createFixture()
        val debitId = fixture.accounts.save(
            Account(
                name = "BBVA Debito",
                alias = "Nomina",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                initialBalance = BigDecimal("2000.00"),
                currentBalance = BigDecimal("2000.00"),
            ),
        )
        val foodCategoryId = fixture.categories.save(
            Category(name = "Alimentos", iconName = "food", type = CategoryType.EXPENSE),
        )
        val viewModel = fixture.createViewModel()
        advanceUntilIdle()

        viewModel.onTypeChange(TransactionType.EXPENSE)
        viewModel.onAccountSelect(debitId)
        viewModel.onCategorySelect(foodCategoryId)
        viewModel.onDateChange("2026-04-10")
        viewModel.onAmountChange("350.25")
        viewModel.onConceptChange("Supermercado semanal")
        viewModel.onSaveTransaction()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.savedFeedback)
        assertNull(state.error)
        assertFalse(state.invalidDate)
        assertEquals("", state.amount)
        assertEquals("", state.concept)
        assertEquals(1, state.transactions.size)
        val saved = state.transactions.single()
        assertEquals(TransactionType.EXPENSE, saved.type)
        assertEquals(LocalDate.parse("2026-04-10"), saved.date)
        assertEquals(BigDecimal("350.25"), saved.amount)
        assertEquals("Supermercado semanal", saved.concept)
        assertEquals(BigDecimal("1649.75"), fixture.accounts.getById(debitId)?.currentBalance)
    }

    @Test
    fun savingTransferBetweenTwoAccountsUpdatesBothBalances() = runTest(dispatcher) {
        val fixture = createFixture()
        val sourceId = fixture.accounts.save(
            Account(
                name = "BBVA Debito",
                alias = "Nomina",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                initialBalance = BigDecimal("5000.00"),
                currentBalance = BigDecimal("5000.00"),
            ),
        )
        val targetId = fixture.accounts.save(
            Account(
                name = "Efectivo",
                alias = "Cartera",
                type = AccountType.CASH,
                currency = CurrencyCode.MXN,
                initialBalance = BigDecimal("200.00"),
                currentBalance = BigDecimal("200.00"),
            ),
        )
        fixture.categories.save(
            Category(name = "Traspasos", iconName = "swap", type = CategoryType.EXPENSE),
        )
        val viewModel = fixture.createViewModel()
        advanceUntilIdle()

        viewModel.onTypeChange(TransactionType.TRANSFER)
        viewModel.onAccountSelect(sourceId)
        viewModel.onTargetAccountSelect(targetId)
        viewModel.onDateChange("2026-04-12")
        viewModel.onAmountChange("1000")
        viewModel.onConceptChange("Retiro cajero")
        viewModel.onSaveTransaction()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.savedFeedback)
        assertNull(state.error)
        val saved = state.transactions.single()
        assertEquals(TransactionType.TRANSFER, saved.type)
        assertEquals(sourceId, saved.accountId)
        assertEquals(targetId, saved.targetAccountId)
        assertEquals(BigDecimal("4000.00"), fixture.accounts.getById(sourceId)?.currentBalance)
        assertEquals(BigDecimal("1200.00"), fixture.accounts.getById(targetId)?.currentBalance)
    }

    @Test
    fun filteringByTypeAccountAndConceptReturnsOnlyMatchingMovements() = runTest(dispatcher) {
        val fixture = createFixture()
        val debitId = fixture.accounts.save(
            Account(
                name = "BBVA Debito",
                alias = "Nomina",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                initialBalance = BigDecimal("10000"),
                currentBalance = BigDecimal("10000"),
            ),
        )
        val cashId = fixture.accounts.save(
            Account(
                name = "Efectivo",
                alias = "Cartera",
                type = AccountType.CASH,
                currency = CurrencyCode.MXN,
                initialBalance = BigDecimal("1000"),
                currentBalance = BigDecimal("1000"),
            ),
        )
        val expenseCat = fixture.categories.save(
            Category(name = "Comida", iconName = "food", type = CategoryType.EXPENSE),
        )
        val incomeCat = fixture.categories.save(
            Category(name = "Salario", iconName = "salary", type = CategoryType.INCOME),
        )
        val viewModel = fixture.createViewModel()
        advanceUntilIdle()

        recordEntry(viewModel, TransactionType.EXPENSE, debitId, expenseCat, "150", "Cafe oficina")
        advanceUntilIdle()
        recordEntry(viewModel, TransactionType.EXPENSE, cashId, expenseCat, "80", "Tacos cena")
        advanceUntilIdle()
        recordEntry(viewModel, TransactionType.INCOME, debitId, incomeCat, "5000", "Pago quincena")
        advanceUntilIdle()

        assertEquals(3, viewModel.state.value.transactions.size)

        viewModel.onFilterAction(TransactionFilterAction.Type(TransactionType.EXPENSE))
        advanceUntilIdle()
        assertEquals(2, viewModel.state.value.transactions.size)

        viewModel.onFilterAction(TransactionFilterAction.Account(debitId))
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.transactions.size)
        assertEquals("Cafe oficina", viewModel.state.value.transactions.single().concept)

        viewModel.onFilterAction(TransactionFilterAction.Concept("tacos"))
        advanceUntilIdle()
        assertTrue(viewModel.state.value.transactions.isEmpty())

        viewModel.onClearFilters()
        advanceUntilIdle()
        assertEquals(3, viewModel.state.value.transactions.size)

        viewModel.onFilterAction(TransactionFilterAction.Concept("tacos"))
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.transactions.size)
        assertEquals("Tacos cena", viewModel.state.value.transactions.single().concept)
    }

    @Test
    fun invalidDateOrEmptyAmountSetsErrorWithoutSaving() = runTest(dispatcher) {
        val fixture = createFixture()
        fixture.accounts.save(
            Account(
                name = "BBVA Debito",
                alias = "Nomina",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                initialBalance = BigDecimal("1000"),
                currentBalance = BigDecimal("1000"),
            ),
        )
        fixture.categories.save(
            Category(name = "General", iconName = "tag", type = CategoryType.EXPENSE),
        )
        val viewModel = fixture.createViewModel()
        advanceUntilIdle()

        viewModel.onDateChange("2026-99-99")
        viewModel.onAmountChange("100")
        viewModel.onSaveTransaction()
        advanceUntilIdle()

        assertTrue(viewModel.state.value.invalidDate)
        assertFalse(viewModel.state.value.savedFeedback)
        assertTrue(viewModel.state.value.transactions.isEmpty())

        viewModel.onDateChange("2026-04-15")
        viewModel.onAmountChange("")
        viewModel.onSaveTransaction()
        advanceUntilIdle()

        assertFalse(viewModel.state.value.invalidDate)
        assertEquals(
            DomainError.CaptureValidation(DomainField.AMOUNT, CaptureIssue.NotANumber),
            viewModel.state.value.error,
        )
        assertFalse(viewModel.state.value.savedFeedback)
        assertTrue(viewModel.state.value.transactions.isEmpty())
    }

    private fun recordEntry(
        viewModel: TransactionEntryViewModel,
        type: TransactionType,
        accountId: Long,
        categoryId: Long,
        amount: String,
        concept: String,
    ) {
        viewModel.onTypeChange(type)
        viewModel.onAccountSelect(accountId)
        viewModel.onCategorySelect(categoryId)
        viewModel.onAmountChange(amount)
        viewModel.onConceptChange(concept)
        viewModel.onSaveTransaction()
    }

    private fun createFixture(): TestFixture {
        val accounts = FakeAccountRepository()
        val categories = FakeCategoryRepository()
        val transactions = FakeTransactionRepository(accounts)
        return TestFixture(accounts, categories, transactions)
    }

    private class TestFixture(
        val accounts: FakeAccountRepository,
        val categories: FakeCategoryRepository,
        val transactions: FakeTransactionRepository,
    ) {
        fun createViewModel(): TransactionEntryViewModel = TransactionEntryViewModel(
            accountRepository = accounts,
            categoryRepository = categories,
            addTransactionUseCase = AddTransactionUseCase(accounts, categories, transactions),
            queryTransactionsUseCase = QueryTransactionsUseCase(transactions),
        )
    }
}
