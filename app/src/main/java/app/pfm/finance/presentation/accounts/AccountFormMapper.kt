@file:Suppress("TooManyFunctions")

package app.pfm.finance.presentation.accounts

import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import java.math.BigDecimal

private data class ParsedLiabilityDetails(
    val minimumMonthlyPayment: BigDecimal? = null,
    val noInterestPayment: BigDecimal? = null,
    val cutoffDay: Int? = null,
    val paymentDueDay: Int? = null,
    val annualInterestRate: BigDecimal? = null,
)

private data class ResolvedBalances(
    val initialBalance: BigDecimal,
    val currentBalance: BigDecimal,
    val initialDebt: BigDecimal,
    val currentDebt: BigDecimal,
)

internal fun applyLiabilityField(
    current: AccountsUiState,
    field: LiabilityField,
    proposed: String,
): AccountsUiState = when (field) {
    LiabilityField.MINIMUM_PAYMENT -> updateLiabilityAmount(current, proposed) { copy(minimumMonthlyPayment = it) }
    LiabilityField.NO_INTEREST_PAYMENT -> updateLiabilityAmount(current, proposed) { copy(noInterestPayment = it) }
    LiabilityField.CUTOFF_DAY -> updateLiabilityDay(current, proposed) { copy(cutoffDay = it) }
    LiabilityField.PAYMENT_DUE_DAY -> updateLiabilityDay(current, proposed) { copy(paymentDueDay = it) }
    LiabilityField.ANNUAL_INTEREST_RATE ->
        CaptureValidator.sanitizeAmountInput(proposed, CurrencyCode.MXN)?.let { sanitized ->
            current.copy(annualInterestRate = sanitized, error = null, feedback = null)
        } ?: current
}

private fun updateLiabilityAmount(
    current: AccountsUiState,
    proposed: String,
    apply: AccountsUiState.(String) -> AccountsUiState,
): AccountsUiState = CaptureValidator.sanitizeAmountInput(proposed, current.currency)
    ?.let { sanitized -> current.apply(sanitized).copy(error = null, feedback = null) }
    ?: current

private fun updateLiabilityDay(
    current: AccountsUiState,
    proposed: String,
    apply: AccountsUiState.(String) -> AccountsUiState,
): AccountsUiState = CaptureValidator.sanitizeBoundedInteger(
    proposed = proposed,
    min = CaptureLimits.DAY_OF_MONTH_MIN,
    max = CaptureLimits.DAY_OF_MONTH_MAX,
    maxDigits = CaptureLimits.DAY_MAX_DIGITS,
)?.let { sanitized -> current.apply(sanitized).copy(error = null, feedback = null) }
    ?: current

internal fun stateForEditing(current: AccountsUiState, account: Account?): AccountsUiState =
    if (account == null) {
        AccountsUiState(accounts = current.accounts)
    } else {
        val isLiability = account.type.isLiability
        val initial = if (isLiability) account.initialDebt else account.initialBalance
        AccountsUiState(
            accounts = current.accounts,
            editingAccountId = account.id,
            name = account.name,
            alias = account.alias,
            type = account.type,
            currency = account.currency,
            initialAmount = initial.stripTrailingZeros().toPlainString(),
            lastFour = if (account.type.supportsLastFour) account.lastFourDigits else "",
            minimumMonthlyPayment = if (isLiability) {
                account.minimumMonthlyPayment?.stripTrailingZeros()?.toPlainString().orEmpty()
            } else {
                ""
            },
            noInterestPayment = if (isLiability) {
                account.noInterestPayment?.stripTrailingZeros()?.toPlainString().orEmpty()
            } else {
                ""
            },
            cutoffDay = if (isLiability) account.cutoffDay?.toString().orEmpty() else "",
            paymentDueDay = if (isLiability) account.paymentDueDay?.toString().orEmpty() else "",
            annualInterestRate = if (isLiability) {
                account.annualInterestRate?.stripTrailingZeros()?.toPlainString().orEmpty()
            } else {
                ""
            },
        )
    }

internal fun buildAccountFromState(state: AccountsUiState): DomainResult<Account> {
    val initialField = if (state.type.isLiability) {
        DomainField.INITIAL_DEBT
    } else {
        DomainField.INITIAL_BALANCE
    }
    val initialAmount = parseNonNegativeOrZero(state.initialAmount)
    return if (initialAmount == null) {
        DomainResult.Failure(DomainError.CaptureValidation(initialField, CaptureIssue.NotANumber))
    } else {
        val liabilityResult = if (state.type.isLiability) {
            parseLiabilityDetails(state)
        } else {
            DomainResult.Success(ParsedLiabilityDetails())
        }
        when (liabilityResult) {
            is DomainResult.Failure -> liabilityResult
            is DomainResult.Success -> DomainResult.Success(
                assembleAccount(state, initialAmount, liabilityResult.value),
            )
        }
    }
}

private fun assembleAccount(
    state: AccountsUiState,
    initialAmount: BigDecimal,
    liabilityDetails: ParsedLiabilityDetails,
): Account {
    val existing = state.editingAccountId?.let { id ->
        state.accounts.firstOrNull { it.id == id }
    }
    val balances = resolveBalances(state.type.isLiability, existing, initialAmount)
    return Account(
        id = state.editingAccountId ?: 0L,
        name = state.name.trim(),
        alias = state.alias.trim(),
        type = state.type,
        currency = state.currency,
        lastFourDigits = if (state.type.supportsLastFour) state.lastFour else "",
        initialBalance = balances.initialBalance,
        currentBalance = balances.currentBalance,
        initialDebt = balances.initialDebt,
        currentDebt = balances.currentDebt,
        minimumMonthlyPayment = liabilityDetails.minimumMonthlyPayment,
        noInterestPayment = liabilityDetails.noInterestPayment,
        cutoffDay = liabilityDetails.cutoffDay,
        paymentDueDay = liabilityDetails.paymentDueDay,
        annualInterestRate = liabilityDetails.annualInterestRate,
        isActive = true,
    )
}

private fun resolveBalances(
    isLiability: Boolean,
    existing: Account?,
    initialAmount: BigDecimal,
): ResolvedBalances = if (isLiability) {
    val keepCurrent = existing != null &&
        existing.type.isLiability &&
        existing.initialDebt.compareTo(initialAmount) == 0
    ResolvedBalances(
        initialBalance = BigDecimal.ZERO,
        currentBalance = BigDecimal.ZERO,
        initialDebt = initialAmount,
        currentDebt = if (keepCurrent) existing.currentDebt else initialAmount,
    )
} else {
    val keepCurrent = existing != null &&
        !existing.type.isLiability &&
        existing.initialBalance.compareTo(initialAmount) == 0
    ResolvedBalances(
        initialBalance = initialAmount,
        currentBalance = if (keepCurrent) existing.currentBalance else initialAmount,
        initialDebt = BigDecimal.ZERO,
        currentDebt = BigDecimal.ZERO,
    )
}

private fun parseLiabilityDetails(state: AccountsUiState): DomainResult<ParsedLiabilityDetails> {
    val minPay = parseOptionalDecimal(state.minimumMonthlyPayment, DomainField.MINIMUM_MONTHLY_PAYMENT)
    val noIntPay = parseOptionalDecimal(state.noInterestPayment, DomainField.MINIMUM_MONTHLY_PAYMENT)
    val cutoff = parseOptionalDay(state.cutoffDay, DomainField.CUTOFF_DAY)
    val due = parseOptionalDay(state.paymentDueDay, DomainField.PAYMENT_DUE_DAY)
    val rate = parseOptionalDecimal(state.annualInterestRate, DomainField.ANNUAL_INTEREST_RATE)
    val firstFailure = listOf(minPay, noIntPay, cutoff, due, rate)
        .filterIsInstance<DomainResult.Failure>()
        .firstOrNull()
    return firstFailure ?: DomainResult.Success(
        ParsedLiabilityDetails(
            minimumMonthlyPayment = (minPay as DomainResult.Success).value,
            noInterestPayment = (noIntPay as DomainResult.Success).value,
            cutoffDay = (cutoff as DomainResult.Success).value,
            paymentDueDay = (due as DomainResult.Success).value,
            annualInterestRate = (rate as DomainResult.Success).value,
        ),
    )
}

private fun parseNonNegativeOrZero(raw: String): BigDecimal? =
    if (raw.isBlank()) BigDecimal.ZERO else parseDecimalOrNull(raw)

private fun parseOptionalDecimal(raw: String, field: DomainField): DomainResult<BigDecimal?> =
    if (raw.isBlank()) {
        DomainResult.Success(null)
    } else {
        val parsed = parseDecimalOrNull(raw)
        if (parsed != null) {
            DomainResult.Success(parsed)
        } else {
            DomainResult.Failure(DomainError.CaptureValidation(field, CaptureIssue.NotANumber))
        }
    }

private fun parseOptionalDay(raw: String, field: DomainField): DomainResult<Int?> =
    if (raw.isBlank()) {
        DomainResult.Success(null)
    } else {
        val parsed = raw.toIntOrNull()
        if (parsed != null) {
            DomainResult.Success(parsed)
        } else {
            DomainResult.Failure(DomainError.InvalidDayOfMonth(field))
        }
    }

private fun parseDecimalOrNull(raw: String): BigDecimal? =
    if (raw.isBlank() || raw.endsWith('.')) {
        null
    } else {
        try {
            BigDecimal(raw)
        } catch (_: NumberFormatException) {
            null
        }
    }
