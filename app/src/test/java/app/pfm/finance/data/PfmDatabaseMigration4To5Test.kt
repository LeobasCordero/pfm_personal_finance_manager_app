package app.pfm.finance.data

import androidx.sqlite.db.SupportSQLiteDatabase
import app.pfm.finance.data.local.converter.PfmTypeConverters
import app.pfm.finance.data.local.database.PfmDatabaseMigrations
import app.pfm.finance.domain.model.TransactionType
import java.lang.reflect.Proxy
import kotlin.test.assertEquals
import org.testng.annotations.Test

class PfmDatabaseMigration4To5Test {
    @Test
    fun migration4To5ExecutesExpectedAlterTableStatements() {
        val migration = PfmDatabaseMigrations.MIGRATION_4_5
        assertEquals(4, migration.startVersion)
        assertEquals(5, migration.endVersion)

        val executedSql = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                executedSql.add(args[0] as String)
            }
            null
        } as SupportSQLiteDatabase

        migration.migrate(db)

        assertEquals(
            listOf(
                "ALTER TABLE `savings_goals` ADD COLUMN `kind` TEXT NOT NULL DEFAULT 'GOAL'",
                "ALTER TABLE `goal_contributions` ADD COLUMN `currency` TEXT NOT NULL DEFAULT 'MXN'",
                "ALTER TABLE `goal_contributions` ADD COLUMN `converted_amount_minor_units` INTEGER",
                "ALTER TABLE `goal_contributions` ADD COLUMN `account_id` INTEGER",
                "ALTER TABLE `goal_contributions` ADD COLUMN `transaction_id` INTEGER",
            ),
            executedSql,
        )
    }

    @Test
    fun typeConvertersRoundTripTransactionTypeSavings() {
        val converters = PfmTypeConverters()
        assertEquals("SAVINGS", converters.fromTransactionType(TransactionType.SAVINGS))
        assertEquals(TransactionType.SAVINGS, converters.toTransactionType("SAVINGS"))
        assertEquals(TransactionType.EXPENSE, converters.toTransactionType("UNKNOWN_TYPE"))
    }
}
