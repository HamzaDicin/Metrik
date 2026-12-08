package com.metrik.domain.project

import com.metrik.domain.currency.Currency
import com.metrik.domain.pricebook.PriceItem
import kotlinx.coroutines.flow.Flow

/**
 * Persistence contracts. The app binds local (Room) implementations; a
 * cloud-synced implementation can be bound instead without touching callers.
 */
interface ProjectRepository {
    fun observeProjects(archived: Boolean = false): Flow<List<ProjectSummary>>
    fun observeProject(id: Long): Flow<Project?>
    suspend fun create(project: Project): Long
    suspend fun update(project: Project)
    /** Copies the project and all its BOQ items; returns the new project's id. */
    suspend fun duplicate(id: Long, newName: String): Long
    suspend fun setArchived(id: Long, archived: Boolean)
    suspend fun delete(id: Long)
}

interface BoqRepository {
    fun observeItems(projectId: Long): Flow<List<BoqItem>>
    suspend fun getItem(id: Long): BoqItem?
    /** Inserts when [BoqItem.id] is 0, otherwise replaces the item and its materials. */
    suspend fun save(item: BoqItem): Long
    suspend fun delete(id: Long)
}

interface PriceBookRepository {
    fun observe(currencyCode: String): Flow<List<PriceItem>>
    suspend fun upsert(item: PriceItem): Long
    suspend fun delete(id: Long)
    /** Adds the default catalogue for [currencyCode] if it has no entries yet. */
    suspend fun ensureSeeded(currencyCode: String)
}

interface CustomCurrencyRepository {
    fun observe(): Flow<List<Currency>>
    suspend fun save(currency: Currency)
    suspend fun delete(code: String)
}
