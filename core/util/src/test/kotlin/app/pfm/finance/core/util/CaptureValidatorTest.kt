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

    @Test
    fun boundedIntegerRejectsOutOfRangeHoursMinutesAndDays() {
        assertEquals("0", CaptureValidator.sanitizeBoundedInteger("0", 0, 23, 2, allowLeadingZero = true))
        assertEquals("09", CaptureValidator.sanitizeBoundedInteger("09", 0, 23, 2, allowLeadingZero = true))
        assertEquals("23", CaptureValidator.sanitizeBoundedInteger("23", 0, 23, 2, allowLeadingZero = true))
        assertNull(CaptureValidator.sanitizeBoundedInteger("24", 0, 23, 2, allowLeadingZero = true))
        assertNull(CaptureValidator.sanitizeBoundedInteger("60", 0, 23, 2, allowLeadingZero = true))
        assertEquals("59", CaptureValidator.sanitizeBoundedInteger("59", 0, 59, 2, allowLeadingZero = true))
        assertNull(CaptureValidator.sanitizeBoundedInteger("60", 0, 59, 2, allowLeadingZero = true))
        assertNull(CaptureValidator.sanitizeBoundedInteger("0", 1, 31, 2))
        assertEquals("31", CaptureValidator.sanitizeBoundedInteger("31", 1, 31, 2))
        assertNull(CaptureValidator.sanitizeBoundedInteger("32", 1, 31, 2))
    }

    @Test
    fun hkdAndSgdSupportTwoDecimals() {
        assertEquals("125.50", CaptureValidator.sanitizeAmountInput("125.50", CurrencyCode.HKD))
        assertNull(CaptureValidator.sanitizeAmountInput("125.505", CurrencyCode.HKD))
        assertEquals("88.25", CaptureValidator.sanitizeAmountInput("88.25", CurrencyCode.SGD))
        assertNull(CaptureValidator.sanitizeAmountInput("88.255", CurrencyCode.SGD))
    }
}
