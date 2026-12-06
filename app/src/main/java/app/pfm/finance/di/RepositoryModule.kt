package app.pfm.finance.di

import app.pfm.finance.data.repository.DataStorePreferencesRepository
import app.pfm.finance.data.repository.RoomAccountRepository
import app.pfm.finance.data.repository.RoomCategoryRepository
import app.pfm.finance.data.repository.RoomSavingsGoalRepository
import app.pfm.finance.data.repository.RoomTransactionRepository
import app.pfm.finance.data.repository.RoomTransactionTemplateRepository
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.CategoryRepository
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.domain.repository.SavingsGoalRepository
import app.pfm.finance.domain.repository.TransactionRepository
import app.pfm.finance.domain.repository.TransactionTemplateRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindAccountRepository(impl: RoomAccountRepository): AccountRepository

    @Binds
    @Singleton
    abstract fun bindCategoryRepository(impl: RoomCategoryRepository): CategoryRepository

    @Binds
    @Singleton
    abstract fun bindTransactionRepository(impl: RoomTransactionRepository): TransactionRepository

    @Binds
    @Singleton
    abstract fun bindSavingsGoalRepository(impl: RoomSavingsGoalRepository): SavingsGoalRepository

    @Binds
    @Singleton
    abstract fun bindTransactionTemplateRepository(
        impl: RoomTransactionTemplateRepository,
    ): TransactionTemplateRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(impl: DataStorePreferencesRepository): PreferencesRepository
}
