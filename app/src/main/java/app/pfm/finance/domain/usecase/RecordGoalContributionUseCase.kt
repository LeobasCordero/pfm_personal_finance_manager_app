package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.CategoryRepository
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.domain.repository.SavingsGoalRepository
import app.pfm.finance.domain.repository.TransactionRepository
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.flow.first

class RecordGoalContributionUseCase private constructor(
    private val savingsGoalRepository: SavingsGoalRepository,
    private val accountRepository: AccountRepository?,
    private val categoryRepository: CategoryRepository?,
    private val transactionRepository: TransactionRepository?,
    private val preferencesRepository: PreferencesRepository?,
    @Suppress("UnusedPrivateProperty") marker: Unit,
) {
    @Inject
    constructor(
        savingsGoalRepository: SavingsGoalRepository,
        accountRepository: AccountRepository,
        categoryRepository: CategoryRepository,
        transactionRepository: TransactionRepository,
        preferencesRepository: PreferencesRepository,
    ) : this(
        savingsGoalRepository = savingsGoalRepository,
        accountRepository = accountRepository,
        categoryRepository = categoryRepository,
        transactionRepository = transactionRepository,
        preferencesRepository = preferencesRepository,
        marker = Unit,
    )

    internal constructor(
        savingsGoalRepository: SavingsGoalRepository,
    ) : this(
        savingsGoalRepository = savingsGoalRepository,
        accountRepository = null,
        categoryRepository = null,
        transactionRepository = null,
        preferencesRepository = null,
        marker = Unit,
    )

    suspend operator fun invoke(contribution: GoalContribution): DomainResult<Long> {
        val goal = savingsGoalRepository.getGoalById(contribution.goalId)
        val trimmedNote = contribution.note.trim()
        val error = validateContribution(goal = goal, contribution = contribution, trimmedNote = trimmedNote)
        if (error != null || goal == null) {
            return DomainResult.Failure(error ?: DomainError.GoalNotFound)
        }

        val preferences = preferencesRepository?.observePreferences()?.first() ?: AppPreferences()
        val convertedAmount = convertCurrency(
            amount = contribution.amount,
            from = contribution.currency,
            to = goal.currency,
            preferences = preferences,
        )
        val normalized = contribution.copy(
            note = trimmedNote,
            convertedAmount = convertedAmount,
        )

        val accountId = contribution.accountId
        return if (accountId != null) {
            recordWithAccount(
                goal = goal,
                accountId = accountId,
                normalized = normalized,
                trimmedNote = trimmedNote,
                preferences = preferences,
            )
        } else {
            DomainResult.Success(savingsGoalRepository.recordContribution(normalized))
        }
    }

    private suspend fun recordWithAccount(
        goal: SavingsGoal,
        accountId: Long,
        normalized: GoalContribution,
        trimmedNote: String,
        preferences: AppPreferences,
    ): DomainResult<Long> {
        val accountRepo = accountRepository
        val txRepo = transactionRepository
        return if (accountRepo == null || txRepo == null) {
            DomainResult.Failure(DomainError.AccountNotFound)
        } else {
            val account = accountRepo.getById(accountId)
            when {
                account == null -> DomainResult.Failure(DomainError.AccountNotFound)
                !account.isActive -> DomainResult.Failure(DomainError.AccountInactive)
                else -> {
                    val accountAmount = convertCurrency(
                        amount = normalized.amount,
                        from = normalized.currency,
                        to = account.currency,
                        preferences = preferences,
                    )
                    val updatedSource = applyOutflow(account, accountAmount)
                    val categoryId = categoryRepository
                        ?.observeActiveCategories()
                        ?.first()
                        ?.firstOrNull()
                        ?.id
                        ?: DEFAULT_CATEGORY_ID
                    val tx = Transaction(
                        date = normalized.date,
                        accountId = account.id,
                        categoryId = categoryId,
                        concept = trimmedNote.ifBlank { goal.name },
                        amount = accountAmount,
                        type = TransactionType.SAVINGS,
                        goalId = goal.id,
                    )
                    val savedId = txRepo.recordTransaction(
                        transaction = tx,
                        updatedSource = updatedSource,
                        updatedTarget = null,
                        pairedTransaction = null,
                        goalContribution = normalized,
                        goalCurrency = goal.currency,
                    )
                    DomainResult.Success(savedId)
                }
            }
        }
    }

    private fun applyOutflow(account: Account, amount: BigDecimal): Account =
        if (account.type.isLiability) {
            account.copy(currentDebt = account.currentDebt.add(amount))
        } else {
            account.copy(currentBalance = account.currentBalance.subtract(amount).coerceAtLeastZero())
        }

    private fun validateContribution(
        goal: SavingsGoal?,
        contribution: GoalContribution,
        trimmedNote: String,
    ): DomainError? {
        val noteIssue = CaptureValidator.validateBoundedText(trimmedNote, CaptureLimits.CONCEPT_MAX)
        return when {
            goal == null -> DomainError.GoalNotFound
            !goal.isActive -> DomainError.GoalInactive
            noteIssue != null ->
                DomainError.CaptureValidation(DomainField.CONTRIBUTION_NOTE, noteIssue)
            else -> validatePositiveMoney(
                amount = contribution.amount,
                currency = contribution.currency,
                field = DomainField.CONTRIBUTION_AMOUNT,
            )
        }
    }

    private companion object {
        const val DEFAULT_CATEGORY_ID = 1L
    }
}
