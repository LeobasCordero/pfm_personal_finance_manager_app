package app.pfm.finance.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import app.pfm.finance.core.util.CurrencyCode
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "purpose")
    val purpose: String,
    @ColumnInfo(name = "target_amount_minor")
    val targetAmountMinor: Long,
    @ColumnInfo(name = "currency")
    val currency: CurrencyCode,
    @ColumnInfo(name = "target_date_epoch_day")
    val targetDate: LocalDate?,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean,
    @ColumnInfo(name = "created_at_epoch_millis")
    val createdAt: Instant,
    @ColumnInfo(name = "reminder_enabled", defaultValue = "0")
    val reminderEnabled: Boolean = false,
    @ColumnInfo(name = "reminder_day_of_month")
    val reminderDayOfMonth: Int? = null,
    @ColumnInfo(name = "reminder_hour")
    val reminderHour: Int? = null,
    @ColumnInfo(name = "reminder_minute")
    val reminderMinute: Int? = null,
    @ColumnInfo(name = "kind", defaultValue = "GOAL")
    val kind: String = "GOAL",
)
