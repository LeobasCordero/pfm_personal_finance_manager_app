package app.pfm.finance.data

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.data.local.entity.TransactionEntity
import app.pfm.finance.data.local.entity.TransactionTemplateEntity
import app.pfm.finance.data.mapper.toDomain
import app.pfm.finance.data.mapper.toEntity
import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.model.TransactionType
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class TransactionTemplateMapperTest {
    @Test
    fun transactionRoundTripPreservesAllTransactionKinds() {
        val kinds = listOf(
            TransactionKind.STANDARD,
            TransactionKind.SALE,
            TransactionKind.BONUS,
            TransactionKind.LOAN,
        )

        kinds.forEachIndexed { index, kind ->
            val transaction = Transaction(
                id = index + 1L,
                date = LocalDate(2026, 5, index + 1),
                accountId = 10L,
                targetAccountId = null,
                categoryId = 20L,
                concept = "Movimiento ${kind.name}",
                amount = BigDecimal("1250.50"),
                type = TransactionType.INCOME,
                kind = kind,
            )

            val entity = transaction.toEntity(CurrencyCode.MXN)
            assertEquals(kind.name, entity.kind)
            assertEquals(125_050L, entity.amountMinor)
            assertEquals(transaction, entity.toDomain())
        }
    }

    @Test
    fun transactionEntityUnknownKindFallsBackToStandard() {
        val entity = TransactionEntity(
            id = 99L,
            dateEpochDay = LocalDate(2026, 5, 10).toEpochDays().toLong(),
            accountId = 10L,
            targetAccountId = null,
            categoryId = 20L,
            concept = "Legacy row",
            amountMinor = 50_000L,
            currency = CurrencyCode.MXN.name,
            type = TransactionType.EXPENSE.name,
            kind = "UNKNOWN_KIND",
        )

        val domain = entity.toDomain()
        assertEquals(TransactionKind.STANDARD, domain.kind)
    }

    @Test
    fun transactionTemplateRecurringMxnRoundTripPreservesDayOfMonthAndFields() {
        val template = TransactionTemplate(
            id = 1L,
            name = "Renta departamento",
            type = TransactionType.EXPENSE,
            kind = TransactionKind.STANDARD,
            frequency = TemplateFrequency.RECURRING,
            accountId = 2L,
            targetAccountId = null,
            categoryId = 5L,
            concept = "Pago mensual de renta",
            amount = BigDecimal("12500.75"),
            dayOfMonth = 1,
            isActive = true,
        )

        val entity = template.toEntity(CurrencyCode.MXN)
        assertEquals(1_250_075L, entity.amountMinor)
        assertEquals(TemplateFrequency.RECURRING.name, entity.frequency)
        assertEquals(TransactionKind.STANDARD.name, entity.kind)
        assertEquals(1, entity.dayOfMonth)
        assertEquals(template, entity.toDomain(CurrencyCode.MXN))
    }

    @Test
    fun transactionTemplateFrequentUsdTransferRoundTripPreservesTargetAccount() {
        val template = TransactionTemplate(
            id = 2L,
            name = "Ahorro en dolares",
            type = TransactionType.TRANSFER,
            kind = TransactionKind.STANDARD,
            frequency = TemplateFrequency.FREQUENT,
            accountId = 3L,
            targetAccountId = 4L,
            categoryId = 6L,
            concept = "Traspaso quincenal",
            amount = BigDecimal("350.25"),
            dayOfMonth = null,
            isActive = true,
        )

        val entity = template.toEntity(CurrencyCode.USD)
        assertEquals(35_025L, entity.amountMinor)
        assertEquals(4L, entity.targetAccountId)
        assertEquals(null, entity.dayOfMonth)
        assertEquals(template, entity.toDomain(CurrencyCode.USD))
    }

    @Test
    fun transactionTemplateOneTimeSpecialKindsRoundTrip() {
        val saleTemplate = TransactionTemplate(
            id = 3L,
            name = "Venta de equipo",
            type = TransactionType.INCOME,
            kind = TransactionKind.SALE,
            frequency = TemplateFrequency.ONE_TIME,
            accountId = 1L,
            targetAccountId = null,
            categoryId = 7L,
            concept = "Venta monitor usado",
            amount = BigDecimal("4200.00"),
            dayOfMonth = null,
            isActive = false,
        )
        assertEquals(saleTemplate, saleTemplate.toEntity(CurrencyCode.MXN).toDomain(CurrencyCode.MXN))

        val bonusTemplate = saleTemplate.copy(
            id = 4L,
            name = "Bono anual",
            kind = TransactionKind.BONUS,
            amount = BigDecimal("1500.00"),
            isActive = true,
        )
        assertEquals(bonusTemplate, bonusTemplate.toEntity(CurrencyCode.USD).toDomain(CurrencyCode.USD))

        val loanTemplate = saleTemplate.copy(
            id = 5L,
            name = "Prestamo personal",
            kind = TransactionKind.LOAN,
            amount = BigDecimal("8000.00"),
            isActive = true,
        )
        assertEquals(loanTemplate, loanTemplate.toEntity(CurrencyCode.MXN).toDomain(CurrencyCode.MXN))
    }

    @Test
    fun transactionTemplateEntityUnknownValuesFallbackSafely() {
        val entity = TransactionTemplateEntity(
            id = 10L,
            name = "Fallback test",
            type = TransactionType.INCOME.name,
            kind = "UNKNOWN",
            frequency = "UNKNOWN",
            accountId = 1L,
            targetAccountId = null,
            categoryId = 2L,
            concept = "Test",
            amountMinor = 10_000L,
            dayOfMonth = null,
            isActive = true,
        )

        val domain = entity.toDomain(CurrencyCode.MXN)
        assertEquals(TransactionKind.STANDARD, domain.kind)
        assertEquals(TemplateFrequency.ONE_TIME, domain.frequency)
    }
}
