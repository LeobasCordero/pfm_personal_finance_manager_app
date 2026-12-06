package app.pfm.finance.data.local.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object PfmDatabaseMigrations {
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `savings_goals` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`purpose` TEXT NOT NULL, " +
                    "`target_amount_minor` INTEGER NOT NULL, " +
                    "`currency` TEXT NOT NULL, " +
                    "`target_date_epoch_day` INTEGER, " +
                    "`is_active` INTEGER NOT NULL, " +
                    "`created_at_epoch_millis` INTEGER NOT NULL" +
                    ")",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `goal_contributions` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`goal_id` INTEGER NOT NULL, " +
                    "`date_epoch_day` INTEGER NOT NULL, " +
                    "`amount_minor` INTEGER NOT NULL, " +
                    "`note` TEXT NOT NULL, " +
                    "FOREIGN KEY(`goal_id`) REFERENCES `savings_goals`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE RESTRICT " +
                    ")",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_goal_contributions_goal_id` " +
                    "ON `goal_contributions` (`goal_id`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_goal_contributions_date_epoch_day` " +
                    "ON `goal_contributions` (`date_epoch_day`)",
            )
        }
    }
}
