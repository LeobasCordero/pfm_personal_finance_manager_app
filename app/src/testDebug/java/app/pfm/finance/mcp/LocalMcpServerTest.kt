package app.pfm.finance.mcp

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.FakeAccountRepository
import app.pfm.finance.domain.FakeCategoryRepository
import app.pfm.finance.domain.FakePreferencesRepository
import app.pfm.finance.domain.FakeTransactionRepository
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.usecase.AddTransactionUseCase
import app.pfm.finance.domain.usecase.GetDebtPaymentRecommendationsUseCase
import java.math.BigDecimal
import java.net.ServerSocket
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.testng.annotations.Test

class LocalMcpServerTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient()

    @Test
    fun initialStateIsStoppedWithoutToken() {
        val harness = createHarness()
        val status = harness.controller.status.value

        assertTrue(harness.controller.isAvailable)
        assertTrue(status.isAvailable)
        assertFalse(status.isRunning)
        assertNull(status.deviceToken)
        assertNull(harness.controller.buildClientConfigSnippet())
    }

    @Test
    fun unauthorizedCallsReturn401() = runTest {
        val harness = createHarness()
        harness.controller.start()
        try {
            val endpoint = harness.controller.status.value.endpointUrl
            val body = """{"name":"list_categories"}"""

            val missingTokenResponse = postMcp(endpoint, body, bearerToken = null)
            assertEquals(HTTP_UNAUTHORIZED, missingTokenResponse.first)

            val wrongTokenResponse = postMcp(endpoint, body, bearerToken = "wrong-token")
            assertEquals(HTTP_UNAUTHORIZED, wrongTokenResponse.first)
        } finally {
            harness.controller.stop()
        }
    }

    @Test
    fun authorizedCallsExecuteAllFourToolsAndValidateAmount() = runTest {
        val harness = createHarness()
        val debitId = harness.accountRepository.save(
            Account(
                name = "Nomina",
                alias = "Debito principal",
                type = AccountType.DEBIT,
                currency = CurrencyCode.MXN,
                lastFourDigits = "1234",
                initialBalance = BigDecimal("1000.00"),
                currentBalance = BigDecimal("1000.00"),
            ),
        )
        harness.accountRepository.save(
            Account(
                name = "Tarjeta Oro",
                alias = "TDC",
                type = AccountType.CREDIT_CARD,
                currency = CurrencyCode.MXN,
                lastFourDigits = "5678",
                initialDebt = BigDecimal("4500.00"),
                currentDebt = BigDecimal("4500.00"),
                minimumMonthlyPayment = BigDecimal("450.00"),
                annualInterestRate = BigDecimal("42.5"),
            ),
        )
        val foodCategoryId = harness.categoryRepository.save(
            Category(
                name = "Comida",
                iconName = "restaurant",
                type = CategoryType.EXPENSE,
            ),
        )

        harness.controller.start()
        try {
            val status = harness.controller.status.value
            assertTrue(status.isRunning)
            val token = assertNotNull(status.deviceToken)
            assertNotNull(harness.controller.buildClientConfigSnippet())

            val categoriesCall = postMcp(
                url = status.endpointUrl,
                jsonBody = """{"name":"list_categories"}""",
                bearerToken = token,
            )
            assertEquals(HTTP_OK, categoriesCall.first)
            val categoriesJson = json.parseToJsonElement(categoriesCall.second).jsonObject
            assertEquals(1, categoriesJson["categories"]?.jsonArray?.size)

            val balancesCall = postMcp(
                url = status.endpointUrl,
                jsonBody = """{"name":"get_account_balances"}""",
                bearerToken = token,
            )
            assertEquals(HTTP_OK, balancesCall.first)
            val balancesJson = json.parseToJsonElement(balancesCall.second).jsonObject
            assertEquals(2, balancesJson["accounts"]?.jsonArray?.size)

            val debtCall = postMcp(
                url = status.endpointUrl,
                jsonBody = """{"name":"get_debt_recommendations","arguments":{"strategy":"AVALANCHE"}}""",
                bearerToken = token,
            )
            assertEquals(HTTP_OK, debtCall.first)
            val debtJson = json.parseToJsonElement(debtCall.second).jsonObject
            assertTrue(debtJson["educationalMaterial"]?.jsonPrimitive?.boolean == true)
            assertEquals("AVALANCHE", debtJson["strategy"]?.jsonPrimitive?.content)
            assertEquals(1, debtJson["recommendations"]?.jsonArray?.size)

            val addTxBody = """
                {
                  "name": "add_transaction",
                  "arguments": {
                    "accountId": $debitId,
                    "categoryId": $foodCategoryId,
                    "amount": "250.50",
                    "concept": "Comida corrida",
                    "type": "EXPENSE",
                    "date": "2026-12-06"
                  }
                }
            """.trimIndent()
            val addTxCall = postMcp(status.endpointUrl, addTxBody, bearerToken = token)
            assertEquals(HTTP_OK, addTxCall.first)
            val addTxJson = json.parseToJsonElement(addTxCall.second).jsonObject
            val createdId = addTxJson["transactionId"]?.jsonPrimitive?.long
            assertNotNull(createdId)
            assertNotNull(harness.transactionRepository.getById(createdId))

            val updatedDebit = assertNotNull(harness.accountRepository.getById(debitId))
            assertEquals(0, BigDecimal("749.50").compareTo(updatedDebit.currentBalance))

            val zeroAmountBody = """
                {
                  "name": "add_transaction",
                  "arguments": {
                    "accountId": $debitId,
                    "categoryId": $foodCategoryId,
                    "amount": "0",
                    "concept": "Invalido"
                  }
                }
            """.trimIndent()
            val invalidCall = postMcp(status.endpointUrl, zeroAmountBody, bearerToken = token)
            assertEquals(HTTP_BAD_REQUEST, invalidCall.first)
        } finally {
            harness.controller.stop()
        }
        assertFalse(harness.controller.status.value.isRunning)
        assertNull(harness.controller.status.value.deviceToken)
    }

    @Test
    fun regenerateTokenInvalidatesPreviousAndAcceptsNew() = runTest {
        val harness = createHarness()
        harness.controller.start()
        try {
            val endpoint = harness.controller.status.value.endpointUrl
            val firstToken = assertNotNull(harness.controller.status.value.deviceToken)

            harness.controller.regenerateToken()
            val secondToken = assertNotNull(harness.controller.status.value.deviceToken)
            assertNotEquals(firstToken, secondToken)

            val oldTokenResult = postMcp(endpoint, """{"name":"list_categories"}""", firstToken)
            assertEquals(HTTP_UNAUTHORIZED, oldTokenResult.first)

            val newTokenResult = postMcp(endpoint, """{"name":"list_categories"}""", secondToken)
            assertEquals(HTTP_OK, newTokenResult.first)
        } finally {
            harness.controller.stop()
        }
    }

    private fun postMcp(
        url: String,
        jsonBody: String,
        bearerToken: String?,
    ): Pair<Int, String> {
        val requestBuilder = Request.Builder()
            .url(url)
            .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
        if (bearerToken != null) {
            requestBuilder.header("Authorization", "Bearer $bearerToken")
        }
        httpClient.newCall(requestBuilder.build()).execute().use { response ->
            return response.code to (response.body?.string().orEmpty())
        }
    }

    private fun createHarness(): TestHarness {
        val accountRepository = FakeAccountRepository()
        val categoryRepository = FakeCategoryRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository)
        val preferencesRepository = FakePreferencesRepository()
        val addTransactionUseCase = AddTransactionUseCase(
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            transactionRepository = transactionRepository,
        )
        val debtRecommendationsUseCase = GetDebtPaymentRecommendationsUseCase(
            accountRepository = accountRepository,
            preferencesRepository = preferencesRepository,
        )
        val dispatcher = McpToolDispatcher(
            addTransactionUseCase = addTransactionUseCase,
            getDebtPaymentRecommendationsUseCase = debtRecommendationsUseCase,
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            json = json,
        )
        val freePort = ServerSocket(0).use { socket -> socket.localPort }
        val controller = KtorLocalMcpController(
            dispatcher = dispatcher,
            configuredPort = freePort,
        )
        return TestHarness(
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            transactionRepository = transactionRepository,
            controller = controller,
        )
    }

    private data class TestHarness(
        val accountRepository: FakeAccountRepository,
        val categoryRepository: FakeCategoryRepository,
        val transactionRepository: FakeTransactionRepository,
        val controller: KtorLocalMcpController,
    )

    private companion object {
        const val HTTP_OK = 200
        const val HTTP_BAD_REQUEST = 400
        const val HTTP_UNAUTHORIZED = 401
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
