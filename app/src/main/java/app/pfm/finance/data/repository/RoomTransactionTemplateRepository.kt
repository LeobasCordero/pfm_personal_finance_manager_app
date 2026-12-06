package app.pfm.finance.data.repository

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.data.local.dao.AccountDao
import app.pfm.finance.data.local.dao.TransactionTemplateDao
import app.pfm.finance.data.mapper.toDomain
import app.pfm.finance.data.mapper.toEntity
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.repository.TransactionTemplateRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class RoomTransactionTemplateRepository @Inject constructor(
    private val templateDao: TransactionTemplateDao,
    private val accountDao: AccountDao,
) : TransactionTemplateRepository {
    override fun observeActiveTemplates(): Flow<List<TransactionTemplate>> = combine(
        templateDao.observeActiveTemplates(),
        accountDao.observeAll(),
    ) { templates, accounts ->
        val currencyByAccountId = accounts.associate { account ->
            account.id to parseCurrency(account.currency)
        }
        templates.map { entity ->
            val currency = currencyByAccountId[entity.accountId] ?: CurrencyCode.MXN
            entity.toDomain(currency)
        }
    }

    override suspend fun getTemplateById(id: Long): TransactionTemplate? {
        val entity = templateDao.getById(id) ?: return null
        val currency = accountDao.getById(entity.accountId)?.currency?.let(::parseCurrency)
            ?: CurrencyCode.MXN
        return entity.toDomain(currency)
    }

    override suspend fun upsertTemplate(template: TransactionTemplate): Long {
        val account = requireNotNull(accountDao.getById(template.accountId)) {
            "Account ${template.accountId} not found"
        }
        val currency = parseCurrency(account.currency)
        val rowId = templateDao.upsert(template.toEntity(currency))
        return if (rowId == UPSERT_UPDATED_ROW_ID) template.id else rowId
    }

    override suspend fun deactivateTemplate(id: Long) {
        templateDao.deactivate(id)
    }

    private fun parseCurrency(raw: String): CurrencyCode =
        runCatching { CurrencyCode.valueOf(raw) }.getOrDefault(CurrencyCode.MXN)

    companion object {
        private const val UPSERT_UPDATED_ROW_ID = -1L
    }
}
