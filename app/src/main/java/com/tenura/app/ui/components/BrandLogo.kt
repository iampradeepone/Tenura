package com.tenura.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.tenura.app.domain.BrandMark
import com.tenura.app.ui.theme.Brand

/** Warm light in the one lit window. */
val LitWindow = Color(0xFFFFF6E0)

/**
 * The Tenura mark: twin brass towers with cut-out windows (see [BrandMark]).
 *
 * @param twoTone brass depth (lighter tall tower, deeper bridge) and the warm lit window. On by default for the
 * full-strength brass mark; turn it off for watermarks and single-colour uses (it is off automatically when
 * [color] is not the brand brass).
 */
@Composable
fun LogoMark(modifier: Modifier = Modifier, color: Color = Brand.Brass, twoTone: Boolean = color == Brand.Brass) {
    Canvas(modifier) {
        val unit = size.minDimension / BrandMark.VIEWBOX
        drawBrandMark(center, unit, color, twoTone)
    }
}

/**
 * The brand seal: the twin blocks inside a double brass ring, like a jeweller's mark.
 * Used where there is room for a richer mark: receipt headers and the About page.
 */
@Composable
fun LogoSeal(modifier: Modifier = Modifier, color: Color = Brand.Brass, twoTone: Boolean = color == Brand.Brass) {
    Canvas(modifier) {
        val unit = size.minDimension / BrandMark.VIEWBOX
        drawBrandSeal(center, unit, color, twoTone)
    }
}

// ---------------------------------------------------------------------------------------------- drawing

/** Vertical centre of the mark's bounds, so the towers sit optically centred. */
private val MarkMidY = (BrandMark.bounds.t + BrandMark.bounds.b) / 2

/** Converts mark commands to a Compose path: viewbox point (x, y) lands at [center] + (x - 60, y - midY) × [unit]. */
fun brandPath(cmds: List<BrandMark.Cmd>, center: Offset, unit: Float, evenOdd: Boolean = false): Path {
    fun x(v: Float) = center.x + (v - BrandMark.CENTER) * unit
    fun y(v: Float) = center.y + (v - MarkMidY) * unit
    return Path().apply {
        if (evenOdd) fillType = PathFillType.EvenOdd
        cmds.forEach {
            when (it) {
                is BrandMark.Cmd.Move -> moveTo(x(it.x), y(it.y))
                is BrandMark.Cmd.Line -> lineTo(x(it.x), y(it.y))
                is BrandMark.Cmd.Quad -> quadraticTo(x(it.cx), y(it.cy), x(it.x), y(it.y))
                BrandMark.Cmd.Close -> close()
            }
        }
    }
}

/** Draws the twin blocks centred on [center], [unit] pixels per viewbox unit. */
fun DrawScope.drawBrandMark(center: Offset, unit: Float, color: Color, twoTone: Boolean = true) {
    fun y(v: Float) = center.y + (v - MarkMidY) * unit
    if (!twoTone) {
        drawPath(brandPath(BrandMark.silhouette, center, unit, evenOdd = true), color)
        return
    }
    val light = Color(0xFFFFF3DC)
    drawPath(brandPath(BrandMark.box(BrandMark.plinth), center, unit), color)
    drawPath(brandPath(BrandMark.shortBody, center, unit, evenOdd = true), color)
    drawPath(brandPath(BrandMark.box(BrandMark.bridge), center, unit), lerp(color, Color.Black, 0.16f))
    drawPath(
        brandPath(BrandMark.tallBody, center, unit, evenOdd = true),
        Brush.verticalGradient(
            listOf(lerp(color, light, 0.45f), lerp(color, light, 0.12f)),
            startY = y(BrandMark.tallTower.t), endY = y(BrandMark.tallTower.b),
        ),
    )
    drawPath(brandPath(BrandMark.box(BrandMark.litWindow), center, unit), LitWindow.copy(alpha = color.alpha))
}

/** Draws the seal (double ring + smaller towers) centred on [center]. */
fun DrawScope.drawBrandSeal(center: Offset, unit: Float, color: Color, twoTone: Boolean = true, ringProgress: Float = 1f) {
    drawSealRings(center, unit, color, ringProgress)
    drawBrandMark(center, unit * BrandMark.SEAL_MARK_SCALE, color, twoTone)
}

/** The seal's two rings. [progress] < 1 draws them partly, starting from the top and going clockwise. */
fun DrawScope.drawSealRings(center: Offset, unit: Float, color: Color, progress: Float = 1f) {
    if (progress <= 0f) return
    val sweep = 360f * progress.coerceAtMost(1f)
    listOf(
        Triple(BrandMark.RING_OUTER, BrandMark.RING_OUTER_STROKE, 1f),
        Triple(BrandMark.RING_INNER, BrandMark.RING_INNER_STROKE, 0.6f),
    ).forEach { (r, w, a) ->
        val radius = r * unit
        drawArc(
            color.copy(alpha = color.alpha * a), startAngle = -90f, sweepAngle = sweep, useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
            style = Stroke(w * unit),
        )
    }
}
