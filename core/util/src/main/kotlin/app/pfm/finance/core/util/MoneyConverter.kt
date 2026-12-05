package app.pfm.finance.core.util

import java.math.BigDecimal
import java.math.RoundingMode

object MoneyConverter {
    fun toMinorUnits(amount: BigDecimal, currency: CurrencyCode): Long {
        require(amount.signum() >= 0) { CoreMessages.NEGATIVE_REJECTED }
        val scaled = try {
            amount.setScale(currency.minorUnitScale, RoundingMode.UNNECESSARY)
        } catch (error: ArithmeticException) {
            throw IllegalArgumentException(CoreMessages.TOO_MANY_DECIMALS, error)
        }
        return scaled.movePointRight(currency.minorUnitScale).longValueExact()
    }

    fun fromMinorUnits(minorUnits: Long, currency: CurrencyCode): BigDecimal {
        require(minorUnits >= 0L) { CoreMessages.NEGATIVE_REJECTED }
        return BigDecimal.valueOf(minorUnits, currency.minorUnitScale)
    }

    fun toMxnMinorUnits(
        amount: BigDecimal,
        currency: CurrencyCode,
        mxnPerUnit: BigDecimal,
    ): Long {
        if (currency == CurrencyCode.MXN) {
            return toMinorUnits(amount, CurrencyCode.MXN)
        }
        require(mxnPerUnit.signum() > 0) { CoreMessages.RATE_NOT_POSITIVE }
        val mxn = amount.multiply(mxnPerUnit).setScale(
            CurrencyCode.MXN.minorUnitScale,
            RoundingMode.HALF_UP,
        )
        return toMinorUnits(mxn, CurrencyCode.MXN)
    }
}
