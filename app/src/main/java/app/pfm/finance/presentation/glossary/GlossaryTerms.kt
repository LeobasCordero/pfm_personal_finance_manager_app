package app.pfm.finance.presentation.glossary

import androidx.annotation.StringRes
import app.pfm.finance.R

data class GlossaryEntry(
    @StringRes val termRes: Int,
    @StringRes val definitionRes: Int,
)

internal object GlossaryCatalog {
    val entries: List<GlossaryEntry> = listOf(
        GlossaryEntry(R.string.glossary_term_liquidity, R.string.glossary_def_liquidity),
        GlossaryEntry(R.string.glossary_term_liability, R.string.glossary_def_liability),
        GlossaryEntry(R.string.glossary_term_net_balance, R.string.glossary_def_net_balance),
        GlossaryEntry(R.string.glossary_term_transfer, R.string.glossary_def_transfer),
        GlossaryEntry(R.string.glossary_term_cutoff_day, R.string.glossary_def_cutoff_day),
        GlossaryEntry(R.string.glossary_term_due_day, R.string.glossary_def_due_day),
        GlossaryEntry(R.string.glossary_term_min_payment, R.string.glossary_def_min_payment),
        GlossaryEntry(R.string.glossary_term_no_interest_payment, R.string.glossary_def_no_interest_payment),
        GlossaryEntry(R.string.glossary_term_annual_rate, R.string.glossary_def_annual_rate),
        GlossaryEntry(R.string.glossary_term_avalanche, R.string.glossary_def_avalanche),
        GlossaryEntry(R.string.glossary_term_snowball, R.string.glossary_def_snowball),
        GlossaryEntry(R.string.glossary_term_viable_savings, R.string.glossary_def_viable_savings),
        GlossaryEntry(R.string.glossary_term_month_rollover, R.string.glossary_def_month_rollover),
        GlossaryEntry(R.string.glossary_term_template, R.string.glossary_def_template),
        GlossaryEntry(R.string.glossary_term_savings_goal, R.string.glossary_def_savings_goal),
    )
}
