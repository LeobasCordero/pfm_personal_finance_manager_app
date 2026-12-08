@file:Suppress("TooManyFunctions")

package app.pfm.finance.presentation.transactions

import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionFilter
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.model.TransactionType
import java.math.BigDecimal
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

internal const val DATE_INPUT_MAX_LENGTH = 10

internal sealed interface ParsedTransactionEntry {
    data class Valid(val transaction: Transaction) : ParsedTransactionEntry
    data object InvalidDate : ParsedTransactionEntry
    data class Failure(val error: DomainError) : ParsedTransactionEntry
}

internal sealed interface ParsedTemplateEntry {
    data class Valid(val template: TransactionTemplate) : ParsedTemplateEntry
    data class Failure(val error: DomainError) : ParsedTemplateEntry
}

internal fun todayIsoDate(): String =
    Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()

internal fun categoriesForType(
    categories: List<Category>,
    type: TransactionType,
): List<Category> = when (type) {
    TransactionType.EXPENSE -> categories.filter { it.type == CategoryType.EXPENSE }
    TransactionType.INCOME -> categories.filter { it.type == CategoryType.INCOME }
    TransactionType.TRANSFER,
    TransactionType.SAVINGS,
    -> categories
        .filter { it.type == CategoryType.EXPENSE }
        .ifEmpty { categories }
}

internal fun defaultCategoryIdForType(
    categories: List<Category>,
    type: TransactionType,
): Long? {
    val matching = categoriesForType(categories, type)
    if (type == TransactionType.EXPENSE) {
        val otherExpense = matching.firstOrNull {
            it.name.equals(DEFAULT_EXPENSE_CATEGORY_NAME, ignoreCase = true)
        }
        if (otherExpense != null) return otherExpense.id
    }
    return matching.firstOrNull()?.id
}

private const val DEFAULT_EXPENSE_CATEGORY_NAME = "Otros gastos"

internal fun applyActiveAccounts(
    current: TransactionEntryUiState,
    accounts: List<Account>,
): TransactionEntryUiState {
    val resolvedSourceId = current.selectedAccountId
        ?.takeIf { id -> accounts.any { it.id == id } }
        ?: accounts.firstOrNull()?.id
    val resolvedTargetId = resolveTargetAccountId(
        accounts = accounts,
        type = current.type,
        sourceId = resolvedSourceId,
        currentTargetId = current.targetAccountId,
    )
    val resolvedCurrency = if (current.selectedAccountId == null && resolvedSourceId != null) {
        accounts.firstOrNull { it.id == resolvedSourceId }?.currency ?: CurrencyCode.MXN
    } else {
        current.selectedCurrency
    }
    val alignedAmount = CaptureValidator.alignAmountToCurrency(current.amount, resolvedCurrency)
    val resolvedFilterAccountId = current.filterAccountId
        ?.takeIf { id -> accounts.any { it.id == id } }
    return current.copy(
        accounts = accounts,
        selectedAccountId = resolvedSourceId,
        targetAccountId = resolvedTargetId,
        selectedCurrency = resolvedCurrency,
        amount = alignedAmount,
        filterAccountId = resolvedFilterAccountId,
    )
}

internal fun applyActiveCategories(
    current: TransactionEntryUiState,
    categories: List<Category>,
): TransactionEntryUiState {
    val matching = categoriesForType(categories, current.type)
    val resolvedCategoryId = current.selectedCategoryId
        ?.takeIf { id -> matching.any { it.id == id } }
        ?: defaultCategoryIdForType(categories, current.type)
    val resolvedFilterCategoryId = current.filterCategoryId
        ?.takeIf { id -> categories.any { it.id == id } }
    return current.copy(
        categories = categories,
        selectedCategoryId = resolvedCategoryId,
        filterCategoryId = resolvedFilterCategoryId,
    )
}

internal fun applyTypeChange(
    current: TransactionEntryUiState,
    type: TransactionType,
): TransactionEntryUiState {
    val matchingCategories = categoriesForType(current.categories, type)
    val resolvedCategoryId = current.selectedCategoryId
        ?.takeIf { id -> matchingCategories.any { it.id == id } }
        ?: defaultCategoryIdForType(current.categories, type)
    val resolvedTargetId = resolveTargetAccountId(
        accounts = current.accounts,
        type = type,
        sourceId = current.selectedAccountId,
        currentTargetId = current.targetAccountId,
    )
    return current.copy(
        type = type,
        selectedCategoryId = resolvedCategoryId,
        targetAccountId = resolvedTargetId,
        selectedGoalId = if (type == TransactionType.SAVINGS) current.selectedGoalId else null,
        error = null,
        invalidDate = false,
        savedFeedback = false,
    )
}

internal fun applySourceAccountSelection(
    current: TransactionEntryUiState,
    accountId: Long,
): TransactionEntryUiState {
    val selected = current.accounts.firstOrNull { it.id == accountId } ?: return current
    val resolvedTargetId = resolveTargetAccountId(
        accounts = current.accounts,
        type = current.type,
        sourceId = accountId,
        currentTargetId = current.targetAccountId,
    )
    return current.copy(
        selectedAccountId = accountId,
        targetAccountId = resolvedTargetId,
        selectedCurrency = selected.currency,
        amount = CaptureValidator.alignAmountToCurrency(current.amount, selected.currency),
        error = null,
        invalidDate = false,
        savedFeedback = false,
    )
}

internal fun applyFilterAction(
    current: TransactionEntryUiState,
    action: TransactionFilterAction,
): TransactionEntryUiState = when (action) {
    is TransactionFilterAction.Type -> current.copy(filterType = action.type)
    is TransactionFilterAction.Account -> current.copy(filterAccountId = action.accountId)
    is TransactionFilterAction.Category -> current.copy(filterCategoryId = action.categoryId)
    is TransactionFilterAction.Concept -> current.copy(
        filterConceptQuery = CaptureValidator.sanitizeBoundedText(
            action.query,
            CaptureLimits.CONCEPT_MAX,
        ),
    )
}

internal fun toDomainFilter(state: TransactionEntryUiState): TransactionFilter =
    TransactionFilter(
        type = state.filterType,
        accountId = state.filterAccountId,
        categoryId = state.filterCategoryId,
        conceptQuery = state.filterConceptQuery.trim().ifBlank { null },
    )

internal fun buildTransactionFromState(state: TransactionEntryUiState): ParsedTransactionEntry {
    val parsedDate = runCatching { LocalDate.parse(state.dateText.trim()) }.getOrNull()
    val amountIssue = CaptureValidator.validatePositiveAmount(state.amount, state.currency)
    val accountId = state.selectedAccountId
    val categoryId = state.selectedCategoryId
    return when {
        parsedDate == null -> ParsedTransactionEntry.InvalidDate
        amountIssue != null -> ParsedTransactionEntry.Failure(
            DomainError.CaptureValidation(DomainField.AMOUNT, amountIssue),
        )
        accountId == null -> ParsedTransactionEntry.Failure(DomainError.AccountNotFound)
        categoryId == null -> ParsedTransactionEntry.Failure(DomainError.CategoryNotFound)
        else -> ParsedTransactionEntry.Valid(
            Transaction(
                date = parsedDate,
                accountId = accountId,
                targetAccountId = if (state.type.requiresTargetAccount()) {
                    state.targetAccountId
                } else {
                    null
                },
                categoryId = categoryId,
                concept = state.concept.trim(),
                amount = BigDecimal(state.amount),
                type = state.type,
                kind = state.selectedKind,
                goalId = if (state.type == TransactionType.SAVINGS) state.selectedGoalId else null,
            ),
        )
    }
}

internal fun TransactionType.requiresTargetAccount(): Boolean =
    this == TransactionType.TRANSFER || this == TransactionType.SAVINGS

internal fun resolveTargetAccountId(
    accounts: List<Account>,
    type: TransactionType,
    sourceId: Long?,
    currentTargetId: Long?,
): Long? {
    if (!type.requiresTargetAccount()) {
        return null
    }
    val validCurrent = currentTargetId?.takeIf { id ->
        id != sourceId && accounts.any { it.id == id }
    }
    return validCurrent ?: accounts.firstOrNull { it.id != sourceId }?.id
}
