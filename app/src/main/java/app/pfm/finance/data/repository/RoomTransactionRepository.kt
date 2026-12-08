package app.pfm.finance.data.repository

import androidx.room.withTransaction
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.data.local.dao.AccountDao
import app.pfm.finance.data.local.dao.SavingsGoalDao
import app.pfm.finance.data.local.dao.TransactionDao
import app.pfm.finance.data.local.dao.TransactionQueryBuilder
import app.pfm.finance.data.local.database.PfmDatabase
import app.pfm.finance.data.mapper.toDomain
import app.pfm.finance.data.mapper.toEntity
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionFilter
import app.pfm.finance.domain.repository.TransactionRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomTransactionRepository @Inject constructor(
    private val database: PfmDatabase,
    private val accountDao: AccountDao,
    private val transactionDao: TransactionDao,
    private val savingsGoalDao: SavingsGoalDao,
) : TransactionRepository {
    override suspend fun recordTransaction(
        transaction: Transaction,
        updatedSource: Account,
        updatedTarget: Account?,
        pairedTransaction: Transaction?,
        goalContribution: GoalContribution?,
        goalCurrency: CurrencyCode?,
    ): Long = database.withTransaction {
        val insertedId = transactionDao.insert(transaction.toEntity(updatedSource.currency))
        if (pairedTransaction != null && updatedTarget != null) {
            transactionDao.insert(pairedTransaction.toEntity(updatedTarget.currency))
        }
        accountDao.upsert(updatedSource.toEntity())
        if (updatedTarget != null) {
            accountDao.upsert(updatedTarget.toEntity())
        }
        if (goalContribution != null && goalCurrency != null) {
            savingsGoalDao.insertContribution(
                goalContribution.copy(transactionId = insertedId).toEntity(goalCurrency),
            )
        }
        insertedId
    }

    override fun observeFiltered(filter: TransactionFilter): Flow<List<Transaction>> {
        val query = TransactionQueryBuilder.build(filter)
        return transactionDao.observeFiltered(query).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun getById(id: Long): Transaction? =
        transactionDao.getById(id)?.toDomain()
}
