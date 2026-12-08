package app.pfm.finance.data

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.data.local.entity.SavingsGoalEntity
import app.pfm.finance.data.mapper.toDomain
import app.pfm.finance.data.mapper.toEntity
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.GoalKind
import app.pfm.finance.domain.model.SavingsGoal
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class SavingsGoalMapperTest {
    @Test
    fun savingsGoalMxnWithTargetDateRoundTripPreservesMinorUnitsAndFields() {
        val goal = SavingsGoal(
            id = 1L,
            name = "Fondo de emergencia",
            purpose = "Cubrir seis meses de gastos",
            targetAmount = BigDecimal("45000.50"),
            currency = CurrencyCode.MXN,
            targetDate = LocalDate(2027, 6, 30),
            isActive = true,
            createdAt = Instant.fromEpochMilliseconds(1_760_000_000_000L),
        )

        val entity = goal.toEntity()
        assertEquals(4_500_050L, entity.targetAmountMinor)
        assertEquals(CurrencyCode.MXN, entity.currency)
        assertEquals(LocalDate(2027, 6, 30), entity.targetDate)
        assertEquals(goal, entity.toDomain())
    }

    @Test
    fun savingsGoalUsdWithoutTargetDateRoundTripPreservesNullTargetDate() {
        val goal = SavingsGoal(
            id = 2L,
            name = "Laptop nueva",
            purpose = "Equipo de trabajo",
            targetAmount = BigDecimal("1899.95"),
            currency = CurrencyCode.USD,
            targetDate = null,
            isActive = false,
            createdAt = Instant.fromEpochMilliseconds(1_760_123_456_789L),
        )

        val entity = goal.toEntity()
        assertEquals(189_995L, entity.targetAmountMinor)
        assertEquals(CurrencyCode.USD, entity.currency)
        assertEquals(null, entity.targetDate)
        assertEquals(goal, entity.toDomain())
    }

    @Test
    fun savingsGoalJpyRoundTripPreservesZeroScaleAmount() {
        val goal = SavingsGoal(
            id = 3L,
            name = "Viaje a Tokio",
            purpose = "Vuelos y hospedaje",
            targetAmount = BigDecimal("350000"),
            currency = CurrencyCode.JPY,
            targetDate = LocalDate(2028, 3, 15),
            isActive = true,
            createdAt = Instant.fromEpochMilliseconds(1_760_500_000_000L),
        )

        val entity = goal.toEntity()
        assertEquals(350_000L, entity.targetAmountMinor)
        assertEquals(CurrencyCode.JPY, entity.currency)
        assertEquals(goal, entity.toDomain())
    }

    @Test
    fun goalContributionRoundTripPreservesMxnUsdAndJpyAmounts() {
        val mxnContribution = GoalContribution(
            id = 10L,
            goalId = 1L,
            date = LocalDate(2026, 4, 15),
            amount = BigDecimal("2500.75"),
            note = "Quincena de abril",
        )
        val mxnEntity = mxnContribution.toEntity(CurrencyCode.MXN)
        assertEquals(250_075L, mxnEntity.amountMinor)
        assertEquals(mxnContribution, mxnEntity.toDomain(CurrencyCode.MXN))

        val usdContribution = GoalContribution(
            id = 11L,
            goalId = 2L,
            date = LocalDate(2026, 4, 20),
            amount = BigDecimal("125.50"),
            note = "Bono mensual",
            currency = CurrencyCode.USD,
        )
        val usdEntity = usdContribution.toEntity(CurrencyCode.USD)
        assertEquals(12_550L, usdEntity.amountMinor)
        assertEquals("USD", usdEntity.currency)
        assertEquals(usdContribution, usdEntity.toDomain(CurrencyCode.USD))

        val jpyContribution = GoalContribution(
            id = 12L,
            goalId = 3L,
            date = LocalDate(2026, 4, 25),
            amount = BigDecimal("15000"),
            note = "",
            currency = CurrencyCode.JPY,
        )
        val jpyEntity = jpyContribution.toEntity(CurrencyCode.JPY)
        assertEquals(15_000L, jpyEntity.amountMinor)
        assertEquals("JPY", jpyEntity.currency)
        assertEquals(jpyContribution, jpyEntity.toDomain(CurrencyCode.JPY))
    }

    @Test
    fun savingsGoalKindSavingsRoundTripAndUnknownFallbackToGoal() {
        val savings = SavingsGoal(
            id = 4L,
            name = "Ahorro libre",
            purpose = "Colchon",
            targetAmount = BigDecimal("10000.00"),
            currency = CurrencyCode.MXN,
            targetDate = null,
            isActive = true,
            createdAt = Instant.fromEpochMilliseconds(1_760_600_000_000L),
            kind = GoalKind.SAVINGS,
        )

        val entity = savings.toEntity()
        assertEquals("SAVINGS", entity.kind)
        assertEquals(GoalKind.SAVINGS, entity.toDomain().kind)
        assertEquals(savings, entity.toDomain())

        val unknownKindEntity = SavingsGoalEntity(
            id = 5L,
            name = "Legacy",
            purpose = "",
            targetAmountMinor = 500_00L,
            currency = CurrencyCode.MXN,
            targetDate = null,
            isActive = true,
            createdAt = Instant.fromEpochMilliseconds(1_760_600_000_000L),
            kind = "UNKNOWN_KIND",
        )
        assertEquals(GoalKind.GOAL, unknownKindEntity.toDomain().kind)
    }

    @Test
    fun multiCurrencyGoalContributionPreservesConvertedAmountAccountAndTransactionIds() {
        val contribution = GoalContribution(
            id = 15L,
            goalId = 1L,
            date = LocalDate(2026, 5, 1),
            amount = BigDecimal("100.00"),
            note = "Aporte en dolares",
            currency = CurrencyCode.USD,
            convertedAmount = BigDecimal("2000.50"),
            accountId = 7L,
            transactionId = 99L,
        )

        val entity = contribution.toEntity(goalCurrency = CurrencyCode.MXN)
        assertEquals(10_000L, entity.amountMinor)
        assertEquals("USD", entity.currency)
        assertEquals(200_050L, entity.convertedAmountMinorUnits)
        assertEquals(7L, entity.accountId)
        assertEquals(99L, entity.transactionId)

        val restored = entity.toDomain(goalCurrency = CurrencyCode.MXN)
        assertEquals(contribution, restored)
    }
}
