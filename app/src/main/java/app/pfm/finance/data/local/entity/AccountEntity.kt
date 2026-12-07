package app.pfm.finance.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "alias")
    val alias: String,
    @ColumnInfo(name = "type")
    val type: String,
    @ColumnInfo(name = "currency")
    val currency: String,
    @ColumnInfo(name = "last_four_digits")
    val lastFourDigits: String,
    @ColumnInfo(name = "initial_balance_minor")
    val initialBalanceMinor: Long,
    @ColumnInfo(name = "current_balance_minor")
    val currentBalanceMinor: Long,
    @ColumnInfo(name = "initial_debt_minor")
    val initialDebtMinor: Long,
    @ColumnInfo(name = "current_debt_minor")
    val currentDebtMinor: Long,
    @ColumnInfo(name = "minimum_monthly_payment_minor")
    val minimumMonthlyPaymentMinor: Long?,
    @ColumnInfo(name = "no_interest_payment_minor")
    val noInterestPaymentMinor: Long? = null,
    @ColumnInfo(name = "cutoff_day")
    val cutoffDay: Int?,
    @ColumnInfo(name = "payment_due_day")
    val paymentDueDay: Int?,
    @ColumnInfo(name = "annual_interest_rate")
    val annualInterestRate: String?,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean,
)
