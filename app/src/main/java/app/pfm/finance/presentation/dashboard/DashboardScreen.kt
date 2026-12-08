@file:Suppress("TooManyFunctions")

package app.pfm.finance.presentation.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.DashboardSummary
import app.pfm.finance.domain.model.LiabilityPaymentSummary
import app.pfm.finance.domain.model.MinimumPaymentStatus
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.presentation.components.AmountField
import app.pfm.finance.presentation.components.ErrorAlertDialog
import app.pfm.finance.presentation.components.FormattedAmountText
import app.pfm.finance.presentation.components.SuccessToastEffect
import app.pfm.finance.presentation.components.currencyLabelRes
import app.pfm.finance.presentation.components.domainErrorText
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType
import app.pfm.finance.presentation.theme.LocalLedgerSemanticColors
import java.math.BigDecimal
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun DashboardDestination(
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DashboardScreen(
        state = state,
        onConfirmMonthRollover = viewModel::onConfirmMonthRollover,
        onSaveCardPayments = viewModel::onSaveCardPayments,
        onConsumeFeedback = viewModel::onConsumeFeedback,
        onDismissError = viewModel::onDismissError,
        modifier = modifier,
    )
}

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onConfirmMonthRollover: () -> Unit,
    modifier: Modifier = Modifier,
    onSaveCardPayments: (Account, String, String) -> Unit = { _, _, _ -> },
    onConsumeFeedback: () -> Unit = {},
    onDismissError: () -> Unit = {},
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var editingPaymentsAccount by remember { mutableStateOf<Account?>(null) }

    SuccessToastEffect(
        message = if (state.paymentSavedFeedback) stringResource(R.string.dashboard_payments_saved) else null,
        onConsumed = onConsumeFeedback,
    )
    ErrorAlertDialog(
        message = state.paymentError?.let { domainErrorText(it) },
        onDismiss = onDismissError,
    )

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(stringResource(R.string.dashboard_tab_overview)) },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.dashboard_tab_month)) },
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(stringResource(R.string.dashboard_tab_accounts)) },
            )
        }
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LedgerSpacing.s16)
                .padding(top = LedgerSpacing.s16, bottom = LedgerSpacing.s24),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
        ) {
            DashboardBodyContent(
                state = state,
                selectedTab = selectedTab,
                onConfirmMonthRollover = onConfirmMonthRollover,
                onEditCardPayments = { editingPaymentsAccount = it },
            )
        }
    }

    val targetAccount = editingPaymentsAccount
    if (targetAccount != null) {
        CardPaymentsDialog(
            account = targetAccount,
            onDismiss = { editingPaymentsAccount = null },
            onSave = { minRaw, noIntRaw ->
                onSaveCardPayments(targetAccount, minRaw, noIntRaw)
                editingPaymentsAccount = null
            },
        )
    }
}

@Composable
private fun DashboardBodyContent(
    state: DashboardUiState,
    selectedTab: Int,
    onConfirmMonthRollover: () -> Unit,
    onEditCardPayments: (Account) -> Unit,
) {
    val summary = state.summary
    if (state.isLoading || summary == null) {
        Text(
            text = stringResource(R.string.dashboard_loading),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    when (selectedTab) {
        0 -> {
            val rolloverStatus = state.rolloverStatus
            if (rolloverStatus != null && rolloverStatus.needsReconciliation) {
                MonthRolloverBanner(
                    monthLabel = rolloverStatus.currentMonth.formatLocalizedMonth(),
                    isConfirming = state.isConfirmingRollover,
                    onConfirm = onConfirmMonthRollover,
                )
            }
            DashboardOverviewSection(summary = summary)
            Text(
                text = stringResource(
                    R.string.dashboard_usd_rate,
                    summary.usdExchangeRate.stripTrailingZeros().toPlainString(),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        1 -> DashboardMonthSection(summary = summary)
        else -> DashboardAccountsSection(
            accounts = summary.activeAccounts,
            liabilityPayments = summary.liabilityPayments,
            onEditCardPayments = onEditCardPayments,
        )
    }
}

@Composable
private fun DashboardOverviewSection(summary: DashboardSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12)) {
        DashboardMetricCard(
            label = stringResource(R.string.dashboard_total_liquidity),
            amount = summary.totalLiquidityMxn,
            emphasized = true,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
        ) {
            DashboardMetricCard(
                label = stringResource(R.string.dashboard_total_debt),
                amount = summary.totalDebtMxn,
                modifier = Modifier.weight(1f),
            )
            DashboardMetricCard(
                label = stringResource(R.string.dashboard_net_balance),
                amount = summary.netBalanceMxn,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DashboardMonthSection(summary: DashboardSummary) {
    val semantic = LocalLedgerSemanticColors.current
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12)) {
        Text(
            text = stringResource(
                R.string.dashboard_month_summary,
                summary.currentMonth.formatLocalizedMonth(),
            ),
            style = MaterialTheme.typography.titleLarge,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
        ) {
            DashboardMetricCard(
                label = stringResource(R.string.dashboard_monthly_income),
                amount = summary.monthlyIncomeMxn,
                amountColor = semantic.incomeGreen,
                modifier = Modifier.weight(1f),
            )
            DashboardMetricCard(
                label = stringResource(R.string.dashboard_monthly_expense),
                amount = summary.monthlyExpenseMxn,
                amountColor = semantic.chargeRed,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = stringResource(R.string.dashboard_transfers_excluded_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DashboardMetricCard(
    label: String,
    amount: BigDecimal,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    amountColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val amountStyle = if (emphasized) {
        LedgerType.amount
    } else {
        LedgerType.amount.copy(
            fontSize = MaterialTheme.typography.titleLarge.fontSize,
            lineHeight = MaterialTheme.typography.titleLarge.lineHeight,
        )
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s12),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FormattedAmountText(
                currency = CurrencyCode.MXN,
                amount = amount,
                style = amountStyle,
                color = amountColor,
            )
        }
    }
}

@Composable
private fun DashboardAccountsSection(
    accounts: List<Account>,
    liabilityPayments: Map<Long, LiabilityPaymentSummary>,
    onEditCardPayments: (Account) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12)) {
        Text(
            text = stringResource(R.string.dashboard_active_accounts),
            style = MaterialTheme.typography.titleLarge,
        )
        if (accounts.isEmpty()) {
            Text(
                text = stringResource(R.string.dashboard_empty_accounts),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            accounts.forEach { account ->
                DashboardAccountRow(
                    account = account,
                    paymentSummary = liabilityPayments[account.id],
                    onEditCardPayments = { onEditCardPayments(account) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun DashboardAccountRow(
    account: Account,
    paymentSummary: LiabilityPaymentSummary?,
    onEditCardPayments: () -> Unit,
) {
    val typeLabel = stringResource(account.type.labelRes())
    val currencyLabel = stringResource(account.currency.currencyLabelRes())
    val amountLabel = stringResource(
        if (account.type.isLiability) R.string.accounts_current_debt else R.string.accounts_current_balance,
    )
    val amountValue = if (account.type.isLiability) account.currentDebt else account.currentBalance
    val subtitle = "${account.alias} · $typeLabel · $currencyLabel"

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4),
    ) {
        Text(text = account.name, style = MaterialTheme.typography.titleMedium)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FormattedAmountText(
            currency = account.currency,
            amount = amountValue,
            prefixLabel = amountLabel,
        )
        if (account.type.isLiability) {
            LiabilityPaymentBadgeBlock(
                account = account,
                paymentSummary = paymentSummary,
                onEditCardPayments = onEditCardPayments,
            )
        }
    }
}

@Composable
private fun LiabilityPaymentBadgeBlock(
    account: Account,
    paymentSummary: LiabilityPaymentSummary?,
    onEditCardPayments: () -> Unit,
) {
    val semantic = LocalLedgerSemanticColors.current
    val statusColor = when (paymentSummary?.status) {
        MinimumPaymentStatus.UNPAID -> semantic.chargeRed
        MinimumPaymentStatus.PARTIAL -> semantic.partialOrange
        MinimumPaymentStatus.PAID_NO_INTEREST -> semantic.incomeGreen
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusTextRes = when (paymentSummary?.status) {
        MinimumPaymentStatus.UNPAID -> R.string.dashboard_payment_status_unpaid
        MinimumPaymentStatus.PARTIAL -> R.string.dashboard_payment_status_partial
        MinimumPaymentStatus.PAID_NO_INTEREST -> R.string.dashboard_payment_status_paid
        null -> null
    }
    account.minimumMonthlyPayment?.let { minPay ->
        FormattedAmountText(
            currency = account.currency,
            amount = minPay,
            prefixLabel = stringResource(R.string.accounts_minimum_payment),
            color = statusColor,
        )
    }
    account.noInterestPayment?.let { noIntPay ->
        FormattedAmountText(
            currency = account.currency,
            amount = noIntPay,
            prefixLabel = stringResource(R.string.accounts_no_interest_payment),
            color = statusColor,
        )
    }
    if (statusTextRes != null) {
        Text(
            text = stringResource(statusTextRes),
            style = MaterialTheme.typography.bodySmall,
            color = statusColor,
        )
    }
    OutlinedButton(onClick = onEditCardPayments) {
        Text(stringResource(R.string.dashboard_configure_payments))
    }
}

@Composable
private fun CardPaymentsDialog(
    account: Account,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var minPayment by remember(account.id) {
        mutableStateOf(account.minimumMonthlyPayment?.stripTrailingZeros()?.toPlainString().orEmpty())
    }
    var noInterestPayment by remember(account.id) {
        mutableStateOf(account.noInterestPayment?.stripTrailingZeros()?.toPlainString().orEmpty())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dashboard_payments_dialog_title, account.alias)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12)) {
                Text(
                    text = stringResource(R.string.accounts_minimum_payment),
                    style = MaterialTheme.typography.bodyMedium,
                )
                AmountField(
                    amount = minPayment,
                    currency = account.currency,
                    issue = null,
                    onAmountChange = { minPayment = it },
                )
                Text(
                    text = stringResource(R.string.accounts_no_interest_payment),
                    style = MaterialTheme.typography.bodyMedium,
                )
                AmountField(
                    amount = noInterestPayment,
                    currency = account.currency,
                    issue = null,
                    onAmountChange = { noInterestPayment = it },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(minPayment, noInterestPayment) }) {
                Text(stringResource(R.string.entry_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private fun YearMonthKey.formatLocalizedMonth(): String {
    val locale = Locale.getDefault()
    val monthName = Month.of(month).getDisplayName(TextStyle.FULL, locale)
        .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString() }
    return "$monthName $year"
}

private fun AccountType.labelRes(): Int = when (this) {
    AccountType.DEBIT -> R.string.account_type_debit
    AccountType.CREDIT_CARD -> R.string.account_type_credit_card
    AccountType.LOAN -> R.string.account_type_loan
    AccountType.MORTGAGE -> R.string.account_type_mortgage
    AccountType.INVESTMENT -> R.string.account_type_investment
    AccountType.CASH -> R.string.account_type_cash
}
