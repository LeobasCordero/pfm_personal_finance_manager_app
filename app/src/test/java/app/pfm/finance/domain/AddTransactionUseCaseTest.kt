package app.pfm.finance.domain

import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.usecase.AddTransactionUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class AddTransactionUseCaseTest {
    private val sampleDate = LocalDate(2026, 4, 1)

    @Test
    fun expenseOnDebitDecreasesBalance() = runTest {
        val fixture = createFixture()
        val debitId = fixture.saveDebit(balance = "1000.00")
        val categoryId = fixture.saveCategory()

        val result = fixture.useCase(
            Transaction(
                date = sampleDate,
                accountId = debitId,
                categoryId = categoryId,
                concept = "Supermercado",
                amount = BigDecimal("250.50"),
                type = TransactionType.EXPENSE,
            ),
        )

        assertIs<DomainResult.Success<Long>>(result)
        assertEquals(
            BigDecimal("749.50"),
            fixture.accountRepository.getById(debitId)?.currentBalance,
        )
    }

    @Test
    fun expenseOnCreditCardIncreasesDebt() = runTest {
        val fixture = createFixture()
        val cardId = fixture.saveCreditCard(debt = "500.00")
        val categoryId = fixture.saveCategory()

        val result = fixture.useCase(
            Transaction(
                date = sampleDate,
                accountId = cardId,
                categoryId = categoryId,
                concept = "Farmacia",
                amount = BigDecimal("180.00"),
                type = TransactionType.EXPENSE,
            ),
        )

        assertIs<DomainResult.Success<Long>>(result)
        assertEquals(
            BigDecimal("680.00"),
            fixture.accountRepository.getById(cardId)?.currentDebt,
        )
    }

    @Test
    fun rejectsZeroOrNegativeAmountAndKeepsBalanceUnchanged() = runTest {
        val fixture = createFixture()
        val debitId = fixture.saveDebit(balance = "500.00")
        val categoryId = fixture.saveCategory()

        val zeroResult = fixture.useCase(
            Transaction(
                date = sampleDate,
                accountId = debitId,
                categoryId = categoryId,
                concept = "Cero",
                amount = BigDecimal.ZERO,
                type = TransactionType.EXPENSE,
            ),
        )
        val negativeResult = fixture.useCase(
            Transaction(
                date = sampleDate,
                accountId = debitId,
                categoryId = categoryId,
                concept = "Negativo",
                amount = BigDecimal("-10.00"),
                type = TransactionType.EXPENSE,
            ),
        )

        assertEquals(DomainResult.Failure(DomainError.NonPositiveAmount), zeroResult)
        assertEquals(
            DomainResult.Failure(DomainError.NegativeAmount(DomainField.AMOUNT)),
            negativeResult,
        )
        assertEquals(
            BigDecimal("500.00"),
            fixture.accountRepository.getById(debitId)?.currentBalance,
        )
    }

    @Test
    fun rejectsConceptOverOneHundredTwentyCharacters() = runTest {
        val fixture = createFixture()
        val debitId = fixture.saveDebit(balance = "500.00")
        val categoryId = fixture.saveCategory()

        val result = fixture.useCase(
            Transaction(
                date = sampleDate,
                accountId = debitId,
                categoryId = categoryId,
                concept = "c".repeat(CaptureLimits.CONCEPT_MAX + 1),
                amount = BigDecimal("50.00"),
                type = TransactionType.EXPENSE,
            ),
        )

        assertEquals(
            DomainResult.Failure(
                DomainError.CaptureValidation(DomainField.CONCEPT, CaptureIssue.TextTooLong),
            ),
            result,
        )
    }

    @Test
    fun transferFromDebitToCreditCardDecreasesBalanceAndDebt() = runTest {
        val fixture = createFixture()
        val debitId = fixture.saveDebit(balance = "2000.00")
        val cardId = fixture.saveCreditCard(debt = "1200.00")
        val categoryId = fixture.saveCategory()

        val result = fixture.useCase(
            Transaction(
                date = sampleDate,
                accountId = debitId,
                targetAccountId = cardId,
                categoryId = categoryId,
                concept = "Pago mensual tarjeta",
                amount = BigDecimal("700.00"),
                type = TransactionType.TRANSFER,
            ),
        )

        val success = assertIs<DomainResult.Success<Long>>(result)
        val stored = fixture.transactionRepository.getById(success.value)
        assertEquals(TransactionType.TRANSFER, stored?.type)
        assertEquals(
            BigDecimal("1300.00"),
            fixture.accountRepository.getById(debitId)?.currentBalance,
        )
        assertEquals(
            BigDecimal("500.00"),
            fixture.accountRepository.getById(cardId)?.currentDebt,
        )
    }

    @Test
    fun rejectsTransferToSameAccount() = runTest {
        val fixture = createFixture()
        val debitId = fixture.saveDebit(balance = "1000.00")
        val categoryId = fixture.saveCategory()

        val result = fixture.useCase(
            Transaction(
                date = sampleDate,
                accountId = debitId,
                targetAccountId = debitId,
                categoryId = categoryId,
                concept = "Auto traspaso",
                amount = BigDecimal("100.00"),
                type = TransactionType.TRANSFER,
            ),
        )

        assertEquals(DomainResult.Failure(DomainError.SameTransferAccount), result)
    }

    @Test
    fun rejectsInactiveAccount() = runTest {
        val fixture = createFixture()
        val debitId = fixture.saveDebit(balance = "1000.00", isActive = false)
        val categoryId = fixture.saveCategory()

        val result = fixture.useCase(
            Transaction(
                date = sampleDate,
                accountId = debitId,
                categoryId = categoryId,
                concept = "Cafe",
                amount = BigDecimal("45.00"),
                type = TransactionType.EXPENSE,
            ),
        )

        assertEquals(DomainResult.Failure(DomainError.AccountInactive), result)
    }

    private fun createFixture(): Fixture {
        val accountRepository = FakeAccountRepository()
        val categoryRepository = FakeCategoryRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository)
        val useCase = AddTransactionUseCase(
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            transactionRepository = transactionRepository,
        )
        return Fixture(accountRepository, categoryRepository, transactionRepository, useCase)
    }

    private class Fixture(
        val accountRepository: FakeAccountRepository,
        val categoryRepository: FakeCategoryRepository,
        val transactionRepository: FakeTransactionRepository,
        val useCase: AddTransactionUseCase,
    ) {
        suspend fun saveDebit(balance: String, isActive: Boolean = true): Long =
            accountRepository.save(
                Account(
                    name = "Debito",
                    alias = "Nomina",
                    type = AccountType.DEBIT,
                    currency = CurrencyCode.MXN,
                    initialBalance = BigDecimal(balance),
                    currentBalance = BigDecimal(balance),
                    isActive = isActive,
                ),
            )

        suspend fun saveCreditCard(debt: String): Long =
            accountRepository.save(
                Account(
                    name = "TDC",
                    alias = "Oro",
                    type = AccountType.CREDIT_CARD,
                    currency = CurrencyCode.MXN,
                    initialDebt = BigDecimal(debt),
                    currentDebt = BigDecimal(debt),
                ),
            )

        suspend fun saveCategory(): Long =
            categoryRepository.save(
                Category(
                    name = "General",
                    iconName = "wallet",
                    type = CategoryType.EXPENSE,
                ),
            )
    }
}
