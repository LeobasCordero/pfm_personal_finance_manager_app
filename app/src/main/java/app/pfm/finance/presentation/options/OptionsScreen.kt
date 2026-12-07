package app.pfm.finance.presentation.options

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.presentation.components.ErrorAlertDialog
import app.pfm.finance.presentation.components.SuccessToastEffect
import app.pfm.finance.presentation.components.domainErrorText
import app.pfm.finance.presentation.theme.LedgerPalette
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType
import app.pfm.finance.presentation.theme.ThemeMode

@Composable
fun OptionsScreen(
    state: OptionsUiState,
    actions: OptionsActions,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    OptionsFeedbackEffects(state = state, actions = actions)

    Column(modifier = modifier.fillMaxSize()) {
        OptionsTabBar(selectedTab = selectedTab, onSelectTab = { selectedTab = it })
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LedgerSpacing.s16)
                .padding(bottom = LedgerSpacing.s24),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
        ) {
            Text(
                text = stringResource(R.string.options_heading),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = LedgerSpacing.s16),
            )
            OptionsTabContent(selectedTab = selectedTab, state = state, actions = actions)
        }
    }
}

@Composable
private fun OptionsFeedbackEffects(
    state: OptionsUiState,
    actions: OptionsActions,
) {
    val successToast = when {
        state.preferencesSaved -> stringResource(R.string.options_saved)
        state.exchangeRateRefreshSuccess -> stringResource(R.string.options_refresh_rates_success)
        state.reminderSaved -> stringResource(R.string.options_reminders_saved)
        state.backupSaved -> stringResource(R.string.options_backup_saved)
        state.databaseResetSuccess -> stringResource(R.string.options_reset_db_success)
        else -> null
    }
    val errorAlert = when {
        state.preferencesError != null -> domainErrorText(state.preferencesError)
        state.exchangeRateRefreshError != null -> stringResource(R.string.options_refresh_rates_error)
        state.reminderError != null -> domainErrorText(state.reminderError)
        state.backupError != null -> domainErrorText(state.backupError)
        else -> null
    }
    SuccessToastEffect(message = successToast, onConsumed = actions.onConsumeFeedback)
    ErrorAlertDialog(message = errorAlert, onDismiss = actions.onDismissError)
}

@Composable
private fun OptionsTabBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
) {
    PrimaryScrollableTabRow(selectedTabIndex = selectedTab) {
        Tab(
            selected = selectedTab == 0,
            onClick = { onSelectTab(0) },
            text = { Text(stringResource(R.string.options_tab_general)) },
        )
        Tab(
            selected = selectedTab == 1,
            onClick = { onSelectTab(1) },
            text = { Text(stringResource(R.string.options_tab_reminders_backup)) },
        )
        Tab(
            selected = selectedTab == 2,
            onClick = { onSelectTab(2) },
            text = { Text(stringResource(R.string.options_tab_integrations)) },
        )
        Tab(
            selected = selectedTab == 3,
            onClick = { onSelectTab(3) },
            text = { Text(stringResource(R.string.options_tab_about)) },
        )
    }
}

@Composable
private fun OptionsTabContent(
    selectedTab: Int,
    state: OptionsUiState,
    actions: OptionsActions,
) {
    when (selectedTab) {
        0 -> {
            Text(
                text = stringResource(R.string.options_theme),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ThemeMode.entries.forEach { mode ->
                ThemeChoice(
                    mode = mode,
                    selected = mode == state.theme,
                    onSelect = { actions.onThemeChange(mode) },
                )
            }
            FinancialPreferencesSection(
                state = state,
                onMonthlyIncomeChange = actions.onMonthlyIncomeChange,
                onUsdExchangeRateChange = actions.onUsdExchangeRateChange,
                onSavePreferences = actions.onSavePreferences,
                onRefreshExchangeRates = actions.onRefreshExchangeRates,
            )
        }
        1 -> OptionsReminderBackupSection(state = state, actions = actions)
        2 -> {
            OptionsGeminiKeySection()
            OptionsMcpSection()
        }
        else -> OptionsAboutTutorialSection(state = state, actions = actions)
    }
}

@Composable
private fun FinancialPreferencesSection(
    state: OptionsUiState,
    onMonthlyIncomeChange: (String) -> Unit,
    onUsdExchangeRateChange: (String) -> Unit,
    onSavePreferences: () -> Unit,
    onRefreshExchangeRates: () -> Unit,
) {
    DecimalPreferenceField(
        value = state.monthlyIncome,
        label = stringResource(R.string.options_monthly_income),
        onValueChange = onMonthlyIncomeChange,
    )
    DecimalPreferenceField(
        value = state.usdExchangeRate,
        label = stringResource(R.string.options_usd_exchange_rate),
        onValueChange = onUsdExchangeRateChange,
    )
    ExchangeRatesRefreshBlock(
        state = state,
        onRefreshExchangeRates = onRefreshExchangeRates,
    )
    Button(
        onClick = onSavePreferences,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.options_save))
    }
    val error = state.preferencesError
    if (error != null) {
        Text(
            text = domainErrorText(error),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
        )
    } else if (state.preferencesSaved) {
        Text(
            text = stringResource(R.string.options_saved),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ExchangeRatesRefreshBlock(
    state: OptionsUiState,
    onRefreshExchangeRates: () -> Unit,
) {
    OutlinedButton(
        onClick = onRefreshExchangeRates,
        enabled = !state.isRefreshingRates,
        modifier = Modifier.fillMaxWidth(),
    ) {
        val labelRes = if (state.isRefreshingRates) {
            R.string.options_refresh_rates_loading
        } else {
            R.string.options_refresh_rates
        }
        Text(stringResource(labelRes))
    }
    val usd = state.usdPerMxnDisplay
    val jpy = state.jpyPerMxnDisplay
    val cad = state.cadPerMxnDisplay
    val hkd = state.hkdPerMxnDisplay
    val sgd = state.sgdPerMxnDisplay
    if (usd != null) {
        val parts = buildList {
            add("USD $usd")
            jpy?.let { add("JPY $it") }
            cad?.let { add("CAD $it") }
            hkd?.let { add("HKD $it") }
            sgd?.let { add("SGD $it") }
        }.joinToString(" · ")
        Text(
            text = stringResource(R.string.options_exchange_rates_summary, parts),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val rateDate = state.exchangeRateDate
    if (rateDate != null) {
        Text(
            text = stringResource(R.string.options_exchange_rates_date, rateDate),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (state.exchangeRateRefreshError != null) {
        Text(
            text = stringResource(R.string.options_refresh_rates_error),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    } else if (state.exchangeRateRefreshSuccess) {
        Text(
            text = stringResource(R.string.options_refresh_rates_success),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun DecimalPreferenceField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { proposed ->
            val sanitized = CaptureValidator.sanitizeAmountInput(proposed, CurrencyCode.MXN)
            if (sanitized != null) {
                onValueChange(sanitized)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        prefix = { Text(stringResource(R.string.currency_mxn)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = LedgerType.amount.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = MaterialTheme.typography.bodyLarge.fontSize,
            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
        ),
    )
}

@Composable
private fun ThemeChoice(
    mode: ThemeMode,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val label = stringResource(mode.labelRes())
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = LedgerSpacing.s48)
                .selectable(
                    selected = selected,
                    role = Role.RadioButton,
                    onClick = onSelect,
                )
                .padding(vertical = LedgerSpacing.s8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
        ) {
            PaperSwatch(color = mode.swatch())
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
        }
        if (selected) {
            HorizontalDivider(thickness = LedgerSpacing.s4, color = MaterialTheme.colorScheme.primary)
        } else {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun PaperSwatch(color: Color) {
    Canvas(
        modifier = Modifier
            .width(LedgerSpacing.s32)
            .height(LedgerSpacing.s24),
    ) {
        drawRect(color)
        val bar = size.height / 6f
        drawRect(
            color = LedgerPalette.accent,
            topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - bar),
            size = androidx.compose.ui.geometry.Size(size.width, bar),
        )
    }
}

private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.Paper -> R.string.theme_paper
    ThemeMode.Ink -> R.string.theme_ink
    ThemeMode.Carbon -> R.string.theme_carbon
}

private fun ThemeMode.swatch(): Color = when (this) {
    ThemeMode.Paper -> LedgerPalette.paperBackground
    ThemeMode.Ink -> LedgerPalette.inkBackground
    ThemeMode.Carbon -> LedgerPalette.carbonBackground
}
