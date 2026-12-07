package app.pfm.finance.presentation.reports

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.pfm.finance.R
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.CategorySpending
import app.pfm.finance.domain.model.FinancialReport
import app.pfm.finance.domain.model.ReportMovementRow
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.presentation.components.FormattedAmountText
import app.pfm.finance.presentation.components.movementAmountColor
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType
import app.pfm.finance.presentation.theme.LocalLedgerSemanticColors
import java.math.BigDecimal

@Composable
internal fun ReportSummarySection(report: FinancialReport) {
    val semantic = LocalLedgerSemanticColors.current
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12)) {
        Text(
            text = stringResource(R.string.reports_summary_heading),
            style = MaterialTheme.typography.titleLarge,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
        ) {
            ReportMetricCard(
                label = stringResource(R.string.reports_income_label),
                amount = report.totalIncomeMxn,
                amountColor = semantic.incomeGreen,
                modifier = Modifier.weight(1f),
            )
            ReportMetricCard(
                label = stringResource(R.string.reports_expense_label),
                amount = report.totalExpenseMxn,
                amountColor = semantic.chargeRed,
                modifier = Modifier.weight(1f),
            )
        }
        ReportMetricCard(
            label = stringResource(R.string.reports_net_label),
            amount = report.netPeriodMxn,
            emphasized = true,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
        ) {
            ReportMetricCard(
                label = stringResource(R.string.reports_liquidity_label),
                amount = report.totalLiquidityMxn,
                modifier = Modifier.weight(1f),
            )
            ReportMetricCard(
                label = stringResource(R.string.reports_debt_label),
                amount = report.totalDebtMxn,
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
private fun ReportMetricCard(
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
internal fun ReportCategoriesSection(categories: List<CategorySpending>) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12)) {
        Text(
            text = stringResource(R.string.reports_categories_heading),
            style = MaterialTheme.typography.titleLarge,
        )
        if (categories.isEmpty()) {
            Text(
                text = stringResource(R.string.reports_categories_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val mxnLabel = stringResource(R.string.currency_mxn)
            categories.forEach { category ->
                ReportCategoryRow(category = category, mxnLabel = mxnLabel)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun ReportCategoryRow(
    category: CategorySpending,
    mxnLabel: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = category.categoryName,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "$mxnLabel ${category.amountMxn.toPlainString()} (" +
                stringResource(R.string.strategies_category_share, category.sharePercent) + ")",
            style = LedgerType.amount.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
            ),
        )
    }
}

@Composable
internal fun ReportMovementsSection(movements: List<ReportMovementRow>) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12)) {
        Text(
            text = stringResource(R.string.reports_movements_heading),
            style = MaterialTheme.typography.titleLarge,
        )
        if (movements.isEmpty()) {
            Text(
                text = stringResource(R.string.reports_empty_period),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            movements.forEach { movement ->
                ReportMovementItemRow(movement = movement)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun ReportMovementItemRow(movement: ReportMovementRow) {
    val typeLabel = stringResource(movement.type.labelRes())
    val conceptText = movement.concept.ifBlank { stringResource(R.string.entry_no_concept) }
    val accountTrail = if (movement.targetAccountName.isNullOrBlank()) {
        movement.accountName
    } else {
        "${movement.accountName} -> ${movement.targetAccountName}"
    }
    val metaLine = listOf(
        movement.date.toString(),
        typeLabel,
        accountTrail,
        movement.categoryName,
    ).filter { it.isNotBlank() }.joinToString(separator = " · ")

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4),
    ) {
        Text(
            text = conceptText,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = metaLine,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FormattedAmountText(
            currency = movement.currency,
            amount = movement.amount,
            color = movementAmountColor(movement.type),
        )
    }
}

private fun TransactionType.labelRes(): Int = when (this) {
    TransactionType.INCOME -> R.string.transaction_type_income
    TransactionType.EXPENSE -> R.string.transaction_type_expense
    TransactionType.TRANSFER -> R.string.transaction_type_transfer
}
