package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.MonthRolloverStatus
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.PreferencesRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

class CheckMonthRolloverUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
    private val preferencesRepository: PreferencesRepository,
) {
    fun observeStatus(
        today: LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault()),
    ): Flow<MonthRolloverStatus> {
        val currentMonth = YearMonthKey(year = today.year, month = today.monthNumber)
        return combine(
            accountRepository.observeActiveAccounts(),
            preferencesRepository.observePreferences(),
        ) { activeAccounts, preferences ->
            val lastReconciled = preferences.lastReconciledMonth
            val needsReconciliation = activeAccounts.isNotEmpty() &&
                (lastReconciled == null || isEarlier(lastReconciled, currentMonth))
            MonthRolloverStatus(
                currentMonth = currentMonth,
                lastReconciledMonth = lastReconciled,
                needsReconciliation = needsReconciliation,
                activeAccountCount = activeAccounts.size,
            )
        }
    }

    suspend fun confirmCurrentBalances(
        month: YearMonthKey = currentYearMonth(),
    ): DomainResult<Unit> {
        preferencesRepository.updateLastReconciledMonth(month)
        return DomainResult.Success(Unit)
    }

    private fun isEarlier(first: YearMonthKey, second: YearMonthKey): Boolean =
        first.year < second.year || (first.year == second.year && first.month < second.month)

    private fun currentYearMonth(): YearMonthKey {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        return YearMonthKey(year = today.year, month = today.monthNumber)
    }
}
