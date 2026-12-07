package app.pfm.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.pfm.finance.data.local.entity.DebtStrategyPlanEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DebtStrategyPlanDao {
    @Query("SELECT * FROM debt_strategy_plans ORDER BY id DESC LIMIT 1")
    fun observeLatest(): Flow<DebtStrategyPlanEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DebtStrategyPlanEntity): Long

    @Query("DELETE FROM debt_strategy_plans")
    suspend fun deleteAll()
}
