package app.pfm.finance.di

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
}
