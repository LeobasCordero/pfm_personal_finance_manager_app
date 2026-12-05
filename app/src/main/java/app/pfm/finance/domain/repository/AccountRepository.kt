package app.pfm.finance.domain.repository

import app.pfm.finance.domain.model.Account
import kotlinx.coroutines.flow.Flow

interface AccountRepository {
    fun observeActiveAccounts(): Flow<List<Account>>
    fun observeAllAccounts(): Flow<List<Account>>
    suspend fun getById(id: Long): Account?
    suspend fun save(account: Account): Long
    suspend fun deactivate(id: Long)
}
