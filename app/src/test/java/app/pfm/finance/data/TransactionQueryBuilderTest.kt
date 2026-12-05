package app.pfm.finance.data

import androidx.sqlite.db.SupportSQLiteProgram
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.data.local.dao.TransactionQueryBuilder
import app.pfm.finance.domain.model.TransactionFilter
import app.pfm.finance.domain.model.TransactionType
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class TransactionQueryBuilderTest {
    @Test
    fun emptyFilterProducesOrderedQueryWithoutWhereClause() {
        val query = TransactionQueryBuilder.build(TransactionFilter())
        val binder = CapturingSQLiteProgram()
        query.bindTo(binder)

        assertEquals(
            "SELECT * FROM transactions ORDER BY date_epoch_day DESC, id DESC",
            query.sql,
        )
        assertTrue(binder.boundArgs.isEmpty())
    }

    @Test
    fun allFiltersCombinedUseParameterizedPlaceholdersAndMxnMinorUnits() {
        val startDate = LocalDate(2026, 3, 1)
        val endDate = LocalDate(2026, 3, 31)
        val rawConcept = "  Café ' OR 1=1 --  "
        val filter = TransactionFilter(
            startDate = startDate,
            endDate = endDate,
            accountId = 7L,
            categoryId = 3L,
            type = TransactionType.EXPENSE,
            minAmount = BigDecimal("10.50"),
            maxAmount = BigDecimal("250.00"),
            conceptQuery = rawConcept,
            currencyForAmountRange = CurrencyCode.MXN,
        )

        val query = TransactionQueryBuilder.build(filter)
        val binder = CapturingSQLiteProgram()
        query.bindTo(binder)

        val expectedSql = buildString {
            append("SELECT * FROM transactions WHERE ")
            append("date_epoch_day >= ? AND ")
            append("date_epoch_day <= ? AND ")
            append("(account_id = ? OR target_account_id = ?) AND ")
            append("category_id = ? AND ")
            append("type = ? AND ")
            append("amount_minor >= ? AND ")
            append("amount_minor <= ? AND ")
            append("LOWER(concept) LIKE LOWER(?) ")
            append("ORDER BY date_epoch_day DESC, id DESC")
        }
        assertEquals(expectedSql, query.sql)
        assertFalse(query.sql.contains("Café"))
        assertFalse(query.sql.contains("1=1"))
        assertFalse(query.sql.contains("EXPENSE"))

        assertEquals(
            mapOf<Int, Any?>(
                1 to startDate.toEpochDays().toLong(),
                2 to endDate.toEpochDays().toLong(),
                3 to 7L,
                4 to 7L,
                5 to 3L,
                6 to "EXPENSE",
                7 to 1050L,
                8 to 25000L,
                9 to "%Café ' OR 1=1 --%",
            ),
            binder.boundArgs,
        )
    }

    @Test
    fun jpyAmountRangeUsesZeroDecimalMinorUnitsAndIgnoresBlankConcept() {
        val filter = TransactionFilter(
            minAmount = BigDecimal("1500"),
            maxAmount = BigDecimal("5000"),
            conceptQuery = "   ",
            currencyForAmountRange = CurrencyCode.JPY,
        )

        val query = TransactionQueryBuilder.build(filter)
        val binder = CapturingSQLiteProgram()
        query.bindTo(binder)

        assertEquals(
            "SELECT * FROM transactions WHERE amount_minor >= ? AND amount_minor <= ? " +
                "ORDER BY date_epoch_day DESC, id DESC",
            query.sql,
        )
        assertEquals(
            mapOf<Int, Any?>(
                1 to 1500L,
                2 to 5000L,
            ),
            binder.boundArgs,
        )
    }

    private class CapturingSQLiteProgram : SupportSQLiteProgram {
        val boundArgs = linkedMapOf<Int, Any?>()

        override fun bindNull(index: Int) {
            boundArgs[index] = null
        }

        override fun bindLong(index: Int, value: Long) {
            boundArgs[index] = value
        }

        override fun bindDouble(index: Int, value: Double) {
            boundArgs[index] = value
        }

        override fun bindString(index: Int, value: String) {
            boundArgs[index] = value
        }

        override fun bindBlob(index: Int, value: ByteArray) {
            boundArgs[index] = value
        }

        override fun clearBindings() {
            boundArgs.clear()
        }

        override fun close() = Unit
    }
}
