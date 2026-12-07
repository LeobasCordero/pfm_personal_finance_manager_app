package app.pfm.finance.domain.model

enum class TransactionKind {
    PURCHASE,
    SALE,
    BONUS,
    LOAN,
    CREDIT,
    DONATION,
    ;

    companion object {
        fun fromPersisted(raw: String): TransactionKind = when (raw) {
            "STANDARD" -> PURCHASE
            else -> runCatching { valueOf(raw) }.getOrDefault(PURCHASE)
        }
    }
}
