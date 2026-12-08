package app.pfm.finance.domain.model

import app.pfm.finance.core.util.CurrencyCode
import java.math.BigDecimal
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

data class AppPreferences(
    val themeMode: AppThemeMode = AppThemeMode.PAPER,
    val monthlyIncome: BigDecimal = BigDecimal.ZERO,
    val usdToMxnRate: BigDecimal = DEFAULT_USD_TO_MXN_RATE,
    val usdPerMxn: BigDecimal? = null,
    val jpyPerMxn: BigDecimal? = null,
    val cadPerMxn: BigDecimal? = null,
    val hkdPerMxn: BigDecimal? = null,
    val sgdPerMxn: BigDecimal? = null,
    val exchangeRateDate: LocalDate? = null,
    val secondaryRatesLastAttemptDate: LocalDate? = null,
    val lastExchangeRateUpdate: Instant? = null,
    val lastReconciledMonth: YearMonthKey? = null,
    val remindersEnabled: Boolean = true,
    val paymentReminderLeadDays: Int = DEFAULT_REMINDER_LEAD_DAYS,
    val reminderHour: Int = DEFAULT_REMINDER_HOUR,
    val reminderMinute: Int = DEFAULT_REMINDER_MINUTE,
    val backupScheduleEnabled: Boolean = false,
    val backupHour: Int = DEFAULT_BACKUP_HOUR,
    val backupMinute: Int = DEFAULT_BACKUP_MINUTE,
    val lockOnResumeEnabled: Boolean = false,
    val preferredCurrency: CurrencyCode = CurrencyCode.MXN,
) {
    companion object {
        val DEFAULT_USD_TO_MXN_RATE: BigDecimal = BigDecimal("20.00")
        const val DEFAULT_REMINDER_LEAD_DAYS: Int = 3
        const val DEFAULT_REMINDER_HOUR: Int = 9
        const val DEFAULT_REMINDER_MINUTE: Int = 0
        const val DEFAULT_BACKUP_HOUR: Int = 22
        const val DEFAULT_BACKUP_MINUTE: Int = 0
        const val MIN_LEAD_DAYS: Int = 0
        const val MAX_LEAD_DAYS: Int = 30
        const val MIN_HOUR: Int = 0
        const val MAX_HOUR: Int = 23
        const val MIN_MINUTE: Int = 0
        const val MAX_MINUTE: Int = 59
    }
}
