package app.pfm.finance.presentation.goals

import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.GoalKind
import app.pfm.finance.domain.model.SavingsGoal
import java.math.BigDecimal
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

internal const val GOAL_DATE_INPUT_MAX_LENGTH = 10

internal fun todayIsoDate(): String =
    Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()

internal sealed interface ParsedGoalForm {
    data object InvalidDate : ParsedGoalForm
    data class Failure(val error: DomainError) : ParsedGoalForm
    data class Valid(val goal: SavingsGoal) : ParsedGoalForm
}

internal sealed interface ParsedContributionForm {
    data object InvalidDate : ParsedContributionForm
    data class Failure(val error: DomainError) : ParsedContributionForm
    data class Valid(val contribution: GoalContribution) : ParsedContributionForm
}

internal fun buildGoalFromState(state: GoalsUiState): ParsedGoalForm {
    val isSavings = state.kind == GoalKind.SAVINGS
    val targetDate = if (isSavings) null else parseOptionalDate(state.targetDateText)
    val amountError = if (isSavings) {
        validateOptionalNonNegativeAmountError(
            raw = state.targetAmount,
            currency = state.currency,
            field = DomainField.GOAL_TARGET_AMOUNT,
        )
    } else {
        validatePositiveAmountError(
            raw = state.targetAmount,
            currency = state.currency,
            field = DomainField.GOAL_TARGET_AMOUNT,
        )
    }
    return when {
        !isSavings && state.targetDateText.isNotBlank() && targetDate == null -> ParsedGoalForm.InvalidDate
        amountError != null -> ParsedGoalForm.Failure(amountError)
        else -> {
            val existing = state.goals.firstOrNull { it.goal.id == state.editingGoalId }?.goal
            val trimmedAmount = state.targetAmount.trim()
            val targetAmount = if (isSavings && trimmedAmount.isEmpty()) {
                BigDecimal.ZERO
            } else {
                BigDecimal(trimmedAmount)
            }
            ParsedGoalForm.Valid(
                SavingsGoal(
                    id = state.editingGoalId ?: 0L,
                    name = state.name,
                    purpose = state.purpose,
                    targetAmount = targetAmount,
                    currency = state.currency,
                    targetDate = targetDate,
                    isActive = true,
                    createdAt = existing?.createdAt ?: Clock.System.now(),
                    reminderEnabled = existing?.reminderEnabled ?: false,
                    reminderDayOfMonth = existing?.reminderDayOfMonth,
                    reminderHour = existing?.reminderHour,
                    reminderMinute = existing?.reminderMinute,
                    kind = state.kind,
                ),
            )
        }
    }
}

internal fun buildContributionFromState(state: GoalsUiState): ParsedContributionForm {
    val goalId = state.contributingGoalId
    val date = parseRequiredDate(state.contributionDateText)
    val amountError = validatePositiveAmountError(
        raw = state.contributionAmount,
        currency = state.contributionCurrency,
        field = DomainField.CONTRIBUTION_AMOUNT,
    )
    return when {
        goalId == null -> ParsedContributionForm.Failure(DomainError.GoalNotFound)
        date == null -> ParsedContributionForm.InvalidDate
        amountError != null -> ParsedContributionForm.Failure(amountError)
        else -> ParsedContributionForm.Valid(
            GoalContribution(
                goalId = goalId,
                date = date,
                amount = BigDecimal(state.contributionAmount.trim()),
                note = state.contributionNote,
                currency = state.contributionCurrency,
                accountId = state.contributionAccountId,
            ),
        )
    }
}

internal fun parsePositiveAmountOrNull(raw: String): BigDecimal? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.endsWith('.')) {
        return null
    }
    return try {
        BigDecimal(trimmed).takeIf { it > BigDecimal.ZERO }
    } catch (_: NumberFormatException) {
        null
    }
}

private fun parseOptionalDate(raw: String): LocalDate? {
    val trimmed = raw.trim()
    return if (trimmed.isEmpty()) null else parseRequiredDate(trimmed)
}

private fun parseRequiredDate(raw: String): LocalDate? = try {
    LocalDate.parse(raw.trim())
} catch (_: IllegalArgumentException) {
    null
}

private fun validateOptionalNonNegativeAmountError(
    raw: String,
    currency: CurrencyCode,
    field: DomainField,
): DomainError? {
    val trimmed = raw.trim()
    val issue = if (trimmed.isEmpty()) null else CaptureValidator.validatePositiveAmount(trimmed, currency)
    return if (issue == null || issue == CaptureIssue.NotPositive) {
        null
    } else {
        mapCaptureIssueToError(issue, field)
    }
}

private fun validatePositiveAmountError(
    raw: String,
    currency: CurrencyCode,
    field: DomainField,
): DomainError? {
    val issue = CaptureValidator.validatePositiveAmount(raw.trim(), currency) ?: return null
    return mapCaptureIssueToError(issue, field)
}

private fun mapCaptureIssueToError(issue: CaptureIssue, field: DomainField): DomainError = when (issue) {
    CaptureIssue.Negative -> DomainError.NegativeAmount(field)
    CaptureIssue.NotPositive -> DomainError.NonPositiveAmount
    CaptureIssue.TooManyDecimals -> DomainError.InvalidCurrencyScale(field)
    else -> DomainError.CaptureValidation(field, issue)
}
