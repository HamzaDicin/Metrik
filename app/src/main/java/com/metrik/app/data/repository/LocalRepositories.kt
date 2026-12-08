package com.metrik.app.data.repository

import androidx.room.withTransaction
import com.metrik.app.data.db.MetrikDatabase
import com.metrik.domain.currency.Currency
import com.metrik.domain.currency.CurrencyCatalog
import com.metrik.domain.pricebook.DefaultPriceBook
import com.metrik.domain.pricebook.PriceItem
import com.metrik.domain.project.BoqItem
import com.metrik.domain.project.BoqRepository
import com.metrik.domain.project.CustomCurrencyRepository
import com.metrik.domain.project.PriceBookRepository
import com.metrik.domain.project.Project
import com.metrik.domain.project.ProjectRepository
import com.metrik.domain.project.ProjectSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalProjectRepository @Inject constructor(
    private val db: MetrikDatabase,
    private val clock: IdClock,
) : ProjectRepository {
    private val dao get() = db.projectDao()
    private val boq get() = db.boqDao()

    override fun observeProjects(archived: Boolean): Flow<List<ProjectSummary>> =
        dao.observeAll(archived).map { list -> list.map { ProjectSummary(it.project.toDomain(), it.itemCount) } }

    override fun observeProject(id: Long): Flow<Project?> = dao.observe(id).map { it?.toDomain() }

    override suspend fun create(project: Project): Long {
        require(project.name.isNotBlank()) { "Project name is required" }
        val now = clock.now()
        return dao.insert(project.copy(id = 0, uuid = project.uuid.ifBlank { clock.newUuid() }, createdAt = now, updatedAt = now).toEntity())
    }

    override suspend fun update(project: Project) {
        require(project.name.isNotBlank()) { "Project name is required" }
        dao.update(project.copy(updatedAt = clock.now()).toEntity())
    }

    override suspend fun duplicate(id: Long, newName: String): Long = db.withTransaction {
        val source = dao.get(id) ?: error("Project $id not found")
        val now = clock.now()
        val copyId = dao.insert(
            source.copy(id = 0, uuid = clock.newUuid(), name = newName.trim().ifEmpty { source.name },
                archived = false, createdAt = now, updatedAt = now),
        )
        for (row in boq.getItems(id)) {
            val newItemId = boq.insertItem(row.item.copy(id = 0, uuid = clock.newUuid(), projectId = copyId, createdAt = now, updatedAt = now))
            boq.insertMaterials(row.materials.map { it.copy(id = 0, itemId = newItemId) })
        }
        copyId
    }

    override suspend fun setArchived(id: Long, archived: Boolean) = dao.setArchived(id, archived, clock.now())

    override suspend fun delete(id: Long) = dao.delete(id)
}

@Singleton
class LocalBoqRepository @Inject constructor(
    private val db: MetrikDatabase,
    private val clock: IdClock,
) : BoqRepository {
    private val dao get() = db.boqDao()

    override fun observeItems(projectId: Long): Flow<List<BoqItem>> =
        dao.observeItems(projectId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun getItem(id: Long): BoqItem? = dao.getItem(id)?.toDomain()

    override suspend fun save(item: BoqItem): Long = db.withTransaction {
        val now = clock.now()
        val id = if (item.id == 0L) {
            val order = dao.nextSortOrder(item.projectId, item.phase)
            dao.insertItem(
                item.copy(uuid = item.uuid.ifBlank { clock.newUuid() }, sortOrder = order, createdAt = now, updatedAt = now).toEntity(),
            )
        } else {
            dao.updateItem(item.copy(updatedAt = now).toEntity())
            dao.deleteMaterials(item.id)
            item.id
        }
        if (item.materials.isNotEmpty()) dao.insertMaterials(item.materials.map { it.toEntity(id) })
        db.projectDao().touch(item.projectId, now)
        id
    }

    override suspend fun delete(id: Long) = db.withTransaction {
        val projectId = dao.projectIdOf(id)
        dao.deleteItem(id)
        projectId?.let { db.projectDao().touch(it, clock.now()) }
        Unit
    }
}

@Singleton
class LocalPriceBookRepository @Inject constructor(
    private val db: MetrikDatabase,
    private val clock: IdClock,
) : PriceBookRepository {
    private val dao get() = db.priceBookDao()

    override fun observe(currencyCode: String): Flow<List<PriceItem>> =
        dao.observe(currencyCode).map { list -> list.map { it.toDomain() } }

    override suspend fun upsert(item: PriceItem): Long {
        require(item.price >= 0 && !item.price.isNaN() && !item.price.isInfinite()) { "Price must be a positive number" }
        require(item.packSize > 0 && item.packSize.isFinite()) { "Pack size must be positive" }
        return db.withTransaction {
            val entity = item.toEntity(clock.now())
            // One entry per currency, material and variant: editing onto an existing key replaces it.
            val clash = dao.find(entity.currencyCode, entity.materialType, entity.spec)
            if (clash != null && clash.id != entity.id) {
                if (entity.id != 0L) dao.delete(entity.id)
                dao.upsert(entity.copy(id = clash.id))
                clash.id
            } else {
                val id = dao.upsert(entity)
                if (entity.id != 0L) entity.id else id
            }
        }
    }

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun ensureSeeded(currencyCode: String) = db.withTransaction {
        if (dao.count(currencyCode) == 0) {
            val now = clock.now()
            // IGNORE keeps any entry that already exists for this currency/material/spec.
            dao.insertAllIgnore(DefaultPriceBook.items(currencyCode).map { it.toEntity(now) })
        }
    }
}

@Singleton
class LocalCustomCurrencyRepository @Inject constructor(
    private val db: MetrikDatabase,
) : CustomCurrencyRepository {
    override fun observe(): Flow<List<Currency>> = db.customCurrencyDao().observe().map { l -> l.map { it.toDomain() } }

    override suspend fun save(currency: Currency) {
        require(currency.isCustom) { "Only custom currencies are stored" }
        require(CurrencyCatalog.find(currency.code) == null) { "${currency.code} is already a built-in currency" }
        db.customCurrencyDao().upsert(currency.toCustomEntity())
    }

    override suspend fun delete(code: String) = db.customCurrencyDao().delete(code)
}
