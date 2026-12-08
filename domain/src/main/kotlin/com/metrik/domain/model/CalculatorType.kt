package com.metrik.domain.model

/** Work phase / trade a calculation belongs to inside a project BOQ (DQE). */
enum class WorkPhase {
    EARTHWORKS,
    SUBSTRUCTURE,
    SUPERSTRUCTURE,
    MASONRY,
    FINISHING,
    ROOFING,
    CUSTOM,
}

/** Every calculator module offered in the Calculator Hub. */
enum class CalculatorType(val defaultPhase: WorkPhase, val group: CalculatorGroup) {
    CONCRETE(WorkPhase.SUPERSTRUCTURE, CalculatorGroup.STRUCTURE),
    REBAR(WorkPhase.SUPERSTRUCTURE, CalculatorGroup.STRUCTURE),
    MASONRY(WorkPhase.MASONRY, CalculatorGroup.MASONRY_EARTHWORKS),
    EARTHWORKS(WorkPhase.EARTHWORKS, CalculatorGroup.MASONRY_EARTHWORKS),
    PLASTER(WorkPhase.FINISHING, CalculatorGroup.FINISHING),
    TILING(WorkPhase.FINISHING, CalculatorGroup.FINISHING),
    PAINTING(WorkPhase.FINISHING, CalculatorGroup.FINISHING),
    ROOFING(WorkPhase.ROOFING, CalculatorGroup.FINISHING),
    CONVERTER(WorkPhase.CUSTOM, CalculatorGroup.TOOLS),
}

enum class CalculatorGroup { STRUCTURE, MASONRY_EARTHWORKS, FINISHING, TOOLS }
