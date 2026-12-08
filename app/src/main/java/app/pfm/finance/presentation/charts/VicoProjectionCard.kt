package app.pfm.finance.presentation.charts

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.pfm.finance.R
import app.pfm.finance.domain.model.FinancialProjection
import app.pfm.finance.domain.model.ProjectionMonthPoint
import app.pfm.finance.presentation.theme.LocalLedgerSemanticColors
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

private const val PROJECTION_CHART_HEIGHT_DP = 200
private const val DEFAULT_REQUIRED_MONTHS = 3

@Composable
internal fun FinancialProjectionCard(
    projection: FinancialProjection?,
    modifier: Modifier = Modifier,
) {
    if (projection == null || !projection.isUnlocked) {
        LockedProjectionCard(
            recordedMonths = projection?.recordedMonths ?: 0,
            requiredMonths = projection?.requiredMonths ?: DEFAULT_REQUIRED_MONTHS,
            modifier = modifier,
        )
    } else {
        UnlockedProjectionCard(
            projection = projection,
            modifier = modifier,
        )
    }
}

@Composable
private fun LockedProjectionCard(
    recordedMonths: Int,
    requiredMonths: Int,
    modifier: Modifier = Modifier,
) {
    val progress = if (requiredMonths > 0) {
        (recordedMonths.toFloat() / requiredMonths.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    ChartSectionCard(
        title = stringResource(R.string.charts_projection_locked_title),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(
                R.string.charts_projection_locked_body,
                recordedMonths,
                requiredMonths,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun UnlockedProjectionCard(
    projection: FinancialProjection,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalLedgerSemanticColors.current
    val isPositive = projection.avgMonthlyNetMxn >= BigDecimal.ZERO
    val netColor = if (isPositive) semantic.incomeGreen else semantic.chargeRed
    val noteRes = if (isPositive) {
        R.string.charts_projection_positive_note
    } else {
        R.string.charts_projection_caution_note
    }

    ChartSectionCard(
        title = stringResource(R.string.charts_projection_title),
        subtitle = stringResource(R.string.charts_projection_subtitle, projection.recordedMonths),
        modifier = modifier,
    ) {
        if (projection.projectedPoints.isNotEmpty()) {
            ProjectionSeriesChart(points = projection.projectedPoints)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        BalanceMetricRow(
            label = stringResource(R.string.charts_projection_avg_income),
            amount = projection.avgMonthlyIncomeMxn,
            amountColor = semantic.incomeGreen,
        )
        BalanceMetricRow(
            label = stringResource(R.string.charts_projection_avg_expense),
            amount = projection.avgMonthlyExpenseMxn,
            amountColor = semantic.chargeRed,
        )
        BalanceMetricRow(
            label = stringResource(R.string.charts_projection_avg_net),
            amount = projection.avgMonthlyNetMxn,
            amountColor = netColor,
        )
        BalanceMetricRow(
            label = stringResource(R.string.charts_projection_3m),
            amount = projection.projected3MonthsNetMxn,
            amountColor = netColor,
        )
        BalanceMetricRow(
            label = stringResource(R.string.charts_projection_6m),
            amount = projection.projected6MonthsNetMxn,
            amountColor = netColor,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = stringResource(noteRes),
            style = MaterialTheme.typography.bodyMedium,
            color = netColor,
        )
    }
}

@Composable
private fun ProjectionSeriesChart(points: List<ProjectionMonthPoint>) {
    val modelProducer = remember { CartesianChartModelProducer() }
    LaunchedEffect(points) {
        val values = points.map { it.projectedCumulativeNetMxn.toDouble() }
        if (values.isNotEmpty()) {
            modelProducer.runTransaction {
                columnSeries {
                    series(values)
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
                .height(PROJECTION_CHART_HEIGHT_DP.dp),
        )
    }
}
