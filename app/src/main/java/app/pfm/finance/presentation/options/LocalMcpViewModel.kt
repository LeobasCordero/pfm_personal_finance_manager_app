package app.pfm.finance.presentation.options

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.mcp.LocalMcpController
import app.pfm.finance.mcp.LocalMcpStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class LocalMcpUiState(
    val isAvailable: Boolean = false,
    val isRunning: Boolean = false,
    val endpointUrl: String = "",
    val deviceToken: String? = null,
    val clientSnippet: String? = null,
    val startFailed: Boolean = false,
    val copiedFeedback: Boolean = false,
)

@Immutable
data class LocalMcpActions(
    val onToggleServer: (Boolean) -> Unit,
    val onRegenerateToken: () -> Unit,
    val onSnippetCopied: () -> Unit,
)

@HiltViewModel
class LocalMcpViewModel @Inject constructor(
    private val localMcpController: LocalMcpController,
) : ViewModel() {
    private val _state = MutableStateFlow(localMcpController.status.value.toUiState())
    val state: StateFlow<LocalMcpUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            localMcpController.status.collect { status ->
                _state.value = status.toUiState()
            }
        }
    }

    fun onToggleServer(enabled: Boolean) {
        _state.update { it.copy(copiedFeedback = false) }
        if (enabled) {
            localMcpController.start()
        } else {
            localMcpController.stop()
        }
    }

    fun onRegenerateToken() {
        _state.update { it.copy(copiedFeedback = false) }
        localMcpController.regenerateToken()
    }

    fun onSnippetCopied() {
        _state.update { it.copy(copiedFeedback = true) }
    }

    private fun LocalMcpStatus.toUiState(): LocalMcpUiState {
        val available = isAvailable && localMcpController.isAvailable
        val snippet = if (isRunning) localMcpController.buildClientConfigSnippet() else null
        return LocalMcpUiState(
            isAvailable = available,
            isRunning = isRunning,
            endpointUrl = endpointUrl,
            deviceToken = if (isRunning) deviceToken else null,
            clientSnippet = snippet,
            startFailed = startFailed,
            copiedFeedback = false,
        )
    }
}
