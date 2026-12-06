package app.pfm.finance.di

import app.pfm.finance.mcp.LocalMcpController
import app.pfm.finance.mcp.NoOpLocalMcpController
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class McpModule {
    @Binds
    @Singleton
    abstract fun bindLocalMcpController(impl: NoOpLocalMcpController): LocalMcpController
}
