package com.example

import com.example.ui.home.Ws4000Shimmer
import com.example.ui.home.Ws4000ShimmerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WS4000 shimmer state machine (Build 1, v0.5.0) — pure Kotlin, so it
 * runs in the kotlinc + JUnit harness.
 *
 * The machine has exactly two states, DIM then BRIGHT, on the
 * emulator's beat: 260 ms dim (2 GIF frames x 130 ms), 650 ms bright
 * (5 frames), repeating every 910 ms.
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
    fun testPeriodIs260Plus650() {
        assertEquals(260L, Ws4000Shimmer.DIM_DURATION_MS)
        assertEquals(650L, Ws4000Shimmer.BRIGHT_DURATION_MS)
        assertEquals(910L, Ws4000Shimmer.PERIOD_MS)
    }

    @Test
    fun testDimThenBrightBeatWithinFirstCycle() {
        assertEquals(Ws4000ShimmerState.DIM, Ws4000Shimmer.stateAt(0L))
        assertEquals(Ws4000ShimmerState.DIM, Ws4000Shimmer.stateAt(259L))
        assertEquals(Ws4000ShimmerState.BRIGHT, Ws4000Shimmer.stateAt(260L))
        assertEquals(Ws4000ShimmerState.BRIGHT, Ws4000Shimmer.stateAt(500L))
        assertEquals(Ws4000ShimmerState.BRIGHT, Ws4000Shimmer.stateAt(909L))
    }

    @Test
    fun testPhaseBoundariesWrapCleanly() {
        // The cycle restarts at 910 ms: 910 is DIM again, 910 + 260 is
        // BRIGHT again, and two full periods land back on DIM.
        assertEquals(Ws4000ShimmerState.DIM, Ws4000Shimmer.stateAt(910L))
        assertEquals(Ws4000ShimmerState.DIM, Ws4000Shimmer.stateAt(1169L))
        assertEquals(Ws4000ShimmerState.BRIGHT, Ws4000Shimmer.stateAt(1170L))
        assertEquals(Ws4000ShimmerState.DIM, Ws4000Shimmer.stateAt(1820L))
        assertEquals(Ws4000ShimmerState.BRIGHT, Ws4000Shimmer.stateAt(2080L))
    }

    @Test
    fun testNegativeElapsedWrapsInsteadOfBreaking() {
        // floor modulo: -1 ms is the last millisecond of a cycle
        // (BRIGHT), -910 ms is a cycle start (DIM).
        assertEquals(Ws4000ShimmerState.BRIGHT, Ws4000Shimmer.stateAt(-1L))
        assertEquals(Ws4000ShimmerState.DIM, Ws4000Shimmer.stateAt(-910L))
        assertEquals(Ws4000ShimmerState.BRIGHT, Ws4000Shimmer.stateAt(-650L))
    }

    @Test
    fun testMillisUntilNextChange() {
        assertEquals(260L, Ws4000Shimmer.millisUntilNextChange(0L))
        assertEquals(160L, Ws4000Shimmer.millisUntilNextChange(100L))
        assertEquals(1L, Ws4000Shimmer.millisUntilNextChange(259L))
        assertEquals(650L, Ws4000Shimmer.millisUntilNextChange(260L))
        assertEquals(410L, Ws4000Shimmer.millisUntilNextChange(500L))
        assertEquals(1L, Ws4000Shimmer.millisUntilNextChange(909L))
        assertEquals(260L, Ws4000Shimmer.millisUntilNextChange(910L))
        // Never 0 anywhere in two full cycles, so a waiter can never
        // spin on a zero delay.
        for (ms in 0L until Ws4000Shimmer.PERIOD_MS * 2) {
            assertTrue("ms=$ms", Ws4000Shimmer.millisUntilNextChange(ms) > 0)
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
