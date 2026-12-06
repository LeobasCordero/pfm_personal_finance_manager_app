package app.pfm.finance.presentation.transactions

import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.model.TransactionType
import java.math.BigDecimal
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

internal fun applyKindChange(
    current: TransactionEntryUiState,
    kind: TransactionKind,
): TransactionEntryUiState {
    if (kind == TransactionKind.STANDARD) {
        return current.copy(
            selectedKind = kind,
            error = null,
            invalidDate = false,
            savedFeedback = false,
        )
    }
    val incomeCategories = categoriesForType(current.categories, TransactionType.INCOME)
    val resolvedCategoryId = current.selectedCategoryId
        ?.takeIf { id -> incomeCategories.any { it.id == id } }
        ?: incomeCategories.firstOrNull()?.id
    return current.copy(
        type = TransactionType.INCOME,
        selectedKind = kind,
        selectedCategoryId = resolvedCategoryId,
        targetAccountId = null,
        error = null,
        invalidDate = false,
        savedFeedback = false,
    )
}

internal fun applyPrefillFromTemplate(
    current: TransactionEntryUiState,
    template: TransactionTemplate,
): TransactionEntryUiState {
    val resolvedAccountId = template.accountId
        .takeIf { id -> current.accounts.any { it.id == id } }
        ?: current.selectedAccountId
    val resolvedTargetId = resolveTargetAccountId(
        accounts = current.accounts,
        type = template.type,
        sourceId = resolvedAccountId,
        currentTargetId = template.targetAccountId,
    )
    val matchingCategories = categoriesForType(current.categories, template.type)
    val resolvedCategoryId = template.categoryId
        .takeIf { id -> matchingCategories.any { it.id == id } }
        ?: matchingCategories.firstOrNull()?.id
    val currency = current.accounts.firstOrNull { it.id == resolvedAccountId }?.currency
        ?: CurrencyCode.MXN
    val resolvedKind = if (template.type == TransactionType.INCOME) {
        template.kind
    } else {
        TransactionKind.STANDARD
    }
    return current.copy(
        type = template.type,
        selectedKind = resolvedKind,
        selectedAccountId = resolvedAccountId,
        targetAccountId = resolvedTargetId,
        selectedCategoryId = resolvedCategoryId,
        concept = CaptureValidator.sanitizeBoundedText(template.concept, CaptureLimits.CONCEPT_MAX),
        amount = CaptureValidator.alignAmountToCurrency(template.amount.toPlainString(), currency),
        error = null,
        invalidDate = false,
        savedFeedback = false,
        templateFeedback = null,
    )
}

internal fun buildTemplateFromState(state: TransactionEntryUiState): ParsedTemplateEntry {
    val trimmedName = state.templateName.trim()
    val amountIssue = CaptureValidator.validatePositiveAmount(state.amount, state.currency)
    val accountId = state.selectedAccountId
    val categoryId = state.selectedCategoryId
    val parsedDay = parseTemplateDayOfMonth(state)
    return when {
        trimmedName.isEmpty() -> ParsedTemplateEntry.Failure(DomainError.EmptyName)
        amountIssue != null -> ParsedTemplateEntry.Failure(
            DomainError.CaptureValidation(DomainField.AMOUNT, amountIssue),
        )
        accountId == null -> ParsedTemplateEntry.Failure(DomainError.AccountNotFound)
        categoryId == null -> ParsedTemplateEntry.Failure(DomainError.CategoryNotFound)
        parsedDay == INVALID_DAY_SENTINEL -> ParsedTemplateEntry.Failure(
            DomainError.InvalidDayOfMonth(DomainField.TEMPLATE_DAY_OF_MONTH),
        )
        else -> ParsedTemplateEntry.Valid(
            TransactionTemplate(
                name = trimmedName,
                type = state.type,
                kind = state.selectedKind,
                frequency = state.templateFrequency,
                accountId = accountId,
                targetAccountId = if (state.type == TransactionType.TRANSFER) {
                    state.targetAccountId
                } else {
                    null
                },
                categoryId = categoryId,
                concept = state.concept.trim(),
                amount = BigDecimal(state.amount),
                dayOfMonth = parsedDay,
            ),
        )
    }
}

internal fun resolveApplyDate(dateText: String): LocalDate =
    runCatching { LocalDate.parse(dateText.trim()) }
        .getOrElse { Clock.System.todayIn(TimeZone.currentSystemDefault()) }

private const val INVALID_DAY_SENTINEL = -1

private fun parseTemplateDayOfMonth(state: TransactionEntryUiState): Int? {
    if (state.templateFrequency != TemplateFrequency.RECURRING || state.templateDayOfMonth.isBlank()) {
        return null
    }
    val value = state.templateDayOfMonth.trim().toIntOrNull()
    return if (value != null && value in CaptureLimits.DAY_OF_MONTH_MIN..CaptureLimits.DAY_OF_MONTH_MAX) {
        value
    } else {
        INVALID_DAY_SENTINEL
    }
}
