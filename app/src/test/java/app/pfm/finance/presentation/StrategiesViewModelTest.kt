package app.pfm.finance.presentation

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.FakeAccountRepository
import app.pfm.finance.domain.FakeCategoryRepository
import app.pfm.finance.domain.FakeEducationalReaderRepository
import app.pfm.finance.domain.FakePreferencesRepository
import app.pfm.finance.domain.FakeTransactionRepository
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.ClosedEducationalCatalog
import app.pfm.finance.domain.model.DebtStrategy
import app.pfm.finance.domain.model.EducationalArticle
import app.pfm.finance.domain.model.EducationalReadResult
import app.pfm.finance.domain.model.OnlineErrorReason
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.usecase.GenerateSavingsSuggestionsUseCase
import app.pfm.finance.domain.usecase.GetDebtPaymentRecommendationsUseCase
import app.pfm.finance.domain.usecase.GetEducationalSourcesUseCase
import app.pfm.finance.domain.usecase.ReadEducationalSourceUseCase
import app.pfm.finance.presentation.recommendations.EducationalReaderUiState
import app.pfm.finance.presentation.recommendations.StrategiesViewModel
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.testng.annotations.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StrategiesViewModelTest : MainDispatcherRule() {
    @Test
    fun defaultsToAvalancheAndSwitchesToSnowballOrdering() = runTest(dispatcher) {
        val env = TestEnv()
        seedDebtAccounts(env.accountRepository)

        val viewModel = env.createViewModel()
        val avalancheState = viewModel.state.first { !it.isLoading }

        assertFalse(avalancheState.isLoading)
        assertEquals(DebtStrategy.AVALANCHE, avalancheState.selectedStrategy)
        assertEquals(
            listOf("Tarjeta Alta", "Prestamo Medio", "Tarjeta Sin Tasa"),
            avalancheState.debtRecommendations.map { it.account.alias },
        )
        assertEquals(listOf(1, 2, 3), avalancheState.debtRecommendations.map { it.rank })

        viewModel.onSelectStrategy(DebtStrategy.SNOWBALL)
        val snowballState = viewModel.state.first {
            !it.isLoading && it.selectedStrategy == DebtStrategy.SNOWBALL
        }

        assertEquals(DebtStrategy.SNOWBALL, snowballState.selectedStrategy)
        assertEquals(
            listOf("Tarjeta Sin Tasa", "Tarjeta Alta", "Prestamo Medio"),
            snowballState.debtRecommendations.map { it.account.alias },
        )
        assertEquals(listOf(1, 2, 3), snowballState.debtRecommendations.map { it.rank })
    }

    @Test
    fun computesSavingsSummaryExcludingTransfersAndRankingCategories() = runTest(dispatcher) {
        val env = TestEnv()
        env.preferencesRepository.updateMonthlyIncome(BigDecimal("20000.00"))
        val accounts = seedSavingsAccounts(env.accountRepository)
        val categories = seedCategories(env.categoryRepository)
        seedMonthMovements(env.transactionRepository, accounts, categories)

        val viewModel = env.createViewModel()
        val state = viewModel.state.first { !it.isLoading }

        val summary = assertNotNull(state.savingsSummary)
        assertTrue(summary.isIncomeConfigured)
        assertEquals(BigDecimal("20000.00"), summary.monthlyIncomeMxn)
        assertEquals(BigDecimal("8000.00"), summary.monthlyExpensesMxn)
        assertEquals(BigDecimal("2000.00"), summary.totalMinimumPaymentsMxn)
        assertEquals(BigDecimal("10000.00"), summary.viableSavingsMxn)
        assertEquals(2, summary.topExpenseCategories.size)
        assertEquals("Vivienda", summary.topExpenseCategories[0].categoryName)
        assertEquals(BigDecimal("6000.00"), summary.topExpenseCategories[0].amountMxn)
        assertEquals(75, summary.topExpenseCategories[0].sharePercent)
        assertEquals("Comida", summary.topExpenseCategories[1].categoryName)
        assertEquals(BigDecimal("2000.00"), summary.topExpenseCategories[1].amountMxn)
        assertEquals(25, summary.topExpenseCategories[1].sharePercent)
    }

    @Test
    fun emitsEmptyDebtsAndUnconfiguredIncomeWhenNoDataExists() = runTest(dispatcher) {
        val env = TestEnv()
        val viewModel = env.createViewModel()
        val state = viewModel.state.first { !it.isLoading }

        assertFalse(state.isLoading)
        assertTrue(state.debtRecommendations.isEmpty())
        val summary = assertNotNull(state.savingsSummary)
        assertFalse(summary.isIncomeConfigured)
        assertEquals(BigDecimal("0.00"), summary.monthlyIncomeMxn)
        assertEquals(BigDecimal("0.00"), summary.monthlyExpensesMxn)
        assertEquals(BigDecimal("0.00"), summary.totalMinimumPaymentsMxn)
        assertEquals(BigDecimal("0.00"), summary.viableSavingsMxn)
        assertTrue(summary.topExpenseCategories.isEmpty())
    }

    @Test
    fun emitsClosedCatalogEducationalSourcesOnInitialState() = runTest(dispatcher) {
        val env = TestEnv()
        val viewModel = env.createViewModel()

        assertEquals(ClosedEducationalCatalog.sources, viewModel.state.value.educationalSources)
        assertEquals(EducationalReaderUiState.Closed, viewModel.state.value.readerState)

        val loadedState = viewModel.state.first { !it.isLoading }
        assertEquals(ClosedEducationalCatalog.sources, loadedState.educationalSources)
        assertEquals(4, loadedState.educationalSources.size)
        assertEquals(EducationalReaderUiState.Closed, loadedState.readerState)
    }

    @Test
    fun openEducationalSourceSuccessTransitionsToContent() = runTest(dispatcher) {
        val source = ClosedEducationalCatalog.sources.first()
        val expectedArticle = EducationalArticle(
            sourceId = source.id,
            url = source.url,
            publisher = source.publisher,
            title = "Presupuesto personal",
            excerpt = "Texto educativo de ejemplo.",
            fetchedAt = Instant.fromEpochMilliseconds(1_776_211_200_000L),
        )
        val env = TestEnv().apply {
            educationalReaderRepository.nextResult = EducationalReadResult.Success(expectedArticle)
        }
        val viewModel = env.createViewModel()

        viewModel.onOpenEducationalSource(source)
        val state = viewModel.state.first { it.readerState is EducationalReaderUiState.Content }

        assertEquals(
            EducationalReaderUiState.Content(source = source, article = expectedArticle),
            state.readerState,
        )
        assertEquals(1, env.educationalReaderRepository.readCount)
    }

    @Test
    fun openEducationalSourceFailureRetriesAndClosesReader() = runTest(dispatcher) {
        val source = ClosedEducationalCatalog.sources.last()
        val expectedArticle = EducationalArticle(
            sourceId = source.id,
            url = source.url,
            publisher = source.publisher,
            title = "Debt management",
            excerpt = "Readable educational excerpt.",
            fetchedAt = Instant.fromEpochMilliseconds(1_776_211_200_000L),
        )
        val env = TestEnv().apply {
            educationalReaderRepository.nextResult =
                EducationalReadResult.Failure(OnlineErrorReason.NETWORK)
        }
        val viewModel = env.createViewModel()

        viewModel.onOpenEducationalSource(source)
        val errorState = viewModel.state.first { it.readerState is EducationalReaderUiState.Error }
        assertEquals(
            EducationalReaderUiState.Error(source = source, reason = OnlineErrorReason.NETWORK),
            errorState.readerState,
        )
        assertEquals(1, env.educationalReaderRepository.readCount)

        env.educationalReaderRepository.nextResult = EducationalReadResult.Success(expectedArticle)
        viewModel.onRetryEducationalSource()
        val retriedState = viewModel.state.first { it.readerState is EducationalReaderUiState.Content }
        assertEquals(
            EducationalReaderUiState.Content(source = source, article = expectedArticle),
            retriedState.readerState,
        )
        assertEquals(2, env.educationalReaderRepository.readCount)

        viewModel.onCloseEducationalReader()
        val closedState = viewModel.state.first { it.readerState is EducationalReaderUiState.Closed }
        assertEquals(EducationalReaderUiState.Closed, closedState.readerState)
    }

    private suspend fun seedDebtAccounts(repository: FakeAccountRepository) {
        repository.save(
            Account(
                name = "Banco A Credito",
                alias = "Tarjeta Alta",
                type = AccountType.CREDIT_CARD,
                currency = CurrencyCode.MXN,
                lastFourDigits = "1111",
                initialDebt = BigDecimal("8000.00"),
                currentDebt = BigDecimal("8000.00"),
                minimumMonthlyPayment = BigDecimal("800.00"),
                annualInterestRate = BigDecimal("48.00"),
            ),
        )
        repository.save(
            Account(
                name = "Banco B Prestamo",
                alias = "Prestamo Medio",
                type = AccountType.LOAN,
                currency = CurrencyCode.MXN,
                initialDebt = BigDecimal("12000.00"),
                currentDebt = BigDecimal("12000.00"),
                minimumMonthlyPayment = BigDecimal("1200.00"),
                annualInterestRate = BigDecimal("18.00"),
            ),
        )
        repository.save(
            Account(
                name = "Tarjeta Tienda",
                alias = "Tarjeta Sin Tasa",
                type = AccountType.CREDIT_CARD,
                currency = CurrencyCode.MXN,
                lastFourDigits = "2222",
                initialDebt = BigDecimal("3500.00"),
                currentDebt = BigDecimal("3500.00"),
                minimumMonthlyPayment = BigDecimal("400.00"),
                annualInterestRate = null,
            ),
        )
    }

    private suspend fun seedSavingsAccounts(repository: FakeAccountRepository): SeededAccounts {
        val debit = Account(
            name = "Nomina",
            alias = "Nomina",
            type = AccountType.DEBIT,
            currency = CurrencyCode.MXN,
            lastFourDigits = "1234",
            initialBalance = BigDecimal("25000.00"),
            currentBalance = BigDecimal("25000.00"),
        )
        val credit = Account(
            name = "Credito",
            alias = "Credito",
            type = AccountType.CREDIT_CARD,
            currency = CurrencyCode.MXN,
            lastFourDigits = "5678",
            initialDebt = BigDecimal("10000.00"),
            currentDebt = BigDecimal("10000.00"),
            minimumMonthlyPayment = BigDecimal("2000.00"),
            annualInterestRate = BigDecimal("36.00"),
        )
        val savedDebit = debit.copy(id = repository.save(debit))
        val savedCredit = credit.copy(id = repository.save(credit))
        return SeededAccounts(debit = savedDebit, credit = savedCredit)
    }

    private suspend fun seedCategories(repository: FakeCategoryRepository): SeededCategories {
        val housingId = repository.save(
            Category(name = "Vivienda", type = CategoryType.EXPENSE, iconName = "home"),
        )
        val foodId = repository.save(
            Category(name = "Comida", type = CategoryType.EXPENSE, iconName = "food"),
        )
        val transferId = repository.save(
            Category(name = "Traspasos", type = CategoryType.EXPENSE, iconName = "swap"),
        )
        return SeededCategories(housingId = housingId, foodId = foodId, transferId = transferId)
    }

    private suspend fun seedMonthMovements(
        repository: FakeTransactionRepository,
        accounts: SeededAccounts,
        categories: SeededCategories,
    ) {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        repository.recordTransaction(
            transaction = Transaction(
                date = today,
                accountId = accounts.debit.id,
                categoryId = categories.housingId,
                concept = "Renta",
                amount = BigDecimal("6000.00"),
                type = TransactionType.EXPENSE,
            ),
            updatedSource = accounts.debit,
            updatedTarget = null,
        )
        repository.recordTransaction(
            transaction = Transaction(
                date = today,
                accountId = accounts.debit.id,
                categoryId = categories.foodId,
                concept = "Despensa",
                amount = BigDecimal("2000.00"),
                type = TransactionType.EXPENSE,
            ),
            updatedSource = accounts.debit,
            updatedTarget = null,
        )
        repository.recordTransaction(
            transaction = Transaction(
                date = today,
                accountId = accounts.debit.id,
                targetAccountId = accounts.credit.id,
                categoryId = categories.transferId,
                concept = "Pago tarjeta",
                amount = BigDecimal("3000.00"),
                type = TransactionType.TRANSFER,
            ),
            updatedSource = accounts.debit,
            updatedTarget = accounts.credit,
        )
    }

    private class TestEnv {
        val accountRepository = FakeAccountRepository()
        val categoryRepository = FakeCategoryRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository)
        val preferencesRepository = FakePreferencesRepository()
        val educationalReaderRepository = FakeEducationalReaderRepository()

        fun createViewModel(): StrategiesViewModel = StrategiesViewModel(
            getDebtPaymentRecommendationsUseCase = GetDebtPaymentRecommendationsUseCase(
                accountRepository = accountRepository,
                preferencesRepository = preferencesRepository,
            ),
            generateSavingsSuggestionsUseCase = GenerateSavingsSuggestionsUseCase(
                accountRepository = accountRepository,
                categoryRepository = categoryRepository,
                transactionRepository = transactionRepository,
                preferencesRepository = preferencesRepository,
            ),
            getEducationalSourcesUseCase = GetEducationalSourcesUseCase(),
            readEducationalSourceUseCase = ReadEducationalSourceUseCase(
                educationalReaderRepository = educationalReaderRepository,
            ),
        )
    }

    private data class SeededAccounts(
        val debit: Account,
        val credit: Account,
    )

    private data class SeededCategories(
        val housingId: Long,
        val foodId: Long,
        val transferId: Long,
    )
}
