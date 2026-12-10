package com.example.ui.home

import com.example.domain.model.WeatherCondition

/**
 * The WS4000 slow smooth shimmer (v0.5.1) — pure Kotlin, no Compose /
 * Android imports, so it runs in the kotlinc + JUnit harness.
 *
 * 0.5.0 shipped a hard two-state step — 260 ms dim, then 650 ms
 * bright, repeating every 910 ms, with the brightness snapping
 * instantly between 0.55 and 1.0. On device that reads as a flash on
 * and off, about once a second, not a shimmer: an instant 45%
 * brightness jump at ~1.1 Hz is blinking. The rain streaks jumped
 * 0 to 1.5 dp the same way.
 *
 * 0.5.1 keeps the same two-state shape but slows it down and eases
 * it: 800 ms dim, 1600 ms bright, a 2400 ms cycle, and a 600 ms
 * smoothstep fade at each transition instead of a snap. Brightness
 * and rain offset are continuous functions of elapsed time — there
 * is no instantaneous jump anywhere in the cycle. The emulator's
 * condition GIFs are 7 frames at 130 ms; the slowed beat is the
 * device fix, not a GIF match.
 *
 * The state is a pure function of elapsed milliseconds since the
 * animation started, so any icon can derive its own state from its
 * own start time without a shared ticker — and without recomposing
 * anything beyond the icon itself (the PR #9 lesson: a screen-level
 * ticker once recomposed ~300 nodes).
 */
enum class Ws4000ShimmerState {
    DIM,
    BRIGHT
}

object Ws4000Shimmer {

    /** Dim state length (was 260 ms in 0.5.0). */
    const val DIM_DURATION_MS: Long = 800L

    /** Bright state length (was 650 ms in 0.5.0). */
    const val BRIGHT_DURATION_MS: Long = 1600L

    /** One full shimmer cycle: 2400 ms (was 910 ms in 0.5.0). */
    const val PERIOD_MS: Long = DIM_DURATION_MS + BRIGHT_DURATION_MS

    /**
     * Fade length at each transition: the last 600 ms of DIM eases
     * up into BRIGHT, and the last 600 ms of BRIGHT eases down into
     * DIM. The fade is a smoothstep, so the slope is zero at both
     * ends of the fade — no jump in value and no jump in speed.
     */
    const val FADE_DURATION_MS: Long = 600L

    /** Wake step while a fade is running: the driver re-renders the
     * icon every 50 ms during a fade and sleeps through plateaus. */
    const val FADE_STEP_MS: Long = 50L

    /** Draw alpha while dim — a pulse, never invisible. */
    const val DIM_ALPHA: Float = 0.55f

    /** Draw alpha while bright. */
    const val BRIGHT_ALPHA: Float = 1.0f

    /** Vertical rain-streak shift (dp) while bright; 0 while dim, so
     * the streaks glide between positions and the rain reads as
     * falling. Applied as a draw-time translation, never a second
     * copy of the vector. */
    const val RAIN_OFFSET_DP: Float = 1.5f

    /** Smoothstep easing: 0 at t = 0, 1 at t = 1, zero slope at both
     * ends, steepest (1.5) at the midpoint. */
    private fun smoothstep(t: Float): Float = t * t * (3f - 2f * t)

    private fun lerp(from: Float, to: Float, t: Float): Float =
        from + (to - from) * t

    /**
     * The shimmer state at [elapsedMs] milliseconds after the animation
     * started. DIM for the first 800 ms of each 2400 ms cycle, BRIGHT
     * for the remaining 1600 ms. This is the nominal state — the
     * rendered alpha/offset ease across its boundaries (see
     * [alphaAt] / [rainOffsetDpAt]). Negative elapsed values wrap
     * cleanly (floor modulo), so a clock that starts before the icon
     * does can never produce an undefined state.
     */
    fun stateAt(elapsedMs: Long): Ws4000ShimmerState {
        val phase = Math.floorMod(elapsedMs, PERIOD_MS)
        return if (phase < DIM_DURATION_MS) Ws4000ShimmerState.DIM else Ws4000ShimmerState.BRIGHT
    }

    /** Draw alpha for a state: the plateau value at each end of the
     * fade (dim pulses, bright is full). */
    fun alphaFor(state: Ws4000ShimmerState): Float =
        when (state) {
            Ws4000ShimmerState.DIM -> DIM_ALPHA
            Ws4000ShimmerState.BRIGHT -> BRIGHT_ALPHA
        }

    /** Rain-streak vertical offset (dp) for a state: the plateau
     * value at each end of the fade. */
    fun rainOffsetDpFor(state: Ws4000ShimmerState): Float =
        when (state) {
            Ws4000ShimmerState.DIM -> 0f
            Ws4000ShimmerState.BRIGHT -> RAIN_OFFSET_DP
        }

    /**
     * Draw alpha at [elapsedMs] — the continuous shimmer curve.
     * DIM_ALPHA on the dim plateau (phase 0..200), a 600 ms
     * smoothstep rise into BRIGHT_ALPHA (phase 200..800),
     * BRIGHT_ALPHA on the bright plateau (phase 800..1800), and a
     * 600 ms smoothstep fall back to DIM_ALPHA (phase 1800..2400).
     * Continuous everywhere: no instantaneous jump at any point in
     * the cycle, and the slope is zero where the fade meets either
     * plateau.
     */
    fun alphaAt(elapsedMs: Long): Float {
        val phase = Math.floorMod(elapsedMs, PERIOD_MS)
        return when {
            phase < DIM_DURATION_MS - FADE_DURATION_MS -> DIM_ALPHA
            phase < DIM_DURATION_MS -> {
                val t = (phase - (DIM_DURATION_MS - FADE_DURATION_MS)).toFloat() /
                    FADE_DURATION_MS
                lerp(DIM_ALPHA, BRIGHT_ALPHA, smoothstep(t))
            }
            phase < PERIOD_MS - FADE_DURATION_MS -> BRIGHT_ALPHA
            else -> {
                val t = (phase - (PERIOD_MS - FADE_DURATION_MS)).toFloat() /
                    FADE_DURATION_MS
                lerp(BRIGHT_ALPHA, DIM_ALPHA, smoothstep(t))
            }
        }
    }

    /**
     * Rain-streak vertical offset (dp) at [elapsedMs] — the same
     * continuous curve as [alphaAt], eased over the same 600 ms
     * fades: 0 on the dim plateau, gliding to [RAIN_OFFSET_DP] on
     * the bright plateau and back. The streaks glide rather than
     * jumping between positions.
     */
    fun rainOffsetDpAt(elapsedMs: Long): Float {
        val phase = Math.floorMod(elapsedMs, PERIOD_MS)
        return when {
            phase < DIM_DURATION_MS - FADE_DURATION_MS -> 0f
            phase < DIM_DURATION_MS -> {
                val t = (phase - (DIM_DURATION_MS - FADE_DURATION_MS)).toFloat() /
                    FADE_DURATION_MS
                lerp(0f, RAIN_OFFSET_DP, smoothstep(t))
            }
            phase < PERIOD_MS - FADE_DURATION_MS -> RAIN_OFFSET_DP
            else -> {
                val t = (phase - (PERIOD_MS - FADE_DURATION_MS)).toFloat() /
                    FADE_DURATION_MS
                lerp(RAIN_OFFSET_DP, 0f, smoothstep(t))
            }
        }
    }

    /**
     * Milliseconds from [elapsedMs] until the icon's coroutine
     * should wake again, so it re-renders the smooth curve without
     * waking every frame: a long sleep through a steady plateau
     * (up to 1000 ms), then 50 ms steps while a fade is running.
     * Always in 1..1000: never 0, so a waiter can never spin.
     */
    fun millisUntilNextWake(elapsedMs: Long): Long {
        val phase = Math.floorMod(elapsedMs, PERIOD_MS)
        return when {
            phase < DIM_DURATION_MS - FADE_DURATION_MS ->
                DIM_DURATION_MS - FADE_DURATION_MS - phase
            phase < DIM_DURATION_MS ->
                minOf(FADE_STEP_MS, DIM_DURATION_MS - phase)
            phase < PERIOD_MS - FADE_DURATION_MS ->
                PERIOD_MS - FADE_DURATION_MS - phase
            else ->
                minOf(FADE_STEP_MS, PERIOD_MS - phase)
        }
    }

    /**
     * Whether a condition's glyph carries falling rain (the only glyphs
     * the offset applies to). Thunderstorm counts: its bolt flashes on
     * the bright state and its flanking streaks fall with it.
     */
    fun isRainFamily(condition: WeatherCondition): Boolean =
        when (condition) {
            WeatherCondition.Drizzle,
            WeatherCondition.Rain,
            WeatherCondition.HeavyRain,
            WeatherCondition.Thunderstorm -> true
            else -> false
        }
}
