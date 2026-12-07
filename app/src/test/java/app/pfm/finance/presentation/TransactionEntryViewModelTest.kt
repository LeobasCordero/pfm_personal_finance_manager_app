package app.pfm.finance.presentation

import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.FakeAccountRepository
import app.pfm.finance.domain.FakeCategoryRepository
import app.pfm.finance.domain.FakeTransactionRepository
import app.pfm.finance.domain.FakeTransactionTemplateRepository
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.ReceiptDraft
import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.usecase.AddTransactionUseCase
import app.pfm.finance.domain.usecase.ApplyTransactionTemplateUseCase
import app.pfm.finance.domain.usecase.DeactivateTransactionTemplateUseCase
import app.pfm.finance.domain.usecase.ObserveTransactionTemplatesUseCase
import app.pfm.finance.domain.usecase.QueryTransactionsUseCase
import app.pfm.finance.domain.usecase.SaveTransactionTemplateUseCase
import app.pfm.finance.presentation.transactions.TemplateFeedback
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
        assertEquals(2, state.transactions.size)
        val outflow = state.transactions.first { it.accountId == sourceId }
        val inflow = state.transactions.first { it.accountId == targetId }
        assertEquals(TransactionType.TRANSFER, outflow.type)
        assertEquals(targetId, outflow.targetAccountId)
        assertEquals(TransactionType.TRANSFER, inflow.type)
        assertEquals(sourceId, inflow.targetAccountId)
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

    @Test
    fun selectingLoanSaleOrBonusSwitchesToIncomeAndSavesWithSelectedKind() = runTest(dispatcher) {
        val fixture = createFixture()
        val debitId = fixture.accounts.save(
            Account(
                name = "BBVA Debito",
                alias = "Nomina",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                initialBalance = BigDecimal("1000.00"),
                currentBalance = BigDecimal("1000.00"),
            ),
        )
        fixture.categories.save(
            Category(name = "Comida", iconName = "food", type = CategoryType.EXPENSE),
        )
        val incomeCategoryId = fixture.categories.save(
            Category(name = "Ingresos", iconName = "wallet", type = CategoryType.INCOME),
        )
        val viewModel = fixture.createViewModel()
        advanceUntilIdle()

        assertEquals(TransactionType.EXPENSE, viewModel.state.value.type)
        assertEquals(TransactionKind.PURCHASE, viewModel.state.value.selectedKind)

        viewModel.onTypeChange(TransactionType.INCOME)
        viewModel.onKindChange(TransactionKind.LOAN)
        assertEquals(TransactionType.INCOME, viewModel.state.value.type)
        assertEquals(TransactionKind.LOAN, viewModel.state.value.selectedKind)
        assertEquals(incomeCategoryId, viewModel.state.value.selectedCategoryId)

        viewModel.onDateChange("2026-04-16")
        viewModel.onAmountChange("2500.00")
        viewModel.onConceptChange("Prestamo amigo")
        viewModel.onSaveTransaction()
        advanceUntilIdle()

        viewModel.onKindChange(TransactionKind.SALE)
        viewModel.onAmountChange("600.00")
        viewModel.onConceptChange("Venta escritorio")
        viewModel.onSaveTransaction()
        advanceUntilIdle()

        viewModel.onKindChange(TransactionKind.BONUS)
        viewModel.onAmountChange("400.00")
        viewModel.onConceptChange("Bono productividad")
        viewModel.onSaveTransaction()
        advanceUntilIdle()

        val savedKinds = viewModel.state.value.transactions.map { it.kind }.toSet()
        assertEquals(
            setOf(TransactionKind.LOAN, TransactionKind.SALE, TransactionKind.BONUS),
            savedKinds,
        )
        assertEquals(BigDecimal("4500.00"), fixture.accounts.getById(debitId)?.currentBalance)

        viewModel.onResetForm()
        assertEquals(TransactionType.EXPENSE, viewModel.state.value.type)
        assertEquals(TransactionKind.PURCHASE, viewModel.state.value.selectedKind)
    }

    @Test
    fun savingRecurringTemplatePrefillingAndApplyingOneTimeTemplateWorksEndToEnd() = runTest(dispatcher) {
        val fixture = createFixture()
        val debitId = fixture.accounts.save(
            Account(
                name = "BBVA Debito",
                alias = "Nomina",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                initialBalance = BigDecimal("5000.00"),
                currentBalance = BigDecimal("5000.00"),
            ),
        )
        val expenseCategoryId = fixture.categories.save(
            Category(name = "Servicios", iconName = "bolt", type = CategoryType.EXPENSE),
        )
        val viewModel = fixture.createViewModel()
        advanceUntilIdle()

        viewModel.onTypeChange(TransactionType.EXPENSE)
        viewModel.onAccountSelect(debitId)
        viewModel.onCategorySelect(expenseCategoryId)
        viewModel.onDateChange("2026-04-18")
        viewModel.onAmountChange("850.00")
        viewModel.onConceptChange("Internet casa")
        viewModel.onTemplateNameChange("Internet mensual")
        viewModel.onTemplateFrequencyChange(TemplateFrequency.RECURRING)
        viewModel.onTemplateDayOfMonthChange("15")
        viewModel.onSaveAsTemplate()
        advanceUntilIdle()

        assertEquals(TemplateFeedback.Saved, viewModel.state.value.templateFeedback)
        assertEquals("", viewModel.state.value.templateName)
        assertEquals("", viewModel.state.value.templateDayOfMonth)
        val recurringTemplate = viewModel.state.value.templates.single()
        assertEquals("Internet mensual", recurringTemplate.name)
        assertEquals(TemplateFrequency.RECURRING, recurringTemplate.frequency)
        assertEquals(15, recurringTemplate.dayOfMonth)

        viewModel.onAmountChange("120.00")
        viewModel.onConceptChange("Otro gasto")
        viewModel.onPrefillFromTemplate(recurringTemplate)
        assertEquals("850.00", viewModel.state.value.amount)
        assertEquals("Internet casa", viewModel.state.value.concept)

        viewModel.onAmountChange("300.00")
        viewModel.onConceptChange("Lampara escritorio")
        viewModel.onTemplateNameChange("Compra lampara")
        viewModel.onTemplateFrequencyChange(TemplateFrequency.ONE_TIME)
        viewModel.onSaveAsTemplate()
        advanceUntilIdle()

        assertEquals(2, viewModel.state.value.templates.size)
        val oneTimeTemplate = viewModel.state.value.templates.first {
            it.frequency == TemplateFrequency.ONE_TIME
        }

        viewModel.onApplyTemplate(oneTimeTemplate)
        advanceUntilIdle()

        assertEquals(TemplateFeedback.Applied, viewModel.state.value.templateFeedback)
        assertEquals(1, viewModel.state.value.transactions.size)
        assertEquals("Lampara escritorio", viewModel.state.value.transactions.single().concept)
        assertEquals(BigDecimal("4700.00"), fixture.accounts.getById(debitId)?.currentBalance)
        assertEquals(1, viewModel.state.value.templates.size)
        assertEquals(recurringTemplate.id, viewModel.state.value.templates.single().id)
    }

    @Test
    fun applyScannedDraftPrefillsFormWithoutSaving() = runTest(dispatcher) {
        val fixture = createFixture()
        fixture.accounts.save(
            Account(
                name = "BBVA Debito",
                alias = "Nomina",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                initialBalance = BigDecimal("1000.00"),
                currentBalance = BigDecimal("1000.00"),
            ),
        )
        val viewModel = fixture.createViewModel()
        advanceUntilIdle()

        val longConcept = "A".repeat(CaptureLimits.CONCEPT_MAX + 25)
        viewModel.applyScannedDraft(
            ReceiptDraft(
                amount = BigDecimal("249.90"),
                date = LocalDate.parse("2026-04-20"),
                concept = longConcept,
            ),
        )
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals("249.90", state.amount)
        assertEquals("2026-04-20", state.dateText)
        assertEquals(CaptureLimits.CONCEPT_MAX, state.concept.length)
        assertFalse(state.savedFeedback)
        assertFalse(state.invalidDate)
        assertNull(state.error)
        assertTrue(state.transactions.isEmpty())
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
        val templates = FakeTransactionTemplateRepository()
        return TestFixture(accounts, categories, transactions, templates)
    }

    private class TestFixture(
        val accounts: FakeAccountRepository,
        val categories: FakeCategoryRepository,
        val transactions: FakeTransactionRepository,
        val templates: FakeTransactionTemplateRepository,
    ) {
        fun createViewModel(): TransactionEntryViewModel {
            val addTransaction = AddTransactionUseCase(accounts, categories, transactions)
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
            )
        }
    }
}
