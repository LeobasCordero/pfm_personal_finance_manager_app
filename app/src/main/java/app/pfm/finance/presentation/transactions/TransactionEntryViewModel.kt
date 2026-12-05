package app.pfm.finance.presentation.transactions

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionFilter
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.CategoryRepository
import app.pfm.finance.domain.usecase.AddTransactionUseCase
import app.pfm.finance.domain.usecase.QueryTransactionsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface TransactionFilterAction {
    data class Type(val type: TransactionType?) : TransactionFilterAction
    data class Account(val accountId: Long?) : TransactionFilterAction
    data class Category(val categoryId: Long?) : TransactionFilterAction
    data class Concept(val query: String) : TransactionFilterAction
}

@Immutable
data class TransactionEntryActions(
    val onTypeChange: (TransactionType) -> Unit,
    val onAccountSelect: (Long) -> Unit,
    val onTargetAccountSelect: (Long) -> Unit,
    val onCategorySelect: (Long) -> Unit,
    val onDateChange: (String) -> Unit,
    val onAmountChange: (String) -> Unit,
    val onConceptChange: (String) -> Unit,
    val onSaveTransaction: () -> Unit,
    val onFilterAction: (TransactionFilterAction) -> Unit,
    val onClearFilters: () -> Unit,
)

@Immutable
data class TransactionEntryUiState(
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val type: TransactionType = TransactionType.EXPENSE,
    val selectedAccountId: Long? = null,
    val targetAccountId: Long? = null,
    val selectedCategoryId: Long? = null,
    val dateText: String = todayIsoDate(),
    val amount: String = "",
    val concept: String = "",
    val error: DomainError? = null,
    val invalidDate: Boolean = false,
    val savedFeedback: Boolean = false,
    val filterType: TransactionType? = null,
    val filterAccountId: Long? = null,
    val filterCategoryId: Long? = null,
    val filterConceptQuery: String = "",
) {
    val selectedAccount: Account?
        get() = accounts.firstOrNull { it.id == selectedAccountId }

    val currency: CurrencyCode
        get() = selectedAccount?.currency ?: CurrencyCode.MXN

    val availableCategories: List<Category>
        get() = categoriesForType(categories, type)

    val hasActiveAccounts: Boolean
        get() = accounts.isNotEmpty()

    val hasActiveFilters: Boolean
        get() = filterType != null ||
            filterAccountId != null ||
            filterCategoryId != null ||
            filterConceptQuery.isNotBlank()
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TransactionEntryViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val addTransactionUseCase: AddTransactionUseCase,
    private val queryTransactionsUseCase: QueryTransactionsUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(TransactionEntryUiState())
    val state: StateFlow<TransactionEntryUiState> = _state.asStateFlow()

    private val filterFlow = MutableStateFlow(TransactionFilter())

    init {
        viewModelScope.launch {
            accountRepository.observeActiveAccounts().collect { activeAccounts ->
                _state.update { current -> applyActiveAccounts(current, activeAccounts) }
                filterFlow.value = toDomainFilter(_state.value)
            }
        }
        viewModelScope.launch {
            categoryRepository.observeActiveCategories().collect { activeCategories ->
                _state.update { current -> applyActiveCategories(current, activeCategories) }
                filterFlow.value = toDomainFilter(_state.value)
            }
        }
        viewModelScope.launch {
            filterFlow
                .flatMapLatest { filter ->
                    when (val result = queryTransactionsUseCase(filter)) {
                        is DomainResult.Success -> result.value
                        is DomainResult.Failure -> flowOf(emptyList())
                    }
                }
                .collect { movements ->
                    _state.update { current -> current.copy(transactions = movements) }
                }
        }
    }

    fun onTypeChange(type: TransactionType) {
        _state.update { current -> applyTypeChange(current, type) }
    }

    fun onAccountSelect(accountId: Long) {
        _state.update { current -> applySourceAccountSelection(current, accountId) }
    }

    fun onTargetAccountSelect(accountId: Long) {
        _state.update { current ->
            current.copy(
                targetAccountId = accountId,
                error = null,
                invalidDate = false,
                savedFeedback = false,
            )
        }
    }

    fun onCategorySelect(categoryId: Long) {
        _state.update { current ->
            current.copy(
                selectedCategoryId = categoryId,
                error = null,
                invalidDate = false,
                savedFeedback = false,
            )
        }
    }

    fun onDateChange(proposed: String) {
        _state.update { current ->
            current.copy(
                dateText = CaptureValidator.sanitizeBoundedText(proposed, DATE_INPUT_MAX_LENGTH),
                error = null,
                invalidDate = false,
                savedFeedback = false,
            )
        }
    }

    fun onAmountChange(proposed: String) {
        _state.update { current ->
            val sanitized = CaptureValidator.sanitizeAmountInput(proposed, current.currency)
                ?: return@update current
            current.copy(
                amount = sanitized,
                error = null,
                invalidDate = false,
                savedFeedback = false,
            )
        }
    }

    fun onConceptChange(proposed: String) {
        _state.update { current ->
            current.copy(
                concept = CaptureValidator.sanitizeBoundedText(proposed, CaptureLimits.CONCEPT_MAX),
                error = null,
                invalidDate = false,
                savedFeedback = false,
            )
        }
    }

    fun onSaveTransaction() {
        when (val parsed = buildTransactionFromState(_state.value)) {
            ParsedTransactionEntry.InvalidDate -> _state.update {
                it.copy(invalidDate = true, error = null, savedFeedback = false)
            }
            is ParsedTransactionEntry.Failure -> _state.update {
                it.copy(error = parsed.error, invalidDate = false, savedFeedback = false)
            }
            is ParsedTransactionEntry.Valid -> viewModelScope.launch {
                when (val result = addTransactionUseCase(parsed.transaction)) {
                    is DomainResult.Failure -> _state.update {
                        it.copy(error = result.error, invalidDate = false, savedFeedback = false)
                    }
                    is DomainResult.Success -> _state.update { current ->
                        current.copy(
                            amount = "",
                            concept = "",
                            error = null,
                            invalidDate = false,
                            savedFeedback = true,
                        )
                    }
                }
            }
        }
    }

    fun onFilterAction(action: TransactionFilterAction) {
        _state.update { current -> applyFilterAction(current, action) }
        filterFlow.value = toDomainFilter(_state.value)
    }

    fun onClearFilters() {
        _state.update { current ->
            current.copy(
                filterType = null,
                filterAccountId = null,
                filterCategoryId = null,
                filterConceptQuery = "",
            )
        }
        filterFlow.value = TransactionFilter()
    }
}
