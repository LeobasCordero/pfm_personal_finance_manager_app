package app.pfm.finance.mcp

import kotlinx.coroutines.flow.StateFlow

const val LOCAL_MCP_HOST: String = "127.0.0.1"
const val LOCAL_MCP_DEFAULT_PORT: Int = 8765
const val LOCAL_MCP_ENDPOINT_PATH: String = "/mcp"

data class LocalMcpStatus(
    val isAvailable: Boolean = false,
    val isRunning: Boolean = false,
    val host: String = LOCAL_MCP_HOST,
    val port: Int = LOCAL_MCP_DEFAULT_PORT,
    val deviceToken: String? = null,
    val startFailed: Boolean = false,
) {
    val endpointUrl: String
        get() = "http://$host:$port$LOCAL_MCP_ENDPOINT_PATH"
}

interface LocalMcpController {
    val isAvailable: Boolean
    val status: StateFlow<LocalMcpStatus>

    fun start()
    fun stop()
    fun regenerateToken()
    fun buildClientConfigSnippet(): String?
}
