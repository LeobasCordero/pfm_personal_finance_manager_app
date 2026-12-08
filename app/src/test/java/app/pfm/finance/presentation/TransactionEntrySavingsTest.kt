package app.pfm.finance.presentation

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.FakeAccountRepository
import app.pfm.finance.domain.FakeCategoryRepository
import app.pfm.finance.domain.FakePreferencesRepository
import app.pfm.finance.domain.FakeSavingsGoalRepository
import app.pfm.finance.domain.FakeTransactionRepository
import app.pfm.finance.domain.FakeTransactionTemplateRepository
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.usecase.AddTransactionUseCase
import app.pfm.finance.domain.usecase.ApplyTransactionTemplateUseCase
import app.pfm.finance.domain.usecase.DeactivateTransactionTemplateUseCase
import app.pfm.finance.domain.usecase.ObserveTransactionTemplatesUseCase
import app.pfm.finance.domain.usecase.QueryTransactionsUseCase
import app.pfm.finance.domain.usecase.SaveTransactionTemplateUseCase
import app.pfm.finance.presentation.transactions.TransactionEntryViewModel
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionEntrySavingsTest : MainDispatcherRule() {
    @Test
    fun savingSavingsMovementUpdatesBothAccountsAndResetsGoalSelection() = runTest(dispatcher) {
        val fixture = createFixture()
        val sourceId = fixture.saveMxnAccount("BBVA Debito", "Nomina", AccountType.DEBIT, "5000.00")
        val targetId = fixture.saveMxnAccount("Cetes Directo", "Fondo Emergencia", AccountType.INVESTMENT, "1000.00")
        fixture.categories.save(
            Category(name = "Ahorro", iconName = "savings", type = CategoryType.EXPENSE),
        )
        val goalId = fixture.goals.upsertGoal(
            SavingsGoal(
                name = "Fondo de emergencia",
                purpose = "Respaldo de 6 meses",
                targetAmount = BigDecimal("50000.00"),
                targetDate = LocalDate.parse("2027-01-01"),
            ),
        )
        val viewModel = fixture.createViewModel()
        advanceUntilIdle()

        viewModel.onTypeChange(TransactionType.SAVINGS)
        viewModel.onAccountSelect(sourceId)
        assertEquals(targetId, viewModel.state.value.targetAccountId)

        viewModel.onGoalSelect(goalId)
        viewModel.onDateChange("2026-05-01")
        viewModel.onAmountChange("1500.00")
        viewModel.onConceptChange("Aporte mensual")
        viewModel.onSaveTransaction()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.savedFeedback)
        assertNull(state.error)
        assertNull(state.selectedGoalId)
        assertEquals(2, state.transactions.size)
        val outflow = state.transactions.first { it.accountId == sourceId }
        val inflow = state.transactions.first { it.accountId == targetId }
        assertEquals(TransactionType.SAVINGS, outflow.type)
        assertEquals(targetId, outflow.targetAccountId)
        assertEquals(goalId, outflow.goalId)
        assertEquals(TransactionType.SAVINGS, inflow.type)
        assertEquals(sourceId, inflow.targetAccountId)
        assertEquals(BigDecimal("3500.00"), fixture.accounts.getById(sourceId)?.currentBalance)
        assertEquals(BigDecimal("2500.00"), fixture.accounts.getById(targetId)?.currentBalance)

        viewModel.onGoalSelect(goalId)
        viewModel.onTypeChange(TransactionType.EXPENSE)
        assertNull(viewModel.state.value.selectedGoalId)
        assertNull(viewModel.state.value.targetAccountId)
    }

    @Test
    fun allAccountsRetainsDeactivatedAccountsWhileActiveAccountsExcludesThem() = runTest(dispatcher) {
        val fixture = createFixture()
        val activeId = fixture.accounts.save(
            Account(
                name = "BBVA Debito",
                alias = "Nomina",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                initialBalance = BigDecimal("2000.00"),
                currentBalance = BigDecimal("2000.00"),
            ),
        )
        val deactivatedId = fixture.accounts.save(
            Account(
                name = "Cuenta Vieja",
                alias = "Antigua",
                type = AccountType.CASH,
                currency = CurrencyCode.MXN,
                initialBalance = BigDecimal("300.00"),
                currentBalance = BigDecimal("300.00"),
            ),
        )
        val viewModel = fixture.createViewModel()
        advanceUntilIdle()

        assertEquals(2, viewModel.state.value.accounts.size)
        assertEquals(2, viewModel.state.value.allAccounts.size)

        fixture.accounts.deactivate(deactivatedId)
        advanceUntilIdle()

        assertEquals(listOf(activeId), viewModel.state.value.accounts.map { it.id })
        assertEquals(setOf(activeId, deactivatedId), viewModel.state.value.allAccounts.map { it.id }.toSet())
    }

    @Test
    fun prefillFromSavingsTemplatePopulatesTypeTargetAccountAmountAndConcept() = runTest(dispatcher) {
        val fixture = createFixture()
        val sourceId = fixture.accounts.save(
            Account(
                name = "BBVA Debito",
                alias = "Nomina",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                initialBalance = BigDecimal("8000.00"),
                currentBalance = BigDecimal("8000.00"),
            ),
        )
        val targetId = fixture.accounts.save(
            Account(
                name = "Nu Cajita",
                alias = "Cajita",
                type = AccountType.INVESTMENT,
                currency = CurrencyCode.MXN,
                initialBalance = BigDecimal("2000.00"),
                currentBalance = BigDecimal("2000.00"),
            ),
        )
        val categoryId = fixture.categories.save(
            Category(name = "Ahorro", iconName = "savings", type = CategoryType.EXPENSE),
        )
        val viewModel = fixture.createViewModel()
        advanceUntilIdle()

        val savingsTemplate = TransactionTemplate(
            id = 10L,
            name = "Ahorro quincenal",
            type = TransactionType.SAVINGS,
            kind = TransactionKind.PURCHASE,
            frequency = TemplateFrequency.FREQUENT,
            accountId = sourceId,
            targetAccountId = targetId,
            categoryId = categoryId,
            concept = "Reserva cajita",
            amount = BigDecimal("1250.00"),
        )
        viewModel.onPrefillFromTemplate(savingsTemplate)

        val state = viewModel.state.value
        assertEquals(TransactionType.SAVINGS, state.type)
        assertEquals(sourceId, state.selectedAccountId)
        assertEquals(targetId, state.targetAccountId)
        assertEquals(categoryId, state.selectedCategoryId)
        assertEquals("1250.00", state.amount)
        assertEquals("Reserva cajita", state.concept)
    }

    private fun createFixture(): TestFixture {
        val accounts = FakeAccountRepository()
        val categories = FakeCategoryRepository()
        val transactions = FakeTransactionRepository(accounts)
        val templates = FakeTransactionTemplateRepository()
        val goals = FakeSavingsGoalRepository()
        val preferences = FakePreferencesRepository()
        return TestFixture(accounts, categories, transactions, templates, goals, preferences)
    }

    private class TestFixture(
        val accounts: FakeAccountRepository,
        val categories: FakeCategoryRepository,
        val transactions: FakeTransactionRepository,
        val templates: FakeTransactionTemplateRepository,
        val goals: FakeSavingsGoalRepository,
        val preferences: FakePreferencesRepository,
    ) {
        suspend fun saveMxnAccount(
            name: String,
            alias: String,
            type: AccountType,
            balance: String,
        ): Long = accounts.save(
            Account(
                name = name,
                alias = alias,
                type = type,
                currency = CurrencyCode.MXN,
                initialBalance = BigDecimal(balance),
                currentBalance = BigDecimal(balance),
            ),
        )

        fun createViewModel(): TransactionEntryViewModel {
            val addTransaction = AddTransactionUseCase(
                accountRepository = accounts,
                categoryRepository = categories,
                transactionRepository = transactions,
                savingsGoalRepository = goals,
                preferencesRepository = preferences,
            )
            return TransactionEntryViewModel(
                accountRepository = accounts,
                categoryRepository = categories,
                addTransactionUseCase = addTransaction,
                queryTransactionsUseCase = QueryTransactionsUseCase(transactions),
                observeTransactionTemplatesUseCase = ObserveTransactionTemplatesUseCase(templates),
                saveTransactionTemplateUseCase = SaveTransactionTemplateUseCase(
                    accountRepository = accounts,
                    categoryRepository = categories,
                    templateRepository = templates,
                ),
                deactivateTransactionTemplateUseCase = DeactivateTransactionTemplateUseCase(templates),
                applyTransactionTemplateUseCase = ApplyTransactionTemplateUseCase(
                    addTransactionUseCase = addTransaction,
                    templateRepository = templates,
                ),
                savingsGoalRepository = goals,
                preferencesRepository = preferences,
            )
        }
    }
}
