package app.pfm.finance.data.repository

import app.pfm.finance.data.local.dao.CategoryDao
import app.pfm.finance.data.mapper.toDomain
import app.pfm.finance.data.mapper.toEntity
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.repository.CategoryRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomCategoryRepository @Inject constructor(
    private val categoryDao: CategoryDao,
) : CategoryRepository {
    override fun observeActiveCategories(type: CategoryType?): Flow<List<Category>> {
        val source = if (type == null) {
            categoryDao.observeActive()
        } else {
            categoryDao.observeActiveByType(type.name)
        }
        return source.map { entities -> entities.map { it.toDomain() } }
    }

    override suspend fun getById(id: Long): Category? =
        categoryDao.getById(id)?.toDomain()

    override suspend fun save(category: Category): Long {
        val rowId = categoryDao.upsert(category.toEntity())
        return if (rowId == UPSERT_UPDATED_ROW_ID) category.id else rowId
    }

    override suspend fun deactivate(id: Long) {
        categoryDao.deactivate(id)
    }

    companion object {
        private const val UPSERT_UPDATED_ROW_ID = -1L
    }
}
