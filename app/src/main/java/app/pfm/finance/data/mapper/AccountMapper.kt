package app.pfm.finance.data.mapper

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.core.util.MoneyConverter
import app.pfm.finance.data.local.entity.AccountEntity
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import java.math.BigDecimal

fun Account.toEntity(): AccountEntity = AccountEntity(
    id = id,
    name = name,
    alias = alias,
    type = type.name,
    currency = currency.name,
    lastFourDigits = lastFourDigits,
    initialBalanceMinor = MoneyConverter.toMinorUnits(initialBalance, currency),
    currentBalanceMinor = MoneyConverter.toMinorUnits(currentBalance, currency),
    initialDebtMinor = MoneyConverter.toMinorUnits(initialDebt, currency),
    currentDebtMinor = MoneyConverter.toMinorUnits(currentDebt, currency),
    minimumMonthlyPaymentMinor = minimumMonthlyPayment?.let { payment ->
        MoneyConverter.toMinorUnits(payment, currency)
    },
    noInterestPaymentMinor = noInterestPayment?.let { payment ->
        MoneyConverter.toMinorUnits(payment, currency)
    },
    cutoffDay = cutoffDay,
    paymentDueDay = paymentDueDay,
    annualInterestRate = annualInterestRate?.toPlainString(),
    isActive = isActive,
)

fun AccountEntity.toDomain(): Account {
    val currencyCode = CurrencyCode.valueOf(currency)
    return Account(
        id = id,
        name = name,
        alias = alias,
        type = AccountType.valueOf(type),
        currency = currencyCode,
        lastFourDigits = lastFourDigits,
        initialBalance = MoneyConverter.fromMinorUnits(initialBalanceMinor, currencyCode),
        currentBalance = MoneyConverter.fromMinorUnits(currentBalanceMinor, currencyCode),
        initialDebt = MoneyConverter.fromMinorUnits(initialDebtMinor, currencyCode),
        currentDebt = MoneyConverter.fromMinorUnits(currentDebtMinor, currencyCode),
        minimumMonthlyPayment = minimumMonthlyPaymentMinor?.let { minor ->
            MoneyConverter.fromMinorUnits(minor, currencyCode)
        },
        noInterestPayment = noInterestPaymentMinor?.let { minor ->
            MoneyConverter.fromMinorUnits(minor, currencyCode)
        },
        cutoffDay = cutoffDay,
        paymentDueDay = paymentDueDay,
        annualInterestRate = annualInterestRate?.let { raw -> BigDecimal(raw) },
        isActive = isActive,
    )
}
