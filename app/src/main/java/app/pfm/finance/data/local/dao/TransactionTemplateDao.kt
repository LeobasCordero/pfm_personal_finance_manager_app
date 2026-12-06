package app.pfm.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import app.pfm.finance.data.local.entity.TransactionTemplateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionTemplateDao {
    @Query("SELECT * FROM transaction_templates WHERE is_active = 1 ORDER BY name ASC, id ASC")
    fun observeActiveTemplates(): Flow<List<TransactionTemplateEntity>>

    @Query("SELECT * FROM transaction_templates ORDER BY id ASC")
    suspend fun getAll(): List<TransactionTemplateEntity>

    @Query("SELECT * FROM transaction_templates WHERE id = :id")
    suspend fun getById(id: Long): TransactionTemplateEntity?

    @Upsert
    suspend fun upsert(entity: TransactionTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TransactionTemplateEntity>)

    @Query("UPDATE transaction_templates SET is_active = 0 WHERE id = :id")
    suspend fun deactivate(id: Long)

    @Query("DELETE FROM transaction_templates")
    suspend fun deleteAll()
}
