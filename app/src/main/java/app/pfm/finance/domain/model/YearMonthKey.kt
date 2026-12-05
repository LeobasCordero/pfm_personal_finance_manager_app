package app.pfm.finance.domain.model

data class YearMonthKey(
    val year: Int,
    val month: Int,
) {
    init {
        require(month in MIN_MONTH..MAX_MONTH)
    }

    companion object {
        const val MIN_MONTH = 1
        const val MAX_MONTH = 12
    }
}
