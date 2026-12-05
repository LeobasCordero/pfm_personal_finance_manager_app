package app.pfm.finance.domain

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionFilter
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.usecase.AddTransactionUseCase
import app.pfm.finance.domain.usecase.DeactivateAccountUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class DeactivateAccountUseCaseTest {
    @Test
    fun deactivatesExistingAccountAndPreservesMovements() = runTest {
        val accountRepository = FakeAccountRepository()
        val categoryRepository = FakeCategoryRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository)
        val addTransaction = AddTransactionUseCase(
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            transactionRepository = transactionRepository,
        )
        val deactivateAccount = DeactivateAccountUseCase(accountRepository)

        val accountId = accountRepository.save(
            Account(
                name = "Debito",
                alias = "Principal",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                currentBalance = BigDecimal("1000.00"),
            ),
        )
        val categoryId = categoryRepository.save(
            Category(name = "Comida", iconName = "food", type = CategoryType.EXPENSE),
        )
        addTransaction(
            Transaction(
                date = LocalDate(2026, 3, 15),
                accountId = accountId,
                categoryId = categoryId,
                concept = "Almuerzo",
                amount = BigDecimal("120.00"),
                type = TransactionType.EXPENSE,
            ),
        )

        val result = deactivateAccount(accountId)

        assertEquals(DomainResult.Success(Unit), result)
        assertTrue(accountRepository.observeActiveAccounts().first().isEmpty())
        val storedMovements = transactionRepository
            .observeFiltered(TransactionFilter(accountId = accountId))
            .first()
        assertEquals(1, storedMovements.size)
    }

    @Test
    fun rejectsUnknownAccount() = runTest {
        val accountRepository = FakeAccountRepository()
        val deactivateAccount = DeactivateAccountUseCase(accountRepository)

        val result = deactivateAccount(999L)

        assertEquals(DomainResult.Failure(DomainError.AccountNotFound), result)
    }
}
