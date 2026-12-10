package com.example

import com.example.ui.sunmoon.FULL_MOON_CRATERS
import com.example.ui.sunmoon.FULL_MOON_CRATER_SHADE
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
        assertEquals(1.0, g.terminatorEquatorX, delta)
        assertTrue(g.isFullyDark)
        assertFalse(g.isFullyLit)
    }

    @Test
    fun fullMoonTerminatorCoincidesWithLimb() {
        val g = terminatorGeometry(1.0, isWaxing = true)
        assertEquals(1.0, g.terminatorSemiMinor, delta)
        assertEquals(-1.0, g.terminatorEquatorX, delta)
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
    fun waxingCrescentTerminatorBulgesToLitSide() {
        val g = terminatorGeometry(0.25, isWaxing = true)
        assertEquals(0.5, g.terminatorSemiMinor, delta)
        assertEquals(0.5, g.terminatorEquatorX, delta)
        assertTrue(g.litSideRight)
        assertTrue(g.terminatorViaRight)
    }

    @Test
    fun waxingGibbousTerminatorBulgesToDarkSide() {
        val g = terminatorGeometry(0.75, isWaxing = true)
        assertEquals(0.5, g.terminatorSemiMinor, delta)
        assertEquals(-0.5, g.terminatorEquatorX, delta)
        assertFalse(g.terminatorViaRight)
    }

    @Test
    fun waningGibbousMirrorsWaxing() {
        val g = terminatorGeometry(0.75, isWaxing = false)
        assertEquals(0.5, g.terminatorSemiMinor, delta)
        assertEquals(0.5, g.terminatorEquatorX, delta)
        assertFalse(g.litSideRight)
        assertTrue(g.terminatorViaRight)
    }

    @Test
    fun waningCrescentMirrorsWaxing() {
        val g = terminatorGeometry(0.25, isWaxing = false)
        assertEquals(0.5, g.terminatorSemiMinor, delta)
        assertEquals(-0.5, g.terminatorEquatorX, delta)
        assertFalse(g.litSideRight)
        assertFalse(g.terminatorViaRight)
    }

    /**
     * Regression (0.5.2 device gate): at 1% illuminated the main disc
     * rendered nearly full bright instead of a thin crescent — the
     * terminator was drawn on the wrong side, so the lit region covered
     * almost the whole disc. A waxing crescent at f = 0.01 is a 0.02R
     * sliver on the right: the terminator crosses the equator at
     * +0.98R and passes through the right half.
     */
    @Test
    fun waxingCrescentAtOnePercentIsAThinRightSliver() {
        val g = terminatorGeometry(0.01, isWaxing = true)
        assertEquals(0.98, g.terminatorSemiMinor, delta)
        assertEquals(0.98, g.terminatorEquatorX, delta)
        // Lit region on the equator: from the terminator (+0.98R) to
        // the right limb (+1.0R) — a 0.02R sliver, not a near-full disc.
        assertEquals(0.02, 1.0 - g.terminatorEquatorX, delta)
        assertTrue(g.litSideRight)
        assertTrue(g.terminatorViaRight)
        // The inverted model put the crossing at -0.98R, lighting
        // almost the whole disc. The true terminator must not equal that.
        assertNotEquals(-0.98, g.terminatorEquatorX, delta)
    }

    @Test
    fun waningCrescentAtOnePercentIsAThinLeftSliver() {
        val g = terminatorGeometry(0.01, isWaxing = false)
        assertEquals(0.98, g.terminatorSemiMinor, delta)
        assertEquals(-0.98, g.terminatorEquatorX, delta)
        // Lit region on the equator: from the left limb (-1.0R) to the
        // terminator (-0.98R) — a 0.02R sliver on the left.
        assertEquals(0.02, g.terminatorEquatorX - (-1.0), delta)
        assertFalse(g.litSideRight)
        assertFalse(g.terminatorViaRight)
        assertNotEquals(0.98, g.terminatorEquatorX, delta)
    }

    @Test
    fun terminatorViaRightFollowsCrescentNotGibbous() {
        // Waxing: a crescent's terminator passes through the right
        // half, a gibbous moon's through the left half.
        assertTrue(terminatorGeometry(0.01, isWaxing = true).terminatorViaRight)
        assertFalse(terminatorGeometry(0.99, isWaxing = true).terminatorViaRight)
        // Waning mirrors: a crescent's terminator passes through the
        // left half, a gibbous moon's through the right half.
        assertFalse(terminatorGeometry(0.01, isWaxing = false).terminatorViaRight)
        assertTrue(terminatorGeometry(0.99, isWaxing = false).terminatorViaRight)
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
    fun fullMoonCraterCountIsUnchanged() {
        // The crater rework (0.5.3) changes how craters are drawn,
        // not how many there are or where they sit: no invented maria.
        assertEquals(6, FULL_MOON_CRATERS.size)
    }

    /**
     * Crater rework (0.5.3 device gate): the flat opaque grey dots
     * read as cartoon spots. The new treatment is soft-edged (the
     * bowl fades to transparent at its rim), low-contrast (translucent
     * at its centre, never opaque) and shaded with depth (a smaller,
     * dimmer core, plus a faint rim highlight).
     */
    @Test
    fun fullMoonCraterShadeIsSoftAndLowContrast() {
        val shade = FULL_MOON_CRATER_SHADE
        // Soft edge: the bowl fades to transparent at its rim, and
        // the centre is translucent — never the old flat opaque dot.
        assertEquals(0f, shade.bowlEdgeAlpha, 0f)
        assertTrue(shade.bowlCenterAlpha < 0.5f)
        // Depth: the core is smaller than the bowl and dimmer at its
        // centre.
        assertTrue(shade.coreRadiusFraction < 1.0)
        assertTrue(shade.coreAlpha < shade.bowlCenterAlpha)
        // The rim highlight is faint, not a bright ring.
        assertTrue(shade.rimHighlightAlpha <= 0.4f)
        // The bowl tint is a shade darker than the lit disc edge
        // (0xFFD9DEE8), so it reads as a depression, not a spot — and
        // the core is darker still.
        assertTrue(luminance(shade.bowlArgb) < luminance(0xFFD9DEE8))
        assertTrue(luminance(shade.coreArgb) < luminance(shade.bowlArgb))
    }

    /** Relative luminance of an 0xAARRGGBB colour (sRGB). */
    private fun luminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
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
