package app.pfm.finance.data

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.data.backup.BackupSnapshotSerializer
import app.pfm.finance.data.remote.GoogleDriveBackupClient
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.AppThemeMode
import app.pfm.finance.domain.model.BACKUP_SCHEMA_VERSION
import app.pfm.finance.domain.model.BackupErrorReason
import app.pfm.finance.domain.model.BackupSnapshot
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.DriveDeleteResult
import app.pfm.finance.domain.model.DriveDownloadResult
import app.pfm.finance.domain.model.DriveFileMetadata
import app.pfm.finance.domain.model.DriveFilesResult
import app.pfm.finance.domain.model.DriveUploadResult
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.GoalKind
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.YearMonthKey
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.testng.annotations.Test

class DriveBackupDataTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = BackupSnapshotSerializer(json)

    @Test
    fun serializerRoundTripPreservesAllEntitiesAndExcludesSecrets() {
        val snapshot = sampleSnapshot()

        val encoded = serializer.encode(snapshot)
        val lowered = encoded.lowercase()
        assertFalse(lowered.contains("gemini"))
        assertFalse(lowered.contains("apikey"))
        assertFalse(lowered.contains("accesstoken"))
        assertFalse(lowered.contains("token"))
        assertFalse(lowered.contains("password"))

        val decoded = serializer.decode(encoded)
        assertNotNull(decoded)
        assertEquals(BACKUP_SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(snapshot.generatedAt, decoded.generatedAt)
        assertEquals(snapshot.accounts, decoded.accounts)
        assertEquals(snapshot.categories, decoded.categories)
        assertEquals(snapshot.transactions, decoded.transactions)
        assertEquals(snapshot.savingsGoals, decoded.savingsGoals)
        assertEquals(snapshot.goalContributions, decoded.goalContributions)
        assertEquals(snapshot.transactionTemplates, decoded.transactionTemplates)
        assertEquals(snapshot.preferences, decoded.preferences)
    }

    @Test
    fun serializerReturnsNullForMalformedJsonAndUnsupportedSchemaVersion() {
        assertNull(serializer.decode("{malformed-json"))

        val encoded = serializer.encode(sampleSnapshot())
        val wrongVersionPayload = encoded.replace(
            "\"schemaVersion\":1",
            "\"schemaVersion\":$UNSUPPORTED_SCHEMA_VERSION",
        )
        assertNull(serializer.decode(wrongVersionPayload))
    }

    @Test
    fun serializerDecodesLegacyBackupWithoutKindPreferredCurrencyOrMultiCurrencyFields() {
        val encoded = serializer.encode(sampleSnapshot())
        val legacyPayload = encoded
            .replace(""","kind":"SAVINGS"""", "")
            .replace(""","preferredCurrency":"USD"""", "")
            .replace(""","currency":"USD","convertedAmountMinorUnits":200000,"accountId":1,"transactionId":100""", "")

        val decoded = serializer.decode(legacyPayload)
        assertNotNull(decoded)
        assertEquals(GoalKind.GOAL, decoded.savingsGoals.first().kind)
        assertEquals(CurrencyCode.MXN, decoded.preferences.preferredCurrency)
        val contribution = decoded.goalContributions.first()
        assertEquals(CurrencyCode.MXN, contribution.currency)
        assertNull(contribution.convertedAmount)
        assertNull(contribution.accountId)
        assertNull(contribution.transactionId)
    }

    @Test
    fun driveClientUploadCreatesMultipartRelatedInBackupFolder() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(HTTP_OK)
                .setBody("""{"files":[]}"""),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(HTTP_OK)
                .setBody("""{"id":"folder-123","name":"backup-mpf"}"""),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(HTTP_OK)
                .setBody("""{"id":"file-999","name":"2026-12-06.pfmbackup"}"""),
        )
        server.start()
        try {
            val client = GoogleDriveBackupClient(
                okHttpClient = OkHttpClient(),
                json = json,
                baseUrl = server.url("/").toString(),
            )
            val result = client.uploadBackupFile(
                accessToken = TEST_ACCESS_TOKEN,
                fileName = "2026-12-06.pfmbackup",
                payload = """{"schemaVersion":1}""",
            )
            val success = assertIs<DriveUploadResult.Success>(result)
            assertEquals(DriveFileMetadata(id = "file-999", name = "2026-12-06.pfmbackup"), success.file)

            val lookupRequest = server.takeRequest()
            assertEquals("GET", lookupRequest.method)
            assertEquals("Bearer $TEST_ACCESS_TOKEN", lookupRequest.getHeader("Authorization"))
            assertTrue(lookupRequest.path.orEmpty().contains("backup-mpf"))

            val createFolderRequest = server.takeRequest()
            assertEquals("POST", createFolderRequest.method)
            assertTrue(createFolderRequest.body.readUtf8().contains("backup-mpf"))

            val uploadRequest = server.takeRequest()
            assertEquals("POST", uploadRequest.method)
            assertEquals("/upload/drive/v3/files?uploadType=multipart", uploadRequest.path)
            assertEquals("Bearer $TEST_ACCESS_TOKEN", uploadRequest.getHeader("Authorization"))
            assertTrue(uploadRequest.getHeader("Content-Type").orEmpty().startsWith("multipart/related"))
            val body = uploadRequest.body.readUtf8()
            assertTrue(body.contains("\"name\":\"2026-12-06.pfmbackup\""))
            assertTrue(body.contains("\"parents\":[\"folder-123\"]"))
            assertTrue(body.contains("""{"schemaVersion":1}"""))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun driveClientDeleteHandles204And404AsSuccessAnd401AsUnauthorized() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(HTTP_NO_CONTENT))
        server.enqueue(MockResponse().setResponseCode(HTTP_NOT_FOUND))
        server.enqueue(MockResponse().setResponseCode(HTTP_UNAUTHORIZED))
        server.start()
        try {
            val client = GoogleDriveBackupClient(
                okHttpClient = OkHttpClient(),
                json = json,
                baseUrl = server.url("/").toString(),
            )
            assertIs<DriveDeleteResult.Success>(client.deleteBackupFile(TEST_ACCESS_TOKEN, "old-1"))
            assertIs<DriveDeleteResult.Success>(client.deleteBackupFile(TEST_ACCESS_TOKEN, "old-2"))
            val unauthorized = assertIs<DriveDeleteResult.Failure>(
                client.deleteBackupFile(TEST_ACCESS_TOKEN, "old-3"),
            )
            assertEquals(BackupErrorReason.UNAUTHORIZED, unauthorized.reason)

            val firstRequest = server.takeRequest()
            assertEquals("DELETE", firstRequest.method)
            assertEquals("/drive/v3/files/old-1", firstRequest.path)
            assertEquals("Bearer $TEST_ACCESS_TOKEN", firstRequest.getHeader("Authorization"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun driveClientListsPfmBackupFilesAndDownloadsAltMedia() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(HTTP_OK)
                .setBody("""{"files":[{"id":"folder-1","name":"backup-mpf"}]}"""),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(HTTP_OK)
                .setBody(
                    """
                    {
                      "files": [
                        {"id":"f-1","name":"2026-12-06.pfmbackup"},
                        {"id":"f-2","name":"readme.txt"}
                      ]
                    }
                    """.trimIndent(),
                ),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(HTTP_OK)
                .setBody("""{"schemaVersion":1,"accounts":[]}"""),
        )
        server.start()
        try {
            val client = GoogleDriveBackupClient(
                okHttpClient = OkHttpClient(),
                json = json,
                baseUrl = server.url("/").toString(),
            )
            val listResult = assertIs<DriveFilesResult.Success>(client.listBackupFiles(TEST_ACCESS_TOKEN))
            assertEquals(listOf(DriveFileMetadata(id = "f-1", name = "2026-12-06.pfmbackup")), listResult.files)

            val downloadResult = assertIs<DriveDownloadResult.Success>(
                client.downloadBackupFile(TEST_ACCESS_TOKEN, listResult.files.first()),
            )
            assertEquals("""{"schemaVersion":1,"accounts":[]}""", downloadResult.payload)

            server.takeRequest()
            server.takeRequest()
            val downloadRequest = server.takeRequest()
            assertEquals("GET", downloadRequest.method)
            assertEquals("/drive/v3/files/f-1?alt=media", downloadRequest.path)
            assertEquals("Bearer $TEST_ACCESS_TOKEN", downloadRequest.getHeader("Authorization"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun driveClientListReturnsEmptyWhenFolderDoesNotExistYet() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(HTTP_OK)
                .setBody("""{"files":[]}"""),
        )
        server.start()
        try {
            val client = GoogleDriveBackupClient(
                okHttpClient = OkHttpClient(),
                json = json,
                baseUrl = server.url("/").toString(),
            )
            val result = assertIs<DriveFilesResult.Success>(client.listBackupFiles(TEST_ACCESS_TOKEN))
            assertTrue(result.files.isEmpty())
            assertEquals(1, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    private fun sampleSnapshot(): BackupSnapshot = BackupSnapshot(
        schemaVersion = BACKUP_SCHEMA_VERSION,
        generatedAt = Instant.parse("2026-12-06T18:30:00Z"),
        accounts = sampleAccounts(),
        categories = listOf(
            Category(
                id = 10L,
                name = "Supermercado",
                iconName = "shopping_cart",
                type = CategoryType.EXPENSE,
                isActive = true,
            ),
        ),
        transactions = listOf(
            Transaction(
                id = 100L,
                date = LocalDate(2026, 12, 5),
                accountId = 1L,
                targetAccountId = null,
                categoryId = 10L,
                concept = "Despensa semanal",
                amount = BigDecimal("845.90"),
                type = TransactionType.EXPENSE,
                kind = TransactionKind.PURCHASE,
            ),
        ),
        savingsGoals = sampleGoals(),
        goalContributions = listOf(
            GoalContribution(
                id = 200L,
                goalId = 20L,
                date = LocalDate(2026, 12, 1),
                amount = BigDecimal("100.00"),
                note = "Aporte mensual",
                currency = CurrencyCode.USD,
                convertedAmount = BigDecimal("2000.00"),
                accountId = 1L,
                transactionId = 100L,
            ),
        ),
        transactionTemplates = sampleTemplates(),
        preferences = samplePreferences(),
    )

    private fun sampleGoals(): List<SavingsGoal> = listOf(
        SavingsGoal(
            id = 20L,
            name = "Fondo de emergencia",
            purpose = "Tres meses de gastos",
            targetAmount = BigDecimal("30000.00"),
            currency = CurrencyCode.MXN,
            targetDate = LocalDate(2027, 6, 30),
            isActive = true,
            createdAt = Instant.parse("2026-01-10T10:00:00Z"),
            kind = GoalKind.SAVINGS,
        ),
    )

    private fun sampleTemplates(): List<TransactionTemplate> = listOf(
        TransactionTemplate(
            id = 30L,
            name = "Renta",
            type = TransactionType.EXPENSE,
            kind = TransactionKind.PURCHASE,
            frequency = TemplateFrequency.RECURRING,
            accountId = 1L,
            targetAccountId = null,
            categoryId = 10L,
            concept = "Pago de renta",
            amount = BigDecimal("7500.00"),
            dayOfMonth = 1,
            isActive = true,
        ),
    )

    private fun sampleAccounts(): List<Account> = listOf(
        Account(
            id = 1L,
            name = "Nomina",
            alias = "Principal",
            type = AccountType.DEBIT,
            currency = CurrencyCode.MXN,
            lastFourDigits = "1234",
            initialBalance = BigDecimal("1000.50"),
            currentBalance = BigDecimal("2500.75"),
            isActive = true,
        ),
        Account(
            id = 2L,
            name = "Tarjeta Oro",
            alias = "Credito diario",
            type = AccountType.CREDIT_CARD,
            currency = CurrencyCode.USD,
            lastFourDigits = "5678",
            initialDebt = BigDecimal("120.00"),
            currentDebt = BigDecimal("340.25"),
            minimumMonthlyPayment = BigDecimal("45.00"),
            cutoffDay = 15,
            paymentDueDay = 5,
            annualInterestRate = BigDecimal("36.50"),
            isActive = true,
        ),
    )

    private fun samplePreferences(): AppPreferences = AppPreferences(
        themeMode = AppThemeMode.CARBON,
        monthlyIncome = BigDecimal("28000.00"),
        usdToMxnRate = BigDecimal("19.85"),
        usdPerMxn = BigDecimal("0.0504"),
        jpyPerMxn = BigDecimal("7.65"),
        cadPerMxn = BigDecimal("0.068"),
        exchangeRateDate = LocalDate(2026, 12, 6),
        lastExchangeRateUpdate = Instant.parse("2026-12-06T09:00:00Z"),
        lastReconciledMonth = YearMonthKey(2026, 11),
        remindersEnabled = true,
        paymentReminderLeadDays = 4,
        reminderHour = 8,
        reminderMinute = 30,
        backupScheduleEnabled = true,
        backupHour = 23,
        backupMinute = 15,
        lockOnResumeEnabled = true,
        preferredCurrency = CurrencyCode.USD,
    )

    companion object {
        private const val TEST_ACCESS_TOKEN = "ya29.test-session-value"
        private const val UNSUPPORTED_SCHEMA_VERSION = 99
        private const val HTTP_OK = 200
        private const val HTTP_NO_CONTENT = 204
        private const val HTTP_UNAUTHORIZED = 401
        private const val HTTP_NOT_FOUND = 404
    }
}
