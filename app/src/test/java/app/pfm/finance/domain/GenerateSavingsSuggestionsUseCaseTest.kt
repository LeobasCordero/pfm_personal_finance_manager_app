package app.pfm.finance.domain

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.usecase.GenerateSavingsSuggestionsUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class GenerateSavingsSuggestionsUseCaseTest {
    private val sampleDate = LocalDate(2026, 4, 15)

    @Test
    fun computesViableSavingsExcludesTransfersAndRanksCategories() = runTest {
        val fixture = createFixture()
        fixture.setMonthlyIncome("20000.00")
        fixture.setUsdRate("20.00")
        val debit = fixture.saveDebit()
        val usdCash = fixture.saveUsdCash()
        val card = fixture.saveCreditCard(debt = "9000.00", minPayment = "2000.00")
        val food = fixture.saveCategory("Comida")
        val transport = fixture.saveCategory("Transporte")

        fixture.recordMovement(
            date = LocalDate(2026, 4, 3),
            source = debit,
            categoryId = food.id,
            amount = "6000.00",
            type = TransactionType.EXPENSE,
            concept = "Supermercado",
        )
        fixture.recordMovement(
            date = LocalDate(2026, 4, 6),
            source = usdCash,
            categoryId = transport.id,
            amount = "100.00",
            type = TransactionType.EXPENSE,
            concept = "Vuelo",
        )
        fixture.recordMovement(
            date = LocalDate(2026, 4, 8),
            source = debit,
            target = card,
            categoryId = food.id,
            amount = "3000.00",
            type = TransactionType.TRANSFER,
            concept = "Pago TDC",
        )
        fixture.recordMovement(
            date = LocalDate(2026, 4, 1),
            source = debit,
            categoryId = food.id,
            amount = "15000.00",
            type = TransactionType.INCOME,
            concept = "Nomina",
        )

        val summary = fixture.useCase(today = sampleDate).first()

        assertEquals(YearMonthKey(year = 2026, month = 4), summary.currentMonth)
        assertEquals(BigDecimal("20000.00"), summary.monthlyIncomeMxn)
        assertEquals(BigDecimal("8000.00"), summary.monthlyExpensesMxn)
        assertEquals(BigDecimal("2000.00"), summary.totalMinimumPaymentsMxn)
        assertEquals(BigDecimal("10000.00"), summary.viableSavingsMxn)
        assertTrue(summary.isIncomeConfigured)
        assertEquals(2, summary.topExpenseCategories.size)
        assertEquals("Comida", summary.topExpenseCategories[0].categoryName)
        assertEquals(BigDecimal("6000.00"), summary.topExpenseCategories[0].amountMxn)
        assertEquals(75, summary.topExpenseCategories[0].sharePercent)
        assertEquals("Transporte", summary.topExpenseCategories[1].categoryName)
        assertEquals(BigDecimal("2000.00"), summary.topExpenseCategories[1].amountMxn)
        assertEquals(25, summary.topExpenseCategories[1].sharePercent)
    }

    @Test
    fun unconfiguredZeroIncomeReportsNotConfiguredAndZeroViableSavings() = runTest {
        val fixture = createFixture()
        val debit = fixture.saveDebit()
        val food = fixture.saveCategory("Comida")
        fixture.recordMovement(
            date = LocalDate(2026, 4, 4),
            source = debit,
            categoryId = food.id,
            amount = "1200.00",
            type = TransactionType.EXPENSE,
            concept = "Despensa",
        )

        val summary = fixture.useCase(today = sampleDate).first()

        assertFalse(summary.isIncomeConfigured)
        assertEquals(BigDecimal("0.00"), summary.monthlyIncomeMxn)
        assertEquals(BigDecimal("1200.00"), summary.monthlyExpensesMxn)
        assertEquals(BigDecimal("0.00"), summary.viableSavingsMxn)
        assertEquals(100, summary.topExpenseCategories.single().sharePercent)
    }

    @Test
    fun viableSavingsClampsToZeroWhenObligationsExceedIncome() = runTest {
        val fixture = createFixture()
        fixture.setMonthlyIncome("5000.00")
        val debit = fixture.saveDebit()
        fixture.saveCreditCard(debt = "10000.00", minPayment = "3000.00")
        val rent = fixture.saveCategory("Renta")
        fixture.recordMovement(
            date = LocalDate(2026, 4, 2),
            source = debit,
            categoryId = rent.id,
            amount = "4000.00",
            type = TransactionType.EXPENSE,
            concept = "Renta abril",
        )

        val summary = fixture.useCase(today = sampleDate).first()

        assertTrue(summary.isIncomeConfigured)
        assertEquals(BigDecimal("0.00"), summary.viableSavingsMxn)
    }

    private fun createFixture(): Fixture {
        val accountRepository = FakeAccountRepository()
        val categoryRepository = FakeCategoryRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository)
        val preferencesRepository = FakePreferencesRepository()
        val useCase = GenerateSavingsSuggestionsUseCase(
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            transactionRepository = transactionRepository,
            preferencesRepository = preferencesRepository,
        )
        return Fixture(
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            transactionRepository = transactionRepository,
            preferencesRepository = preferencesRepository,
            useCase = useCase,
        )
    }

    private class Fixture(
        val accountRepository: FakeAccountRepository,
        val categoryRepository: FakeCategoryRepository,
        val transactionRepository: FakeTransactionRepository,
        val preferencesRepository: FakePreferencesRepository,
        val useCase: GenerateSavingsSuggestionsUseCase,
    ) {
        suspend fun setMonthlyIncome(income: String) {
            preferencesRepository.updateMonthlyIncome(BigDecimal(income))
        }

        suspend fun setUsdRate(rate: String) {
            preferencesRepository.updateUsdExchangeRate(
                rate = BigDecimal(rate),
                updatedAt = Instant.parse("2026-04-15T12:00:00Z"),
            )
        }

        suspend fun saveDebit(): Account {
            val account = Account(
                name = "Debito",
                alias = "Nomina",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                lastFourDigits = "1234",
                initialBalance = BigDecimal("10000.00"),
                currentBalance = BigDecimal("10000.00"),
            )
            return account.copy(id = accountRepository.save(account))
        }

        suspend fun saveUsdCash(): Account {
            val account = Account(
                name = "Efectivo USD",
                alias = "Viaje",
                type = AccountType.CASH,
                currency = CurrencyCode.USD,
                initialBalance = BigDecimal("500.00"),
                currentBalance = BigDecimal("500.00"),
            )
            return account.copy(id = accountRepository.save(account))
        }

        suspend fun saveCreditCard(debt: String, minPayment: String): Account {
            val account = Account(
                name = "TDC",
                alias = "Clasica",
                type = AccountType.CREDIT_CARD,
                currency = CurrencyCode.MXN,
                lastFourDigits = "5678",
                initialDebt = BigDecimal(debt),
                currentDebt = BigDecimal(debt),
                minimumMonthlyPayment = BigDecimal(minPayment),
            )
            return account.copy(id = accountRepository.save(account))
        }

        suspend fun saveCategory(name: String): Category {
            val category = Category(
                name = name,
                iconName = "receipt",
                type = CategoryType.EXPENSE,
            )
            return category.copy(id = categoryRepository.save(category))
        }

        suspend fun recordMovement(
            date: LocalDate,
            source: Account,
            categoryId: Long,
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
