package com.metrik.app.ui.calculators.form

import com.metrik.domain.model.CalculatorType

object Specs {
    fun of(type: CalculatorType): CalculatorSpec? = when (type) {
        CalculatorType.CONCRETE -> ConcreteSpec
        CalculatorType.REBAR -> RebarSpec
        CalculatorType.MASONRY -> MasonrySpec
        CalculatorType.EARTHWORKS -> EarthworksSpec
        CalculatorType.PLASTER -> PlasterSpec
        CalculatorType.TILING -> TilingSpec
        CalculatorType.PAINTING -> PaintSpec
        CalculatorType.ROOFING -> RoofingSpec
        CalculatorType.CONVERTER -> null
    }
}
