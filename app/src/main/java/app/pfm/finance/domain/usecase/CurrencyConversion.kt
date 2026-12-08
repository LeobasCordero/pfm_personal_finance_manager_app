package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.AppPreferences
import java.math.BigDecimal
import java.math.RoundingMode

private val MXN_SCALE: Int = CurrencyCode.MXN.minorUnitScale
private const val RATE_DIVISION_SCALE = 8

fun CurrencyCode.mxnPerUnit(preferences: AppPreferences): BigDecimal? = when (this) {
    CurrencyCode.MXN -> BigDecimal.ONE
    CurrencyCode.USD -> preferences.usdToMxnRate.takeIf { it > BigDecimal.ZERO }
    CurrencyCode.CAD -> preferences.cadPerMxn.invertRateOrNull()
    CurrencyCode.JPY -> preferences.jpyPerMxn.invertRateOrNull()
    CurrencyCode.HKD -> preferences.hkdPerMxn.invertRateOrNull()
    CurrencyCode.SGD -> preferences.sgdPerMxn.invertRateOrNull()
}

fun convertToMxn(
    amount: BigDecimal,
    currency: CurrencyCode,
    preferences: AppPreferences,
): BigDecimal {
    if (currency == CurrencyCode.MXN) {
        return amount.setScale(MXN_SCALE, RoundingMode.HALF_UP)
    }
    val mxnPerUnit = currency.mxnPerUnit(preferences)
    return if (mxnPerUnit != null) {
        amount.multiply(mxnPerUnit).setScale(MXN_SCALE, RoundingMode.HALF_UP)
    } else {
        amount.setScale(MXN_SCALE, RoundingMode.HALF_UP)
    }
}

fun convertFromMxn(
    amountMxn: BigDecimal,
    currency: CurrencyCode,
    preferences: AppPreferences,
): BigDecimal {
    if (currency == CurrencyCode.MXN) {
        return amountMxn.setScale(currency.minorUnitScale, RoundingMode.HALF_UP)
    }
    val mxnPerUnit = currency.mxnPerUnit(preferences)
    return if (mxnPerUnit != null && mxnPerUnit > BigDecimal.ZERO) {
        amountMxn.divide(mxnPerUnit, currency.minorUnitScale, RoundingMode.HALF_UP)
    } else {
        amountMxn.setScale(currency.minorUnitScale, RoundingMode.HALF_UP)
    }
}

fun convertCurrency(
    amount: BigDecimal,
    from: CurrencyCode,
    to: CurrencyCode,
    preferences: AppPreferences,
): BigDecimal {
    if (from == to) {
        return amount.setScale(to.minorUnitScale, RoundingMode.HALF_UP)
    }
    val amountMxn = convertToMxn(amount, from, preferences)
    return convertFromMxn(amountMxn, to, preferences)
}

private fun BigDecimal?.invertRateOrNull(): BigDecimal? =
    this?.takeIf { it > BigDecimal.ZERO }
        ?.let { rate -> BigDecimal.ONE.divide(rate, RATE_DIVISION_SCALE, RoundingMode.HALF_UP) }
