package app.pfm.finance.data.repository

import androidx.room.withTransaction
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.data.backup.BackupSnapshotSerializer
import app.pfm.finance.data.local.database.DefaultCategoriesCallback
import app.pfm.finance.data.local.database.PfmDatabase
import app.pfm.finance.data.mapper.toDomain
import app.pfm.finance.data.mapper.toEntity
import app.pfm.finance.data.preferences.AppPreferencesDataStore
import app.pfm.finance.domain.model.BACKUP_SCHEMA_VERSION
import app.pfm.finance.domain.model.BackupSnapshot
import app.pfm.finance.domain.repository.BackupSnapshotRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant

@Singleton
class RoomBackupSnapshotRepository @Inject constructor(
    private val database: PfmDatabase,
    private val preferencesDataStore: AppPreferencesDataStore,
    private val serializer: BackupSnapshotSerializer,
) : BackupSnapshotRepository {
    override suspend fun exportSnapshotJson(now: Instant): String = withContext(Dispatchers.IO) {
        val accounts = database.accountDao().getAll().map { it.toDomain() }
        val accountCurrencies = accounts.associate { it.id to it.currency }
        val categories = database.categoryDao().getAll().map { it.toDomain() }
        val transactions = database.transactionDao().getAll().map { it.toDomain() }
        val savingsGoals = database.savingsGoalDao().getAllGoals().map { it.toDomain() }
        val goalCurrencies = savingsGoals.associate { it.id to it.currency }
        val goalContributions = database.savingsGoalDao().getAllContributions().map { entity ->
            entity.toDomain(goalCurrencies[entity.goalId] ?: CurrencyCode.MXN)
        }
        val transactionTemplates = database.transactionTemplateDao().getAll().map { entity ->
            entity.toDomain(accountCurrencies[entity.accountId] ?: CurrencyCode.MXN)
        }
        val preferences = preferencesDataStore.observePreferences().first()
        val snapshot = BackupSnapshot(
            schemaVersion = BACKUP_SCHEMA_VERSION,
            generatedAt = now,
            accounts = accounts,
            categories = categories,
            transactions = transactions,
            savingsGoals = savingsGoals,
            goalContributions = goalContributions,
            transactionTemplates = transactionTemplates,
            preferences = preferences,
        )
        serializer.encode(snapshot)
    }

    override suspend fun validateAndParseSnapshot(payload: String): BackupSnapshot? =
        serializer.decode(payload)

    override suspend fun restoreSnapshot(snapshot: BackupSnapshot) = withContext(Dispatchers.IO) {
        val accountCurrencies = snapshot.accounts.associate { it.id to it.currency }
        val goalCurrencies = snapshot.savingsGoals.associate { it.id to it.currency }
        database.withTransaction {
            database.debtStrategyPlanDao().deleteAll()
            database.transactionTemplateDao().deleteAll()
            database.savingsGoalDao().deleteAllContributions()
            database.savingsGoalDao().deleteAllGoals()
            database.transactionDao().deleteAll()
            database.accountDao().deleteAll()
            database.categoryDao().deleteAll()

            database.categoryDao().insertAll(snapshot.categories.map { it.toEntity() })
            database.accountDao().insertAll(snapshot.accounts.map { it.toEntity() })
            database.transactionDao().insertAll(
                snapshot.transactions.map { transaction ->
                    transaction.toEntity(accountCurrencies[transaction.accountId] ?: CurrencyCode.MXN)
                },
            )
            database.savingsGoalDao().insertAllGoals(snapshot.savingsGoals.map { it.toEntity() })
            database.savingsGoalDao().insertAllContributions(
                snapshot.goalContributions.map { contribution ->
                    contribution.toEntity(goalCurrencies[contribution.goalId] ?: CurrencyCode.MXN)
                },
            )
            database.transactionTemplateDao().insertAll(
                snapshot.transactionTemplates.map { template ->
                    template.toEntity(accountCurrencies[template.accountId] ?: CurrencyCode.MXN)
                },
            )
        }
        preferencesDataStore.restoreNonSensitivePreferences(snapshot.preferences)
    }

    override suspend fun resetLocalDatabase() = withContext(Dispatchers.IO) {
        database.withTransaction {
            database.debtStrategyPlanDao().deleteAll()
            database.transactionTemplateDao().deleteAll()
            database.savingsGoalDao().deleteAllContributions()
            database.savingsGoalDao().deleteAllGoals()
            database.transactionDao().deleteAll()
            database.accountDao().deleteAll()
            database.categoryDao().deleteAll()
            database.categoryDao().insertAll(DefaultCategoriesCallback.defaultCategoryEntities())
        }
    }
}
