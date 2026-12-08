package app.pfm.finance.presentation.goals

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.GoalKind
import app.pfm.finance.domain.model.GoalProgress
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.domain.usecase.DeactivateSavingsGoalUseCase
import app.pfm.finance.domain.usecase.ObserveSavingsGoalsUseCase
import app.pfm.finance.domain.usecase.RecordGoalContributionUseCase
import app.pfm.finance.domain.usecase.SaveSavingsGoalUseCase
import app.pfm.finance.domain.usecase.convertCurrency
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface GoalsFeedback {
    data object GoalSaved : GoalsFeedback
    data object GoalDeactivated : GoalsFeedback
    data object ContributionRecorded : GoalsFeedback
    data object ReminderSaved : GoalsFeedback
    data object InvalidDate : GoalsFeedback
    data class Error(val error: DomainError) : GoalsFeedback
}

@Immutable
data class GoalsScreenActions(
    val onKindChange: (GoalKind) -> Unit = {},
    val onNameChange: (String) -> Unit,
    val onPurposeChange: (String) -> Unit,
    val onTargetAmountChange: (String) -> Unit,
    val onCurrencyChange: (CurrencyCode) -> Unit,
    val onTargetDateChange: (String) -> Unit,
    val onSaveGoal: () -> Unit,
    val onStartEditGoal: (SavingsGoal) -> Unit,
    val onCancelEdit: () -> Unit,
    val onDeactivateGoal: (Long) -> Unit,
    val onStartContribution: (Long) -> Unit,
    val onCancelContribution: () -> Unit,
    val onContributionAmountChange: (String) -> Unit,
    val onContributionCurrencyChange: (CurrencyCode) -> Unit = {},
    val onContributionAccountChange: (Long?) -> Unit = {},
    val onContributionDateChange: (String) -> Unit,
    val onContributionNoteChange: (String) -> Unit,
    val onSaveContribution: () -> Unit,
    val onSaveGoalReminder: (SavingsGoal, Boolean, String, String, String) -> Unit = { _, _, _, _, _ -> },
    val onConsumeFeedback: () -> Unit = {},
    val onDismissError: () -> Unit = {},
)

@Immutable
data class GoalsUiState(
    val isLoading: Boolean = true,
    val goals: List<GoalProgress> = emptyList(),
    val activeAccounts: List<Account> = emptyList(),
    val allAccounts: List<Account> = emptyList(),
    val preferences: AppPreferences = AppPreferences(),
    val editingGoalId: Long? = null,
    val kind: GoalKind = GoalKind.GOAL,
    val name: String = "",
    val purpose: String = "",
    val targetAmount: String = "",
    val currency: CurrencyCode = CurrencyCode.MXN,
    val targetDateText: String = "",
    val contributingGoalId: Long? = null,
    val contributionAmount: String = "",
    val contributionCurrency: CurrencyCode = CurrencyCode.MXN,
    val contributionAccountId: Long? = null,
    val contributionDateText: String = todayIsoDate(),
    val contributionNote: String = "",
    val feedback: GoalsFeedback? = null,
) {
    val isEditing: Boolean get() = editingGoalId != null
    val pendingReminderCount: Int get() = goals.count { it.needsContributionThisMonth }
    val goalItems: List<GoalProgress> get() = goals.filter { it.goal.kind == GoalKind.GOAL }
    val savingsItems: List<GoalProgress> get() = goals.filter { it.goal.kind == GoalKind.SAVINGS }
    val contributionPreferredPreview: BigDecimal?
        get() {
            if (contributionCurrency == preferences.preferredCurrency) {
                return null
            }
            val parsed = parsePositiveAmountOrNull(contributionAmount) ?: return null
            return convertCurrency(
                amount = parsed,
                from = contributionCurrency,
                to = preferences.preferredCurrency,
                preferences = preferences,
            )
        }
}

@Suppress("TooManyFunctions", "LongParameterList")
@HiltViewModel
class GoalsViewModel private constructor(
    observeSavingsGoalsUseCase: ObserveSavingsGoalsUseCase,
    private val saveSavingsGoalUseCase: SaveSavingsGoalUseCase,
    private val deactivateSavingsGoalUseCase: DeactivateSavingsGoalUseCase,
    private val recordGoalContributionUseCase: RecordGoalContributionUseCase,
    accountRepository: AccountRepository?,
    preferencesRepository: PreferencesRepository?,
    @Suppress("UnusedPrivateProperty") marker: Unit,
) : ViewModel() {
    @Inject
    constructor(
        observeSavingsGoalsUseCase: ObserveSavingsGoalsUseCase,
        saveSavingsGoalUseCase: SaveSavingsGoalUseCase,
        deactivateSavingsGoalUseCase: DeactivateSavingsGoalUseCase,
        recordGoalContributionUseCase: RecordGoalContributionUseCase,
        accountRepository: AccountRepository,
        preferencesRepository: PreferencesRepository,
    ) : this(
        observeSavingsGoalsUseCase = observeSavingsGoalsUseCase,
        saveSavingsGoalUseCase = saveSavingsGoalUseCase,
        deactivateSavingsGoalUseCase = deactivateSavingsGoalUseCase,
        recordGoalContributionUseCase = recordGoalContributionUseCase,
        accountRepository = accountRepository,
        preferencesRepository = preferencesRepository,
        marker = Unit,
    )

    internal constructor(
        observeSavingsGoalsUseCase: ObserveSavingsGoalsUseCase,
        saveSavingsGoalUseCase: SaveSavingsGoalUseCase,
        deactivateSavingsGoalUseCase: DeactivateSavingsGoalUseCase,
        recordGoalContributionUseCase: RecordGoalContributionUseCase,
    ) : this(
        observeSavingsGoalsUseCase = observeSavingsGoalsUseCase,
        saveSavingsGoalUseCase = saveSavingsGoalUseCase,
        deactivateSavingsGoalUseCase = deactivateSavingsGoalUseCase,
        recordGoalContributionUseCase = recordGoalContributionUseCase,
        accountRepository = null,
        preferencesRepository = null,
        marker = Unit,
    )

    private val _state = MutableStateFlow(GoalsUiState())
    val state: StateFlow<GoalsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            observeSavingsGoalsUseCase().collect { goals ->
                _state.update { current ->
                    current.copy(isLoading = false, goals = goals)
                }
            }
        }
        if (accountRepository != null) {
            viewModelScope.launch {
                accountRepository.observeActiveAccounts().collect { accounts ->
                    _state.update { current -> current.copy(activeAccounts = accounts) }
                }
            }
            viewModelScope.launch {
                accountRepository.observeAllAccounts().collect { accounts ->
                    _state.update { current -> current.copy(allAccounts = accounts) }
                }
            }
        }
        if (preferencesRepository != null) {
            viewModelScope.launch {
                preferencesRepository.observePreferences().collect { prefs ->
                    _state.update { current -> current.copy(preferences = prefs) }
                }
            }
        }
    }

    fun onKindChange(kind: GoalKind) {
        _state.update { current ->
            current.copy(
                kind = kind,
                targetDateText = if (kind == GoalKind.SAVINGS) "" else current.targetDateText,
                feedback = null,
            )
        }
    }

    fun onNameChange(proposed: String) {
        _state.update { current ->
            current.copy(
                name = CaptureValidator.sanitizeBoundedText(proposed, CaptureLimits.NAME_MAX),
                feedback = null,
            )
        }
    }

    fun onPurposeChange(proposed: String) {
        _state.update { current ->
            current.copy(
                purpose = CaptureValidator.sanitizeBoundedText(proposed, CaptureLimits.GOAL_PURPOSE_MAX),
                feedback = null,
            )
        }
    }

    fun onTargetAmountChange(proposed: String) {
        _state.update { current ->
            val sanitized = CaptureValidator.sanitizeAmountInput(proposed, current.currency)
                ?: return@update current
            current.copy(targetAmount = sanitized, feedback = null)
        }
    }

    fun onCurrencyChange(currency: CurrencyCode) {
        _state.update { current ->
            current.copy(
                currency = currency,
                targetAmount = CaptureValidator.alignAmountToCurrency(current.targetAmount, currency),
                feedback = null,
            )
        }
    }

    fun onTargetDateChange(proposed: String) {
        _state.update { current ->
            current.copy(
                targetDateText = CaptureValidator.sanitizeBoundedText(proposed, GOAL_DATE_INPUT_MAX_LENGTH),
                feedback = null,
            )
        }
    }

    fun onSaveGoal() {
        when (val parsed = buildGoalFromState(_state.value)) {
            ParsedGoalForm.InvalidDate -> _state.update {
                it.copy(feedback = GoalsFeedback.InvalidDate)
            }
            is ParsedGoalForm.Failure -> _state.update {
                it.copy(feedback = GoalsFeedback.Error(parsed.error))
            }
            is ParsedGoalForm.Valid -> viewModelScope.launch {
                when (val result = saveSavingsGoalUseCase(parsed.goal)) {
                    is DomainResult.Failure -> _state.update {
                        it.copy(feedback = GoalsFeedback.Error(result.error))
                    }
                    is DomainResult.Success -> _state.update { current ->
                        current.resetGoalForm().copy(feedback = GoalsFeedback.GoalSaved)
                    }
                }
            }
        }
    }

    fun onStartEditGoal(goal: SavingsGoal) {
        val formattedTarget = if (goal.kind == GoalKind.SAVINGS && goal.targetAmount.compareTo(BigDecimal.ZERO) == 0) {
            ""
        } else {
            goal.targetAmount.toPlainString()
        }
        _state.update { current ->
            current.copy(
                editingGoalId = goal.id,
                kind = goal.kind,
                name = goal.name,
                purpose = goal.purpose,
                targetAmount = formattedTarget,
                currency = goal.currency,
                targetDateText = if (goal.kind == GoalKind.SAVINGS) "" else goal.targetDate?.toString().orEmpty(),
                feedback = null,
            )
        }
    }

    fun onCancelEdit() {
        _state.update { current -> current.resetGoalForm().copy(feedback = null) }
    }

    fun onDeactivateGoal(goalId: Long) {
        viewModelScope.launch {
            when (val result = deactivateSavingsGoalUseCase(goalId)) {
                is DomainResult.Failure -> _state.update {
                    it.copy(feedback = GoalsFeedback.Error(result.error))
                }
                is DomainResult.Success -> _state.update { current ->
                    val clearedEdit = if (current.editingGoalId == goalId) {
                        current.resetGoalForm()
                    } else {
                        current
                    }
                    val clearedContribution = if (clearedEdit.contributingGoalId == goalId) {
                        clearedEdit.resetContributionForm()
                    } else {
                        clearedEdit
                    }
                    clearedContribution.copy(feedback = GoalsFeedback.GoalDeactivated)
                }
            }
        }
    }

    fun onStartContribution(goalId: Long) {
        _state.update { current ->
            val goalCurrency = current.goals
                .firstOrNull { it.goal.id == goalId }
                ?.goal
                ?.currency
                ?: current.preferences.preferredCurrency
            current.copy(
                contributingGoalId = goalId,
                contributionAmount = "",
                contributionCurrency = goalCurrency,
                contributionAccountId = current.activeAccounts.firstOrNull()?.id,
                contributionDateText = todayIsoDate(),
                contributionNote = "",
                feedback = null,
            )
        }
    }

    fun onCancelContribution() {
        _state.update { current -> current.resetContributionForm().copy(feedback = null) }
    }

    fun onContributionAmountChange(proposed: String) {
        _state.update { current ->
            val sanitized = CaptureValidator.sanitizeAmountInput(proposed, current.contributionCurrency)
                ?: return@update current
            current.copy(contributionAmount = sanitized, feedback = null)
        }
    }

    fun onContributionCurrencyChange(currency: CurrencyCode) {
        _state.update { current ->
            current.copy(
                contributionCurrency = currency,
                contributionAmount = CaptureValidator.alignAmountToCurrency(current.contributionAmount, currency),
                feedback = null,
            )
        }
    }

    fun onContributionAccountChange(accountId: Long?) {
        _state.update { current ->
            current.copy(contributionAccountId = accountId, feedback = null)
        }
    }

    fun onContributionDateChange(proposed: String) {
        _state.update { current ->
            current.copy(
                contributionDateText = CaptureValidator.sanitizeBoundedText(
                    proposed,
                    GOAL_DATE_INPUT_MAX_LENGTH,
                ),
                feedback = null,
            )
        }
    }

    fun onContributionNoteChange(proposed: String) {
        _state.update { current ->
            current.copy(
                contributionNote = CaptureValidator.sanitizeBoundedText(
                    proposed,
                    CaptureLimits.CONCEPT_MAX,
                ),
                feedback = null,
            )
        }
    }

    fun onSaveContribution() {
        when (val parsed = buildContributionFromState(_state.value)) {
            ParsedContributionForm.InvalidDate -> _state.update {
                it.copy(feedback = GoalsFeedback.InvalidDate)
            }
            is ParsedContributionForm.Failure -> _state.update {
                it.copy(feedback = GoalsFeedback.Error(parsed.error))
            }
            is ParsedContributionForm.Valid -> viewModelScope.launch {
                when (val result = recordGoalContributionUseCase(parsed.contribution)) {
                    is DomainResult.Failure -> _state.update {
                        it.copy(feedback = GoalsFeedback.Error(result.error))
                    }
                    is DomainResult.Success -> _state.update { current ->
                        current.resetContributionForm().copy(feedback = GoalsFeedback.ContributionRecorded)
                    }
                }
            }
        }
    }

    fun onSaveGoalReminder(
        goal: SavingsGoal,
        enabled: Boolean,
        dayRaw: String,
        hourRaw: String,
        minuteRaw: String,
    ) {
        val day = dayRaw.trim().toIntOrNull()
        val hour = hourRaw.trim().toIntOrNull()
        val minute = minuteRaw.trim().toIntOrNull()
        val updated = goal.copy(
            reminderEnabled = enabled,
            reminderDayOfMonth = if (enabled) day else goal.reminderDayOfMonth,
            reminderHour = if (enabled) hour else goal.reminderHour,
            reminderMinute = if (enabled) minute else goal.reminderMinute,
        )
        viewModelScope.launch {
            when (val result = saveSavingsGoalUseCase(updated)) {
                is DomainResult.Failure -> _state.update {
                    it.copy(feedback = GoalsFeedback.Error(result.error))
                }
                is DomainResult.Success -> _state.update {
                    it.copy(feedback = GoalsFeedback.ReminderSaved)
                }
            }
        }
    }

    fun onConsumeFeedback() {
        _state.update { it.copy(feedback = null) }
    }

    fun onDismissError() {
        _state.update { it.copy(feedback = null) }
    }

    private fun GoalsUiState.resetGoalForm(): GoalsUiState = copy(
        editingGoalId = null,
        kind = GoalKind.GOAL,
        name = "",
        purpose = "",
        targetAmount = "",
        currency = CurrencyCode.MXN,
        targetDateText = "",
    )

    private fun GoalsUiState.resetContributionForm(): GoalsUiState = copy(
        contributingGoalId = null,
        contributionAmount = "",
        contributionCurrency = preferences.preferredCurrency,
        contributionAccountId = null,
        contributionDateText = todayIsoDate(),
        contributionNote = "",
    )
}
