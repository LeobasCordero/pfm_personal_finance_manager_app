package app.pfm.finance.data.mapper

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.core.util.MoneyConverter
import app.pfm.finance.data.local.entity.TransactionEntity
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.TransferLeg
import kotlinx.datetime.LocalDate

fun Transaction.toEntity(currency: CurrencyCode): TransactionEntity = TransactionEntity(
    id = id,
    dateEpochDay = date.toEpochDays().toLong(),
    accountId = accountId,
    targetAccountId = targetAccountId,
    categoryId = categoryId,
    concept = concept,
    amountMinor = MoneyConverter.toMinorUnits(amount, currency),
    currency = currency.name,
    type = type.name,
    kind = kind.name,
    transferLeg = transferLeg?.name,
    transferGroupId = transferGroupId,
    goalId = goalId,
)

fun TransactionEntity.toDomain(): Transaction {
    val currencyCode = CurrencyCode.valueOf(currency)
    val parsedKind = TransactionKind.fromPersisted(kind)
    val parsedLeg = transferLeg?.let { raw -> runCatching { TransferLeg.valueOf(raw) }.getOrNull() }
    return Transaction(
        id = id,
        date = LocalDate.fromEpochDays(dateEpochDay.toInt()),
        accountId = accountId,
        targetAccountId = targetAccountId,
        categoryId = categoryId,
        concept = concept,
        amount = MoneyConverter.fromMinorUnits(amountMinor, currencyCode),
        type = TransactionType.valueOf(type),
        kind = parsedKind,
        transferLeg = parsedLeg,
        transferGroupId = transferGroupId,
        goalId = goalId,
    )
}
