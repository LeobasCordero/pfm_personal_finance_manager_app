package app.pfm.finance.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import app.pfm.finance.data.local.dao.AccountDao
import app.pfm.finance.data.local.dao.CategoryDao
import app.pfm.finance.data.local.dao.TransactionDao
import app.pfm.finance.data.local.database.DefaultCategoriesCallback
import app.pfm.finance.data.local.database.PfmDatabase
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
    ).addCallback(DefaultCategoriesCallback()).build()

    @Provides
    fun provideAccountDao(database: PfmDatabase): AccountDao = database.accountDao()

    @Provides
    fun provideCategoryDao(database: PfmDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideTransactionDao(database: PfmDatabase): TransactionDao = database.transactionDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile(PREFERENCES_FILE_NAME) },
    )
}
