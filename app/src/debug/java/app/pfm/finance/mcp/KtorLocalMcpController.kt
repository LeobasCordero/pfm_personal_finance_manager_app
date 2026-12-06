package app.pfm.finance.mcp

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.header
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class KtorLocalMcpController internal constructor(
    private val dispatcher: McpToolDispatcher,
    private val configuredPort: Int,
) : LocalMcpController {
    @Inject
    constructor(dispatcher: McpToolDispatcher) : this(
        dispatcher = dispatcher,
        configuredPort = LOCAL_MCP_DEFAULT_PORT,
    )

    override val isAvailable: Boolean = true

    private val lock = Any()
    private val secureRandom = SecureRandom()
    private var server: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null

    private val _status = MutableStateFlow(
        LocalMcpStatus(
            isAvailable = true,
            isRunning = false,
            host = LOCAL_MCP_HOST,
            port = configuredPort,
        ),
    )
    override val status: StateFlow<LocalMcpStatus> = _status.asStateFlow()

    override fun start() {
        synchronized(lock) {
            if (server != null) {
                return
            }
            val token = generateToken()
            val candidate = createServer()
            try {
                candidate.start(wait = false)
                server = candidate
                _status.value = LocalMcpStatus(
                    isAvailable = true,
                    isRunning = true,
                    host = LOCAL_MCP_HOST,
                    port = configuredPort,
                    deviceToken = token,
                    startFailed = false,
                )
            } catch (_: IOException) {
                markStartFailed(candidate)
            } catch (_: IllegalStateException) {
                markStartFailed(candidate)
            }
        }
    }

    override fun stop() {
        synchronized(lock) {
            server?.stop(GRACE_PERIOD_MILLIS, TIMEOUT_MILLIS)
            server = null
            _status.value = LocalMcpStatus(
                isAvailable = true,
                isRunning = false,
                host = LOCAL_MCP_HOST,
                port = configuredPort,
                deviceToken = null,
                startFailed = false,
            )
        }
    }

    override fun regenerateToken() {
        synchronized(lock) {
            val current = _status.value
            if (current.isRunning) {
                _status.value = current.copy(deviceToken = generateToken())
            }
        }
    }

    override fun buildClientConfigSnippet(): String? {
        val current = _status.value
        val token = current.deviceToken
        return if (!current.isRunning || token.isNullOrBlank()) {
            null
        } else {
            buildJsonObject {
                put("url", current.endpointUrl)
                put(
                    "headers",
                    buildJsonObject {
                        put(HttpHeaders.Authorization, "$BEARER_PREFIX$token")
                    },
                )
                put(
                    "tools",
                    buildJsonArray {
                        McpToolDispatcher.SUPPORTED_TOOLS.forEach { tool ->
                            add(JsonPrimitive(tool))
                        }
                    },
                )
            }.toString()
        }
    }

    private fun createServer(): EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration> =
        embeddedServer(
            factory = CIO,
            port = configuredPort,
            host = LOCAL_MCP_HOST,
        ) {
            routing {
                post(LOCAL_MCP_ENDPOINT_PATH) {
                    val authHeader = call.request.header(HttpHeaders.Authorization)
                    if (!isAuthorized(authHeader)) {
                        call.respondText(
                            text = UNAUTHORIZED_BODY,
                            contentType = ContentType.Application.Json,
                            status = HttpStatusCode.Unauthorized,
                        )
                    } else {
                        val dispatchResult = dispatcher.dispatch(call.receiveText())
                        call.respondText(
                            text = dispatchResult.bodyJson,
                            contentType = ContentType.Application.Json,
                            status = HttpStatusCode.fromValue(dispatchResult.statusCode),
                        )
                    }
                }
            }
        }

    private fun isAuthorized(authHeader: String?): Boolean {
        val currentToken = _status.value.deviceToken
        return if (authHeader == null || currentToken.isNullOrBlank()) {
            false
        } else {
            val expected = "$BEARER_PREFIX$currentToken".toByteArray(Charsets.UTF_8)
            val actual = authHeader.toByteArray(Charsets.UTF_8)
            MessageDigest.isEqual(expected, actual)
        }
    }

    private fun markStartFailed(
        candidate: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>,
    ) {
        candidate.stop(0L, 0L)
        server = null
        _status.value = LocalMcpStatus(
            isAvailable = true,
            isRunning = false,
            host = LOCAL_MCP_HOST,
            port = configuredPort,
            deviceToken = null,
            startFailed = true,
        )
    }

    private fun generateToken(): String {
        val bytes = ByteArray(TOKEN_BYTE_LENGTH)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString(separator = "") { byte ->
            "%02x".format(byte.toInt() and BYTE_MASK)
        }
    }

    private companion object {
        const val TOKEN_BYTE_LENGTH = 24
        const val BYTE_MASK = 0xFF
        const val GRACE_PERIOD_MILLIS = 200L
        const val TIMEOUT_MILLIS = 1_000L
        const val BEARER_PREFIX = "Bearer "
        const val UNAUTHORIZED_BODY = """{"error":"unauthorized"}"""
    }
}
