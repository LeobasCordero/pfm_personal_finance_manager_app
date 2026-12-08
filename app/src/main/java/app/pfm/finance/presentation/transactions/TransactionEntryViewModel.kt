package app.pfm.finance.presentation.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.ReceiptDraft
import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.TransactionFilter
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.CategoryRepository
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.domain.repository.SavingsGoalRepository
import app.pfm.finance.domain.usecase.AddTransactionUseCase
import app.pfm.finance.domain.usecase.ApplyTransactionTemplateUseCase
import app.pfm.finance.domain.usecase.DeactivateTransactionTemplateUseCase
import app.pfm.finance.domain.usecase.ObserveTransactionTemplatesUseCase
import app.pfm.finance.domain.usecase.QueryTransactionsUseCase
import app.pfm.finance.domain.usecase.SaveTransactionTemplateUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.RoundingMode
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("TooManyFunctions", "LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TransactionEntryViewModel private constructor(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val addTransactionUseCase: AddTransactionUseCase,
    private val queryTransactionsUseCase: QueryTransactionsUseCase,
    private val observeTransactionTemplatesUseCase: ObserveTransactionTemplatesUseCase,
    private val saveTransactionTemplateUseCase: SaveTransactionTemplateUseCase,
    private val deactivateTransactionTemplateUseCase: DeactivateTransactionTemplateUseCase,
    private val applyTransactionTemplateUseCase: ApplyTransactionTemplateUseCase,
    private val savingsGoalRepository: SavingsGoalRepository?,
    private val preferencesRepository: PreferencesRepository?,
    @Suppress("UnusedPrivateProperty") marker: Unit,
) : ViewModel() {
    @Inject
    constructor(
        accountRepository: AccountRepository,
        categoryRepository: CategoryRepository,
        addTransactionUseCase: AddTransactionUseCase,
        queryTransactionsUseCase: QueryTransactionsUseCase,
        observeTransactionTemplatesUseCase: ObserveTransactionTemplatesUseCase,
        saveTransactionTemplateUseCase: SaveTransactionTemplateUseCase,
        deactivateTransactionTemplateUseCase: DeactivateTransactionTemplateUseCase,
        applyTransactionTemplateUseCase: ApplyTransactionTemplateUseCase,
        savingsGoalRepository: SavingsGoalRepository,
        preferencesRepository: PreferencesRepository,
    ) : this(
        accountRepository = accountRepository,
        categoryRepository = categoryRepository,
        addTransactionUseCase = addTransactionUseCase,
        queryTransactionsUseCase = queryTransactionsUseCase,
        observeTransactionTemplatesUseCase = observeTransactionTemplatesUseCase,
        saveTransactionTemplateUseCase = saveTransactionTemplateUseCase,
        deactivateTransactionTemplateUseCase = deactivateTransactionTemplateUseCase,
        applyTransactionTemplateUseCase = applyTransactionTemplateUseCase,
        savingsGoalRepository = savingsGoalRepository,
        preferencesRepository = preferencesRepository,
        marker = Unit,
    )

    internal constructor(
        accountRepository: AccountRepository,
        categoryRepository: CategoryRepository,
        addTransactionUseCase: AddTransactionUseCase,
        queryTransactionsUseCase: QueryTransactionsUseCase,
        observeTransactionTemplatesUseCase: ObserveTransactionTemplatesUseCase,
        saveTransactionTemplateUseCase: SaveTransactionTemplateUseCase,
        deactivateTransactionTemplateUseCase: DeactivateTransactionTemplateUseCase,
        applyTransactionTemplateUseCase: ApplyTransactionTemplateUseCase,
    ) : this(
        accountRepository = accountRepository,
        categoryRepository = categoryRepository,
        addTransactionUseCase = addTransactionUseCase,
        queryTransactionsUseCase = queryTransactionsUseCase,
        observeTransactionTemplatesUseCase = observeTransactionTemplatesUseCase,
        saveTransactionTemplateUseCase = saveTransactionTemplateUseCase,
        deactivateTransactionTemplateUseCase = deactivateTransactionTemplateUseCase,
        applyTransactionTemplateUseCase = applyTransactionTemplateUseCase,
        savingsGoalRepository = null,
        preferencesRepository = null,
        marker = Unit,
    )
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
            accountRepository.observeAllAccounts().collect { allAccounts ->
                _state.update { current -> current.copy(allAccounts = allAccounts) }
            }
        }
        viewModelScope.launch {
            categoryRepository.observeActiveCategories().collect { activeCategories ->
                _state.update { current -> applyActiveCategories(current, activeCategories) }
                filterFlow.value = toDomainFilter(_state.value)
            }
        }
        viewModelScope.launch {
            observeTransactionTemplatesUseCase().collect { activeTemplates ->
                _state.update { current -> current.copy(templates = activeTemplates) }
            }
        }
        savingsGoalRepository?.let { repo ->
            viewModelScope.launch {
                repo.observeActiveGoals().collect { goals ->
                    _state.update { current ->
                        val resolvedGoal = current.selectedGoalId
                            ?.takeIf { id -> goals.any { it.id == id } }
                        current.copy(activeGoals = goals, selectedGoalId = resolvedGoal)
                    }
                }
            }
        }
        preferencesRepository?.let { repo ->
            viewModelScope.launch {
                repo.observePreferences().collect { prefs ->
                    _state.update { current -> current.copy(preferences = prefs) }
                }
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

    fun onKindChange(kind: TransactionKind) {
        _state.update { current -> applyKindChange(current, kind) }
    }

    fun onCurrencyChange(currency: CurrencyCode) {
        _state.update { current ->
            current.copy(
                selectedCurrency = currency,
                amount = CaptureValidator.alignAmountToCurrency(current.amount, currency),
                error = null,
                invalidDate = false,
                savedFeedback = false,
            )
        }
    }

    fun onGoalSelect(goalId: Long?) {
        _state.update { current ->
            current.copy(
                selectedGoalId = goalId,
                error = null,
                invalidDate = false,
                savedFeedback = false,
            )
        }
    }

    fun onResetForm() {
        _state.update { current ->
            val defaultAccount = current.accounts.firstOrNull()
            val defaultCurrency = defaultAccount?.currency ?: CurrencyCode.MXN
            current.copy(
                type = TransactionType.EXPENSE,
                selectedKind = TransactionKind.PURCHASE,
                selectedAccountId = defaultAccount?.id,
                targetAccountId = null,
                selectedCurrency = defaultCurrency,
                selectedCategoryId = defaultCategoryIdForType(current.categories, TransactionType.EXPENSE),
                selectedGoalId = null,
                dateText = todayIsoDate(),
                amount = "",
                concept = "",
                error = null,
                invalidDate = false,
                savedFeedback = false,
            )
        }
    }

    fun onConsumeFeedback() {
        _state.update { it.copy(savedFeedback = false, templateFeedback = null) }
    }

    fun onDismissError() {
        _state.update { it.copy(error = null, invalidDate = false, templateFeedback = null) }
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

    fun applyScannedDraft(draft: ReceiptDraft) {
        _state.update { current ->
            val sanitizedAmount = draft.amount
                ?.let { amount ->
                    val scaled = if (amount.scale() > current.currency.minorUnitScale) {
                        amount.setScale(current.currency.minorUnitScale, RoundingMode.HALF_UP)
                    } else {
                        amount
                    }
                    CaptureValidator.sanitizeAmountInput(scaled.toPlainString(), current.currency)
                }
                ?: current.amount
            val updatedDate = draft.date?.toString() ?: current.dateText
            val updatedConcept = draft.concept
                ?.let { CaptureValidator.sanitizeBoundedText(it, CaptureLimits.CONCEPT_MAX) }
                ?: current.concept
            current.copy(
                amount = sanitizedAmount,
                dateText = updatedDate,
                concept = updatedConcept,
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
                            selectedGoalId = null,
                            error = null,
                            invalidDate = false,
                            savedFeedback = true,
                        )
                    }
                }
            }
        }
    }

    fun onTemplateNameChange(proposed: String) {
        _state.update { current ->
            current.copy(
                templateName = CaptureValidator.sanitizeBoundedText(proposed, CaptureLimits.NAME_MAX),
                templateFeedback = null,
            )
        }
    }

    fun onTemplateFrequencyChange(frequency: TemplateFrequency) {
        _state.update { current ->
            current.copy(
                templateFrequency = frequency,
                templateDayOfMonth = if (frequency == TemplateFrequency.RECURRING) {
                    current.templateDayOfMonth
                } else {
                    ""
                },
                templateFeedback = null,
            )
        }
    }

    fun onTemplateDayOfMonthChange(proposed: String) {
        _state.update { current ->
            val sanitized = CaptureValidator.sanitizeBoundedInteger(
                proposed = proposed,
                min = CaptureLimits.DAY_OF_MONTH_MIN,
                max = CaptureLimits.DAY_OF_MONTH_MAX,
                maxDigits = CaptureLimits.DAY_MAX_DIGITS,
            ) ?: return@update current
            current.copy(templateDayOfMonth = sanitized, templateFeedback = null)
        }
    }

    fun onSaveAsTemplate() {
        when (val parsed = buildTemplateFromState(_state.value)) {
            is ParsedTemplateEntry.Failure -> _state.update {
                it.copy(templateFeedback = TemplateFeedback.Error(parsed.error))
            }
            is ParsedTemplateEntry.Valid -> viewModelScope.launch {
                when (val result = saveTransactionTemplateUseCase(parsed.template)) {
                    is DomainResult.Failure -> _state.update {
                        it.copy(templateFeedback = TemplateFeedback.Error(result.error))
                    }
                    is DomainResult.Success -> _state.update { current ->
                        current.copy(
                            templateName = "",
                            templateDayOfMonth = "",
                            templateFeedback = TemplateFeedback.Saved,
                        )
                    }
                }
            }
        }
    }

    fun onPrefillFromTemplate(template: TransactionTemplate) {
        _state.update { current -> applyPrefillFromTemplate(current, template) }
    }

    fun onApplyTemplate(template: TransactionTemplate) {
        val targetDate = resolveApplyDate(_state.value.dateText)
        viewModelScope.launch {
            when (val result = applyTransactionTemplateUseCase(template, targetDate)) {
                is DomainResult.Failure -> _state.update {
                    it.copy(templateFeedback = TemplateFeedback.Error(result.error))
                }
                is DomainResult.Success -> _state.update {
                    it.copy(templateFeedback = TemplateFeedback.Applied)
                }
            }
        }
    }

    fun onDeactivateTemplate(templateId: Long) {
        viewModelScope.launch {
            deactivateTransactionTemplateUseCase(templateId)
            _state.update { it.copy(templateFeedback = TemplateFeedback.Deactivated) }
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
