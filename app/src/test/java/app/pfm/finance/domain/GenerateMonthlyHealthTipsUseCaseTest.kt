package app.pfm.finance.domain

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategorySpending
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.HealthTipSeverity
import app.pfm.finance.domain.model.MonthlyHealthTip
import app.pfm.finance.domain.model.ReportPeriod
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.usecase.GenerateMonthlyHealthTipsUseCase
import app.pfm.finance.domain.usecase.ObserveFinancialReportUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class GenerateMonthlyHealthTipsUseCaseTest {
    private val useCase = GenerateMonthlyHealthTipsUseCase()

    @Test
    fun returnsNoMonthlyMovementsWhenIncomeAndExpenseAreZero() {
        val tips = useCase(
            totalIncomeMxn = BigDecimal("0.00"),
            totalExpenseMxn = BigDecimal("0.00"),
            totalLiquidityMxn = BigDecimal("5000.00"),
            totalDebtMxn = BigDecimal("0.00"),
            expenseByCategory = emptyList(),
            activeGoalsCount = 1,
        )

        assertEquals(listOf(MonthlyHealthTip.NoMonthlyMovements), tips)
        assertEquals(HealthTipSeverity.ADVISORY, tips.single().severity)
    }

    @Test
    fun emitsDeficitHighConcentrationAndHighDebtWarnings() {
        val tips = useCase(
            totalIncomeMxn = BigDecimal("5000.00"),
            totalExpenseMxn = BigDecimal("7000.00"),
            totalLiquidityMxn = BigDecimal("3000.00"),
            totalDebtMxn = BigDecimal("8000.00"),
            expenseByCategory = listOf(
                CategorySpending(1L, "Renta", BigDecimal("4200.00"), 60),
                CategorySpending(2L, "Comida", BigDecimal("2800.00"), 40),
            ),
            activeGoalsCount = 0,
        )

        val deficit = assertIs<MonthlyHealthTip.DeficitSpending>(tips[0])
        assertEquals(BigDecimal("2000.00"), deficit.deficitMxn)
        assertEquals("Renta", deficit.topCategoryName)
        assertEquals(60, deficit.topCategorySharePercent)
        assertEquals(HealthTipSeverity.WARNING, deficit.severity)

        val concentration = assertIs<MonthlyHealthTip.HighCategoryConcentration>(tips[1])
        assertEquals("Renta", concentration.categoryName)
        assertEquals(60, concentration.sharePercent)

        val debtLoad = assertIs<MonthlyHealthTip.HighDebtLoad>(tips[2])
        assertEquals(BigDecimal("8000.00"), debtLoad.debtMxn)
        assertEquals(BigDecimal("3000.00"), debtLoad.liquidityMxn)
    }

    @Test
    fun emitsLowSavingsRateWhenSurplusIsBelowTwentyPercent() {
        val tips = useCase(
            totalIncomeMxn = BigDecimal("10000.00"),
            totalExpenseMxn = BigDecimal("9000.00"),
            totalLiquidityMxn = BigDecimal("10000.00"),
            totalDebtMxn = BigDecimal("1000.00"),
            expenseByCategory = listOf(
                CategorySpending(1L, "Comida", BigDecimal("3000.00"), 33),
            ),
            activeGoalsCount = 1,
        )

        val lowRate = assertIs<MonthlyHealthTip.LowSavingsRate>(tips.single())
        assertEquals(10, lowRate.currentRatePercent)
        assertEquals(BigDecimal("2000.00"), lowRate.suggestedSavingsMxn)
        assertEquals(HealthTipSeverity.ADVISORY, lowRate.severity)
    }

    @Test
    fun emitsSurplusForGoalsAndStrongHealthWhenSavingsRateIsHealthy() {
        val tips = useCase(
            totalIncomeMxn = BigDecimal("10000.00"),
            totalExpenseMxn = BigDecimal("6000.00"),
            totalLiquidityMxn = BigDecimal("20000.00"),
            totalDebtMxn = BigDecimal("0.00"),
            expenseByCategory = listOf(
                CategorySpending(1L, "Comida", BigDecimal("2000.00"), 33),
            ),
            activeGoalsCount = 2,
        )

        val surplus = assertIs<MonthlyHealthTip.HealthySurplusForGoals>(tips[0])
        assertEquals(BigDecimal("4000.00"), surplus.surplusMxn)
        assertEquals(2, surplus.activeGoalsCount)
        assertEquals(HealthTipSeverity.POSITIVE, surplus.severity)

        val strong = assertIs<MonthlyHealthTip.StrongFinancialHealth>(tips[1])
        assertEquals(40, strong.savingsRatePercent)
        assertEquals(HealthTipSeverity.POSITIVE, strong.severity)
    }

    @Test
    fun financialReportIncludesHealthTipsOnlyForMonthlyPeriod() = runTest {
        val accountRepo = FakeAccountRepository()
        val categoryRepo = FakeCategoryRepository()
        val txRepo = FakeTransactionRepository(accountRepo)
        val prefsRepo = FakePreferencesRepository()
        val goalRepo = FakeSavingsGoalRepository()

        val debitId = accountRepo.save(
            Account(
                name = "Debito",
                alias = "Debito",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                currentBalance = BigDecimal("15000.00"),
            ),
        )
        val debit = accountRepo.getById(debitId)!!
        val incomeCatId = categoryRepo.save(Category(name = "Nomina", iconName = "work", type = CategoryType.INCOME))
        val foodCatId = categoryRepo.save(Category(name = "Comida", iconName = "food", type = CategoryType.EXPENSE))
        goalRepo.upsertGoal(SavingsGoal(name = "Fondo", targetAmount = BigDecimal("10000.00")))

        txRepo.recordTransaction(
            transaction = Transaction(
                date = LocalDate(2026, 5, 1),
                accountId = debit.id,
                categoryId = incomeCatId,
                concept = "Salario",
                amount = BigDecimal("10000.00"),
                type = TransactionType.INCOME,
            ),
            updatedSource = debit,
            updatedTarget = null,
        )
        txRepo.recordTransaction(
            transaction = Transaction(
                date = LocalDate(2026, 5, 10),
                accountId = debit.id,
                categoryId = foodCatId,
                concept = "Super",
                amount = BigDecimal("2000.00"),
                type = TransactionType.EXPENSE,
            ),
            updatedSource = debit,
            updatedTarget = null,
        )

        val reportUseCase = ObserveFinancialReportUseCase(
            accountRepository = accountRepo,
            categoryRepository = categoryRepo,
            transactionRepository = txRepo,
            preferencesRepository = prefsRepo,
            savingsGoalRepository = goalRepo,
            generateMonthlyHealthTipsUseCase = useCase,
        )

        val monthly = reportUseCase(ReportPeriod.Monthly(2026, 5)).first()
        assertTrue(monthly.healthTips.isNotEmpty())
        assertTrue(monthly.healthTips.any { it is MonthlyHealthTip.HealthySurplusForGoals })

        val annual = reportUseCase(ReportPeriod.Annual(2026)).first()
        assertTrue(annual.healthTips.isEmpty())
    }
}
