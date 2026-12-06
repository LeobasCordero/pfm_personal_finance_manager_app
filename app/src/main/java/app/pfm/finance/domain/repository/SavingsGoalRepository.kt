package app.pfm.finance.domain.repository

import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.SavingsGoal
import kotlinx.coroutines.flow.Flow

interface SavingsGoalRepository {
    fun observeActiveGoals(): Flow<List<SavingsGoal>>

    fun observeAllGoals(): Flow<List<SavingsGoal>>

    fun observeAllContributions(): Flow<List<GoalContribution>>

    suspend fun getGoalById(id: Long): SavingsGoal?

    suspend fun upsertGoal(goal: SavingsGoal): Long

    suspend fun deactivateGoal(id: Long)

    suspend fun recordContribution(contribution: GoalContribution): Long
}
