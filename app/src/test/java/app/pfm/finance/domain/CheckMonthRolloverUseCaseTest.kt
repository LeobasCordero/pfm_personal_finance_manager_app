package app.pfm.finance.domain

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.usecase.CheckMonthRolloverUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class CheckMonthRolloverUseCaseTest {
    private val currentDate = LocalDate(2026, 4, 15)
    private val currentMonth = YearMonthKey(year = 2026, month = 4)

    @Test
    fun earlierReconciledMonthWithActiveAccountsNeedsReconciliation() = runTest {
        val fixture = createFixture()
        fixture.saveActiveDebit()
        fixture.preferencesRepository.updateLastReconciledMonth(YearMonthKey(year = 2026, month = 3))

        val status = fixture.useCase.observeStatus(today = currentDate).first()

        assertTrue(status.needsReconciliation)
        assertEquals(currentMonth, status.currentMonth)
        assertEquals(YearMonthKey(year = 2026, month = 3), status.lastReconciledMonth)
        assertEquals(1, status.activeAccountCount)
    }

    @Test
    fun alreadyReconciledMonthDoesNotNeedReconciliation() = runTest {
        val fixture = createFixture()
        fixture.saveActiveDebit()
        fixture.preferencesRepository.updateLastReconciledMonth(currentMonth)

        val status = fixture.useCase.observeStatus(today = currentDate).first()

        assertFalse(status.needsReconciliation)
        assertEquals(currentMonth, status.lastReconciledMonth)
        assertEquals(1, status.activeAccountCount)
    }

    @Test
    fun noActiveAccountsDoesNotNeedReconciliation() = runTest {
        val fixture = createFixture()
        fixture.preferencesRepository.updateLastReconciledMonth(YearMonthKey(year = 2026, month = 2))

        val status = fixture.useCase.observeStatus(today = currentDate).first()

        assertFalse(status.needsReconciliation)
        assertEquals(0, status.activeAccountCount)
    }

    @Test
    fun confirmingCurrentBalancesPersistsMonthAndClearsPendingState() = runTest {
        val fixture = createFixture()
        fixture.saveActiveDebit()

        val before = fixture.useCase.observeStatus(today = currentDate).first()
        assertTrue(before.needsReconciliation)

        val result = fixture.useCase.confirmCurrentBalances(currentMonth)
        assertEquals(DomainResult.Success(Unit), result)

        val after = fixture.useCase.observeStatus(today = currentDate).first()
        assertFalse(after.needsReconciliation)
        assertEquals(currentMonth, after.lastReconciledMonth)
    }

    private fun createFixture(): Fixture {
        val accountRepository = FakeAccountRepository()
        val preferencesRepository = FakePreferencesRepository()
        val useCase = CheckMonthRolloverUseCase(
            accountRepository = accountRepository,
            preferencesRepository = preferencesRepository,
        )
        return Fixture(accountRepository, preferencesRepository, useCase)
    }

    private class Fixture(
        val accountRepository: FakeAccountRepository,
        val preferencesRepository: FakePreferencesRepository,
        val useCase: CheckMonthRolloverUseCase,
    ) {
        suspend fun saveActiveDebit(): Account {
            val account = Account(
                name = "Debito",
                alias = "Nomina",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                lastFourDigits = "1234",
                initialBalance = BigDecimal("5000.00"),
                currentBalance = BigDecimal("5000.00"),
            )
            return account.copy(id = accountRepository.save(account))
        }
    }
}
