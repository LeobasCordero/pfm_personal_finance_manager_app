package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.repository.AccountRepository
import javax.inject.Inject

class SaveAccountUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
) {
    suspend operator fun invoke(account: Account): DomainResult<Long> {
        val error = validateIdentity(account)
            ?: validateAmounts(account)
            ?: validateDates(account)
        return if (error != null) {
            DomainResult.Failure(error)
        } else {
            DomainResult.Success(accountRepository.save(account))
        }
    }

    private fun validateIdentity(account: Account): DomainError? {
        val nameIssue = CaptureValidator.validateBoundedText(account.name, CaptureLimits.NAME_MAX)
        val aliasIssue = CaptureValidator.validateBoundedText(account.alias, CaptureLimits.ALIAS_MAX)
        val lastFourIssue = CaptureValidator.validateLastFour(account.lastFourDigits)
        return when {
            account.name.isBlank() -> DomainError.EmptyName
            nameIssue != null -> DomainError.CaptureValidation(DomainField.NAME, nameIssue)
            account.alias.isBlank() -> DomainError.EmptyAlias
            aliasIssue != null -> DomainError.CaptureValidation(DomainField.ALIAS, aliasIssue)
            account.lastFourDigits.isNotEmpty() && !account.type.supportsLastFour ->
                DomainError.LastFourNotAllowed
            lastFourIssue != null ->
                DomainError.CaptureValidation(DomainField.LAST_FOUR_DIGITS, lastFourIssue)
            else -> null
        }
    }

    private fun validateAmounts(account: Account): DomainError? {
        val rate = account.annualInterestRate
        return validateNonNegativeMoney(
            account.initialBalance,
            account.currency,
            DomainField.INITIAL_BALANCE,
        ) ?: validateNonNegativeMoney(
            account.currentBalance,
            account.currency,
            DomainField.CURRENT_BALANCE,
        ) ?: validateNonNegativeMoney(
            account.initialDebt,
            account.currency,
            DomainField.INITIAL_DEBT,
        ) ?: validateNonNegativeMoney(
            account.currentDebt,
            account.currency,
            DomainField.CURRENT_DEBT,
        ) ?: account.minimumMonthlyPayment?.let { payment ->
            validateNonNegativeMoney(payment, account.currency, DomainField.MINIMUM_MONTHLY_PAYMENT)
        } ?: account.noInterestPayment?.let { payment ->
            validateNonNegativeMoney(payment, account.currency, DomainField.MINIMUM_MONTHLY_PAYMENT)
        } ?: if (rate != null && rate.signum() < 0) {
            DomainError.NegativeAmount(DomainField.ANNUAL_INTEREST_RATE)
        } else {
            null
        }
    }

    private fun validateDates(account: Account): DomainError? =
        validateDayOfMonth(account.cutoffDay, DomainField.CUTOFF_DAY)
            ?: validateDayOfMonth(account.paymentDueDay, DomainField.PAYMENT_DUE_DAY)
}
