package app.pfm.finance.presentation

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.FakeAccountRepository
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.usecase.DeactivateAccountUseCase
import app.pfm.finance.domain.usecase.SaveAccountUseCase
import app.pfm.finance.presentation.accounts.AccountsFeedback
import app.pfm.finance.presentation.accounts.AccountsViewModel
import app.pfm.finance.presentation.accounts.LiabilityField
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.testng.annotations.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountsViewModelTest : MainDispatcherRule() {
    @Test
    fun savesValidDebitAccountWithAliasAndLastFourDigits() = runTest(dispatcher) {
        val repository = FakeAccountRepository()
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.onNameChange("BBVA Nomina")
        viewModel.onAliasChange("Nomina principal")
        viewModel.onTypeChange(AccountType.DEBIT)
        viewModel.onCurrencyChange(CurrencyCode.MXN)
        viewModel.onInitialAmountChange("12500.50")
        viewModel.onLastFourChange("4821")
        viewModel.onSaveAccount()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(AccountsFeedback.SAVED, state.feedback)
        assertNull(state.error)
        assertEquals(1, state.accounts.size)
        val saved = state.accounts.single()
        assertEquals("BBVA Nomina", saved.name)
        assertEquals("Nomina principal", saved.alias)
        assertEquals(AccountType.DEBIT, saved.type)
        assertEquals(CurrencyCode.MXN, saved.currency)
        assertEquals("4821", saved.lastFourDigits)
        assertEquals(BigDecimal("12500.50"), saved.initialBalance)
        assertEquals(BigDecimal("12500.50"), saved.currentBalance)
    }

    @Test
    fun switchingTypeToCashClearsLastFourAndDoesNotSendThem() = runTest(dispatcher) {
        val repository = FakeAccountRepository()
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.onNameChange("Cartera")
        viewModel.onAliasChange("Efectivo diario")
        viewModel.onTypeChange(AccountType.DEBIT)
        viewModel.onLastFourChange("9012")
        assertEquals("9012", viewModel.state.value.lastFour)

        viewModel.onTypeChange(AccountType.CASH)
        assertEquals("", viewModel.state.value.lastFour)
        assertFalse(viewModel.state.value.showLastFour)

        viewModel.onLastFourChange("1234")
        assertEquals("", viewModel.state.value.lastFour)

        viewModel.onInitialAmountChange("800")
        viewModel.onSaveAccount()
        advanceUntilIdle()

        val saved = viewModel.state.value.accounts.single()
        assertEquals(AccountType.CASH, saved.type)
        assertEquals("", saved.lastFourDigits)
        assertEquals(BigDecimal("800"), saved.currentBalance)
    }

    @Test
    fun editsExistingAccountAndUpdatesIt() = runTest(dispatcher) {
        val repository = FakeAccountRepository()
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.onNameChange("Nu Credito")
        viewModel.onAliasChange("Tarjeta morada")
        viewModel.onTypeChange(AccountType.CREDIT_CARD)
        viewModel.onInitialAmountChange("3500")
        viewModel.onLastFourChange("7711")
        viewModel.onLiabilityFieldChange(LiabilityField.MINIMUM_PAYMENT, "450")
        viewModel.onLiabilityFieldChange(LiabilityField.CUTOFF_DAY, "15")
        viewModel.onLiabilityFieldChange(LiabilityField.PAYMENT_DUE_DAY, "28")
        viewModel.onLiabilityFieldChange(LiabilityField.ANNUAL_INTEREST_RATE, "42.50")
        viewModel.onSaveAccount()
        advanceUntilIdle()

        val original = viewModel.state.value.accounts.single()
        viewModel.onEditAccount(original)
        assertTrue(viewModel.state.value.isEditing)
        assertEquals("Tarjeta morada", viewModel.state.value.alias)

        viewModel.onAliasChange("Nu principal")
        viewModel.onLastFourChange("8822")
        viewModel.onSaveAccount()
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isEditing)
        assertEquals(1, viewModel.state.value.accounts.size)
        val updated = viewModel.state.value.accounts.single()
        assertEquals(original.id, updated.id)
        assertEquals("Nu principal", updated.alias)
        assertEquals("8822", updated.lastFourDigits)
        assertEquals(BigDecimal("3500"), updated.currentDebt)
        assertEquals(BigDecimal("450"), updated.minimumMonthlyPayment)
        assertEquals(15, updated.cutoffDay)
        assertEquals(28, updated.paymentDueDay)
        assertEquals(BigDecimal("42.5"), updated.annualInterestRate)
    }

    @Test
    fun deactivatingAccountRemovesItFromActiveAccountsWithoutDeletingHistory() = runTest(dispatcher) {
        val repository = FakeAccountRepository()
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.onNameChange("Efectivo viaje")
        viewModel.onAliasChange("Viaje")
        viewModel.onTypeChange(AccountType.CASH)
        viewModel.onInitialAmountChange("1000")
        viewModel.onSaveAccount()
        advanceUntilIdle()

        val saved = viewModel.state.value.accounts.single()
        viewModel.onDeactivateAccount(saved.id)
        advanceUntilIdle()

        assertEquals(AccountsFeedback.DEACTIVATED, viewModel.state.value.feedback)
        assertTrue(viewModel.state.value.accounts.isEmpty())
        val allAccounts = repository.observeAllAccounts().first()
        assertEquals(1, allAccounts.size)
        assertFalse(allAccounts.single().isActive)
    }

    @Test
    fun rejectsBlankAliasWithDomainError() = runTest(dispatcher) {
        val repository = FakeAccountRepository()
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.onNameChange("Cuenta sin alias")
        viewModel.onSaveAccount()
        advanceUntilIdle()

        assertEquals(DomainError.EmptyAlias, viewModel.state.value.error)
        assertNull(viewModel.state.value.feedback)
        assertTrue(viewModel.state.value.accounts.isEmpty())
    }

    private fun createViewModel(repository: FakeAccountRepository): AccountsViewModel =
        AccountsViewModel(
            accountRepository = repository,
            saveAccountUseCase = SaveAccountUseCase(repository),
            deactivateAccountUseCase = DeactivateAccountUseCase(repository),
        )
}
