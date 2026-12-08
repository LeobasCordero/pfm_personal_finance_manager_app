package app.pfm.finance.data.backup

import kotlinx.serialization.Serializable

@Serializable
internal data class BackupSnapshotDto(
    val schemaVersion: Int,
    val generatedAtEpochMillis: Long,
    val accounts: List<AccountBackupDto>,
    val categories: List<CategoryBackupDto>,
    val transactions: List<TransactionBackupDto>,
    val savingsGoals: List<SavingsGoalBackupDto>,
    val goalContributions: List<GoalContributionBackupDto>,
    val transactionTemplates: List<TransactionTemplateBackupDto>,
    val preferences: AppPreferencesBackupDto,
)

@Serializable
internal data class AccountBackupDto(
    val id: Long,
    val name: String,
    val alias: String,
    val type: String,
    val currency: String,
    val lastFourDigits: String,
    val initialBalance: String,
    val currentBalance: String,
    val initialDebt: String,
    val currentDebt: String,
    val minimumMonthlyPayment: String? = null,
    val noInterestPayment: String? = null,
    val cutoffDay: Int? = null,
    val paymentDueDay: Int? = null,
    val annualInterestRate: String? = null,
    val isActive: Boolean,
)

@Serializable
internal data class CategoryBackupDto(
    val id: Long,
    val name: String,
    val iconName: String,
    val type: String,
    val isActive: Boolean,
)

@Serializable
internal data class TransactionBackupDto(
    val id: Long,
    val date: String,
    val accountId: Long,
    val targetAccountId: Long? = null,
    val categoryId: Long,
    val concept: String,
    val amount: String,
    val type: String,
    val kind: String,
    val transferLeg: String? = null,
    val transferGroupId: String? = null,
    val goalId: Long? = null,
)

@Serializable
internal data class SavingsGoalBackupDto(
    val id: Long,
    val name: String,
    val purpose: String,
    val targetAmount: String,
    val currency: String,
    val targetDate: String? = null,
    val isActive: Boolean,
    val createdAt: String,
    val reminderEnabled: Boolean = false,
    val reminderDayOfMonth: Int? = null,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val kind: String = "GOAL",
)

@Serializable
internal data class GoalContributionBackupDto(
    val id: Long,
    val goalId: Long,
    val date: String,
    val amount: String,
    val note: String,
    val currency: String = "MXN",
    val convertedAmountMinorUnits: Long? = null,
    val accountId: Long? = null,
    val transactionId: Long? = null,
)

@Serializable
internal data class TransactionTemplateBackupDto(
    val id: Long,
    val name: String,
    val type: String,
    val kind: String,
    val frequency: String,
    val accountId: Long,
    val targetAccountId: Long? = null,
    val categoryId: Long,
    val concept: String,
    val amount: String,
    val dayOfMonth: Int? = null,
    val isActive: Boolean,
)

@Serializable
internal data class AppPreferencesBackupDto(
    val themeMode: String,
    val monthlyIncome: String,
    val usdToMxnRate: String,
    val usdPerMxn: String? = null,
    val jpyPerMxn: String? = null,
    val cadPerMxn: String? = null,
    val hkdPerMxn: String? = null,
    val sgdPerMxn: String? = null,
    val exchangeRateDate: String? = null,
    val secondaryRatesLastAttemptDate: String? = null,
    val lastExchangeRateUpdate: String? = null,
    val lastReconciledYear: Int? = null,
    val lastReconciledMonth: Int? = null,
    val remindersEnabled: Boolean,
    val paymentReminderLeadDays: Int,
    val reminderHour: Int,
    val reminderMinute: Int,
    val backupScheduleEnabled: Boolean,
    val backupHour: Int,
    val backupMinute: Int,
    val lockOnResumeEnabled: Boolean,
    val preferredCurrency: String = "MXN",
)
