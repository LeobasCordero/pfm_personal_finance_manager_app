package app.pfm.finance.domain

import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.usecase.DeactivateSavingsGoalUseCase
import app.pfm.finance.domain.usecase.GenerateSavingsSuggestionsUseCase
import app.pfm.finance.domain.usecase.ObserveSavingsGoalsUseCase
import app.pfm.finance.domain.usecase.RecordGoalContributionUseCase
import app.pfm.finance.domain.usecase.SaveSavingsGoalUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class SavingsGoalsUseCasesTest {
    private val sampleToday = LocalDate(2026, 4, 15)

    @Test
    fun savesValidGoalAndTrimsTextFields() = runTest {
        val fixture = createFixture()
        val result = fixture.saveGoal(
            SavingsGoal(
                name = "  Fondo de emergencia  ",
                purpose = "  Seis meses de gastos fijos  ",
                targetAmount = BigDecimal("30000.00"),
                currency = CurrencyCode.MXN,
                targetDate = LocalDate(2026, 10, 15),
            ),
        )

        val success = assertIs<DomainResult.Success<Long>>(result)
        val saved = fixture.goalRepository.getGoalById(success.value)
        assertEquals("Fondo de emergencia", saved?.name)
        assertEquals("Seis meses de gastos fijos", saved?.purpose)
        assertEquals(BigDecimal("30000.00"), saved?.targetAmount)
    }

    @Test
    fun rejectsEmptyOrTooLongGoalName() = runTest {
        val fixture = createFixture()
        val blankResult = fixture.saveGoal(
            SavingsGoal(name = "   ", targetAmount = BigDecimal("1000.00")),
        )
        assertEquals(DomainResult.Failure(DomainError.EmptyName), blankResult)

        val tooLongName = "a".repeat(CaptureLimits.NAME_MAX + 1)
        val longResult = fixture.saveGoal(
            SavingsGoal(name = tooLongName, targetAmount = BigDecimal("1000.00")),
        )
        assertEquals(
            DomainResult.Failure(
                DomainError.CaptureValidation(DomainField.GOAL_NAME, CaptureIssue.TextTooLong),
            ),
            longResult,
        )
    }

    @Test
    fun rejectsTooLongPurposeAndZeroTargetAmount() = runTest {
        val fixture = createFixture()
        val tooLongPurpose = "p".repeat(CaptureLimits.GOAL_PURPOSE_MAX + 1)
        val purposeResult = fixture.saveGoal(
            SavingsGoal(
                name = "Viaje",
                purpose = tooLongPurpose,
                targetAmount = BigDecimal("5000.00"),
            ),
        )
        assertEquals(
            DomainResult.Failure(
                DomainError.CaptureValidation(DomainField.GOAL_PURPOSE, CaptureIssue.TextTooLong),
            ),
            purposeResult,
        )

        val zeroTargetResult = fixture.saveGoal(
            SavingsGoal(name = "Viaje", targetAmount = BigDecimal.ZERO),
        )
        assertEquals(DomainResult.Failure(DomainError.NonPositiveAmount), zeroTargetResult)
        assertTrue(fixture.goalRepository.observeAllGoals().first().isEmpty())
    }

    @Test
    fun deactivatingGoalHidesFromActiveWhilePreservingContributions() = runTest {
        val fixture = createFixture()
        val goalId = assertIs<DomainResult.Success<Long>>(
            fixture.saveGoal(SavingsGoal(name = "Auto", targetAmount = BigDecimal("50000.00"))),
        ).value
        assertIs<DomainResult.Success<Long>>(
            fixture.recordContribution(
                GoalContribution(
                    goalId = goalId,
                    date = LocalDate(2026, 3, 20),
                    amount = BigDecimal("2500.00"),
                    note = "Primer abono",
                ),
            ),
        )

        val deactivateResult = fixture.deactivateGoal(goalId)

        assertEquals(DomainResult.Success(Unit), deactivateResult)
        assertTrue(fixture.goalRepository.observeActiveGoals().first().isEmpty())
        assertEquals(1, fixture.goalRepository.observeAllGoals().first().size)
        assertEquals(1, fixture.goalRepository.observeAllContributions().first().size)
        assertEquals(
            DomainResult.Failure(DomainError.GoalNotFound),
            fixture.deactivateGoal(999L),
        )
    }

    @Test
    fun recordingContributionUpdatesProgressAndClearsMonthlyReminder() = runTest {
        val fixture = createFixture()
        val goalId = assertIs<DomainResult.Success<Long>>(
            fixture.saveGoal(SavingsGoal(name = "Laptop", targetAmount = BigDecimal("20000.00"))),
        ).value
        assertIs<DomainResult.Success<Long>>(
            fixture.recordContribution(
                GoalContribution(
                    goalId = goalId,
                    date = LocalDate(2026, 3, 10),
                    amount = BigDecimal("5000.00"),
                ),
            ),
        )

        val beforeThisMonth = fixture.observeGoals(today = sampleToday).first().single()
        assertTrue(beforeThisMonth.needsContributionThisMonth)
        assertEquals(BigDecimal("5000.00"), beforeThisMonth.savedAmount)
        assertEquals(BigDecimal("15000.00"), beforeThisMonth.remainingAmount)
        assertEquals(25, beforeThisMonth.progressPercent)

        assertIs<DomainResult.Success<Long>>(
            fixture.recordContribution(
                GoalContribution(
                    goalId = goalId,
                    date = LocalDate(2026, 4, 12),
                    amount = BigDecimal("5000.00"),
                    note = "Quincena abril",
                ),
            ),
        )

        val afterThisMonth = fixture.observeGoals(today = sampleToday).first().single()
        assertFalse(afterThisMonth.needsContributionThisMonth)
        assertEquals(BigDecimal("10000.00"), afterThisMonth.savedAmount)
        assertEquals(BigDecimal("10000.00"), afterThisMonth.remainingAmount)
        assertEquals(50, afterThisMonth.progressPercent)
        assertEquals(LocalDate(2026, 4, 12), afterThisMonth.contributions.first().date)
    }

    @Test
    fun rejectsNonPositiveContributionAndInactiveGoal() = runTest {
        val fixture = createFixture()
        val goalId = assertIs<DomainResult.Success<Long>>(
            fixture.saveGoal(SavingsGoal(name = "Reserva", targetAmount = BigDecimal("10000.00"))),
        ).value

        val zeroResult = fixture.recordContribution(
            GoalContribution(goalId = goalId, date = sampleToday, amount = BigDecimal.ZERO),
        )
        assertEquals(DomainResult.Failure(DomainError.NonPositiveAmount), zeroResult)

        fixture.deactivateGoal(goalId)
        val inactiveResult = fixture.recordContribution(
            GoalContribution(
                goalId = goalId,
                date = sampleToday,
                amount = BigDecimal("500.00"),
            ),
        )
        assertEquals(DomainResult.Failure(DomainError.GoalInactive), inactiveResult)
    }

    @Test
    fun computesLocalPlanWithTargetDateAndWithoutTargetDate() = runTest {
        val fixture = createFixture()
        fixture.preferencesRepository.updateMonthlyIncome(BigDecimal("10000.00"))
        fixture.preferencesRepository.updateUsdExchangeRate(
            rate = BigDecimal("20.00"),
            updatedAt = Instant.parse("2026-04-15T12:00:00Z"),
        )

        val deadlineGoalId = assertIs<DomainResult.Success<Long>>(
            fixture.saveGoal(
                SavingsGoal(
                    name = "Vacaciones",
                    targetAmount = BigDecimal("12000.00"),
                    targetDate = LocalDate(2026, 8, 15),
                ),
            ),
        ).value
        val openGoalId = assertIs<DomainResult.Success<Long>>(
            fixture.saveGoal(
                SavingsGoal(
                    name = "Fondo retiro",
                    targetAmount = BigDecimal("25000.00"),
                    targetDate = null,
                ),
            ),
        ).value

        val progressById = fixture.observeGoals(today = sampleToday).first().associateBy { it.goal.id }

        val deadlinePlan = progressById.getValue(deadlineGoalId).plan
        assertEquals(BigDecimal("3000.00"), deadlinePlan.suggestedMonthlyContribution)
        assertEquals(4, deadlinePlan.estimatedMonthsToGoal)
        assertEquals(true, deadlinePlan.fitsViableSavings)
        assertEquals(BigDecimal("10000.00"), deadlinePlan.localViableSavingsMxn)

        val openPlan = progressById.getValue(openGoalId).plan
        assertEquals(BigDecimal("10000.00"), openPlan.suggestedMonthlyContribution)
        assertEquals(3, openPlan.estimatedMonthsToGoal)
        assertEquals(true, openPlan.fitsViableSavings)
    }

    @Test
    fun handlesUnconfiguredIncomeForDeadlineAndOpenEndedGoals() = runTest {
        val fixture = createFixture()
        val deadlineGoalId = assertIs<DomainResult.Success<Long>>(
            fixture.saveGoal(
                SavingsGoal(
                    name = "Curso",
                    targetAmount = BigDecimal("6000.00"),
                    targetDate = LocalDate(2026, 7, 15),
                ),
            ),
        ).value
        val openGoalId = assertIs<DomainResult.Success<Long>>(
            fixture.saveGoal(
                SavingsGoal(
                    name = "Emergencias",
                    targetAmount = BigDecimal("15000.00"),
                ),
            ),
        ).value

        val progressById = fixture.observeGoals(today = sampleToday).first().associateBy { it.goal.id }

        val deadlinePlan = progressById.getValue(deadlineGoalId).plan
        assertEquals(BigDecimal("2000.00"), deadlinePlan.suggestedMonthlyContribution)
        assertEquals(3, deadlinePlan.estimatedMonthsToGoal)
        assertNull(deadlinePlan.fitsViableSavings)

        val openPlan = progressById.getValue(openGoalId).plan
        assertNull(openPlan.suggestedMonthlyContribution)
        assertNull(openPlan.estimatedMonthsToGoal)
        assertNull(openPlan.fitsViableSavings)
    }

    private fun createFixture(): Fixture {
        val accountRepository = FakeAccountRepository()
        val categoryRepository = FakeCategoryRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository)
        val preferencesRepository = FakePreferencesRepository()
        val goalRepository = FakeSavingsGoalRepository()
        val generateSavingsSuggestions = GenerateSavingsSuggestionsUseCase(
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            transactionRepository = transactionRepository,
            preferencesRepository = preferencesRepository,
        )
        return Fixture(
            preferencesRepository = preferencesRepository,
            goalRepository = goalRepository,
            saveGoal = SaveSavingsGoalUseCase(goalRepository),
            deactivateGoal = DeactivateSavingsGoalUseCase(goalRepository),
            recordContribution = RecordGoalContributionUseCase(goalRepository),
            observeGoals = ObserveSavingsGoalsUseCase(
                savingsGoalRepository = goalRepository,
                generateSavingsSuggestionsUseCase = generateSavingsSuggestions,
                preferencesRepository = preferencesRepository,
            ),
        )
    }

    private class Fixture(
        val preferencesRepository: FakePreferencesRepository,
        val goalRepository: FakeSavingsGoalRepository,
        val saveGoal: SaveSavingsGoalUseCase,
        val deactivateGoal: DeactivateSavingsGoalUseCase,
        val recordContribution: RecordGoalContributionUseCase,
        val observeGoals: ObserveSavingsGoalsUseCase,
    )
}
