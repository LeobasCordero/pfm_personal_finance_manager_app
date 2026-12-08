package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.TransferLeg
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.CategoryRepository
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.domain.repository.SavingsGoalRepository
import app.pfm.finance.domain.repository.TransactionRepository
import java.math.BigDecimal
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.first

class AddTransactionUseCase private constructor(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val savingsGoalRepository: SavingsGoalRepository?,
    private val preferencesRepository: PreferencesRepository?,
    @Suppress("UnusedPrivateProperty") marker: Unit,
) {
    @Inject
    constructor(
        accountRepository: AccountRepository,
        categoryRepository: CategoryRepository,
        transactionRepository: TransactionRepository,
        savingsGoalRepository: SavingsGoalRepository,
        preferencesRepository: PreferencesRepository,
    ) : this(
        accountRepository = accountRepository,
        categoryRepository = categoryRepository,
        transactionRepository = transactionRepository,
        savingsGoalRepository = savingsGoalRepository,
        preferencesRepository = preferencesRepository,
        marker = Unit,
    )

    internal constructor(
        accountRepository: AccountRepository,
        categoryRepository: CategoryRepository,
        transactionRepository: TransactionRepository,
        savingsGoalRepository: SavingsGoalRepository,
    ) : this(
        accountRepository = accountRepository,
        categoryRepository = categoryRepository,
        transactionRepository = transactionRepository,
        savingsGoalRepository = savingsGoalRepository,
        preferencesRepository = null,
        marker = Unit,
    )

    internal constructor(
        accountRepository: AccountRepository,
        categoryRepository: CategoryRepository,
        transactionRepository: TransactionRepository,
    ) : this(
        accountRepository = accountRepository,
        categoryRepository = categoryRepository,
        transactionRepository = transactionRepository,
        savingsGoalRepository = null,
        preferencesRepository = null,
        marker = Unit,
    )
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
        val transferGroupId = if (targetAccount != null) UUID.randomUUID().toString() else null
        val primaryTransaction = if (targetAccount != null) {
            transaction.copy(
                transferLeg = TransferLeg.OUTFLOW,
                transferGroupId = transferGroupId,
            )
        } else {
            transaction
        }
        val pairedTransaction = targetAccount?.let { target ->
            transaction.copy(
                id = 0L,
                accountId = target.id,
                targetAccountId = sourceAccount.id,
                transferLeg = TransferLeg.INFLOW,
                transferGroupId = transferGroupId,
            )
        }
        val goalPair = resolveGoalContribution(transaction, sourceAccount)
        val savedId = transactionRepository.recordTransaction(
            transaction = primaryTransaction,
            updatedSource = updatedSource,
            updatedTarget = updatedTarget,
            pairedTransaction = pairedTransaction,
            goalContribution = goalPair?.first,
            goalCurrency = goalPair?.second,
        )
        return DomainResult.Success(savedId)
    }

    private suspend fun resolveGoalContribution(
        transaction: Transaction,
        sourceAccount: Account,
    ): Pair<GoalContribution, app.pfm.finance.core.util.CurrencyCode>? {
        val goal = transaction.goalId
            ?.let { id -> savingsGoalRepository?.getGoalById(id) }
            ?.takeIf { it.isActive }
        return goal?.let { activeGoal ->
            val preferences = preferencesRepository?.observePreferences()?.first() ?: AppPreferences()
            val converted = convertCurrency(
                amount = transaction.amount,
                from = sourceAccount.currency,
                to = activeGoal.currency,
                preferences = preferences,
            )
            GoalContribution(
                goalId = activeGoal.id,
                date = transaction.date,
                amount = transaction.amount,
                note = transaction.concept,
                currency = sourceAccount.currency,
                convertedAmount = converted,
                accountId = sourceAccount.id,
            ) to activeGoal.currency
        }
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
        if (transaction.type != TransactionType.TRANSFER && transaction.type != TransactionType.SAVINGS) {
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
                TransactionType.EXPENSE,
                TransactionType.TRANSFER,
                TransactionType.SAVINGS,
                -> source.currentDebt.add(amount)
                TransactionType.INCOME -> source.currentDebt.subtract(amount).coerceAtLeastZero()
            }
            source.copy(currentDebt = newDebt)
        } else {
            val newBalance = when (transaction.type) {
                TransactionType.EXPENSE,
                TransactionType.TRANSFER,
                TransactionType.SAVINGS,
                -> source.currentBalance.subtract(amount).coerceAtLeastZero()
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
