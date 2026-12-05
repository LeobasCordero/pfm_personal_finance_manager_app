package app.pfm.finance.domain

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.DebtStrategy
import app.pfm.finance.domain.usecase.GetDebtPaymentRecommendationsUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import org.testng.annotations.Test

class GetDebtPaymentRecommendationsUseCaseTest {

    @Test
    fun avalancheOrdersByHighestRateThenMinimumPaymentThenDebt() = runTest {
        val fixture = createFixture()
        val unratedLowMin = fixture.saveLiability(
            alias = "Sin tasa menor minimo",
            type = AccountType.CREDIT_CARD,
            debt = "15000.00",
            minPayment = "500.00",
            annualRate = null,
        )
        val loan18 = fixture.saveLiability(
            alias = "Prestamo 18",
            type = AccountType.LOAN,
            debt = "20000.00",
            minPayment = "1500.00",
            annualRate = "18.00",
        )
        val card48 = fixture.saveLiability(
            alias = "TDC 48",
            type = AccountType.CREDIT_CARD,
            debt = "8000.00",
            minPayment = "900.00",
            annualRate = "48.00",
        )
        val unratedHighMin = fixture.saveLiability(
            alias = "Sin tasa mayor minimo",
            type = AccountType.MORTGAGE,
            debt = "9000.00",
            minPayment = "1200.00",
            annualRate = null,
        )

        val result = fixture.useCase(DebtStrategy.AVALANCHE).first()

        assertEquals(
            listOf(card48.id, loan18.id, unratedHighMin.id, unratedLowMin.id),
            result.map { it.account.id },
        )
        assertEquals(listOf(1, 2, 3, 4), result.map { it.rank })
    }

    @Test
    fun snowballOrdersByLowestDebtAndTieBreaksByHighestRate() = runTest {
        val fixture = createFixture()
        val largeDebt = fixture.saveLiability(
            alias = "Deuda grande",
            type = AccountType.LOAN,
            debt = "12000.00",
            annualRate = "24.00",
        )
        val tiedNoRate = fixture.saveLiability(
            alias = "Empate sin tasa",
            type = AccountType.CREDIT_CARD,
            debt = "3500.00",
            annualRate = null,
        )
        val tiedWithRate = fixture.saveLiability(
            alias = "Empate con tasa",
            type = AccountType.CREDIT_CARD,
            debt = "3500.00",
            annualRate = "36.00",
        )

        val result = fixture.useCase(DebtStrategy.SNOWBALL).first()

        assertEquals(
            listOf(tiedWithRate.id, tiedNoRate.id, largeDebt.id),
            result.map { it.account.id },
        )
        assertEquals(listOf(1, 2, 3), result.map { it.rank })
    }

    @Test
    fun convertsUsdLiabilityDebtAndMinimumPaymentToMxn() = runTest {
        val fixture = createFixture()
        fixture.setUsdRate("20.00")
        val mxnCard = fixture.saveLiability(
            alias = "TDC MXN",
            type = AccountType.CREDIT_CARD,
            debt = "5000.00",
            minPayment = "600.00",
        )
        val usdCard = fixture.saveLiability(
            alias = "TDC USD",
            type = AccountType.CREDIT_CARD,
            currency = CurrencyCode.USD,
            debt = "200.00",
            minPayment = "25.00",
        )

        val result = fixture.useCase(DebtStrategy.SNOWBALL).first()

        assertEquals(listOf(usdCard.id, mxnCard.id), result.map { it.account.id })
        assertEquals(BigDecimal("4000.00"), result.first().debtMxn)
        assertEquals(BigDecimal("500.00"), result.first().minimumPaymentMxn)
    }

    @Test
    fun excludesAssetsZeroDebtAndInactiveLiabilities() = runTest {
        val fixture = createFixture()
        fixture.saveAssetDebit(balance = "10000.00")
        fixture.saveLiability(
            alias = "Liquidada",
            type = AccountType.CREDIT_CARD,
            debt = "0.00",
        )
        fixture.saveLiability(
            alias = "Inactiva",
            type = AccountType.LOAN,
            debt = "5000.00",
            isActive = false,
        )

        val result = fixture.useCase(DebtStrategy.AVALANCHE).first()

        assertTrue(result.isEmpty())
    }

    private fun createFixture(): Fixture {
        val accountRepository = FakeAccountRepository()
        val preferencesRepository = FakePreferencesRepository()
        val useCase = GetDebtPaymentRecommendationsUseCase(
            accountRepository = accountRepository,
            preferencesRepository = preferencesRepository,
        )
        return Fixture(accountRepository, preferencesRepository, useCase)
    }

    private class Fixture(
        val accountRepository: FakeAccountRepository,
        val preferencesRepository: FakePreferencesRepository,
        val useCase: GetDebtPaymentRecommendationsUseCase,
    ) {
        suspend fun setUsdRate(rate: String) {
            preferencesRepository.updateUsdExchangeRate(
                rate = BigDecimal(rate),
                updatedAt = Instant.parse("2026-04-15T12:00:00Z"),
            )
        }

        suspend fun saveLiability(
            alias: String,
            type: AccountType,
            debt: String,
            currency: CurrencyCode = CurrencyCode.MXN,
            minPayment: String? = null,
            annualRate: String? = null,
            isActive: Boolean = true,
        ): Account {
            val account = Account(
                name = alias,
                alias = alias,
                type = type,
                currency = currency,
                lastFourDigits = if (type.supportsLastFour) "1234" else "",
                initialDebt = BigDecimal(debt),
                currentDebt = BigDecimal(debt),
                minimumMonthlyPayment = minPayment?.let(::BigDecimal),
                annualInterestRate = annualRate?.let(::BigDecimal),
                isActive = isActive,
            )
            return account.copy(id = accountRepository.save(account))
        }

        suspend fun saveAssetDebit(balance: String): Account {
            val account = Account(
                name = "Debito",
                alias = "Nomina",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                lastFourDigits = "4321",
                initialBalance = BigDecimal(balance),
                currentBalance = BigDecimal(balance),
            )
            return account.copy(id = accountRepository.save(account))
        }
    }
}
