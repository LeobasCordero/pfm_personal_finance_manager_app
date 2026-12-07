package app.pfm.finance.data.repository

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.core.util.MoneyConverter
import app.pfm.finance.data.local.dao.DebtStrategyPlanDao
import app.pfm.finance.data.local.entity.DebtStrategyPlanEntity
import app.pfm.finance.domain.model.DebtStrategy
import app.pfm.finance.domain.model.DebtStrategyPlan
import app.pfm.finance.domain.repository.DebtStrategyPlanRepository
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class RoomDebtStrategyPlanRepository @Inject constructor(
    private val dao: DebtStrategyPlanDao,
    private val json: Json,
) : DebtStrategyPlanRepository {
    override fun observeActivePlan(): Flow<DebtStrategyPlan?> =
        dao.observeLatest().map { entity -> entity?.toDomain(json) }

    override suspend fun savePlan(plan: DebtStrategyPlan): Long {
        dao.deleteAll()
        return dao.insert(plan.toEntity(json))
    }

    override suspend fun clearPlan() {
        dao.deleteAll()
    }
}

private fun DebtStrategyPlan.toEntity(json: Json): DebtStrategyPlanEntity {
    val serializedDebts = initialAccountDebtsMxn.entries.associate { (accountId, amount) ->
        accountId.toString() to amount.toPlainString()
    }
    return DebtStrategyPlanEntity(
        id = id,
        strategy = strategy.name,
        createdDate = createdDate,
        initialTotalDebtMxnMinor = MoneyConverter.toMinorUnits(initialTotalDebtMxn, CurrencyCode.MXN),
        initialAccountDebtsJson = json.encodeToString(serializedDebts),
    )
}

private fun DebtStrategyPlanEntity.toDomain(json: Json): DebtStrategyPlan {
    val parsedStrategy = runCatching { DebtStrategy.valueOf(strategy) }
        .getOrDefault(DebtStrategy.AVALANCHE)
    val parsedMap = runCatching {
        json.decodeFromString<Map<String, String>>(initialAccountDebtsJson)
            .mapNotNull { (key, value) ->
                val accountId = key.toLongOrNull()
                val debt = runCatching { BigDecimal(value) }.getOrNull()
                if (accountId != null && debt != null) accountId to debt else null
            }
            .toMap()
    }.getOrDefault(emptyMap())
    return DebtStrategyPlan(
        id = id,
        strategy = parsedStrategy,
        createdDate = createdDate,
        initialTotalDebtMxn = MoneyConverter.fromMinorUnits(initialTotalDebtMxnMinor, CurrencyCode.MXN),
        initialAccountDebtsMxn = parsedMap,
    )
}
