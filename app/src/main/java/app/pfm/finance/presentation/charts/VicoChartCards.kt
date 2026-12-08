@file:Suppress("TooManyFunctions")

package app.pfm.finance.presentation.charts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pfm.finance.R
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.BalanceVsDebtPoint
import app.pfm.finance.domain.model.CategoryExpensePoint
import app.pfm.finance.domain.model.DailyCashFlowPoint
import app.pfm.finance.domain.model.MonthlyCashFlowPoint
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.presentation.components.FormattedAmountText
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnSeries
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import java.math.BigDecimal

private const val CHART_HEIGHT_DP = 220
private const val LEGEND_SWATCH_DP = 10
private const val MAX_CHART_CATEGORIES = 6
private const val MAX_AXIS_LABEL_CHARS = 8

@Composable
internal fun MonthlyCashFlowCard(
    points: List<MonthlyCashFlowPoint>,
    hasCashFlowData: Boolean,
    modifier: Modifier = Modifier,
) {
    ChartSectionCard(
        title = stringResource(R.string.charts_cash_flow_title),
        subtitle = stringResource(R.string.charts_cash_flow_note),
        modifier = modifier,
    ) {
        if (!hasCashFlowData || points.isEmpty()) {
            ChartEmptyNotice(text = stringResource(R.string.charts_cash_flow_empty))
        } else {
            val modelProducer = remember { CartesianChartModelProducer() }
            LaunchedEffect(points) {
                val incomes = points.map { it.incomeMxn.toDouble() }
                val expenses = points.map { it.expenseMxn.toDouble() }
                if (incomes.isNotEmpty() && expenses.isNotEmpty()) {
                    modelProducer.runTransaction {
                        columnSeries {
                            series(incomes)
                            series(expenses)
                        }
                    }
                }
            }
            val labels = remember(points) { points.map { it.month.formatShortLabel() } }
            val bottomFormatter = remember(labels) {
                CartesianValueFormatter { _, value, _ ->
                    labels.getOrElse(value.toInt()) { " " }
                }
            }
            CashFlowLegendRow()
            ProvideVicoTheme(rememberM3VicoTheme()) {
                CartesianChartHost(
                    chart = rememberCartesianChart(
                        rememberColumnCartesianLayer(),
                        startAxis = VerticalAxis.rememberStart(),
                        bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = bottomFormatter),
                    ),
                    modelProducer = modelProducer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CHART_HEIGHT_DP.dp),
                )
            }
        }
    }
}

@Composable
internal fun DailyCashFlowCard(
    points: List<DailyCashFlowPoint>,
    hasCashFlowData: Boolean,
    modifier: Modifier = Modifier,
) {
    ChartSectionCard(
        title = stringResource(R.string.charts_daily_cash_flow_title),
        subtitle = stringResource(R.string.charts_daily_cash_flow_note),
        modifier = modifier,
    ) {
        if (!hasCashFlowData || points.isEmpty()) {
            ChartEmptyNotice(text = stringResource(R.string.charts_cash_flow_empty))
        } else {
            val modelProducer = remember { CartesianChartModelProducer() }
            LaunchedEffect(points) {
                val incomes = points.map { it.incomeMxn.toDouble() }
                val expenses = points.map { it.expenseMxn.toDouble() }
                if (incomes.isNotEmpty() && expenses.isNotEmpty()) {
                    modelProducer.runTransaction {
                        columnSeries {
                            series(incomes)
                            series(expenses)
                        }
                    }
                }
            }
            val labels = remember(points) { points.map { it.dayOfMonth.toString() } }
            val bottomFormatter = remember(labels) {
                CartesianValueFormatter { _, value, _ ->
                    labels.getOrElse(value.toInt()) { " " }
                }
            }
            CashFlowLegendRow()
            ProvideVicoTheme(rememberM3VicoTheme()) {
                CartesianChartHost(
                    chart = rememberCartesianChart(
                        rememberColumnCartesianLayer(),
                        startAxis = VerticalAxis.rememberStart(),
                        bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = bottomFormatter),
                    ),
                    modelProducer = modelProducer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CHART_HEIGHT_DP.dp),
                )
            }
        }
    }
}

@Composable
private fun CashFlowLegendRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendItem(
            label = stringResource(R.string.charts_legend_income),
            color = MaterialTheme.colorScheme.primary,
        )
        LegendItem(
            label = stringResource(R.string.charts_legend_expense),
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

@Composable
internal fun BalanceVsDebtCard(
    balanceVsDebt: BalanceVsDebtPoint,
    hasBalanceOrDebtData: Boolean,
    modifier: Modifier = Modifier,
) {
    ChartSectionCard(
        title = stringResource(R.string.charts_balance_debt_title),
        modifier = modifier,
    ) {
        if (!hasBalanceOrDebtData) {
            ChartEmptyNotice(text = stringResource(R.string.charts_balance_debt_empty))
        } else {
            val modelProducer = remember { CartesianChartModelProducer() }
            LaunchedEffect(balanceVsDebt) {
                modelProducer.runTransaction {
                    columnSeries {
                        series(
                            balanceVsDebt.liquidityMxn.toDouble(),
                            balanceVsDebt.debtMxn.toDouble(),
                        )
                    }
                }
            }
            val liquidityLabel = stringResource(R.string.charts_label_liquidity)
            val debtLabel = stringResource(R.string.charts_label_debt)
            val labels = remember(liquidityLabel, debtLabel) { listOf(liquidityLabel, debtLabel) }
            val bottomFormatter = remember(labels) {
                CartesianValueFormatter { _, value, _ ->
                    labels.getOrElse(value.toInt()) { " " }
                }
            }
            ProvideVicoTheme(rememberM3VicoTheme()) {
                CartesianChartHost(
                    chart = rememberCartesianChart(
                        rememberColumnCartesianLayer(),
                        startAxis = VerticalAxis.rememberStart(),
                        bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = bottomFormatter),
                    ),
                    modelProducer = modelProducer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CHART_HEIGHT_DP.dp),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            BalanceMetricRow(
                label = stringResource(R.string.charts_summary_liquidity),
                amount = balanceVsDebt.liquidityMxn,
            )
            BalanceMetricRow(
                label = stringResource(R.string.charts_summary_debt),
                amount = balanceVsDebt.debtMxn,
            )
            BalanceMetricRow(
                label = stringResource(R.string.charts_summary_net),
                amount = balanceVsDebt.netWorthMxn,
            )
        }
    }
}

@Composable
internal fun CategoryExpensesCard(
    categories: List<CategoryExpensePoint>,
    modifier: Modifier = Modifier,
) {
    val topCategories = remember(categories) { categories.take(MAX_CHART_CATEGORIES) }
    val uncategorizedLabel = stringResource(R.string.charts_uncategorized)
    ChartSectionCard(
        title = stringResource(R.string.charts_categories_title),
        modifier = modifier,
    ) {
        if (topCategories.isEmpty()) {
            ChartEmptyNotice(text = stringResource(R.string.charts_categories_empty))
        } else {
            val modelProducer = remember { CartesianChartModelProducer() }
            LaunchedEffect(topCategories) {
                val values = topCategories.map { it.amountMxn.toDouble() }
                if (values.isNotEmpty()) {
                    modelProducer.runTransaction {
                        columnSeries {
                            series(values)
                        }
                    }
                }
            }
            val axisLabels = remember(topCategories, uncategorizedLabel) {
                topCategories.map { point ->
                    val name = point.categoryName.ifBlank { uncategorizedLabel }
                    name.take(MAX_AXIS_LABEL_CHARS)
                }
            }
            val bottomFormatter = remember(axisLabels) {
                CartesianValueFormatter { _, value, _ ->
                    axisLabels.getOrElse(value.toInt()) { " " }
                }
            }
            ProvideVicoTheme(rememberM3VicoTheme()) {
                CartesianChartHost(
                    chart = rememberCartesianChart(
                        rememberColumnCartesianLayer(),
                        startAxis = VerticalAxis.rememberStart(),
                        bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = bottomFormatter),
                    ),
                    modelProducer = modelProducer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CHART_HEIGHT_DP.dp),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            CategoryExpensesList(
                topCategories = topCategories,
                uncategorizedLabel = uncategorizedLabel,
            )
        }
    }
}

@Composable
private fun CategoryExpensesList(
    topCategories: List<CategoryExpensePoint>,
    uncategorizedLabel: String,
) {
    topCategories.forEachIndexed { index, point ->
        CategoryBreakdownRow(
            categoryName = point.categoryName.ifBlank { uncategorizedLabel },
            amount = point.amountMxn,
            percentageText = stringResource(
                R.string.charts_category_percentage,
                point.percentage.toPlainString(),
            ),
        )
        if (index < topCategories.lastIndex) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
internal fun ChartSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s12),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}

@Composable
internal fun ChartEmptyNotice(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun LegendItem(
    label: String,
    color: Color,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(LEGEND_SWATCH_DP.dp)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun BalanceMetricRow(
    label: String,
    amount: BigDecimal,
    amountColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FormattedAmountText(
            currency = CurrencyCode.MXN,
            amount = amount,
            color = amountColor,
            style = LedgerType.amount.copy(
                fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
            ),
        )
    }
}

@Composable
private fun CategoryBreakdownRow(
    categoryName: String,
    amount: BigDecimal,
    percentageText: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = categoryName,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = LedgerSpacing.s8),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FormattedAmountText(
                currency = CurrencyCode.MXN,
                amount = amount,
                style = LedgerType.amount.copy(
                    fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                    lineHeight = MaterialTheme.typography.bodyMedium.lineHeight,
                ),
            )
            Text(
                text = percentageText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

internal fun YearMonthKey.formatShortLabel(): String {
    val monthPadded = month.toString().padStart(2, '0')
    val shortYear = (year % 100).toString().padStart(2, '0')
    return "$monthPadded/$shortYear"
}
