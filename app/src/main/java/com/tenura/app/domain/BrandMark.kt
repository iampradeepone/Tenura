package com.tenura.app.domain

/**
 * The Tenura mark — "Twin blocks": two brass towers joined by a sky-bridge, standing on a plinth,
 * with cut-out windows, an arched door on the tall tower and one warm lit window.
 *
 * Geometry lives in a 120 × 120 box centred on (60, 60) so every renderer (Compose, PDF canvas, the vector
 * launcher icon and the About animation) draws exactly the same shape. This file has no Android dependencies.
 */
object BrandMark {
    const val VIEWBOX = 120f
    const val CENTER = 60f

    /** Path commands in viewbox units. */
    sealed interface Cmd {
        data class Move(val x: Float, val y: Float) : Cmd
        data class Line(val x: Float, val y: Float) : Cmd
        data class Quad(val cx: Float, val cy: Float, val x: Float, val y: Float) : Cmd
        data object Close : Cmd
    }

    data class Box(val l: Float, val t: Float, val r: Float, val b: Float, val radius: Float = 0f, val topOnly: Boolean = false) {
        val width get() = r - l
        val height get() = b - t
    }

    val shortTower = Box(22f, 40f, 54f, 98f, 4f, topOnly = true)
    val tallTower = Box(66f, 20f, 98f, 98f, 4f, topOnly = true)
    val bridge = Box(54f, 60f, 66f, 67f)
    val plinth = Box(14f, 98f, 106f, 101f, 1.5f)

    private const val WIN_H = 3.6f
    val shortWindows = listOf(50f, 60f, 70f, 80f).map { Box(29f, it, 47f, it + WIN_H, WIN_H / 2) }
    val tallWindows = listOf(30f, 40f, 50f, 60f, 70f).map { Box(73f, it, 91f, it + WIN_H, WIN_H / 2) }

    /** The one window with a light on. */
    val litWindow: Box get() = tallWindows[3]

    /** Arched door at the foot of the tall tower: sides from [b] up to [spring], round top reaching [top]. */
    data class Arch(val l: Float, val r: Float, val b: Float, val spring: Float, val top: Float)
    val door = Arch(76f, 88f, 98f, 89f, 83f)

    /** Everything the mark covers. */
    val bounds = Box(14f, 20f, 106f, 101f)

    // ---------------------------------------------------------------- seal (ring around the towers)

    /** Outer and inner ring radii and their stroke widths, in viewbox units. */
    const val RING_OUTER = 54f
    const val RING_OUTER_STROKE = 2.6f
    const val RING_INNER = 48.5f
    const val RING_INNER_STROKE = 0.9f

    /** How much the towers shrink to sit inside the ring. */
    const val SEAL_MARK_SCALE = 0.64f

    // ---------------------------------------------------------------- paths

    fun box(b: Box): List<Cmd> {
        val r = minOf(b.radius, b.width / 2, b.height / 2)
        if (r <= 0f) return listOf(Cmd.Move(b.l, b.t), Cmd.Line(b.r, b.t), Cmd.Line(b.r, b.b), Cmd.Line(b.l, b.b), Cmd.Close)
        val br = if (b.topOnly) 0f else r
        return buildList {
            add(Cmd.Move(b.l, b.t + r))
            add(Cmd.Quad(b.l, b.t, b.l + r, b.t))
            add(Cmd.Line(b.r - r, b.t))
            add(Cmd.Quad(b.r, b.t, b.r, b.t + r))
            add(Cmd.Line(b.r, b.b - br))
            if (br > 0f) add(Cmd.Quad(b.r, b.b, b.r - br, b.b))
            add(Cmd.Line(b.l + br, b.b))
            if (br > 0f) add(Cmd.Quad(b.l, b.b, b.l, b.b - br))
            add(Cmd.Close)
        }
    }

    fun arch(a: Arch): List<Cmd> {
        val mid = (a.l + a.r) / 2
        return listOf(
            Cmd.Move(a.l, a.b), Cmd.Line(a.l, a.spring),
            Cmd.Quad(a.l, a.top, mid, a.top), Cmd.Quad(a.r, a.top, a.r, a.spring),
            Cmd.Line(a.r, a.b), Cmd.Close,
        )
    }

    /** Short tower with its windows cut out (fill with the even-odd rule). */
    val shortBody: List<Cmd> get() = box(shortTower) + shortWindows.flatMap(::box)

    /** Tall tower with windows and door cut out (fill with the even-odd rule). */
    val tallBody: List<Cmd> get() = box(tallTower) + tallWindows.flatMap(::box) + arch(door)

    /** The whole mark as one even-odd path: used for the single-colour icons. */
    val silhouette: List<Cmd> get() = shortBody + tallBody + box(bridge) + box(plinth)

    /** Outlines (no windows) in the order the About page draws them: plinth, short tower, bridge, tall tower, door. */
    val drawOrder: List<List<Cmd>>
        get() = listOf(
            box(plinth), openOutline(shortTower), box(bridge), openOutline(tallTower), arch(door).dropLast(1),
        )

    /** A tower outline that starts at the bottom-left and ends at the bottom-right, so a pen can trace it. */
    private fun openOutline(b: Box): List<Cmd> {
        val r = b.radius
        return listOf(
            Cmd.Move(b.l, b.b), Cmd.Line(b.l, b.t + r), Cmd.Quad(b.l, b.t, b.l + r, b.t),
            Cmd.Line(b.r - r, b.t), Cmd.Quad(b.r, b.t, b.r, b.t + r), Cmd.Line(b.r, b.b),
        )
    }

    /** Android vector / SVG path data, with coordinates mapped through [scale] then [dx], [dy]. */
    fun pathData(cmds: List<Cmd>, scale: Float = 1f, dx: Float = 0f, dy: Float = 0f): String {
        fun n(v: Float): String {
            val r = Math.round(v * 100f) / 100f
            return if (r == r.toLong().toFloat()) r.toLong().toString() else r.toString()
        }
        fun x(v: Float) = n(v * scale + dx)
        fun y(v: Float) = n(v * scale + dy)
        return cmds.joinToString(" ") {
            when (it) {
                is Cmd.Move -> "M${x(it.x)},${y(it.y)}"
                is Cmd.Line -> "L${x(it.x)},${y(it.y)}"
                is Cmd.Quad -> "Q${x(it.cx)},${y(it.cy)} ${x(it.x)},${y(it.y)}"
                Cmd.Close -> "Z"
            }
        }
    }
}
