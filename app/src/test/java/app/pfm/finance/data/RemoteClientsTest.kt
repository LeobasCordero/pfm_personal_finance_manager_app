package app.pfm.finance.data

import app.pfm.finance.data.remote.AllowlistedEducationalReaderClient
import app.pfm.finance.data.remote.FrankfurterExchangeRateClient
import app.pfm.finance.domain.model.EducationalReadResult
import app.pfm.finance.domain.model.EducationalSource
import app.pfm.finance.domain.model.EducationalSourceId
import app.pfm.finance.domain.model.ExchangeRateFetchResult
import app.pfm.finance.domain.model.OnlineErrorReason
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.testng.annotations.Test

class RemoteClientsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun frankfurterValid200ResponseParsesSnapshot() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(HTTP_OK)
                .setBody(
                    """
                    {
                      "amount": 1.0,
                      "base": "MXN",
                      "date": "2026-12-06",
                      "rates": {
                        "USD": 0.05,
                        "JPY": 7.65,
                        "CAD": 0.068,
                        "HKD": 0.39,
                        "SGD": 0.067
                      }
                    }
                    """.trimIndent(),
                ),
        )
        server.start()
        try {
            val client = FrankfurterExchangeRateClient(
                okHttpClient = OkHttpClient(),
                json = json,
                baseUrl = server.url("/").toString(),
            )
            val result = client.fetchLatestRates()
            val success = assertIs<ExchangeRateFetchResult.Success>(result)

            assertEquals("MXN", success.snapshot.base)
            assertEquals(LocalDate(2026, 12, 6), success.snapshot.date)
            assertEquals(0, BigDecimal("0.05").compareTo(success.snapshot.usdPerMxn))
            assertEquals(0, BigDecimal("7.65").compareTo(success.snapshot.jpyPerMxn))
            assertEquals(0, BigDecimal("0.068").compareTo(success.snapshot.cadPerMxn))
            assertEquals(0, BigDecimal("0.39").compareTo(success.snapshot.hkdPerMxn))
            assertEquals(0, BigDecimal("0.067").compareTo(success.snapshot.sgdPerMxn))

            val recorded = server.takeRequest()
            assertEquals("/latest?from=MXN&to=USD,JPY,CAD,HKD,SGD", recorded.path)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun frankfurterHttp503ReturnsServiceUnavailable() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(HTTP_SERVICE_UNAVAILABLE))
        server.start()
        try {
            val client = FrankfurterExchangeRateClient(
                okHttpClient = OkHttpClient(),
                json = json,
                baseUrl = server.url("/").toString(),
            )
            val result = client.fetchLatestRates()
            val failure = assertIs<ExchangeRateFetchResult.Failure>(result)

            assertEquals(OnlineErrorReason.SERVICE_UNAVAILABLE, failure.reason)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun frankfurterInvalidJsonReturnsInvalidResponse() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(HTTP_OK)
                .setBody("{not-valid-json"),
        )
        server.start()
        try {
            val client = FrankfurterExchangeRateClient(
                okHttpClient = OkHttpClient(),
                json = json,
                baseUrl = server.url("/").toString(),
            )
            val result = client.fetchLatestRates()
            val failure = assertIs<ExchangeRateFetchResult.Failure>(result)

            assertEquals(OnlineErrorReason.INVALID_RESPONSE, failure.reason)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun educationalReaderValid200ExtractsTitleAndCleanText() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(HTTP_OK)
                .setBody(
                    """
                    <html>
                      <head>
                        <title>Gu&iacute;a de ahorro &amp; presupuesto</title>
                        <style>body { color: red; }</style>
                        <script>window.alert("hidden");</script>
                      </head>
                      <body>
                        <h1>Presupuesto familiar</h1>
                        <p>Controla tus gastos &amp; evita deudas &lt;altas&gt;.</p>
                      </body>
                    </html>
                    """.trimIndent(),
                ),
        )
        server.start()
        try {
            val url = server.url("/guia").toString()
            val source = EducationalSource(
                id = EducationalSourceId.CONDUSEF_BUDGET,
                publisher = "CONDUSEF",
                url = url,
                host = server.hostName,
            )
            val fixedNow = Instant.parse("2026-12-06T12:00:00Z")
            val client = AllowlistedEducationalReaderClient(
                okHttpClient = OkHttpClient(),
                allowedHosts = setOf(server.hostName),
                validateCatalogMembership = false,
                nowProvider = { fixedNow },
            )

            val result = client.readSource(source)
            val success = assertIs<EducationalReadResult.Success>(result)

            assertEquals(EducationalSourceId.CONDUSEF_BUDGET, success.article.sourceId)
            assertEquals("CONDUSEF", success.article.publisher)
            assertEquals(fixedNow, success.article.fetchedAt)
            assertTrue(success.article.title.contains("ahorro & presupuesto"))
            assertTrue(success.article.excerpt.contains("Presupuesto familiar"))
            assertTrue(success.article.excerpt.contains("Controla tus gastos & evita deudas <altas>."))
            assertFalse(success.article.excerpt.contains("window.alert"))
            assertFalse(success.article.excerpt.contains("color: red"))
            assertFalse(success.article.excerpt.contains("<p>"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun educationalReaderDisallowedHostReturnsNotAllowedWithoutRequest() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(HTTP_OK).setBody("<p>Should not be fetched</p>"))
        server.start()
        try {
            val url = server.url("/untrusted").toString()
            val source = EducationalSource(
                id = EducationalSourceId.CONDUSEF_BUDGET,
                publisher = "Untrusted",
                url = url,
                host = server.hostName,
            )
            val client = AllowlistedEducationalReaderClient(okHttpClient = OkHttpClient())

            val result = client.readSource(source)
            val failure = assertIs<EducationalReadResult.Failure>(result)

            assertEquals(OnlineErrorReason.NOT_ALLOWED, failure.reason)
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun educationalReaderHttp503ReturnsServiceUnavailable() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(HTTP_SERVICE_UNAVAILABLE))
        server.start()
        try {
            val url = server.url("/guia").toString()
            val source = EducationalSource(
                id = EducationalSourceId.BANXICO_INFLATION,
                publisher = "Banco de México",
                url = url,
                host = server.hostName,
            )
            val client = AllowlistedEducationalReaderClient(
                okHttpClient = OkHttpClient(),
                allowedHosts = setOf(server.hostName),
                validateCatalogMembership = false,
                nowProvider = { Instant.parse("2026-12-06T12:00:00Z") },
            )

            val result = client.readSource(source)
            val failure = assertIs<EducationalReadResult.Failure>(result)

            assertEquals(OnlineErrorReason.SERVICE_UNAVAILABLE, failure.reason)
        } finally {
            server.shutdown()
        }
    }

    companion object {
        private const val HTTP_OK = 200
        private const val HTTP_SERVICE_UNAVAILABLE = 503
    }
}
