package app.pfm.finance.domain.repository

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionFilter
import kotlinx.coroutines.flow.Flow

interface TransactionRepository {
    suspend fun recordTransaction(
        transaction: Transaction,
        updatedSource: Account,
        updatedTarget: Account?,
        pairedTransaction: Transaction? = null,
        goalContribution: GoalContribution? = null,
        goalCurrency: CurrencyCode? = null,
    ): Long

    fun observeFiltered(filter: TransactionFilter): Flow<List<Transaction>>
    suspend fun getById(id: Long): Transaction?
}
