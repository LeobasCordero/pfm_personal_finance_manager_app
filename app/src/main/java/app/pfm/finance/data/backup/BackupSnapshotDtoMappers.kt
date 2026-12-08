package app.pfm.finance.data.backup

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.BackupSnapshot
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.TransferLeg
import java.math.BigDecimal
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

internal fun BackupSnapshot.toDto(): BackupSnapshotDto {
    val goalCurrencies = savingsGoals.associate { it.id to it.currency }
    return BackupSnapshotDto(
        schemaVersion = schemaVersion,
        generatedAtEpochMillis = generatedAt.toEpochMilliseconds(),
        accounts = accounts.map { it.toDto() },
        categories = categories.map { it.toDto() },
        transactions = transactions.map { it.toDto() },
        savingsGoals = savingsGoals.map { it.toDto() },
        goalContributions = goalContributions.map {
            it.toDto(goalCurrencies[it.goalId] ?: CurrencyCode.MXN)
        },
        transactionTemplates = transactionTemplates.map { it.toDto() },
        preferences = preferences.toDto(),
    )
}

internal fun BackupSnapshotDto.toDomain(): BackupSnapshot {
    val domainGoals = savingsGoals.map { it.toDomain() }
    val goalCurrencies = domainGoals.associate { it.id to it.currency }
    return BackupSnapshot(
        schemaVersion = schemaVersion,
        generatedAt = Instant.fromEpochMilliseconds(generatedAtEpochMillis),
        accounts = accounts.map { it.toDomain() },
        categories = categories.map { it.toDomain() },
        transactions = transactions.map { it.toDomain() },
        savingsGoals = domainGoals,
        goalContributions = goalContributions.map {
            it.toDomain(goalCurrencies[it.goalId] ?: CurrencyCode.MXN)
        },
        transactionTemplates = transactionTemplates.map { it.toDomain() },
        preferences = preferences.toDomain(),
    )
}

internal fun Account.toDto(): AccountBackupDto = AccountBackupDto(
    id = id,
    name = name,
    alias = alias,
    type = type.name,
    currency = currency.name,
    lastFourDigits = lastFourDigits,
    initialBalance = initialBalance.toPlainString(),
    currentBalance = currentBalance.toPlainString(),
    initialDebt = initialDebt.toPlainString(),
    currentDebt = currentDebt.toPlainString(),
    minimumMonthlyPayment = minimumMonthlyPayment?.toPlainString(),
    noInterestPayment = noInterestPayment?.toPlainString(),
    cutoffDay = cutoffDay,
    paymentDueDay = paymentDueDay,
    annualInterestRate = annualInterestRate?.toPlainString(),
    isActive = isActive,
)

internal fun AccountBackupDto.toDomain(): Account = Account(
    id = id,
    name = name,
    alias = alias,
    type = AccountType.valueOf(type),
    currency = CurrencyCode.valueOf(currency),
    lastFourDigits = lastFourDigits,
    initialBalance = BigDecimal(initialBalance),
    currentBalance = BigDecimal(currentBalance),
    initialDebt = BigDecimal(initialDebt),
    currentDebt = BigDecimal(currentDebt),
    minimumMonthlyPayment = minimumMonthlyPayment?.let { BigDecimal(it) },
    noInterestPayment = noInterestPayment?.let { BigDecimal(it) },
    cutoffDay = cutoffDay,
    paymentDueDay = paymentDueDay,
    annualInterestRate = annualInterestRate?.let { BigDecimal(it) },
    isActive = isActive,
)

internal fun Category.toDto(): CategoryBackupDto = CategoryBackupDto(
    id = id,
    name = name,
    iconName = iconName,
    type = type.name,
    isActive = isActive,
)

internal fun CategoryBackupDto.toDomain(): Category = Category(
    id = id,
    name = name,
    iconName = iconName,
    type = CategoryType.valueOf(type),
    isActive = isActive,
)

internal fun Transaction.toDto(): TransactionBackupDto = TransactionBackupDto(
    id = id,
    date = date.toString(),
    accountId = accountId,
    targetAccountId = targetAccountId,
    categoryId = categoryId,
    concept = concept,
    amount = amount.toPlainString(),
    type = type.name,
    kind = kind.name,
    transferLeg = transferLeg?.name,
    transferGroupId = transferGroupId,
    goalId = goalId,
)

internal fun TransactionBackupDto.toDomain(): Transaction = Transaction(
    id = id,
    date = LocalDate.parse(date),
    accountId = accountId,
    targetAccountId = targetAccountId,
    categoryId = categoryId,
    concept = concept,
    amount = BigDecimal(amount),
    type = TransactionType.valueOf(type),
    kind = TransactionKind.fromPersisted(kind),
    transferLeg = transferLeg?.let { raw -> runCatching { TransferLeg.valueOf(raw) }.getOrNull() },
    transferGroupId = transferGroupId,
    goalId = goalId,
)
