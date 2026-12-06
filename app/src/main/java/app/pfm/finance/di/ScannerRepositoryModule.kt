package app.pfm.finance.di

import app.pfm.finance.data.remote.GeminiReceiptClient
import app.pfm.finance.data.repository.KeystoreGeminiKeyRepository
import app.pfm.finance.domain.repository.GeminiKeyRepository
import app.pfm.finance.domain.repository.ReceiptAnalysisRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ScannerRepositoryModule {
    @Binds
    @Singleton
    abstract fun bindGeminiKeyRepository(
        impl: KeystoreGeminiKeyRepository,
    ): GeminiKeyRepository

    @Binds
    @Singleton
    abstract fun bindReceiptAnalysisRepository(
        impl: GeminiReceiptClient,
    ): ReceiptAnalysisRepository
}
