package app.pfm.finance.presentation.options

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.domain.usecase.ManageGeminiKeyUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class GeminiKeyUiState(
    val hasKey: Boolean = false,
    val keyInput: String = "",
    val keyError: Boolean = false,
    val savedFeedback: Boolean = false,
)

@Immutable
data class GeminiKeyActions(
    val onKeyInputChange: (String) -> Unit,
    val onSaveKey: () -> Unit,
    val onClearKey: () -> Unit,
)

@HiltViewModel
class GeminiKeyViewModel @Inject constructor(
    private val manageGeminiKeyUseCase: ManageGeminiKeyUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(GeminiKeyUiState())
    val state: StateFlow<GeminiKeyUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val configured = manageGeminiKeyUseCase.hasKey()
            _state.update { it.copy(hasKey = configured) }
        }
    }

    fun onKeyInputChange(value: String) {
        _state.update {
            it.copy(
                keyInput = value,
                keyError = false,
                savedFeedback = false,
            )
        }
    }

    fun onSaveKey() {
        val rawKey = _state.value.keyInput
        viewModelScope.launch {
            val saved = manageGeminiKeyUseCase.saveKey(rawKey)
            if (saved) {
                _state.update {
                    it.copy(
                        hasKey = true,
                        keyInput = "",
                        keyError = false,
                        savedFeedback = true,
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        keyError = true,
                        savedFeedback = false,
                    )
                }
            }
        }
    }

    fun onClearKey() {
        viewModelScope.launch {
            manageGeminiKeyUseCase.clearKey()
            _state.update {
                it.copy(
                    hasKey = false,
                    keyInput = "",
                    keyError = false,
                    savedFeedback = false,
                )
            }
        }
    }
}
