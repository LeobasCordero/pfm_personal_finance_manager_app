package app.pfm.finance.domain

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.usecase.CheckMonthRolloverUseCase
import app.pfm.finance.domain.usecase.EvaluateDueRemindersUseCase
import app.pfm.finance.domain.usecase.UpdatePreferencesUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class EvaluateDueRemindersUseCaseTest {

    @Test
    fun activeCardWithDebtWithinLeadDaysIsIncludedWithExactDaysUntilDue() = runTest {
        val fixture = createFixture()
        val today = LocalDate(2026, 4, 15)
        fixture.preferencesRepository.updateLastReconciledMonth(YearMonthKey(2026, 4))
        fixture.preferencesRepository.updateReminderSettings(
            enabled = true,
            leadDays = 3,
            hour = 9,
            minute = 0,
        )
        val cardId = fixture.accountRepository.save(
            Account(
                name = "Visa Oro",
                alias = "Principal",
                type = AccountType.CREDIT_CARD,
                currency = CurrencyCode.MXN,
                lastFourDigits = "4321",
                currentDebt = BigDecimal("2500.00"),
                paymentDueDay = 17,
            ),
        )

        val digest = fixture.evaluateUseCase(today)

        assertEquals(today, digest.evaluatedDate)
        assertEquals(1, digest.duePayments.size)
        val reminder = digest.duePayments.first()
        assertEquals(cardId, reminder.accountId)
        assertEquals("Visa Oro", reminder.accountName)
        assertEquals(LocalDate(2026, 4, 17), reminder.dueDate)
        assertEquals(2, reminder.daysUntilDue)
        assertEquals(BigDecimal("2500.00"), reminder.debtAmount)
        assertEquals(CurrencyCode.MXN, reminder.currency)
        assertFalse(digest.monthRolloverPending)
        assertTrue(digest.hasAnyReminder)
    }

    @Test
    fun accountWithZeroDebtIsExcluded() = runTest {
        val fixture = createFixture()
        val today = LocalDate(2026, 4, 15)
        fixture.preferencesRepository.updateLastReconciledMonth(YearMonthKey(2026, 4))
        fixture.accountRepository.save(
            Account(
                name = "Tarjeta Limpia",
                alias = "Sin deuda",
                type = AccountType.CREDIT_CARD,
                currency = CurrencyCode.MXN,
                lastFourDigits = "1111",
                currentDebt = BigDecimal.ZERO,
                paymentDueDay = 16,
            ),
        )

        val digest = fixture.evaluateUseCase(today)

        assertTrue(digest.duePayments.isEmpty())
        assertFalse(digest.hasAnyReminder)
    }

    @Test
    fun crossesMonthAndYearBoundaryCorrectly() = runTest {
        val fixture = createFixture()
        val today = LocalDate(2026, 12, 30)
        fixture.preferencesRepository.updateLastReconciledMonth(YearMonthKey(2026, 12))
        fixture.preferencesRepository.updateReminderSettings(
            enabled = true,
            leadDays = 5,
            hour = 9,
            minute = 0,
        )
        fixture.accountRepository.save(
            Account(
                name = "Mastercard",
                alias = "Viajes",
                type = AccountType.CREDIT_CARD,
                currency = CurrencyCode.USD,
                lastFourDigits = "9999",
                currentDebt = BigDecimal("120.50"),
                paymentDueDay = 2,
            ),
        )

        val digest = fixture.evaluateUseCase(today)

        assertEquals(1, digest.duePayments.size)
        val reminder = digest.duePayments.first()
        assertEquals(LocalDate(2027, 1, 2), reminder.dueDate)
        assertEquals(3, reminder.daysUntilDue)
    }

    @Test
    fun countsOnlyIncompleteGoalsWithoutContributionThisMonth() = runTest {
        val fixture = createFixture()
        val today = LocalDate(2026, 4, 15)
        fixture.preferencesRepository.updateLastReconciledMonth(YearMonthKey(2026, 4))

        val pendingGoalId = fixture.savingsGoalRepository.upsertGoal(
            SavingsGoal(
                name = "Fondo emergencia",
                targetAmount = BigDecimal("10000.00"),
            ),
        )
        fixture.savingsGoalRepository.recordContribution(
            GoalContribution(
                goalId = pendingGoalId,
                date = LocalDate(2026, 3, 20),
                amount = BigDecimal("2000.00"),
            ),
        )

        val contributedThisMonthId = fixture.savingsGoalRepository.upsertGoal(
            SavingsGoal(
                name = "Vacaciones",
                targetAmount = BigDecimal("5000.00"),
            ),
        )
        fixture.savingsGoalRepository.recordContribution(
            GoalContribution(
                goalId = contributedThisMonthId,
                date = LocalDate(2026, 4, 5),
                amount = BigDecimal("500.00"),
            ),
        )

        val completedGoalId = fixture.savingsGoalRepository.upsertGoal(
            SavingsGoal(
                name = "Laptop",
                targetAmount = BigDecimal("3000.00"),
            ),
        )
        fixture.savingsGoalRepository.recordContribution(
            GoalContribution(
                goalId = completedGoalId,
                date = LocalDate(2026, 2, 10),
                amount = BigDecimal("3000.00"),
            ),
        )

        val digest = fixture.evaluateUseCase(today)

        assertEquals(1, digest.goalsNeedingContributionCount)
        assertTrue(digest.hasAnyReminder)
    }

    @Test
    fun updateReminderSettingsValidatesRangesAndPersistsValidValues() = runTest {
        val fixture = createFixture()

        assertEquals(
            DomainResult.Failure(DomainError.InvalidDayOfMonth(DomainField.REMINDER_LEAD_DAYS)),
            fixture.updatePreferencesUseCase.updateReminderSettings(
                enabled = true,
                leadDays = 31,
                hour = 9,
                minute = 0,
            ),
        )
        assertEquals(
            DomainResult.Failure(DomainError.InvalidDayOfMonth(DomainField.REMINDER_LEAD_DAYS)),
            fixture.updatePreferencesUseCase.updateReminderSettings(
                enabled = true,
                leadDays = -1,
                hour = 9,
                minute = 0,
            ),
        )
        assertEquals(
            DomainResult.Failure(DomainError.InvalidDayOfMonth(DomainField.REMINDER_TIME)),
            fixture.updatePreferencesUseCase.updateReminderSettings(
                enabled = true,
                leadDays = 3,
                hour = 24,
                minute = 0,
            ),
        )
        assertEquals(
            DomainResult.Failure(DomainError.InvalidDayOfMonth(DomainField.REMINDER_TIME)),
            fixture.updatePreferencesUseCase.updateReminderSettings(
                enabled = true,
                leadDays = 3,
                hour = 9,
                minute = 60,
            ),
        )

        val validResult = fixture.updatePreferencesUseCase.updateReminderSettings(
            enabled = false,
            leadDays = 5,
            hour = 18,
            minute = 30,
        )
        assertEquals(DomainResult.Success(Unit), validResult)
        val prefs = fixture.preferencesRepository.observePreferences().first()
        assertFalse(prefs.remindersEnabled)
        assertEquals(5, prefs.paymentReminderLeadDays)
        assertEquals(18, prefs.reminderHour)
        assertEquals(30, prefs.reminderMinute)
    }

    @Test
    fun updateBackupScheduleValidatesRangesAndPersistsValidValues() = runTest {
        val fixture = createFixture()

        assertEquals(
            DomainResult.Failure(DomainError.InvalidDayOfMonth(DomainField.BACKUP_TIME)),
            fixture.updatePreferencesUseCase.updateBackupSchedule(
                enabled = true,
                hour = 24,
                minute = 0,
            ),
        )
        assertEquals(
            DomainResult.Failure(DomainError.InvalidDayOfMonth(DomainField.BACKUP_TIME)),
            fixture.updatePreferencesUseCase.updateBackupSchedule(
                enabled = true,
                hour = 22,
                minute = 60,
            ),
        )

        val validResult = fixture.updatePreferencesUseCase.updateBackupSchedule(
            enabled = true,
            hour = 21,
            minute = 45,
        )
        assertEquals(DomainResult.Success(Unit), validResult)
        val prefs = fixture.preferencesRepository.observePreferences().first()
        assertTrue(prefs.backupScheduleEnabled)
        assertEquals(21, prefs.backupHour)
        assertEquals(45, prefs.backupMinute)
    }

    private fun createFixture(): Fixture {
        val accountRepository = FakeAccountRepository()
        val savingsGoalRepository = FakeSavingsGoalRepository()
        val preferencesRepository = FakePreferencesRepository()
        val checkMonthRolloverUseCase = CheckMonthRolloverUseCase(
            accountRepository = accountRepository,
            preferencesRepository = preferencesRepository,
        )
        val evaluateUseCase = EvaluateDueRemindersUseCase(
            accountRepository = accountRepository,
            savingsGoalRepository = savingsGoalRepository,
            preferencesRepository = preferencesRepository,
            checkMonthRolloverUseCase = checkMonthRolloverUseCase,
        )
        val updatePreferencesUseCase = UpdatePreferencesUseCase(
            preferencesRepository = preferencesRepository,
        )
        return Fixture(
            accountRepository = accountRepository,
            savingsGoalRepository = savingsGoalRepository,
            preferencesRepository = preferencesRepository,
            evaluateUseCase = evaluateUseCase,
            updatePreferencesUseCase = updatePreferencesUseCase,
        )
    }

    private class Fixture(
        val accountRepository: FakeAccountRepository,
        val savingsGoalRepository: FakeSavingsGoalRepository,
        val preferencesRepository: FakePreferencesRepository,
        val evaluateUseCase: EvaluateDueRemindersUseCase,
        val updatePreferencesUseCase: UpdatePreferencesUseCase,
    )
}
