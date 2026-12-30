package com.tenura.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tenura.app.ui.dashboard.SkyClock
import com.tenura.app.ui.theme.Brand
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin

// =====================================================================================
//  One street, six views (and a quiet version for the smaller teal headers).
//
//  Every tab hero (Home, Money, Units, Tenants, Settings) and the tenant page draws its picture with the same
//  palette, the same time-of-day sky (sun or moon where the clock puts it, stars at night), the same distant haze,
//  the same pavement with a brass edge, and teal buildings with brass trim and warm lit windows. Only the subject
//  changes. The picture sits on the right; the hero's text keeps the left.
//
//  Drawing happens on a "stage" 390 units wide whose ground line is at y = 312. On a 390 dp phone one unit is one
//  dp; on narrower phones the stage shrinks a little (never below 80%) so the proportions match the text columns,
//  and on wider panes it stays at 1 dp per unit, anchored to the right edge.
//
//  Motion is calm and stops when "Remove animations" is on: buildings rise from the ground and windows light up
//  one by one when a hero first appears; afterwards a few windows switch on and off, lamps breathe, diya flames
//  flicker, doors move in the breeze and the toran sways. The loop is read only while drawing (no recomposition).
// =====================================================================================

internal object Street {
    const val STAGE_WIDTH = 390f
    const val GROUND = 312f
    const val LOOP_MS = 16_000

    val Brass = Color(0xFFE9AE62)
    val BrassBright = Color(0xFFF4C47F)
    val Window = Color(0xFFF7CF8A)
    val WindowWarm = Color(0xFFD9945A)
    val Unlit = Color(0xFF0B3540)
    val FrontTop = Color(0xFF2A7884)
    val FrontBottom = Color(0xFF14505B)
    val SideLight = Color(0xFF11434E)
    val SideDark = Color(0xFF0B3540)
    val Wall = Color(0xFF1B5E69)
    val WallLine = Color(0xFF0E4651)
    val Concrete = Color(0xFF0E3F4A)
    val Wood = Color(0xFF5A341B)
    val Frame = Color(0xFF7A4A26)
    val StepTop = Color(0xFF9A9389)
    val StepBottom = Color(0xFFB5ADA1)
    val Marigold = Color(0xFFF29B30)
    val MarigoldCore = Color(0xFFFFC94D)
    val Leaf = Color(0xFF4E8C5A)
    val Plant = Color(0xFF2F6B4F)
    val PlantLight = Color(0xFF3E8560)
    val Pot = Color(0xFF8E5B34)
    val Clay = Color(0xFFB8612A)
    val Flame = Color(0xFFFFD27A)
    val Interior = Color(0xFFFFE0A6)
    val InteriorDeep = Color(0xFFD98C4A)
}

/** What a scene needs for one frame. */
internal class StreetFrame(
    val intro: Float,
    val loop: Float,
    val night: Float,
    val golden: Float,
    val phase: Float,
    val motion: Boolean,
    /** True in the app's dark theme: the street sits a little deeper and the sun glows softer. */
    val dark: Boolean = false,
) {
    /** How deep the buildings, haze and lamps are shaded: night, or a calm evening tone in the dark theme. */
    val tone: Float = if (dark) maxOf(night, 0.45f) else night
    fun wave(cycles: Int, seed: Float = 0f): Float = if (motion) sin(2f * PI.toFloat() * (loop * cycles + seed)) else 0f
    /** Buildings rise out of the ground during the first part of the intro. */
    val rise: Float get() = easeOut(stage(intro, 0f, 0.55f))
    /** Lights, lamps and flames come on in the second part. */
    val lights: Float get() = stage(intro, 0.35f, 1f)
}

private fun stage(t: Float, from: Float, to: Float): Float = ((t - from) / (to - from)).coerceIn(0f, 1f)
private fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t) * (1f - t)

/** Small stable pseudo-random numbers (0..1), so windows and stars never jump between frames. */
internal fun hash01(i: Int, seed: Int): Float {
    var x = i * 374761393 + seed * 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    return (x and 0xFFFF) / 65535f
}

/**
 * Draws one street scene behind a hero. [groundInset] is the height at the bottom that's covered (Home's trend card,
 * Money's tiles), so the street stands above it.
 */
@Composable
internal fun BoxScope.StreetCanvas(
    clockPhase: Float,
    tag: String,
    groundInset: Dp = 0.dp,
    introMs: Int = 1_700,
    animate: Boolean = true,
    scene: DrawScope.(StreetFrame) -> Unit,
) {
    val motion = rememberSceneMotion() && animate
    val intro = rememberIntro(introMs, motion)
    val loop = rememberLoop(Street.LOOP_MS, motion)
    val dark = Brand.isDark
    Canvas(Modifier.matchParentSize().testTag(tag)) {
        val f = StreetFrame(intro.value, loop.value, SkyClock.nightness(clockPhase), SkyClock.golden(clockPhase), clockPhase, motion, dark)
        val groundY = size.height - groundInset.toPx() - 20.dp.toPx()
        val unit = density * (size.width / (Street.STAGE_WIDTH * density)).coerceIn(0.8f, 1f)
        val originX = size.width - Street.STAGE_WIDTH * unit
        drawBirds(f)
        withTransform({
            translate(originX, groundY - Street.GROUND * unit)
            scale(unit, unit, Offset.Zero)
        }) {
            val below = (size.height - groundY) / unit
            // The canvas edges in stage units: the road runs the full width; the sky adapts to the hero's height.
            val leftEdge = -originX / unit
            val skyHeight = groundY / unit
            drawSkyDetails(f, skyHeight)
            drawHaze(f)
            drawGround(below, leftEdge)
            // Buildings rise out of the ground the first time the hero appears.
            clipRect(left = -200f, top = Street.GROUND - 340f * f.rise, right = Street.STAGE_WIDTH + 200f, bottom = Street.GROUND + below + 4f) {
                scene(f)
            }
        }
    }
}

// ------------------------------------------------------------------ shared sky, haze and ground (stage units)

/**
 * Sun by day, moon and stars by night, placed by the real clock. [skyHeight] is how much sky the hero shows above the
 * ground (stage units), so a short header keeps its sun and stars inside it just as a tall hero does.
 */
private fun DrawScope.drawSkyDetails(f: StreetFrame, skyHeight: Float) {
    val g = Street.GROUND
    val arc = (skyHeight - 46f).coerceIn(40f, 170f)
    val sunE = SkyClock.sunElevation(f.phase)
    if (f.phase <= SkyClock.SUNSET + 0.02f && sunE > -0.12f) {
        val t = (f.phase / SkyClock.SUNSET).coerceIn(0f, 1f)
        val c = Offset(210f + 170f * t, g - 14f - sunE.coerceAtLeast(0f) * arc)
        val warm = lerp(Color(0xFFFFE3B0), Color(0xFFF59A52), f.golden)
        val breathe = 1f + 0.04f * f.wave(2)
        val glow = if (f.dark) 0.38f else 0.55f
        val reach = (arc + 10f) * breathe
        drawCircle(Brush.radialGradient(listOf(warm.copy(alpha = glow), Color(0xFFF2A15E).copy(alpha = 0.16f), Color.Transparent), c, reach), reach, c)
        drawCircle(warm.copy(alpha = if (f.dark) 0.8f else 0.9f), 17f, c)
    }
    if (f.night > 0.05f) {
        val starTop = g - skyHeight + 14f
        val starDepth = (skyHeight * 0.55f).coerceAtMost(160f)
        repeat(26) { i ->
            val x = 140f + hash01(i, 3) * 250f
            val y = starTop + hash01(i, 7) * starDepth
            val tw = 0.55f + 0.45f * f.wave(3 + i % 4, hash01(i, 11))
            drawCircle(Color.White.copy(alpha = f.night * tw * (0.45f + 0.4f * hash01(i, 5))), 0.6f + hash01(i, 9) * 0.9f, Offset(x, y))
        }
        if (f.phase > SkyClock.SUNSET) {
            val t = ((f.phase - SkyClock.SUNSET) / (1f - SkyClock.SUNSET)).coerceIn(0f, 1f)
            val c = Offset(220f + 150f * t, g - 60f - (-sunE).coerceAtLeast(0f) * (arc - 30f).coerceAtLeast(10f))
            drawCircle(Brush.radialGradient(listOf(Color(0x40E8F1F2), Color.Transparent), c, 48f), 48f, c)
            val moon = Path().apply {
                op(
                    Path().apply { addOval(Rect(c, 10f)) },
                    Path().apply { addOval(Rect(Offset(c.x + 4.5f, c.y - 2.5f), 9.2f)) },
                    PathOperation.Difference,
                )
            }
            drawPath(moon, Color(0xFFF2EBD8).copy(alpha = f.night))
        }
    }
}

private fun DrawScope.drawHaze(f: StreetFrame) {
    val haze = lerp(Color(0xFF2F7079), Color(0xFF123B45), f.tone).copy(alpha = 0.55f)
    var x = 150f
    var i = 0
    while (x < Street.STAGE_WIDTH + 20f) {
        val w = 14f + hash01(i, 21) * 12f
        val h = 26f + hash01(i, 23) * 38f
        drawRect(haze, Offset(x, Street.GROUND - h), Size(w - 2f, h))
        x += w
        i++
    }
}

/** The road, edge to edge: kerb highlight, brass edge and lane marks from the screen's left edge [left] to its right. */
private fun DrawScope.drawGround(below: Float, left: Float) {
    val g = Street.GROUND
    val right = Street.STAGE_WIDTH + 200f
    drawRect(Brush.verticalGradient(listOf(Color(0xFF0E3B45), Color(0xFF082A32)), g, g + below), Offset(left, g), Size(right - left, below + 2f))
    drawRect(Color(0xFF2A6A72).copy(alpha = 0.55f), Offset(left, g), Size(right - left, 5f))
    drawLine(Street.Brass.copy(alpha = 0.5f), Offset(left, g), Offset(right, g), 1f)
    if (g + 12f < g + below) {
        // Lane marks on a fixed 30-unit rhythm from the stage, so they line up on every screen width.
        var x = 150f - ceil((150f - left) / 30f) * 30f
        while (x < Street.STAGE_WIDTH) {
            drawRect(Street.Brass.copy(alpha = 0.22f), Offset(x, g + 11f), Size(14f, 2f))
            x += 30f
        }
    }
}

/**
 * A small flock glides across the sky by day, once per loop, entering and leaving beyond the hero's edges so it
 * never pops in or out. Each bird has its own place in a loose V, its own gentle rise and fall, and a natural
 * rhythm: a few slow wingbeats, then a glide with the wings held up. Farther birds are smaller and paler, which
 * gives the flock some depth. Canvas coordinates.
 */
private fun DrawScope.drawBirds(f: StreetFrame) {
    val day = 1f - f.night
    if (!f.motion || day < 0.4f) return
    val window = 0.46f                                 // share of the 16 s loop the crossing takes (~7.4 s)
    if (f.loop > window) return
    val t = f.loop / window
    val u = density
    val tau = 2f * PI.toFloat()
    // Soft fade at both ends as well, in case a very wide or short hero shows the edges.
    val fade = smooth(t / 0.08f) * smooth((1f - t) / 0.08f)
    val dayAlpha = ((day - 0.4f) / 0.3f).coerceIn(0f, 1f)
    val margin = 40f * u
    val leadX = size.width + margin - (size.width + margin * 3f) * t
    val leadY = size.height * 0.2f - 10f * u * t + sin(t * tau * 0.8f) * 5f * u
    val ink = lerp(Color(0xFF0A2E36), Color(0xFF3A2A20), f.golden * 0.6f)
    // (behind the leader, above/below it, scale for distance)
    val flock = listOf(
        Triple(0f, 0f, 1f), Triple(16f, 7f, 0.86f), Triple(17f, -8f, 0.9f), Triple(31f, 13f, 0.74f), Triple(34f, -15f, 0.78f),
    )
    flock.forEachIndexed { i, (back, side, scale) ->
        val seed = hash01(i, 41)
        val bob = sin((t * 3.2f + seed) * tau) * 2.2f * u
        val c = Offset(leadX + back * u, leadY + side * u + bob)
        if (c.x < -margin || c.x > size.width + margin) return@forEachIndexed
        // About 2.5 wingbeats a second, easing into a glide every few seconds.
        val beat = sin((f.loop * 16f * 2.5f + seed) * tau)
        val glide = smooth(sin((t * 1.6f + seed) * tau) * 2f + 0.4f)
        val lift = beat * (1f - glide) + 0.55f * glide         // -1 wings down … 1 wings up
        drawGull(c, 5.4f * u * scale, lift, ink.copy(alpha = (0.42f + 0.22f * scale) * dayAlpha * fade))
    }
}

/** One bird: a small body and two bent wings whose tips rise and fall with [lift]. */
private fun DrawScope.drawGull(c: Offset, span: Float, lift: Float, color: Color) {
    val tipY = c.y - lift * span * 0.62f
    val elbowY = c.y - span * 0.28f - lift * span * 0.18f
    val wing = Path().apply {
        moveTo(c.x - span, tipY)
        quadraticTo(c.x - span * 0.55f, elbowY - span * 0.08f, c.x - span * 0.18f, c.y)
        quadraticTo(c.x, c.y + span * 0.12f, c.x + span * 0.18f, c.y)
        quadraticTo(c.x + span * 0.55f, elbowY - span * 0.08f, c.x + span, tipY)
        // thin lower edge back to the body, so each wing has a little thickness
        quadraticTo(c.x + span * 0.5f, elbowY + span * 0.14f, c.x + span * 0.12f, c.y + span * 0.12f)
        quadraticTo(c.x, c.y + span * 0.2f, c.x - span * 0.12f, c.y + span * 0.12f)
        quadraticTo(c.x - span * 0.5f, elbowY + span * 0.14f, c.x - span, tipY)
        close()
    }
    drawPath(wing, color)
    drawPath(wing, color, style = Stroke(span * 0.1f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
}

private fun smooth(x: Float): Float { val v = x.coerceIn(0f, 1f); return v * v * (3f - 2f * v) }

// ------------------------------------------------------------------ building blocks (stage units)

private fun frontBrush(top: Float, bottom: Float, night: Float) = Brush.verticalGradient(
    listOf(lerp(Street.FrontTop, Color(0xFF1B5A66), night * 0.6f), lerp(Street.FrontBottom, Color(0xFF0D3C46), night * 0.6f)), top, bottom,
)

/** A window grid. Each window lights up in turn during the intro; a few switch on and off over the loop. */
private fun DrawScope.drawWindows(
    f: StreetFrame, x: Float, y: Float, w: Float, h: Float, cols: Int, rows: Int, seed: Int,
    lit: Float = 0.72f, height: Float = 6f, pad: Float = 7f,
) {
    val cw = (w - 2 * pad) / cols
    val rh = (h - 2 * pad) / rows
    val glow = 0.25f + 0.35f * f.tone
    for (r in 0 until rows) for (c in 0 until cols) {
        val i = r * cols + c
        val wx = x + pad + c * cw + cw * 0.2f
        val wy = y + pad + r * rh + (rh - height) / 2f
        val ww = cw * 0.6f
        var on = hash01(i, seed) < lit
        // a few windows change through the loop: someone comes home, someone turns in for the night
        if (hash01(i, seed + 99) > 0.88f && f.motion) on = sin(2f * PI.toFloat() * (f.loop + hash01(i, seed + 7))) > -0.35f
        val appear = stage(f.lights, hash01(i, seed + 3) * 0.7f, hash01(i, seed + 3) * 0.7f + 0.3f)
        drawRect(Street.Unlit.copy(alpha = 0.8f), Offset(wx, wy), Size(ww, height))
        if (on && appear > 0f) {
            drawRect(Street.Window.copy(alpha = glow * appear), Offset(wx - 1.6f, wy - 1.6f), Size(ww + 3.2f, height + 3.2f))
            drawRect(Street.Window.copy(alpha = (0.82f + 0.12f * f.tone) * appear), Offset(wx, wy), Size(ww, height))
        }
    }
}

/** A teal tower with a shaded side, a brass parapet, lit windows and an optional lit lobby. */
private fun DrawScope.drawTower(
    f: StreetFrame, x: Float, height: Float, w: Float, depth: Float, cols: Int, rows: Int, seed: Int, lobby: Boolean = true,
) {
    val g = Street.GROUND
    val top = g - height
    drawPath(Path().apply { moveTo(x + w, top); lineTo(x + w + depth, top + depth * 0.5f); lineTo(x + w + depth, g); lineTo(x + w, g); close() },
        Brush.horizontalGradient(listOf(Street.SideLight, Street.SideDark), x + w, x + w + depth))
    drawRect(frontBrush(top, g, f.tone), Offset(x, top), Size(w, height))
    drawRect(Street.Brass.copy(alpha = 0.75f), Offset(x, top), Size(w, 2.5f))
    drawLine(Street.Brass.copy(alpha = 0.35f), Offset(x + w, top), Offset(x + w, g), 1f)
    drawWindows(f, x, top + 4f, w, height - if (lobby) 22f else 6f, cols, rows, seed)
    if (lobby) {
        val dx = x + w / 2f - 8f
        val on = f.lights
        drawRect(Street.Brass.copy(alpha = 0.8f), Offset(dx - 4f, g - 17f), Size(24f, 3f))
        drawRect(lerp(Color(0xFF2B6A74), Street.Window, on).copy(alpha = 0.92f), Offset(dx, g - 14f), Size(16f, 14f))
        drawLine(Street.FrontBottom, Offset(dx + 8f, g - 14f), Offset(dx + 8f, g), 1.2f)
        if (on > 0f) drawCircle(Brush.radialGradient(listOf(Street.Window.copy(alpha = 0.3f * on), Color.Transparent), Offset(dx + 8f, g), 22f), 22f, Offset(dx + 8f, g))
    }
}

private fun DrawScope.drawLamp(f: StreetFrame, x: Float, height: Float) {
    val g = Street.GROUND
    val pole = Color(0xFF0A3038)
    drawLine(pole, Offset(x, g), Offset(x, g - height), 2f)
    drawPath(Path().apply { moveTo(x, g - height); quadraticTo(x + 8f, g - height, x + 10f, g - height + 6f) }, pole, style = Stroke(2f))
    val c = Offset(x + 10f, g - height + 7f)
    val on = f.lights
    val breathe = 1f + 0.06f * f.wave(4, 0.3f)
    val r = (12f + 8f * f.tone) * breathe
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD9A0).copy(alpha = (0.32f + 0.18f * f.tone) * on), Color.Transparent), c, r), r, c)
    drawCircle(lerp(Color(0xFF3A4A4C), Color(0xFFFFE3B0), on), 2.6f, c)
}

private fun DrawScope.drawPlant(x: Float, size: Float = 1f) {
    val g = Street.GROUND
    drawRect(Street.Pot, Offset(x, g - 16f * size), Size(16f * size, 16f * size))
    drawCircle(Street.Plant, 11f * size, Offset(x + 8f * size, g - 24f * size))
    drawCircle(Street.PlantLight, 6f * size, Offset(x + 3f * size, g - 29f * size))
}

private fun DrawScope.drawDiya(f: StreetFrame, cx: Float, base: Float, seed: Int, lit: Float = 1f) {
    val on = lit * f.lights
    if (on > 0f) drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB347).copy(alpha = 0.42f * on), Color.Transparent), Offset(cx, base - 5f), 13f), 13f, Offset(cx, base - 5f))
    drawPath(Path().apply { moveTo(cx - 6f, base); quadraticTo(cx, base + 6f, cx + 6f, base); close() }, Street.Clay)
    if (on > 0f) {
        val flick = 1f + 0.16f * f.wave(53 + seed, seed * 0.17f) + 0.08f * f.wave(31, seed * 0.29f)
        val h = 9f * flick
        drawPath(Path().apply { moveTo(cx, base - 1f); quadraticTo(cx - 3f, base - h * 0.45f, cx, base - 1f - h); quadraticTo(cx + 3f, base - h * 0.45f, cx, base - 1f); close() },
            Brush.verticalGradient(listOf(Color(0xFFFFF1B8).copy(alpha = on), Color(0xFFFFA43A).copy(alpha = on)), base - 1f - h, base - 1f))
    }
}

/** A marigold-and-mango-leaf toran across [x0]..[x1], hanging at [y]; sways gently. */
private fun DrawScope.drawToran(f: StreetFrame, x0: Float, x1: Float, y: Float, beads: Int, seed: Int) {
    val sway = 1.2f * f.wave(3, seed * 0.13f)
    for (k in 0..beads) {
        val t = k / beads.toFloat()
        val px = x0 + (x1 - x0) * t + sway * sin(PI.toFloat() * t)
        val py = y + 5f * sin(PI.toFloat() * t)
        if (k % 2 == 1) {
            drawCircle(Street.Marigold, 3.5f, Offset(px, py))
            drawCircle(Street.MarigoldCore, 1.5f, Offset(px, py))
        } else {
            drawPath(Path().apply { moveTo(px, py - 2f); quadraticTo(px + 3.4f, py + 4.5f, px, py + 10f); quadraticTo(px - 3.4f, py + 4.5f, px, py - 2f) }, Street.Leaf)
        }
    }
}

/** Brass text (a nameplate or signboard) fitted into [width], centred on [cx]. */
private fun DrawScope.drawFittedText(text: String, cx: Float, baseline: Float, width: Float, maxSize: Float, color: Color, paint: android.graphics.Paint) {
    paint.color = android.graphics.Color.argb((color.alpha * 255).toInt(), (color.red * 255).toInt(), (color.green * 255).toInt(), (color.blue * 255).toInt())
    paint.textSize = maxSize
    val w = paint.measureText(text)
    if (w > width) paint.textSize = (maxSize * width / w).coerceAtLeast(4f)
    drawIntoCanvas { it.nativeCanvas.drawText(text, cx, baseline, paint) }
}

/** Shared bold, centred paint for nameplates and signboards. */
@Composable
internal fun rememberStreetTextPaint(): android.graphics.Paint = remember {
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        letterSpacing = 0.08f
    }
}

// ------------------------------------------------------------------ Home: the neighbourhood

internal fun DrawScope.drawHomeStreet(f: StreetFrame) {
    val g = Street.GROUND
    drawTower(f, 252f, 150f, 54f, 14f, 4, 8, 1)
    drawTower(f, 316f, 108f, 40f, 11f, 3, 5, 2)
    // a house with a pitched roof and an arched, lit door
    val hx = 360f
    drawRect(frontBrush(g - 52f, g, f.tone), Offset(hx, g - 52f), Size(40f, 52f))
    val roof = Path().apply { moveTo(hx - 5f, g - 50f); lineTo(hx + 20f, g - 74f); lineTo(hx + 45f, g - 50f); close() }
    drawPath(roof, Color(0xFF1E6A75))
    drawPath(roof, Street.Brass.copy(alpha = 0.6f), style = Stroke(1f, join = StrokeJoin.Round))
    val door = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(hx + 14f, g - 26f, hx + 26f, g, 6f, 6f)) }
    drawPath(door, lerp(Color(0xFF2B6A74), Street.Window, f.lights).copy(alpha = 0.92f))
    drawLamp(f, 240f, 36f)
}

// ------------------------------------------------------------------ Money: the year rising over the street

/**
 * Running total of the year's months so far, scaled 0..1, ending at the latest month with income. A gentle default
 * rise when there's no income yet, so the picture never looks broken.
 */
internal fun incomeCurve(monthly: List<Long>): List<Float> {
    val last = monthly.indexOfLast { it != 0L }
    if (last < 1) return listOf(0.08f, 0.16f, 0.22f, 0.38f, 0.48f, 0.6f, 0.78f, 1f)
    var running = 0L
    val cumulative = monthly.take(last + 1).map { running += it.coerceAtLeast(0); running }
    val max = cumulative.max().coerceAtLeast(1)
    return listOf(0f) + cumulative.map { it.toFloat() / max }
}

internal fun DrawScope.drawMoneyStreet(f: StreetFrame, curve: List<Float>) {
    val g = Street.GROUND
    drawTower(f, 272f, 118f, 46f, 13f, 3, 6, 4)
    drawTower(f, 330f, 84f, 36f, 10f, 3, 4, 5)
    if (curve.size < 2) return
    val left = 250f
    val right = 371f
    val pts = curve.mapIndexed { i, v -> Offset(left + (right - left) * i / (curve.size - 1), g - 18f - 96f * v) }
    val line = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) {
            val a = pts[i - 1]; val b = pts[i]; val mx = (a.x + b.x) / 2f
            cubicTo(mx, a.y, mx, b.y, b.x, b.y)
        }
    }
    val draw = easeOut(stage(f.intro, 0.25f, 0.95f))
    val measure = PathMeasure().apply { setPath(line, false) }
    val shown = Path().also { measure.getSegment(0f, measure.length * draw, it, true) }
    val area = Path().apply { addPath(line); lineTo(pts.last().x, g); lineTo(pts.first().x, g); close() }
    clipRect(right = left + (right - left) * draw + 2f) {
        drawPath(area, Brush.verticalGradient(listOf(Street.Brass.copy(alpha = 0.36f), Street.Brass.copy(alpha = 0f)), g - 120f, g))
    }
    drawPath(shown, Street.Brass.copy(alpha = 0.25f), style = Stroke(7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(shown, Street.BrassBright, style = Stroke(2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    pts.dropLast(1).forEachIndexed { i, p -> if (draw >= i / (pts.size - 1f)) drawCircle(Street.BrassBright, 2.2f, p) }
    if (draw >= 0.99f) {
        val now = pts.last()
        val pulse = if (f.motion) (f.loop * 8f) % 1f else 0.4f
        drawCircle(Color(0xFFFFD9A0).copy(alpha = 0.45f * (1f - pulse)), 6f + 12f * pulse, now)
        drawCircle(Color.White, 4.6f, now)
        drawCircle(Street.Brass, 2.6f, now)
    }
}

// ------------------------------------------------------------------ Units: your building, cut away

/** Columns and rows of flats for [count] windows, kept to a building that fits the hero. */
internal fun cutawayGrid(count: Int): Pair<Int, Int> {
    val cols = when { count > 28 -> 5; count > 18 -> 4; else -> 3 }
    return cols to ceil(count / cols.toFloat()).toInt().coerceAtLeast(1)
}

internal fun DrawScope.drawUnitsStreet(f: StreetFrame, occupied: Int, total: Int) {
    val g = Street.GROUND
    val n = windowCount(total)
    val litCount = litWindows(occupied, total)
    val (cols, rows) = cutawayGrid(n)
    val cellW = 44f
    val w = cols * cellW + 12f
    val floorH = minOf(30f, 158f / rows)
    val groundFloor = 22f
    val height = rows * floorH + 8f + groundFloor
    val x = 362f - w
    val top = g - height
    drawPath(Path().apply { moveTo(x + w, top); lineTo(x + w + 16f, top + 8f); lineTo(x + w + 16f, g); lineTo(x + w, g); close() },
        Brush.horizontalGradient(listOf(Street.SideLight, Street.SideDark), x + w, x + w + 16f))
    drawRect(Street.Concrete, Offset(x, top), Size(w, height))
    // which flats are let: a stable shuffled order, so the lit pattern doesn't jump
    val order = (0 until n).sortedBy { hash01(it, 17) }
    val litSet = order.take(litCount).toSet()
    for (r in 0 until rows) {
        val fy = top + 8f + r * floorH
        for (c in 0 until cols) {
            val i = r * cols + c
            if (i >= n) continue
            val cx = x + 6f + c * (w - 12f) / cols
            val cw = (w - 12f) / cols - 4f
            val room = Rect(cx + 2f, fy + 2f, cx + 2f + cw, fy + floorH - 3f)
            if (i in litSet) {
                // lights come on floor by floor, from the ground up
                val on = stage(f.lights, (rows - 1 - r) / rows.toFloat() * 0.6f, (rows - 1 - r) / rows.toFloat() * 0.6f + 0.35f)
                drawRect(lerp(Color(0xFF123F49), Street.Window, on).copy(alpha = 0.9f), room.topLeft, room.size)
                if (on > 0f && room.height > 12f) {
                    drawRect(Street.WindowWarm.copy(alpha = 0.5f * on), Offset(room.left, room.bottom - 6f), Size(room.width, 6f))
                    drawRect(Color(0xFF8E5B34).copy(alpha = 0.55f * on), Offset(room.left + room.width * 0.55f, room.bottom - 14f), Size(room.width * 0.3f, 8f))
                    val lamp = 0.85f + 0.15f * f.wave(5, hash01(i, 31))
                    drawCircle(Color(0xFFFFF3D6).copy(alpha = on * lamp), 1.8f, Offset(room.left + room.width * 0.3f, room.top + 4f))
                }
            } else {
                drawRect(Street.Unlit, room.topLeft, room.size)
                drawRect(Street.Brass.copy(alpha = 0.35f), room.topLeft, room.size,
                    style = Stroke(0.8f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2f, 2f))))
            }
        }
        drawRect(Street.Brass.copy(alpha = 0.55f), Offset(x, fy + floorH - 3f), Size(w, 3f))
    }
    // roof: parapet, water tank and a flag in the breeze
    drawRect(Street.Brass.copy(alpha = 0.8f), Offset(x - 4f, top - 4f), Size(w + 8f, 5f))
    drawRect(Street.Brass.copy(alpha = 0.7f), Offset(x + 14f, top - 16f), Size(20f, 12f), style = Stroke(1f))
    val pole = x + w - 14f
    drawLine(Street.Brass.copy(alpha = 0.8f), Offset(pole, top - 4f), Offset(pole, top - 26f), 1f)
    val flap = 1.5f * f.wave(6)
    drawPath(Path().apply { moveTo(pole, top - 26f); quadraticTo(pole + 6f, top - 25f + flap, pole + 11f, top - 23f); lineTo(pole, top - 20f); close() }, Street.Marigold)
    // ground floor with the entrance
    drawRect(Street.FrontBottom, Offset(x, g - groundFloor), Size(w, groundFloor))
    val ex = x + w / 2f
    drawPath(Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(ex - 9f, g - 18f, ex + 9f, g, 9f, 9f)) },
        lerp(Color(0xFF2B6A74), Street.Window, f.lights).copy(alpha = 0.92f))
    drawLamp(f, x - 22f, 44f)
}

// ------------------------------------------------------------------ Tenants: the doorstep

internal fun DrawScope.drawTenantsStreet(f: StreetFrame, active: Int) {
    val g = Street.GROUND
    val wx = 186f
    val top = g - 150f
    drawRect(lerp(Street.Wall, Color(0xFF154C56), f.tone * 0.5f), Offset(wx, top), Size(Street.STAGE_WIDTH - wx + 4f, g - top))
    var ly = top
    while (ly < g) { drawLine(Street.WallLine.copy(alpha = 0.45f), Offset(wx, ly), Offset(Street.STAGE_WIDTH + 4f, ly), 1f); ly += 14f }
    drawRect(Street.Brass.copy(alpha = 0.75f), Offset(wx - 4f, top - 6f), Size(Street.STAGE_WIDTH - wx + 8f, 7f))
    drawRect(Street.StepTop, Offset(wx - 10f, g - 7f), Size(Street.STAGE_WIDTH - wx + 14f, 7f))
    val dw = 44f
    val dh = 92f
    val gap = 16f
    val left = Street.STAGE_WIDTH - 14f - 3 * dw - 2 * gap
    val openings = floatArrayOf(0.7f, 0.32f, 0.06f)
    for (i in 0 until 3) {
        val x = left + i * (dw + gap)
        val t = g - 7f - dh
        drawRect(Street.Frame, Offset(x - 6f, t - 6f), Size(dw + 12f, dh + 6f))
        val light = f.lights
        drawRect(Brush.verticalGradient(listOf(lerp(Color(0xFF3A2210), Street.Interior, light), lerp(Color(0xFF2A1A0E), Street.InteriorDeep, light)), t, t + dh), Offset(x, t), Size(dw, dh))
        val open = (openings[i] * easeOut(stage(f.intro, 0.4f, 1f)) + 0.03f * f.wave(2, i * 0.37f)).coerceIn(0f, 1f)
        val leaf = dw / 2f * (1f - open * 0.8f)
        drawRect(Street.Wood, Offset(x, t), Size(leaf, dh))
        drawRect(Street.Wood, Offset(x + dw - leaf, t), Size(leaf, dh))
        if (leaf > 4f) {
            drawCircle(Street.Brass, 1.4f, Offset(x + leaf - 3f, t + dh * 0.55f))
            drawCircle(Street.Brass, 1.4f, Offset(x + dw - leaf + 3f, t + dh * 0.55f))
        }
        if (light > 0f) drawOval(Brush.radialGradient(listOf(Color(0xFFFFC982).copy(alpha = 0.3f * light * (0.4f + open)), Color.Transparent), Offset(x + dw / 2f, g + 2f), 40f),
            Offset(x + dw / 2f - 40f, g - 4f), Size(80f, 12f))
        drawToran(f, x - 4f, x + dw + 4f, t - 4f, 6, i)
    }
    // diyas along the step, one per tenant (up to seven)
    val count = diyaCount(active)
    val span = 3 * dw + 2 * gap + 20f
    for (k in 0 until count) {
        val cx = left - 10f + span * (k + 0.5f) / count
        drawDiya(f, cx, g - 8f, k)
    }
    drawPlant(wx + 6f)
}

// ------------------------------------------------------------------ Settings: your office front

internal fun DrawScope.drawOfficeStreet(f: StreetFrame, name: String, paint: android.graphics.Paint) {
    val g = Street.GROUND
    val x = 236f
    val w = 140f
    val top = g - 164f
    drawPath(Path().apply { moveTo(x + w, top); lineTo(x + w + 14f, top + 7f); lineTo(x + w + 14f, g); lineTo(x + w, g); close() },
        Brush.horizontalGradient(listOf(Street.SideLight, Street.SideDark), x + w, x + w + 14f))
    drawRect(frontBrush(top, g, f.tone), Offset(x, top), Size(w, g - top))
    drawRect(Street.Brass.copy(alpha = 0.8f), Offset(x - 4f, top - 5f), Size(w + 8f, 6f))
    drawWindows(f, x, top + 6f, w, 62f, 4, 2, 8, lit = 0.8f)
    // signboard with the business name, and a brass shine that passes across it once a loop
    val sy = top + 76f
    val board = Rect(x + 10f, sy, x + w - 10f, sy + 22f)
    drawRoundRect(Color(0xFF0B2E36), board.topLeft, board.size, androidx.compose.ui.geometry.CornerRadius(3f))
    drawRoundRect(Street.Brass, board.topLeft, board.size, androidx.compose.ui.geometry.CornerRadius(3f), style = Stroke(1.4f))
    drawFittedText(name.uppercase(), board.center.x, sy + 15f, board.width - 12f, 9f, Street.Brass, paint)
    if (f.motion) {
        val s = stage(f.loop, 0.55f, 0.68f)
        if (s in 0.001f..0.999f) clipRect(board.left, board.top, board.right, board.bottom) {
            val sx = board.left - 30f + (board.width + 60f) * s
            drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent), Offset(sx - 14f, board.top), Offset(sx + 14f, board.bottom)),
                Offset(sx - 14f, board.top), Size(28f, board.height))
        }
    }
    // striped awning
    val ay = sy + 30f
    val stripe = (w - 12f) / 10f
    for (k in 0 until 10) {
        drawPath(Path().apply { moveTo(x + 6f + k * stripe, ay); lineTo(x + 6f + (k + 1) * stripe, ay); lineTo(x + 3f + (k + 1) * stripe, ay + 12f); lineTo(x + 3f + k * stripe, ay + 12f); close() },
            if (k % 2 == 1) Street.Brass else Color(0xFFF3E7D2))
    }
    // lit shopfront with a desk, and the door
    val fy = ay + 14f
    val on = f.lights
    drawRect(lerp(Color(0xFF123F49), Color(0xFFFFD9A0), on).copy(alpha = 0.92f), Offset(x + 12f, fy), Size(w * 0.55f, g - fy))
    drawRect(Street.Frame.copy(alpha = 0.7f), Offset(x + 24f, g - 20f), Size(52f, 8f))
    drawRoundRect(Color(0xFF0B2E36).copy(alpha = 0.6f), Offset(x + 44f, g - 34f), Size(14f, 10f), androidx.compose.ui.geometry.CornerRadius(2f))
    val dx = x + w * 0.55f + 22f
    drawRect(Street.Wood, Offset(dx, fy), Size(30f, g - fy))
    drawRect(Street.Window.copy(alpha = 0.5f * on), Offset(dx + 3f, fy + 3f), Size(24f, g - fy - 3f))
    drawCircle(Street.Brass, 1.5f, Offset(dx + 24f, (fy + g) / 2f))
    if (on > 0f) drawOval(Brush.radialGradient(listOf(Color(0xFFFFC982).copy(alpha = 0.28f * on), Color.Transparent), Offset(x + w * 0.4f, g + 2f), 60f),
        Offset(x + w * 0.4f - 60f, g - 4f), Size(120f, 12f))
    drawPlant(x - 18f)
}

// ------------------------------------------------------------------ Tenant page: this tenant's front door

internal fun DrawScope.drawTenantDoor(f: StreetFrame, state: EntranceState, unitLabel: String, paint: android.graphics.Paint) {
    val g = Street.GROUND
    val out = state == EntranceState.MOVED_OUT
    val target = when (state) { EntranceState.PAID -> 0.72f; EntranceState.DUE -> 0.3f; else -> 0f }
    val wx = 192f
    val top = g - 214f
    drawRect(if (out) Color(0xFF174E58) else lerp(Street.Wall, Color(0xFF154C56), f.tone * 0.5f), Offset(wx, top), Size(Street.STAGE_WIDTH - wx + 4f, g - top))
    var ly = top
    while (ly < g) { drawLine(Street.WallLine.copy(alpha = 0.45f), Offset(wx, ly), Offset(Street.STAGE_WIDTH + 4f, ly), 1f); ly += 14f }
    drawRect(Street.Brass.copy(alpha = 0.75f), Offset(wx - 4f, top - 6f), Size(Street.STAGE_WIDTH - wx + 8f, 7f))

    val dw = 84f
    val dh = 150f
    val dx = Street.STAGE_WIDTH - 30f - dw
    val dt = g - 12f - dh
    // sunshade (chajja) over the door
    drawPath(Path().apply { moveTo(dx - 26f, dt - 30f); lineTo(dx + dw + 26f, dt - 30f); lineTo(dx + dw + 34f, dt - 18f); lineTo(dx - 34f, dt - 18f); close() }, Street.Concrete)
    drawRect(Street.Brass.copy(alpha = 0.55f), Offset(dx - 30f, dt - 18f), Size(dw + 60f, 2f))
    drawRect(Street.Frame, Offset(dx - 8f, dt - 8f), Size(dw + 16f, dh + 8f))
    val open = (target * easeOut(stage(f.intro, 0.35f, 1f)) + if (target > 0f) 0.025f * f.wave(2) else 0f).coerceIn(0f, 1f)
    val light = if (open > 0f) f.lights * (if (state == EntranceState.PAID) 1f else 0.75f) else 0f
    drawRect(Brush.verticalGradient(listOf(lerp(Color(0xFF3A2210), Street.Interior, light), lerp(Color(0xFF2A1A0E), Street.InteriorDeep, light)), dt, dt + dh), Offset(dx, dt), Size(dw, dh))
    if (light > 0f) drawOval(Brush.radialGradient(listOf(Color(0xFFFFC982).copy(alpha = 0.36f * light), Color.Transparent), Offset(dx + dw / 2f, g - 4f), 70f),
        Offset(dx + dw / 2f - 70f, g - 13f), Size(140f, 18f))
    val leaf = dw / 2f * (1f - open * 0.8f)
    val wood = if (out) Color(0xFF4A2C17) else Street.Wood
    for (lx in floatArrayOf(dx, dx + dw - leaf)) {
        drawRect(wood, Offset(lx, dt), Size(leaf, dh))
        if (leaf > 16f) {
            drawRect(Street.Brass.copy(alpha = 0.35f), Offset(lx + 5f, dt + 10f), Size(leaf - 10f, dh * 0.36f), style = Stroke(1f))
            drawRect(Street.Brass.copy(alpha = 0.35f), Offset(lx + 5f, dt + dh * 0.52f), Size(leaf - 10f, dh * 0.4f), style = Stroke(1f))
        }
    }
    drawCircle(Street.Brass, 2f, Offset(dx + leaf - 5f, dt + dh * 0.5f))
    drawCircle(Street.Brass, 2f, Offset(dx + dw - leaf + 5f, dt + dh * 0.5f))
    if (out) {
        val cx = dx + dw / 2f
        val lock = Color(0xFFB5ADA1)
        drawRoundRect(lock, Offset(cx - 7f, dt + dh * 0.5f - 2f), Size(14f, 12f), androidx.compose.ui.geometry.CornerRadius(2f))
        drawArc(lock, 180f, 180f, false, Offset(cx - 4f, dt + dh * 0.5f - 10f), Size(8f, 10f), style = Stroke(2f))
        drawLine(lock, Offset(cx - 14f, dt - 6f), Offset(cx - 8f, dt + 16f), 1f)
        drawLine(lock, Offset(cx + 14f, dt - 6f), Offset(cx + 8f, dt + 16f), 1f)
        val swing = 1.5f * f.wave(2)
        withTransform({ rotate(swing, Offset(cx, dt - 6f)) }) {
            drawRoundRect(Color(0xFFF3E7D2), Offset(cx - 24f, dt + 16f), Size(48f, 20f), androidx.compose.ui.geometry.CornerRadius(3f))
            drawFittedText("TO LET", cx, dt + 30f, 40f, 10f, Street.Frame, paint)
        }
    }
    // the porch lamp: on unless the home is empty
    val lampOn = if (out) 0f else f.lights
    drawRoundRect(lerp(Color(0xFF3A4A4C), Color(0xFFFFE3B0), lampOn), Offset(dx + dw / 2f - 5f, dt - 17f), Size(10f, 7f), androidx.compose.ui.geometry.CornerRadius(2f))
    if (lampOn > 0f) {
        val r = (22f + 6f * f.tone) * (1f + 0.05f * f.wave(4))
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD9A0).copy(alpha = (if (state == EntranceState.OVERDUE) 0.2f else 0.32f) * lampOn), Color.Transparent), Offset(dx + dw / 2f, dt - 10f), r), r, Offset(dx + dw / 2f, dt - 10f))
    }
    if (!out) drawToran(f, dx - 6f, dx + dw + 6f, dt - 6f, 10, 5)
    // brass nameplate with the unit number, and the bell
    val plate = Rect(dx - 44f, dt + 40f, dx - 8f, dt + 58f)
    drawRoundRect(Color(0xFFD8AE6A), plate.topLeft, plate.size, androidx.compose.ui.geometry.CornerRadius(3f))
    drawRoundRect(Street.Frame, plate.topLeft, plate.size, androidx.compose.ui.geometry.CornerRadius(3f), style = Stroke(1f))
    drawFittedText(unitLabel, plate.center.x, plate.top + 12.5f, plate.width - 6f, 8.5f, Color(0xFF3A2210), paint)
    drawCircle(Street.Brass.copy(alpha = 0.8f), 3f, Offset(plate.center.x, plate.bottom + 12f))
    // steps and diyas
    drawRect(Street.StepTop, Offset(dx - 22f, g - 12f), Size(dw + 44f, 6f))
    drawRect(Street.StepBottom, Offset(dx - 32f, g - 6f), Size(dw + 64f, 6f))
    if (state == EntranceState.PAID || state == EntranceState.DUE) {
        drawDiya(f, dx - 14f, g - 12f, 1)
        drawDiya(f, dx + dw + 14f, g - 12f, 2)
    }
    drawPlant(wx + 8f)
}

// ------------------------------------------------------------------ the quiet street (smaller teal headers)

/** Two slim towers and a lamp at the far right, so a short header's text keeps the rest of the sky. */
internal fun DrawScope.drawQuietStreet(f: StreetFrame) {
    drawTower(f, 334f, 62f, 28f, 8f, 2, 4, 31, lobby = false)
    drawTower(f, 366f, 42f, 22f, 6f, 2, 2, 32, lobby = false)
    drawLamp(f, 318f, 30f)
}

// ------------------------------------------------------------------ the scenes as hero backgrounds

/** Move-out, Remind all and other teal headers: the same sky and road, kept quiet behind the text. */
@Composable
internal fun BoxScope.QuietStreetScene(clockPhase: Float) =
    StreetCanvas(clockPhase, "scene_quiet", introMs = 1_200) { drawQuietStreet(it) }

/** Home: the neighbourhood. */
@Composable
internal fun BoxScope.HomeStreetScene(clockPhase: Float, groundInset: Dp, animate: Boolean = true) =
    StreetCanvas(clockPhase, "skyline_scene", groundInset, animate = animate) { drawHomeStreet(it) }

/** Money: the year's income as a gold line rising over the street. */
@Composable
internal fun BoxScope.MoneyStreetScene(clockPhase: Float, monthlyReceived: List<Long>, groundInset: Dp) {
    val curve = remember(monthlyReceived) { incomeCurve(monthlyReceived) }
    StreetCanvas(clockPhase, "scene_money", groundInset, introMs = 2_000) { drawMoneyStreet(it, curve) }
}

/** Units: the building cut away, one lit flat per let unit. */
@Composable
internal fun BoxScope.UnitsStreetScene(clockPhase: Float, occupied: Int, total: Int) =
    StreetCanvas(clockPhase, "scene_units") { drawUnitsStreet(it, occupied, total) }

/** Tenants: the doorstep, one diya per tenant (up to seven). */
@Composable
internal fun BoxScope.TenantsStreetScene(clockPhase: Float, activeTenants: Int) =
    StreetCanvas(clockPhase, "scene_tenants") { drawTenantsStreet(it, activeTenants) }

/** Settings: the business's own office front, its name on the signboard. */
@Composable
internal fun BoxScope.OfficeStreetScene(clockPhase: Float, businessName: String) {
    val paint = rememberStreetTextPaint()
    StreetCanvas(clockPhase, "scene_settings") { drawOfficeStreet(it, businessName.ifBlank { "Tenura" }, paint) }
}

/** Tenant page: this tenant's front door, in the state of their rent. */
@Composable
internal fun BoxScope.TenantDoorScene(clockPhase: Float, state: EntranceState, unitLabel: String) {
    val paint = rememberStreetTextPaint()
    StreetCanvas(clockPhase, "scene_tenant_door") { drawTenantDoor(it, state, unitLabel, paint) }
}
