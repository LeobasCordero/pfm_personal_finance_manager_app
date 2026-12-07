package app.pfm.finance.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import app.pfm.finance.data.local.converter.PfmTypeConverters
import app.pfm.finance.data.local.dao.AccountDao
import app.pfm.finance.data.local.dao.CategoryDao
import app.pfm.finance.data.local.dao.DebtStrategyPlanDao
import app.pfm.finance.data.local.dao.SavingsGoalDao
import app.pfm.finance.data.local.dao.TransactionDao
import app.pfm.finance.data.local.dao.TransactionTemplateDao
import app.pfm.finance.data.local.entity.AccountEntity
import app.pfm.finance.data.local.entity.CategoryEntity
import app.pfm.finance.data.local.entity.DebtStrategyPlanEntity
import app.pfm.finance.data.local.entity.GoalContributionEntity
import app.pfm.finance.data.local.entity.SavingsGoalEntity
import app.pfm.finance.data.local.entity.TransactionEntity
import app.pfm.finance.data.local.entity.TransactionTemplateEntity

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        SavingsGoalEntity::class,
        GoalContributionEntity::class,
        TransactionTemplateEntity::class,
        DebtStrategyPlanEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
@TypeConverters(PfmTypeConverters::class)
abstract class PfmDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun transactionTemplateDao(): TransactionTemplateDao
    abstract fun debtStrategyPlanDao(): DebtStrategyPlanDao
}
