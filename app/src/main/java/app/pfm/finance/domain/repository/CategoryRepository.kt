package app.pfm.finance.domain.repository

import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {
    fun observeActiveCategories(type: CategoryType? = null): Flow<List<Category>>
    suspend fun getById(id: Long): Category?
    suspend fun save(category: Category): Long
    suspend fun deactivate(id: Long)
}
