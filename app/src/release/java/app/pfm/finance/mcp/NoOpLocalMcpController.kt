package app.pfm.finance.mcp

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class NoOpLocalMcpController @Inject constructor() : LocalMcpController {
    override val isAvailable: Boolean = false

    private val _status = MutableStateFlow(LocalMcpStatus(isAvailable = false))
    override val status: StateFlow<LocalMcpStatus> = _status.asStateFlow()

    override fun start() = Unit

    override fun stop() = Unit

    override fun regenerateToken() = Unit

    override fun buildClientConfigSnippet(): String? = null
}
