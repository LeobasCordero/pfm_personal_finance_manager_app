package app.pfm.finance.presentation.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.DashboardSummary
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType
import java.math.BigDecimal

@Composable
fun DashboardDestination(
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DashboardScreen(
        state = state,
        onConfirmMonthRollover = viewModel::onConfirmMonthRollover,
        modifier = modifier,
    )
}

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onConfirmMonthRollover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LedgerSpacing.s16)
            .padding(bottom = LedgerSpacing.s24),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        Text(
            text = stringResource(R.string.dashboard_heading),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = LedgerSpacing.s24),
        )
        val summary = state.summary
        if (state.isLoading || summary == null) {
            Text(
                text = stringResource(R.string.dashboard_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val rolloverStatus = state.rolloverStatus
            if (rolloverStatus != null && rolloverStatus.needsReconciliation) {
                MonthRolloverBanner(
                    monthLabel = rolloverStatus.currentMonth.formatIso(),
                    isConfirming = state.isConfirmingRollover,
                    onConfirm = onConfirmMonthRollover,
                )
            }
            DashboardOverviewSection(summary = summary)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            DashboardMonthSection(summary = summary)
            Text(
                text = stringResource(
                    R.string.dashboard_usd_rate,
                    summary.usdExchangeRate.stripTrailingZeros().toPlainString(),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            DashboardAccountsSection(accounts = summary.activeAccounts)
        }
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
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12)) {
        Text(
            text = stringResource(R.string.dashboard_month_summary, summary.currentMonth.formatIso()),
            style = MaterialTheme.typography.titleLarge,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
        ) {
            DashboardMetricCard(
                label = stringResource(R.string.dashboard_monthly_income),
                amount = summary.monthlyIncomeMxn,
                modifier = Modifier.weight(1f),
            )
            DashboardMetricCard(
                label = stringResource(R.string.dashboard_monthly_expense),
                amount = summary.monthlyExpenseMxn,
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
) {
    val mxnLabel = stringResource(R.string.currency_mxn)
    val amountStyle = if (emphasized) {
        LedgerType.amount.copy(color = MaterialTheme.colorScheme.onSurface)
    } else {
        LedgerType.amount.copy(
            color = MaterialTheme.colorScheme.onSurface,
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
            Text(
                text = "$mxnLabel ${amount.toPlainString()}",
                style = amountStyle,
            )
        }
    }
}

@Composable
private fun DashboardAccountsSection(accounts: List<Account>) {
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
                DashboardAccountRow(account = account)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun DashboardAccountRow(account: Account) {
    val typeLabel = stringResource(account.type.labelRes())
    val currencyLabel = stringResource(account.currency.labelRes())
    val amountLabel = stringResource(
        if (account.type.isLiability) R.string.accounts_current_debt else R.string.accounts_current_balance,
    )
    val amountValue = if (account.type.isLiability) account.currentDebt else account.currentBalance
    val subtitle = buildString {
        append(account.alias)
        append(" · ")
        append(typeLabel)
        append(" · ")
        append(currencyLabel)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4),
    ) {
        Text(
            text = account.name,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "$amountLabel: $currencyLabel ${amountValue.toPlainString()}",
            style = LedgerType.amount.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
            ),
        )
    }
}

private fun YearMonthKey.formatIso(): String {
    val monthPadded = month.toString().padStart(2, '0')
    return "$year-$monthPadded"
}

private fun AccountType.labelRes(): Int = when (this) {
    AccountType.DEBIT -> R.string.account_type_debit
    AccountType.CREDIT_CARD -> R.string.account_type_credit_card
    AccountType.LOAN -> R.string.account_type_loan
    AccountType.MORTGAGE -> R.string.account_type_mortgage
    AccountType.INVESTMENT -> R.string.account_type_investment
    AccountType.CASH -> R.string.account_type_cash
}

private fun CurrencyCode.labelRes(): Int = when (this) {
    CurrencyCode.MXN -> R.string.currency_mxn
    CurrencyCode.USD -> R.string.currency_usd
    CurrencyCode.JPY -> R.string.currency_jpy
    CurrencyCode.CAD -> R.string.currency_cad
}
