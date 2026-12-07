package app.pfm.finance.domain.repository

import app.pfm.finance.domain.model.DebtStrategyPlan
import kotlinx.coroutines.flow.Flow

interface DebtStrategyPlanRepository {
    fun observeActivePlan(): Flow<DebtStrategyPlan?>
    suspend fun savePlan(plan: DebtStrategyPlan): Long
    suspend fun clearPlan()
}
