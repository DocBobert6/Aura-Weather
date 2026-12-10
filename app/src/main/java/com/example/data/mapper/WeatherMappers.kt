package com.example.data.mapper

import com.example.domain.model.AirQuality
import com.example.domain.model.DailyPoint
import com.example.domain.model.AlertSeverity
import com.example.domain.model.GeoPoint
import com.example.domain.model.HourlyPoint
import com.example.domain.model.HourlySource
import com.example.domain.model.MinutePrecip
import com.example.domain.model.WeatherAlert
import com.example.domain.model.WeatherCondition
import com.example.domain.astro.SolarCalculator
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.security.MessageDigest
import kotlin.math.roundToInt

/**
 * Open-Meteo is requested with timezone=UTC, so every timestamp it returns
 * ("2026-11-07T19:00") is a UTC wall time. Parse it as UTC — never append
 * "Z" to a local time and never interpret it in a hardcoded zone.
 */
fun parseOpenMeteoUtcInstant(timeStr: String): Instant? =
    runCatching { LocalDateTime.parse(timeStr).toInstant(ZoneOffset.UTC) }.getOrNull()

/** Day/night for one exact instant at a place (solar position, place zone). */
fun isDaytimeAt(point: GeoPoint, instant: Instant, zoneId: ZoneId): Boolean =
    SolarCalculator.calculate(point, instant, zoneId).isDaytime

/** Great-circle distance in metres (haversine). Used to dedupe places: a
 * "new" place within 500 m of a saved one is the same place. */
fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
    val earthRadiusM = 6_371_000.0
    val dLat = Math.toRadians(b.lat - a.lat)
    val dLon = Math.toRadians(b.lon - a.lon)
    val lat1 = Math.toRadians(a.lat)
    val lat2 = Math.toRadians(b.lat)
    val h = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
        Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLon / 2) * Math.sin(dLon / 2)
    return 2 * earthRadiusM * Math.asin(Math.sqrt(h.coerceIn(0.0, 1.0)))
}

/**
 * Great-circle destination point (R5): the point [distanceMeters] away
 * from [from] along [bearingDeg] (0 = north, clockwise). Used to place
 * the regional map's neighbour points at fixed compass bearings.
 */
fun destinationPoint(from: GeoPoint, bearingDeg: Double, distanceMeters: Double): GeoPoint {
    val earthRadiusM = 6_371_000.0
    val angular = distanceMeters / earthRadiusM
    val bearing = Math.toRadians(bearingDeg)
    val lat1 = Math.toRadians(from.lat)
    val lon1 = Math.toRadians(from.lon)
    val lat2 = Math.asin(
        Math.sin(lat1) * Math.cos(angular) +
            Math.cos(lat1) * Math.sin(angular) * Math.cos(bearing)
    )
    val lon2 = lon1 + Math.atan2(
        Math.sin(bearing) * Math.sin(angular) * Math.cos(lat1),
        Math.cos(angular) - Math.sin(lat1) * Math.sin(lat2)
    )
    return GeoPoint(Math.toDegrees(lat2), Math.toDegrees(lon2))
}

/** 8-point compass label for a bearing in degrees (0 = N). R5 fallback
 * label for a neighbour point whose city name is unavailable. */
fun regionalCompassLabel(bearingDeg: Double): String {
    val points = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val idx = ((bearingDeg % 360.0 + 360.0) % 360.0 / 45.0).roundToInt() % 8
    return points[idx]
}

/** Short display label for a regional-map point (audit fix C): drop the
 * ", ST" suffix and, for hyphenated city names, keep the first part, so
 * "LEXINGTON-FAYETTE, KY" -> "LEXINGTON" and "SEVEN MILE, OH" ->
 * "SEVEN MILE". The full "CITY, ST" label is unchanged everywhere else;
 * this only shortens the map overlay so it cannot collide with the
 * map's own place names. Compass fallback labels pass through
 * unchanged. */
fun shortMapLabel(label: String): String {
    val city = label.substringBefore(",").trim()
    val first = city.substringBefore("-").trim()
    return first.ifEmpty { city }
}

/** GIBS satellite timestamp (audit fix E, backoff added in the
 * post-Phase-3 batch): the full UTC time of a GOES scan GIBS has
 * actually published, as ISO-8601 ("2026-11-09T11:40:00Z").
 * GIBS resolves a date-only time to 00:00 UTC (7 PM EST the prior
 * evening), so a date-only value shows a nighttime city-lights image
 * at noon. Rounding down to the latest 10-minute boundary is not
 * enough on its own: GIBS publishes GOES scans behind real time
 * (measured 2026-11-09, GeoColor lags ~41-51 min and Band13
 * ~21-31 min), so the latest boundary 404s. Back off 60 minutes
 * first, then round down, so the timestamp lands on a scan GIBS
 * has actually published. A ~1-hour-old image beats a blank map. */
fun gibsTimestamp(now: java.time.Instant): String {
    val backedOff = now.epochSecond - 3600
    val rounded = backedOff - (backedOff % 600)
    return java.time.Instant.ofEpochSecond(rounded).toString()
}

/**
 * Stable id for an NWS alert that arrives without one (3.1 prerequisite).
 * The old fallback minted "alert_${System.currentTimeMillis()}", so two
 * alerts in the same millisecond shared an id and a refetch minted a new
 * one — dedupe-by-id could never work. This is a SHA-256 of the alert's
 * own fields (event + area + effective time), so the same alert always
 * produces the same id across refetches, and two different alerts
 * produce different ones. It is a derived identifier, not invented data:
 * every input is a real field from the feed.
 */
fun stableAlertId(event: String?, areaDesc: String?, effective: Instant): String {
    val input = "${event ?: ""}|${areaDesc ?: ""}|$effective"
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(input.toByteArray(Charsets.UTF_8))
    val hex = digest.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    return "alert_$hex"
}

/**
 * Fills null daily highs/lows from Open-Meteo's daily max/min, by date.
 *
 * The NWS daily path builds each day's high from that day's DAYTIME
 * forecast period and its low from the NIGHTTIME period. Once the
 * daytime period ends (an evening refresh), today's bucket only gets a
 * nighttime period, so highC is null and the outlook shows "HI --"
 * for today even though the day's high is known. Open-Meteo's
 * temperature_2m_max/min is the day's true high/low, so it fills the
 * gap. Days that already have both values, and dates Open-Meteo does
 * not cover, are returned untouched.
 *
 * The hourly list cannot do this: it starts at the current hour, so
 * its max would be the overnight temperature, not the daytime high.
 */
fun fillDailyHighs(
    daily: List<DailyPoint>,
    openMeteoDaily: List<DailyPoint>
): List<DailyPoint> {
    if (daily.isEmpty() || openMeteoDaily.isEmpty()) return daily
    if (daily.all { it.highC != null && it.lowC != null }) return daily
    val byDate = openMeteoDaily.associateBy { it.date }
    return daily.map { pt ->
        val om = byDate[pt.date]
        if (om == null) pt
        else pt.copy(highC = pt.highC ?: om.highC, lowC = pt.lowC ?: om.lowC)
    }
}

/**
 * Drops daily buckets dated before [today]. The overnight NWS period
 * that started last evening is still the first bucket after midnight,
 * its daytime period long gone, so without this the outlook labels
 * yesterday "TODAY" and shows "HI --" for it while the real today sits
 * one row down labelled with tomorrow's name. [today] is the PLACE's
 * local date, never the device date: the daily dates are in the place
 * zone, and a place hours ahead of the device is already on its
 * tomorrow. A today bucket with only a nighttime period is KEPT (low
 * present, high null) — the hero then shows "H: --", never an
 * invented high.
 */
fun dropPastDailyDays(days: List<DailyPoint>, today: LocalDate): List<DailyPoint> =
    days.filter { !it.date.isBefore(today) }

/**
 * Fills null daily precip/snow sums from Open-Meteo by date, and
 * extends the list with Open-Meteo-only dates up to [maxDays].
 *
 * NWS forecast periods cover ~7 days, so an NWS-first daily list
 * stops there. Open-Meteo provides up to 16 days: its rows for dates
 * the NWS list does not cover (days 8-14) are appended, and the NWS
 * rows get their precipitation_sum / snowfall_sum from the matching
 * Open-Meteo row. Rows already carrying sums, and dates Open-Meteo
 * does not cover, are untouched. The result is sorted by date.
 */
fun fillDailyPrecipAndExtend(
    daily: List<DailyPoint>,
    openMeteoDaily: List<DailyPoint>,
    maxDays: Int = 14
): List<DailyPoint> {
    if (daily.isEmpty()) return openMeteoDaily.take(maxDays)
    if (openMeteoDaily.isEmpty()) return daily.take(maxDays)
    val byDate = openMeteoDaily.associateBy { it.date }
    val filled = daily.map { pt ->
        val om = byDate[pt.date]
        if (om == null) pt
        else pt.copy(
            precipSumMm = pt.precipSumMm ?: om.precipSumMm,
            snowfallSumCm = pt.snowfallSumCm ?: om.snowfallSumCm
        )
    }
    val existingDates = filled.map { it.date }.toSet()
    val extra = openMeteoDaily.filter { it.date !in existingDates }
    return (filled + extra).sortedBy { it.date }.take(maxDays)
}

/**
 * Pressure in hPa -> a short all-caps descriptor, the same pattern the
 * pressure card already shows ("NEAR AVERAGE"). Bands: >= 1022 hPa
 * high, >= 1005 near average, below that low. A null reading is
 * unknown, not a descriptor.
 */
fun pressureDescriptor(pressurePa: Double?): String? {
    val hpa = pressurePa?.div(100.0) ?: return null
    return when {
        hpa >= 1022.0 -> "HIGH PRESSURE"
        hpa >= 1005.0 -> "NEAR AVERAGE"
        else -> "LOW PRESSURE"
    }
}

/**
 * Visibility in metres -> a short all-caps descriptor. Bands:
 * >= 10 km excellent, >= 4 km good, >= 1 km moderate, below that
 * poor. A null reading is unknown, not a descriptor.
 */
fun visibilityDescriptor(visibilityM: Double?): String? {
    val m = visibilityM ?: return null
    return when {
        m >= 10000.0 -> "EXCELLENT"
        m >= 4000.0 -> "GOOD"
        m >= 1000.0 -> "MODERATE"
        else -> "POOR"
    }
}

/** One Pirate Weather minutely data point, stripped to what the
 * minute-cast mapping needs (time + intensity + probability). The
 * Retrofit model (PirateWeatherMinuteData, Moshi-annotated) lives in
 * data.api and cannot be compiled into the pure tests (no Moshi jar
 * on that classpath), so the repository converts to this plain type
 * first. Pirate Weather time is a UNIX epoch-seconds value; the
 * repository converts it to an Instant. Probability is a 0-1
 * fraction; the repository converts it to a 0-100 percent before
 * building this. */
data class PirateWeatherMinutePoint(
    val time: Instant,
    val mmPerHour: Double?,
    val probabilityPct: Int?
)

object WeatherMappers {

    fun mapWmoCodeToCondition(code: Int?, isDaytime: Boolean = true): WeatherCondition {
        if (code == null) return if (isDaytime) WeatherCondition.ClearDay else WeatherCondition.ClearNight
        return when (code) {
            0 -> if (isDaytime) WeatherCondition.ClearDay else WeatherCondition.ClearNight
            1, 2 -> if (isDaytime) WeatherCondition.PartlyCloudyDay else WeatherCondition.PartlyCloudyNight
            3 -> WeatherCondition.Cloudy
            45, 48 -> WeatherCondition.Fog
            51, 53, 55 -> WeatherCondition.Drizzle
            56, 57 -> WeatherCondition.FreezingRain
            61, 63 -> WeatherCondition.Rain
            65 -> WeatherCondition.HeavyRain
            66, 67 -> WeatherCondition.FreezingRain
            71, 73, 75, 77 -> WeatherCondition.Snow
            80, 81 -> WeatherCondition.Rain
            82 -> WeatherCondition.HeavyRain
            85, 86 -> WeatherCondition.Snow
            95, 96, 99 -> WeatherCondition.Thunderstorm
            else -> if (isDaytime) WeatherCondition.ClearDay else WeatherCondition.ClearNight
        }
    }

    fun mapNwsTextToCondition(text: String?, isDaytime: Boolean = true): WeatherCondition {
        val lower = text?.lowercase(Locale.ROOT) ?: ""
        return when {
            lower.contains("thunder") || lower.contains("t-storm") -> WeatherCondition.Thunderstorm
            lower.contains("heavy rain") || lower.contains("downpour") -> WeatherCondition.HeavyRain
            // Freezing rain MUST be checked before plain rain ("Freezing
            // Rain" contains "rain"), and snow before showers ("Snow
            // Showers" contains "showers") — otherwise NWS text could
            // never yield FreezingRain or Snow, and the snowflake glyph
            // (widget-audit item 7c) would be unreachable from this
            // source. "Rain and Snow" reads as Snow: the more severe
            // condition wins.
            lower.contains("freezing rain") || lower.contains("freezing drizzle") -> WeatherCondition.FreezingRain
            lower.contains("snow") || lower.contains("flurries") || lower.contains("blizzard") -> WeatherCondition.Snow
            lower.contains("sleet") || lower.contains("ice pellets") -> WeatherCondition.Sleet
            lower.contains("rain") || lower.contains("showers") -> WeatherCondition.Rain
            lower.contains("drizzle") || lower.contains("sprinkles") -> WeatherCondition.Drizzle
            lower.contains("fog") || lower.contains("mist") -> WeatherCondition.Fog
            lower.contains("haze") || lower.contains("smoke") -> WeatherCondition.Haze
            lower.contains("wind") || lower.contains("breezy") -> WeatherCondition.Windy
            // "Partly" MUST be checked before "cloudy"/"overcast": "Partly
            // Cloudy" contains "cloudy", and the old order mapped it to
            // Cloudy — so the 48h strip showed a plain overcast-cloud icon
            // at 2 AM on 2026-11-16 for an NWS "Partly Cloudy" hour (live
            // probe: ILN hourly 02:00 "Partly Cloudy"; OM WMO code 0,
            // cloud 1%). "Mostly Cloudy" has no "partly" and still maps
            // to Cloudy, which is the honest reading of mostly-cloudy.
            // Audit #4 item E (2026-11-28): the 18:00 strip cell showed
            // a partly-night glyph while a later NWS probe said "Mostly
            // Cloudy" — this text cannot produce that glyph (it maps to
            // Cloudy here), so the app held different data for the hour
            // (an older NWS vintage, or an OM-fallback WMO 1/2), not a
            // mapping error. Pinned in WidgetAudit4ItemETest.
            lower.contains("partly") -> if (isDaytime) WeatherCondition.PartlyCloudyDay else WeatherCondition.PartlyCloudyNight
            lower.contains("overcast") || lower.contains("cloudy") -> WeatherCondition.Cloudy
            lower.contains("sunny") || lower.contains("clear") || lower.contains("fair") ->
                if (isDaytime) WeatherCondition.ClearDay else WeatherCondition.ClearNight
            else -> if (isDaytime) WeatherCondition.ClearDay else WeatherCondition.ClearNight
        }
    }

    /**
     * The in-app strip icon's name for a (condition, isDaytime) pair
     * (widget-audit diagnostic, Worker E). A pure mirror of
     * `getWeatherIcon` in HomeScreen.kt — same branches, same day/night
     * splits — so the repository can log which icon a strip cell will
     * draw without pulling Compose into the data layer. If a branch is
     * added or changed in `getWeatherIcon`, change this one too (and
     * vice versa); HourlyCellDiagnosticTest pins every branch.
     * The names are the WS4000 vector names (Build 1, v0.5.0):
     * in-app art moved to the illustrated set, while the widget
     * drawables still carry the old artwork names until the widget
     * move lands — so this mirror no longer agrees with
     * `conditionToWidgetIcon` (WidgetState.kt) name-for-name. That
     * agreement is re-established when the widgets move to the new
     * glyphs; the widget's own agreement test
     * (testWidgetSelectionAgreesWithAppForEveryConditionDayAndNight)
     * checks the widget side only and is unaffected.
     * The widget strip maps the same pair through `conditionToWidgetIcon`
     * (WidgetState.kt). The log names the in-app icon: the reported
     * 2 AM / 3 AM plain-cloud cells are in the app's 48h strip.
     */
    fun hourlyCellIconName(condition: WeatherCondition, isDaytime: Boolean = true): String =
        when (condition) {
            WeatherCondition.ClearDay -> if (isDaytime) "Ws4000Sun" else "Ws4000Moon"
            WeatherCondition.ClearNight -> "Ws4000Moon"
            WeatherCondition.PartlyCloudyDay,
            WeatherCondition.PartlyCloudyNight -> if (isDaytime) "Ws4000PartlyDay" else "Ws4000PartlyNight"
            WeatherCondition.Cloudy -> "Ws4000Cloud"
            WeatherCondition.Fog, WeatherCondition.Haze -> "Ws4000Fog"
            WeatherCondition.Drizzle, WeatherCondition.Rain, WeatherCondition.HeavyRain -> "Ws4000Rain"
            WeatherCondition.Thunderstorm -> "Ws4000Thunderstorm"
            WeatherCondition.Snow, WeatherCondition.Sleet, WeatherCondition.FreezingRain -> "Ws4000Snow"
            WeatherCondition.Windy -> "Ws4000Wind"
            WeatherCondition.Unknown -> if (isDaytime) "Ws4000Sun" else "Ws4000NightsStay"
        }

    /**
     * One log line per hourly strip cell (widget-audit diagnostic,
     * Worker E): the hour in the place zone, which source fed the cell,
     * the WMO code the app actually holds for it (or the raw NWS text —
     * NWS has no WMO code), the mapped condition, and the icon the strip
     * will draw. The WMO / raw fields are data-driven, never invented:
     * `wmo=<code>` only when a code is held, `raw="..."` only when NWS
     * text is held, so a cell with neither reads `wmo=n/a` and a cell
     * with no recorded source reads `source=UNKNOWN`.
     * Example (NWS): `hourly cell hour=2026-11-17 02:00 source=NWS
     * wmo=n/a raw="Partly Cloudy" condition=PartlyCloudyNight
     * icon=Ws4000PartlyNight`
     * Example (OM): `hourly cell hour=2026-11-17 02:00 source=OpenMeteo
     * wmo=0 condition=ClearNight icon=Ws4000Moon`
     */
    fun hourlyCellDiagnostic(point: HourlyPoint, zoneId: ZoneId): String {
        val hour = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .withZone(zoneId).format(point.time)
        val source = when (point.source) {
            HourlySource.Nws -> "NWS"
            HourlySource.OpenMeteo -> "OpenMeteo"
            HourlySource.Unknown -> "UNKNOWN"
        }
        val wmo = point.wmoCode?.let { "wmo=$it" } ?: "wmo=n/a"
        val raw = point.rawShortForecast?.let { " raw=\"$it\"" } ?: ""
        return "hourly cell hour=$hour source=$source $wmo$raw " +
            "condition=${point.condition} icon=${hourlyCellIconName(point.condition, point.isDaytime)}"
    }

    /**
     * The daily row's single display condition (widget-audit item 7b).
     * The pop override and the row's text AND icon share this one value,
     * so a row can never say one thing and show another: pop >= 50
     * reads Rain in both, a moderate chance on a clear day/night reads
     * Partly Cloudy in both. The override is day/night-aware — the old
     * inline version always emitted the DAY variant, so a TODAY row at
     * night showed a day condition behind a night glyph. Anything else
     * passes through unchanged.
     */
    fun dailyDisplayCondition(condition: WeatherCondition, popPct: Int, isDaytime: Boolean): WeatherCondition = when {
        popPct >= 50 -> WeatherCondition.Rain
        popPct >= 30 && (condition == WeatherCondition.ClearDay || condition == WeatherCondition.ClearNight) ->
            if (isDaytime) WeatherCondition.PartlyCloudyDay else WeatherCondition.PartlyCloudyNight
        else -> condition
    }

    /**
     * Builds the 60-minute precipitation curve starting at [now].
     *
     * The 15-minute series starts at midnight, so its first values are the
     * 12–1 AM rates — taking them blindly made "rain in 15 min" describe the
     * middle of the night. This anchors on the timestamps: it finds the
     * 15-min interval that contains [now] and interpolates forward from there.
     *
     * Units: Open-Meteo `precipitation` in the `minutely_15` block is **mm
     * per 15 minutes**, not mm/h. Each rate is multiplied by 4 before it is
     * stored as `mmPerHour` (the old code stored the raw value, 4x too low).
     *
     * If the timestamps are missing, mismatched, or [now] is past the end of
     * the series, there is no honest curve to draw: the caller gets an empty
     * list and a sentence that says so, instead of a midnight curve.
     */
    fun interpolate15MinTo60Min(
        times: List<String>?,
        precip15: List<Double>?,
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<List<MinutePrecip>, String> {
        if (precip15.isNullOrEmpty()) {
            return Pair(emptyList(), "Precipitation data is unavailable for the next hour.")
        }

        val parsedTimes = times?.mapNotNull { parseOpenMeteoUtcInstant(it) }
        if (parsedTimes.isNullOrEmpty() || parsedTimes.size != precip15.size) {
            return Pair(emptyList(), "Precipitation data is unavailable for the next hour.")
        }

        // Last interval that starts at or before now; if now is before the
        // first timestamp, anchor on the first interval rather than inventing data.
        val anchorIndex = parsedTimes.indexOfLast { !it.isAfter(now) }.coerceAtLeast(0)
        val anchorTime = parsedTimes[anchorIndex]
        if (anchorTime.plusSeconds(15 * 60).isBefore(now)) {
            return Pair(emptyList(), "Precipitation data is unavailable for the next hour.")
        }

        // Rates in mm/h (mm per 15 min x 4), carrying the last known rate
        // forward when the series ends mid-hour instead of dropping to zero.
        val rawRates = mutableListOf<Double>()
        var lastKnown = precip15.getOrNull(anchorIndex) ?: 0.0
        for (k in 0..4) {
            val v = precip15.getOrNull(anchorIndex + k)
            if (v != null) lastKnown = v
            rawRates.add(lastKnown)
        }
        val ratesMmPerHour = rawRates.map { it * 4.0 }

        // `now` sits part-way through the anchor interval (up to 15 min in),
        // so each curve minute is offset by that amount within the intervals.
        val offsetMinutes = java.time.Duration.between(anchorTime, now).toMinutes().toDouble()

        val minutePoints = mutableListOf<MinutePrecip>()
        val startSec = now.epochSecond

        for (m in 0 until 60) {
            val pos = m + offsetMinutes
            val intervalIndex = (pos / 15.0).toInt()
            val progress = (pos % 15.0) / 15.0
            val p0 = ratesMmPerHour.getOrElse(intervalIndex) { ratesMmPerHour.last() }
            val p1 = ratesMmPerHour.getOrElse(intervalIndex + 1) { p0 }
            val mmPerHour = lerp(p0, p1, progress)
            // Rough likelihood band from the rate — an estimate, not a measured
            // probability, and only defined when there is actually rain.
            val prob = if (mmPerHour > 0.05) (mmPerHour * 40.0).roundToInt().coerceIn(20, 100) else 0
            minutePoints.add(MinutePrecip(Instant.ofEpochSecond(startSec + m * 60), mmPerHour, prob))
        }

        val sentence = generateNowcastSentence(minutePoints, now, zoneId)
        return Pair(minutePoints, sentence)
    }

    private fun lerp(start: Double, end: Double, fraction: Double): Double {
        return start + (end - start) * fraction.coerceIn(0.0, 1.0)
    }

    private fun generateNowcastSentence(points: List<MinutePrecip>, now: Instant, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val anyPrecip = points.any { it.mmPerHour > 0.1 }
        if (!anyPrecip) {
            return "No precipitation expected for the next 60 minutes."
        }

        val firstPrecipIndex = points.indexOfFirst { it.mmPerHour > 0.1 }
        val maxIntensity = points.maxOf { it.mmPerHour }
        val intensityDesc = when {
            maxIntensity < 0.5 -> "Drizzle"
            maxIntensity < 2.5 -> "Light rain"
            maxIntensity < 7.6 -> "Moderate rain"
            else -> "Heavy rain"
        }

        val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US).withZone(zoneId)

        return if (firstPrecipIndex <= 2) {
            val stopIndex = points.drop(firstPrecipIndex).indexOfFirst { it.mmPerHour <= 0.1 }
            if (stopIndex != -1) {
                val stopTime = points[firstPrecipIndex + stopIndex].time
                "$intensityDesc ending around ${timeFormatter.format(stopTime)}."
            } else {
                "$intensityDesc continuing for the next 60 minutes."
            }
        } else {
            val startTime = points[firstPrecipIndex].time
            "$intensityDesc starting in $firstPrecipIndex min (~${timeFormatter.format(startTime)})."
        }
    }

    /**
     * Returns null when the provider returned no AQI at all. A missing AQI is
     * "unavailable", not a made-up 28 with made-up PM2.5/PM10/ozone defaults.
     */
    /** EPA AQI bands (category + health guidance). The one place
     * that turns an AQI number into a category + guidance. */
    fun aqiCategoryAndGuidance(aqi: Int): Pair<String, String> = when {
        aqi <= 50 -> "Good" to "Air quality is satisfactory and poses little or no health risk."
        aqi <= 100 -> "Moderate" to "Air quality is acceptable. Unusually sensitive individuals should limit prolonged outdoor exertion."
        aqi <= 150 -> "Unhealthy for Sensitive Groups" to "Active children, older adults, and individuals with respiratory issues should reduce outdoor exertion."
        aqi <= 200 -> "Unhealthy" to "Everyone may begin to experience health effects. Limit prolonged outdoor exertion."
        aqi <= 300 -> "Very Unhealthy" to "Health alert: The risk of health effects is increased for everyone. Avoid strenuous outdoor activities."
        else -> "Hazardous" to "Emergency warning: Entire population is likely to be affected. Remain indoors."
    }

    fun mapAqi(usAqi: Int?, pm25: Double?, pm10: Double?, ozone: Double?): AirQuality? {
        val aqi = usAqi ?: return null
        val (category, guidance) = aqiCategoryAndGuidance(aqi)

        // Open-Meteo reports ozone in µg/m³; the UI labels it ppb, so convert
        // (µg/m³ × 24.45 / 48.00 ≈ ×0.509). The 54 ppb cutoff is the EPA
        // "Good" boundary in ppb — it must be applied to the converted value,
        // not the raw µg/m³.
        val ozonePpb = ozone?.let { it * 24.45 / 48.0 }

        val dominant = when {
            pm25 != null && pm25 > 15.0 -> "PM2.5"
            ozonePpb != null && ozonePpb > 54.0 -> "Ozone (O₃)"
            pm10 != null && pm10 > 40.0 -> "PM10"
            pm25 != null -> "PM2.5"
            ozonePpb != null -> "Ozone (O₃)"
            pm10 != null -> "PM10"
            else -> null
        }

        return AirQuality(
            aqi = aqi,
            category = category,
            pm25 = pm25,
            pm10 = pm10,
            ozonePpb = ozonePpb,
            dominant = dominant,
            source = "Open-Meteo Air Quality",
            healthGuidance = guidance
        )
    }

    /**
     * Pirate Weather minutely data -> a 60-minute minute-cast. The
     * Pirate Weather minutely block runs 60 minutes at 1-minute
     * resolution, exactly the minute-cast's window. Anchors on the
     * current minute and builds one MinutePrecip per minute (0..59);
     * a missing minute carries the last known rate forward, exactly
     * like the 15-minute interpolation. The sentence is the same
     * nowcast sentence the interpolated path uses, so the Home
     * minute-cast reads identically — only the data is real.
     * An empty point list means the minutely block was unavailable:
     * the caller keeps the interpolated fallback instead of using this.
     */
    fun mapPirateWeatherMinutely(
        points: List<PirateWeatherMinutePoint>,
        now: Instant,
        zoneId: ZoneId
    ): Pair<List<MinutePrecip>, String> {
        if (points.isEmpty()) {
            return Pair(emptyList(), "Minutely precipitation is unavailable right now.")
        }
        val anchor = now.truncatedTo(ChronoUnit.MINUTES)
        val byOffset = points.mapNotNull { p ->
            val offset = ChronoUnit.MINUTES.between(anchor, p.time).toInt()
            if (offset in 0..59) offset to p else null
        }.toMap()
        val minutePoints = mutableListOf<MinutePrecip>()
        var lastMm = 0.0
        var lastProb: Int? = null
        for (m in 0 until 60) {
            val p = byOffset[m]
            if (p != null) {
                lastMm = p.mmPerHour ?: lastMm
                lastProb = p.probabilityPct ?: lastProb
            }
            minutePoints += MinutePrecip(
                time = anchor.plus(m.toLong(), ChronoUnit.MINUTES),
                mmPerHour = lastMm,
                probabilityPct = lastProb
            )
        }
        return Pair(minutePoints, generateNowcastSentence(minutePoints, now, zoneId))
    }

    /** Outcome of a location-permission request: whether any location
     * is usable, and whether the precise (fine) grant allows a
     * high-accuracy fix. Fine wins; coarse alone still grants a
     * location, just at balanced accuracy; neither grants nothing. */
    data class LocationPermissionOutcome(val granted: Boolean, val highAccuracy: Boolean)

    fun resolveLocationPermission(
        fineGranted: Boolean,
        coarseGranted: Boolean
    ): LocationPermissionOutcome {
        return when {
            fineGranted -> LocationPermissionOutcome(granted = true, highAccuracy = true)
            coarseGranted -> LocationPermissionOutcome(granted = true, highAccuracy = false)
            else -> LocationPermissionOutcome(granted = false, highAccuracy = false)
        }
    }

    fun mapAlertSeverity(severity: String?): AlertSeverity {
        return when (severity?.lowercase(Locale.ROOT)) {
            "extreme" -> AlertSeverity.Extreme
            "severe" -> AlertSeverity.Severe
            "moderate" -> AlertSeverity.Moderate
            "minor" -> AlertSeverity.Minor
            else -> AlertSeverity.Unknown
        }
    }
}
