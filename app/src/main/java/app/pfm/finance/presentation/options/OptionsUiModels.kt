package app.pfm.finance.presentation.options

import androidx.compose.runtime.Immutable
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.AppThemeMode
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.OnlineErrorReason
import app.pfm.finance.presentation.theme.ThemeMode
import java.math.BigDecimal
import java.math.RoundingMode

const val TUTORIAL_STEP_COUNT: Int = 4
internal const val EXCHANGE_RATE_SCALE: Int = 4

@Immutable
data class OptionsUiState(
    val theme: ThemeMode = ThemeMode.Paper,
    val preferredCurrency: CurrencyCode = CurrencyCode.MXN,
    val monthlyIncome: String = "",
    val usdExchangeRate: String = "",
    val preferencesSaved: Boolean = false,
    val preferencesError: DomainError? = null,
    val isRefreshingRates: Boolean = false,
    val exchangeRateDate: String? = null,
    val usdPerMxnDisplay: String? = null,
    val jpyPerMxnDisplay: String? = null,
    val cadPerMxnDisplay: String? = null,
    val hkdPerMxnDisplay: String? = null,
    val sgdPerMxnDisplay: String? = null,
    val exchangeRateRefreshSuccess: Boolean = false,
    val exchangeRateRefreshError: OnlineErrorReason? = null,
    val databaseResetSuccess: Boolean = false,
    val remindersEnabled: Boolean = true,
    val leadDays: String = AppPreferences.DEFAULT_REMINDER_LEAD_DAYS.toString(),
    val reminderHour: String = AppPreferences.DEFAULT_REMINDER_HOUR.toString(),
    val reminderMinute: String = formatTwoDigits(AppPreferences.DEFAULT_REMINDER_MINUTE),
    val reminderSaved: Boolean = false,
    val reminderError: DomainError? = null,
    val backupScheduleEnabled: Boolean = false,
    val backupHour: String = AppPreferences.DEFAULT_BACKUP_HOUR.toString(),
    val backupMinute: String = formatTwoDigits(AppPreferences.DEFAULT_BACKUP_MINUTE),
    val backupSaved: Boolean = false,
    val backupError: DomainError? = null,
    val lockOnResumeEnabled: Boolean = false,
    val showTutorial: Boolean = false,
    val tutorialStep: Int = 0,
)

@Immutable
data class OptionsActions(
    val onThemeChange: (ThemeMode) -> Unit,
    val onPreferredCurrencyChange: (CurrencyCode) -> Unit = {},
    val onMonthlyIncomeChange: (String) -> Unit,
    val onUsdExchangeRateChange: (String) -> Unit,
    val onSavePreferences: () -> Unit,
    val onRefreshExchangeRates: () -> Unit,
    val onToggleReminders: (Boolean) -> Unit,
    val onLeadDaysChange: (String) -> Unit,
    val onReminderHourChange: (String) -> Unit,
    val onReminderMinuteChange: (String) -> Unit,
    val onSaveReminderSettings: () -> Unit,
    val onToggleBackupSchedule: (Boolean) -> Unit,
    val onBackupHourChange: (String) -> Unit,
    val onBackupMinuteChange: (String) -> Unit,
    val onSaveBackupSchedule: () -> Unit,
    val onToggleLockOnResume: (Boolean) -> Unit,
    val onOpenTutorial: () -> Unit,
    val onCloseTutorial: () -> Unit,
    val onNextTutorialStep: () -> Unit,
    val onPreviousTutorialStep: () -> Unit,
    val onResetLocalDatabase: () -> Unit = {},
    val onConsumeFeedback: () -> Unit = {},
    val onDismissError: () -> Unit = {},
)

internal fun syncOptionsWithPreferences(
    current: OptionsUiState,
    prefs: AppPreferences,
    hydrated: Boolean,
): OptionsUiState {
    val syncedTheme = prefs.themeMode.toUi()
    val exchangeRateDate = prefs.exchangeRateDate?.toString()
    val usdPerMxnDisplay = formatRateDisplay(prefs.usdPerMxn)
    val jpyPerMxnDisplay = formatRateDisplay(prefs.jpyPerMxn)
    val cadPerMxnDisplay = formatRateDisplay(prefs.cadPerMxn)
    val hkdPerMxnDisplay = formatRateDisplay(prefs.hkdPerMxn)
    val sgdPerMxnDisplay = formatRateDisplay(prefs.sgdPerMxn)
    return if (!hydrated) {
        current.copy(
            theme = syncedTheme,
            preferredCurrency = prefs.preferredCurrency,
            monthlyIncome = prefs.monthlyIncome.toPlainString(),
            usdExchangeRate = prefs.usdToMxnRate.toPlainString(),
            exchangeRateDate = exchangeRateDate,
            usdPerMxnDisplay = usdPerMxnDisplay,
            jpyPerMxnDisplay = jpyPerMxnDisplay,
            cadPerMxnDisplay = cadPerMxnDisplay,
            hkdPerMxnDisplay = hkdPerMxnDisplay,
            sgdPerMxnDisplay = sgdPerMxnDisplay,
            remindersEnabled = prefs.remindersEnabled,
            leadDays = prefs.paymentReminderLeadDays.toString(),
            reminderHour = prefs.reminderHour.toString(),
            reminderMinute = formatTwoDigits(prefs.reminderMinute),
            backupScheduleEnabled = prefs.backupScheduleEnabled,
            backupHour = prefs.backupHour.toString(),
            backupMinute = formatTwoDigits(prefs.backupMinute),
            lockOnResumeEnabled = prefs.lockOnResumeEnabled,
        )
    } else {
        current.copy(
            theme = syncedTheme,
            preferredCurrency = prefs.preferredCurrency,
            exchangeRateDate = exchangeRateDate,
            usdPerMxnDisplay = usdPerMxnDisplay,
            jpyPerMxnDisplay = jpyPerMxnDisplay,
            cadPerMxnDisplay = cadPerMxnDisplay,
            hkdPerMxnDisplay = hkdPerMxnDisplay,
            sgdPerMxnDisplay = sgdPerMxnDisplay,
            lockOnResumeEnabled = prefs.lockOnResumeEnabled,
        )
    }
}

internal fun sanitizeHourInput(proposed: String): String? =
    app.pfm.finance.core.util.CaptureValidator.sanitizeBoundedInteger(
        proposed = proposed,
        min = app.pfm.finance.core.util.CaptureLimits.HOUR_MIN,
        max = app.pfm.finance.core.util.CaptureLimits.HOUR_MAX,
        maxDigits = app.pfm.finance.core.util.CaptureLimits.HOUR_MAX_DIGITS,
        allowLeadingZero = true,
    )

internal fun sanitizeMinuteInput(proposed: String): String? =
    app.pfm.finance.core.util.CaptureValidator.sanitizeBoundedInteger(
        proposed = proposed,
        min = app.pfm.finance.core.util.CaptureLimits.MINUTE_MIN,
        max = app.pfm.finance.core.util.CaptureLimits.MINUTE_MAX,
        maxDigits = app.pfm.finance.core.util.CaptureLimits.MINUTE_MAX_DIGITS,
        allowLeadingZero = true,
    )

internal fun formatTwoDigits(value: Int): String = value.toString().padStart(2, '0')

internal fun formatRateDisplay(value: BigDecimal?): String? =
    value?.stripTrailingZeros()?.toPlainString()

internal fun deriveUsdToMxnDisplay(usdPerMxn: BigDecimal): String =
    BigDecimal.ONE.divide(usdPerMxn, EXCHANGE_RATE_SCALE, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()

internal fun parseMonthlyIncome(raw: String): BigDecimal? =
    if (raw.isBlank()) BigDecimal.ZERO else parseDecimalOrNull(raw)

internal fun parseDecimalOrNull(raw: String): BigDecimal? {
    if (raw.isBlank() || raw.endsWith('.')) {
        return null
    }
    return try {
        BigDecimal(raw)
    } catch (_: NumberFormatException) {
        null
    }
}

internal fun AppThemeMode.toUi(): ThemeMode = when (this) {
    AppThemeMode.PAPER -> ThemeMode.Paper
    AppThemeMode.INK -> ThemeMode.Ink
    AppThemeMode.CARBON -> ThemeMode.Carbon
}

internal fun ThemeMode.toDomain(): AppThemeMode = when (this) {
    ThemeMode.Paper -> AppThemeMode.PAPER
    ThemeMode.Ink -> AppThemeMode.INK
    ThemeMode.Carbon -> AppThemeMode.CARBON
}
