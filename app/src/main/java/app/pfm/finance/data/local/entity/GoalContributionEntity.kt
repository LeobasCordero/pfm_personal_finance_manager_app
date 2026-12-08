package app.pfm.finance.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.datetime.LocalDate

@Entity(
    tableName = "goal_contributions",
    foreignKeys = [
        ForeignKey(
            entity = SavingsGoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goal_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["goal_id"]),
        Index(value = ["date_epoch_day"]),
    ],
)
data class GoalContributionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "goal_id")
    val goalId: Long,
    @ColumnInfo(name = "date_epoch_day")
    val date: LocalDate,
    @ColumnInfo(name = "amount_minor")
    val amountMinor: Long,
    @ColumnInfo(name = "note")
    val note: String,
    @ColumnInfo(name = "currency", defaultValue = "MXN")
    val currency: String = "MXN",
    @ColumnInfo(name = "converted_amount_minor_units")
    val convertedAmountMinorUnits: Long? = null,
    @ColumnInfo(name = "account_id")
    val accountId: Long? = null,
    @ColumnInfo(name = "transaction_id")
    val transactionId: Long? = null,
)
