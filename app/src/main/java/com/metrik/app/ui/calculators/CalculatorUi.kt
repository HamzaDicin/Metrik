package com.metrik.app.ui.calculators

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Roofing
import androidx.compose.material.icons.filled.SquareFoot
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.ui.graphics.vector.ImageVector
import com.metrik.app.R
import com.metrik.domain.model.CalculatorGroup
import com.metrik.domain.model.CalculatorType
import com.metrik.domain.model.WorkPhase

@get:StringRes
val CalculatorType.titleRes: Int
    get() = when (this) {
        CalculatorType.CONCRETE -> R.string.calc_concrete
        CalculatorType.REBAR -> R.string.calc_rebar
        CalculatorType.MASONRY -> R.string.calc_masonry
        CalculatorType.EARTHWORKS -> R.string.calc_earthworks
        CalculatorType.PLASTER -> R.string.calc_plaster
        CalculatorType.TILING -> R.string.calc_tiling
        CalculatorType.PAINTING -> R.string.calc_painting
        CalculatorType.ROOFING -> R.string.calc_roofing
        CalculatorType.CONVERTER -> R.string.calc_converter
    }

@get:StringRes
val CalculatorType.descriptionRes: Int
    get() = when (this) {
        CalculatorType.CONCRETE -> R.string.calc_concrete_desc
        CalculatorType.REBAR -> R.string.calc_rebar_desc
        CalculatorType.MASONRY -> R.string.calc_masonry_desc
        CalculatorType.EARTHWORKS -> R.string.calc_earthworks_desc
        CalculatorType.PLASTER -> R.string.calc_plaster_desc
        CalculatorType.TILING -> R.string.calc_tiling_desc
        CalculatorType.PAINTING -> R.string.calc_painting_desc
        CalculatorType.ROOFING -> R.string.calc_roofing_desc
        CalculatorType.CONVERTER -> R.string.calc_converter_desc
    }

val CalculatorType.icon: ImageVector
    get() = when (this) {
        CalculatorType.CONCRETE -> Icons.Filled.ViewModule
        CalculatorType.REBAR -> Icons.Filled.Architecture
        CalculatorType.MASONRY -> Icons.Filled.Wallpaper
        CalculatorType.EARTHWORKS -> Icons.Filled.Landscape
        CalculatorType.PLASTER -> Icons.Filled.Handyman
        CalculatorType.TILING -> Icons.Filled.GridOn
        CalculatorType.PAINTING -> Icons.Filled.FormatPaint
        CalculatorType.ROOFING -> Icons.Filled.Roofing
        CalculatorType.CONVERTER -> Icons.Filled.SwapHoriz
    }

@get:StringRes
val CalculatorGroup.titleRes: Int
    get() = when (this) {
        CalculatorGroup.STRUCTURE -> R.string.group_structure
        CalculatorGroup.MASONRY_EARTHWORKS -> R.string.group_masonry_earthworks
        CalculatorGroup.FINISHING -> R.string.group_finishing
        CalculatorGroup.TOOLS -> R.string.group_tools
    }

@get:StringRes
val WorkPhase.titleRes: Int
    get() = when (this) {
        WorkPhase.EARTHWORKS -> R.string.phase_earthworks
        WorkPhase.SUBSTRUCTURE -> R.string.phase_substructure
        WorkPhase.SUPERSTRUCTURE -> R.string.phase_superstructure
        WorkPhase.MASONRY -> R.string.phase_masonry
        WorkPhase.FINISHING -> R.string.phase_finishing
        WorkPhase.ROOFING -> R.string.phase_roofing
        WorkPhase.CUSTOM -> R.string.phase_custom
    }

/** Used by the hub header. */
val MeasureIcon: ImageVector = Icons.Filled.SquareFoot
