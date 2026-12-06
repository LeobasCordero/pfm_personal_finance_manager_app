package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.repository.SavingsGoalRepository
import javax.inject.Inject

class RecordGoalContributionUseCase @Inject constructor(
    private val savingsGoalRepository: SavingsGoalRepository,
) {
    suspend operator fun invoke(contribution: GoalContribution): DomainResult<Long> {
        val goal = savingsGoalRepository.getGoalById(contribution.goalId)
        val trimmedNote = contribution.note.trim()
        val error = validateContribution(goal = goal, contribution = contribution, trimmedNote = trimmedNote)
        return if (error != null) {
            DomainResult.Failure(error)
        } else {
            val normalized = contribution.copy(note = trimmedNote)
            DomainResult.Success(savingsGoalRepository.recordContribution(normalized))
        }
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
                currency = goal.currency,
                field = DomainField.CONTRIBUTION_AMOUNT,
            )
        }
    }
}
