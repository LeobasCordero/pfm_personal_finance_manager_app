package app.pfm.finance.mcp

import app.pfm.finance.domain.model.DebtStrategy
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.CategoryRepository
import app.pfm.finance.domain.usecase.AddTransactionUseCase
import app.pfm.finance.domain.usecase.GetDebtPaymentRecommendationsUseCase
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

data class McpDispatchResult(
    val statusCode: Int,
    val bodyJson: String,
)

@Singleton
class McpToolDispatcher @Inject constructor(
    private val addTransactionUseCase: AddTransactionUseCase,
    private val getDebtPaymentRecommendationsUseCase: GetDebtPaymentRecommendationsUseCase,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val json: Json,
) {
    suspend fun dispatch(rawBody: String): McpDispatchResult {
        val requestObject = parseRequestObject(rawBody)
            ?: return errorResult(ERROR_INVALID_JSON)
        val toolName = requestObject.stringOrNull(FIELD_NAME)
            ?: return errorResult(ERROR_MISSING_TOOL_NAME)
        val arguments = requestObject[FIELD_ARGUMENTS]?.takeUnless { it is JsonNull }
            ?.let { element -> element as? JsonObject }
            ?: JsonObject(emptyMap())
        return dispatchTool(toolName, arguments)
    }

    private suspend fun dispatchTool(
        toolName: String,
        arguments: JsonObject,
    ): McpDispatchResult = when (toolName) {
        TOOL_LIST_CATEGORIES -> handleListCategories()
        TOOL_GET_ACCOUNT_BALANCES -> handleGetAccountBalances()
        TOOL_GET_DEBT_RECOMMENDATIONS -> handleGetDebtRecommendations(arguments)
        TOOL_ADD_TRANSACTION -> handleAddTransaction(arguments)
        else -> errorResult("$ERROR_UNKNOWN_TOOL:$toolName")
    }

    private suspend fun handleListCategories(): McpDispatchResult {
        val categories = categoryRepository.observeActiveCategories().first()
        val payload = buildJsonObject {
            put(
                "categories",
                buildJsonArray {
                    categories.forEach { category ->
                        addJsonObject {
                            put("id", category.id)
                            put("name", category.name)
                            put("type", category.type.name)
                        }
                    }
                },
            )
        }
        return McpDispatchResult(HTTP_OK, payload.toString())
    }

    private suspend fun handleGetAccountBalances(): McpDispatchResult {
        val accounts = accountRepository.observeActiveAccounts().first()
        val payload = buildJsonObject {
            put(
                "accounts",
                buildJsonArray {
                    accounts.forEach { account ->
                        addJsonObject {
                            put("id", account.id)
                            put("name", account.name)
                            put("alias", account.alias)
                            put("type", account.type.name)
                            put("currency", account.currency.name)
                            put("currentBalance", account.currentBalance.toPlainString())
                            put("currentDebt", account.currentDebt.toPlainString())
                            put("lastFourDigits", account.lastFourDigits)
                        }
                    }
                },
            )
        }
        return McpDispatchResult(HTTP_OK, payload.toString())
    }

    private suspend fun handleGetDebtRecommendations(arguments: JsonObject): McpDispatchResult {
        val rawStrategy = arguments.stringOrNull("strategy")
        val strategy = if (rawStrategy == null) {
            DebtStrategy.AVALANCHE
        } else {
            DebtStrategy.entries.firstOrNull { it.name.equals(rawStrategy, ignoreCase = true) }
        }
        if (strategy == null) {
            return errorResult(ERROR_INVALID_STRATEGY)
        }
        val recommendations = getDebtPaymentRecommendationsUseCase(strategy).first()
        val payload = buildJsonObject {
            put("strategy", strategy.name)
            put("educationalMaterial", true)
            put(
                "recommendations",
                buildJsonArray {
                    recommendations.forEach { item ->
                        addJsonObject {
                            put("rank", item.rank)
                            put("accountId", item.account.id)
                            put("accountName", item.account.name)
                            put("accountAlias", item.account.alias)
                            put("currency", item.account.currency.name)
                            put("debtMxn", item.debtMxn.toPlainString())
                            put("minimumPaymentMxn", item.minimumPaymentMxn?.toPlainString())
                            put("annualInterestRate", item.annualInterestRate?.toPlainString())
                        }
                    }
                },
            )
        }
        return McpDispatchResult(HTTP_OK, payload.toString())
    }

    private suspend fun handleAddTransaction(arguments: JsonObject): McpDispatchResult {
        val transaction = parseTransaction(arguments)
            ?: return errorResult(ERROR_INVALID_ARGUMENTS)
        return when (val result = addTransactionUseCase(transaction)) {
            is DomainResult.Success -> McpDispatchResult(
                statusCode = HTTP_OK,
                bodyJson = buildJsonObject {
                    put("transactionId", result.value)
                }.toString(),
            )
            is DomainResult.Failure -> errorResult(result.error.toString())
        }
    }

    private fun parseTransaction(arguments: JsonObject): Transaction? {
        val accountId = arguments.longOrNull("accountId")
        val categoryId = arguments.longOrNull("categoryId")
        val amount = arguments.stringOrNull("amount")?.let(::parseBigDecimalOrNull)
        val concept = arguments.stringOrNull("concept")
        val type = arguments.enumOrDefault("type", TransactionType.EXPENSE, TransactionType.entries)
        val kind = arguments.enumOrDefault("kind", TransactionKind.PURCHASE, TransactionKind.entries)
        val date = parseDateOrDefault(arguments.stringOrNull("date"))
        val targetAccountId = arguments.optionalLongOrNull("targetAccountId")
        val hasInvalidTarget = arguments.containsKey("targetAccountId") &&
            arguments["targetAccountId"] !is JsonNull &&
            targetAccountId == null

        return if (
            accountId == null ||
            categoryId == null ||
            amount == null ||
            concept == null ||
            type == null ||
            kind == null ||
            date == null ||
            hasInvalidTarget
        ) {
            null
        } else {
            Transaction(
                date = date,
                accountId = accountId,
                targetAccountId = targetAccountId,
                categoryId = categoryId,
                concept = concept,
                amount = amount,
                type = type,
                kind = kind,
            )
        }
    }

    private fun parseRequestObject(rawBody: String): JsonObject? = try {
        json.parseToJsonElement(rawBody).jsonObject
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun parseBigDecimalOrNull(raw: String): BigDecimal? = try {
        BigDecimal(raw.trim())
    } catch (_: NumberFormatException) {
        null
    }

    private fun parseDateOrDefault(rawDate: String?): LocalDate? = if (rawDate == null) {
        Clock.System.todayIn(TimeZone.currentSystemDefault())
    } else {
        try {
            LocalDate.parse(rawDate)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun errorResult(message: String): McpDispatchResult = McpDispatchResult(
        statusCode = HTTP_BAD_REQUEST,
        bodyJson = buildJsonObject {
            put("error", message)
        }.toString(),
    )

    companion object {
        const val TOOL_ADD_TRANSACTION: String = "add_transaction"
        const val TOOL_GET_ACCOUNT_BALANCES: String = "get_account_balances"
        const val TOOL_GET_DEBT_RECOMMENDATIONS: String = "get_debt_recommendations"
        const val TOOL_LIST_CATEGORIES: String = "list_categories"

        val SUPPORTED_TOOLS: List<String> = listOf(
            TOOL_ADD_TRANSACTION,
            TOOL_GET_ACCOUNT_BALANCES,
            TOOL_GET_DEBT_RECOMMENDATIONS,
            TOOL_LIST_CATEGORIES,
        )

        private const val HTTP_OK = 200
        private const val HTTP_BAD_REQUEST = 400
        private const val FIELD_NAME = "name"
        private const val FIELD_ARGUMENTS = "arguments"
        private const val ERROR_INVALID_JSON = "invalid_json"
        private const val ERROR_MISSING_TOOL_NAME = "missing_tool_name"
        private const val ERROR_UNKNOWN_TOOL = "unknown_tool"
        private const val ERROR_INVALID_STRATEGY = "invalid_strategy"
        private const val ERROR_INVALID_ARGUMENTS = "invalid_arguments"
    }
}

private fun JsonObject.stringOrNull(key: String): String? {
    val primitive = this[key] as? JsonPrimitive
    return primitive?.takeUnless { it is JsonNull }?.contentOrNull
}

private fun JsonObject.longOrNull(key: String): Long? {
    val primitive = this[key] as? JsonPrimitive
    return primitive?.takeUnless { it is JsonNull }?.let { it.longOrNull ?: it.contentOrNull?.toLongOrNull() }
}

private fun JsonObject.optionalLongOrNull(key: String): Long? =
    if (containsKey(key)) longOrNull(key) else null

private fun <T : Enum<T>> JsonObject.enumOrDefault(
    key: String,
    defaultValue: T,
    entries: List<T>,
): T? {
    val raw = stringOrNull(key)
    return if (raw == null) {
        defaultValue
    } else {
        entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}
