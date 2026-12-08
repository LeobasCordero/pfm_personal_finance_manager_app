package app.pfm.finance.presentation

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.FakeAccountRepository
import app.pfm.finance.domain.FakeCategoryRepository
import app.pfm.finance.domain.FakePreferencesRepository
import app.pfm.finance.domain.FakeSavingsGoalRepository
import app.pfm.finance.domain.FakeTransactionRepository
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.GoalKind
import app.pfm.finance.domain.usecase.DeactivateSavingsGoalUseCase
import app.pfm.finance.domain.usecase.GenerateSavingsSuggestionsUseCase
import app.pfm.finance.domain.usecase.ObserveSavingsGoalsUseCase
import app.pfm.finance.domain.usecase.RecordGoalContributionUseCase
import app.pfm.finance.domain.usecase.SaveSavingsGoalUseCase
import app.pfm.finance.presentation.goals.GoalsFeedback
import app.pfm.finance.presentation.goals.GoalsViewModel
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.testng.annotations.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GoalsViewModelTest : MainDispatcherRule() {
    @Test
    fun creatingValidGoalPopulatesGoalsWithReminderAndLocalPlan() = runTest(dispatcher) {
        val env = createEnvironment()
        env.preferencesRepository.updateMonthlyIncome(BigDecimal("10000.00"))
        advanceUntilIdle()

        env.viewModel.onNameChange("Fondo de emergencia")
        env.viewModel.onPurposeChange("Respaldo para seis meses")
        env.viewModel.onCurrencyChange(CurrencyCode.MXN)
        env.viewModel.onTargetAmountChange("20000.00")
        env.viewModel.onSaveGoal()
        advanceUntilIdle()

        val state = env.viewModel.state.value
        assertEquals(GoalsFeedback.GoalSaved, state.feedback)
        assertEquals(1, state.goals.size)
        val progress = state.goals.single()
        assertEquals("Fondo de emergencia", progress.goal.name)
        assertEquals("Respaldo para seis meses", progress.goal.purpose)
        assertTrue(progress.needsContributionThisMonth)
        assertEquals(1, state.pendingReminderCount)
        assertNotNull(progress.plan.suggestedMonthlyContribution)
        assertEquals(BigDecimal("10000.00"), progress.plan.suggestedMonthlyContribution)
        assertEquals(2, progress.plan.estimatedMonthsToGoal)
        assertEquals(true, progress.plan.fitsViableSavings)
    }

    @Test
    fun recordingContributionInCurrentMonthUpdatesProgressAndClearsReminder() = runTest(dispatcher) {
        val env = createEnvironment()
        advanceUntilIdle()

        env.viewModel.onNameChange("Laptop")
        env.viewModel.onTargetAmountChange("10000.00")
        env.viewModel.onSaveGoal()
        advanceUntilIdle()

        val goalId = env.viewModel.state.value.goals.single().goal.id
        val todayIso = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()

        env.viewModel.onStartContribution(goalId)
        env.viewModel.onContributionDateChange(todayIso)
        env.viewModel.onContributionAmountChange("2500.00")
        env.viewModel.onContributionNoteChange("Abono quincena")
        env.viewModel.onSaveContribution()
        advanceUntilIdle()

        val state = env.viewModel.state.value
        assertEquals(GoalsFeedback.ContributionRecorded, state.feedback)
        val progress = state.goals.single()
        assertEquals(BigDecimal("2500.00"), progress.savedAmount)
        assertEquals(BigDecimal("7500.00"), progress.remainingAmount)
        assertEquals(25, progress.progressPercent)
        assertFalse(progress.needsContributionThisMonth)
        assertEquals(0, state.pendingReminderCount)
        assertEquals(1, progress.contributions.size)
        assertEquals("Abono quincena", progress.contributions.single().note)
    }

    @Test
    fun deactivatingGoalRemovesFromActiveListWhilePreservingContributionHistory() = runTest(dispatcher) {
        val env = createEnvironment()
        advanceUntilIdle()

        env.viewModel.onNameChange("Viaje")
        env.viewModel.onTargetAmountChange("5000.00")
        env.viewModel.onSaveGoal()
        advanceUntilIdle()

        val goalId = env.viewModel.state.value.goals.single().goal.id
        env.viewModel.onStartContribution(goalId)
        env.viewModel.onContributionAmountChange("1000.00")
        env.viewModel.onSaveContribution()
        advanceUntilIdle()

        env.viewModel.onDeactivateGoal(goalId)
        advanceUntilIdle()

        assertEquals(GoalsFeedback.GoalDeactivated, env.viewModel.state.value.feedback)
        assertTrue(env.viewModel.state.value.goals.isEmpty())
        val allGoals = env.goalRepository.observeAllGoals().first()
        assertEquals(1, allGoals.size)
        assertFalse(allGoals.single().isActive)
        val allContributions = env.goalRepository.observeAllContributions().first()
        assertEquals(1, allContributions.size)
        assertEquals(BigDecimal("1000.00"), allContributions.single().amount)
    }

    @Test
    fun invalidTargetDateOrZeroAmountSetsErrorFeedbackWithoutSaving() = runTest(dispatcher) {
        val env = createEnvironment()
        advanceUntilIdle()

        env.viewModel.onNameChange("Meta invalida")
        env.viewModel.onTargetAmountChange("5000.00")
        env.viewModel.onTargetDateChange("2026-99-99")
        env.viewModel.onSaveGoal()
        advanceUntilIdle()

        assertEquals(GoalsFeedback.InvalidDate, env.viewModel.state.value.feedback)
        assertTrue(env.viewModel.state.value.goals.isEmpty())

        env.viewModel.onTargetDateChange("")
        env.viewModel.onTargetAmountChange("0")
        env.viewModel.onSaveGoal()
        advanceUntilIdle()

        assertEquals(
            GoalsFeedback.Error(DomainError.NonPositiveAmount),
            env.viewModel.state.value.feedback,
        )
        assertTrue(env.viewModel.state.value.goals.isEmpty())
    }

    @Test
    fun creatingSavingsWithoutTargetAmountOrDateSucceedsAndPopulatesSavingsItems() = runTest(dispatcher) {
        val env = createEnvironment()
        advanceUntilIdle()

        env.viewModel.onKindChange(GoalKind.SAVINGS)
        env.viewModel.onNameChange("Ahorro libre")
        env.viewModel.onCurrencyChange(CurrencyCode.USD)
        env.viewModel.onSaveGoal()
        advanceUntilIdle()

        val state = env.viewModel.state.value
        assertEquals(GoalsFeedback.GoalSaved, state.feedback)
        assertTrue(state.goalItems.isEmpty())
        assertEquals(1, state.savingsItems.size)
        val saved = state.savingsItems.single().goal
        assertEquals(GoalKind.SAVINGS, saved.kind)
        assertEquals(BigDecimal.ZERO, saved.targetAmount)
        assertEquals(null, saved.targetDate)
    }

    @Test
    fun contributionSupportsCurrencySelectionAccountOriginAndPreferredPreview() = runTest(dispatcher) {
        val env = createEnvironment()
        val accountId = env.accountRepository.save(
            Account(
                name = "Banco Principal",
                alias = "Nomina",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                currentBalance = BigDecimal("10000.00"),
            ),
        )
        advanceUntilIdle()

        env.viewModel.onNameChange("Viaje Japon")
        env.viewModel.onTargetAmountChange("15000.00")
        env.viewModel.onSaveGoal()
        advanceUntilIdle()

        val goalId = env.viewModel.state.value.goals.single().goal.id
        env.viewModel.onStartContribution(goalId)
        assertEquals(accountId, env.viewModel.state.value.contributionAccountId)

        env.viewModel.onContributionCurrencyChange(CurrencyCode.USD)
        env.viewModel.onContributionAmountChange("100.00")
        assertEquals(BigDecimal("2000.00"), env.viewModel.state.value.contributionPreferredPreview)

        env.viewModel.onSaveContribution()
        advanceUntilIdle()

        val state = env.viewModel.state.value
        assertEquals(GoalsFeedback.ContributionRecorded, state.feedback)
        val recorded = state.goals.single().contributions.single()
        assertEquals(CurrencyCode.USD, recorded.currency)
        assertEquals(accountId, recorded.accountId)
        assertEquals(BigDecimal("100.00"), recorded.amount)
    }

    private fun createEnvironment(): TestEnv {
        val accountRepository = FakeAccountRepository()
        val categoryRepository = FakeCategoryRepository()
        val goalRepository = FakeSavingsGoalRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository, goalRepository)
        val preferencesRepository = FakePreferencesRepository()
        val savingsSuggestions = GenerateSavingsSuggestionsUseCase(
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            transactionRepository = transactionRepository,
            preferencesRepository = preferencesRepository,
        )
        val observeGoals = ObserveSavingsGoalsUseCase(
            savingsGoalRepository = goalRepository,
            generateSavingsSuggestionsUseCase = savingsSuggestions,
            preferencesRepository = preferencesRepository,
        )
        val recordContribution = RecordGoalContributionUseCase(
            savingsGoalRepository = goalRepository,
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            transactionRepository = transactionRepository,
            preferencesRepository = preferencesRepository,
        )
        val viewModel = GoalsViewModel(
            observeSavingsGoalsUseCase = observeGoals,
            saveSavingsGoalUseCase = SaveSavingsGoalUseCase(goalRepository),
            deactivateSavingsGoalUseCase = DeactivateSavingsGoalUseCase(goalRepository),
            recordGoalContributionUseCase = recordContribution,
            accountRepository = accountRepository,
            preferencesRepository = preferencesRepository,
        )
        return TestEnv(
            accountRepository = accountRepository,
            goalRepository = goalRepository,
            preferencesRepository = preferencesRepository,
            viewModel = viewModel,
        )
    }

    private data class TestEnv(
        val accountRepository: FakeAccountRepository,
        val goalRepository: FakeSavingsGoalRepository,
        val preferencesRepository: FakePreferencesRepository,
        val viewModel: GoalsViewModel,
    )
}
