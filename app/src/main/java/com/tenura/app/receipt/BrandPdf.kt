package com.tenura.app.receipt

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.tenura.app.domain.BrandMark

/** Draws the brand mark and seal on an Android [Canvas] (PDF pages), from the same geometry as the app icon. */
internal object BrandPdf {
    private val BRASS = Color.rgb(0xE9, 0xAE, 0x62)
    private val BRASS_TOP = Color.rgb(0xF6, 0xD2, 0x97)
    private val BRASS_LOW = Color.rgb(0xEC, 0xB6, 0x70)
    private val BRIDGE = Color.rgb(0xC9, 0x8E, 0x45)
    private val LIT = Color.rgb(0xFF, 0xF6, 0xE0)
    private val MID_Y = (BrandMark.bounds.t + BrandMark.bounds.b) / 2

    private fun path(cmds: List<BrandMark.Cmd>, cx: Float, cy: Float, unit: Float, evenOdd: Boolean = false): Path {
        fun x(v: Float) = cx + (v - BrandMark.CENTER) * unit
        fun y(v: Float) = cy + (v - MID_Y) * unit
        return Path().apply {
            if (evenOdd) fillType = Path.FillType.EVEN_ODD
            cmds.forEach {
                when (it) {
                    is BrandMark.Cmd.Move -> moveTo(x(it.x), y(it.y))
                    is BrandMark.Cmd.Line -> lineTo(x(it.x), y(it.y))
                    is BrandMark.Cmd.Quad -> quadTo(x(it.cx), y(it.cy), x(it.x), y(it.y))
                    BrandMark.Cmd.Close -> close()
                }
            }
        }
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }

    /**
     * Twin blocks centred on ([cx], [cy]) and [size] wide (the viewbox, not the towers).
     * With [color] = null it is drawn in full brass with depth and a lit window; otherwise as one flat colour
     * (for watermarks).
     */
    fun drawMark(c: Canvas, cx: Float, cy: Float, size: Float, color: Int? = null) {
        val unit = size / BrandMark.VIEWBOX
        if (color != null) {
            c.drawPath(path(BrandMark.silhouette, cx, cy, unit, evenOdd = true), fill(color))
            return
        }
        c.drawPath(path(BrandMark.box(BrandMark.plinth), cx, cy, unit), fill(BRASS))
        c.drawPath(path(BrandMark.shortBody, cx, cy, unit, evenOdd = true), fill(BRASS))
        c.drawPath(path(BrandMark.box(BrandMark.bridge), cx, cy, unit), fill(BRIDGE))
        val top = cy + (BrandMark.tallTower.t - MID_Y) * unit
        val bottom = cy + (BrandMark.tallTower.b - MID_Y) * unit
        val tall = fill(BRASS).apply { shader = LinearGradient(0f, top, 0f, bottom, BRASS_TOP, BRASS_LOW, Shader.TileMode.CLAMP) }
        c.drawPath(path(BrandMark.tallBody, cx, cy, unit, evenOdd = true), tall)
        c.drawPath(path(BrandMark.box(BrandMark.litWindow), cx, cy, unit), fill(LIT))
    }

    /** The seal: double brass ring with the twin blocks inside, centred on ([cx], [cy]), [size] across. */
    fun drawSeal(c: Canvas, cx: Float, cy: Float, size: Float, color: Int? = null) {
        val unit = size / BrandMark.VIEWBOX
        val ring = color ?: BRASS
        val stroke = { width: Float, alpha: Float ->
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = ring; this.alpha = (Color.alpha(ring) * alpha).toInt()
                style = Paint.Style.STROKE; strokeWidth = width * unit
            }
        }
        c.drawCircle(cx, cy, BrandMark.RING_OUTER * unit, stroke(BrandMark.RING_OUTER_STROKE, 1f))
        c.drawCircle(cx, cy, BrandMark.RING_INNER * unit, stroke(BrandMark.RING_INNER_STROKE, 0.6f))
        drawMark(c, cx, cy, size * BrandMark.SEAL_MARK_SCALE, color)
    }
}
