package app.pfm.finance.domain.model

import app.pfm.finance.core.util.CaptureIssue

sealed interface DomainError {
    data object EmptyName : DomainError
    data object EmptyAlias : DomainError
    data object EmptyIcon : DomainError
    data class CaptureValidation(val field: DomainField, val issue: CaptureIssue) : DomainError
    data object LastFourNotAllowed : DomainError
    data class NegativeAmount(val field: DomainField) : DomainError
    data object NonPositiveAmount : DomainError
    data class InvalidCurrencyScale(val field: DomainField) : DomainError
    data class InvalidDayOfMonth(val field: DomainField) : DomainError
    data object AccountNotFound : DomainError
    data object AccountInactive : DomainError
    data object SameTransferAccount : DomainError
    data object MissingTargetAccount : DomainError
    data object CategoryNotFound : DomainError
    data object CategoryInactive : DomainError
    data object GoalNotFound : DomainError
    data object GoalInactive : DomainError
    data object InvalidRate : DomainError
    data object InvalidMonth : DomainError
    data object InvalidDateRange : DomainError
    data object InvalidAmountRange : DomainError
}
