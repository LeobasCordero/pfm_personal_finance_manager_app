package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.CategoryRepository
import app.pfm.finance.domain.repository.TransactionRepository
import java.math.BigDecimal
import javax.inject.Inject

class AddTransactionUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
) {
    suspend operator fun invoke(transaction: Transaction): DomainResult<Long> {
        val conceptIssue = CaptureValidator.validateBoundedText(
            transaction.concept,
            CaptureLimits.CONCEPT_MAX,
        )
        return if (conceptIssue != null) {
            DomainResult.Failure(DomainError.CaptureValidation(DomainField.CONCEPT, conceptIssue))
        } else {
            validateAndRecord(transaction)
        }
    }

    private suspend fun validateAndRecord(transaction: Transaction): DomainResult<Long> {
        val sourceResult = resolveActiveAccount(transaction.accountId)
        val sourceAccount = when (sourceResult) {
            is DomainResult.Failure -> return sourceResult
            is DomainResult.Success -> sourceResult.value
        }
        val preflightError = validatePositiveMoney(
            transaction.amount,
            sourceAccount.currency,
            DomainField.AMOUNT,
        ) ?: validateCategory(transaction.categoryId)
        return if (preflightError != null) {
            DomainResult.Failure(preflightError)
        } else {
            recordWithTarget(transaction, sourceAccount)
        }
    }

    private suspend fun recordWithTarget(
        transaction: Transaction,
        sourceAccount: Account,
    ): DomainResult<Long> {
        val targetAccount = when (val targetResult = resolveTargetAccount(transaction)) {
            is DomainResult.Failure -> return targetResult
            is DomainResult.Success -> targetResult.value
        }
        val updatedSource = applySourceChange(sourceAccount, transaction)
        val updatedTarget = targetAccount?.let { applyTargetChange(it, transaction.amount) }
        val savedId = transactionRepository.recordTransaction(
            transaction = transaction,
            updatedSource = updatedSource,
            updatedTarget = updatedTarget,
        )
        return DomainResult.Success(savedId)
    }

    private suspend fun resolveActiveAccount(accountId: Long): DomainResult<Account> {
        val account = accountRepository.getById(accountId)
        return when {
            account == null -> DomainResult.Failure(DomainError.AccountNotFound)
            !account.isActive -> DomainResult.Failure(DomainError.AccountInactive)
            else -> DomainResult.Success(account)
        }
    }

    private suspend fun validateCategory(categoryId: Long): DomainError? {
        val category = categoryRepository.getById(categoryId)
        return when {
            category == null -> DomainError.CategoryNotFound
            !category.isActive -> DomainError.CategoryInactive
            else -> null
        }
    }

    private suspend fun resolveTargetAccount(transaction: Transaction): DomainResult<Account?> {
        if (transaction.type != TransactionType.TRANSFER) {
            return DomainResult.Success(null)
        }
        val targetId = transaction.targetAccountId
        return when {
            targetId == null -> DomainResult.Failure(DomainError.MissingTargetAccount)
            targetId == transaction.accountId -> DomainResult.Failure(DomainError.SameTransferAccount)
            else -> resolveActiveAccount(targetId)
        }
    }

    private fun applySourceChange(source: Account, transaction: Transaction): Account {
        val amount = transaction.amount
        return if (source.type.isLiability) {
            val newDebt = when (transaction.type) {
                TransactionType.EXPENSE, TransactionType.TRANSFER -> source.currentDebt.add(amount)
                TransactionType.INCOME -> source.currentDebt.subtract(amount).coerceAtLeastZero()
            }
            source.copy(currentDebt = newDebt)
        } else {
            val newBalance = when (transaction.type) {
                TransactionType.EXPENSE, TransactionType.TRANSFER ->
                    source.currentBalance.subtract(amount).coerceAtLeastZero()
                TransactionType.INCOME -> source.currentBalance.add(amount)
            }
            source.copy(currentBalance = newBalance)
        }
    }

    private fun applyTargetChange(target: Account, amount: BigDecimal): Account =
        if (target.type.isLiability) {
            target.copy(currentDebt = target.currentDebt.subtract(amount).coerceAtLeastZero())
        } else {
            target.copy(currentBalance = target.currentBalance.add(amount))
        }
}
