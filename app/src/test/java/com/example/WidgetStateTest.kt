package com.example

import com.example.domain.model.HourlyPoint
import com.example.domain.model.WeatherCondition
import com.example.ui.widget.WidgetConditionIcon
import com.example.ui.widget.WidgetHourlyPoint
import com.example.ui.widget.WidgetState
import com.example.ui.widget.conditionToWidgetIcon
import com.example.ui.widget.hourlyStripPoints
import com.example.ui.widget.stripHourCount
import com.example.ui.widget.tickerFact
import com.example.ui.widget.toDisplay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/**
 * Pure tests for the 3.2 widget model + formatting (WidgetState),
 * plus the Item 3 ticker fact and strip hour-count rules. They also
 * run in CI (testDebugUnitTest); run-pure-tests.sh compiles this file
 * so they run locally too.
 */
class WidgetStateTest {

    private fun state(
        tempC: Double? = 15.0,
        condition: WeatherCondition = WeatherCondition.ClearDay,
        highC: Double? = 17.2,
        lowC: Double? = 5.6,
        useMetric: Boolean = false,
        isDaytime: Boolean = true,
        fetchedAt: Instant = Instant.parse("2026-11-09T17:43:00Z"),
        hourly: List<WidgetHourlyPoint> = emptyList()
    ) = WidgetState(
        placeName = "Crittenden, KY",
        tempC = tempC,
        condition = condition,
        highC = highC,
        lowC = lowC,
        fetchedAt = fetchedAt,
        isStale = false,
        zoneId = "America/New_York",
        useMetric = useMetric,
        isDaytime = isDaytime,
        hourly = hourly
    )

    @Test
    fun testDisplay_usTemperatures() {
        val display = state().toDisplay()
        assertEquals("59°", display.tempText)
        assertEquals("H 63° / L 42°", display.highLowText)
    }

    @Test
    fun testDisplay_metricTemperatures() {
        val display = state(useMetric = true).toDisplay()
        assertEquals("15°C", display.tempText)
        assertEquals("H 17°C / L 6°C", display.highLowText)
    }

    @Test
    fun testDisplay_missingTemperaturesShowDashes() {
        val display = state(tempC = null, highC = null, lowC = null).toDisplay()
        assertEquals("--", display.tempText)
        assertEquals("H -- / L --", display.highLowText)
    }

    @Test
    fun testDisplay_updatedLineInPlaceZone() {
        // 17:43 UTC is 12:43 PM in America/New_York (EST, UTC-5).
        val display = state().toDisplay()
        assertEquals("UPDATED 12:43 PM", display.updatedText)
    }

    @Test
    fun testDisplay_conditionUppercase() {
        val display = state(condition = WeatherCondition.PartlyCloudyDay).toDisplay()
        assertEquals("PARTLY CLOUDY", display.conditionText)
    }

    @Test
    fun testIconMapping_clearDayAndNight() {
        assertEquals(
            WidgetConditionIcon.Sunny,
            conditionToWidgetIcon(WeatherCondition.ClearDay, true)
        )
        // ClearDay at night is the DarkMode moon, never a sun at
        // night (audit #4 item D: the app splits on isDaytime here).
        assertEquals(
            WidgetConditionIcon.Moon,
            conditionToWidgetIcon(WeatherCondition.ClearDay, false)
        )
        assertEquals(
            WidgetConditionIcon.Moon,
            conditionToWidgetIcon(WeatherCondition.ClearNight, false)
        )
    }

    @Test
    fun testIconMapping_partlyCloudy() {
        assertEquals(
            WidgetConditionIcon.PartlyCloudy,
            conditionToWidgetIcon(WeatherCondition.PartlyCloudyDay, true)
        )
        // Partly-cloudy night is moon + small cloud (ic_widget_partly_night),
        // not the sun + cloud used by day — the old mapping showed a sun at night.
        assertEquals(
            WidgetConditionIcon.PartlyCloudyNight,
            conditionToWidgetIcon(WeatherCondition.PartlyCloudyNight, false)
        )
        // Partly cloudy is day/night-driven, not variant-driven (audit
        // #4 item D): a day variant at night still shows moon+cloud,
        // and a night variant by day still shows sun+cloud — the app's
        // getWeatherIcon splits on isDaytime, and the widget agrees.
        assertEquals(
            WidgetConditionIcon.PartlyCloudyNight,
            conditionToWidgetIcon(WeatherCondition.PartlyCloudyDay, false)
        )
        assertEquals(
            WidgetConditionIcon.PartlyCloudy,
            conditionToWidgetIcon(WeatherCondition.PartlyCloudyNight, true)
        )
    }

    @Test
    fun testIconMapping_cloudFamily() {
        assertEquals(
            WidgetConditionIcon.Cloudy,
            conditionToWidgetIcon(WeatherCondition.Cloudy, true)
        )
        // Fog/haze get their own cloud-with-lines drawable (ic_widget_fog),
        // not the plain overcast cloud.
        assertEquals(
            WidgetConditionIcon.Fog,
            conditionToWidgetIcon(WeatherCondition.Fog, true)
        )
        assertEquals(
            WidgetConditionIcon.Fog,
            conditionToWidgetIcon(WeatherCondition.Haze, true)
        )
        assertEquals(
            WidgetConditionIcon.Windy,
            conditionToWidgetIcon(WeatherCondition.Windy, true)
        )
        // Windy has its own artwork now (Air, ic_widget_windy) — the
        // app shows three wavy lines, never a cloud (audit #4 item D).
    }

    @Test
    fun testIconMapping_precipitation() {
        assertEquals(
            WidgetConditionIcon.Rain,
            conditionToWidgetIcon(WeatherCondition.Rain, true)
        )
        assertEquals(
            WidgetConditionIcon.Rain,
            conditionToWidgetIcon(WeatherCondition.Drizzle, true)
        )
        assertEquals(
            WidgetConditionIcon.Rain,
            conditionToWidgetIcon(WeatherCondition.HeavyRain, true)
        )
        assertEquals(
            WidgetConditionIcon.Storm,
            conditionToWidgetIcon(WeatherCondition.Thunderstorm, true)
        )
        assertEquals(
            WidgetConditionIcon.Snow,
            conditionToWidgetIcon(WeatherCondition.Snow, true)
        )
        assertEquals(
            WidgetConditionIcon.Snow,
            conditionToWidgetIcon(WeatherCondition.Sleet, true)
        )
        assertEquals(
            WidgetConditionIcon.Snow,
            conditionToWidgetIcon(WeatherCondition.FreezingRain, true)
        )
    }

    @Test
    fun testIconMapping_unknownFollowsDaytime() {
        assertEquals(
            WidgetConditionIcon.Sunny,
            conditionToWidgetIcon(WeatherCondition.Unknown, true)
        )
        // Unknown at night is NightsStay (moon + star), distinct from
        // the plain DarkMode moon for clear (audit #4 item D).
        assertEquals(
            WidgetConditionIcon.NightsStay,
            conditionToWidgetIcon(WeatherCondition.Unknown, false)
        )
    }

    // Build E: hourly-strip points.
    private fun hourlyPoints(): List<HourlyPoint> {
        // 6 hours from noon UTC (= 7 AM New York — November is EST,
        // UTC-5, after DST ends on Nov 1).
        val base = Instant.parse("2026-11-10T12:00:00Z")
        return (0..5).map { h ->
            HourlyPoint(
                time = base.plusSeconds(h * 3600L),
                tempC = 10.0 + h,
                popPct = null,
                precipMm = null,
                condition = if (h < 3) WeatherCondition.ClearDay else WeatherCondition.Rain,
                windMs = null,
                isDaytime = h < 5
            )
        }
    }

    @Test
    fun testHourlyStrip_firstIsNow_restAreHours() {
        val points = hourlyStripPoints(hourlyPoints(), "America/New_York", 6)
        assertEquals(6, points.size)
        assertEquals("NOW", points[0].hourLabel)
        assertEquals("8 AM", points[1].hourLabel)
        assertEquals("9 AM", points[2].hourLabel)
        assertEquals("12 PM", points[5].hourLabel)
    }

    @Test
    fun testHourlyStrip_countCapsHours() {
        val points = hourlyStripPoints(hourlyPoints(), "America/New_York", 4)
        assertEquals(4, points.size)
        assertEquals("NOW", points[0].hourLabel)
        assertEquals("10 AM", points[3].hourLabel)
    }

    @Test
    fun testHourlyStrip_tempsAndConditionsCarried() {
        val points = hourlyStripPoints(hourlyPoints(), "America/New_York", 6)
        assertEquals(10.0, points[0].tempC)
        assertEquals(WeatherCondition.ClearDay, points[0].condition)
        assertEquals(WeatherCondition.Rain, points[4].condition)
        assertEquals(15.0, points[5].tempC)
    }

    // 0.3.2: the strip's NOW cell must show the OBSERVED current temp,
    // not the hourly forecast temp for that hour. The reported case:
    // strip NOW 38 F against an observed 43 F (main widget + Home
    // strip both showed 43). The label stays "NOW"; only the temp
    // changes, and only for the first cell.
    @Test
    fun testHourlyStrip_nowUsesObservedTemp() {
        // Forecast first hour 10.0 C (50 F); observed 6.1 C (43 F).
        val points = hourlyStripPoints(hourlyPoints(), "America/New_York", 6, currentTempC = 6.1)
        assertEquals("NOW", points[0].hourLabel)
        assertEquals(6.1, points[0].tempC)
        // Later hours keep their forecast temps — the observed temp
        // must not leak past the first cell.
        assertEquals(11.0, points[1].tempC)
        assertEquals(15.0, points[5].tempC)
    }

    // 0.3.2: no observation (null) falls back to the forecast temp,
    // so callers without one keep the old behaviour.
    @Test
    fun testHourlyStrip_nowFallsBackToForecastWhenObservedNull() {
        val points = hourlyStripPoints(hourlyPoints(), "America/New_York", 6, currentTempC = null)
        assertEquals("NOW", points[0].hourLabel)
        assertEquals(10.0, points[0].tempC)
    }

    @Test
    fun testHourlyStrip_dayNightCarriedForIcons() {
        // Hour 5 is night (isDaytime false) — the strip must render a
        // night icon for it, not a sun.
        val points = hourlyStripPoints(hourlyPoints(), "America/New_York", 6)
        assertEquals(true, points[0].isDaytime)
        assertEquals(false, points[5].isDaytime)
    }

    @Test
    fun testHourlyStrip_emptyHourly_returnsEmpty() {
        assertEquals(0, hourlyStripPoints(emptyList(), "America/New_York", 6).size)
    }

    // 0.4.2 (audit #3): the ticker never repeats a body fact.
    // Without strip hours the rotation is just [updated] — every
    // fetch hour shows the updated line, never high/low or the
    // condition.
    @Test
    fun testTickerFact_noHourly_onlyUpdated() {
        val at1700 = state(fetchedAt = Instant.parse("2026-11-09T17:00:00Z"))
        val at1800 = state(fetchedAt = Instant.parse("2026-11-09T18:00:00Z"))
        val at2000 = state(fetchedAt = Instant.parse("2026-11-09T20:00:00Z"))
        assertEquals("UPDATED 12:00 PM", at1700.tickerFact())
        assertEquals("UPDATED 1:00 PM", at1800.tickerFact())
        assertEquals("UPDATED 3:00 PM", at2000.tickerFact())
    }

    // 0.4.2 (audit #3): with strip hours the rotation is [updated,
    // next-hour] — 17:00 UTC lands on index 1 (next hour: 8 AM,
    // 11 C = 52 F), 18:00 on index 0 (updated — 1 PM EST).
    @Test
    fun testTickerFact_twoFacts_nextHourLast() {
        val hours = hourlyStripPoints(hourlyPoints(), "America/New_York", 6)
        val at1700 = state(
            fetchedAt = Instant.parse("2026-11-09T17:00:00Z"),
            hourly = hours
        )
        val at1800 = state(
            fetchedAt = Instant.parse("2026-11-09T18:00:00Z"),
            hourly = hours
        )
        assertEquals("NEXT 8 AM 52°", at1700.tickerFact())
        assertEquals("UPDATED 1:00 PM", at1800.tickerFact())
    }

    // 0.4.2 (audit #3): for every fetch hour, the ticker is never a
    // body fact — neither high/low nor the condition — with or
    // without strip hours. The reported case: an 11:27 AM fetch
    // landed on high/low, so the ticker read "H 51° / L 38°"
    // directly under the identical body line.
    @Test
    fun testTickerFact_neverRepeatsBodyFact_anyHour() {
        val hours = hourlyStripPoints(hourlyPoints(), "America/New_York", 6)
        val base = Instant.parse("2026-11-09T00:00:00Z")
        for (h in 0 until 24) {
            val fetchedAt = base.plusSeconds(h * 3600L)
            val plain = state(fetchedAt = fetchedAt)
            val withHours = state(fetchedAt = fetchedAt, hourly = hours)
            val display = plain.toDisplay()
            for (fact in listOf(plain.tickerFact(), withHours.tickerFact())) {
                assertEquals(false, fact == display.highLowText)
                assertEquals(false, fact == display.conditionText)
            }
        }
    }

    // 0.4.2 (audit #3): with strip hours the rotation still advances
    // with the fetch hour — consecutive hours show different facts —
    // and both facts appear across the hours.
    @Test
    fun testTickerFact_rotationAdvancesAndCoversBothFacts() {
        val hours = hourlyStripPoints(hourlyPoints(), "America/New_York", 6)
        val base = Instant.parse("2026-11-09T00:00:00Z")
        val facts = (0 until 24).map { h ->
            state(fetchedAt = base.plusSeconds(h * 3600L), hourly = hours).tickerFact()
        }
        for (h in 0 until 23) {
            assertEquals(false, facts[h] == facts[h + 1])
        }
        // Both rotation facts appear across the hours: the next-hour
        // fact verbatim, and updated lines (whose time varies by hour).
        assertEquals(true, facts.contains("NEXT 8 AM 52°"))
        assertEquals(true, facts.any { it.startsWith("UPDATED ") })
    }

    // 0.4.2 (audit #3): the reported case itself — the 11:27 AM EST
    // fetch (16:27 UTC) that landed on high/low under the old
    // 4-fact rotation. Under the new rotation it shows the updated
    // line instead.
    @Test
    fun testTickerFact_reportedCase_1127amFetch() {
        val hours = hourlyStripPoints(hourlyPoints(), "America/New_York", 6)
        val at1127 = state(
            fetchedAt = Instant.parse("2026-11-28T16:27:00Z"),
            hourly = hours
        )
        assertEquals("UPDATED 11:27 AM", at1127.tickerFact())
    }

    // Item 3: strip hour count by placement width.
    @Test
    fun testStripHourCount_byWidth() {
        assertEquals(6, stripHourCount(320))
        assertEquals(6, stripHourCount(300))
        assertEquals(5, stripHourCount(299))
        assertEquals(5, stripHourCount(250))
        assertEquals(4, stripHourCount(249))
        assertEquals(4, stripHourCount(180))
        assertEquals(4, stripHourCount(0))
    }
}
