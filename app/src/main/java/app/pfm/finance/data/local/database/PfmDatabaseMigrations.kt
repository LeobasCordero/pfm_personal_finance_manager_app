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

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `transactions` ADD COLUMN `kind` TEXT NOT NULL DEFAULT 'STANDARD'",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `transaction_templates` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`type` TEXT NOT NULL, " +
                    "`kind` TEXT NOT NULL, " +
                    "`frequency` TEXT NOT NULL, " +
                    "`account_id` INTEGER NOT NULL, " +
                    "`target_account_id` INTEGER, " +
                    "`category_id` INTEGER NOT NULL, " +
                    "`concept` TEXT NOT NULL, " +
                    "`amount_minor` INTEGER NOT NULL, " +
                    "`day_of_month` INTEGER, " +
                    "`is_active` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`account_id`) REFERENCES `accounts`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE RESTRICT , " +
                    "FOREIGN KEY(`target_account_id`) REFERENCES `accounts`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE RESTRICT , " +
                    "FOREIGN KEY(`category_id`) REFERENCES `categories`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE RESTRICT " +
                    ")",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transaction_templates_account_id` " +
                    "ON `transaction_templates` (`account_id`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transaction_templates_target_account_id` " +
                    "ON `transaction_templates` (`target_account_id`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transaction_templates_category_id` " +
                    "ON `transaction_templates` (`category_id`)",
            )
        }
    }

    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `accounts` ADD COLUMN `no_interest_payment_minor` INTEGER")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `transfer_leg` TEXT")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `transfer_group_id` TEXT")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `goal_id` INTEGER")
            db.execSQL("UPDATE `transactions` SET `kind` = 'PURCHASE' WHERE `kind` = 'STANDARD'")
            db.execSQL("UPDATE `transaction_templates` SET `kind` = 'PURCHASE' WHERE `kind` = 'STANDARD'")
            db.execSQL(
                "ALTER TABLE `savings_goals` ADD COLUMN `reminder_enabled` INTEGER NOT NULL DEFAULT 0",
            )
            db.execSQL("ALTER TABLE `savings_goals` ADD COLUMN `reminder_day_of_month` INTEGER")
            db.execSQL("ALTER TABLE `savings_goals` ADD COLUMN `reminder_hour` INTEGER")
            db.execSQL("ALTER TABLE `savings_goals` ADD COLUMN `reminder_minute` INTEGER")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `debt_strategy_plans` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`strategy` TEXT NOT NULL, " +
                    "`created_date_epoch_day` INTEGER NOT NULL, " +
                    "`initial_total_debt_mxn_minor` INTEGER NOT NULL, " +
                    "`initial_account_debts_json` TEXT NOT NULL" +
                    ")",
            )
        }
    }

    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `savings_goals` ADD COLUMN `kind` TEXT NOT NULL DEFAULT 'GOAL'")
            db.execSQL("ALTER TABLE `goal_contributions` ADD COLUMN `currency` TEXT NOT NULL DEFAULT 'MXN'")
            db.execSQL("ALTER TABLE `goal_contributions` ADD COLUMN `converted_amount_minor_units` INTEGER")
            db.execSQL("ALTER TABLE `goal_contributions` ADD COLUMN `account_id` INTEGER")
            db.execSQL("ALTER TABLE `goal_contributions` ADD COLUMN `transaction_id` INTEGER")
        }
    }
}
