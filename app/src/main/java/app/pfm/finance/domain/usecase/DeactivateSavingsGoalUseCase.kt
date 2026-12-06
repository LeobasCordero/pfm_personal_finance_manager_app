package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.repository.SavingsGoalRepository
import javax.inject.Inject

class DeactivateSavingsGoalUseCase @Inject constructor(
    private val savingsGoalRepository: SavingsGoalRepository,
) {
    suspend operator fun invoke(goalId: Long): DomainResult<Unit> {
        val existing = savingsGoalRepository.getGoalById(goalId)
        return if (existing == null) {
            DomainResult.Failure(DomainError.GoalNotFound)
        } else {
            savingsGoalRepository.deactivateGoal(goalId)
            DomainResult.Success(Unit)
        }
    }
}
