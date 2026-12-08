package app.pfm.finance.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import app.pfm.finance.data.local.dao.AccountDao
import app.pfm.finance.data.local.dao.CategoryDao
import app.pfm.finance.data.local.dao.DebtStrategyPlanDao
import app.pfm.finance.data.local.dao.SavingsGoalDao
import app.pfm.finance.data.local.dao.TransactionDao
import app.pfm.finance.data.local.dao.TransactionTemplateDao
import app.pfm.finance.data.local.database.DefaultCategoriesCallback
import app.pfm.finance.data.local.database.PfmDatabase
import app.pfm.finance.data.local.database.PfmDatabaseMigrations
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    private const val DATABASE_NAME = "pfm_ledger.db"
    private const val PREFERENCES_FILE_NAME = "pfm_preferences"

    @Provides
    @Singleton
    fun providePfmDatabase(
        @ApplicationContext context: Context,
    ): PfmDatabase = Room.databaseBuilder(
        context,
        PfmDatabase::class.java,
        DATABASE_NAME,
    ).addMigrations(
        PfmDatabaseMigrations.MIGRATION_1_2,
        PfmDatabaseMigrations.MIGRATION_2_3,
        PfmDatabaseMigrations.MIGRATION_3_4,
        PfmDatabaseMigrations.MIGRATION_4_5,
    )
        .addCallback(DefaultCategoriesCallback())
        .build()

    @Provides
    fun provideAccountDao(database: PfmDatabase): AccountDao = database.accountDao()

    @Provides
    fun provideCategoryDao(database: PfmDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideTransactionDao(database: PfmDatabase): TransactionDao = database.transactionDao()

    @Provides
    fun provideSavingsGoalDao(database: PfmDatabase): SavingsGoalDao = database.savingsGoalDao()

    @Provides
    fun provideTransactionTemplateDao(database: PfmDatabase): TransactionTemplateDao =
        database.transactionTemplateDao()

    @Provides
    fun provideDebtStrategyPlanDao(database: PfmDatabase): DebtStrategyPlanDao =
        database.debtStrategyPlanDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile(PREFERENCES_FILE_NAME) },
    )
}
