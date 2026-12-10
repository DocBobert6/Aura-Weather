package com.example

import com.example.data.mapper.WeatherMappers
import com.example.domain.model.HourlyPoint
import com.example.domain.model.HourlySource
import com.example.domain.model.WeatherCondition
import com.example.ui.widget.WidgetConditionIcon
import com.example.ui.widget.conditionToWidgetIcon
import com.example.ui.widget.hourlyStripPoints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * Widget audit #4, item E (Worker D): the 6 PM icon question.
 *
 * Robert's 5:02 PM screenshot (2026-11-28, strip fetched before 17:02,
 * Crittenden KY) shows 6 PM with the partly-night glyph (moon + cloud)
 * while 8 PM and 9 PM show the plain cloud — yet the live NWS ILN probe
 * (~17:05, and again 17:21, same 16:00 EST update) says "Mostly Cloudy"
 * for all three hours:
 *
 *   17:00  49F  "Partly Sunny"   day    -> PartlyCloudyDay
 *   18:00  47F  "Mostly Cloudy"  night  -> Cloudy (probe reading)
 *   19:00  46F  "Partly Cloudy"  night  -> PartlyCloudyNight
 *   20:00  44F  "Mostly Cloudy"  night  -> Cloudy
 *   21:00  44F  "Mostly Cloudy"  night  -> Cloudy
 *
 * Finding (branch (b), SOURCE DISAGREEMENT — not a mapping bug):
 *
 * - Neither mapper can produce the observed 18:00 glyph from the probed
 *   text. mapNwsTextToCondition("Mostly Cloudy", night) is Cloudy
 *   ("mostly cloudy" contains no "partly", and Cloudy has no day/night
 *   split), and mapWmoCodeToCondition(3, night) is Cloudy. The 18:00
 *   HourlyPoint the app held therefore had condition PartlyCloudyNight,
 *   which only two inputs yield: an NWS text containing "partly", or an
 *   Open-Meteo WMO code 1/2 at night. The app held different data for
 *   that hour than the 17:05 probe: either an older NWS vintage (the
 *   strip was built from a refresh before the 16:00 EST NWS update, when
 *   18:00 still read "Partly...") or a whole-list Open-Meteo fallback
 *   (WMO 1/2 at 18:00, WMO 3 at 20:00/21:00). The two cannot be told
 *   apart from the screenshot — the per-cell diagnostic log line from
 *   that fetch is the adjudicator, and it is only on the device.
 * - A per-hour source split is impossible in the current code: the
 *   hourly list is all-or-nothing per refresh (NWS if non-empty, else
 *   Open-Meteo; WeatherRepository fetchFreshWeather), there is no
 *   Open-Meteo cloud-cover merge for hourly cells (cloud_cover is only
 *   requested for `current`), and the only per-hour override stamps the
 *   current-observation condition onto index 0 — never 18:00.
 * - No code-only remap can fix the Open-Meteo world: WMO code 2 must
 *   stay Partly (19:00 NWS "Partly Cloudy" agrees with it), and the
 *   same code 2 at 18:00 cannot simultaneously map to Cloudy — the
 *   information that distinguishes the two hours does not exist in the
 *   WMO code. Remapping WMO 2 to Cloudy would "fix" 18:00 by breaking
 *   19:00. These tests pin that boundary so nobody "fixes" it by hand.
 *
 * What is pinned here: the exact 18:00/20:00/21:00 readings under both
 * mappers, the widget glyph lookup for the two conditions, the
 * pass-through from HourlyPoint to strip cell (nothing between the model
 * and the strip re-maps), and the diagnostic lines for the probe world
 * versus the screenshot world — proving the log distinguishes them, so
 * the next occurrence is classifiable from logcat on the device.
 */
class WidgetAudit4ItemETest {

    private val zone = ZoneId.of("America/New_York")
    // 2026-11-28, Crittenden KY, EST (UTC-5).
    private val sixPm = Instant.parse("2026-11-28T23:00:00Z") // 18:00 EST
    private val eightPm = Instant.parse("2026-11-29T01:00:00Z") // 20:00 EST
    private val ninePm = Instant.parse("2026-11-29T02:00:00Z") // 21:00 EST

    /** The 18:00 cell as the NWS probe implies it: NWS text, Cloudy. */
    private fun probePoint(time: Instant, tempC: Double, raw: String) = HourlyPoint(
        time = time,
        tempC = tempC,
        popPct = null,
        precipMm = null,
        condition = WeatherMappers.mapNwsTextToCondition(raw, isDaytime = false),
        windMs = null,
        isDaytime = false,
        source = HourlySource.Nws,
        wmoCode = null,
        rawShortForecast = raw
    )

    // --- The NWS reading: "Mostly Cloudy" is Cloudy, day or night ----

    @Test
    fun testMostlyCloudyMapsToCloudyAtNight() {
        // 18:00, 20:00 and 21:00 all probe as "Mostly Cloudy" at night.
        // "Mostly Cloudy" contains no "partly", so it reads Cloudy — the
        // plain-cloud glyph, never the partly-night glyph.
        assertEquals(
            WeatherCondition.Cloudy,
            WeatherMappers.mapNwsTextToCondition("Mostly Cloudy", isDaytime = false)
        )
        assertEquals(
            WeatherCondition.Cloudy,
            WeatherMappers.mapNwsTextToCondition("Mostly Cloudy", isDaytime = true)
        )
    }

    @Test
    fun testPartlyControlsMapToPartly() {
        // 19:00 "Partly Cloudy" at night, and 17:00 "Partly Sunny" by day:
        // the neighbouring hours that DID render partly glyphs, correctly.
        assertEquals(
            WeatherCondition.PartlyCloudyNight,
            WeatherMappers.mapNwsTextToCondition("Partly Cloudy", isDaytime = false)
        )
        assertEquals(
            WeatherCondition.PartlyCloudyDay,
            WeatherMappers.mapNwsTextToCondition("Partly Sunny", isDaytime = true)
        )
    }

    // --- The Open-Meteo reading: WMO 1/2 is partly, 3 is cloudy -------

    @Test
    fun testWmoTwoIsPartlyNightAndThreeIsCloudyAtNight() {
        // The only Open-Meteo inputs that yield the two glyphs seen:
        // WMO 1/2 at night is the partly-night glyph, WMO 3 is the plain
        // cloud. Had the list been OM-fed, 18:00 held WMO 1/2 and
        // 20:00/21:00 held WMO 3.
        assertEquals(
            WeatherCondition.PartlyCloudyNight,
            WeatherMappers.mapWmoCodeToCondition(1, isDaytime = false)
        )
        assertEquals(
            WeatherCondition.PartlyCloudyNight,
            WeatherMappers.mapWmoCodeToCondition(2, isDaytime = false)
        )
        assertEquals(
            WeatherCondition.Cloudy,
            WeatherMappers.mapWmoCodeToCondition(3, isDaytime = false)
        )
        assertEquals(
            WeatherCondition.PartlyCloudyDay,
            WeatherMappers.mapWmoCodeToCondition(2, isDaytime = true)
        )
    }

    @Test
    fun testSameWmoCodeCannotSplitSixPmFromSevenPm() {
        // The impossibility proof for a mapper-side fix of the OM world:
        // 18:00 and 19:00 share the same WMO code 2 at night, so they map
        // identically. No function of the code alone can make 18:00 Cloudy
        // while keeping 19:00 Partly — the NWS mostly/partly distinction
        // does not exist in the WMO code. Remapping 2 to Cloudy would
        // "fix" 18:00 by breaking 19:00 (and the 17:00 day control).
        val sixPmFromOm = WeatherMappers.mapWmoCodeToCondition(2, isDaytime = false)
        val sevenPmFromOm = WeatherMappers.mapWmoCodeToCondition(2, isDaytime = false)
        assertEquals(WeatherCondition.PartlyCloudyNight, sixPmFromOm)
        assertEquals(sixPmFromOm, sevenPmFromOm)
    }

    // --- The glyph lookup: condition alone decides the picture ---------

    @Test
    fun testWidgetIconPartlyNightVsCloudy() {
        assertEquals(
            WidgetConditionIcon.PartlyCloudyNight,
            conditionToWidgetIcon(WeatherCondition.PartlyCloudyNight, isDaytime = false)
        )
        assertEquals(
            WidgetConditionIcon.Cloudy,
            conditionToWidgetIcon(WeatherCondition.Cloudy, isDaytime = false)
        )
        assertEquals(
            WidgetConditionIcon.Cloudy,
            conditionToWidgetIcon(WeatherCondition.Cloudy, isDaytime = true)
        )
    }

    // --- The strip passes the model's condition through, un-remapped ---

    @Test
    fun testStripPassesProbeWorldConditionsThrough() {
        // Had the app held the probed NWS text for 18:00/20:00/21:00,
        // every strip cell would have been Cloudy: nothing between the
        // HourlyPoint and the strip re-maps the condition.
        val points = listOf(
            probePoint(sixPm, 8.33, "Mostly Cloudy"),
            probePoint(eightPm, 6.67, "Mostly Cloudy"),
            probePoint(ninePm, 6.67, "Mostly Cloudy")
        )
        val strip = hourlyStripPoints(points, "America/New_York", 3)
        assertEquals(3, strip.size)
        assertEquals(listOf("NOW", "8 PM", "9 PM"), strip.map { it.hourLabel })
        assertTrue(strip.all { it.condition == WeatherCondition.Cloudy })
        assertTrue(strip.all { !it.isDaytime })
    }

    // --- The diagnostic adjudicates: probe world vs screenshot world ---

    @Test
    fun testDiagnosticProbeWorldSixPmIsCloudyPlainCloud() {
        // The 18:00 cell as the probe implies it: NWS, raw text held,
        // Cloudy condition, plain-cloud icon. This is the line the
        // device log would have shown had the app held the probed text.
        val line = WeatherMappers.hourlyCellDiagnostic(
            probePoint(sixPm, 8.33, "Mostly Cloudy"), zone
        )
        assertEquals(
            "hourly cell hour=2026-11-28 18:00 source=NWS wmo=n/a " +
                "raw=\"Mostly Cloudy\" condition=Cloudy icon=Ws4000Cloud",
            line
        )
    }

    @Test
    fun testDiagnosticProbeWorldEightAndNinePmAreCloudyToo() {
        val eight = WeatherMappers.hourlyCellDiagnostic(
            probePoint(eightPm, 6.67, "Mostly Cloudy"), zone
        )
        val nine = WeatherMappers.hourlyCellDiagnostic(
            probePoint(ninePm, 6.67, "Mostly Cloudy"), zone
        )
        assertEquals(
            "hourly cell hour=2026-11-28 20:00 source=NWS wmo=n/a " +
                "raw=\"Mostly Cloudy\" condition=Cloudy icon=Ws4000Cloud",
            eight
        )
        assertEquals(
            "hourly cell hour=2026-11-28 21:00 source=NWS wmo=n/a " +
                "raw=\"Mostly Cloudy\" condition=Cloudy icon=Ws4000Cloud",
            nine
        )
    }

    @Test
    fun testDiagnosticScreenshotWorldSixPmDiffersOnlyInConditionAndIcon() {
        // The 18:00 cell as the screenshot implies it: the glyph proves
        // the condition was PartlyCloudyNight. The source is NOT asserted
        // here — it is unknowable from the screenshot (older NWS vintage
        // vs OM fallback) and must never be invented; UNKNOWN is honest.
        val screenshotPoint = HourlyPoint(
            time = sixPm,
            tempC = 8.33,
            popPct = null,
            precipMm = null,
            condition = WeatherCondition.PartlyCloudyNight,
            windMs = null,
            isDaytime = false,
            source = HourlySource.Unknown,
            wmoCode = null,
            rawShortForecast = null
        )
        val screenshotLine = WeatherMappers.hourlyCellDiagnostic(screenshotPoint, zone)
        assertEquals(
            "hourly cell hour=2026-11-28 18:00 source=UNKNOWN wmo=n/a " +
                "condition=PartlyCloudyNight icon=Ws4000PartlyNight",
            screenshotLine
        )
        // The two worlds differ exactly where the mapper's input differs:
        // same hour, same temp, different condition and icon. A future
        // recurrence is settled by reading this line off the device log.
        val probeLine = WeatherMappers.hourlyCellDiagnostic(
            probePoint(sixPm, 8.33, "Mostly Cloudy"), zone
        )
        assertNotEquals(probeLine, screenshotLine)
        assertTrue(probeLine.contains("condition=Cloudy icon=Ws4000Cloud"))
        assertTrue(screenshotLine.contains("condition=PartlyCloudyNight icon=Ws4000PartlyNight"))
    }
}
