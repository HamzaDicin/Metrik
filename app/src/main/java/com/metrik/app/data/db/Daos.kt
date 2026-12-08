package com.metrik.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.metrik.domain.calculator.common.MaterialType
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query(
        """
        SELECT p.*, (SELECT COUNT(*) FROM boq_items i WHERE i.project_id = p.id) AS item_count
        FROM projects p WHERE p.archived = :archived ORDER BY p.updated_at DESC, p.id DESC
        """,
    )
    fun observeAll(archived: Boolean): Flow<List<ProjectWithCount>>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observe(id: Long): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun get(id: Long): ProjectEntity?

    @Insert
    suspend fun insert(project: ProjectEntity): Long

    @Update
    suspend fun update(project: ProjectEntity)

    @Query("UPDATE projects SET archived = :archived, updated_at = :now WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean, now: Long)

    @Query("UPDATE projects SET updated_at = :now WHERE id = :id")
    suspend fun touch(id: Long, now: Long)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface BoqDao {
    @Transaction
    @Query("SELECT * FROM boq_items WHERE project_id = :projectId ORDER BY phase, sort_order, id")
    fun observeItems(projectId: Long): Flow<List<BoqItemWithMaterials>>

    @Transaction
    @Query("SELECT * FROM boq_items WHERE project_id = :projectId ORDER BY phase, sort_order, id")
    suspend fun getItems(projectId: Long): List<BoqItemWithMaterials>

    @Transaction
    @Query("SELECT * FROM boq_items WHERE id = :id")
    suspend fun getItem(id: Long): BoqItemWithMaterials?

    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM boq_items WHERE project_id = :projectId AND phase = :phase")
    suspend fun nextSortOrder(projectId: Long, phase: com.metrik.domain.model.WorkPhase): Int

    @Insert
    suspend fun insertItem(item: BoqItemEntity): Long

    @Update
    suspend fun updateItem(item: BoqItemEntity)

    @Insert
    suspend fun insertMaterials(materials: List<BoqMaterialEntity>)

    @Query("DELETE FROM boq_materials WHERE item_id = :itemId")
    suspend fun deleteMaterials(itemId: Long)

    @Query("SELECT project_id FROM boq_items WHERE id = :id")
    suspend fun projectIdOf(id: Long): Long?

    @Query("DELETE FROM boq_items WHERE id = :id")
    suspend fun deleteItem(id: Long)
}

@Dao
interface PriceBookDao {
    @Query("SELECT * FROM price_items WHERE currency_code = :currency ORDER BY material_type, spec")
    fun observe(currency: String): Flow<List<PriceItemEntity>>

    @Query("SELECT COUNT(*) FROM price_items WHERE currency_code = :currency")
    suspend fun count(currency: String): Int

    @Query("SELECT * FROM price_items WHERE currency_code = :currency AND material_type = :type AND spec = :spec LIMIT 1")
    suspend fun find(currency: String, type: MaterialType, spec: String): PriceItemEntity?

    @Upsert
    suspend fun upsert(item: PriceItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(items: List<PriceItemEntity>)

    @Query("DELETE FROM price_items WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface CustomCurrencyDao {
    @Query("SELECT * FROM custom_currencies ORDER BY code")
    fun observe(): Flow<List<CustomCurrencyEntity>>

    @Upsert
    suspend fun upsert(currency: CustomCurrencyEntity)

    @Query("DELETE FROM custom_currencies WHERE code = :code")
    suspend fun delete(code: String)
}
