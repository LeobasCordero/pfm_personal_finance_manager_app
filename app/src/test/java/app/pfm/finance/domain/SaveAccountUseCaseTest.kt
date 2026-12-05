package app.pfm.finance.domain

import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.usecase.SaveAccountUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.testng.annotations.Test

class SaveAccountUseCaseTest {
    @Test
    fun rejectsEmptyAlias() = runTest {
        val repository = FakeAccountRepository()
        val useCase = SaveAccountUseCase(repository)
        val account = Account(
            name = "Nomina",
            alias = "   ",
            type = AccountType.DEBIT,
            currency = CurrencyCode.MXN,
        )

        val result = useCase(account)

        assertEquals(DomainResult.Failure(DomainError.EmptyAlias), result)
    }

    @Test
    fun rejectsNameOrAliasOverSixtyCharacters() = runTest {
        val repository = FakeAccountRepository()
        val useCase = SaveAccountUseCase(repository)
        val tooLong = "a".repeat(CaptureLimits.ALIAS_MAX + 1)
        val account = Account(
            name = "Cuenta principal",
            alias = tooLong,
            type = AccountType.DEBIT,
            currency = CurrencyCode.MXN,
        )

        val result = useCase(account)

        assertEquals(
            DomainResult.Failure(
                DomainError.CaptureValidation(DomainField.ALIAS, CaptureIssue.TextTooLong),
            ),
            result,
        )
    }

    @Test
    fun rejectsLastFourDigitsOnCashAccount() = runTest {
        val repository = FakeAccountRepository()
        val useCase = SaveAccountUseCase(repository)
        val account = Account(
            name = "Efectivo",
            alias = "Cartera",
            type = AccountType.CASH,
            currency = CurrencyCode.MXN,
            lastFourDigits = "1234",
        )

        val result = useCase(account)

        assertEquals(DomainResult.Failure(DomainError.LastFourNotAllowed), result)
    }

    @Test
    fun savesValidCreditCardWithLastFourDigits() = runTest {
        val repository = FakeAccountRepository()
        val useCase = SaveAccountUseCase(repository)
        val account = Account(
            name = "TDC Oro",
            alias = "Oro",
            type = AccountType.CREDIT_CARD,
            currency = CurrencyCode.MXN,
            lastFourDigits = "4321",
            initialDebt = BigDecimal("1500.00"),
            currentDebt = BigDecimal("1500.00"),
            cutoffDay = 15,
            paymentDueDay = 5,
        )

        val result = useCase(account)

        val success = assertIs<DomainResult.Success<Long>>(result)
        val active = repository.observeActiveAccounts().first()
        assertEquals(1, active.size)
        assertEquals(success.value, active.first().id)
        assertEquals("4321", active.first().lastFourDigits)
    }

    @Test
    fun rejectsNegativeInitialDebt() = runTest {
        val repository = FakeAccountRepository()
        val useCase = SaveAccountUseCase(repository)
        val account = Account(
            name = "TDC Clasica",
            alias = "Clasica",
            type = AccountType.CREDIT_CARD,
            currency = CurrencyCode.MXN,
            initialDebt = BigDecimal("-10.00"),
        )

        val result = useCase(account)

        assertEquals(
            DomainResult.Failure(DomainError.NegativeAmount(DomainField.INITIAL_DEBT)),
            result,
        )
    }

    @Test
    fun rejectsCutoffDayOutsideValidRange() = runTest {
        val repository = FakeAccountRepository()
        val useCase = SaveAccountUseCase(repository)
        val account = Account(
            name = "TDC Platino",
            alias = "Platino",
            type = AccountType.CREDIT_CARD,
            currency = CurrencyCode.MXN,
            cutoffDay = 32,
        )

        val result = useCase(account)

        assertEquals(
            DomainResult.Failure(DomainError.InvalidDayOfMonth(DomainField.CUTOFF_DAY)),
            result,
        )
    }
}
