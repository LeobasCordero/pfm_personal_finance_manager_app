package app.pfm.finance.core.util

import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.testng.annotations.Test

class MoneyConverterTest {
    @Test
    fun mxnUsesTwoMinorUnits() {
        val minor = MoneyConverter.toMinorUnits(BigDecimal("10.50"), CurrencyCode.MXN)
        assertEquals(1050L, minor)
        assertEquals(BigDecimal("10.50"), MoneyConverter.fromMinorUnits(minor, CurrencyCode.MXN))
    }

    @Test
    fun yenUsesZeroMinorUnits() {
        assertEquals(100L, MoneyConverter.toMinorUnits(BigDecimal("100"), CurrencyCode.JPY))
    }

    @Test
    fun yenRejectsDecimals() {
        val error = assertFailsWith<IllegalArgumentException> {
            MoneyConverter.toMinorUnits(BigDecimal("100.5"), CurrencyCode.JPY)
        }
        assertEquals(CoreMessages.TOO_MANY_DECIMALS, error.message)
    }

    @Test
    fun negativeAmountIsRejected() {
        val error = assertFailsWith<IllegalArgumentException> {
            MoneyConverter.toMinorUnits(BigDecimal("-1"), CurrencyCode.MXN)
        }
        assertEquals(CoreMessages.NEGATIVE_REJECTED, error.message)
    }

    @Test
    fun foreignAmountConvertsToMxnMinorUnits() {
        val minor = MoneyConverter.toMxnMinorUnits(
            amount = BigDecimal("100"),
            currency = CurrencyCode.JPY,
            mxnPerUnit = BigDecimal("0.125"),
        )
        assertEquals(1250L, minor)
    }

    @Test
    fun mxnIgnoresTheRate() {
        val minor = MoneyConverter.toMxnMinorUnits(
            amount = BigDecimal("10.00"),
            currency = CurrencyCode.MXN,
            mxnPerUnit = BigDecimal("99"),
        )
        assertEquals(1000L, minor)
    }
}
