package app.pfm.finance.domain.repository

import app.pfm.finance.domain.model.TransactionTemplate
import kotlinx.coroutines.flow.Flow

interface TransactionTemplateRepository {
    fun observeActiveTemplates(): Flow<List<TransactionTemplate>>

    suspend fun getTemplateById(id: Long): TransactionTemplate?

    suspend fun upsertTemplate(template: TransactionTemplate): Long

    suspend fun deactivateTemplate(id: Long)
}
