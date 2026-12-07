package app.pfm.finance.domain.model

import app.pfm.finance.core.util.CurrencyCode
import java.math.BigDecimal

data class Account(
    val id: Long = 0L,
    val name: String,
    val alias: String,
    val type: AccountType,
    val currency: CurrencyCode,
    val lastFourDigits: String = "",
    val initialBalance: BigDecimal = BigDecimal.ZERO,
    val currentBalance: BigDecimal = BigDecimal.ZERO,
    val initialDebt: BigDecimal = BigDecimal.ZERO,
    val currentDebt: BigDecimal = BigDecimal.ZERO,
    val minimumMonthlyPayment: BigDecimal? = null,
    val noInterestPayment: BigDecimal? = null,
    val cutoffDay: Int? = null,
    val paymentDueDay: Int? = null,
    val annualInterestRate: BigDecimal? = null,
    val isActive: Boolean = true,
)
