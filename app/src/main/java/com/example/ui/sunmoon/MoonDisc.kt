package com.example.ui.sunmoon

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * Pure terminator geometry for the Almanac moon discs (Build 2,
 * v0.5.2). No Compose or Android imports: this file runs in the
 * kotlinc + JUnit pure-test harness, so the geometry is pinned there
 * and the Canvas in [SunMoonScreen] only draws from it.
 *
 * Model: a unit disc of radius R = 1, centre (0, 0), lit from the
 * side the phase dictates (waxing: lit on the right; waning: lit on
 * the left — northern-hemisphere view). The lit region is bounded by
 * the outer limb on the lit side and by the terminator: a half-ellipse
 * with vertical semi-axis R and horizontal semi-axis R * |2f - 1|,
 * where f is the illuminated fraction. It crosses the equator at
 * x = +(1 - 2f) * R for a waxing moon and x = -(1 - 2f) * R for a
 * waning moon: a straight diameter at either quarter (f = 0.5), the
 * full limb at new (f = 0) and full (f = 1), bulging towards the lit
 * side for a crescent (f < 0.5) and towards the dark side for a
 * gibbous moon (f > 0.5). A waxing crescent at f = 0.01 is therefore
 * a 0.02R sliver on the right (crossing at +0.98R), not a near-full
 * disc: the terminator passes through the right half whenever the
 * moon is a crescent on the lit side.
 *
 * This replaces the old flat two-circle drawing (white disc + a dark
 * disc offset by 1.8 * f * R), whose shadow boundary is a circle, not
 * a terminator: at first quarter it left only a sliver lit (shadow
 * edge at +0.08R on the equator) instead of a true half-lit disc.
 */
data class TerminatorGeometry(
    /** Illuminated fraction, clamped to 0..1. */
    val illuminatedFraction: Double,
    val isWaxing: Boolean,
    /** Horizontal semi-axis of the terminator ellipse, in units of R. */
    val terminatorSemiMinor: Double,
    /** x of the terminator's equator crossing, in units of R. */
    val terminatorEquatorX: Double,
    /** True when the lit side is the right half of the disc. */
    val litSideRight: Boolean,
    /** True when the terminator arc bulges through the right half. */
    val terminatorViaRight: Boolean,
    val isFullyLit: Boolean,
    val isFullyDark: Boolean
)

/** Terminator geometry for an illuminated fraction and waxing flag. */
fun terminatorGeometry(
    illuminatedFraction: Double,
    isWaxing: Boolean
): TerminatorGeometry {
    val f = illuminatedFraction.coerceIn(0.0, 1.0)
    val side = if (isWaxing) 1.0 else -1.0
    return TerminatorGeometry(
        illuminatedFraction = f,
        isWaxing = isWaxing,
        terminatorSemiMinor = abs(2.0 * f - 1.0),
        terminatorEquatorX = side * (1.0 - 2.0 * f),
        litSideRight = isWaxing,
        // The terminator bulges towards the lit side for a crescent
        // and towards the dark side for a gibbous moon: a waxing
        // crescent's terminator passes through the right half, a
        // waxing gibbous moon's through the left half.
        terminatorViaRight = (f < 0.5) == isWaxing,
        isFullyLit = f >= 0.995,
        isFullyDark = f <= 0.005
    )
}

/**
 * One crater on the full moon: centre (x, y) and radius, all in
 * units of the disc radius, with (0, 0) the disc centre. Fixed
 * positions, so every full moon in the app shows the same face.
 */
data class MoonCrater(val x: Double, val y: Double, val radius: Double)

/** Crater detail, drawn only on a (near-)full moon. */
val FULL_MOON_CRATERS: List<MoonCrater> = listOf(
    MoonCrater(-0.38, -0.30, 0.10),
    MoonCrater(0.30, -0.42, 0.08),
    MoonCrater(0.45, 0.18, 0.11),
    MoonCrater(-0.15, 0.28, 0.13),
    MoonCrater(0.05, -0.05, 0.07),
    MoonCrater(-0.55, 0.45, 0.07)
)

/**
 * Soft shaded-crater treatment for the (near-)full moon (Build 3,
 * v0.5.3). The 0.5.2 craters were flat opaque grey dots
 * (`Color(0xFFAEB6C4)` circles) that read as cartoon spots. The
 * rework keeps the same crater positions and count
 * ([FULL_MOON_CRATERS]) and changes only how they are drawn: a
 * radial-gradient bowl fading to transparent at its rim (no hard
 * edge), a smaller deeper core offset away from the light, and a
 * faint highlight arc on the rim towards the light — quiet shaded
 * mottling with depth, at low contrast against the lit disc.
 *
 * Plain data (ARGB as Long, alphas as Float) so the pure-test
 * harness can pin the treatment without any Compose import.
 */
data class CraterShade(
    /** Muted grey-blue tint of the bowl, as 0xAARRGGBB. Darker than the lit disc edge. */
    val bowlArgb: Long,
    /** Opacity of the bowl at its centre; the rim fades to [bowlEdgeAlpha]. */
    val bowlCenterAlpha: Float,
    /** Opacity of the bowl at its rim: 0, so the edge is soft. */
    val bowlEdgeAlpha: Float,
    /** Darker tint of the deeper core, as 0xAARRGGBB. */
    val coreArgb: Long,
    /** Opacity of the core at its centre; it fades to transparent at its own rim. */
    val coreAlpha: Float,
    /** Core radius as a fraction of the crater radius. */
    val coreRadiusFraction: Double,
    /** Opacity of the thin highlight arc on the rim towards the light. */
    val rimHighlightAlpha: Float
)

/** The crater shading used on a (near-)full moon. */
val FULL_MOON_CRATER_SHADE = CraterShade(
    bowlArgb = 0xFF8E97A8,
    bowlCenterAlpha = 0.38f,
    bowlEdgeAlpha = 0f,
    coreArgb = 0xFF767F8F,
    coreAlpha = 0.30f,
    coreRadiusFraction = 0.55,
    rimHighlightAlpha = 0.35f
)

private val PHASE_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d", Locale.US)

/**
 * A principal-phase date as the Almanac shows it ("DEC 17").
 * A missing date renders as "--", never an invented one.
 */
fun formatPhaseDate(date: LocalDate?): String =
    date?.let { PHASE_DATE_FORMATTER.format(it).uppercase(Locale.US) } ?: "--"
