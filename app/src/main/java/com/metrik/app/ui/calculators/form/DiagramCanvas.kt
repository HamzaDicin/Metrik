package com.metrik.app.ui.calculators.form

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/** Colours used by every diagram, taken from the current theme. */
private data class Ink(
    val line: Color,
    val fill: Color,
    val accent: Color,
    val dim: Color,
    val labelBg: Color,
    val labelText: Color,
    val earth: Color,
    val opening: Color,
)

/**
 * Live dimension sketch for the current inputs. Proportions follow the entered
 * sizes, but very thin parts are widened so they stay readable on a phone.
 */
@Composable
fun DiagramCanvas(model: DiagramModel, description: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val ink = Ink(
        line = cs.primary, fill = cs.primaryContainer.copy(alpha = 0.55f), accent = cs.tertiary,
        dim = cs.onSurfaceVariant, labelBg = cs.surfaceContainerHighest, labelText = cs.onSurface,
        earth = cs.secondaryContainer, opening = cs.surface,
    )
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ink.labelText)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(200.dp)
            .semantics { contentDescription = description },
    ) {
        val d = Drawer(this, ink, measurer, style)
        when (model) {
            is DiagramModel.Box -> d.box(model)
            is DiagramModel.TrapezoidFooting -> d.trapezoid(model)
            is DiagramModel.Cylinder -> d.cylinder(model)
            is DiagramModel.RetainingWall -> d.retaining(model)
            is DiagramModel.Stair -> d.stair(model)
            is DiagramModel.StraightBar -> d.straightBar(model)
            is DiagramModel.Stirrup -> d.stirrup(model)
            is DiagramModel.Mesh -> d.mesh(model)
            is DiagramModel.Cage -> d.cage(model)
            is DiagramModel.Wall -> d.wall(model)
            is DiagramModel.Tiles -> d.tiles(model)
            is DiagramModel.Roof -> d.roof(model)
        }
    }
}

/** Positive finite value or [def]. */
private fun ok(v: Double, def: Double) = if (v.isFinite() && v > 0) v else def

private class Drawer(val s: DrawScope, val ink: Ink, val tm: TextMeasurer, val style: TextStyle) {
    val pad = 36f * s.density / 2.625f + 24f
    val w get() = s.size.width
    val h get() = s.size.height
    val stroke = 2.2f * s.density
    val thin = 1.2f * s.density
    val tick = 5f * s.density

    // ---- primitives -------------------------------------------------------

    fun label(text: String?, at: Offset) {
        if (text.isNullOrBlank()) return
        val m = tm.measure(text, style)
        val pw = 5f * s.density
        val ph = 2f * s.density
        val tl = Offset(at.x - m.size.width / 2f, at.y - m.size.height / 2f)
        s.drawRoundRect(ink.labelBg, tl - Offset(pw, ph), Size(m.size.width + 2 * pw, m.size.height + 2 * ph), CornerRadius(6f * s.density))
        s.drawText(m, topLeft = tl)
    }

    /** Dimension line parallel to a→b, shifted by [off] px along the left normal, with its label at the middle. */
    fun dim(a: Offset, b: Offset, off: Float, text: String?) {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        val n = Offset(dy / len, -dx / len) * off
        val p = a + n
        val q = b + n
        s.drawLine(ink.dim, a, p, thin * 0.7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))
        s.drawLine(ink.dim, b, q, thin * 0.7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))
        s.drawLine(ink.dim, p, q, thin)
        val t = Offset(dy / len, -dx / len) * tick
        s.drawLine(ink.dim, p - t, p + t, thin)
        s.drawLine(ink.dim, q - t, q + t, thin)
        label(text, (p + q) / 2f)
    }

    fun poly(points: List<Offset>, fill: Color = ink.fill, line: Color = ink.line, width: Float = stroke) {
        val path = Path().apply {
            moveTo(points[0].x, points[0].y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
            close()
        }
        s.drawPath(path, fill)
        s.drawPath(path, line, style = Stroke(width))
    }

    /** Scale factor so a content of [cw]×[ch] (model units) fits the canvas minus padding. */
    fun fit(cw: Double, ch: Double, padX: Float = pad, padY: Float = pad): Float =
        min((w - 2 * padX) / cw.toFloat(), (h - 2 * padY) / ch.toFloat())

    /** Keeps the smallest dimensions at least [ratio] of the largest so they stay visible. */
    fun visible(vararg dims: Double, ratio: Double = 0.14): List<Double> {
        val mx = dims.max()
        return dims.map { max(it, mx * ratio) }
    }

    // ---- shapes -----------------------------------------------------------

    fun box(m: DiagramModel.Box) {
        val earth = m.kind in setOf(DiagramModel.BoxKind.TRENCH, DiagramModel.BoxKind.PIT, DiagramModel.BoxKind.STRIP)
        val (l0, w0, h0) = when (m.kind) {
            DiagramModel.BoxKind.COLUMN -> Triple(ok(m.l, 0.3), ok(m.w, 0.3), ok(m.h, 3.0))
            DiagramModel.BoxKind.SLAB -> Triple(ok(m.l, 5.0), ok(m.w, 4.0), if (m.h.isNaN()) 0.0 else ok(m.h, 0.15))
            else -> Triple(ok(m.l, 2.0), ok(m.w, 1.0), ok(m.h, 0.6))
        }
        val (l, wd, ht) = if (h0 == 0.0) visible(l0, w0, 0.0, ratio = 0.14).let { Triple(it[0], it[1], 0.0) }
        else visible(l0, w0, h0).let { Triple(it[0], it[1], it[2]) }
        val ang = PI / 6
        val k = 0.6
        val cw = l + wd * k * cos(ang)
        val ch = ht + wd * k * sin(ang)
        val sc = fit(cw, ch, pad + 10f, pad + 6f)
        val ox = (w - cw.toFloat() * sc) / 2f
        val oy = (h + ch.toFloat() * sc) / 2f
        val dx = (wd * k * cos(ang)).toFloat() * sc
        val dy = (wd * k * sin(ang)).toFloat() * sc
        val L = l.toFloat() * sc
        val H = ht.toFloat() * sc
        // front face corners
        val fbl = Offset(ox, oy)
        val fbr = Offset(ox + L, oy)
        val ftr = Offset(ox + L, oy - H)
        val ftl = Offset(ox, oy - H)
        val bt = Offset(dx, -dy)
        if (earth) {
            // ground surface around the opening
            s.drawLine(ink.dim, Offset(pad / 2, ftl.y), Offset(ftl.x, ftl.y), stroke)
            s.drawLine(ink.dim, ftr + bt, Offset(w - pad / 2, (ftr + bt).y), stroke)
            poly(listOf(fbl, fbr, ftr, ftl), ink.earth)
            poly(listOf(fbr, fbr + bt, ftr + bt, ftr), ink.earth.copy(alpha = 0.7f))
            poly(listOf(ftl, ftr, ftr + bt, ftl + bt), Color.Transparent, ink.line, thin)
            dim(fbl, fbr, -14f * s.density, m.labels["L"])
            dim(ftl, fbl, -14f * s.density, m.labels["D"])
            dim(fbr, fbr + bt, -14f * s.density, m.labels["W"])
            return
        }
        poly(listOf(fbl, fbr, ftr, ftl))
        if (H > 0f) poly(listOf(fbr, fbr + bt, ftr + bt, ftr), ink.fill.copy(alpha = 0.35f))
        poly(listOf(ftl, ftr, ftr + bt, ftl + bt), ink.fill.copy(alpha = 0.8f))
        dim(fbl, fbr, -14f * s.density, m.labels["L"])
        if (H > 0f) dim(ftl, fbl, -14f * s.density, m.labels["H"])
        dim(fbr, fbr + bt, -14f * s.density, m.labels["W"])
    }

    fun trapezoid(m: DiagramModel.TrapezoidFooting) {
        val l = ok(m.l, 2.0)
        val (h1, top, h2) = visible(l, ok(m.baseH, 0.3), ok(m.topL, 0.5), ok(m.slopeH, 0.4)).drop(1).let { Triple(it[0], min(it[1], l), it[2]) }
        val sc = fit(l, h1 + h2, pad + 14f, pad)
        val ox = (w - l.toFloat() * sc) / 2f
        val base = (h + (h1 + h2).toFloat() * sc) / 2f
        val L = l.toFloat() * sc
        val H1 = h1.toFloat() * sc
        val H2 = h2.toFloat() * sc
        val a = top.toFloat() * sc
        val cx = ox + L / 2
        poly(listOf(Offset(ox, base), Offset(ox + L, base), Offset(ox + L, base - H1), Offset(cx + a / 2, base - H1 - H2), Offset(cx - a / 2, base - H1 - H2), Offset(ox, base - H1)))
        dim(Offset(ox, base), Offset(ox + L, base), -14f * s.density, m.labels["L"])
        dim(Offset(ox + L, base), Offset(ox + L, base - H1), -14f * s.density, m.labels["h1"])
        dim(Offset(ox + L, base - H1), Offset(ox + L, base - H1 - H2), -14f * s.density, m.labels["h2"])
        dim(Offset(cx - a / 2, base - H1 - H2), Offset(cx + a / 2, base - H1 - H2), 14f * s.density, m.labels["a"])
    }

    fun cylinder(m: DiagramModel.Cylinder) {
        val (d, ht) = visible(ok(m.d, 0.4), ok(m.h, 3.0), ratio = 0.18)
        val e = 0.25
        val sc = fit(d, ht + d * e, pad + 20f, pad)
        val D = d.toFloat() * sc
        val H = ht.toFloat() * sc
        val eh = D * e.toFloat()
        val ox = (w - D) / 2f
        val bot = (h + H + eh) / 2f - eh / 2
        val top = bot - H
        s.drawRect(ink.fill, Offset(ox, top), Size(D, H))
        s.drawOval(ink.fill, Offset(ox, bot - eh / 2), Size(D, eh))
        s.drawArc(ink.line, 0f, 180f, false, Offset(ox, bot - eh / 2), Size(D, eh), style = Stroke(stroke))
        s.drawLine(ink.line, Offset(ox, top), Offset(ox, bot), stroke)
        s.drawLine(ink.line, Offset(ox + D, top), Offset(ox + D, bot), stroke)
        s.drawOval(ink.fill, Offset(ox, top - eh / 2), Size(D, eh))
        s.drawOval(ink.line, Offset(ox, top - eh / 2), Size(D, eh), style = Stroke(stroke))
        dim(Offset(ox, top), Offset(ox + D, top), 18f * s.density, m.labels["D"])
        dim(Offset(ox + D, bot), Offset(ox + D, top), 18f * s.density, m.labels["H"])
    }

    fun retaining(m: DiagramModel.RetainingWall) {
        val (ht, base, top) = visible(ok(m.h, 2.5), ok(m.base, 0.3), ok(m.top, 0.2), ratio = 0.12).let { Triple(it[0], it[1], min(it[2], it[1])) }
        val sc = fit(base * 3, ht, pad, pad)
        val B = base.toFloat() * sc
        val T = top.toFloat() * sc
        val H = ht.toFloat() * sc
        val ox = (w - B) / 2f
        val bot = (h + H) / 2f
        s.drawLine(ink.dim, Offset(pad / 2, bot), Offset(w - pad / 2, bot), thin)
        // vertical face on the earth side (right), batter on the front
        poly(listOf(Offset(ox, bot), Offset(ox + B, bot), Offset(ox + B, bot - H), Offset(ox + B - T, bot - H)))
        poly(listOf(Offset(ox + B, bot), Offset(w - pad / 2, bot), Offset(w - pad / 2, bot - H * 0.85f), Offset(ox + B, bot - H * 0.85f)), ink.earth, Color.Transparent, 0f)
        dim(Offset(ox, bot), Offset(ox + B, bot), -14f * s.density, m.labels["tb"])
        dim(Offset(ox + B - T, bot - H), Offset(ox + B, bot - H), 14f * s.density, m.labels["tt"])
        dim(Offset(ox, bot), Offset(ox + B - T, bot - H), 18f * s.density, m.labels["H"])
    }

    fun stair(m: DiagramModel.Stair) {
        val n = m.steps.coerceIn(1, 14)
        val r = ok(m.riser, 0.17)
        val t = ok(m.tread, 0.28)
        val waist = ok(m.waist, 0.15)
        val sc = fit(n * t, n * r + waist * 1.5, pad + 10f, pad)
        val R = r.toFloat() * sc
        val T = t.toFloat() * sc
        val ox = (w - n * T) / 2f
        val bot = (h + n * R) / 2f
        val pts = mutableListOf(Offset(ox, bot))
        for (i in 0 until n) {
            pts += Offset(ox + i * T, bot - (i + 1) * R)
            pts += Offset(ox + (i + 1) * T, bot - (i + 1) * R)
        }
        val slope = R / T
        val wv = waist.toFloat() * sc * kotlin.math.sqrt(1 + slope * slope)
        pts += Offset(ox + n * T, bot - n * R + wv)
        pts += Offset(ox + wv / slope.coerceAtLeast(0.01f), bot)
        poly(pts)
        dim(Offset(ox, bot - R), Offset(ox, bot), 14f * s.density, m.labels["R"])
        dim(Offset(ox, bot - R), Offset(ox + T, bot - R), 12f * s.density, m.labels["T"])
        dim(Offset(ox + n * T, bot - n * R), Offset(ox + n * T, bot - n * R + wv), -14f * s.density, m.labels["t"])
        label(m.labels["n"]?.let { "n = $it" }, Offset(ox + n * T * 0.7f, bot - n * R * 0.25f))
    }

    fun straightBar(m: DiagramModel.StraightBar) {
        val y = h / 2f
        val x0 = pad
        val x1 = w - pad
        s.drawLine(ink.accent, Offset(x0, y), Offset(x1, y), 6f * s.density, StrokeCap.Round)
        for (i in 0..8) {
            val x = x0 + (x1 - x0) * i / 8f
            s.drawLine(ink.accent.copy(alpha = 0.5f), Offset(x, y - 4 * s.density), Offset(x + 6 * s.density, y + 4 * s.density), thin)
        }
        dim(Offset(x0, y), Offset(x1, y), 26f * s.density, m.labels["L"])
        label(m.labels["Ø"], Offset(w / 2, y + 26f * s.density))
    }

    /** Section b×h with the link inset by the cover. Returns the link rectangle. */
    private fun section(bm: Double, hm: Double, cm: Double, labels: Map<String, String>): Rect {
        val (b, hh) = visible(ok(bm, 0.3), ok(hm, 0.5), ratio = 0.3)
        val c = if (cm.isFinite() && cm >= 0) min(cm, min(b, hh) / 3) else 0.025
        val sc = fit(b, hh, pad + 30f, pad)
        val B = b.toFloat() * sc
        val H = hh.toFloat() * sc
        val C = max(c.toFloat() * sc, 6f * s.density)
        val ox = (w - B) / 2f
        val oy = (h - H) / 2f
        s.drawRect(ink.fill, Offset(ox, oy), Size(B, H))
        s.drawRect(ink.line, Offset(ox, oy), Size(B, H), style = Stroke(thin))
        val link = Rect(ox + C, oy + C, ox + B - C, oy + H - C)
        s.drawRoundRect(ink.accent, link.topLeft, link.size, CornerRadius(4f * s.density), style = Stroke(stroke * 1.3f))
        dim(Offset(ox, oy + H), Offset(ox + B, oy + H), -14f * s.density, labels["b"])
        dim(Offset(ox + B, oy + H), Offset(ox + B, oy), -14f * s.density, labels["h"])
        label(labels["c"]?.let { "c = $it" }, Offset(ox - 40f * s.density, oy + C))
        return link
    }

    fun stirrup(m: DiagramModel.Stirrup) {
        val link = section(m.b, m.h, m.cover, m.labels)
        // 135° hooks at the top-left corner
        val hk = 10f * s.density
        s.drawLine(ink.accent, link.topLeft, link.topLeft + Offset(hk, hk), stroke * 1.3f)
        s.drawLine(ink.accent, link.topLeft + Offset(4f, 0f), link.topLeft + Offset(4f + hk, hk), stroke)
        label(listOfNotNull(m.labels["Ø"], m.labels["s"]?.let { "s = $it" }).joinToString("  "), Offset(w / 2, link.center.y))
    }

    fun cage(m: DiagramModel.Cage) {
        val link = section(m.b, m.h, Double.NaN, m.labels)
        val n = m.bars.coerceIn(2, 16)
        val r = 4.5f * s.density
        val inset = r + 2f
        val pts = perimeterPoints(Rect(link.left + inset, link.top + inset, link.right - inset, link.bottom - inset), max(n, 4))
        pts.take(max(n, 4)).forEach { s.drawCircle(ink.line, r, it) }
        label(m.labels["Ø"], Offset(w / 2, link.center.y))
    }

    /** [n] points spread along a rectangle's perimeter, starting with its corners. */
    private fun perimeterPoints(r: Rect, n: Int): List<Offset> {
        val corners = listOf(r.topLeft, r.topRight, r.bottomRight, r.bottomLeft)
        if (n <= 4) return corners
        val extra = n - 4
        val top = (extra + 1) / 2
        val bottom = extra / 2
        val list = corners.toMutableList()
        for (i in 1..top) list += Offset(r.left + r.width * i / (top + 1), r.top)
        for (i in 1..bottom) list += Offset(r.left + r.width * i / (bottom + 1), r.bottom)
        return list
    }

    fun mesh(m: DiagramModel.Mesh) {
        val lx = ok(m.lx, 5.0)
        val ly = ok(m.ly, 4.0)
        val sc = fit(lx, ly, pad + 14f, pad)
        val X = lx.toFloat() * sc
        val Y = ly.toFloat() * sc
        val ox = (w - X) / 2f
        val oy = (h - Y) / 2f
        s.drawRect(ink.fill, Offset(ox, oy), Size(X, Y))
        val nMain = (ly / ok(m.sMain, 0.15)).toInt().coerceIn(2, 30)
        val nDist = (lx / ok(m.sDist, 0.2)).toInt().coerceIn(2, 30)
        for (i in 0..nMain) {
            val y = oy + Y * i / nMain
            s.drawLine(ink.accent, Offset(ox, y), Offset(ox + X, y), thin * 1.4f)
        }
        for (i in 0..nDist) {
            val x = ox + X * i / nDist
            s.drawLine(ink.line, Offset(x, oy), Offset(x, oy + Y), thin)
        }
        s.drawRect(ink.line, Offset(ox, oy), Size(X, Y), style = Stroke(stroke))
        dim(Offset(ox, oy + Y), Offset(ox + X, oy + Y), -14f * s.density, m.labels["Lx"])
        dim(Offset(ox + X, oy + Y), Offset(ox + X, oy), -14f * s.density, m.labels["Ly"])
        label(m.labels["s1"]?.let { "s1 = $it" }, Offset(ox + X * 0.3f, oy + Y * 0.3f))
        label(m.labels["s2"]?.let { "s2 = $it" }, Offset(ox + X * 0.7f, oy + Y * 0.7f))
    }

    fun wall(m: DiagramModel.Wall) {
        val l = ok(m.l, 10.0)
        val ht = ok(m.h, 3.0)
        val sc = fit(l, ht, pad + 14f, pad)
        val L = l.toFloat() * sc
        val H = ht.toFloat() * sc
        val ox = (w - L) / 2f
        val oy = (h - H) / 2f
        s.drawRect(ink.fill, Offset(ox, oy), Size(L, H))
        // block courses, capped so the drawing stays light
        val bl = m.blockL?.takeIf { it > 0 } ?: 0.4
        val bh = m.blockH?.takeIf { it > 0 } ?: 0.2
        val rows = (ht / bh).toInt().coerceIn(1, 24)
        val cols = (l / bl).toInt().coerceIn(1, 40)
        s.clipRect(ox, oy, ox + L, oy + H) {
            for (r in 1 until rows) drawLine(ink.line.copy(alpha = 0.35f), Offset(ox, oy + H * r / rows), Offset(ox + L, oy + H * r / rows), thin * 0.7f)
            for (r in 0 until rows) {
                val shift = if (r % 2 == 0) 0f else L / cols / 2
                for (c in 0..cols) {
                    val x = ox + shift + L * c / cols
                    drawLine(ink.line.copy(alpha = 0.35f), Offset(x, oy + H * r / rows), Offset(x, oy + H * (r + 1) / rows), thin * 0.7f)
                }
            }
        }
        // openings, spread evenly along the wall and sat on the floor (doors) or at sill height
        val openings = m.openings.filter { it.first.isFinite() && it.second.isFinite() && it.first > 0 && it.second > 0 }.take(8)
        openings.forEachIndexed { i, (ow, oh) ->
            val W = min(ow, l).toFloat() * sc
            val Hh = min(oh, ht).toFloat() * sc
            val cx = ox + L * (i + 1) / (openings.size + 1)
            val door = oh >= ht * 0.6
            val top = if (door) oy + H - Hh else oy + H * 0.25f
            s.drawRect(ink.opening, Offset(cx - W / 2, top), Size(W, min(Hh, oy + H - top)))
            s.drawRect(ink.line, Offset(cx - W / 2, top), Size(W, min(Hh, oy + H - top)), style = Stroke(thin))
        }
        s.drawRect(ink.line, Offset(ox, oy), Size(L, H), style = Stroke(stroke))
        dim(Offset(ox, oy + H), Offset(ox + L, oy + H), -14f * s.density, m.labels["L"])
        dim(Offset(ox, oy + H), Offset(ox, oy), 14f * s.density, m.labels["H"])
    }

    fun tiles(m: DiagramModel.Tiles) {
        val l = ok(m.l, 5.0)
        val wd = ok(m.w, 4.0)
        val sc = fit(l, wd, pad + 14f, pad)
        val L = l.toFloat() * sc
        val W = wd.toFloat() * sc
        val ox = (w - L) / 2f
        val oy = (h - W) / 2f
        val tl = max(ok(m.tileL, 0.6).toFloat() * sc, 6f * s.density)
        val tw = max(ok(m.tileW, 0.6).toFloat() * sc, 6f * s.density)
        s.drawRect(ink.fill, Offset(ox, oy), Size(L, W))
        s.clipRect(ox, oy, ox + L, oy + W) {
            val c = Offset(ox + L / 2, oy + W / 2)
            val big = (L + W)
            rotate(if (m.diagonal) 45f else 0f, c) {
                var x = c.x - big
                while (x <= c.x + big) { drawLine(ink.line.copy(alpha = 0.45f), Offset(x, c.y - big), Offset(x, c.y + big), thin * 0.8f); x += tl }
                var y = c.y - big
                while (y <= c.y + big) { drawLine(ink.line.copy(alpha = 0.45f), Offset(c.x - big, y), Offset(c.x + big, y), thin * 0.8f); y += tw }
            }
        }
        s.drawRect(ink.line, Offset(ox, oy), Size(L, W), style = Stroke(stroke))
        dim(Offset(ox, oy + W), Offset(ox + L, oy + W), -14f * s.density, m.labels["L"])
        dim(Offset(ox + L, oy + W), Offset(ox + L, oy), -14f * s.density, m.labels["W"])
        val a = m.labels["a"]
        val b = m.labels["b"]
        if (a != null && b != null) label("$a × $b", Offset(ox + L / 2, oy + W / 2))
    }

    fun roof(m: DiagramModel.Roof) {
        val span = ok(m.span, 8.0)
        val pitch = if (m.pitchDeg.isFinite()) m.pitchDeg.coerceIn(0.0, 75.0) else 15.0
        val rise = (if (m.gable) span / 2 else span) * tan(pitch * PI / 180)
        val wallH = span * 0.3
        val sc = fit(span, rise + wallH, pad + 14f, pad)
        val S = span.toFloat() * sc
        val R = max(rise.toFloat() * sc, 2f)
        val Wh = wallH.toFloat() * sc
        val ox = (w - S) / 2f
        val bot = (h + R + Wh) / 2f
        val eave = bot - Wh
        s.drawRect(ink.earth, Offset(ox, eave), Size(S, Wh))
        s.drawRect(ink.line, Offset(ox, eave), Size(S, Wh), style = Stroke(thin))
        val roofPts = if (m.gable) listOf(Offset(ox, eave), Offset(ox + S / 2, eave - R), Offset(ox + S, eave))
        else listOf(Offset(ox, eave), Offset(ox, eave - R), Offset(ox + S, eave))
        poly(roofPts)
        dim(Offset(ox, bot), Offset(ox + S, bot), -14f * s.density, m.labels["W"])
        val ang = m.labels["α"]
        if (ang != null) {
            val corner = if (m.gable) Offset(ox, eave) else Offset(ox + S, eave)
            val sweep = pitch.toFloat()
            val r = 26f * s.density
            if (m.gable) s.drawArc(ink.dim, -sweep, sweep, false, corner - Offset(r, r), Size(2 * r, 2 * r), style = Stroke(thin))
            else s.drawArc(ink.dim, 180f, sweep, false, corner - Offset(r, r), Size(2 * r, 2 * r), style = Stroke(thin))
            val dir = if (m.gable) 1f else -1f
            label("α = $ang", corner + Offset(dir * (r + 30f * s.density), -10f * s.density))
        }
        label(m.labels["L"]?.let { "L = $it" }, Offset(ox + S / 2, eave + Wh / 2))
    }
}

