package app.pfm.finance.presentation.scanner

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.domain.model.ReceiptDraft
import app.pfm.finance.domain.model.ReceiptScanResult
import app.pfm.finance.domain.model.ScannerErrorReason
import app.pfm.finance.domain.usecase.AnalyzeReceiptWithGeminiUseCase
import app.pfm.finance.domain.usecase.ManageGeminiKeyUseCase
import app.pfm.finance.domain.usecase.ParseReceiptTextUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ReceiptScannerUiState(
    val hasGeminiKey: Boolean = false,
    val hasInMemoryImage: Boolean = false,
    val ocrTextInput: String = "",
    val isAnalyzing: Boolean = false,
    val extractedDraft: ReceiptDraft? = null,
    val errorReason: ScannerErrorReason? = null,
)

@HiltViewModel
class ReceiptScannerViewModel @Inject constructor(
    private val manageGeminiKeyUseCase: ManageGeminiKeyUseCase,
    private val parseReceiptTextUseCase: ParseReceiptTextUseCase,
    private val analyzeReceiptWithGeminiUseCase: AnalyzeReceiptWithGeminiUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(ReceiptScannerUiState())
    val state: StateFlow<ReceiptScannerUiState> = _state.asStateFlow()

    private var inMemoryImageBytes: ByteArray? = null

    fun refreshGeminiAvailability() {
        viewModelScope.launch {
            val available = manageGeminiKeyUseCase.hasKey()
            _state.update { current -> current.copy(hasGeminiKey = available) }
        }
    }

    fun onImageCapturedInMemory(jpegBytes: ByteArray?) {
        wipeImageBytes()
        if (jpegBytes == null || jpegBytes.isEmpty()) {
            _state.update { current ->
                current.copy(
                    hasInMemoryImage = false,
                    errorReason = ScannerErrorReason.INVALID_IMAGE,
                )
            }
        } else {
            inMemoryImageBytes = jpegBytes.copyOf()
            _state.update { current ->
                current.copy(
                    hasInMemoryImage = true,
                    errorReason = null,
                )
            }
        }
    }

    fun onOcrTextChange(text: String) {
        _state.update { current ->
            current.copy(
                ocrTextInput = text,
                errorReason = null,
            )
        }
    }

    fun onExtractLocalText() {
        when (val result = parseReceiptTextUseCase(_state.value.ocrTextInput)) {
            is ReceiptScanResult.Success -> _state.update { current ->
                current.copy(
                    extractedDraft = result.draft,
                    errorReason = null,
                )
            }
            is ReceiptScanResult.Failure -> _state.update { current ->
                current.copy(
                    extractedDraft = null,
                    errorReason = result.reason,
                )
            }
        }
    }

    fun onAnalyzeWithGemini() {
        if (_state.value.isAnalyzing) {
            return
        }
        val bytes = inMemoryImageBytes
        if (bytes == null || bytes.isEmpty()) {
            _state.update { current ->
                current.copy(
                    hasInMemoryImage = false,
                    errorReason = ScannerErrorReason.INVALID_IMAGE,
                )
            }
            return
        }
        _state.update { current -> current.copy(isAnalyzing = true, errorReason = null) }
        viewModelScope.launch {
            val result = analyzeReceiptWithGeminiUseCase(bytes)
            _state.update { current ->
                when (result) {
                    is ReceiptScanResult.Success -> current.copy(
                        isAnalyzing = false,
                        extractedDraft = result.draft,
                        errorReason = null,
                    )
                    is ReceiptScanResult.Failure -> current.copy(
                        isAnalyzing = false,
                        errorReason = result.reason,
                    )
                }
            }
        }
    }

    fun clearInMemorySession() {
        wipeImageBytes()
        _state.update { current ->
            current.copy(
                hasInMemoryImage = false,
                ocrTextInput = "",
                isAnalyzing = false,
                extractedDraft = null,
                errorReason = null,
            )
        }
    }

    override fun onCleared() {
        wipeImageBytes()
        super.onCleared()
    }

    private fun wipeImageBytes() {
        inMemoryImageBytes?.fill(0)
        inMemoryImageBytes = null
    }
}
