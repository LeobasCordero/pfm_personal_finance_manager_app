package app.pfm.finance.presentation.transactions

import androidx.compose.runtime.Immutable
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.usecase.convertToMxn
import java.math.BigDecimal

sealed interface TransactionFilterAction {
    data class Type(val type: TransactionType?) : TransactionFilterAction
    data class Account(val accountId: Long?) : TransactionFilterAction
    data class Category(val categoryId: Long?) : TransactionFilterAction
    data class Concept(val query: String) : TransactionFilterAction
}

sealed interface TemplateFeedback {
    data object Saved : TemplateFeedback
    data object Applied : TemplateFeedback
    data object Deactivated : TemplateFeedback
    data class Error(val error: DomainError) : TemplateFeedback
}

@Immutable
data class TemplateActions(
    val onNameChange: (String) -> Unit,
    val onFrequencyChange: (TemplateFrequency) -> Unit,
    val onDayOfMonthChange: (String) -> Unit,
    val onSaveAsTemplate: () -> Unit,
    val onPrefill: (TransactionTemplate) -> Unit,
    val onApply: (TransactionTemplate) -> Unit,
    val onDeactivate: (Long) -> Unit,
)

@Immutable
data class TransactionEntryActions(
    val onTypeChange: (TransactionType) -> Unit,
    val onKindChange: (TransactionKind) -> Unit,
    val onCurrencyChange: (CurrencyCode) -> Unit = {},
    val onAccountSelect: (Long) -> Unit,
    val onTargetAccountSelect: (Long) -> Unit,
    val onCategorySelect: (Long) -> Unit,
    val onGoalSelect: (Long?) -> Unit = {},
    val onDateChange: (String) -> Unit,
    val onAmountChange: (String) -> Unit,
    val onConceptChange: (String) -> Unit,
    val onSaveTransaction: () -> Unit,
    val onResetForm: () -> Unit = {},
    val onOpenTemplates: () -> Unit = {},
    val onConsumeFeedback: () -> Unit = {},
    val onDismissError: () -> Unit = {},
    val onScanReceipt: () -> Unit = {},
    val onFilterAction: (TransactionFilterAction) -> Unit,
    val onClearFilters: () -> Unit,
    val templates: TemplateActions,
)

@Immutable
data class TransactionEntryUiState(
    val accounts: List<Account> = emptyList(),
    val allAccounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val templates: List<TransactionTemplate> = emptyList(),
    val activeGoals: List<SavingsGoal> = emptyList(),
    val preferences: AppPreferences = AppPreferences(),
    val type: TransactionType = TransactionType.EXPENSE,
    val selectedKind: TransactionKind = TransactionKind.PURCHASE,
    val selectedCurrency: CurrencyCode = CurrencyCode.MXN,
    val selectedAccountId: Long? = null,
    val targetAccountId: Long? = null,
    val selectedCategoryId: Long? = null,
    val selectedGoalId: Long? = null,
    val dateText: String = todayIsoDate(),
    val amount: String = "",
    val concept: String = "",
    val error: DomainError? = null,
    val invalidDate: Boolean = false,
    val savedFeedback: Boolean = false,
    val templateName: String = "",
    val templateFrequency: TemplateFrequency = TemplateFrequency.FREQUENT,
    val templateDayOfMonth: String = "",
    val templateFeedback: TemplateFeedback? = null,
    val filterType: TransactionType? = null,
    val filterAccountId: Long? = null,
    val filterCategoryId: Long? = null,
    val filterConceptQuery: String = "",
) {
    val selectedAccount: Account?
        get() = accounts.firstOrNull { it.id == selectedAccountId }

    val currency: CurrencyCode
        get() = selectedCurrency

    val amountInMxnPreview: BigDecimal?
        get() {
            if (selectedCurrency == CurrencyCode.MXN || amount.isBlank() || amount.endsWith('.')) {
                return null
            }
            val parsed = runCatching { BigDecimal(amount) }.getOrNull() ?: return null
            if (parsed <= BigDecimal.ZERO) return null
            return convertToMxn(parsed, selectedCurrency, preferences)
        }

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
