package app.pfm.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import app.pfm.finance.data.local.entity.GoalContributionEntity
import app.pfm.finance.data.local.entity.SavingsGoalEntity
import kotlinx.coroutines.flow.Flow

@Dao
@Suppress("TooManyFunctions")
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals WHERE is_active = 1 ORDER BY created_at_epoch_millis DESC, id DESC")
    fun observeActiveGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals ORDER BY created_at_epoch_millis DESC, id DESC")
    fun observeAllGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM goal_contributions ORDER BY date_epoch_day DESC, id DESC")
    fun observeAllContributions(): Flow<List<GoalContributionEntity>>

    @Query("SELECT * FROM savings_goals ORDER BY id ASC")
    suspend fun getAllGoals(): List<SavingsGoalEntity>

    @Query("SELECT * FROM goal_contributions ORDER BY id ASC")
    suspend fun getAllContributions(): List<GoalContributionEntity>

    @Query("SELECT * FROM savings_goals WHERE id = :id")
    suspend fun getGoalById(id: Long): SavingsGoalEntity?

    @Upsert
    suspend fun upsertGoal(entity: SavingsGoalEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllGoals(items: List<SavingsGoalEntity>)

    @Query("UPDATE savings_goals SET is_active = 0 WHERE id = :id")
    suspend fun deactivateGoal(id: Long)

    @Insert
    suspend fun insertContribution(entity: GoalContributionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllContributions(items: List<GoalContributionEntity>)

    @Query("DELETE FROM savings_goals")
    suspend fun deleteAllGoals()

    @Query("DELETE FROM goal_contributions")
    suspend fun deleteAllContributions()
}
