package app.pfm.finance.presentation

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.FakeAccountRepository
import app.pfm.finance.domain.FakePreferencesRepository
import app.pfm.finance.domain.FakeTransactionRepository
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.usecase.CheckMonthRolloverUseCase
import app.pfm.finance.domain.usecase.ObserveDashboardSummaryUseCase
import app.pfm.finance.presentation.dashboard.DashboardViewModel
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.testng.annotations.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest : MainDispatcherRule() {
    @Test
    fun emitsSummaryWithMixedCurrencyAccountsAndExcludesTransfers() = runTest(dispatcher) {
        val accountRepository = FakeAccountRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository)
        val preferencesRepository = FakePreferencesRepository()

        preferencesRepository.updateUsdExchangeRate(
            rate = BigDecimal("20.00"),
            updatedAt = Instant.fromEpochSeconds(1_700_000_000L),
        )
        val seeded = seedMixedAccounts(accountRepository)
        seedCurrentMonthTransactions(transactionRepository, seeded)

        val viewModel = createViewModel(accountRepository, transactionRepository, preferencesRepository)
        val state = viewModel.state.first { !it.isLoading }

        assertFalse(state.isLoading)
        val summary = assertNotNull(state.summary)
        assertEquals(BigDecimal("15000.00"), summary.totalLiquidityMxn)
        assertEquals(BigDecimal("5000.00"), summary.totalDebtMxn)
        assertEquals(BigDecimal("10000.00"), summary.netBalanceMxn)
        assertEquals(BigDecimal("9000.00"), summary.monthlyIncomeMxn)
        assertEquals(BigDecimal("1200.50"), summary.monthlyExpenseMxn)
        assertEquals(BigDecimal("20.00"), summary.usdExchangeRate)
        assertEquals(4, summary.activeAccounts.size)
    }

    @Test
    fun emitsZeroSummaryAndEmptyAccountsWhenNoActiveAccountsExist() = runTest(dispatcher) {
        val accountRepository = FakeAccountRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository)
        val preferencesRepository = FakePreferencesRepository()

        val viewModel = createViewModel(accountRepository, transactionRepository, preferencesRepository)
        val state = viewModel.state.first { !it.isLoading }

        assertFalse(state.isLoading)
        val summary = assertNotNull(state.summary)
        assertEquals(BigDecimal("0.00"), summary.totalLiquidityMxn)
        assertEquals(BigDecimal("0.00"), summary.totalDebtMxn)
        assertEquals(BigDecimal("0.00"), summary.netBalanceMxn)
        assertEquals(BigDecimal("0.00"), summary.monthlyIncomeMxn)
        assertEquals(BigDecimal("0.00"), summary.monthlyExpenseMxn)
        assertTrue(summary.activeAccounts.isEmpty())
    }

    @Test
    fun flagsRolloverWhenActiveAccountsExistAndLastReconciledMonthIsAbsentOrEarlier() = runTest(dispatcher) {
        val accountRepository = FakeAccountRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository)
        val preferencesRepository = FakePreferencesRepository()

        seedMixedAccounts(accountRepository)
        val viewModel = createViewModel(accountRepository, transactionRepository, preferencesRepository)

        val initialState = viewModel.state.first { !it.isLoading }
        val initialRollover = assertNotNull(initialState.rolloverStatus)
        assertTrue(initialRollover.needsReconciliation)

        val earlierMonth = YearMonthKey(year = initialRollover.currentMonth.year - 1, month = 12)
        preferencesRepository.updateLastReconciledMonth(earlierMonth)

        val updatedState = viewModel.state.first { it.rolloverStatus?.lastReconciledMonth == earlierMonth }
        val updatedRollover = assertNotNull(updatedState.rolloverStatus)
        assertTrue(updatedRollover.needsReconciliation)
    }

    @Test
    fun confirmMonthRolloverPersistsCurrentMonthAndClearsReconciliationFlag() = runTest(dispatcher) {
        val accountRepository = FakeAccountRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository)
        val preferencesRepository = FakePreferencesRepository()

        seedMixedAccounts(accountRepository)
        val viewModel = createViewModel(accountRepository, transactionRepository, preferencesRepository)
        backgroundScope.launch(dispatcher) {
            viewModel.state.collect {}
        }

        val beforeState = viewModel.state.first { !it.isLoading }
        val beforeRollover = assertNotNull(beforeState.rolloverStatus)
        assertTrue(beforeRollover.needsReconciliation)

        viewModel.onConfirmMonthRollover()

        val persistedMonth = preferencesRepository.observePreferences().first().lastReconciledMonth
        assertEquals(beforeRollover.currentMonth, persistedMonth)

        val afterState = viewModel.state.first { it.rolloverStatus?.needsReconciliation == false }
        val afterRollover = assertNotNull(afterState.rolloverStatus)
        assertFalse(afterRollover.needsReconciliation)
        assertFalse(afterState.isConfirmingRollover)
    }

    private suspend fun seedMixedAccounts(repository: FakeAccountRepository): SeededAccounts {
        val debit = Account(
            name = "BBVA Nomina",
            alias = "Nomina",
            type = AccountType.DEBIT,
            currency = CurrencyCode.MXN,
            lastFourDigits = "1234",
            initialBalance = BigDecimal("10000.00"),
            currentBalance = BigDecimal("10000.00"),
        )
        val investment = Account(
            name = "Broker USD",
            alias = "Inversion USD",
            type = AccountType.INVESTMENT,
            currency = CurrencyCode.USD,
            initialBalance = BigDecimal("250.00"),
            currentBalance = BigDecimal("250.00"),
        )
        val credit = Account(
            name = "Nu Credito",
            alias = "Tarjeta Nu",
            type = AccountType.CREDIT_CARD,
            currency = CurrencyCode.MXN,
            lastFourDigits = "5678",
            initialDebt = BigDecimal("3000.00"),
            currentDebt = BigDecimal("3000.00"),
        )
        val loan = Account(
            name = "Prestamo USD",
            alias = "Prestamo",
            type = AccountType.LOAN,
            currency = CurrencyCode.USD,
            initialDebt = BigDecimal("100.00"),
            currentDebt = BigDecimal("100.00"),
        )
        val savedDebit = debit.copy(id = repository.save(debit))
        val savedInvestment = investment.copy(id = repository.save(investment))
        val savedCredit = credit.copy(id = repository.save(credit))
        repository.save(loan)
        return SeededAccounts(savedDebit, savedInvestment, savedCredit)
    }

    private suspend fun seedCurrentMonthTransactions(
        repository: FakeTransactionRepository,
        accounts: SeededAccounts,
    ) {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        repository.recordTransaction(
            transaction = Transaction(
                date = today,
                accountId = accounts.debit.id,
                categoryId = 1L,
                concept = "Quincena",
                amount = BigDecimal("8000.00"),
                type = TransactionType.INCOME,
            ),
            updatedSource = accounts.debit,
            updatedTarget = null,
        )
        repository.recordTransaction(
            transaction = Transaction(
                date = today,
                accountId = accounts.investment.id,
                categoryId = 1L,
                concept = "Dividendos",
                amount = BigDecimal("50.00"),
                type = TransactionType.INCOME,
            ),
            updatedSource = accounts.investment,
            updatedTarget = null,
        )
        repository.recordTransaction(
            transaction = Transaction(
                date = today,
                accountId = accounts.credit.id,
                categoryId = 2L,
                concept = "Supermercado",
                amount = BigDecimal("1200.50"),
                type = TransactionType.EXPENSE,
            ),
            updatedSource = accounts.credit,
            updatedTarget = null,
        )
        repository.recordTransaction(
            transaction = Transaction(
                date = today,
                accountId = accounts.debit.id,
                targetAccountId = accounts.credit.id,
                categoryId = 3L,
                concept = "Pago tarjeta",
                amount = BigDecimal("4000.00"),
                type = TransactionType.TRANSFER,
            ),
            updatedSource = accounts.debit,
            updatedTarget = accounts.credit,
        )
    }

    private fun createViewModel(
        accountRepository: FakeAccountRepository,
        transactionRepository: FakeTransactionRepository,
        preferencesRepository: FakePreferencesRepository,
    ): DashboardViewModel = DashboardViewModel(
        observeDashboardSummaryUseCase = ObserveDashboardSummaryUseCase(
            accountRepository = accountRepository,
            transactionRepository = transactionRepository,
            preferencesRepository = preferencesRepository,
        ),
        checkMonthRolloverUseCase = CheckMonthRolloverUseCase(
            accountRepository = accountRepository,
            preferencesRepository = preferencesRepository,
        ),
    )

    private data class SeededAccounts(
        val debit: Account,
        val investment: Account,
        val credit: Account,
    )
}
