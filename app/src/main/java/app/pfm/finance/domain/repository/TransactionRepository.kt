package app.pfm.finance.domain.repository

import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionFilter
import kotlinx.coroutines.flow.Flow

interface TransactionRepository {
    suspend fun recordTransaction(
        transaction: Transaction,
        updatedSource: Account,
        updatedTarget: Account?,
    ): Long

    fun observeFiltered(filter: TransactionFilter): Flow<List<Transaction>>
    suspend fun getById(id: Long): Transaction?
}
