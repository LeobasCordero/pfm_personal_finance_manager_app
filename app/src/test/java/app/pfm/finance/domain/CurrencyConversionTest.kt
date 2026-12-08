package app.pfm.finance.domain

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.usecase.convertCurrency
import java.math.BigDecimal
import kotlin.test.assertEquals
import org.testng.annotations.Test

class CurrencyConversionTest {
    private val samplePreferences = AppPreferences(
        usdToMxnRate = BigDecimal("20.00"),
        cadPerMxn = BigDecimal("0.08"),
        jpyPerMxn = BigDecimal("8.00"),
    )

    @Test
    fun sameCurrencyOnlyScalesToMinorUnits() {
        assertEquals(
            BigDecimal("123.46"),
            convertCurrency(BigDecimal("123.456"), CurrencyCode.MXN, CurrencyCode.MXN, samplePreferences),
        )
        assertEquals(
            BigDecimal("1500"),
            convertCurrency(BigDecimal("1500.4"), CurrencyCode.JPY, CurrencyCode.JPY, samplePreferences),
        )
    }

    @Test
    fun convertsUsdToMxnAndMxnToUsd() {
        assertEquals(
            BigDecimal("2000.00"),
            convertCurrency(BigDecimal("100.00"), CurrencyCode.USD, CurrencyCode.MXN, samplePreferences),
        )
        assertEquals(
            BigDecimal("50.00"),
            convertCurrency(BigDecimal("1000.00"), CurrencyCode.MXN, CurrencyCode.USD, samplePreferences),
        )
    }

    @Test
    fun convertsCrossCurrencyViaMxnPivot() {
        // 100 USD -> 2000 MXN -> 2000 / (1/8) = 16000 JPY
        assertEquals(
            BigDecimal("16000"),
            convertCurrency(BigDecimal("100.00"), CurrencyCode.USD, CurrencyCode.JPY, samplePreferences),
        )
        // 100 USD -> 2000 MXN -> 2000 / (1/0.08) = 160.00 CAD
        assertEquals(
            BigDecimal("160.00"),
            convertCurrency(BigDecimal("100.00"), CurrencyCode.USD, CurrencyCode.CAD, samplePreferences),
        )
    }
}
