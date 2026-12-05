package app.pfm.finance.presentation.recommendations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.pfm.finance.R
import app.pfm.finance.domain.model.CategorySpending
import app.pfm.finance.domain.model.SavingsSuggestionSummary
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType
import java.math.BigDecimal

@Composable
internal fun SavingsSuggestionsSection(summary: SavingsSuggestionSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12)) {
        Text(
            text = stringResource(R.string.strategies_savings_heading, summary.currentMonth.formatIso()),
            style = MaterialTheme.typography.titleLarge,
        )
        if (!summary.isIncomeConfigured) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = stringResource(R.string.strategies_income_not_configured),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(LedgerSpacing.s12),
                )
            }
        }
        SavingsMetricCard(
            label = stringResource(R.string.strategies_viable_savings),
            amount = summary.viableSavingsMxn,
            emphasized = true,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
        ) {
            SavingsMetricCard(
                label = stringResource(R.string.strategies_monthly_income),
                amount = summary.monthlyIncomeMxn,
                modifier = Modifier.weight(1f),
            )
            SavingsMetricCard(
                label = stringResource(R.string.strategies_minimum_payments),
                amount = summary.totalMinimumPaymentsMxn,
                modifier = Modifier.weight(1f),
            )
        }
        SavingsMetricCard(
            label = stringResource(R.string.strategies_monthly_expenses),
            amount = summary.monthlyExpensesMxn,
        )
        Text(
            text = stringResource(R.string.dashboard_transfers_excluded_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TopExpenseCategoriesSection(categories = summary.topExpenseCategories)
    }
}

@Composable
private fun SavingsMetricCard(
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
private fun TopExpenseCategoriesSection(categories: List<CategorySpending>) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(
            text = stringResource(R.string.strategies_top_categories_heading),
            style = MaterialTheme.typography.titleMedium,
        )
        if (categories.isEmpty()) {
            Text(
                text = stringResource(R.string.strategies_top_categories_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            categories.forEach { category ->
                CategorySpendingRow(item = category)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun CategorySpendingRow(item: CategorySpending) {
    val mxnLabel = stringResource(R.string.currency_mxn)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = LedgerSpacing.s4),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = item.categoryName,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "$mxnLabel ${item.amountMxn.toPlainString()}",
                style = LedgerType.amount.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                    lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
                ),
            )
            Text(
                text = stringResource(R.string.strategies_category_share, item.sharePercent),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun YearMonthKey.formatIso(): String {
    val monthPadded = month.toString().padStart(2, '0')
    return "$year-$monthPadded"
}
