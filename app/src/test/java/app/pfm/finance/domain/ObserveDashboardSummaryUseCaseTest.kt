package app.pfm.finance.domain

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.usecase.ObserveDashboardSummaryUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class ObserveDashboardSummaryUseCaseTest {
    private val sampleDate = LocalDate(2026, 4, 15)

    @Test
    fun mixedMxnAndUsdActiveAccountsComputeLiquidityDebtAndNetBalance() = runTest {
        val fixture = createFixture()
        fixture.setUsdRate("19.50")
        fixture.saveDebit(balance = "10000.00")
        fixture.saveUsdCash(balance = "200.00")
        fixture.saveCreditCard(debt = "4500.00")
        fixture.saveDebit(balance = "9999.00", isActive = false)

        val summary = fixture.useCase(today = sampleDate).first()

        assertEquals(BigDecimal("13900.00"), summary.totalLiquidityMxn)
        assertEquals(BigDecimal("4500.00"), summary.totalDebtMxn)
        assertEquals(BigDecimal("9400.00"), summary.netBalanceMxn)
        assertEquals(BigDecimal("19.50"), summary.usdExchangeRate)
        assertEquals(3, summary.activeAccounts.size)
        assertEquals(YearMonthKey(year = 2026, month = 4), summary.currentMonth)
    }

    @Test
    fun noActiveAccountsReturnsZerosAndEmptyList() = runTest {
        val fixture = createFixture()

        val summary = fixture.useCase(today = sampleDate).first()

        assertEquals(BigDecimal("0.00"), summary.totalLiquidityMxn)
        assertEquals(BigDecimal("0.00"), summary.totalDebtMxn)
        assertEquals(BigDecimal("0.00"), summary.netBalanceMxn)
        assertEquals(BigDecimal("0.00"), summary.monthlyIncomeMxn)
        assertEquals(BigDecimal("0.00"), summary.monthlyExpenseMxn)
        assertTrue(summary.activeAccounts.isEmpty())
        assertEquals(YearMonthKey(year = 2026, month = 4), summary.currentMonth)
    }

    @Test
    fun monthlySummaryExcludesTransfersFromIncomeAndExpense() = runTest {
        val fixture = createFixture()
        fixture.setUsdRate("20.00")
        val debit = fixture.saveDebit(balance = "8000.00")
        val usdCash = fixture.saveUsdCash(balance = "100.00")
        val card = fixture.saveCreditCard(debt = "3000.00")

        fixture.recordMovement(
            date = LocalDate(2026, 4, 2),
            source = debit,
            amount = "15000.00",
            type = TransactionType.INCOME,
            concept = "Quincena",
        )
        fixture.recordMovement(
            date = LocalDate(2026, 4, 5),
            source = usdCash,
            amount = "50.00",
            type = TransactionType.EXPENSE,
            concept = "Hotel",
        )
        fixture.recordMovement(
            date = LocalDate(2026, 4, 10),
            source = debit,
            target = card,
            amount = "2000.00",
            type = TransactionType.TRANSFER,
            concept = "Pago TDC",
        )
        fixture.recordMovement(
            date = LocalDate(2026, 3, 28),
            source = debit,
            amount = "9000.00",
            type = TransactionType.INCOME,
            concept = "Ingreso mes anterior",
        )

        val summary = fixture.useCase(today = sampleDate).first()

        assertEquals(BigDecimal("15000.00"), summary.monthlyIncomeMxn)
        assertEquals(BigDecimal("1000.00"), summary.monthlyExpenseMxn)
    }

    private fun createFixture(): Fixture {
        val accountRepository = FakeAccountRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository)
        val preferencesRepository = FakePreferencesRepository()
        val useCase = ObserveDashboardSummaryUseCase(
            accountRepository = accountRepository,
            transactionRepository = transactionRepository,
            preferencesRepository = preferencesRepository,
        )
        return Fixture(accountRepository, transactionRepository, preferencesRepository, useCase)
    }

    private class Fixture(
        val accountRepository: FakeAccountRepository,
        val transactionRepository: FakeTransactionRepository,
        val preferencesRepository: FakePreferencesRepository,
        val useCase: ObserveDashboardSummaryUseCase,
    ) {
        suspend fun setUsdRate(rate: String) {
            preferencesRepository.updateUsdExchangeRate(
                rate = BigDecimal(rate),
                updatedAt = Instant.parse("2026-04-15T12:00:00Z"),
            )
        }

        suspend fun saveDebit(balance: String, isActive: Boolean = true): Account {
            val account = Account(
                name = "Debito",
                alias = if (isActive) "Nomina" else "Inactiva",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                lastFourDigits = "1234",
                initialBalance = BigDecimal(balance),
                currentBalance = BigDecimal(balance),
                isActive = isActive,
            )
            return account.copy(id = accountRepository.save(account))
        }

        suspend fun saveUsdCash(balance: String): Account {
            val account = Account(
                name = "Efectivo USD",
                alias = "Dolares",
                type = AccountType.CASH,
                currency = CurrencyCode.USD,
                initialBalance = BigDecimal(balance),
                currentBalance = BigDecimal(balance),
            )
            return account.copy(id = accountRepository.save(account))
        }

        suspend fun saveCreditCard(debt: String): Account {
            val account = Account(
                name = "TDC",
                alias = "Oro",
                type = AccountType.CREDIT_CARD,
                currency = CurrencyCode.MXN,
                lastFourDigits = "5678",
                initialDebt = BigDecimal(debt),
                currentDebt = BigDecimal(debt),
            )
            return account.copy(id = accountRepository.save(account))
        }

        suspend fun recordMovement(
            date: LocalDate,
            source: Account,
            amount: String,
            type: TransactionType,
            concept: String,
            target: Account? = null,
        ) {
            transactionRepository.recordTransaction(
                transaction = Transaction(
                    date = date,
                    accountId = source.id,
                    targetAccountId = target?.id,
                    categoryId = 1L,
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
