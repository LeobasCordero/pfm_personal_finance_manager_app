package app.pfm.finance.core.util

import java.math.BigDecimal

object CaptureValidator {
    fun sanitizeAmountInput(proposed: String, currency: CurrencyCode): String? {
        val normalized = proposed.replace(',', '.')
        val accepted = proposed.isEmpty() || amountShapeAccepted(proposed, normalized, currency)
        return if (accepted) normalized else null
    }

    fun alignAmountToCurrency(amount: String, currency: CurrencyCode): String {
        val direct = sanitizeAmountInput(amount, currency)
        val integerOnly = sanitizeAmountInput(amount.substringBefore('.'), currency)
        return direct ?: integerOnly.orEmpty()
    }

    fun validatePositiveAmount(raw: String, currency: CurrencyCode): CaptureIssue? {
        val amount = parseAmount(raw)
        return when {
            amount == null -> CaptureIssue.NotANumber
            amount.signum() < 0 -> CaptureIssue.Negative
            amount.signum() == 0 -> CaptureIssue.NotPositive
            amount.scale() > currency.minorUnitScale -> CaptureIssue.TooManyDecimals
            integerDigits(amount) > CaptureLimits.AMOUNT_MAX_INTEGER_DIGITS -> CaptureIssue.TooManyDigits
            else -> null
        }
    }

    fun sanitizeBoundedText(proposed: String, maxLength: Int): String {
        require(maxLength >= 0) { CoreMessages.TEXT_LIMIT }
        return if (proposed.length <= maxLength) proposed else proposed.take(maxLength)
    }

    fun validateBoundedText(raw: String, maxLength: Int): CaptureIssue? {
        return if (raw.length > maxLength) CaptureIssue.TextTooLong else null
    }

    fun sanitizeIntegerInput(proposed: String, maxDigits: Int): String? {
        val accepted = proposed.isEmpty() || integerShapeAccepted(proposed, maxDigits)
        return if (accepted) proposed else null
    }

    fun sanitizeBoundedInteger(
        proposed: String,
        min: Int,
        max: Int,
        maxDigits: Int,
        allowLeadingZero: Boolean = false,
    ): String? {
        if (proposed.isEmpty()) {
            return proposed
        }
        val digitsOnly = proposed.all { it.isDigit() }
        val lengthOk = proposed.length <= maxDigits
        val leadingZeroOk = allowLeadingZero || proposed.length == 1 || !proposed.startsWith('0')
        val numericValue = if (digitsOnly && lengthOk && leadingZeroOk) {
            proposed.toIntOrNull()
        } else {
            null
        }
        return if (numericValue != null && numericValue in min..max) proposed else null
    }

    fun validateIntegerRange(raw: String, min: Int, max: Int): CaptureIssue? {
        val value = raw.toIntOrNull()
        return when {
            value == null -> CaptureIssue.NotAnInteger
            value !in min..max -> CaptureIssue.OutOfRange
            else -> null
        }
    }

    fun sanitizeLastFour(proposed: String): String? {
        val accepted = proposed.isEmpty() ||
            (proposed.length <= CaptureLimits.LAST_DIGITS_LENGTH && proposed.all { it.isDigit() })
        return if (accepted) proposed else null
    }

    fun validateLastFour(raw: String): CaptureIssue? {
        val complete = raw.isEmpty() ||
            (raw.length == CaptureLimits.LAST_DIGITS_LENGTH && raw.all { it.isDigit() })
        return if (complete) null else CaptureIssue.LastDigits
    }
}

private fun amountShapeAccepted(
    proposed: String,
    normalized: String,
    currency: CurrencyCode,
): Boolean {
    val separator = normalized.indexOf('.')
    val integerPart = if (separator < 0) normalized else normalized.substring(0, separator)
    val fraction = if (separator < 0) null else normalized.substring(separator + 1)
    val charactersOk = charactersAccepted(proposed, normalized)
    val scaleOk = currency.minorUnitScale > 0 || separator < 0
    val integerOk = integerPart.isNotEmpty() &&
        integerPart.length <= CaptureLimits.AMOUNT_MAX_INTEGER_DIGITS &&
        (integerPart.length == 1 || !integerPart.startsWith('0'))
    val fractionOk = fraction == null || fraction.length <= currency.minorUnitScale
    return charactersOk && scaleOk && integerOk && fractionOk
}

private fun charactersAccepted(proposed: String, normalized: String): Boolean {
    val noSign = proposed.none { it == '-' || it == '+' }
    val digitsAndDot = normalized.none { it != '.' && !it.isDigit() }
    val singleSeparator = normalized.count { it == '.' } <= 1
    return noSign && digitsAndDot && singleSeparator
}

private fun integerShapeAccepted(proposed: String, maxDigits: Int): Boolean {
    val digitsOnly = proposed.none { it == '-' || it == '+' || !it.isDigit() }
    val lengthOk = proposed.length <= maxDigits
    val leadingZeroOk = proposed.length == 1 || !proposed.startsWith('0')
    return digitsOnly && lengthOk && leadingZeroOk
}

private fun parseAmount(raw: String): BigDecimal? {
    if (raw.isBlank() || raw.endsWith('.')) {
        return null
    }
    return try {
        BigDecimal(raw)
    } catch (_: NumberFormatException) {
        null
    }
}

private fun integerDigits(amount: BigDecimal): Int = amount.precision() - amount.scale()
