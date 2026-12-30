package com.tenura.app.ui.dashboard

import kotlinx.coroutines.delay
import androidx.compose.runtime.produceState
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * The timing of the sky, kept free of drawing so it can be unit-tested.
 *
 * The sky follows the real clock: phase 0 = sunrise (06:00), [SUNSET] = sunset (18:00), then night until 1 = sunrise
 * again — so the morning sky shows in the morning and stars at night. Only gentle ambient motion loops, once every
 * [CYCLE_MS] (drifting clouds, passing birds by day, twinkling stars and a rare shooting star by night); every repeating
 * motion completes a whole number of cycles per loop, so the loop is seamless.
 */
object SkyClock {
    const val CYCLE_MS = 48_000
    const val SUNSET = 0.55f

    /** Starts the loop at the real time of day: open the app at night and it begins at night. 06:00 = sunrise, 18:00 = sunset. */
    fun phaseFromClock(time: LocalTime): Float {
        val hours = time.hour + time.minute / 60f
        return if (hours in 6f..18f) (hours - 6f) / 12f * SUNSET
        else SUNSET + ((hours - 18f + 24f) % 24f) / 12f * (1f - SUNSET)
    }

    /** −1..1: height of the sun above the horizon. */
    fun sunElevation(phase: Float): Float =
        if (phase <= SUNSET) sin(PI.toFloat() * phase / SUNSET) else -sin(PI.toFloat() * (phase - SUNSET) / (1f - SUNSET))

    /** 0 (bright day) .. 1 (deep night), with soft twilight. */
    fun nightness(phase: Float): Float = 1f - smooth(-0.18f, 0.22f, sunElevation(phase))

    /** 0..1: strength of the warm dawn/dusk glow (sun near the horizon). */
    fun golden(phase: Float): Float = (1f - abs(sunElevation(phase)) / 0.35f).coerceIn(0f, 1f)

    internal fun smooth(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Sky colours (top, horizon) through the day. Deep teal at night keeps the brand feel and white text readable. */
    private val keys = listOf(
        Triple(0.00f, Color(0xFF24506A), Color(0xFFE9A36A)),   // sunrise
        Triple(0.06f, Color(0xFF2A6676), Color(0xFFF1C08C)),
        Triple(0.15f, Color(0xFF115F6D), Color(0xFF6CB0B0)),   // morning
        Triple(0.30f, Color(0xFF0E5866), Color(0xFF5DA7AB)),   // midday
        Triple(0.45f, Color(0xFF145A69), Color(0xFF8DB8A6)),   // afternoon
        Triple(0.53f, Color(0xFF2E4566), Color(0xFFEC8A57)),   // sunset
        Triple(0.60f, Color(0xFF1A2D48), Color(0xFF6E4A5C)),   // dusk
        Triple(0.68f, Color(0xFF061C26), Color(0xFF0D3440)),   // night
        Triple(0.92f, Color(0xFF061C26), Color(0xFF0D3440)),
        Triple(0.97f, Color(0xFF14324A), Color(0xFF5C4B5E)),   // first light
        Triple(1.00f, Color(0xFF24506A), Color(0xFFE9A36A)),
    )

    fun sky(phase: Float): Pair<Color, Color> {
        val p = ((phase % 1f) + 1f) % 1f
        val i = keys.indexOfLast { it.first <= p }.coerceIn(0, keys.size - 2)
        val (p0, t0, b0) = keys[i]
        val (p1, t1, b1) = keys[i + 1]
        val f = ((p - p0) / (p1 - p0)).coerceIn(0f, 1f)
        return lerp(t0, t1, f) to lerp(b0, b1, f)
    }
}

@Composable
internal fun rememberSkylinePhase(): Float = produceState(SkyClock.phaseFromClock(LocalTime.now())) {
    while (true) {
        delay(30_000)
        value = SkyClock.phaseFromClock(LocalTime.now())
    }
}.value

