package app.pfm.finance.data.repository

import app.pfm.finance.data.local.dao.AccountDao
import app.pfm.finance.data.mapper.toDomain
import app.pfm.finance.data.mapper.toEntity
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.repository.AccountRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomAccountRepository @Inject constructor(
    private val accountDao: AccountDao,
) : AccountRepository {
    override fun observeActiveAccounts(): Flow<List<Account>> =
        accountDao.observeActive().map { entities -> entities.map { it.toDomain() } }

    override fun observeAllAccounts(): Flow<List<Account>> =
        accountDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getById(id: Long): Account? =
        accountDao.getById(id)?.toDomain()

    override suspend fun save(account: Account): Long {
        val rowId = accountDao.upsert(account.toEntity())
        return if (rowId == UPSERT_UPDATED_ROW_ID) account.id else rowId
    }

    override suspend fun deactivate(id: Long) {
        accountDao.deactivate(id)
    }

    companion object {
        private const val UPSERT_UPDATED_ROW_ID = -1L
    }
}
