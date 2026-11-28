package com.example

import com.example.core.UnitFormatter
import com.example.data.mapper.PirateWeatherMinutePoint
import com.example.data.mapper.WeatherMappers
import com.example.data.mapper.dropPastDailyDays
import com.example.data.mapper.fillDailyHighs
import com.example.data.mapper.fillDailyPrecipAndExtend
import com.example.data.mapper.pressureDescriptor
import com.example.data.mapper.visibilityDescriptor
import com.example.domain.model.DailyPoint
import com.example.data.mapper.destinationPoint
import com.example.data.mapper.distanceMeters
import com.example.data.mapper.parseOpenMeteoUtcInstant
import com.example.data.mapper.regionalCompassLabel
import com.example.data.mapper.gibsTimestamp
import com.example.data.mapper.shortMapLabel
import com.example.data.mapper.stableAlertId
import com.example.domain.astro.LunarCalculator
import com.example.domain.astro.SolarCalculator
import com.example.domain.model.GeoPoint
import com.example.domain.model.WeatherCondition
import com.example.ui.widget.WidgetConditionIcon
import com.example.ui.widget.conditionToWidgetIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs

class AuraWeatherUnitTest {

    @Test
    fun testSolarCalculator_outputsRealisticSunTimesForDenver() {
        // Denver, CO: 39.74 N, 104.99 W — a non-Eastern zone, on purpose.
        // The app works anywhere; the solar math must not be tested only in
        // the developer's home timezone.
        val testInstant = Instant.parse("2026-06-21T16:00:00Z") // Summer solstice
        val solarTimes = SolarCalculator.calculate(
            point = GeoPoint(39.74, -104.99),
            instant = testInstant,
            zoneId = ZoneId.of("America/Denver")
        )

        assertNotNull(solarTimes.sunrise)
        assertNotNull(solarTimes.sunset)
        assertTrue("Sunset must be after sunrise", solarTimes.sunset.isAfter(solarTimes.sunrise))
        assertTrue("Summer day length in Denver should be around 14 to 15.5 hours", solarTimes.dayLengthMinutes in (14 * 60)..(15 * 60 + 30))
    }

    @Test
    fun testSolarCalculator_LondonNovemberSunriseSunset() {
        // London: 51.50 N, 0.12 W in November (GMT, UTC+0)
        val testInstant = Instant.parse("2026-11-07T12:00:00Z")
        val zone = ZoneId.of("Europe/London")
        val solar = SolarCalculator.calculate(
            point = GeoPoint(51.50, -0.12),
            instant = testInstant,
            zoneId = zone
        )

        val formatter = java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.US).withZone(zone)
        val sunrise = formatter.format(solar.sunrise)
        val sunset = formatter.format(solar.sunset)
        val noon = formatter.format(solar.solarNoon)

        // In London in November, sunrise is ~7 AM, solar noon ~11:40 AM, sunset ~4:20 PM
        assertTrue("Sunrise should be in the morning ~7 AM, was $sunrise", sunrise.startsWith("7:") && sunrise.endsWith("AM"))
        assertTrue("Sunset should be in the afternoon ~4 PM, was $sunset", sunset.startsWith("4:") && sunset.endsWith("PM"))
        assertTrue("Solar noon should be late morning ~11 AM, was $noon", noon.startsWith("11:") && noon.endsWith("AM"))
        assertTrue("Day length in Nov should be ~9.3h (540-580 min), was ${solar.dayLengthMinutes}", solar.dayLengthMinutes in 540..580)
    }

    @Test
    fun testLunarCalculator_calculatesIlluminationProperly() {
        val testInstant = Instant.parse("2026-11-06T12:00:00Z")
        val lunar = LunarCalculator.calculate(testInstant)

        assertTrue("Illumination fraction should be between 0 and 1", lunar.illuminatedFraction in 0.0..1.0)
        assertTrue("Phase age should be between 0 and 30 days", lunar.phaseAgeDays in 0.0..30.0)
        assertTrue("Phase name should not be blank", lunar.phaseName.isNotBlank())
        assertTrue("Days to full moon should be non-negative", lunar.nextFullMoonDays >= 0)
    }

    @Test
    fun testLunarCalculator_moonriseMoonsetNearNewMoon() {
        // 2026-11-08: waning crescent, 1 day before new moon. The moon rises
        // near sunrise and sets near sunset (it tracks the sun when new).
        val zone = ZoneId.of("America/New_York")
        val date = LocalDate.of(2026, 11, 8)
        val (rise, set) = LunarCalculator.calculateRiseSet(date, zone, 38.77, -84.56)
        assertNotNull("Moonrise should exist on 2026-11-08", rise)
        assertNotNull("Moonset should exist on 2026-11-08", set)
        val riseHour = rise!!.atZone(zone).hour
        val setHour = set!!.atZone(zone).hour
        assertTrue("Moonrise near new moon should be early morning (4-9 AM), was $riseHour", riseHour in 4..9)
        assertTrue("Moonset near new moon should be late afternoon (3-8 PM), was $setHour", setHour in 15..20)
        assertTrue("Moonrise should precede moonset", rise.isBefore(set))
    }

    @Test
    fun testUnitFormatter_conversionsAreAccurate() {
        val imperial = UnitFormatter(useMetric = false)
        val metric = UnitFormatter(useMetric = true)

        // 20°C is 68°F
        assertEquals("68°", imperial.formatTemperature(20.0))
        assertEquals("20°C", metric.formatTemperature(20.0))

        // 10 m/s is ~22 mph or 36 km/h
        assertEquals("22 mph", imperial.formatWindSpeed(10.0))
        assertEquals("36.0 km/h", metric.formatWindSpeed(10.0))

        // 101325 Pa is ~29.92 inHg or 1013 hPa
        assertEquals("29.92 inHg", imperial.formatPressure(101325.0))
        assertEquals("1013 hPa", metric.formatPressure(101325.0))

        // Missing values render as a dash, never an invented number.
        assertEquals("--", imperial.formatTemperature(null))
        assertEquals("--", imperial.formatWindSpeed(null))
        assertEquals("--", imperial.formatPressure(null))
        assertEquals("--", imperial.formatVisibility(null))
    }

    @Test
    fun testWeatherMappers_wmoCodesAndAqi() {
        // WMO code 0 -> ClearDay
        assertEquals(WeatherCondition.ClearDay, WeatherMappers.mapWmoCodeToCondition(0, isDaytime = true))
        // WMO code 95 -> Thunderstorm
        assertEquals(WeatherCondition.Thunderstorm, WeatherMappers.mapWmoCodeToCondition(95, isDaytime = true))
        // WMO code 71 -> Snow
        assertEquals(WeatherCondition.Snow, WeatherMappers.mapWmoCodeToCondition(71, isDaytime = true))

        // AQI mapping
        val goodAqi = WeatherMappers.mapAqi(35, 8.0, 15.0, 30.0)
        assertEquals("Good", goodAqi?.category)
        // Ozone: Open-Meteo reports µg/m³; the UI labels it ppb, so the
        // mapper converts (30 µg/m³ ≈ 15.3 ppb). The raw value must never
        // be shown as ppb.
        assertEquals(15.28, goodAqi?.ozonePpb ?: 0.0, 0.01)
        // 70 µg/m³ is ≈ 35.6 ppb — below the 54 ppb "Good" boundary, so
        // ozone is not the dominant pollutant (the old code compared the
        // raw µg/m³ against a ppb threshold and got this wrong).
        val ozoneHighUg = WeatherMappers.mapAqi(40, 5.0, 10.0, 70.0)
        assertEquals(35.66, ozoneHighUg?.ozonePpb ?: 0.0, 0.01)
        assertEquals("PM2.5", ozoneHighUg?.dominant)

        val modAqi = WeatherMappers.mapAqi(85, 25.0, 35.0, 50.0)
        assertEquals("Moderate", modAqi?.category)

        // No AQI from the provider means no AQI object — never a made-up 28.
        assertNull(WeatherMappers.mapAqi(null, null, null, null))
        // Present AQI with missing pollutants keeps the AQI and null pollutants.
        val sparseAqi = WeatherMappers.mapAqi(40, null, null, null)
        assertEquals(40, sparseAqi?.aqi)
        assertNull(sparseAqi?.pm25)
        assertNull(sparseAqi?.dominant)
    }

    @Test
    fun testOpenMeteoTime_parsedAsUtcNotLocal() {
        // Open-Meteo returns UTC wall times. "2026-11-07T14:00" must be
        // 14:00 UTC — the old code read local times as UTC ("${t}:00Z"),
        // shifting every hour 4-5 hours.
        assertEquals(Instant.parse("2026-11-07T14:00:00Z"), parseOpenMeteoUtcInstant("2026-11-07T14:00"))
        assertNull(parseOpenMeteoUtcInstant("not-a-time"))
    }

    /** A full day of 15-min timestamps starting at midnight UTC. */
    private fun dayTimesUtc(): List<String> {
        val times = mutableListOf<String>()
        for (h in 0 until 24) {
            for (m in listOf(0, 15, 30, 45)) {
                times.add("2026-11-07T%02d:%02d".format(h, m))
            }
        }
        return times
    }

    @Test
    fun testMinuteCastInterpolation_anchorsOnNowAndConvertsToMmPerHour() {
        // Rain in the 14:15 and 14:30 intervals only: 0.5 and 1.0 mm per
        // 15 minutes. At 14:20 the curve must use those — and the rates must
        // be mm/h (x4): 2.0 at 14:15, 4.0 at 14:30.
        val times = dayTimesUtc()
        val precip = MutableList(96) { 0.0 }
        precip[57] = 0.5 // 14:15
        precip[58] = 1.0 // 14:30
        val now = Instant.parse("2026-11-07T14:20:00Z")
        val zone = ZoneId.of("America/New_York")

        val (points, sentence) = WeatherMappers.interpolate15MinTo60Min(
            times = times,
            precip15 = precip,
            now = now,
            zoneId = zone
        )

        assertEquals("Must produce 60 minutes of interpolated resolution", 60, points.size)
        // Minute 0 is 14:20, 5 minutes into the 14:15 interval: it lerps
        // between the 14:15 (2.0 mm/h) and 14:30 (4.0 mm/h) rates at 5/15:
        // 2.0 + 2.0 * 5/15 = 2.67.
        assertTrue("Minute 0 should be ~2.67 mm/h, was ${points[0].mmPerHour}", abs(points[0].mmPerHour - 2.67) < 0.01)
        // Minute 10 is 14:30, the peak of the 14:30 interval: 4.0 mm/h.
        assertTrue("Minute 10 should be the 14:30 rate, 4.0 mm/h, was ${points[10].mmPerHour}", abs(points[10].mmPerHour - 4.0) < 0.01)
        assertTrue("Minute 45 should be dry, was ${points[45].mmPerHour}", points[45].mmPerHour < 0.05)
        // The rain ends at 14:45 UTC, which is 9:45 AM Eastern; the sentence
        // must use the place zone.
        assertTrue("Sentence should describe rain, was: $sentence", sentence.contains("rain", ignoreCase = true))
        assertTrue("Sentence time should be in Eastern time (9:45 AM), was: $sentence", sentence.contains("9:45 AM"))
    }

    @Test
    fun testMinuteCastInterpolation_midnightRainDoesNotLeakIntoAfternoon() {
        // Regression test for the original bug: rain only at 00:00-00:45
        // must NOT appear in a 14:20 nowcast. The old code took the first
        // five (midnight) values regardless of the time.
        val times = dayTimesUtc()
        val precip = MutableList(96) { 0.0 }
        precip[0] = 2.0
        precip[1] = 1.0
        precip[2] = 0.5
        val now = Instant.parse("2026-11-07T14:20:00Z")

        val (points, sentence) = WeatherMappers.interpolate15MinTo60Min(
            times = times,
            precip15 = precip,
            now = now
        )

        assertEquals(60, points.size)
        assertTrue("Afternoon curve must be dry when only midnight rained", points.all { it.mmPerHour < 0.05 })
        assertTrue("Sentence must say no precipitation, was: $sentence", sentence.contains("No precipitation", ignoreCase = true))
    }

    @Test
    fun testMinuteCastInterpolation_missingTimesIsUnavailableNotInvented() {
        val (points, sentence) = WeatherMappers.interpolate15MinTo60Min(
            times = null,
            precip15 = listOf(0.5, 1.0, 0.0, 0.0, 0.0),
            now = Instant.parse("2026-11-07T14:20:00Z")
        )
        assertTrue(points.isEmpty())
        assertTrue("Sentence must say unavailable, was: $sentence", sentence.contains("unavailable", ignoreCase = true))
    }

    @Test
    fun testDestinationPoint_movesNorth80km() {
        // Covington, KY area: 39.10 N, 84.51 W. 80 km due north is
        // ~0.72 degrees of latitude, same longitude.
        val from = GeoPoint(39.10, -84.51)
        val dest = destinationPoint(from, 0.0, 80_000.0)
        assertEquals(39.82, dest.lat, 0.01)
        assertEquals(-84.51, dest.lon, 0.01)
        assertEquals(80_000.0, distanceMeters(from, dest), 1.0)
    }

    @Test
    fun testDestinationPoint_movesEast80km() {
        val from = GeoPoint(39.10, -84.51)
        val dest = destinationPoint(from, 90.0, 80_000.0)
        assertEquals(39.10, dest.lat, 0.01)
        assertTrue("East destination must be east of the start", dest.lon > -84.51)
        assertEquals(80_000.0, distanceMeters(from, dest), 1.0)
    }

    @Test
    fun testDestinationPoint_allEightBearingsAre80kmAway() {
        val from = GeoPoint(39.10, -84.51)
        for (bearing in listOf(0.0, 45.0, 90.0, 135.0, 180.0, 225.0, 270.0, 315.0)) {
            val dest = destinationPoint(from, bearing, 80_000.0)
            assertEquals("Bearing $bearing must land 80 km away", 80_000.0, distanceMeters(from, dest), 1.0)
        }
    }

    @Test
    fun testRegionalCompassLabel_eightPoints() {
        assertEquals("N", regionalCompassLabel(0.0))
        assertEquals("NE", regionalCompassLabel(45.0))
        assertEquals("E", regionalCompassLabel(90.0))
        assertEquals("SE", regionalCompassLabel(135.0))
        assertEquals("S", regionalCompassLabel(180.0))
        assertEquals("SW", regionalCompassLabel(225.0))
        assertEquals("W", regionalCompassLabel(270.0))
        assertEquals("NW", regionalCompassLabel(315.0))
        assertEquals("N", regionalCompassLabel(360.0))
    }

    @Test
    fun testShortMapLabel_dropsStateAndHyphenatedTail() {
        assertEquals("LEXINGTON", shortMapLabel("LEXINGTON-FAYETTE, KY"))
        assertEquals("SEVEN MILE", shortMapLabel("SEVEN MILE, OH"))
        assertEquals("CRITTENDEN", shortMapLabel("CRITTENDEN, KY"))
        assertEquals("BATESVILLE", shortMapLabel("BATESVILLE, IN"))
    }

    @Test
    fun testShortMapLabel_compassFallbackUnchanged() {
        assertEquals("NE", shortMapLabel("NE"))
        assertEquals("SW", shortMapLabel("SW"))
    }

    @Test
    fun testGibsTimestamp_backsOffSixtyMinutesThenRoundsDown() {
        // GIBS publishes GOES scans behind real time (GeoColor ~41-51 min,
        // Band13 ~21-31 min, measured 2026-11-09), so the latest 10-minute
        // boundary 404s. Back off 60 minutes first, then round down.
        assertEquals("2026-11-09T11:40:00Z", gibsTimestamp(Instant.parse("2026-11-09T12:43:27Z")))
        assertEquals("2026-11-09T11:40:00Z", gibsTimestamp(Instant.parse("2026-11-09T12:40:00Z")))
        assertEquals("2026-11-09T11:30:00Z", gibsTimestamp(Instant.parse("2026-11-09T12:39:59Z")))
        assertEquals("2026-11-08T23:00:00Z", gibsTimestamp(Instant.parse("2026-11-09T00:04:59Z")))
    }

    @Test
    fun testMapPirateWeatherMinutely_buildsSixtyPointsFromAnHour() {
        // Pirate Weather returns 60 minutes of 1-minute points; the
        // minute-cast takes them as-is (dry, then a rain band).
        val now = Instant.parse("2026-11-09T12:00:00Z")
        val zone = ZoneId.of("America/New_York")
        val points = (0 until 60).map { m ->
            val mm = if (m >= 20 && m < 40) 2.5 else 0.0
            val prob = if (m >= 20 && m < 40) 80 else 0
            PirateWeatherMinutePoint(now.plusSeconds(m.toLong() * 60), mm, prob)
        }
        val (minutely, sentence) = WeatherMappers.mapPirateWeatherMinutely(points, now, zone)
        assertEquals(60, minutely.size)
        assertEquals(0.0, minutely[0].mmPerHour, 0.001)
        assertEquals(2.5, minutely[25].mmPerHour, 0.001)
        assertEquals(80, minutely[25].probabilityPct)
        assertEquals(0.0, minutely[50].mmPerHour, 0.001)
        assertTrue("Sentence must describe the rain", sentence.contains("rain", ignoreCase = true))
    }

    @Test
    fun testMapPirateWeatherMinutely_emptyListIsUnavailable() {
        val now = Instant.parse("2026-11-09T12:00:00Z")
        val (minutely, sentence) = WeatherMappers.mapPirateWeatherMinutely(
            emptyList(), now, ZoneId.of("America/New_York")
        )
        assertTrue(minutely.isEmpty())
        assertTrue(sentence.contains("unavailable", ignoreCase = true))
    }

    @Test
    fun testMapPirateWeatherMinutely_minutesBeyondTheHourAreIgnored() {
        // A rain point at minute 120 must not leak into the 60-minute window.
        val now = Instant.parse("2026-11-09T12:00:00Z")
        val points = listOf(
            PirateWeatherMinutePoint(now, 0.0, 0),
            PirateWeatherMinutePoint(now.plusSeconds(120 * 60), 5.0, 100)
        )
        val (minutely, _) = WeatherMappers.mapPirateWeatherMinutely(
            points, now, ZoneId.of("America/New_York")
        )
        assertEquals(60, minutely.size)
        assertEquals(0.0, minutely[59].mmPerHour, 0.001)
    }

    @Test
    fun testMapPirateWeatherMinutely_allZeroIsNoRainNotACrash() {
        // A full hour of zero intensity: a 60-point curve of zeros and a
        // sentence that says no precipitation, never an invented rate.
        val now = Instant.parse("2026-11-09T12:00:00Z")
        val zone = ZoneId.of("America/New_York")
        val points = (0 until 60).map { m ->
            PirateWeatherMinutePoint(now.plusSeconds(m.toLong() * 60), 0.0, 0)
        }
        val (minutely, sentence) = WeatherMappers.mapPirateWeatherMinutely(points, now, zone)
        assertEquals(60, minutely.size)
        assertTrue(minutely.all { it.mmPerHour == 0.0 })
        assertTrue("Sentence must say no precipitation", sentence.contains("No precipitation", ignoreCase = true))
    }

    @Test
    fun testResolveLocationPermission_fineGrantsHighAccuracy() {
        val outcome = WeatherMappers.resolveLocationPermission(
            fineGranted = true, coarseGranted = true
        )
        assertTrue(outcome.granted)
        assertTrue(outcome.highAccuracy)
    }

    @Test
    fun testResolveLocationPermission_coarseOnlyGrantsBalanced() {
        // Approximate-only grant: location still works, just not precise.
        val outcome = WeatherMappers.resolveLocationPermission(
            fineGranted = false, coarseGranted = true
        )
        assertTrue(outcome.granted)
        assertTrue("Coarse-only must not claim high accuracy", !outcome.highAccuracy)
    }

    @Test
    fun testResolveLocationPermission_neitherGrantsNothing() {
        val outcome = WeatherMappers.resolveLocationPermission(
            fineGranted = false, coarseGranted = false
        )
        assertTrue(!outcome.granted)
        assertTrue(!outcome.highAccuracy)
    }

    @Test
    fun testStableAlertId_sameInputsSameId() {
        val effective = Instant.parse("2026-11-09T12:00:00Z")
        val first = stableAlertId("Tornado Warning", "Boone County", effective)
        val second = stableAlertId("Tornado Warning", "Boone County", effective)
        assertEquals("A refetch must produce the same id", first, second)
        assertTrue("Derived ids carry the alert_ prefix", first.startsWith("alert_"))
    }

    @Test
    fun testStableAlertId_differentFieldsDifferentIds() {
        val effective = Instant.parse("2026-11-09T12:00:00Z")
        val base = stableAlertId("Tornado Warning", "Boone County", effective)
        assertTrue("Different event", base != stableAlertId("Severe Thunderstorm Warning", "Boone County", effective))
        assertTrue("Different area", base != stableAlertId("Tornado Warning", "Kenton County", effective))
        assertTrue("Different effective time", base != stableAlertId("Tornado Warning", "Boone County", Instant.parse("2026-11-09T13:00:00Z")))
        assertTrue("Null fields still produce a stable id", stableAlertId(null, null, effective) == stableAlertId(null, null, effective))
    }

    @Test
    fun testFillDailyHighs_fillsTodayNullHighFromOpenMeteo() {
        // Evening case: NWS gave today only a nighttime period, so
        // highC is null but lowC is set. Open-Meteo has the day's
        // true max — it must fill the high, and leave the low alone.
        val today = LocalDate.of(2026, 11, 9)
        val nextDay = LocalDate.of(2026, 11, 10)
        val nws = listOf(
            DailyPoint(today, null, 5.6, 20, WeatherCondition.ClearNight, "Clear", null),
            DailyPoint(nextDay, 12.0, 3.0, 10, WeatherCondition.ClearDay, "Sunny", null)
        )
        val om = listOf(
            DailyPoint(today, 11.1, 5.0, 20, WeatherCondition.ClearDay, "Clear", 2.0),
            DailyPoint(nextDay, 12.0, 3.0, 10, WeatherCondition.ClearDay, "Sunny", 1.5)
        )
        val filled = fillDailyHighs(nws, om)
        assertEquals(11.1, filled[0].highC!!, 0.001)
        assertEquals(5.6, filled[0].lowC!!, 0.001)
        // Next day already had both values: untouched.
        assertEquals(12.0, filled[1].highC!!, 0.001)
        assertEquals(3.0, filled[1].lowC!!, 0.001)
    }

    @Test
    fun testFillDailyHighs_completeListReturnedUnchanged() {
        val today = LocalDate.of(2026, 11, 9)
        val nws = listOf(
            DailyPoint(today, 11.1, 5.6, 20, WeatherCondition.ClearDay, "Clear", null)
        )
        val om = listOf(
            DailyPoint(today, 12.0, 4.0, 20, WeatherCondition.ClearDay, "Clear", 2.0)
        )
        val filled = fillDailyHighs(nws, om)
        assertEquals(11.1, filled[0].highC!!, 0.001)
        assertEquals(5.6, filled[0].lowC!!, 0.001)
    }

    @Test
    fun testFillDailyHighs_dateMissingFromOpenMeteoLeftAlone() {
        val today = LocalDate.of(2026, 11, 9)
        val nws = listOf(
            DailyPoint(today, null, 5.6, 20, WeatherCondition.ClearNight, "Clear", null)
        )
        val filled = fillDailyHighs(nws, emptyList())
        assertNull(filled[0].highC)
        assertEquals(5.6, filled[0].lowC!!, 0.001)
    }

    @Test
    fun testDropPastDailyDays_dropsYesterdayKeepsTodayAndFuture() {
        // The midnight case: the overnight period that started last
        // evening is still the first bucket, so yesterday must go
        // and the real today becomes the first row.
        val yesterday = LocalDate.of(2026, 11, 15)
        val today = LocalDate.of(2026, 11, 16)
        val tomorrow = LocalDate.of(2026, 11, 17)
        val days = listOf(
            DailyPoint(yesterday, null, 1.1, 10, WeatherCondition.ClearNight, "Clear", null),
            DailyPoint(today, 12.0, 1.1, 10, WeatherCondition.ClearDay, "Sunny", null),
            DailyPoint(tomorrow, 13.0, 2.0, 10, WeatherCondition.ClearDay, "Sunny", null)
        )
        val kept = dropPastDailyDays(days, today)
        assertEquals(2, kept.size)
        assertEquals(today, kept[0].date)
        assertEquals(tomorrow, kept[1].date)
    }

    @Test
    fun testDropPastDailyDays_todayNightOnlyBucketIsKept() {
        // Today has only a nighttime period so far — low present, high
        // null. The bucket must survive: the hero shows "H: --" for
        // it, and it is the missing high that must never be invented.
        val today = LocalDate.of(2026, 11, 16)
        val days = listOf(
            DailyPoint(today, null, 1.1, 10, WeatherCondition.ClearNight, "Clear", null)
        )
        val kept = dropPastDailyDays(days, today)
        assertEquals(1, kept.size)
        assertNull(kept[0].highC)
        assertEquals(1.1, kept[0].lowC!!, 0.001)
    }

    @Test
    fun testDropPastDailyDays_emptyListStaysEmpty() {
        assertTrue(dropPastDailyDays(emptyList(), LocalDate.of(2026, 11, 16)).isEmpty())
    }

    @Test
    fun testDropPastDailyDays_placeZoneDateDropsWhatDeviceDateWouldKeep() {
        // 2026-11-16T02:00Z is still Nov 15 in New York but already
        // Nov 16 in Kiritimati (UTC+14). A bucket dated Nov 15 is
        // "today" on a New York device clock and "yesterday" at the
        // Kiritimati place — the filter must be fed the PLACE zone's
        // date, so it drops it. This pins the caller's contract: the
        // helper compares against the date it is given, never the
        // device clock.
        val instant = Instant.parse("2026-11-16T02:00:00Z")
        val deviceDate = instant.atZone(ZoneId.of("America/New_York")).toLocalDate()
        val placeDate = instant.atZone(ZoneId.of("Pacific/Kiritimati")).toLocalDate()
        assertEquals(LocalDate.of(2026, 11, 15), deviceDate)
        assertEquals(LocalDate.of(2026, 11, 16), placeDate)
        val days = listOf(
            DailyPoint(deviceDate, null, 1.1, 10, WeatherCondition.ClearNight, "Clear", null)
        )
        assertEquals(1, dropPastDailyDays(days, deviceDate).size)
        assertEquals(0, dropPastDailyDays(days, placeDate).size)
    }

    @Test
    fun testPressureDescriptor_bands() {
        assertEquals("HIGH PRESSURE", pressureDescriptor(102200.0))
        assertEquals("HIGH PRESSURE", pressureDescriptor(103000.0))
        assertEquals("NEAR AVERAGE", pressureDescriptor(101300.0))
        assertEquals("NEAR AVERAGE", pressureDescriptor(100500.0))
        assertEquals("LOW PRESSURE", pressureDescriptor(100400.0))
        assertEquals("LOW PRESSURE", pressureDescriptor(99000.0))
        assertNull(pressureDescriptor(null))
    }

    @Test
    fun testVisibilityDescriptor_bands() {
        assertEquals("EXCELLENT", visibilityDescriptor(16000.0))
        assertEquals("EXCELLENT", visibilityDescriptor(10000.0))
        assertEquals("GOOD", visibilityDescriptor(8000.0))
        assertEquals("GOOD", visibilityDescriptor(4000.0))
        assertEquals("MODERATE", visibilityDescriptor(2000.0))
        assertEquals("MODERATE", visibilityDescriptor(1000.0))
        assertEquals("POOR", visibilityDescriptor(500.0))
        assertNull(visibilityDescriptor(null))
    }

    @Test
    fun testFillDailyPrecipAndExtend_fillsSumsAndExtendsTo14() {
        // NWS covers 7 days (no sums); Open-Meteo covers 15 (with sums).
        // The NWS rows must gain their sums, and days 8-14 must appear (capped at 14).
        val base = LocalDate.of(2026, 11, 9)
        val nws = (0 until 7).map { d ->
            DailyPoint(base.plusDays(d.toLong()), 10.0, 2.0, 10, WeatherCondition.ClearDay, "Clear", null)
        }
        val om = (0 until 15).map { d ->
            DailyPoint(
                base.plusDays(d.toLong()), 10.0, 2.0, 10, WeatherCondition.ClearDay, "Clear", 2.0,
                precipSumMm = 1.5 + d, snowfallSumCm = if (d == 3) 2.5 else null
            )
        }
        val merged = fillDailyPrecipAndExtend(nws, om)
        assertEquals(14, merged.size)
        // First 7 rows kept their NWS highs but gained OM sums.
        assertEquals(1.5, merged[0].precipSumMm!!, 0.001)
        assertEquals(2.5, merged[3].snowfallSumCm!!, 0.001)
        // Days 8-14 came from Open-Meteo whole.
        assertEquals(base.plusDays(10), merged[10].date)
        assertEquals(11.5, merged[10].precipSumMm!!, 0.001)
    }

    @Test
    fun testFillDailyPrecipAndExtend_emptyNwsReturnsOpenMeteo() {
        val base = LocalDate.of(2026, 11, 9)
        val om = (0 until 15).map { d ->
            DailyPoint(base.plusDays(d.toLong()), 10.0, 2.0, 10, WeatherCondition.ClearDay, "Clear", 2.0, 1.0, null)
        }
        val merged = fillDailyPrecipAndExtend(emptyList(), om)
        assertEquals(14, merged.size)
        assertEquals(1.0, merged[0].precipSumMm!!, 0.001)
    }

    @Test
    fun testFormatSnowfall_metricAndImperial() {
        val metric = UnitFormatter(useMetric = true)
        assertEquals("2.5 cm", metric.formatSnowfall(2.5))
        assertEquals("0 cm", metric.formatSnowfall(null))
        assertEquals("0 cm", metric.formatSnowfall(0.0))
        val imperial = UnitFormatter(useMetric = false)
        // 2.5 cm = 0.98 in.
        assertEquals("0.98 in", imperial.formatSnowfall(2.5))
        assertEquals("0 in", imperial.formatSnowfall(null))
    }

    // --- AUDIT5 L-1: cache restore must recompute moonrise/moonset. ---
    // LunarCalculator.calculate() on its own leaves both null; only
    // calculateRiseSet() fills them. The repository's parseCacheToState
    // now calls calculateRiseSet with the cached date/place, mirroring
    // the fresh path — these tests pin the two halves of that contract.

    @Test
    fun testLunarCalculator_calculateLeavesMoonriseMoonsetNull() {
        val lunar = LunarCalculator.calculate(Instant.parse("2026-11-08T12:00:00Z"))
        assertNull("calculate() alone must not invent rise/set times", lunar.moonrise)
        assertNull("calculate() alone must not invent rise/set times", lunar.moonset)
    }

    @Test
    fun testLunarCalculator_riseSetRecomputeForCacheRestore() {
        // The exact recompute parseCacheToState performs for a cached
        // state: today's date in the place zone, at the place coords.
        val zone = ZoneId.of("America/New_York")
        val now = Instant.parse("2026-11-08T12:00:00Z")
        val (rise, set) = LunarCalculator.calculateRiseSet(
            now.atZone(zone).toLocalDate(), zone, 38.77, -84.56
        )
        assertNotNull("Moonrise must be recomputable on cache restore", rise)
        assertNotNull("Moonset must be recomputable on cache restore", set)
        assertTrue("Moonrise should precede moonset", rise!!.isBefore(set))
        // And the copy the restore builds from them keeps both.
        val restored = LunarCalculator.calculate(now).copy(moonrise = rise, moonset = set)
        assertEquals(rise, restored.moonrise)
        assertEquals(set, restored.moonset)
    }

    // --- AUDIT5 L-2: hourly lists start at the current hour. ---
    // The repository's hourlyCutoff() is `now` truncated to the hour in
    // the place's zone. These tests pin the cutoff arithmetic it applies
    // (the parsers themselves are covered by WeatherRepositoryAudit5Test
    // in CI): an entry 59 minutes ago falls before the cutoff, an entry
    // at the current hour does not.

    @Test
    fun testHourlyCutoffRule_wholeHourZone() {
        val zone = ZoneId.of("America/New_York")
        val now = Instant.parse("2026-11-13T14:37:00Z") // 09:37 EST
        val cutoff = now.atZone(zone).truncatedTo(ChronoUnit.HOURS).toInstant()
        assertEquals(Instant.parse("2026-11-13T14:00:00Z"), cutoff)
        val fiftyNineMinAgo = Instant.parse("2026-11-13T13:38:00Z")
        assertTrue("Entry 59 min ago must be dropped", fiftyNineMinAgo.isBefore(cutoff))
        val currentHour = Instant.parse("2026-11-13T14:00:00Z")
        assertTrue("Entry at the current hour must be kept", !currentHour.isBefore(cutoff))
    }

    @Test
    fun testHourlyCutoffRule_halfHourZone() {
        // Asia/Kolkata is UTC+5:30, so the local hour starts on the UTC
        // half-hour. A UTC truncation would cut at 10:00Z and keep the
        // previous local hour's 09:00Z entry; the zone truncation cuts
        // at 09:30Z and drops it.
        val zone = ZoneId.of("Asia/Kolkata")
        val now = Instant.parse("2026-11-13T10:07:00Z") // 15:37 IST
        val cutoff = now.atZone(zone).truncatedTo(ChronoUnit.HOURS).toInstant()
        assertEquals(Instant.parse("2026-11-13T09:30:00Z"), cutoff)
        assertEquals(
            "UTC truncation would give the wrong cutoff here",
            Instant.parse("2026-11-13T10:00:00Z"), now.truncatedTo(ChronoUnit.HOURS)
        )
        val previousLocalHour = Instant.parse("2026-11-13T09:00:00Z") // 14:30 IST
        assertTrue("Previous local hour entry must be dropped", previousLocalHour.isBefore(cutoff))
        val currentHour = Instant.parse("2026-11-13T10:00:00Z") // 15:30 IST
        assertTrue("Current local hour entry must be kept", !currentHour.isBefore(cutoff))
    }

    // --- AUDIT5 L-3: a daily bucket with no daytime period is Unknown. ---
    // Unknown renders as "Fair" (not an invented "Clear") and both icon
    // mappings cover it, so a night-only day cannot crash the UI.

    @Test
    fun testWeatherConditionUnknown_rendersAsFairNotClear() {
        assertEquals("Fair", WeatherCondition.Unknown.displayName)
        assertTrue("Unknown must be distinct from ClearDay", WeatherCondition.Unknown != WeatherCondition.ClearDay)
    }

    @Test
    fun testWeatherConditionUnknown_widgetIcon() {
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
}
