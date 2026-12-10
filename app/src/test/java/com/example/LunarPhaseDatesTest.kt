package com.example

import com.example.domain.astro.LunarCalculator
import com.example.domain.astro.PhaseDates
import com.example.domain.model.LunarTimes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Next principal-phase dates (Build 2, Almanac moons).
 *
 * Reference: USNO Dates of Primary Phases of the Moon (Universal Time).
 * December 2026: New Dec 9 00:52, First Quarter Dec 17 05:42,
 * Full Dec 24 01:28, Last Quarter Dec 30 18:59, next New Jan 7 20:24.
 * In America/New_York (EST, UTC-5) those instants fall on Dec 17 /
 * Dec 23 / Dec 30 / Jan 7. Note First Quarter is Dec 17 00:42 EST,
 * NOT Dec 16: Dec 16 is the Pacific date (9:42 PM PST Dec 16), and
 * 11:42 PM Dec 16 is Central. November 2026 (UT): New Nov 9 07:02,
 * First Nov 17 11:48, Full Nov 24 14:53, Last Dec 1 06:08.
 *
 * The mean synodic model behind LunarCalculator.calculate() cannot
 * pin these dates: from 2026-12-10 it puts the full moon on Dec 24
 * and the last quarter on Dec 31. nextPhaseDates() solves the phase
 * instants with the full Meeus ch. 49 series instead (see
 * LunarCalculator); the prototype of that series reproduces Meeus's
 * worked examples 49.a/49.b to the second and all eight USNO
 * November/December 2026 instants to within a minute.
 */
class LunarPhaseDatesTest {

    private val newYork = ZoneId.of("America/New_York")

    @Test
    fun testDecember2026Pin() {
        val dates = LunarCalculator.nextPhaseDates(
            Instant.parse("2026-12-10T17:00:00Z"), newYork
        )
        assertEquals(LocalDate.of(2026, 12, 17), dates.firstQuarter)
        assertEquals(LocalDate.of(2026, 12, 23), dates.fullMoon)
        assertEquals(LocalDate.of(2026, 12, 30), dates.lastQuarter)
        assertEquals(LocalDate.of(2027, 1, 7), dates.newMoon)
    }

    @Test
    fun testNovember2026Pin() {
        val dates = LunarCalculator.nextPhaseDates(
            Instant.parse("2026-11-05T17:00:00Z"), newYork
        )
        assertEquals(LocalDate.of(2026, 11, 9), dates.newMoon)
        assertEquals(LocalDate.of(2026, 11, 17), dates.firstQuarter)
        assertEquals(LocalDate.of(2026, 11, 24), dates.fullMoon)
        assertEquals(LocalDate.of(2026, 12, 1), dates.lastQuarter)
    }

    @Test
    fun testMeeusWorkedExamples() {
        // Example 49.a: new moon 1977-02-18 03:37 TT.
        val newMoon1977 = LunarCalculator.nextPhaseDates(
            Instant.parse("1977-02-17T00:00:00Z"), ZoneId.of("UTC")
        )
        assertEquals(LocalDate.of(1977, 2, 18), newMoon1977.newMoon)
        // Example 49.b: last quarter 2044-01-21 23:48 TT.
        val lastQuarter2044 = LunarCalculator.nextPhaseDates(
            Instant.parse("2044-01-20T00:00:00Z"), ZoneId.of("UTC")
        )
        assertEquals(LocalDate.of(2044, 1, 21), lastQuarter2044.lastQuarter)
    }

    @Test
    fun testPhaseDatesFollowZone() {
        // First Quarter Dec 17 05:42 UT is Dec 16 21:42 PST: the same
        // instant is a different calendar date in another zone, which
        // is why the zone must be the place's zone, not UTC.
        val dates = LunarCalculator.nextPhaseDates(
            Instant.parse("2026-12-10T17:00:00Z"), ZoneId.of("America/Los_Angeles")
        )
        assertEquals(LocalDate.of(2026, 12, 16), dates.firstQuarter)
        assertEquals(LocalDate.of(2026, 12, 23), dates.fullMoon)
    }

    @Test
    fun testNullDatesAreRepresentableAndDistinct() {
        // The "--" fallback: a LunarTimes with no phase dates (the
        // pre-Build-2 shape) is representable and distinct from one
        // carrying computed dates.
        val empty = LunarTimes(
            phaseName = "Waxing Crescent",
            illuminatedFraction = 0.25,
            phaseAgeDays = 4.0,
            nextNewMoonDays = 25,
            nextFullMoonDays = 11,
            isWaxing = true
        )
        assertNull(empty.nextFirstQuarterDate)
        assertNull(empty.nextFullMoonDate)
        assertNull(empty.nextLastQuarterDate)
        assertNull(empty.nextNewMoonDate)
        val filled = empty.copy(
            nextFirstQuarterDate = LocalDate.of(2026, 12, 17),
            nextFullMoonDate = LocalDate.of(2026, 12, 23),
            nextLastQuarterDate = LocalDate.of(2026, 12, 30),
            nextNewMoonDate = LocalDate.of(2027, 1, 7)
        )
        assertNotEquals(empty, filled)
        assertEquals(LocalDate.of(2026, 12, 17), filled.nextFirstQuarterDate)
        // PhaseDates itself is nullable per field, never invented.
        val allNull = PhaseDates(null, null, null, null)
        assertNull(allNull.firstQuarter)
        assertNull(allNull.newMoon)
    }
}
