package app.pfm.finance.data.repository

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.data.local.dao.SavingsGoalDao
import app.pfm.finance.data.mapper.toDomain
import app.pfm.finance.data.mapper.toEntity
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.repository.SavingsGoalRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class RoomSavingsGoalRepository @Inject constructor(
    private val savingsGoalDao: SavingsGoalDao,
) : SavingsGoalRepository {
    override fun observeActiveGoals(): Flow<List<SavingsGoal>> =
        savingsGoalDao.observeActiveGoals().map { entities -> entities.map { it.toDomain() } }

    override fun observeAllGoals(): Flow<List<SavingsGoal>> =
        savingsGoalDao.observeAllGoals().map { entities -> entities.map { it.toDomain() } }

    override fun observeAllContributions(): Flow<List<GoalContribution>> = combine(
        savingsGoalDao.observeAllContributions(),
        savingsGoalDao.observeAllGoals(),
    ) { contributions, goals ->
        val currencyByGoalId = goals.associate { goal -> goal.id to goal.currency }
        contributions.map { entity ->
            val currency = currencyByGoalId[entity.goalId] ?: CurrencyCode.MXN
            entity.toDomain(currency)
        }
    }

    override suspend fun getGoalById(id: Long): SavingsGoal? =
        savingsGoalDao.getGoalById(id)?.toDomain()

    override suspend fun upsertGoal(goal: SavingsGoal): Long {
        val rowId = savingsGoalDao.upsertGoal(goal.toEntity())
        return if (rowId == UPSERT_UPDATED_ROW_ID) goal.id else rowId
    }

    override suspend fun deactivateGoal(id: Long) {
        savingsGoalDao.deactivateGoal(id)
    }

    override suspend fun recordContribution(contribution: GoalContribution): Long {
        val goal = requireNotNull(savingsGoalDao.getGoalById(contribution.goalId)) {
            "SavingsGoal ${contribution.goalId} not found"
        }
        return savingsGoalDao.insertContribution(contribution.toEntity(goal.currency))
    }

    companion object {
        private const val UPSERT_UPDATED_ROW_ID = -1L
    }
}
