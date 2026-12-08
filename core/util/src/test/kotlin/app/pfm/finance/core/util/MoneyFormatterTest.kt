package app.pfm.finance.core.util

import java.math.BigDecimal
import kotlin.test.assertEquals
import org.testng.annotations.Test

class MoneyFormatterTest {
    @Test
    fun formatAmountAlwaysIncludesThousandsSeparatorsAndTwoDecimals() {
        assertEquals("0.00", MoneyFormatter.formatAmount(BigDecimal.ZERO))
        assertEquals("0.00", MoneyFormatter.formatAmount(BigDecimal("-0.001")))
        assertEquals("1,250.00", MoneyFormatter.formatAmount(BigDecimal("1250")))
        assertEquals("1,250.50", MoneyFormatter.formatAmount(BigDecimal("1250.5")))
        assertEquals("1,234,567.89", MoneyFormatter.formatAmount(BigDecimal("1234567.89")))
        assertEquals("10.01", MoneyFormatter.formatAmount(BigDecimal("10.005")))
        assertEquals("-250.50", MoneyFormatter.formatAmount(BigDecimal("-250.5")))
    }

    @Test
    fun formatInputGroupedGroupsIntegerPartAndPreservesTypedDecimals() {
        assertEquals("", MoneyFormatter.formatInputGrouped(""))
        assertEquals("0", MoneyFormatter.formatInputGrouped("0"))
        assertEquals("123", MoneyFormatter.formatInputGrouped("123"))
        assertEquals("1,234", MoneyFormatter.formatInputGrouped("1234"))
        assertEquals("12,345", MoneyFormatter.formatInputGrouped("12345"))
        assertEquals("123,456", MoneyFormatter.formatInputGrouped("123456"))
        assertEquals("1,234,567", MoneyFormatter.formatInputGrouped("1234567"))
        assertEquals("1,234.", MoneyFormatter.formatInputGrouped("1234."))
        assertEquals("1,234.5", MoneyFormatter.formatInputGrouped("1234.5"))
        assertEquals("1,234.50", MoneyFormatter.formatInputGrouped("1234.50"))
        assertEquals(".5", MoneyFormatter.formatInputGrouped(".5"))
        assertEquals(".", MoneyFormatter.formatInputGrouped("."))
        assertEquals("1,234.50", MoneyFormatter.formatInputGrouped("1,234.50"))
    }
}
