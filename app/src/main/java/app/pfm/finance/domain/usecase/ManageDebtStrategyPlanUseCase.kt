package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.DebtAccountProgress
import app.pfm.finance.domain.model.DebtAccountStatus
import app.pfm.finance.domain.model.DebtStrategy
import app.pfm.finance.domain.model.DebtStrategyPlan
import app.pfm.finance.domain.model.DebtStrategyStatus
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.DebtStrategyPlanRepository
import app.pfm.finance.domain.repository.PreferencesRepository
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

class ManageDebtStrategyPlanUseCase @Inject constructor(
    private val planRepository: DebtStrategyPlanRepository,
    private val accountRepository: AccountRepository,
    private val preferencesRepository: PreferencesRepository,
) {
    fun observeStatus(): Flow<DebtStrategyStatus?> = combine(
        planRepository.observeActivePlan(),
        accountRepository.observeActiveAccounts(),
        preferencesRepository.observePreferences(),
    ) { plan, accounts, preferences ->
        plan?.let { buildStatus(it, accounts, preferences) }
    }

    suspend fun activateStrategy(
        strategy: DebtStrategy,
        today: LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault()),
    ) {
        val accounts = accountRepository.observeActiveAccounts().first()
        val preferences = preferencesRepository.observePreferences().first()
        val debtMap = accounts
            .filter { it.type.isLiability && it.currentDebt > BigDecimal.ZERO }
            .associate { account ->
                account.id to convertToMxn(account.currentDebt, account.currency, preferences)
            }
        val totalDebt = debtMap.values
            .fold(BigDecimal.ZERO) { acc, value -> acc.add(value) }
            .setScale(MXN_SCALE, RoundingMode.HALF_UP)
        planRepository.savePlan(
            DebtStrategyPlan(
                strategy = strategy,
                createdDate = today,
                initialTotalDebtMxn = totalDebt,
                initialAccountDebtsMxn = debtMap,
            ),
        )
    }

    suspend fun clearStrategy() {
        planRepository.clearPlan()
    }

    private fun buildStatus(
        plan: DebtStrategyPlan,
        activeAccounts: List<Account>,
        preferences: AppPreferences,
    ): DebtStrategyStatus {
        val liabilities = activeAccounts.filter { it.type.isLiability }
        val ordered = orderForStrategy(liabilities, plan.strategy, preferences)
        val progressList = ordered.map { account ->
            val currentMxn = convertToMxn(account.currentDebt, account.currency, preferences)
            val initialMxn = plan.initialAccountDebtsMxn[account.id] ?: currentMxn
            val paidMxn = initialMxn.subtract(currentMxn).coerceAtLeast(BigDecimal.ZERO)
                .setScale(MXN_SCALE, RoundingMode.HALF_UP)
            val status = when {
                currentMxn <= BigDecimal.ZERO -> DebtAccountStatus.PAID_OFF
                paidMxn > BigDecimal.ZERO -> DebtAccountStatus.IN_PROGRESS
                else -> DebtAccountStatus.PENDING
            }
            DebtAccountProgress(
                account = account,
                initialDebtMxn = initialMxn.setScale(MXN_SCALE, RoundingMode.HALF_UP),
                currentDebtMxn = currentMxn,
                paidMxn = paidMxn,
                status = status,
            )
        }
        val currentTotal = progressList
            .fold(BigDecimal.ZERO) { acc, item -> acc.add(item.currentDebtMxn) }
            .setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val reduced = plan.initialTotalDebtMxn
            .subtract(currentTotal)
            .coerceAtLeast(BigDecimal.ZERO)
            .setScale(MXN_SCALE, RoundingMode.HALF_UP)
        val percent = if (plan.initialTotalDebtMxn > BigDecimal.ZERO) {
            reduced.multiply(HUNDRED)
                .divide(plan.initialTotalDebtMxn, 0, RoundingMode.DOWN)
                .toInt()
                .coerceIn(0, MAX_PERCENT)
        } else {
            if (currentTotal <= BigDecimal.ZERO) MAX_PERCENT else 0
        }
        val focusAccount = progressList.firstOrNull { it.status != DebtAccountStatus.PAID_OFF }
            ?.account?.let { it.alias.ifBlank { it.name } }
        return DebtStrategyStatus(
            plan = plan,
            currentTotalDebtMxn = currentTotal,
            reducedDebtMxn = reduced,
            progressPercent = percent,
            focusAccountName = focusAccount,
            accountProgress = progressList,
        )
    }

    private fun orderForStrategy(
        accounts: List<Account>,
        strategy: DebtStrategy,
        preferences: AppPreferences,
    ): List<Account> = when (strategy) {
        DebtStrategy.AVALANCHE -> accounts.sortedWith(
            compareByDescending<Account> { it.annualInterestRate ?: BigDecimal.ZERO }
                .thenByDescending { convertToMxn(it.currentDebt, it.currency, preferences) },
        )
        DebtStrategy.SNOWBALL -> accounts.sortedWith(
            compareBy<Account> { convertToMxn(it.currentDebt, it.currency, preferences) }
                .thenByDescending { it.annualInterestRate ?: BigDecimal.ZERO },
        )
    }

    private companion object {
        const val MAX_PERCENT = 100
        val MXN_SCALE: Int = CurrencyCode.MXN.minorUnitScale
        val HUNDRED: BigDecimal = BigDecimal(MAX_PERCENT)
    }
}
