package app.pfm.finance.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.pfm.finance.R
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField

@Composable
fun domainErrorText(error: DomainError): String = when (error) {
    is DomainError.CaptureValidation -> CaptureIssueText(error.issue)
    else -> stringResource(domainErrorResId(error))
}

private fun domainErrorResId(error: DomainError): Int =
    fieldValidationErrorResId(error)
        ?: relationErrorResId(error)
        ?: rangeErrorResId(error)

private fun fieldValidationErrorResId(error: DomainError): Int? = when (error) {
    DomainError.EmptyName -> R.string.error_empty_name
    DomainError.EmptyAlias -> R.string.error_empty_alias
    DomainError.EmptyIcon -> R.string.error_empty_icon
    DomainError.LastFourNotAllowed -> R.string.error_last_four_not_allowed
    is DomainError.NegativeAmount -> R.string.error_negative
    DomainError.NonPositiveAmount -> R.string.error_not_positive
    is DomainError.InvalidCurrencyScale -> R.string.error_too_many_decimals
    is DomainError.InvalidDayOfMonth -> invalidDayOrScheduleResId(error.field)
    else -> null
}

private fun invalidDayOrScheduleResId(field: DomainField): Int = when (field) {
    DomainField.REMINDER_LEAD_DAYS -> R.string.error_invalid_lead_days
    DomainField.REMINDER_TIME, DomainField.BACKUP_TIME -> R.string.error_invalid_time
    DomainField.TEMPLATE_DAY_OF_MONTH -> R.string.error_invalid_day_of_month
    else -> R.string.error_invalid_day_of_month
}

private fun relationErrorResId(error: DomainError): Int? = when (error) {
    DomainError.AccountNotFound -> R.string.error_account_not_found
    DomainError.AccountInactive -> R.string.error_account_inactive
    DomainError.SameTransferAccount -> R.string.error_same_transfer_account
    DomainError.MissingTargetAccount -> R.string.error_missing_target_account
    DomainError.CategoryNotFound -> R.string.error_category_not_found
    DomainError.CategoryInactive -> R.string.error_category_inactive
    DomainError.GoalNotFound -> R.string.error_goal_not_found
    DomainError.GoalInactive -> R.string.error_goal_inactive
    else -> null
}

private fun rangeErrorResId(error: DomainError): Int = when (error) {
    DomainError.InvalidRate -> R.string.error_invalid_rate
    DomainError.InvalidMonth -> R.string.error_invalid_month
    DomainError.InvalidDateRange -> R.string.error_invalid_date_range
    DomainError.InvalidAmountRange -> R.string.error_invalid_amount_range
    else -> R.string.error_out_of_range
}
