package com.metrik.app.ui.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.metrik.app.R
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.MaterialUnit
import com.metrik.domain.pricebook.PackUnit

@get:StringRes
val MaterialType.labelRes: Int
    get() = when (this) {
        MaterialType.CONCRETE -> R.string.mat_concrete
        MaterialType.CEMENT -> R.string.mat_cement
        MaterialType.SAND -> R.string.mat_sand
        MaterialType.GRAVEL -> R.string.mat_gravel
        MaterialType.WATER -> R.string.mat_water
        MaterialType.FORMWORK -> R.string.mat_formwork
        MaterialType.REBAR -> R.string.mat_rebar
        MaterialType.BLOCK -> R.string.mat_block
        MaterialType.TILE -> R.string.mat_tile
        MaterialType.TILE_ADHESIVE -> R.string.mat_tile_adhesive
        MaterialType.GROUT -> R.string.mat_grout
        MaterialType.PAINT -> R.string.mat_paint
        MaterialType.PRIMER -> R.string.mat_primer
        MaterialType.ROOF_SHEET -> R.string.mat_roof_sheet
        MaterialType.RIDGE_CAP -> R.string.mat_ridge_cap
        MaterialType.EXCAVATION -> R.string.mat_excavation
        MaterialType.HAULAGE -> R.string.mat_haulage
        MaterialType.BACKFILL -> R.string.mat_backfill
    }

@get:StringRes
val PackUnit.labelRes: Int
    get() = when (this) {
        PackUnit.BAG -> R.string.pack_bag
        PackUnit.M3 -> R.string.pack_m3
        PackUnit.M2 -> R.string.pack_m2
        PackUnit.TON -> R.string.pack_ton
        PackUnit.KG -> R.string.pack_kg
        PackUnit.PIECE -> R.string.pack_piece
        PackUnit.LITRE -> R.string.pack_litre
        PackUnit.BUCKET -> R.string.pack_bucket
        PackUnit.BAR -> R.string.pack_bar
        PackUnit.BOX -> R.string.pack_box
    }

val MaterialUnit.symbol: String
    get() = when (this) {
        MaterialUnit.KG -> "kg"
        MaterialUnit.M3 -> "m³"
        MaterialUnit.M2 -> "m²"
        MaterialUnit.M -> "m"
        MaterialUnit.L -> "L"
        MaterialUnit.PCS -> "pcs"
    }

/** "Rebar Ø12", "Blocks 40x20x15", "Cement". */
@Composable
fun materialName(type: MaterialType, spec: String, customName: String? = null): String {
    val base = customName?.takeIf { it.isNotBlank() } ?: stringResource(type.labelRes)
    return when {
        spec.isEmpty() -> base
        type == MaterialType.REBAR -> "$base Ø$spec"
        else -> "$base $spec"
    }
}

/** Decimals worth showing for a quantity in [unit]. */
fun MaterialUnit.decimals(): Int = when (this) {
    MaterialUnit.PCS -> 0
    MaterialUnit.KG, MaterialUnit.L -> 1
    MaterialUnit.M3 -> 3
    MaterialUnit.M2, MaterialUnit.M -> 2
}
