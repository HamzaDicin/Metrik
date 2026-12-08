package com.metrik.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.currency.NumberStyle
import com.metrik.domain.currency.SymbolPosition
import com.metrik.domain.model.CalculatorType
import com.metrik.domain.model.WorkPhase
import com.metrik.domain.pricebook.PackUnit
import com.metrik.domain.project.BoqItemKind
import com.metrik.domain.project.LaborMode

@Entity(tableName = "projects", indices = [Index(value = ["uuid"], unique = true), Index("archived")])
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String,
    val name: String,
    val client: String,
    val location: String,
    @ColumnInfo(name = "date_epoch_day") val dateEpochDay: Long,
    val notes: String,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    val archived: Boolean,
    @ColumnInfo(name = "labor_mode") val laborMode: LaborMode,
    @ColumnInfo(name = "labor_value") val laborValue: Double,
    @ColumnInfo(name = "contingency_percent") val contingencyPercent: Double,
    @ColumnInfo(name = "tax_percent") val taxPercent: Double,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

data class ProjectWithCount(
    @Embedded val project: ProjectEntity,
    @ColumnInfo(name = "item_count") val itemCount: Int,
)

@Entity(
    tableName = "boq_items",
    foreignKeys = [ForeignKey(ProjectEntity::class, ["id"], ["project_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("project_id"), Index(value = ["uuid"], unique = true)],
)
data class BoqItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String,
    @ColumnInfo(name = "project_id") val projectId: Long,
    val phase: WorkPhase,
    val kind: BoqItemKind,
    val title: String,
    @ColumnInfo(name = "calculator_type") val calculatorType: CalculatorType?,
    @ColumnInfo(name = "input_json") val inputJson: String?,
    val summary: String,
    @ColumnInfo(name = "custom_quantity") val customQuantity: Double?,
    @ColumnInfo(name = "custom_unit") val customUnit: String?,
    @ColumnInfo(name = "custom_unit_price") val customUnitPrice: Double?,
    @ColumnInfo(name = "custom_waste_percent") val customWastePercent: Double?,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/** Materials produced by a calculation, stored in base units (kg, m³, L, pcs). */
@Entity(
    tableName = "boq_materials",
    foreignKeys = [ForeignKey(BoqItemEntity::class, ["id"], ["item_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("item_id")],
)
data class BoqMaterialEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "item_id") val itemId: Long,
    val type: MaterialType,
    val spec: String,
    val quantity: Double,
)

data class BoqItemWithMaterials(
    @Embedded val item: BoqItemEntity,
    @Relation(parentColumn = "id", entityColumn = "item_id") val materials: List<BoqMaterialEntity>,
)

@Entity(
    tableName = "price_items",
    indices = [Index(value = ["currency_code", "material_type", "spec"], unique = true)],
)
data class PriceItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "material_type") val materialType: MaterialType,
    val spec: String,
    val name: String?,
    @ColumnInfo(name = "pack_unit") val packUnit: PackUnit,
    @ColumnInfo(name = "pack_size") val packSize: Double,
    @ColumnInfo(name = "whole_packs") val wholePacks: Boolean,
    val price: Double,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "custom_currencies")
data class CustomCurrencyEntity(
    @PrimaryKey val code: String,
    val symbol: String,
    val name: String,
    val decimals: Int,
    @ColumnInfo(name = "symbol_position") val symbolPosition: SymbolPosition,
    @ColumnInfo(name = "number_style") val numberStyle: NumberStyle,
)
