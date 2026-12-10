package com.example.domain.astro

import com.example.domain.model.LunarTimes
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.tan

/**
 * Next occurrence of each principal phase, as a [LocalDate] in the
 * caller's zone. A null means the computation could not determine
 * that date — never an invented one.
 */
data class PhaseDates(
    val firstQuarter: LocalDate?,
    val fullMoon: LocalDate?,
    val lastQuarter: LocalDate?,
    val newMoon: LocalDate?
)

/**
 * Pure Kotlin astronomical algorithm for lunar phase and illumination.
 */
object LunarCalculator {

    // Known reference new moon: January 11, 2024 at 11:57 UTC (Epoch ms: 1704974220000)
    private const val REFERENCE_NEW_MOON_EPOCH_MS = 1704974220000L
    private const val SYNODIC_MONTH_MS = 29.53058867 * 86400000.0

    fun calculate(instant: Instant = Instant.now()): LunarTimes {
        val deltaMs = instant.toEpochMilli() - REFERENCE_NEW_MOON_EPOCH_MS
        val cycles = deltaMs / SYNODIC_MONTH_MS
        val currentCycleFraction = cycles - cycles.toInt()
        val normalizedFraction = if (currentCycleFraction < 0) currentCycleFraction + 1.0 else currentCycleFraction

        val ageDays = normalizedFraction * 29.53058867
        val phaseAngleRad = normalizedFraction * 2.0 * Math.PI

        // Illuminated fraction of the disk: (1 - cos(phaseAngle)) / 2
        val illuminatedFraction = (1.0 - cos(phaseAngleRad)) / 2.0
        val isWaxing = normalizedFraction < 0.5

        val phaseName = when {
            ageDays < 1.0 || ageDays >= 28.5 -> "New Moon"
            ageDays < 6.5 -> "Waxing Crescent"
            ageDays < 8.5 -> "First Quarter"
            ageDays < 13.5 -> "Waxing Gibbous"
            ageDays < 15.5 -> "Full Moon"
            ageDays < 21.5 -> "Waning Gibbous"
            ageDays < 23.5 -> "Last Quarter"
            else -> "Waning Crescent"
        }

        // Days to next new moon and full moon
        val nextNewDays = ((1.0 - normalizedFraction) * 29.53058867).roundToInt().coerceAtLeast(0)
        val fullMoonFraction = 0.5
        val diffToFull = if (normalizedFraction <= fullMoonFraction) {
            fullMoonFraction - normalizedFraction
        } else {
            1.0 + fullMoonFraction - normalizedFraction
        }
        val nextFullDays = (diffToFull * 29.53058867).roundToInt().coerceAtLeast(0)

        return LunarTimes(
            phaseName = phaseName,
            illuminatedFraction = (illuminatedFraction * 100.0).roundToInt() / 100.0,
            phaseAgeDays = (ageDays * 10.0).roundToInt() / 10.0,
            nextNewMoonDays = nextNewDays,
            nextFullMoonDays = nextFullDays,
            isWaxing = isWaxing
        )
    }

    // --- Next principal-phase dates (Meeus, Astronomical Algorithms ch. 49) ---

    /**
     * Next occurrence of each of the four principal phases as a
     * [LocalDate] in [zoneId].
     *
     * The mean synodic model behind [calculate] (fixed 29.53058867-day
     * cycles from a reference new moon) can be ~15 h from the true
     * phase instant, which flips the displayed date near midnight: from
     * 2026-12-10 it puts the full moon on Dec 24 and the last quarter
     * on Dec 31, while USNO has Dec 23 and Dec 30. So the phase
     * instants here are solved with the full Meeus ch. 49 series: the
     * mean phase expression plus the 25 periodic corrections, the
     * quarter (W) term and the 14 additional planetary terms.
     * Validated against Meeus's own worked examples 49.a/49.b to the
     * second, and against the USNO 2026 phase table to within a minute
     * on all eight November/December 2026 instants (see
     * LunarPhaseDatesTest).
     *
     * JDE is Terrestrial Time; Delta-T (Meeus ch. 10 polynomial,
     * 2005-2050, clamped at the ends) converts it to UT. The residual
     * Delta-T error is seconds, far below a date boundary except
     * within seconds of local midnight.
     *
     * A date the computation cannot determine is null, never invented.
     */
    fun nextPhaseDates(instant: Instant, zoneId: ZoneId): PhaseDates {
        return PhaseDates(
            firstQuarter = nextPhaseDate(instant, zoneId, 1),
            fullMoon = nextPhaseDate(instant, zoneId, 2),
            lastQuarter = nextPhaseDate(instant, zoneId, 3),
            newMoon = nextPhaseDate(instant, zoneId, 0)
        )
    }

    private fun nextPhaseDate(instant: Instant, zoneId: ZoneId, phase: Int): LocalDate? {
        val phaseInstant = nextPhaseInstant(instant, phase) ?: return null
        return phaseInstant.atZone(zoneId).toLocalDate()
    }

    /** Next instant of a principal phase (0 new, 1 first, 2 full, 3 last), or null. */
    private fun nextPhaseInstant(instant: Instant, phase: Int): Instant? {
        val jdUtc = instant.toEpochMilli() / 86400000.0 + 2440587.5
        val deltaTSec = deltaTSeconds(instant.atZone(ZoneId.of("UTC")).year)
        val jdTt = jdUtc + deltaTSec / 86400.0
        val frac = phase * 0.25
        var k = floor((jdTt - 2451550.09766) / 29.530588861 - frac) + frac
        var jde = phaseJde(k, phase)
        var guard = 0
        while (jde <= jdTt && guard < 3) {
            k += 1.0
            jde = phaseJde(k, phase)
            guard++
        }
        if (!jde.isFinite() || jde <= jdTt) return null
        val epochMs = ((jde - 2440587.5) * 86400000.0 - deltaTSec * 1000.0).roundToLong()
        return Instant.ofEpochMilli(epochMs)
    }

    /**
     * Delta-T (TT minus UT) in seconds. Meeus ch. 10 polynomial, valid
     * 2005-2050; clamped at the ends.
     */
    private fun deltaTSeconds(year: Int): Double {
        val y = (year - 2000).coerceIn(5, 50).toDouble()
        return 62.92 + 0.32217 * y + 0.005589 * y * y
    }

    /** Julian Ephemeris Day of the given principal phase for lunation [k]. */
    private fun phaseJde(k: Double, phase: Int): Double {
        val t = k / 1236.85
        val t2 = t * t
        val e = 1.0 - 0.002516 * t - 0.0000074 * t2
        val m = (2.5534 + 29.10535670 * k - 0.0000014 * t2 - 0.00000011 * t2 * t).mod(360.0)
        val mPrime = (201.5643 + 385.81693528 * k + 0.0107582 * t2 + 0.00001238 * t2 * t - 0.000000058 * t2 * t2).mod(360.0)
        val f = (160.7108 + 390.67050284 * k - 0.0016118 * t2 - 0.00000227 * t2 * t + 0.000000011 * t2 * t2).mod(360.0)
        val omega = (124.7746 - 1.56375588 * k + 0.0020672 * t2 + 0.00000215 * t2 * t).mod(360.0)
        var jde = 2451550.09766 + 29.530588861 * k + 0.00015437 * t2 - 0.00000015 * t2 * t + 0.00000000073 * t2 * t2
        val args = doubleArrayOf(m, mPrime, f, omega)
        // Column group: 0 = new/full, 1 = first/last quarter.
        val group = phase % 2
        var correction = 0.0
        for (i in CORR_COEFF.indices) {
            var angle = 0.0
            val mult = MULTIPLIERS[i][group]
            for (s in 0..3) angle += mult[s] * args[s]
            val ePow = when (E_POWERS[i][phase]) {
                1 -> e
                2 -> e * e
                else -> 1.0
            }
            correction += CORR_COEFF[i][phase] * ePow * sin(Math.toRadians(angle))
        }
        if (phase == 1 || phase == 3) {
            val w = 0.00306 - 0.00038 * e * cos(Math.toRadians(m)) +
                0.00026 * cos(Math.toRadians(mPrime)) -
                0.00002 * cos(Math.toRadians(mPrime - m)) +
                0.00002 * cos(Math.toRadians(mPrime + m)) +
                0.00002 * cos(Math.toRadians(2.0 * f))
            correction += if (phase == 1) w else -w
        }
        var additional = 0.0
        for (term in ADDITIONAL_TERMS) {
            additional += term[0] * sin(Math.toRadians(term[1] + term[2] * k + term[3] * t2))
        }
        return jde + correction + additional
    }

    // Meeus ch. 49, Table 49.A: the 25 periodic corrections.
    // Columns are [new moon, first quarter, full moon, last quarter].
    private val CORR_COEFF = arrayOf(
        doubleArrayOf(-0.40720, -0.62801, -0.40614, -0.62801),
        doubleArrayOf(0.17241, 0.17172, 0.17302, 0.17172),
        doubleArrayOf(0.01608, -0.01183, 0.01614, -0.01183),
        doubleArrayOf(0.01039, 0.00862, 0.01043, 0.00862),
        doubleArrayOf(0.00739, 0.00804, 0.00734, 0.00804),
        doubleArrayOf(-0.00514, 0.00454, -0.00515, 0.00454),
        doubleArrayOf(0.00208, 0.00204, 0.00209, 0.00204),
        doubleArrayOf(-0.00111, -0.00180, -0.00111, -0.00180),
        doubleArrayOf(-0.00057, -0.00070, -0.00057, -0.00070),
        doubleArrayOf(0.00056, -0.00040, 0.00056, -0.00040),
        doubleArrayOf(-0.00042, -0.00034, -0.00042, -0.00034),
        doubleArrayOf(0.00042, 0.00032, 0.00042, 0.00032),
        doubleArrayOf(0.00038, 0.00032, 0.00038, 0.00032),
        doubleArrayOf(-0.00024, -0.00028, -0.00024, -0.00028),
        doubleArrayOf(-0.00017, 0.00027, -0.00017, 0.00027),
        doubleArrayOf(-0.00007, -0.00017, -0.00007, -0.00017),
        doubleArrayOf(0.00004, -0.00005, 0.00004, -0.00005),
        doubleArrayOf(0.00004, 0.00004, 0.00004, 0.00004),
        doubleArrayOf(0.00003, -0.00004, 0.00003, -0.00004),
        doubleArrayOf(0.00003, 0.00004, 0.00003, 0.00004),
        doubleArrayOf(-0.00003, 0.00003, -0.00003, 0.00003),
        doubleArrayOf(0.00003, 0.00003, 0.00003, 0.00003),
        doubleArrayOf(-0.00002, 0.00002, -0.00002, 0.00002),
        doubleArrayOf(-0.00002, 0.00002, -0.00002, 0.00002),
        doubleArrayOf(0.00002, -0.00002, 0.00002, -0.00002)
    )

    // Power of E applied to each correction above, same column order.
    private val E_POWERS = arrayOf(
        intArrayOf(0, 0, 0, 0),
        intArrayOf(1, 1, 1, 1),
        intArrayOf(0, 1, 0, 1),
        intArrayOf(0, 0, 0, 0),
        intArrayOf(1, 0, 1, 0),
        intArrayOf(1, 1, 1, 1),
        intArrayOf(2, 2, 2, 2),
        intArrayOf(0, 0, 0, 0),
        intArrayOf(0, 0, 0, 0),
        intArrayOf(1, 0, 1, 0),
        intArrayOf(0, 1, 0, 1),
        intArrayOf(1, 1, 1, 1),
        intArrayOf(1, 1, 1, 1),
        intArrayOf(1, 2, 1, 2),
        intArrayOf(0, 1, 0, 1),
        intArrayOf(0, 0, 0, 0),
        intArrayOf(0, 0, 0, 0),
        intArrayOf(0, 0, 0, 0),
        intArrayOf(0, 0, 0, 0),
        intArrayOf(0, 0, 0, 0),
        intArrayOf(0, 0, 0, 0),
        intArrayOf(0, 0, 0, 0),
        intArrayOf(0, 0, 0, 0),
        intArrayOf(0, 0, 0, 0),
        intArrayOf(0, 0, 0, 0)
    )

    // Sine-argument multipliers over (M, M', F, Omega): [new/full, first/last].
    private val MULTIPLIERS = arrayOf(
        arrayOf(doubleArrayOf(0.0, 1.0, 0.0, 0.0), doubleArrayOf(0.0, 1.0, 0.0, 0.0)),
        arrayOf(doubleArrayOf(1.0, 0.0, 0.0, 0.0), doubleArrayOf(1.0, 0.0, 0.0, 0.0)),
        arrayOf(doubleArrayOf(0.0, 2.0, 0.0, 0.0), doubleArrayOf(1.0, 1.0, 0.0, 0.0)),
        arrayOf(doubleArrayOf(0.0, 0.0, 2.0, 0.0), doubleArrayOf(0.0, 2.0, 0.0, 0.0)),
        arrayOf(doubleArrayOf(-1.0, 1.0, 0.0, 0.0), doubleArrayOf(0.0, 0.0, 2.0, 0.0)),
        arrayOf(doubleArrayOf(1.0, 1.0, 0.0, 0.0), doubleArrayOf(-1.0, 1.0, 0.0, 0.0)),
        arrayOf(doubleArrayOf(2.0, 0.0, 0.0, 0.0), doubleArrayOf(2.0, 0.0, 0.0, 0.0)),
        arrayOf(doubleArrayOf(0.0, 1.0, -2.0, 0.0), doubleArrayOf(0.0, 1.0, -2.0, 0.0)),
        arrayOf(doubleArrayOf(0.0, 1.0, 2.0, 0.0), doubleArrayOf(0.0, 1.0, 2.0, 0.0)),
        arrayOf(doubleArrayOf(1.0, 2.0, 0.0, 0.0), doubleArrayOf(0.0, 3.0, 0.0, 0.0)),
        arrayOf(doubleArrayOf(0.0, 3.0, 0.0, 0.0), doubleArrayOf(-1.0, 2.0, 0.0, 0.0)),
        arrayOf(doubleArrayOf(1.0, 0.0, 2.0, 0.0), doubleArrayOf(1.0, 0.0, 2.0, 0.0)),
        arrayOf(doubleArrayOf(1.0, 0.0, -2.0, 0.0), doubleArrayOf(1.0, 0.0, -2.0, 0.0)),
        arrayOf(doubleArrayOf(-1.0, 2.0, 0.0, 0.0), doubleArrayOf(2.0, 1.0, 0.0, 0.0)),
        arrayOf(doubleArrayOf(0.0, 0.0, 0.0, 1.0), doubleArrayOf(1.0, 2.0, 0.0, 0.0)),
        arrayOf(doubleArrayOf(2.0, 1.0, 0.0, 0.0), doubleArrayOf(0.0, 0.0, 0.0, 1.0)),
        arrayOf(doubleArrayOf(0.0, 2.0, -2.0, 0.0), doubleArrayOf(-1.0, 1.0, -2.0, 0.0)),
        arrayOf(doubleArrayOf(3.0, 0.0, 0.0, 0.0), doubleArrayOf(0.0, 2.0, 2.0, 0.0)),
        arrayOf(doubleArrayOf(1.0, 1.0, -2.0, 0.0), doubleArrayOf(1.0, 1.0, 2.0, 0.0)),
        arrayOf(doubleArrayOf(0.0, 2.0, 2.0, 0.0), doubleArrayOf(-2.0, 1.0, 0.0, 0.0)),
        arrayOf(doubleArrayOf(1.0, 1.0, 2.0, 0.0), doubleArrayOf(1.0, 1.0, -2.0, 0.0)),
        arrayOf(doubleArrayOf(-1.0, 1.0, 2.0, 0.0), doubleArrayOf(3.0, 0.0, 0.0, 0.0)),
        arrayOf(doubleArrayOf(-1.0, 1.0, -2.0, 0.0), doubleArrayOf(0.0, 2.0, -2.0, 0.0)),
        arrayOf(doubleArrayOf(1.0, 3.0, 0.0, 0.0), doubleArrayOf(-1.0, 1.0, 2.0, 0.0)),
        arrayOf(doubleArrayOf(0.0, 4.0, 0.0, 0.0), doubleArrayOf(1.0, 3.0, 0.0, 0.0))
    )

    // The 14 additional planetary terms: (coefficient, a0, a1, a2) with the
    // sine argument a0 + a1*k + a2*T^2, all angles in degrees.
    private val ADDITIONAL_TERMS = arrayOf(
        doubleArrayOf(0.000325, 299.77, 0.107408, -0.009173),
        doubleArrayOf(0.000165, 251.88, 0.016321, 0.0),
        doubleArrayOf(0.000164, 251.83, 26.651886, 0.0),
        doubleArrayOf(0.000126, 349.42, 36.412478, 0.0),
        doubleArrayOf(0.000110, 84.66, 18.206239, 0.0),
        doubleArrayOf(0.000062, 141.74, 53.303771, 0.0),
        doubleArrayOf(0.000060, 207.14, 2.453732, 0.0),
        doubleArrayOf(0.000056, 154.84, 7.306860, 0.0),
        doubleArrayOf(0.000047, 34.52, 27.261239, 0.0),
        doubleArrayOf(0.000042, 207.19, 0.121824, 0.0),
        doubleArrayOf(0.000040, 291.34, 1.844379, 0.0),
        doubleArrayOf(0.000037, 161.72, 24.198154, 0.0),
        doubleArrayOf(0.000035, 239.56, 25.513099, 0.0),
        doubleArrayOf(0.000023, 331.55, 3.592518, 0.0)
    )

    // --- Moonrise / moonset (low-precision lunar position, Meeus) ---

    /** Moon's ecliptic longitude / latitude (degrees) at a Julian date. */
    private fun moonEcliptic(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val meanLongitude = (218.316 + 13.176396 * d).mod(360.0)
        val meanAnomaly = (134.963 + 13.064993 * d).mod(360.0)
        val meanDistance = (93.272 + 13.229350 * d).mod(360.0)
        val longitude = meanLongitude + 6.289 * sin(Math.toRadians(meanAnomaly))
        val latitude = 5.128 * sin(Math.toRadians(meanDistance))
        return longitude to latitude
    }

    /** Moon's right ascension / declination (degrees) at a Julian date. */
    private fun moonRaDec(jd: Double): Pair<Double, Double> {
        val (lambda, beta) = moonEcliptic(jd)
        val eps = Math.toRadians(23.4393)
        val lam = Math.toRadians(lambda)
        val bet = Math.toRadians(beta)
        val ra = Math.toDegrees(
            atan2(sin(lam) * cos(eps) - tan(bet) * sin(eps), cos(lam))
        ).mod(360.0)
        val dec = Math.toDegrees(
            asin(sin(bet) * cos(eps) + cos(bet) * sin(eps) * sin(lam))
        )
        return ra to dec
    }

    /** Greenwich Mean Sidereal Time (hours) at 0h UT on the given Julian date. */
    private fun gmstAt0h(jd0: Double): Double {
        val d = jd0 - 2451545.0
        return (18.697374558 + 24.06570982441908 * d).mod(24.0)
    }

    /**
     * Moonrise and moonset for a local date. Returns (rise, set); either is
     * null when the moon does not rise/set that day. Low-precision position,
     * so the times are rounded to the nearest 5 minutes — accurate to roughly
     * ±10 min at mid-latitudes.
     */
    fun calculateRiseSet(
        date: LocalDate,
        zoneId: ZoneId,
        latitude: Double,
        longitude: Double
    ): Pair<Instant?, Instant?> {
        // Reference: local noon — the transit nearest to it is today's.
        val noon = date.atTime(12, 0).atZone(zoneId).toInstant()
        val jdNoon = noon.toEpochMilli() / 86400000.0 + 2440587.5
        // JD at 0h UT of the UTC day containing local noon.
        val jd0 = floor(jdNoon - 0.5) + 0.5
        val jd0EpochMs = ((jd0 - 2440587.5) * 86400000.0).toLong()
        val gmst0 = gmstAt0h(jd0)
        val lonHours = longitude / 15.0
        val noonHoursFromJd0 = (noon.toEpochMilli() - jd0EpochMs) / 3600000.0

        // Transit (hours from 0h UT), iterated so the moon's motion during
        // the day is accounted for.
        var transitHours = (moonRaDec(jd0).first / 15.0 - gmst0 - lonHours).mod(24.0)
        repeat(2) {
            val jdTransit = jd0 + transitHours / 24.0
            transitHours = (moonRaDec(jdTransit).first / 15.0 - gmst0 - lonHours).mod(24.0)
        }
        // The transit nearest to local noon is today's (the mod-24 value can
        // land on the neighbouring day).
        var transit = transitHours
        while (transit - noonHoursFromJd0 > 12.0) transit -= 24.0
        while (noonHoursFromJd0 - transit > 12.0) transit += 24.0

        // Hour angle at rise/set, from the declination at transit.
        val decDeg = moonRaDec(jd0 + transit / 24.0).second
        val latRad = Math.toRadians(latitude)
        val decRad = Math.toRadians(decDeg)
        // Upper limb: the moon's centre is 0.125° below the horizon at
        // rise/set (parallax + refraction).
        val h0 = Math.toRadians(0.125)
        val cosH = (sin(h0) - sin(latRad) * sin(decRad)) / (cos(latRad) * cos(decRad))
        if (cosH > 1.0 || cosH < -1.0) return null to null
        val halfDayHours = Math.toDegrees(acos(cosH)) / 15.0

        fun toInstant(hours: Double): Instant {
            val ms = jd0EpochMs + (hours * 3600000.0).roundToLong()
            val fiveMin = 5 * 60 * 1000L
            val rounded = ((ms + fiveMin / 2) / fiveMin) * fiveMin
            return Instant.ofEpochMilli(rounded)
        }
        return toInstant(transit - halfDayHours) to toInstant(transit + halfDayHours)
    }
}
