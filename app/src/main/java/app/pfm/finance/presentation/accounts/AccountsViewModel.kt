package app.pfm.finance.presentation.accounts

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.usecase.DeactivateAccountUseCase
import app.pfm.finance.domain.usecase.SaveAccountUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LiabilityField {
    MINIMUM_PAYMENT,
    NO_INTEREST_PAYMENT,
    CUTOFF_DAY,
    PAYMENT_DUE_DAY,
    ANNUAL_INTEREST_RATE,
}

enum class AccountsFeedback {
    SAVED,
    DEACTIVATED,
}

@Immutable
data class AccountsScreenActions(
    val onNameChange: (String) -> Unit,
    val onAliasChange: (String) -> Unit,
    val onTypeChange: (AccountType) -> Unit,
    val onCurrencyChange: (CurrencyCode) -> Unit,
    val onInitialAmountChange: (String) -> Unit,
    val onLastFourChange: (String) -> Unit,
    val onLiabilityFieldChange: (LiabilityField, String) -> Unit,
    val onSaveAccount: () -> Unit,
    val onEditAccount: (Account) -> Unit,
    val onCancelEdit: () -> Unit,
    val onDeactivateAccount: (Long) -> Unit,
    val onConsumeFeedback: () -> Unit = {},
    val onDismissError: () -> Unit = {},
)

@Immutable
data class AccountsUiState(
    val accounts: List<Account> = emptyList(),
    val editingAccountId: Long? = null,
    val name: String = "",
    val alias: String = "",
    val type: AccountType = AccountType.DEBIT,
    val currency: CurrencyCode = CurrencyCode.MXN,
    val initialAmount: String = "",
    val lastFour: String = "",
    val minimumMonthlyPayment: String = "",
    val noInterestPayment: String = "",
    val cutoffDay: String = "",
    val paymentDueDay: String = "",
    val annualInterestRate: String = "",
    val error: DomainError? = null,
    val feedback: AccountsFeedback? = null,
) {
    val isEditing: Boolean get() = editingAccountId != null
    val showLastFour: Boolean get() = type.supportsLastFour
    val isLiability: Boolean get() = type.isLiability
}

@Suppress("TooManyFunctions")
@HiltViewModel
class AccountsViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    private val saveAccountUseCase: SaveAccountUseCase,
    private val deactivateAccountUseCase: DeactivateAccountUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(AccountsUiState())
    val state: StateFlow<AccountsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            accountRepository.observeActiveAccounts().collect { activeAccounts ->
                _state.update { current -> current.copy(accounts = activeAccounts) }
            }
        }
    }

    fun onNameChange(proposed: String) {
        _state.update { current ->
            current.copy(
                name = CaptureValidator.sanitizeBoundedText(proposed, CaptureLimits.NAME_MAX),
                error = null,
                feedback = null,
            )
        }
    }

    fun onAliasChange(proposed: String) {
        _state.update { current ->
            current.copy(
                alias = CaptureValidator.sanitizeBoundedText(proposed, CaptureLimits.ALIAS_MAX),
                error = null,
                feedback = null,
            )
        }
    }

    fun onTypeChange(type: AccountType) {
        _state.update { current ->
            current.copy(
                type = type,
                lastFour = if (type.supportsLastFour) current.lastFour else "",
                minimumMonthlyPayment = if (type.isLiability) current.minimumMonthlyPayment else "",
                noInterestPayment = if (type.isLiability) current.noInterestPayment else "",
                cutoffDay = if (type.isLiability) current.cutoffDay else "",
                paymentDueDay = if (type.isLiability) current.paymentDueDay else "",
                annualInterestRate = if (type.isLiability) current.annualInterestRate else "",
                error = null,
                feedback = null,
            )
        }
    }

    fun onCurrencyChange(currency: CurrencyCode) {
        _state.update { current ->
            current.copy(
                currency = currency,
                initialAmount = CaptureValidator.alignAmountToCurrency(current.initialAmount, currency),
                minimumMonthlyPayment = CaptureValidator.alignAmountToCurrency(
                    current.minimumMonthlyPayment,
                    currency,
                ),
                noInterestPayment = CaptureValidator.alignAmountToCurrency(
                    current.noInterestPayment,
                    currency,
                ),
                error = null,
                feedback = null,
            )
        }
    }

    fun onInitialAmountChange(proposed: String) {
        _state.update { current ->
            val sanitized = CaptureValidator.sanitizeAmountInput(proposed, current.currency)
                ?: return@update current
            current.copy(initialAmount = sanitized, error = null, feedback = null)
        }
    }

    fun onLastFourChange(proposed: String) {
        _state.update { current ->
            if (!current.type.supportsLastFour) return@update current
            val sanitized = CaptureValidator.sanitizeLastFour(proposed) ?: return@update current
            current.copy(lastFour = sanitized, error = null, feedback = null)
        }
    }

    fun onLiabilityFieldChange(field: LiabilityField, proposed: String) {
        _state.update { current ->
            if (!current.type.isLiability) {
                current
            } else {
                applyLiabilityField(current, field, proposed)
            }
        }
    }

    fun onEditAccount(account: Account?) {
        _state.update { current -> stateForEditing(current, account) }
    }

    fun onSaveAccount() {
        when (val built = buildAccountFromState(_state.value)) {
            is DomainResult.Failure -> _state.update {
                it.copy(error = built.error, feedback = null)
            }
            is DomainResult.Success -> viewModelScope.launch {
                when (val result = saveAccountUseCase(built.value)) {
                    is DomainResult.Failure -> _state.update {
                        it.copy(error = result.error, feedback = null)
                    }
                    is DomainResult.Success -> _state.update { current ->
                        AccountsUiState(
                            accounts = current.accounts,
                            feedback = AccountsFeedback.SAVED,
                        )
                    }
                }
            }
        }
    }

    fun onDeactivateAccount(accountId: Long) {
        viewModelScope.launch {
            when (val result = deactivateAccountUseCase(accountId)) {
                is DomainResult.Failure -> _state.update {
                    it.copy(error = result.error, feedback = null)
                }
                is DomainResult.Success -> _state.update { current ->
                    val base = if (current.editingAccountId == accountId) {
                        AccountsUiState(accounts = current.accounts)
                    } else {
                        current
                    }
                    base.copy(error = null, feedback = AccountsFeedback.DEACTIVATED)
                }
            }
        }
    }

    fun onConsumeFeedback() {
        _state.update { it.copy(feedback = null) }
    }

    fun onDismissError() {
        _state.update { it.copy(error = null) }
    }
}
