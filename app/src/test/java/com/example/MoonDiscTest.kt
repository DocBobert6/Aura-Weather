package com.example

import com.example.ui.sunmoon.FULL_MOON_CRATERS
import com.example.ui.sunmoon.formatPhaseDate
import com.example.ui.sunmoon.terminatorGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.sqrt

/**
 * Terminator geometry for the Almanac moon discs (Build 2, v0.5.2).
 * Pins the true-terminator model against known illuminated
 * fractions, so a flat-disc regression FAILS these tests.
 *
 * Discrimination: the retired drawing was two circles — a white disc
 * plus a dark disc of radius 0.98R offset by 1.8 * f * R. Its shadow
 * boundary is a circle, not a terminator: at first quarter (f = 0.5)
 * its lit boundary on the equator sits at -1.8 * 0.5 + 0.98 = +0.08R,
 * leaving only a sliver lit instead of a half-lit disc, and it has no
 * straight-terminator state at all. [quarterMoonIsHalfLitNotAnOffsetSliver]
 * asserts the true values (equator crossing 0, semi-minor 0) and
 * asserts they differ from the old model's +0.08R, so it fails
 * against the old drawing logic.
 */
class MoonDiscTest {

    private val delta = 1e-9

    @Test
    fun newMoonTerminatorCoincidesWithLimb() {
        val g = terminatorGeometry(0.0, isWaxing = true)
        assertEquals(1.0, g.terminatorSemiMinor, delta)
        assertEquals(-1.0, g.terminatorEquatorX, delta)
        assertTrue(g.isFullyDark)
        assertFalse(g.isFullyLit)
    }

    @Test
    fun fullMoonTerminatorCoincidesWithLimb() {
        val g = terminatorGeometry(1.0, isWaxing = true)
        assertEquals(1.0, g.terminatorSemiMinor, delta)
        assertEquals(1.0, g.terminatorEquatorX, delta)
        assertTrue(g.isFullyLit)
        assertFalse(g.isFullyDark)
    }

    @Test
    fun firstQuarterTerminatorIsADiameter() {
        val g = terminatorGeometry(0.5, isWaxing = true)
        assertEquals(0.0, g.terminatorSemiMinor, delta)
        assertEquals(0.0, g.terminatorEquatorX, delta)
        assertTrue(g.litSideRight)
    }

    @Test
    fun lastQuarterTerminatorIsADiameterMirrored() {
        val g = terminatorGeometry(0.5, isWaxing = false)
        assertEquals(0.0, g.terminatorSemiMinor, delta)
        assertEquals(0.0, g.terminatorEquatorX, delta)
        assertFalse(g.litSideRight)
    }

    @Test
    fun waxingCrescentTerminatorBulgesToDarkSide() {
        val g = terminatorGeometry(0.25, isWaxing = true)
        assertEquals(0.5, g.terminatorSemiMinor, delta)
        assertEquals(-0.5, g.terminatorEquatorX, delta)
        assertTrue(g.litSideRight)
        assertFalse(g.terminatorViaRight)
    }

    @Test
    fun waxingGibbousTerminatorBulgesToLitSide() {
        val g = terminatorGeometry(0.75, isWaxing = true)
        assertEquals(0.5, g.terminatorSemiMinor, delta)
        assertEquals(0.5, g.terminatorEquatorX, delta)
        assertTrue(g.terminatorViaRight)
    }

    @Test
    fun waningGibbousMirrorsWaxing() {
        val g = terminatorGeometry(0.75, isWaxing = false)
        assertEquals(0.5, g.terminatorSemiMinor, delta)
        assertEquals(-0.5, g.terminatorEquatorX, delta)
        assertFalse(g.litSideRight)
        assertFalse(g.terminatorViaRight)
    }

    @Test
    fun waningCrescentMirrorsWaxing() {
        val g = terminatorGeometry(0.25, isWaxing = false)
        assertEquals(0.5, g.terminatorSemiMinor, delta)
        assertEquals(0.5, g.terminatorEquatorX, delta)
        assertFalse(g.litSideRight)
        assertTrue(g.terminatorViaRight)
    }

    @Test
    fun illuminatedFractionIsClamped() {
        assertEquals(0.0, terminatorGeometry(-0.2, true).illuminatedFraction, delta)
        assertEquals(1.0, terminatorGeometry(1.4, true).illuminatedFraction, delta)
    }

    @Test
    fun quarterMoonIsHalfLitNotAnOffsetSliver() {
        val g = terminatorGeometry(0.5, isWaxing = true)
        // True terminator at first quarter: a straight diameter.
        assertEquals(0.0, g.terminatorSemiMinor, delta)
        assertEquals(0.0, g.terminatorEquatorX, delta)
        // The retired two-circle model put its shadow edge at
        // -1.8 * 0.5 + 0.98 = +0.08R on the equator — a sliver, not a
        // half-lit disc. The true terminator must not equal that.
        val oldModelEquatorBoundary = -1.8 * 0.5 + 0.98
        assertNotEquals(oldModelEquatorBoundary, g.terminatorEquatorX, delta)
    }

    @Test
    fun fullMoonCratersLieInsideTheDisc() {
        assertTrue(FULL_MOON_CRATERS.size >= 4)
        for (crater in FULL_MOON_CRATERS) {
            assertTrue(crater.radius > 0.0)
            assertTrue(crater.radius < 0.3)
            val edge = sqrt(crater.x * crater.x + crater.y * crater.y) + crater.radius
            assertTrue("crater $crater escapes the disc", edge <= 1.0)
        }
    }

    @Test
    fun missingPhaseDateRendersAsDashes() {
        assertEquals("--", formatPhaseDate(null))
    }

    @Test
    fun phaseDatesRenderAsMonthAndDay() {
        assertEquals("DEC 17", formatPhaseDate(LocalDate.of(2026, 12, 17)))
        assertEquals("DEC 23", formatPhaseDate(LocalDate.of(2026, 12, 23)))
        assertEquals("DEC 30", formatPhaseDate(LocalDate.of(2026, 12, 30)))
        assertEquals("JAN 7", formatPhaseDate(LocalDate.of(2027, 1, 7)))
    }
}
