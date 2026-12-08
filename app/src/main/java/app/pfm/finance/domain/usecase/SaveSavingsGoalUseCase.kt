package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.GoalKind
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.repository.SavingsGoalRepository
import javax.inject.Inject

class SaveSavingsGoalUseCase @Inject constructor(
    private val savingsGoalRepository: SavingsGoalRepository,
) {
    suspend operator fun invoke(goal: SavingsGoal): DomainResult<Long> {
        val trimmedName = goal.name.trim()
        val trimmedPurpose = goal.purpose.trim()
        val error = validateFields(
            trimmedName = trimmedName,
            trimmedPurpose = trimmedPurpose,
            goal = goal,
        )
        return if (error != null) {
            DomainResult.Failure(error)
        } else {
            val normalizedGoal = goal.copy(
                name = trimmedName,
                purpose = trimmedPurpose,
                targetDate = if (goal.kind == GoalKind.SAVINGS) null else goal.targetDate,
            )
            DomainResult.Success(savingsGoalRepository.upsertGoal(normalizedGoal))
        }
    }

    private fun validateFields(
        trimmedName: String,
        trimmedPurpose: String,
        goal: SavingsGoal,
    ): DomainError? {
        val nameIssue = CaptureValidator.validateBoundedText(trimmedName, CaptureLimits.NAME_MAX)
        val purposeIssue = CaptureValidator.validateBoundedText(
            trimmedPurpose,
            CaptureLimits.GOAL_PURPOSE_MAX,
        )
        return when {
            trimmedName.isEmpty() -> DomainError.EmptyName
            nameIssue != null -> DomainError.CaptureValidation(DomainField.GOAL_NAME, nameIssue)
            purposeIssue != null ->
                DomainError.CaptureValidation(DomainField.GOAL_PURPOSE, purposeIssue)
            goal.kind == GoalKind.SAVINGS -> validateNonNegativeMoney(
                amount = goal.targetAmount,
                currency = goal.currency,
                field = DomainField.GOAL_TARGET_AMOUNT,
            )
            else -> validatePositiveMoney(
                amount = goal.targetAmount,
                currency = goal.currency,
                field = DomainField.GOAL_TARGET_AMOUNT,
            )
        }
    }
}
