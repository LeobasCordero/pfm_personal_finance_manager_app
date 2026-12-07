package app.pfm.finance.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.datetime.LocalDate

@Entity(tableName = "debt_strategy_plans")
data class DebtStrategyPlanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "strategy")
    val strategy: String,
    @ColumnInfo(name = "created_date_epoch_day")
    val createdDate: LocalDate,
    @ColumnInfo(name = "initial_total_debt_mxn_minor")
    val initialTotalDebtMxnMinor: Long,
    @ColumnInfo(name = "initial_account_debts_json")
    val initialAccountDebtsJson: String,
)
