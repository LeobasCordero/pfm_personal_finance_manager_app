package app.pfm.finance.domain.model

data class MonthRolloverStatus(
    val currentMonth: YearMonthKey,
    val lastReconciledMonth: YearMonthKey?,
    val needsReconciliation: Boolean,
    val activeAccountCount: Int,
)
