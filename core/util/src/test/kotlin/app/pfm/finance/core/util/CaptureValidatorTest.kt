package app.pfm.finance.core.util

import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.testng.annotations.Test

class CaptureValidatorTest {
    @Test
    fun amountRejectsAMinusSign() {
        assertNull(CaptureValidator.sanitizeAmountInput("12-", CurrencyCode.MXN))
        assertNull(CaptureValidator.sanitizeAmountInput("-12.00", CurrencyCode.USD))
    }

    @Test
    fun amountRejectsExtraDecimalsAndDigits() {
        assertNull(CaptureValidator.sanitizeAmountInput("10.555", CurrencyCode.CAD))
        assertNull(CaptureValidator.sanitizeAmountInput("1234567890123", CurrencyCode.MXN))
    }

    @Test
    fun yenRejectsADecimalSeparator() {
        assertNull(CaptureValidator.sanitizeAmountInput("100.", CurrencyCode.JPY))
        assertEquals("100", CaptureValidator.alignAmountToCurrency("100.50", CurrencyCode.JPY))
    }

    @Test
    fun positiveAmountRejectsZero() {
        assertEquals(
            CaptureIssue.NotPositive,
            CaptureValidator.validatePositiveAmount("0.00", CurrencyCode.MXN),
        )
        assertNull(CaptureValidator.validatePositiveAmount("0.01", CurrencyCode.MXN))
    }

    @Test
    fun textCutsAtItsMaximum() {
        val longName = "a".repeat(CaptureLimits.ALIAS_MAX + 8)
        assertEquals(
            CaptureLimits.ALIAS_MAX,
            CaptureValidator.sanitizeBoundedText(longName, CaptureLimits.ALIAS_MAX).length,
        )
    }

    @Test
    fun integerRangeRejectsMinusAndValuesOutsideTheRange() {
        assertNull(CaptureValidator.sanitizeIntegerInput("-1", CaptureLimits.DAY_MAX_DIGITS))
        assertEquals(
            CaptureIssue.OutOfRange,
            CaptureValidator.validateIntegerRange(
                "29",
                CaptureLimits.REMINDER_LEAD_DAYS_MIN,
                CaptureLimits.REMINDER_LEAD_DAYS_MAX,
            ),
        )
        assertNull(
            CaptureValidator.validateIntegerRange(
                "0",
                CaptureLimits.REMINDER_LEAD_DAYS_MIN,
                CaptureLimits.REMINDER_LEAD_DAYS_MAX,
            ),
        )
    }

    @Test
    fun lastFourAcceptsExactlyFourDigits() {
        assertNull(CaptureValidator.sanitizeLastFour("12345"))
        assertNull(CaptureValidator.sanitizeLastFour("12a4"))
        assertEquals("1234", CaptureValidator.sanitizeLastFour("1234"))
        assertEquals(CaptureIssue.LastDigits, CaptureValidator.validateLastFour("123"))
        assertNull(CaptureValidator.validateLastFour("1234"))
        assertNull(CaptureValidator.validateLastFour(""))
    }
}
