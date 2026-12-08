package app.pfm.finance.presentation.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.pfm.finance.R
import app.pfm.finance.core.util.MoneyFormatter
import app.pfm.finance.domain.model.HealthTipSeverity
import app.pfm.finance.domain.model.MonthlyHealthTip
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LocalLedgerSemanticColors
import java.math.BigDecimal

@Composable
internal fun ReportHealthTipsSection(
    tips: List<MonthlyHealthTip>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
    ) {
        Text(
            text = stringResource(R.string.reports_health_tips_title),
            style = MaterialTheme.typography.titleLarge,
        )
        tips.forEach { tip ->
            MonthlyHealthTipCard(tip = tip)
        }
    }
}

@Composable
private fun MonthlyHealthTipCard(tip: MonthlyHealthTip) {
    val accentColor = tip.severity.accentColor()
    val (title, body) = tip.localizedTexts()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s12),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = accentColor,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HealthTipSeverity.accentColor(): Color {
    val semantic = LocalLedgerSemanticColors.current
    return when (this) {
        HealthTipSeverity.POSITIVE -> semantic.incomeGreen
        HealthTipSeverity.ADVISORY -> semantic.partialOrange
        HealthTipSeverity.WARNING -> semantic.chargeRed
    }
}

@Composable
private fun MonthlyHealthTip.localizedTexts(): Pair<String, String> {
    val mxnLabel = stringResource(R.string.currency_mxn)
    fun formatMxn(amount: BigDecimal): String = "$mxnLabel ${MoneyFormatter.formatAmount(amount)}"

    return when (this) {
        is MonthlyHealthTip.DeficitSpending -> {
            val title = stringResource(R.string.reports_tip_deficit_title)
            val body = if (!topCategoryName.isNullOrBlank() && topCategorySharePercent != null) {
                stringResource(
                    R.string.reports_tip_deficit_category_body,
                    formatMxn(deficitMxn),
                    topCategoryName,
                    topCategorySharePercent,
                )
            } else {
                stringResource(R.string.reports_tip_deficit_body, formatMxn(deficitMxn))
            }
            title to body
        }

        is MonthlyHealthTip.HighCategoryConcentration -> {
            stringResource(R.string.reports_tip_concentration_title) to stringResource(
                R.string.reports_tip_concentration_body,
                categoryName,
                sharePercent,
                formatMxn(amountMxn),
            )
        }

        is MonthlyHealthTip.HighDebtLoad -> {
            stringResource(R.string.reports_tip_debt_title) to stringResource(
                R.string.reports_tip_debt_body,
                formatMxn(debtMxn),
                formatMxn(liquidityMxn),
            )
        }

        is MonthlyHealthTip.LowSavingsRate -> {
            stringResource(R.string.reports_tip_low_savings_title) to stringResource(
                R.string.reports_tip_low_savings_body,
                currentRatePercent,
                formatMxn(suggestedSavingsMxn),
            )
        }

        is MonthlyHealthTip.HealthySurplusForGoals -> {
            stringResource(R.string.reports_tip_surplus_goals_title) to stringResource(
                R.string.reports_tip_surplus_goals_body,
                formatMxn(surplusMxn),
                activeGoalsCount,
            )
        }

        is MonthlyHealthTip.StrongFinancialHealth -> {
            stringResource(R.string.reports_tip_strong_health_title) to stringResource(
                R.string.reports_tip_strong_health_body,
                savingsRatePercent,
            )
        }

        MonthlyHealthTip.NoMonthlyMovements -> {
            stringResource(R.string.reports_tip_no_data_title) to
                stringResource(R.string.reports_tip_no_data_body)
        }
    }
}
