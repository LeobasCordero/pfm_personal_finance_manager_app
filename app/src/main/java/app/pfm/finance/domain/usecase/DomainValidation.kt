package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.core.util.MoneyConverter
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import java.math.BigDecimal

internal fun validateNonNegativeMoney(
    amount: BigDecimal,
    currency: CurrencyCode,
    field: DomainField,
): DomainError? = when {
    amount.signum() < 0 -> DomainError.NegativeAmount(field)
    !hasValidCurrencyScale(amount, currency) -> DomainError.InvalidCurrencyScale(field)
    else -> null
}

internal fun validatePositiveMoney(
    amount: BigDecimal,
    currency: CurrencyCode,
    field: DomainField,
): DomainError? = when {
    amount.signum() < 0 -> DomainError.NegativeAmount(field)
    amount.signum() == 0 -> DomainError.NonPositiveAmount
    !hasValidCurrencyScale(amount, currency) -> DomainError.InvalidCurrencyScale(field)
    else -> null
}

internal fun validateDayOfMonth(day: Int?, field: DomainField): DomainError? = when {
    day == null -> null
    day !in CaptureLimits.DAY_OF_MONTH_MIN..CaptureLimits.DAY_OF_MONTH_MAX ->
        DomainError.InvalidDayOfMonth(field)
    else -> null
}

internal fun BigDecimal.coerceAtLeastZero(): BigDecimal =
    if (signum() < 0) BigDecimal.ZERO else this

private fun hasValidCurrencyScale(amount: BigDecimal, currency: CurrencyCode): Boolean = try {
    MoneyConverter.toMinorUnits(amount, currency)
    true
} catch (_: IllegalArgumentException) {
    false
} catch (_: ArithmeticException) {
    false
}
