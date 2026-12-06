package app.pfm.finance.di

import app.pfm.finance.worker.DriveBackupScheduler
import app.pfm.finance.worker.DriveBackupWorkScheduler
import app.pfm.finance.worker.ExchangeRateScheduler
import app.pfm.finance.worker.ExchangeRateWorkScheduler
import app.pfm.finance.worker.ReminderScheduler
import app.pfm.finance.worker.ReminderWorkScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class WorkerModule {
    @Binds
    @Singleton
    abstract fun bindReminderScheduler(impl: ReminderWorkScheduler): ReminderScheduler

    @Binds
    @Singleton
    abstract fun bindExchangeRateScheduler(impl: ExchangeRateWorkScheduler): ExchangeRateScheduler

    @Binds
    @Singleton
    abstract fun bindDriveBackupScheduler(impl: DriveBackupWorkScheduler): DriveBackupScheduler
}
