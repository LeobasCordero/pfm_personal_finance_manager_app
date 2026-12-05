package app.pfm.finance.data.local.dao

import androidx.sqlite.db.SimpleSQLiteQuery
import app.pfm.finance.core.util.MoneyConverter
import app.pfm.finance.domain.model.TransactionFilter

object TransactionQueryBuilder {
    private const val BASE_SELECT = "SELECT * FROM transactions"
    private const val ORDER_BY_CLAUSE = "ORDER BY date_epoch_day DESC, id DESC"

    fun build(filter: TransactionFilter): SimpleSQLiteQuery {
        val clauses = mutableListOf<String>()
        val args = mutableListOf<Any>()

        filter.startDate?.let { startDate ->
            clauses += "date_epoch_day >= ?"
            args += startDate.toEpochDays().toLong()
        }
        filter.endDate?.let { endDate ->
            clauses += "date_epoch_day <= ?"
            args += endDate.toEpochDays().toLong()
        }
        filter.accountId?.let { accountId ->
            clauses += "(account_id = ? OR target_account_id = ?)"
            args += accountId
            args += accountId
        }
        filter.categoryId?.let { categoryId ->
            clauses += "category_id = ?"
            args += categoryId
        }
        filter.type?.let { type ->
            clauses += "type = ?"
            args += type.name
        }
        filter.minAmount?.let { minAmount ->
            clauses += "amount_minor >= ?"
            args += MoneyConverter.toMinorUnits(minAmount, filter.currencyForAmountRange)
        }
        filter.maxAmount?.let { maxAmount ->
            clauses += "amount_minor <= ?"
            args += MoneyConverter.toMinorUnits(maxAmount, filter.currencyForAmountRange)
        }
        filter.conceptQuery?.trim()?.takeIf { it.isNotEmpty() }?.let { trimmed ->
            clauses += "LOWER(concept) LIKE LOWER(?)"
            args += "%$trimmed%"
        }

        val sql = buildString {
            append(BASE_SELECT)
            if (clauses.isNotEmpty()) {
                append(" WHERE ")
                append(clauses.joinToString(separator = " AND "))
            }
            append(' ')
            append(ORDER_BY_CLAUSE)
        }
        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }
}
