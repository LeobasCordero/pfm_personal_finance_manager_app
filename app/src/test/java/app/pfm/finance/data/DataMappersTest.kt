package app.pfm.finance.data

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.data.mapper.toDomain
import app.pfm.finance.data.mapper.toEntity
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class DataMappersTest {
    @Test
    fun creditCardAccountMxnRoundTripPreservesMinorUnitsAndInterestScale() {
        val account = Account(
            id = 12L,
            name = "Tarjeta Oro",
            alias = "Oro Principal",
            type = AccountType.CREDIT_CARD,
            currency = CurrencyCode.MXN,
            lastFourDigits = "4821",
            initialBalance = BigDecimal("0.00"),
            currentBalance = BigDecimal("0.00"),
            initialDebt = BigDecimal("12500.75"),
            currentDebt = BigDecimal("9840.25"),
            minimumMonthlyPayment = BigDecimal("650.50"),
            cutoffDay = 15,
            paymentDueDay = 5,
            annualInterestRate = BigDecimal("36.750"),
            isActive = true,
        )

        val entity = account.toEntity()
        assertEquals(1250075L, entity.initialDebtMinor)
        assertEquals(984025L, entity.currentDebtMinor)
        assertEquals(65050L, entity.minimumMonthlyPaymentMinor)
        assertEquals("36.750", entity.annualInterestRate)
        assertEquals("4821", entity.lastFourDigits)

        val restored = entity.toDomain()
        assertEquals(account, restored)
    }

    @Test
    fun cashAccountJpyRoundTripPreservesZeroScaleAmounts() {
        val account = Account(
            id = 4L,
            name = "Efectivo Viaje",
            alias = "Yen",
            type = AccountType.CASH,
            currency = CurrencyCode.JPY,
            lastFourDigits = "",
            initialBalance = BigDecimal("50000"),
            currentBalance = BigDecimal("32500"),
            initialDebt = BigDecimal("0"),
            currentDebt = BigDecimal("0"),
            minimumMonthlyPayment = null,
            cutoffDay = null,
            paymentDueDay = null,
            annualInterestRate = null,
            isActive = false,
        )

        val entity = account.toEntity()
        assertEquals(50000L, entity.initialBalanceMinor)
        assertEquals(32500L, entity.currentBalanceMinor)
        assertEquals("JPY", entity.currency)

        assertEquals(account, entity.toDomain())
    }

    @Test
    fun categoryRoundTripPreservesAllFields() {
        val category = Category(
            id = 9L,
            name = "Alimentación",
            iconName = "restaurant",
            type = CategoryType.EXPENSE,
            isActive = true,
        )

        val entity = category.toEntity()
        assertEquals("EXPENSE", entity.type)
        assertEquals(category, entity.toDomain())
    }

    @Test
    fun transactionRoundTripPreservesMxnAndJpyValues() {
        val mxnExpense = Transaction(
            id = 101L,
            date = LocalDate(2026, 4, 10),
            accountId = 1L,
            targetAccountId = null,
            categoryId = 2L,
            concept = "Supermercado semanal",
            amount = BigDecimal("1432.85"),
            type = TransactionType.EXPENSE,
        )
        val mxnEntity = mxnExpense.toEntity(CurrencyCode.MXN)
        assertEquals(143285L, mxnEntity.amountMinor)
        assertEquals("MXN", mxnEntity.currency)
        assertEquals(mxnExpense, mxnEntity.toDomain())

        val jpyTransfer = Transaction(
            id = 102L,
            date = LocalDate(2026, 4, 11),
            accountId = 4L,
            targetAccountId = 5L,
            categoryId = 7L,
            concept = "Traspaso de viaje",
            amount = BigDecimal("12000"),
            type = TransactionType.TRANSFER,
        )
        val jpyEntity = jpyTransfer.toEntity(CurrencyCode.JPY)
        assertEquals(12000L, jpyEntity.amountMinor)
        assertEquals("JPY", jpyEntity.currency)
        assertEquals(jpyTransfer, jpyEntity.toDomain())
    }
}
