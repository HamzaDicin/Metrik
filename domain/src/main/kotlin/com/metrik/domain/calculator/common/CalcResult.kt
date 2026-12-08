package com.metrik.domain.calculator.common

/**
 * Outcome of a calculation. Calculators never throw on bad user input: they
 * return [Invalid] with one [FieldError] per problem so the UI can show an
 * inline message under each field, in the current language.
 */
sealed interface CalcResult<out T> {
    data class Success<T>(val value: T, val warnings: List<CalcWarning> = emptyList()) : CalcResult<T>
    data class Invalid(val errors: List<FieldError>) : CalcResult<Nothing>

    fun valueOrNull(): T? = (this as? Success)?.value
}

/** Problems that stop a calculation. The UI maps each to a localized message. */
enum class Problem {
    NOT_A_NUMBER,
    MUST_BE_POSITIVE,
    MUST_NOT_BE_NEGATIVE,
    OUT_OF_RANGE,
    MUST_BE_WHOLE_NUMBER,
    /** e.g. cover too large for the member, overlap larger than the sheet. */
    TOO_LARGE_FOR_MEMBER,
}

/**
 * @param field stable id of the input (see [Field]).
 * @param min / [max] the allowed bounds, for messages like "between 0 and 100".
 */
data class FieldError(val field: String, val problem: Problem, val min: Double? = null, val max: Double? = null)

/** Non-blocking notices: results are still produced. */
enum class CalcWarning {
    /** Openings are as large as or larger than the wall: net area clamped to 0. */
    OPENINGS_EXCEED_AREA,
    /** A bar is longer than a commercial bar, so lap splices were added. */
    BARS_SPLICED,
    /** Backfill needs more material than the excavation produces: import fill. */
    BACKFILL_EXCEEDS_EXCAVATION,
    /** Wet volume is zero: nothing to order. */
    ZERO_QUANTITY,
}

/** Stable input ids shared by calculators and UI. */
object Field {
    const val LENGTH = "length"
    const val WIDTH = "width"
    const val HEIGHT = "height"
    const val DEPTH = "depth"
    const val THICKNESS = "thickness"
    const val TOP_THICKNESS = "topThickness"
    const val BASE_THICKNESS = "baseThickness"
    const val DIAMETER = "diameter"
    const val TOP_LENGTH = "topLength"
    const val TOP_WIDTH = "topWidth"
    const val BASE_HEIGHT = "baseHeight"
    const val SLOPE_HEIGHT = "slopeHeight"
    const val RISER = "riser"
    const val TREAD = "tread"
    const val STEPS = "steps"
    const val WAIST = "waist"
    const val COUNT = "count"
    const val WASTE = "waste"
    const val DRY_FACTOR = "dryFactor"
    const val MIX_CEMENT = "mixCement"
    const val MIX_SAND = "mixSand"
    const val MIX_GRAVEL = "mixGravel"
    const val DOSAGE = "dosage"
    const val WATER_CEMENT = "waterCement"
    const val BAG_SIZE = "bagSize"
    const val BAR_DIAMETER = "barDiameter"
    const val BAR_LENGTH = "barLength"
    const val SPACING = "spacing"
    const val DIST_DIAMETER = "distDiameter"
    const val DIST_SPACING = "distSpacing"
    const val COVER = "cover"
    const val LAP = "lap"
    const val HOOK = "hook"
    const val ANCHORAGE = "anchorage"
    const val STOCK_LENGTH = "stockLength"
    const val BLOCK_LENGTH = "blockLength"
    const val BLOCK_HEIGHT = "blockHeight"
    const val BLOCK_THICKNESS = "blockThickness"
    const val JOINT = "joint"
    const val OPENING_WIDTH = "openingWidth"
    const val OPENING_HEIGHT = "openingHeight"
    const val OPENING_COUNT = "openingCount"
    const val FACES = "faces"
    const val SWELL = "swell"
    const val COMPACTION = "compaction"
    const val BACKFILL = "backfill"
    const val TRUCK_CAPACITY = "truckCapacity"
    const val TILE_LENGTH = "tileLength"
    const val TILE_WIDTH = "tileWidth"
    const val TILE_THICKNESS = "tileThickness"
    const val GROUT_GAP = "groutGap"
    const val BOX_COVERAGE = "boxCoverage"
    const val ADHESIVE_RATE = "adhesiveRate"
    const val COATS = "coats"
    const val COVERAGE = "coverage"
    const val PRIMER_COVERAGE = "primerCoverage"
    const val BUCKET_SIZE = "bucketSize"
    const val PITCH = "pitch"
    const val OVERHANG = "overhang"
    const val SHEET_LENGTH = "sheetLength"
    const val SHEET_WIDTH = "sheetWidth"
    const val SIDE_OVERLAP = "sideOverlap"
    const val END_OVERLAP = "endOverlap"
    const val RIDGE_LENGTH = "ridgeCapLength"
    const val RIDGE_OVERLAP = "ridgeCapOverlap"
    const val DENSITY = "density"
}
