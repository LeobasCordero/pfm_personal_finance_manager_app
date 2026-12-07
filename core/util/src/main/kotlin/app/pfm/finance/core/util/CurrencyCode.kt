package app.pfm.finance.core.util

enum class CurrencyCode(val minorUnitScale: Int) {
    MXN(minorUnitScale = 2),
    USD(minorUnitScale = 2),
    CAD(minorUnitScale = 2),
    JPY(minorUnitScale = 0),
    HKD(minorUnitScale = 2),
    SGD(minorUnitScale = 2),
}
