package app.pfm.finance.presentation.options

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.domain.model.BackupErrorReason
import app.pfm.finance.domain.model.BackupOperationResult
import app.pfm.finance.domain.model.RestoreOperationResult
import app.pfm.finance.domain.usecase.ManageDriveSessionUseCase
import app.pfm.finance.domain.usecase.RestoreDriveBackupUseCase
import app.pfm.finance.domain.usecase.RunDriveBackupUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class RestoredSummaryUi(
    val fileName: String,
    val accountsRestored: Int,
    val transactionsRestored: Int,
)

@Immutable
data class DriveBackupUiState(
    val hasDriveSession: Boolean = false,
    val tokenInput: String = "",
    val tokenError: Boolean = false,
    val isRunningBackup: Boolean = false,
    val isRestoring: Boolean = false,
    val showRestoreConfirmation: Boolean = false,
    val lastBackupFileName: String? = null,
    val lastRestoredSummary: RestoredSummaryUi? = null,
    val errorReason: BackupErrorReason? = null,
)

@Immutable
data class DriveBackupActions(
    val onTokenInputChange: (String) -> Unit,
    val onSaveDriveToken: () -> Unit,
    val onDisconnectDrive: () -> Unit,
    val onRunBackupNow: () -> Unit,
    val onRequestRestore: () -> Unit,
    val onDismissRestoreConfirmation: () -> Unit,
    val onConfirmRestore: () -> Unit,
)

@HiltViewModel
class DriveBackupViewModel @Inject constructor(
    private val manageDriveSessionUseCase: ManageDriveSessionUseCase,
    private val runDriveBackupUseCase: RunDriveBackupUseCase,
    private val restoreDriveBackupUseCase: RestoreDriveBackupUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(DriveBackupUiState())
    val state: StateFlow<DriveBackupUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val active = manageDriveSessionUseCase.hasSession()
            _state.update { it.copy(hasDriveSession = active) }
        }
    }

    fun onTokenInputChange(value: String) {
        _state.update {
            it.copy(
                tokenInput = value,
                tokenError = false,
                errorReason = null,
            )
        }
    }

    fun onSaveDriveToken() {
        val rawToken = _state.value.tokenInput
        viewModelScope.launch {
            val saved = manageDriveSessionUseCase.saveToken(rawToken)
            if (saved) {
                _state.update {
                    it.copy(
                        hasDriveSession = true,
                        tokenInput = "",
                        tokenError = false,
                        errorReason = null,
                    )
                }
            } else {
                _state.update { it.copy(tokenError = true) }
            }
        }
    }

    fun onDisconnectDrive() {
        viewModelScope.launch {
            manageDriveSessionUseCase.disconnect()
            _state.update {
                it.copy(
                    hasDriveSession = false,
                    tokenInput = "",
                    tokenError = false,
                    showRestoreConfirmation = false,
                    lastBackupFileName = null,
                    lastRestoredSummary = null,
                    errorReason = null,
                )
            }
        }
    }

    fun onRunBackupNow() {
        val current = _state.value
        if (current.isRunningBackup || current.isRestoring) {
            return
        }
        _state.update {
            it.copy(
                isRunningBackup = true,
                lastBackupFileName = null,
                lastRestoredSummary = null,
                errorReason = null,
            )
        }
        viewModelScope.launch {
            when (val result = runDriveBackupUseCase()) {
                is BackupOperationResult.Success -> _state.update {
                    it.copy(
                        isRunningBackup = false,
                        lastBackupFileName = result.file.name,
                        errorReason = null,
                    )
                }
                is BackupOperationResult.Failure -> _state.update {
                    it.copy(
                        isRunningBackup = false,
                        errorReason = result.reason,
                    )
                }
            }
        }
    }

    fun onRequestRestore() {
        val current = _state.value
        if (current.isRunningBackup || current.isRestoring) {
            return
        }
        _state.update { it.copy(showRestoreConfirmation = true) }
    }

    fun onDismissRestoreConfirmation() {
        _state.update { it.copy(showRestoreConfirmation = false) }
    }

    fun onConfirmRestore() {
        val current = _state.value
        if (current.isRunningBackup || current.isRestoring) {
            return
        }
        _state.update {
            it.copy(
                showRestoreConfirmation = false,
                isRestoring = true,
                lastBackupFileName = null,
                lastRestoredSummary = null,
                errorReason = null,
            )
        }
        viewModelScope.launch {
            when (val result = restoreDriveBackupUseCase()) {
                is RestoreOperationResult.Success -> _state.update {
                    it.copy(
                        isRestoring = false,
                        lastRestoredSummary = RestoredSummaryUi(
                            fileName = result.file.name,
                            accountsRestored = result.accountsRestored,
                            transactionsRestored = result.transactionsRestored,
                        ),
                        errorReason = null,
                    )
                }
                is RestoreOperationResult.Failure -> _state.update {
                    it.copy(
                        isRestoring = false,
                        errorReason = result.reason,
                    )
                }
            }
        }
    }
}
