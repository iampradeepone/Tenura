package com.tenura.app.domain

import kotlin.math.PI
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Timing for the welcome slides' little stories, kept free of drawing so it can be unit-tested.
 * Each slide has one 0..1 clock ([STORY_MS] long); every moment of its story is a [stage] of that clock.
 */
object WelcomeStory {
    /** One slide's story, from first stroke to resting picture. */
    const val STORY_MS = 2_000
    /** The title rising word by word. */
    const val TEXT_MS = 700
    /** Get started: the burst of light before Home opens. */
    const val BURST_MS = 650

    /** Local 0..1 progress of a moment that runs from [from] to [to] of the clock [p]. */
    fun stage(p: Float, from: Float, to: Float): Float = ((p - from) / (to - from)).coerceIn(0f, 1f)

    fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t) * (1f - t)

    /** Ends at 1 after overshooting a little: things that "pop" in. */
    fun easeOutBack(t: Float): Float {
        val c1 = 1.70158f
        val c3 = c1 + 1f
        val x = t - 1f
        return 1f + c3 * x * x * x + c1 * x * x
    }

    /** Word [index] of [count] in a title: they start one after another and each takes 45% of [p]. */
    fun word(p: Float, index: Int, count: Int): Float {
        val start = if (count <= 1) 0f else index * 0.55f / (count - 1)
        return stage(p, start, start + 0.45f)
    }

    /** An amount counting up to [target], in whole [step]s, landing exactly on [target]. */
    fun countUp(target: Long, t: Float, step: Long = 1): Long {
        if (t >= 1f) return target
        val v = (target * easeOut(t.coerceIn(0f, 1f)) / step).roundToLong() * step
        return v.coerceIn(0, target)
    }

    /** [times] soft pulses across [q] 0..1: each goes 0 → 1 → 0. Still (0) outside that range. */
    fun pulse(q: Float, times: Int = 2): Float {
        if (q <= 0f || q >= 1f) return 0f
        val f = (q * times) % 1f
        return sin(PI.toFloat() * f)
    }
}
