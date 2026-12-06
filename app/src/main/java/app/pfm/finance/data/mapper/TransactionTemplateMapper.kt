package app.pfm.finance.data.mapper

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.core.util.MoneyConverter
import app.pfm.finance.data.local.entity.TransactionTemplateEntity
import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.model.TransactionType

fun TransactionTemplate.toEntity(currency: CurrencyCode): TransactionTemplateEntity = TransactionTemplateEntity(
    id = id,
    name = name,
    type = type.name,
    kind = kind.name,
    frequency = frequency.name,
    accountId = accountId,
    targetAccountId = targetAccountId,
    categoryId = categoryId,
    concept = concept,
    amountMinor = MoneyConverter.toMinorUnits(amount, currency),
    dayOfMonth = dayOfMonth,
    isActive = isActive,
)

fun TransactionTemplateEntity.toDomain(currency: CurrencyCode): TransactionTemplate {
    val parsedKind = runCatching { TransactionKind.valueOf(kind) }
        .getOrDefault(TransactionKind.STANDARD)
    val parsedFrequency = runCatching { TemplateFrequency.valueOf(frequency) }
        .getOrDefault(TemplateFrequency.ONE_TIME)
    return TransactionTemplate(
        id = id,
        name = name,
        type = TransactionType.valueOf(type),
        kind = parsedKind,
        frequency = parsedFrequency,
        accountId = accountId,
        targetAccountId = targetAccountId,
        categoryId = categoryId,
        concept = concept,
        amount = MoneyConverter.fromMinorUnits(amountMinor, currency),
        dayOfMonth = dayOfMonth,
        isActive = isActive,
    )
}
