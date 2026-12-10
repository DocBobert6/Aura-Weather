package com.example

import com.example.domain.astro.SolarCalculator
import com.example.domain.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tomorrow's sun times (Build 2, v0.5.2): "tomorrow" is the NEXT
 * LOCAL DATE in the place's zone, derived as
 * `now.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone)`.
 *
 * Why not now + 24h: across the fall-back DST transition now + 24h
 * can still land on today. On 2026-11-01 at 00:30 EDT (04:30Z),
 * now + 24h is 23:30 EST the SAME local date (Nov 1), so a
 * SolarCalculator call with that instant would return today's sun
 * times, not tomorrow's. [fallBackTransitionNowPlus24hStaysToday]
 * pins the trap; [tomorrowSunTimesFallOnNextLocalDate] pins the
 * start-of-day derivation the repository uses at both astro sites.
 *
 * The repository call sites themselves (WeatherRepository, Android /
 * Room file) are covered by CI; this pins the derivation rule and the
 * SolarCalculator behaviour it relies on.
 */
class TomorrowSolarTest {

    private val newYork = ZoneId.of("America/New_York")
    // Dry Ridge, KY (the emulator reference place).
    private val dryRidge = GeoPoint(38.68, -84.60)

    /** The exact derivation the repository uses at both astro sites. */
    private fun tomorrowInstant(now: Instant, zoneId: ZoneId): Instant =
        now.atZone(zoneId).toLocalDate().plusDays(1).atStartOfDay(zoneId).toInstant()

    @Test
    fun tomorrowSunTimesFallOnNextLocalDate() {
        val now = Instant.parse("2026-12-10T17:00:00Z") // 12:00 PM EST Dec 10
        val tomorrow = SolarCalculator.calculate(dryRidge, tomorrowInstant(now, newYork), newYork)
        assertEquals(LocalDate.of(2026, 12, 11), tomorrow.sunrise.atZone(newYork).toLocalDate())
        assertEquals(LocalDate.of(2026, 12, 11), tomorrow.sunset.atZone(newYork).toLocalDate())
    }

    @Test
    fun fallBackTransitionNowPlus24hStaysToday() {
        // 2026-11-01 00:30 EDT: DST ends at 2 AM EDT that night.
        val now = Instant.parse("2026-11-01T04:30:00Z")
        assertEquals(LocalDate.of(2026, 11, 1), now.atZone(newYork).toLocalDate())
        // now + 24h is 23:30 EST — still Nov 1, NOT tomorrow.
        val plus24h = now.plus(Duration.ofHours(24))
        assertEquals(LocalDate.of(2026, 11, 1), plus24h.atZone(newYork).toLocalDate())
        // The start-of-day derivation lands on Nov 2, and the sun
        // times it produces are Nov 2's.
        val tomorrow = SolarCalculator.calculate(dryRidge, tomorrowInstant(now, newYork), newYork)
        assertEquals(LocalDate.of(2026, 11, 2), tomorrow.sunrise.atZone(newYork).toLocalDate())
        assertEquals(LocalDate.of(2026, 11, 2), tomorrow.sunset.atZone(newYork).toLocalDate())
    }
}
