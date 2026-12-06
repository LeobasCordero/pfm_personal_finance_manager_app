package app.pfm.finance.domain

import app.pfm.finance.domain.model.ClosedEducationalCatalog
import app.pfm.finance.domain.model.EducationalArticle
import app.pfm.finance.domain.model.EducationalReadResult
import app.pfm.finance.domain.model.EducationalSource
import app.pfm.finance.domain.model.EducationalSourceId
import app.pfm.finance.domain.model.ExchangeRateFetchResult
import app.pfm.finance.domain.model.ExchangeRateSnapshot
import app.pfm.finance.domain.model.OnlineErrorReason
import app.pfm.finance.domain.usecase.GetEducationalSourcesUseCase
import app.pfm.finance.domain.usecase.ReadEducationalSourceUseCase
import app.pfm.finance.domain.usecase.RefreshExchangeRatesUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class ExchangeRatesAndReaderUseCasesTest {
    @Test
    fun refreshExchangeRatesPersistsSnapshotAndInvertedUsdToMxnRate() = runTest {
        val snapshot = ExchangeRateSnapshot(
            base = "MXN",
            date = LocalDate(2026, 4, 15),
            usdPerMxn = BigDecimal("0.0500"),
            jpyPerMxn = BigDecimal("7.6500"),
            cadPerMxn = BigDecimal("0.0685"),
        )
        val exchangeRateRepo = FakeExchangeRateRepository(
            nextResult = ExchangeRateFetchResult.Success(snapshot),
        )
        val preferencesRepo = FakePreferencesRepository()
        val useCase = RefreshExchangeRatesUseCase(exchangeRateRepo, preferencesRepo)
        val now = Instant.fromEpochMilliseconds(1_776_211_200_000L)

        val result = useCase(now = now)

        assertEquals(ExchangeRateFetchResult.Success(snapshot), result)
        val stored = preferencesRepo.observePreferences().first()
        assertEquals(BigDecimal("20.0000"), stored.usdToMxnRate)
        assertEquals(BigDecimal("0.0500"), stored.usdPerMxn)
        assertEquals(BigDecimal("7.6500"), stored.jpyPerMxn)
        assertEquals(BigDecimal("0.0685"), stored.cadPerMxn)
        assertEquals(LocalDate(2026, 4, 15), stored.exchangeRateDate)
        assertEquals(now, stored.lastExchangeRateUpdate)
    }

    @Test
    fun networkFailurePreservesPreviousExchangeRateSnapshot() = runTest {
        val previousSnapshot = ExchangeRateSnapshot(
            base = "MXN",
            date = LocalDate(2026, 4, 14),
            usdPerMxn = BigDecimal("0.0510"),
            jpyPerMxn = BigDecimal("7.5000"),
            cadPerMxn = BigDecimal("0.0690"),
        )
        val previousTimestamp = Instant.fromEpochMilliseconds(1_776_124_800_000L)
        val preferencesRepo = FakePreferencesRepository()
        preferencesRepo.updateExchangeRateSnapshot(
            snapshot = previousSnapshot,
            usdToMxnRate = BigDecimal("19.6078"),
            updatedAt = previousTimestamp,
        )
        val exchangeRateRepo = FakeExchangeRateRepository(
            nextResult = ExchangeRateFetchResult.Failure(OnlineErrorReason.NETWORK),
        )
        val useCase = RefreshExchangeRatesUseCase(exchangeRateRepo, preferencesRepo)

        val result = useCase(now = Instant.fromEpochMilliseconds(1_776_211_200_000L))

        assertEquals(ExchangeRateFetchResult.Failure(OnlineErrorReason.NETWORK), result)
        val stored = preferencesRepo.observePreferences().first()
        assertEquals(BigDecimal("19.6078"), stored.usdToMxnRate)
        assertEquals(BigDecimal("0.0510"), stored.usdPerMxn)
        assertEquals(LocalDate(2026, 4, 14), stored.exchangeRateDate)
        assertEquals(previousTimestamp, stored.lastExchangeRateUpdate)
    }

    @Test
    fun nonPositiveRatesPreservePreviousSnapshotAndReturnInvalidResponse() = runTest {
        val previousSnapshot = ExchangeRateSnapshot(
            base = "MXN",
            date = LocalDate(2026, 4, 14),
            usdPerMxn = BigDecimal("0.0500"),
            jpyPerMxn = BigDecimal("7.5000"),
            cadPerMxn = BigDecimal("0.0690"),
        )
        val previousTimestamp = Instant.fromEpochMilliseconds(1_776_124_800_000L)
        val preferencesRepo = FakePreferencesRepository()
        preferencesRepo.updateExchangeRateSnapshot(
            snapshot = previousSnapshot,
            usdToMxnRate = BigDecimal("20.0000"),
            updatedAt = previousTimestamp,
        )
        val invalidSnapshot = previousSnapshot.copy(usdPerMxn = BigDecimal.ZERO)
        val exchangeRateRepo = FakeExchangeRateRepository(
            nextResult = ExchangeRateFetchResult.Success(invalidSnapshot),
        )
        val useCase = RefreshExchangeRatesUseCase(exchangeRateRepo, preferencesRepo)

        val result = useCase(now = Instant.fromEpochMilliseconds(1_776_211_200_000L))

        assertEquals(ExchangeRateFetchResult.Failure(OnlineErrorReason.INVALID_RESPONSE), result)
        val stored = preferencesRepo.observePreferences().first()
        assertEquals(BigDecimal("20.0000"), stored.usdToMxnRate)
        assertEquals(BigDecimal("0.0500"), stored.usdPerMxn)
        assertEquals(previousTimestamp, stored.lastExchangeRateUpdate)
    }

    @Test
    fun readAllowlistedEducationalSourceReturnsArticle() = runTest {
        val sources = GetEducationalSourcesUseCase().invoke()
        assertEquals(4, sources.size)
        val source = sources.first { it.id == EducationalSourceId.CONDUSEF_BUDGET }
        val expectedArticle = EducationalArticle(
            sourceId = source.id,
            url = source.url,
            publisher = source.publisher,
            title = "Presupuesto personal",
            excerpt = "Guía educativa para organizar ingresos y gastos.",
            fetchedAt = Instant.fromEpochMilliseconds(1_776_211_200_000L),
        )
        val readerRepo = FakeEducationalReaderRepository(
            nextResult = EducationalReadResult.Success(expectedArticle),
        )
        val useCase = ReadEducationalSourceUseCase(readerRepo)

        val result = useCase(source)

        assertEquals(EducationalReadResult.Success(expectedArticle), result)
        assertEquals(1, readerRepo.readCount)
        assertEquals(source, readerRepo.lastRequestedSource)
        assertTrue(ClosedEducationalCatalog.isAllowedSource(source))
    }

    @Test
    fun readSourceOutsideClosedCatalogReturnsNotAllowedWithoutCallingRepository() = runTest {
        val readerRepo = FakeEducationalReaderRepository()
        val useCase = ReadEducationalSourceUseCase(readerRepo)
        val spoofedSource = EducationalSource(
            id = EducationalSourceId.CONDUSEF_BUDGET,
            publisher = "Untrusted",
            url = "https://example.com/phishing",
            host = "example.com",
        )

        val result = useCase(spoofedSource)

        assertEquals(EducationalReadResult.Failure(OnlineErrorReason.NOT_ALLOWED), result)
        assertEquals(0, readerRepo.readCount)
    }
}
