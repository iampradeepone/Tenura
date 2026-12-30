package com.tenura.app.ui.components

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.only
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.tenura.app.ui.dashboard.SkyClock
import com.tenura.app.ui.theme.Brand
import com.tenura.app.ui.theme.LocalSceneMotion
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

// =====================================================================================
//  Shared pieces for the heroes: motion switches, the time-of-day sky, and the numbers behind each street scene
//  (the scenes themselves are drawn in StreetScenes.kt).
// =====================================================================================

/** True when scenes may move: not in UI tests and not with the phone's "Remove animations" on. */
@Composable
fun rememberSceneMotion(): Boolean {
    val allowed = LocalSceneMotion.current
    val resolver = LocalContext.current.contentResolver
    val systemOn = remember {
        runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f) > 0f
    }
    return allowed && systemOn
}

/** 0..1 repeating every [periodMs] (stays 0 when motion is off). Read it only inside drawing code. */
@Composable
fun rememberLoop(periodMs: Int, motion: Boolean): State<Float> =
    if (motion) {
        rememberInfiniteTransition(label = "loop$periodMs").animateFloat(
            0f, 1f, infiniteRepeatable(tween(periodMs, easing = LinearEasing)), label = "t",
        )
    } else remember { mutableFloatStateOf(0f) }

/** 0 → 1 once when the scene first appears (already 1 when motion is off). */
@Composable
fun rememberIntro(durationMs: Int, motion: Boolean, delayMs: Long = 150): State<Float> {
    val anim = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) { delay(delayMs); anim.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing)) } else anim.snapTo(1f)
    }
    return anim.asState()
}

/** Sky colours for the current time of day, blended with the brand teal so it never looks off-brand. Refreshes every minute. */
@Composable
fun rememberHeroSky(): HeroSky {
    val teal = Brand.Teal
    val deep = Brand.TealDeep
    val phase by produceState(SkyClock.phaseFromClock(LocalTime.now())) {
        while (true) { delay(60_000); value = SkyClock.phaseFromClock(LocalTime.now()) }
    }
    return remember(phase, teal, deep) { heroSkyForPhase(phase, teal, deep) }
}

internal fun heroSkyForPhase(phase: Float, teal: Color, deep: Color): HeroSky {
    val (top, bottom) = SkyClock.sky(phase)
    return HeroSky(
        top = lerp(teal, top, 0.45f),
        bottom = lerp(deep, bottom, 0.28f),
        night = SkyClock.nightness(phase),
        golden = SkyClock.golden(phase),
    )
}

data class HeroSky(val top: Color, val bottom: Color, val night: Float, val golden: Float)

/** The sky behind the system icons stays dark enough for white icons at every hour. */
internal fun heroStatusBarColor(skyTop: Color): Color = lerp(Color(0xFF0B2E36), skyTop, 0.75f)

/** Paints the time-of-day sky, a few still stars at night, and the left-side shade that keeps white text readable. */
fun DrawScope.drawHeroSky(sky: HeroSky, scrimWidth: Float = 0.68f) {
    drawRect(Brush.linearGradient(listOf(sky.top, sky.bottom), Offset(0f, 0f), Offset(size.width * 0.6f, size.height * 1.4f)))
    if (sky.golden > 0.05f) {
        drawRect(Brush.radialGradient(listOf(Color(0xFFF2A15E).copy(alpha = 0.22f * sky.golden), Color.Transparent),
            Offset(size.width, size.height), size.width * 0.7f))
    }
    if (sky.night > 0.4f) {
        var seed = 11
        repeat(14) {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val x = (seed % 1000) / 1000f
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val y = (seed % 1000) / 1000f
            drawCircle(Color.White.copy(alpha = 0.35f * sky.night * (0.4f + (it % 3) * 0.3f)), (0.6f + (it % 3) * 0.35f) * density,
                Offset(size.width * (0.35f + x * 0.65f), size.height * y * 0.7f))
        }
    }
    drawRect(Brush.horizontalGradient(listOf(Color(0xFF07313A).copy(alpha = 0.40f), Color.Transparent), 0f, size.width * scrimWidth))
}

/** Windows drawn for [total] units (capped so they stay legible). */
internal fun windowCount(total: Int): Int = if (total <= 0) 12 else total.coerceAtMost(40)

/** How many of the drawn windows are lit for [occupied] of [total] units. */
internal fun litWindows(occupied: Int, total: Int): Int =
    if (total <= 0) 0 else (occupied.toFloat() * windowCount(total) / total).roundToInt().coerceIn(0, windowCount(total))

/** Diyas shown for [active] tenants: one each, at least one, at most [max]. */
internal fun diyaCount(active: Int, max: Int = 7): Int = active.coerceIn(1, max)

// =====================================================================================
//  Tenant page — the tenant's front door. Doors, light, diya and window show how they stand.
// =====================================================================================

enum class EntranceState { PAID, DUE, OVERDUE, MOVED_OUT }

/** Paid up (or in advance) → open; due soon / part paid → half open; overdue → nearly shut; moved out → locked. */
internal fun entranceStateFor(isActive: Boolean, status: com.tenura.app.domain.RentStatus): EntranceState = when {
    !isActive -> EntranceState.MOVED_OUT
    status == com.tenura.app.domain.RentStatus.OVERDUE -> EntranceState.OVERDUE
    status == com.tenura.app.domain.RentStatus.PAID -> EntranceState.PAID
    else -> EntranceState.DUE
}

/** How open the doors are, how bright the light, window and diya — and whether it's locked up. */
internal data class EntranceLook(val open: Float, val light: Float, val window: Float, val flame: Float, val closed: Float)

internal fun entranceLook(state: EntranceState): EntranceLook = when (state) {
    EntranceState.PAID -> EntranceLook(open = 0.85f, light = 1f, window = 1f, flame = 1f, closed = 0f)
    EntranceState.DUE -> EntranceLook(open = 0.45f, light = 0.75f, window = 0.8f, flame = 0.9f, closed = 0f)
    EntranceState.OVERDUE -> EntranceLook(open = 0.06f, light = 0.5f, window = 0.25f, flame = 0.5f, closed = 0f)
    EntranceState.MOVED_OUT -> EntranceLook(open = 0f, light = 0f, window = 0f, flame = 0f, closed = 1f)
}
// =====================================================================================
//  Lease timeline — start to agreement end, with today, the next rent increase, and a pulse near renewal.
// =====================================================================================

/** 0..1 position of [today] between [start] and [end] (0.85 when there's no end date). */
internal fun leaseProgress(start: java.time.LocalDate, end: java.time.LocalDate?, today: java.time.LocalDate): Float {
    if (end == null || !end.isAfter(start)) return 0.85f
    val total = java.time.temporal.ChronoUnit.DAYS.between(start, end).toFloat()
    return (java.time.temporal.ChronoUnit.DAYS.between(start, today) / total).coerceIn(0f, 1f)
}

/** Renewal is "soon" within 60 days of the agreement ending (or once it has ended). */
internal fun renewalSoon(end: java.time.LocalDate?, today: java.time.LocalDate): Boolean =
    end != null && java.time.temporal.ChronoUnit.DAYS.between(today, end) <= 60

@Composable
fun LeaseArc(
    start: java.time.LocalDate,
    end: java.time.LocalDate?,
    today: java.time.LocalDate,
    increaseOn: java.time.LocalDate?,
    modifier: Modifier = Modifier,
) {
    val motion = rememberSceneMotion()
    val intro = rememberIntro(1_200, motion)
    val pulse = rememberLoop(1_600, motion)
    val progress = leaseProgress(start, end, today)
    val soon = renewalSoon(end, today)
    val increase = if (increaseOn != null && end != null && increaseOn.isAfter(start) && increaseOn.isBefore(end)) leaseProgress(start, end, increaseOn) else null
    val labelPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(190, 255, 255, 255); textAlign = android.graphics.Paint.Align.CENTER }
    }
    val spokenArc = buildString {
        append("Agreement from ${com.tenura.app.domain.Periods.dateLabel(start)}")
        append(if (end != null) " to ${com.tenura.app.domain.Periods.dateLabel(end)}, ${(progress * 100).toInt()} percent through" else ", no end date")
        if (soon) append(", renewal due soon")
    }
    Canvas(modifier.semantics { contentDescription = spokenArc }.testTag("lease_arc")) {
        val u = density
        val x0 = 4 * u
        val x1 = size.width - 6 * u
        val y = size.height - 6 * u
        val bend = 9 * u
        fun at(f: Float) = Offset(x0 + (x1 - x0) * f, y - sin(f * PI.toFloat()) * bend)
        fun arc(to: Float) = Path().apply {
            var f = 0f
            moveTo(at(0f).x, at(0f).y)
            while (f < to) { f = minOf(to, f + 0.02f); lineTo(at(f).x, at(f).y) }
        }
        drawPath(arc(1f), Color.White.copy(alpha = 0.18f), style = Stroke(2 * u, cap = StrokeCap.Round))
        val shown = progress * intro.value
        drawPath(arc(shown), Color(0xFFE9AE62), style = Stroke(2.4f * u, cap = StrokeCap.Round))
        if (end == null) {
            // open-ended: fade the line out to the right
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF0A3A44).copy(alpha = 0.6f)), x1 - 40 * u, x1), Offset(x1 - 40 * u, 0f), Size(40 * u, size.height))
        }
        increase?.let { f ->
            val p = at(f)
            drawLine(Color.White.copy(alpha = 0.6f), Offset(p.x, p.y - 5 * u), Offset(p.x, p.y + 5 * u), 1 * u)
            labelPaint.textSize = 9.5f * u
            drawContext.canvas.nativeCanvas.drawText("↑ rent", p.x, p.y - 8 * u, labelPaint)
        }
        val dot = at(shown)
        if (soon && intro.value > 0.98f) {
            val pr = pulse.value
            drawCircle(Color(0xFFE9AE62).copy(alpha = 0.5f * (1 - pr)), (5 + 10 * pr) * u, dot)
        }
        drawCircle(Color.White, 4.5f * u, dot)
        drawCircle(Color(0xFFE9AE62), 2.8f * u, dot)
    }
}
