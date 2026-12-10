package com.example.ui.home

import com.example.domain.model.WeatherCondition

/**
 * The WS4000 two-state shimmer (Build 1, v0.5.0) — pure Kotlin, no
 * Compose / Android imports, so it runs in the kotlinc + JUnit harness.
 *
 * The emulator's condition GIFs are 7 frames at 130 ms with only two
 * distinct states: a ~1 Hz shimmer — 260 ms dim, then 650 ms bright,
 * repeating (910 ms period). The sun brightens/dims on that beat, the
 * rain streaks alternate position so the rain reads as falling, and
 * the thunderstorm bolt flashes on the bright state.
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

    /** Dim state length: 2 GIF frames x 130 ms. */
    const val DIM_DURATION_MS: Long = 260L

    /** Bright state length: 5 GIF frames x 130 ms. */
    const val BRIGHT_DURATION_MS: Long = 650L

    /** One full shimmer cycle: 7 frames x 130 ms. */
    const val PERIOD_MS: Long = DIM_DURATION_MS + BRIGHT_DURATION_MS

    /** Draw alpha while dim — a pulse, never invisible. */
    const val DIM_ALPHA: Float = 0.55f

    /** Draw alpha while bright. */
    const val BRIGHT_ALPHA: Float = 1.0f

    /** Vertical rain-streak shift (dp) while bright; 0 while dim, so the
     * streaks alternate position between states and the rain reads as
     * falling. Applied as a draw-time translation, never a second copy
     * of the vector. */
    const val RAIN_OFFSET_DP: Float = 1.5f

    /**
     * The shimmer state at [elapsedMs] milliseconds after the animation
     * started. DIM for the first 260 ms of each 910 ms cycle, BRIGHT
     * for the remaining 650 ms. Negative elapsed values wrap cleanly
     * (floor modulo), so a clock that starts before the icon does can
     * never produce an undefined state.
     */
    fun stateAt(elapsedMs: Long): Ws4000ShimmerState {
        val phase = Math.floorMod(elapsedMs, PERIOD_MS)
        return if (phase < DIM_DURATION_MS) Ws4000ShimmerState.DIM else Ws4000ShimmerState.BRIGHT
    }

    /** Draw alpha for a state: dim pulses, bright is full. */
    fun alphaFor(state: Ws4000ShimmerState): Float =
        when (state) {
            Ws4000ShimmerState.DIM -> DIM_ALPHA
            Ws4000ShimmerState.BRIGHT -> BRIGHT_ALPHA
        }

    /** Rain-streak vertical offset (dp) for a state. */
    fun rainOffsetDpFor(state: Ws4000ShimmerState): Float =
        when (state) {
            Ws4000ShimmerState.DIM -> 0f
            Ws4000ShimmerState.BRIGHT -> RAIN_OFFSET_DP
        }

    /**
     * Milliseconds from [elapsedMs] until the next state change, so an
     * icon's coroutine can sleep exactly until the beat instead of
     * waking every frame. Always in 1..650: never 0, so a waiter can
     * never spin.
     */
    fun millisUntilNextChange(elapsedMs: Long): Long {
        val phase = Math.floorMod(elapsedMs, PERIOD_MS)
        return if (phase < DIM_DURATION_MS) DIM_DURATION_MS - phase else PERIOD_MS - phase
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
