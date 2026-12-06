package app.pfm.finance.data

import app.pfm.finance.data.backup.BackupSnapshotSerializer
import app.pfm.finance.data.remote.GeminiReceiptClient
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.AppThemeMode
import app.pfm.finance.domain.model.BackupSnapshot
import app.pfm.finance.domain.model.ReceiptExtractionSource
import app.pfm.finance.domain.model.ReceiptScanResult
import app.pfm.finance.domain.model.ScannerErrorReason
import java.math.BigDecimal
import java.util.Base64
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

class GeminiReceiptClientTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun valid200WithFencedJsonExtractsDraftAndSendsInlineDataRequest() = runTest {
        val server = MockWebServer()
        val candidateJson =
            "```json\\n{\\\"amount\\\":\\\"245.50\\\",\\\"date\\\":\\\"2026-12-06\\\"," +
                "\\\"concept\\\":\\\"Cafe Central\\\"}\\n```"
        server.enqueue(
            MockResponse()
                .setResponseCode(HTTP_OK)
                .setBody(
                    """
                    {
                      "candidates": [
                        {
                          "content": {
                            "parts": [
                              { "text": "$candidateJson" }
                            ]
                          }
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
        )
        server.start()
        try {
            val client = GeminiReceiptClient(
                okHttpClient = OkHttpClient(),
                json = json,
                baseUrl = server.url("/").toString(),
                model = TEST_MODEL,
            )
            val jpegBytes = SAMPLE_JPEG_BYTES.toByteArray()
            val result = client.analyzeReceiptImage(
                apiKey = TEST_API_KEY,
                jpegBytes = jpegBytes,
            )

            val success = assertIs<ReceiptScanResult.Success>(result)
            assertEquals(ReceiptExtractionSource.GEMINI, success.draft.source)
            assertEquals(0, BigDecimal("245.50").compareTo(success.draft.amount))
            assertEquals(LocalDate(2026, 12, 6), success.draft.date)
            assertEquals("Cafe Central", success.draft.concept)

            val recorded = server.takeRequest()
            assertEquals("POST", recorded.method)
            assertEquals(
                "/v1beta/models/$TEST_MODEL:generateContent?key=test-key%2B1",
                recorded.path,
            )
            val bodyText = recorded.body.readUtf8()
            val expectedBase64 = Base64.getEncoder().encodeToString(jpegBytes)
            assertTrue(bodyText.contains("\"inline_data\""))
            assertTrue(bodyText.contains("\"mime_type\":\"image/jpeg\""))
            assertTrue(bodyText.contains(expectedBase64))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun valid200WithPlainTextFallsBackToReceiptTextParser() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(HTTP_OK)
                .setBody(
                    """
                    {
                      "candidates": [
                        {
                          "content": {
                            "parts": [
                              { "text": "Supermercado Norte\nFecha: 06/12/2026\nTOTAL: $389.90" }
                            ]
                          }
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
        )
        server.start()
        try {
            val client = GeminiReceiptClient(
                okHttpClient = OkHttpClient(),
                json = json,
                baseUrl = server.url("/").toString(),
            )
            val result = client.analyzeReceiptImage(
                apiKey = TEST_API_KEY,
                jpegBytes = SAMPLE_JPEG_BYTES.toByteArray(),
            )

            val success = assertIs<ReceiptScanResult.Success>(result)
            assertEquals(ReceiptExtractionSource.GEMINI, success.draft.source)
            assertEquals(0, BigDecimal("389.90").compareTo(success.draft.amount))
            assertEquals(LocalDate(2026, 12, 6), success.draft.date)
            assertEquals("Supermercado Norte", success.draft.concept)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun http400ReturnsInvalidResponse() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(HTTP_BAD_REQUEST))
        server.start()
        try {
            val client = GeminiReceiptClient(
                okHttpClient = OkHttpClient(),
                json = json,
                baseUrl = server.url("/").toString(),
            )
            val result = client.analyzeReceiptImage(
                apiKey = TEST_API_KEY,
                jpegBytes = SAMPLE_JPEG_BYTES.toByteArray(),
            )

            val failure = assertIs<ReceiptScanResult.Failure>(result)
            assertEquals(ScannerErrorReason.INVALID_RESPONSE, failure.reason)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun http503ReturnsServiceUnavailable() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(HTTP_SERVICE_UNAVAILABLE))
        server.start()
        try {
            val client = GeminiReceiptClient(
                okHttpClient = OkHttpClient(),
                json = json,
                baseUrl = server.url("/").toString(),
            )
            val result = client.analyzeReceiptImage(
                apiKey = TEST_API_KEY,
                jpegBytes = SAMPLE_JPEG_BYTES.toByteArray(),
            )

            val failure = assertIs<ReceiptScanResult.Failure>(result)
            assertEquals(ScannerErrorReason.SERVICE_UNAVAILABLE, failure.reason)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun backupSnapshotSerializerNeverIncludesGeminiOrApiKey() {
        val serializer = BackupSnapshotSerializer(json)
        val snapshot = BackupSnapshot(
            generatedAt = Instant.parse("2026-12-06T12:00:00Z"),
            accounts = emptyList(),
            categories = emptyList(),
            transactions = emptyList(),
            savingsGoals = emptyList(),
            goalContributions = emptyList(),
            transactionTemplates = emptyList(),
            preferences = AppPreferences(
                themeMode = AppThemeMode.CARBON,
                remindersEnabled = true,
                backupScheduleEnabled = true,
                backupHour = DEFAULT_BACKUP_HOUR,
                backupMinute = DEFAULT_BACKUP_MINUTE,
                lockOnResumeEnabled = false,
            ),
        )

        val encoded = serializer.encode(snapshot)
        assertFalse(encoded.contains("gemini", ignoreCase = true))
        assertFalse(encoded.contains("apiKey", ignoreCase = true))
    }

    companion object {
        private const val HTTP_OK = 200
        private const val HTTP_BAD_REQUEST = 400
        private const val HTTP_SERVICE_UNAVAILABLE = 503
        private const val DEFAULT_BACKUP_HOUR = 22
        private const val DEFAULT_BACKUP_MINUTE = 0
        private const val TEST_MODEL = "gemini-2.5-flash"
        private const val TEST_API_KEY = "test-key+1"
        private const val SAMPLE_JPEG_BYTES = "fake-jpeg-bytes"
    }
}
