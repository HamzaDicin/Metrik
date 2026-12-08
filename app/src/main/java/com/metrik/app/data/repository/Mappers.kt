package com.metrik.app.data.repository

import com.metrik.app.data.db.BoqItemEntity
import com.metrik.app.data.db.BoqItemWithMaterials
import com.metrik.app.data.db.BoqMaterialEntity
import com.metrik.app.data.db.CustomCurrencyEntity
import com.metrik.app.data.db.PriceItemEntity
import com.metrik.app.data.db.ProjectEntity
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.currency.Currency
import com.metrik.domain.pricebook.PriceItem
import com.metrik.domain.project.BoqItem
import com.metrik.domain.project.CustomLine
import com.metrik.domain.project.Project
import com.metrik.domain.project.ProjectCostSettings

internal fun ProjectEntity.toDomain() = Project(
    id = id, uuid = uuid, name = name, client = client, location = location,
    dateEpochDay = dateEpochDay, notes = notes, currencyCode = currencyCode, archived = archived,
    costSettings = ProjectCostSettings(laborMode, laborValue, contingencyPercent, taxPercent),
    createdAt = createdAt, updatedAt = updatedAt,
)

internal fun Project.toEntity() = ProjectEntity(
    id = id, uuid = uuid, name = name.trim(), client = client.trim(), location = location.trim(),
    dateEpochDay = dateEpochDay, notes = notes, currencyCode = currencyCode, archived = archived,
    laborMode = costSettings.laborMode, laborValue = costSettings.laborValue,
    contingencyPercent = costSettings.contingencyPercent, taxPercent = costSettings.taxPercent,
    createdAt = createdAt, updatedAt = updatedAt,
)

internal fun BoqItemWithMaterials.toDomain() = BoqItem(
    id = item.id, uuid = item.uuid, projectId = item.projectId, phase = item.phase, kind = item.kind,
    title = item.title, calculatorType = item.calculatorType, inputJson = item.inputJson, summary = item.summary,
    materials = materials.sortedBy { it.id }.map { MaterialLine(it.type, it.quantity, it.spec) },
    custom = item.customQuantity?.let {
        CustomLine(it, item.customUnit.orEmpty(), item.customUnitPrice ?: 0.0, item.customWastePercent ?: 0.0)
    },
    sortOrder = item.sortOrder, createdAt = item.createdAt, updatedAt = item.updatedAt,
)

internal fun BoqItem.toEntity() = BoqItemEntity(
    id = id, uuid = uuid, projectId = projectId, phase = phase, kind = kind, title = title.trim(),
    calculatorType = calculatorType, inputJson = inputJson, summary = summary,
    customQuantity = custom?.quantity, customUnit = custom?.unit, customUnitPrice = custom?.unitPrice,
    customWastePercent = custom?.wastePercent, sortOrder = sortOrder, createdAt = createdAt, updatedAt = updatedAt,
)

internal fun MaterialLine.toEntity(itemId: Long) = BoqMaterialEntity(itemId = itemId, type = type, spec = spec, quantity = quantity)

internal fun PriceItemEntity.toDomain() = PriceItem(
    id = id, materialType = materialType, spec = spec, name = name, packUnit = packUnit, packSize = packSize,
    wholePacks = wholePacks, price = price, currencyCode = currencyCode, updatedAt = updatedAt,
)

internal fun PriceItem.toEntity(now: Long) = PriceItemEntity(
    id = id, materialType = materialType, spec = spec.trim(), name = name?.trim()?.ifEmpty { null },
    packUnit = packUnit, packSize = packSize, wholePacks = wholePacks, price = price,
    currencyCode = currencyCode, updatedAt = now,
)

internal fun CustomCurrencyEntity.toDomain() = Currency(
    code = code, symbol = symbol, nameEn = name, nameFr = name, decimals = decimals,
    symbolPosition = symbolPosition, numberStyle = numberStyle, isCustom = true,
)

internal fun Currency.toCustomEntity() = CustomCurrencyEntity(code, symbol, nameEn, decimals, symbolPosition, numberStyle)
