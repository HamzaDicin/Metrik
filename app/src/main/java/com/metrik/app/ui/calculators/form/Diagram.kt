package com.metrik.app.ui.calculators.form

/**
 * What to draw for the current inputs. Sizes are in metres (NaN when not
 * entered yet: the drawing then falls back to neutral proportions).
 * [labels] maps each dimension symbol to its display text, e.g. "L" → "5 m".
 */
sealed interface DiagramModel {
    val labels: Map<String, String>

    enum class BoxKind { FOOTING, COLUMN, BEAM, SLAB, TRENCH, PIT, STRIP }

    data class Box(val kind: BoxKind, val l: Double, val w: Double, val h: Double, override val labels: Map<String, String>) : DiagramModel
    data class TrapezoidFooting(val l: Double, val baseH: Double, val topL: Double, val slopeH: Double, override val labels: Map<String, String>) : DiagramModel
    data class Cylinder(val d: Double, val h: Double, override val labels: Map<String, String>) : DiagramModel
    data class RetainingWall(val h: Double, val base: Double, val top: Double, override val labels: Map<String, String>) : DiagramModel
    data class Stair(val steps: Int, val riser: Double, val tread: Double, val waist: Double, override val labels: Map<String, String>) : DiagramModel
    data class StraightBar(val length: Double, override val labels: Map<String, String>) : DiagramModel
    data class Stirrup(val b: Double, val h: Double, val cover: Double, override val labels: Map<String, String>) : DiagramModel
    data class Mesh(val lx: Double, val ly: Double, val sMain: Double, val sDist: Double, override val labels: Map<String, String>) : DiagramModel
    data class Cage(val b: Double, val h: Double, val bars: Int, override val labels: Map<String, String>) : DiagramModel
    data class Wall(
        val l: Double, val h: Double, val openings: List<Pair<Double, Double>>,
        val blockL: Double?, val blockH: Double?, override val labels: Map<String, String>,
    ) : DiagramModel
    data class Tiles(val l: Double, val w: Double, val tileL: Double, val tileW: Double, val diagonal: Boolean, override val labels: Map<String, String>) : DiagramModel
    data class Roof(val gable: Boolean, val span: Double, val pitchDeg: Double, override val labels: Map<String, String>) : DiagramModel
}
