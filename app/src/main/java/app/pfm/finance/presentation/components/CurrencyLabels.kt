package app.pfm.finance.presentation.components

import androidx.annotation.StringRes
import app.pfm.finance.R
import app.pfm.finance.core.util.CurrencyCode

@StringRes
fun CurrencyCode.currencyLabelRes(): Int = when (this) {
    CurrencyCode.MXN -> R.string.currency_mxn
    CurrencyCode.USD -> R.string.currency_usd
    CurrencyCode.JPY -> R.string.currency_jpy
    CurrencyCode.CAD -> R.string.currency_cad
    CurrencyCode.HKD -> R.string.currency_hkd
    CurrencyCode.SGD -> R.string.currency_sgd
}
