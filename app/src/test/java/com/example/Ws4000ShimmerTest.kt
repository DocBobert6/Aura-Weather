package com.example

import com.example.ui.home.Ws4000Shimmer
import com.example.ui.home.Ws4000ShimmerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * WS4000 shimmer state machine (v0.5.1) — pure Kotlin, so it runs
 * in the kotlinc + JUnit harness.
 *
 * 0.5.0 shipped a hard two-state step — 260 ms dim, 650 ms bright,
 * repeating every 910 ms, snapping instantly between alpha 0.55 and
 * 1.0. On device that read as flashing, not shimmering. 0.5.1 slows
 * the beat (800 ms dim, 1600 ms bright, 2400 ms cycle) and eases
 * each transition over 600 ms with a smoothstep fade, so brightness
 * and rain offset are continuous functions of elapsed time.
 *
 * The smoothness tests below are the fix: they sample the curve
 * every 50 ms (and every 1 ms) across a full cycle and assert the
 * largest single-step change is small — nowhere near the 0.45 jump
 * the old step function made. A test that only checks the new
 * constants would not prove the fix.
 */
class Ws4000ShimmerTest {

    @Test
    fun testExactlyTwoStatesAcrossFullPeriods() {
        // Every millisecond of two full cycles resolves to one of the
        // two states — and both states actually occur.
        val seen = mutableSetOf<Ws4000ShimmerState>()
        for (ms in 0L until Ws4000Shimmer.PERIOD_MS * 2) {
            seen.add(Ws4000Shimmer.stateAt(ms))
        }
        assertEquals(setOf(Ws4000ShimmerState.DIM, Ws4000ShimmerState.BRIGHT), seen)
    }

    @Test
    fun testPeriodIs800Plus1600() {
        assertEquals(800L, Ws4000Shimmer.DIM_DURATION_MS)
        assertEquals(1600L, Ws4000Shimmer.BRIGHT_DURATION_MS)
        assertEquals(2400L, Ws4000Shimmer.PERIOD_MS)
        assertEquals(600L, Ws4000Shimmer.FADE_DURATION_MS)
        assertEquals(50L, Ws4000Shimmer.FADE_STEP_MS)
    }

    @Test
    fun testDimThenBrightBeatWithinFirstCycle() {
        assertEquals(Ws4000ShimmerState.DIM, Ws4000Shimmer.stateAt(0L))
        assertEquals(Ws4000ShimmerState.DIM, Ws4000Shimmer.stateAt(799L))
        assertEquals(Ws4000ShimmerState.BRIGHT, Ws4000Shimmer.stateAt(800L))
        assertEquals(Ws4000ShimmerState.BRIGHT, Ws4000Shimmer.stateAt(1800L))
        assertEquals(Ws4000ShimmerState.BRIGHT, Ws4000Shimmer.stateAt(2399L))
    }

    @Test
    fun testPhaseBoundariesWrapCleanly() {
        // The cycle restarts at 2400 ms: 2400 is DIM again, 2400 + 800
        // is BRIGHT again, and two full periods land back on DIM.
        assertEquals(Ws4000ShimmerState.DIM, Ws4000Shimmer.stateAt(2400L))
        assertEquals(Ws4000ShimmerState.DIM, Ws4000Shimmer.stateAt(3199L))
        assertEquals(Ws4000ShimmerState.BRIGHT, Ws4000Shimmer.stateAt(3200L))
        assertEquals(Ws4000ShimmerState.DIM, Ws4000Shimmer.stateAt(4800L))
        assertEquals(Ws4000ShimmerState.BRIGHT, Ws4000Shimmer.stateAt(5600L))
    }

    @Test
    fun testNegativeElapsedWrapsInsteadOfBreaking() {
        // floor modulo: -1 ms is the last millisecond of a cycle
        // (BRIGHT), -2400 ms is a cycle start (DIM).
        assertEquals(Ws4000ShimmerState.BRIGHT, Ws4000Shimmer.stateAt(-1L))
        assertEquals(Ws4000ShimmerState.DIM, Ws4000Shimmer.stateAt(-2400L))
        assertEquals(Ws4000ShimmerState.BRIGHT, Ws4000Shimmer.stateAt(-1600L))
    }

    @Test
    fun testAlphaCurveEndpointsAndMidpoints() {
        // Plateaus: dim alpha at the cycle start and at the end of
        // the dim plateau, bright alpha through the bright plateau.
        assertEquals(0.55f, Ws4000Shimmer.alphaAt(0L), 0.001f)
        assertEquals(0.55f, Ws4000Shimmer.alphaAt(199L), 0.001f)
        assertEquals(1.0f, Ws4000Shimmer.alphaAt(800L), 0.001f)
        assertEquals(1.0f, Ws4000Shimmer.alphaAt(1799L), 0.001f)
        assertEquals(0.55f, Ws4000Shimmer.alphaAt(2400L), 0.001f)
        // Smoothstep midpoint of each fade is exactly halfway:
        // fade-up midpoint (phase 500) and fade-down midpoint
        // (phase 2100) are both 0.55 + 0.45 / 2 = 0.775.
        assertEquals(0.775f, Ws4000Shimmer.alphaAt(500L), 0.001f)
        assertEquals(0.775f, Ws4000Shimmer.alphaAt(2100L), 0.001f)
    }

    @Test
    fun testAlphaCurveIsSmoothAcrossFullCycle() {
        // THE fix: sample alpha every 50 ms across a full cycle
        // (including the wrap back to the cycle start) and assert
        // the largest single-step change is small. The 0.5.0 step
        // function jumped 0.55 -> 1.0 in one sample (a 0.45 step);
        // the eased curve's steepest 50 ms step is ~0.056 (the
        // smoothstep's max slope 1.5 x 50/600 of the 0.45 range),
        // so 0.10 leaves ample margin while staying nowhere near
        // a snap.
        var maxStep = 0f
        var prev = Ws4000Shimmer.alphaAt(0L)
        var ms = 50L
        while (ms <= Ws4000Shimmer.PERIOD_MS) {
            val cur = Ws4000Shimmer.alphaAt(ms)
            maxStep = maxOf(maxStep, abs(cur - prev))
            prev = cur
            ms += 50L
        }
        assertTrue("largest 50 ms alpha step $maxStep is not smooth", maxStep < 0.10f)
    }

    @Test
    fun testAlphaCurveIsSmoothAtMillisecondResolution() {
        // Even finer: at 1 ms sampling the steepest step is
        // ~0.0011 (0.45 x 1.5 / 600), so 0.01 has ~9x margin and
        // still rules out any snap anywhere in the cycle.
        var maxStep = 0f
        var prev = Ws4000Shimmer.alphaAt(0L)
        for (ms in 1L until Ws4000Shimmer.PERIOD_MS) {
            val cur = Ws4000Shimmer.alphaAt(ms)
            maxStep = maxOf(maxStep, abs(cur - prev))
            prev = cur
        }
        assertTrue("largest 1 ms alpha step $maxStep is not smooth", maxStep < 0.01f)
    }

    @Test
    fun testAlphaCurveStaysWithinPulseRange() {
        for (ms in 0L until Ws4000Shimmer.PERIOD_MS) {
            val alpha = Ws4000Shimmer.alphaAt(ms)
            assertTrue("ms=$ms alpha=$alpha", alpha >= 0.55f && alpha <= 1.0f)
        }
    }

    @Test
    fun testRainOffsetCurveEndpointsAndMidpoints() {
        assertEquals(0f, Ws4000Shimmer.rainOffsetDpAt(0L), 0.001f)
        assertEquals(0f, Ws4000Shimmer.rainOffsetDpAt(199L), 0.001f)
        assertEquals(1.5f, Ws4000Shimmer.rainOffsetDpAt(800L), 0.001f)
        assertEquals(1.5f, Ws4000Shimmer.rainOffsetDpAt(1799L), 0.001f)
        assertEquals(0f, Ws4000Shimmer.rainOffsetDpAt(2400L), 0.001f)
        // Fade midpoints are exactly halfway: 0.75 dp.
        assertEquals(0.75f, Ws4000Shimmer.rainOffsetDpAt(500L), 0.001f)
        assertEquals(0.75f, Ws4000Shimmer.rainOffsetDpAt(2100L), 0.001f)
    }

    @Test
    fun testRainOffsetCurveIsSmoothAcrossFullCycle() {
        // Same smoothness property for the rain streaks: the 0.5.0
        // step jumped 0 -> 1.5 dp in one sample; the eased curve's
        // steepest 50 ms step is ~0.19 dp (1.5 x 1.5 x 50/600), so
        // 0.30 leaves margin while ruling out a jump.
        var maxStep = 0f
        var prev = Ws4000Shimmer.rainOffsetDpAt(0L)
        var ms = 50L
        while (ms <= Ws4000Shimmer.PERIOD_MS) {
            val cur = Ws4000Shimmer.rainOffsetDpAt(ms)
            maxStep = maxOf(maxStep, abs(cur - prev))
            prev = cur
            ms += 50L
        }
        assertTrue("largest 50 ms rain step $maxStep dp is not smooth", maxStep < 0.30f)
    }

    @Test
    fun testRainOffsetCurveIsSmoothAtMillisecondResolution() {
        // Steepest 1 ms step is ~0.0038 dp (1.5 x 1.5 / 600).
        var maxStep = 0f
        var prev = Ws4000Shimmer.rainOffsetDpAt(0L)
        for (ms in 1L until Ws4000Shimmer.PERIOD_MS) {
            val cur = Ws4000Shimmer.rainOffsetDpAt(ms)
            maxStep = maxOf(maxStep, abs(cur - prev))
            prev = cur
        }
        assertTrue("largest 1 ms rain step $maxStep dp is not smooth", maxStep < 0.02f)
    }

    @Test
    fun testRainOffsetCurveStaysWithinRange() {
        for (ms in 0L until Ws4000Shimmer.PERIOD_MS) {
            val offset = Ws4000Shimmer.rainOffsetDpAt(ms)
            assertTrue("ms=$ms offset=$offset", offset >= 0f && offset <= 1.5f)
        }
    }

    @Test
    fun testMillisUntilNextWake() {
        // Long sleeps through the plateaus, 50 ms steps in the fades.
        assertEquals(200L, Ws4000Shimmer.millisUntilNextWake(0L))
        assertEquals(100L, Ws4000Shimmer.millisUntilNextWake(100L))
        assertEquals(1L, Ws4000Shimmer.millisUntilNextWake(199L))
        assertEquals(50L, Ws4000Shimmer.millisUntilNextWake(200L))
        assertEquals(50L, Ws4000Shimmer.millisUntilNextWake(750L))
        assertEquals(1L, Ws4000Shimmer.millisUntilNextWake(799L))
        assertEquals(1000L, Ws4000Shimmer.millisUntilNextWake(800L))
        assertEquals(800L, Ws4000Shimmer.millisUntilNextWake(1000L))
        assertEquals(1L, Ws4000Shimmer.millisUntilNextWake(1799L))
        assertEquals(50L, Ws4000Shimmer.millisUntilNextWake(1800L))
        assertEquals(50L, Ws4000Shimmer.millisUntilNextWake(2350L))
        assertEquals(1L, Ws4000Shimmer.millisUntilNextWake(2399L))
        assertEquals(200L, Ws4000Shimmer.millisUntilNextWake(2400L))
        // Never 0 anywhere in two full cycles, so a waiter can never
        // spin on a zero delay — and never more than 1000 ms, so a
        // plateau sleep never overshoots the next fade.
        for (ms in 0L until Ws4000Shimmer.PERIOD_MS * 2) {
            val wake = Ws4000Shimmer.millisUntilNextWake(ms)
            assertTrue("ms=$ms wake=$wake", wake in 1L..1000L)
        }
    }

    @Test
    fun testAlphaDimIsAPulseNotInvisible() {
        assertEquals(0.55f, Ws4000Shimmer.alphaFor(Ws4000ShimmerState.DIM), 0.001f)
        assertEquals(1.0f, Ws4000Shimmer.alphaFor(Ws4000ShimmerState.BRIGHT), 0.001f)
        assertTrue(
            Ws4000Shimmer.alphaFor(Ws4000ShimmerState.DIM) <
                Ws4000Shimmer.alphaFor(Ws4000ShimmerState.BRIGHT)
        )
    }

    @Test
    fun testRainOffsetAlternatesBetweenStates() {
        assertEquals(0f, Ws4000Shimmer.rainOffsetDpFor(Ws4000ShimmerState.DIM), 0.001f)
        assertEquals(1.5f, Ws4000Shimmer.rainOffsetDpFor(Ws4000ShimmerState.BRIGHT), 0.001f)
    }

    @Test
    fun testRainFamilyIsOnlyTheRainAndStormConditions() {
        val rainFamily = listOf(
            com.example.domain.model.WeatherCondition.Drizzle,
            com.example.domain.model.WeatherCondition.Rain,
            com.example.domain.model.WeatherCondition.HeavyRain,
            com.example.domain.model.WeatherCondition.Thunderstorm
        )
        for (condition in com.example.domain.model.WeatherCondition.entries) {
            assertEquals(
                "$condition",
                condition in rainFamily,
                Ws4000Shimmer.isRainFamily(condition)
            )
        }
    }
}
