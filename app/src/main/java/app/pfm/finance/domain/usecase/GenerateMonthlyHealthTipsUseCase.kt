package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.CategorySpending
import app.pfm.finance.domain.model.MonthlyHealthTip
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject

class GenerateMonthlyHealthTipsUseCase @Inject constructor() {
    @Suppress("LongParameterList")
    operator fun invoke(
        totalIncomeMxn: BigDecimal,
        totalExpenseMxn: BigDecimal,
        totalLiquidityMxn: BigDecimal,
        totalDebtMxn: BigDecimal,
        expenseByCategory: List<CategorySpending>,
        activeGoalsCount: Int,
    ): List<MonthlyHealthTip> {
        if (totalIncomeMxn <= BigDecimal.ZERO && totalExpenseMxn <= BigDecimal.ZERO) {
            return listOf(MonthlyHealthTip.NoMonthlyMovements)
        }

        val tips = mutableListOf<MonthlyHealthTip>()
        val topCategory = expenseByCategory.firstOrNull()

        if (totalExpenseMxn > totalIncomeMxn) {
            val deficit = totalExpenseMxn
                .subtract(totalIncomeMxn)
                .setScale(MXN_SCALE, RoundingMode.HALF_UP)
            tips += MonthlyHealthTip.DeficitSpending(
                deficitMxn = deficit,
                topCategoryName = topCategory?.categoryName?.takeIf { it.isNotBlank() },
                topCategorySharePercent = topCategory?.sharePercent,
            )
        }

        if (
            topCategory != null &&
            topCategory.sharePercent >= HIGH_CONCENTRATION_PERCENT &&
            topCategory.categoryName.isNotBlank()
        ) {
            tips += MonthlyHealthTip.HighCategoryConcentration(
                categoryName = topCategory.categoryName,
                sharePercent = topCategory.sharePercent,
                amountMxn = topCategory.amountMxn.setScale(MXN_SCALE, RoundingMode.HALF_UP),
            )
        }

        if (totalDebtMxn > BigDecimal.ZERO && totalDebtMxn > totalLiquidityMxn) {
            tips += MonthlyHealthTip.HighDebtLoad(
                debtMxn = totalDebtMxn.setScale(MXN_SCALE, RoundingMode.HALF_UP),
                liquidityMxn = totalLiquidityMxn.setScale(MXN_SCALE, RoundingMode.HALF_UP),
            )
        }

        if (totalIncomeMxn > BigDecimal.ZERO && totalIncomeMxn >= totalExpenseMxn) {
            tips += buildSavingsTips(
                totalIncomeMxn = totalIncomeMxn,
                totalExpenseMxn = totalExpenseMxn,
                activeGoalsCount = activeGoalsCount,
            )
        }

        return tips
    }

    private fun buildSavingsTips(
        totalIncomeMxn: BigDecimal,
        totalExpenseMxn: BigDecimal,
        activeGoalsCount: Int,
    ): List<MonthlyHealthTip> {
        val surplus = totalIncomeMxn
            .subtract(totalExpenseMxn)
            .setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val savingsRatePercent = surplus
            .multiply(HUNDRED)
            .divide(totalIncomeMxn, 0, RoundingMode.HALF_UP)
            .toInt()
            .coerceIn(0, MAX_PERCENT)

        if (savingsRatePercent < TARGET_SAVINGS_RATE_PERCENT) {
            val suggestedSavings = totalIncomeMxn
                .multiply(TARGET_SAVINGS_RATIO)
                .setScale(MXN_SCALE, RoundingMode.HALF_UP)
            return listOf(
                MonthlyHealthTip.LowSavingsRate(
                    currentRatePercent = savingsRatePercent,
                    suggestedSavingsMxn = suggestedSavings,
                ),
            )
        }

        return buildList {
            if (activeGoalsCount > 0 && surplus > BigDecimal.ZERO) {
                add(
                    MonthlyHealthTip.HealthySurplusForGoals(
                        surplusMxn = surplus,
                        activeGoalsCount = activeGoalsCount,
                    ),
                )
            }
            add(MonthlyHealthTip.StrongFinancialHealth(savingsRatePercent = savingsRatePercent))
        }
    }

    private companion object {
        const val HIGH_CONCENTRATION_PERCENT = 40
        const val TARGET_SAVINGS_RATE_PERCENT = 20
        const val MAX_PERCENT = 100
        val MXN_SCALE: Int = CurrencyCode.MXN.minorUnitScale
        val HUNDRED: BigDecimal = BigDecimal(MAX_PERCENT)
        val TARGET_SAVINGS_RATIO: BigDecimal = BigDecimal("0.20")
    }
}
