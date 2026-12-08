package com.metrik.domain.project

import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.cost.CostSettings
import com.metrik.domain.cost.LaborCost
import com.metrik.domain.model.CalculatorType
import com.metrik.domain.model.WorkPhase

enum class LaborMode { FLAT, PERCENT }

/** Project-level costing options. Percentages are 0–100. */
data class ProjectCostSettings(
    val laborMode: LaborMode = LaborMode.PERCENT,
    val laborValue: Double = 0.0,
    val contingencyPercent: Double = 0.0,
    val taxPercent: Double = 0.0,
) {
    fun toCostSettings() = CostSettings(
        labor = when (laborMode) {
            LaborMode.FLAT -> LaborCost.Flat(laborValue)
            LaborMode.PERCENT -> LaborCost.PercentOfMaterials(laborValue)
        },
        contingencyPercent = contingencyPercent,
        taxPercent = taxPercent,
    )
}

/**
 * A construction project (chantier). [uuid] is a stable, device-independent id
 * so records can later be synced to a server without id clashes.
 * [dateEpochDay] is a calendar date (days since 1970-01-01).
 */
data class Project(
    val id: Long = 0,
    val uuid: String,
    val name: String,
    val client: String = "",
    val location: String = "",
    val dateEpochDay: Long,
    val notes: String = "",
    val currencyCode: String,
    val archived: Boolean = false,
    val costSettings: ProjectCostSettings = ProjectCostSettings(),
    val createdAt: Long,
    val updatedAt: Long,
)

data class ProjectSummary(val project: Project, val itemCount: Int)

enum class BoqItemKind { CALCULATION, CUSTOM }

/** A free BOQ line priced by hand (e.g. "Site installation", lump sum). */
data class CustomLine(
    val quantity: Double,
    /** Free-text unit, e.g. "m²", "lump sum", "forfait". */
    val unit: String,
    val unitPrice: Double,
    val wastePercent: Double = 0.0,
)

/**
 * One line of the BOQ / DQE.
 * - CALCULATION items keep the calculator input ([inputJson]) so they can be
 *   reopened and edited, and the [materials] they produce.
 * - CUSTOM items carry a hand-priced [custom] line and no materials.
 */
data class BoqItem(
    val id: Long = 0,
    val uuid: String,
    val projectId: Long,
    val phase: WorkPhase,
    val kind: BoqItemKind,
    val title: String,
    val calculatorType: CalculatorType? = null,
    val inputJson: String? = null,
    /** One-line result shown in the BOQ, e.g. "2.4 m³ · 15 bags". */
    val summary: String = "",
    val materials: List<MaterialLine> = emptyList(),
    val custom: CustomLine? = null,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
) {
    init {
        require(kind != BoqItemKind.CUSTOM || custom != null) { "A custom item needs a custom line" }
        require(kind != BoqItemKind.CALCULATION || calculatorType != null) { "A calculation needs its calculator type" }
    }
}
