package com.example.ui.widget

import com.example.domain.model.WeatherCondition

/**
 * Widget audit #4, item D, as rebuilt by Build 1 (0.5.0): the widget
 * draws the SAME artwork as the app — now the WS4000 illustrated set,
 * not the Material icons.
 *
 * The 0.4.3 mismatch this file closed is gone with the artwork it
 * pinned: the widget used the app's Material filled icons (WbSunny,
 * DarkMode, Cloud, WaterDrop, Thunderstorm, AcUnit, Air) plus three
 * custom vectors, all white-filled so the widget render path could
 * tint them. Build 1 replaces both sides with illustrated WS4000-style
 * glyphs (chunky black outline, shaded — sun with triangular rays,
 * moon disc + stars, cloud + blue rain streaks, cloud + snowflakes,
 * cloud + rain + lightning bolt, outlined wind lines), redrawn by Aura
 * in that style, never lifted from the emulator's GIFs.
 *
 * Two consequences of the redraw, both pinned by tests:
 *
 * - The drawables carry their OWN colours (yellow sun, grey cloud,
 *   blue rain, black outlines). The old render path tinted every icon
 *   monochrome (yellow sun, white everything else) via setColorFilter
 *   / setTint — a tint would flatten the illustrated art to one
 *   colour and destroy the black outline, so WidgetRemoteViews no
 *   longer tints condition icons at all. A drawable with a baked-in
 *   colour is now correct, and the old all-white rule is inverted:
 *   every drawable must carry the WS4000 palette with a black outline.
 * - Widgets are STATIC (RemoteViews cannot animate), so every
 *   drawable is the BRIGHT state of the emulator's two-state shimmer
 *   (650 ms bright / 260 ms dim, ~1 Hz): the sun at full yellow, the
 *   rain streaks at full length in the lower position, the bolt fully
 *   lit. [AppIconArtwork.brightState] names what bright means for
 *   each glyph, and the drawable XMLs carry a "Bright state" marker.
 *
 * This file is the pure, unit-testable half of that fix (no Android,
 * no Compose — getWeatherIcon itself is Compose and CI-only):
 *
 * - [AppIconArtwork] names the app's icon for a condition and the
 *   widget drawable that carries the identical glyph, with the exact
 *   `android:pathData` strings of that drawable, so a test can prove
 *   the shipped XML matches the app's vector by path/geometry, not
 *   just by name.
 * - [appIconArtworkFor] mirrors `getWeatherIcon`'s branches (same
 *   day/night splits — the mirror pattern `hourlyCellIconName` in
 *   WeatherMappers already uses for the same function). The
 *   [appIconName] strings ARE the pure mirror's names
 *   (`hourlyCellIconName` — the in-app vector names minus the
 *   "Icon" suffix), so the cross-check test can prove the two
 *   mirrors name the same artwork for every pair; if the in-app
 *   side renames a vector, align these strings (and only these
 *   strings) — the branches and the widget agreement do not change.
 * - [WidgetConditionIcon.appArtwork] maps the widget's selection to
 *   the same artwork, so a test can prove the widget's
 *   [conditionToWidgetIcon] and the app's `getWeatherIcon` agree for
 *   every (condition, isDaytime) pair.
 *
 * If a branch is added or changed in `getWeatherIcon`, change
 * [appIconArtworkFor] and [WidgetConditionIcon.appArtwork] too (and
 * vice versa); WidgetAppIconArtworkTest pins every branch.
 */
enum class AppIconArtwork(
    /** The icon the app renders: the Build 1 WS4000 vector name. */
    val appIconName: String,
    /** Widget drawable file (res/drawable, without ".xml") carrying the identical glyph. */
    val widgetDrawableName: String,
    /** `android:pathData` of the drawable's fill paths, in file order. */
    val fillPathData: List<String>,
    /** `android:pathData` of the drawable's stroke-only paths, in file order (empty when none). */
    val strokePathData: List<String> = emptyList(),
    /** True when a fill path uses `android:fillType="evenOdd"` (the crescents). */
    val usesEvenOddFill: Boolean = false,
    /** What the widget's static bright state shows for this glyph. */
    val brightState: String
) {
    Ws4000Sun(
        appIconName = "Ws4000Sun",
        widgetDrawableName = "ic_widget_sunny",
        fillPathData = listOf(
            "M 12 1.5 L 13.5 5.4 L 10.5 5.4 Z M 19.42 4.58 L 17.73 8.39 L 15.61 6.27 Z M 22.5 12 L 18.6 13.5 L 18.6 10.5 Z M 19.42 19.42 L 15.61 17.73 L 17.73 15.61 Z M 12 22.5 L 10.5 18.6 L 13.5 18.6 Z M 4.58 19.42 L 6.27 15.61 L 8.39 17.73 Z M 1.5 12 L 5.4 10.5 L 5.4 13.5 Z M 4.58 4.58 L 8.39 6.27 L 6.27 8.39 Z",
            "M 12 6.4 A 5.6 5.6 0 1 1 12 17.6 A 5.6 5.6 0 1 1 12 6.4 Z",
            "M 10 8.5 A 2.2 1.5 0 1 1 10 11.5 A 2.2 1.5 0 1 1 10 8.5 Z"
        ),
        brightState = "sun disc + triangular rays at full yellow (650 ms bright state)"
    ),
    Ws4000Moon(
        appIconName = "Ws4000Moon",
        widgetDrawableName = "ic_widget_moon",
        fillPathData = listOf(
            "M 11 4 A 7 7 0 1 1 11 18 A 7 7 0 1 1 11 4 Z",
            "M 14.48 4.96 A 7 7 0 0 1 14.48 17.04 A 2.2 6.06 0 0 1 14.48 4.96 Z",
            "M 19 2.8 L 19.42 4.08 L 20.7 4.5 L 19.42 4.92 L 19 6.2 L 18.58 4.92 L 17.3 4.5 L 18.58 4.08 Z",
            "M 19.5 14.1 L 19.85 15.15 L 20.9 15.5 L 19.85 15.85 L 19.5 16.9 L 19.15 15.85 L 18.1 15.5 L 19.15 15.15 Z",
            "M 4.5 3.8 L 4.82 4.68 L 5.7 5 L 4.82 5.32 L 4.5 6.2 L 4.18 5.32 L 3.3 5 L 4.18 4.68 Z"
        ),
        brightState = "moon disc + three stars at full brightness (650 ms bright state)"
    ),
    Ws4000NightsStay(
        appIconName = "Ws4000NightsStay",
        widgetDrawableName = "ic_widget_nights_stay",
        fillPathData = listOf(
            "M 10 4.5 A 6.5 6.5 0 1 1 10 17.5 A 6.5 6.5 0 1 1 10 4.5 Z M 13 3.6 A 5.6 5.6 0 1 1 13 14.8 A 5.6 5.6 0 1 1 13 3.6 Z",
            "M 18.5 14.2 L 19.17 16.33 L 21.3 17 L 19.17 17.67 L 18.5 19.8 L 17.83 17.67 L 15.7 17 L 17.83 16.33 Z"
        ),
        strokePathData = listOf(
            "M 9.96 4.5 A 6.5 6.5 0 1 0 15.71 14.1 A 5.6 5.6 0 1 0 9.96 4.5 Z"
        ),
        usesEvenOddFill = true,
        brightState = "crescent + one large star at full brightness (650 ms bright state)"
    ),
    Ws4000PartlyDay(
        appIconName = "Ws4000PartlyDay",
        widgetDrawableName = "ic_widget_partly",
        fillPathData = listOf(
            "M 17 1.4 L 18.15 3.3 L 15.85 3.3 Z M 20.61 2.89 L 20.08 5.05 L 18.45 3.42 Z M 22.1 6.5 L 20.2 7.65 L 20.2 5.35 Z M 20.61 10.11 L 18.45 9.58 L 20.08 7.95 Z M 17 11.6 L 15.85 9.7 L 18.15 9.7 Z M 13.39 10.11 L 13.92 7.95 L 15.55 9.58 Z M 11.9 6.5 L 13.8 5.35 L 13.8 7.65 Z M 13.39 2.89 L 15.55 3.42 L 13.92 5.05 Z",
            "M 17 3.9 A 2.6 2.6 0 1 1 17 9.1 A 2.6 2.6 0 1 1 17 3.9 Z",
            "M 16.2 5.05 A 1.1 0.75 0 1 1 16.2 6.55 A 1.1 0.75 0 1 1 16.2 5.05 Z",
            "M 6.8 19.5 L 6.8 15.5 A 3.2 3.2 0 0 1 10.5 12.34 A 4 4 0 1 1 18.49 12.7 A 2.8 2.8 0 0 1 21.3 15.5 L 21.3 19.5 Z",
            "M 10.5 12.8 A 1.8 1 0 1 1 10.5 14.8 A 1.8 1 0 1 1 10.5 12.8 Z",
            "M 17 17.3 A 2 1 0 1 1 17 19.3 A 2 1 0 1 1 17 17.3 Z"
        ),
        brightState = "rayed sun + cloud at full brightness (650 ms bright state)"
    ),
    Ws4000PartlyNight(
        appIconName = "Ws4000PartlyNight",
        widgetDrawableName = "ic_widget_partly_night",
        fillPathData = listOf(
            "M 17 2.9 A 3.6 3.6 0 1 1 17 10.1 A 3.6 3.6 0 1 1 17 2.9 Z M 19.2 2 A 3 3 0 1 1 19.2 8 A 3 3 0 1 1 19.2 2 Z",
            "M 5.5 2.9 L 5.89 4.11 L 7.1 4.5 L 5.89 4.89 L 5.5 6.1 L 5.11 4.89 L 3.9 4.5 L 5.11 4.11 Z",
            "M 6.8 19.5 L 6.8 15.5 A 3.2 3.2 0 0 1 10.5 12.34 A 4 4 0 1 1 18.49 12.7 A 2.8 2.8 0 0 1 21.3 15.5 L 21.3 19.5 Z",
            "M 10.5 12.8 A 1.8 1 0 1 1 10.5 14.8 A 1.8 1 0 1 1 10.5 12.8 Z",
            "M 17 17.3 A 2 1 0 1 1 17 19.3 A 2 1 0 1 1 17 17.3 Z"
        ),
        strokePathData = listOf(
            "M 17.06 2.9 A 3.6 3.6 0 1 0 20.37 7.76 A 3 3 0 1 0 17.06 2.9 Z"
        ),
        usesEvenOddFill = true,
        brightState = "crescent moon + star + cloud at full brightness (650 ms bright state)"
    ),
    Ws4000Cloud(
        appIconName = "Ws4000Cloud",
        widgetDrawableName = "ic_widget_cloud",
        fillPathData = listOf(
            "M 3.3 19.5 L 3.3 14 A 4.2 4.2 0 0 1 8 9.83 A 5 5 0 1 1 17.98 10.4 A 3.6 3.6 0 0 1 21.6 14 L 21.6 19.5 Z",
            "M 9 10.7 A 2.4 1.3 0 1 1 9 13.3 A 2.4 1.3 0 1 1 9 10.7 Z",
            "M 16.5 16.8 A 2.6 1.2 0 1 1 16.5 19.2 A 2.6 1.2 0 1 1 16.5 16.8 Z"
        ),
        brightState = "grey cloud at full brightness (650 ms bright state)"
    ),
    Ws4000Fog(
        appIconName = "Ws4000Fog",
        widgetDrawableName = "ic_widget_fog",
        fillPathData = listOf(
            "M 4.5 14 L 4.5 9.5 A 3.5 3.5 0 0 1 9.01 6.15 A 4.5 4.5 0 1 1 17.97 7.04 A 3 3 0 0 1 20.5 10 L 20.5 14 Z",
            "M 9.5 6.8 A 1.8 1 0 1 1 9.5 8.8 A 1.8 1 0 1 1 9.5 6.8 Z",
            "M 5.75 16.5 L 18.25 16.5 A 0.75 0.75 0 0 1 19 17.25 L 19 17.25 A 0.75 0.75 0 0 1 18.25 18 L 5.75 18 A 0.75 0.75 0 0 1 5 17.25 L 5 17.25 A 0.75 0.75 0 0 1 5.75 16.5 Z",
            "M 7.75 19 L 16.25 19 A 0.75 0.75 0 0 1 17 19.75 L 17 19.75 A 0.75 0.75 0 0 1 16.25 20.5 L 7.75 20.5 A 0.75 0.75 0 0 1 7 19.75 L 7 19.75 A 0.75 0.75 0 0 1 7.75 19 Z",
            "M 9.75 21.5 L 14.25 21.5 A 0.75 0.75 0 0 1 15 22.25 L 15 22.25 A 0.75 0.75 0 0 1 14.25 23 L 9.75 23 A 0.75 0.75 0 0 1 9 22.25 L 9 22.25 A 0.75 0.75 0 0 1 9.75 21.5 Z"
        ),
        brightState = "cloud + three ground lines at full brightness (650 ms bright state)"
    ),
    Ws4000Rain(
        appIconName = "Ws4000Rain",
        widgetDrawableName = "ic_widget_rain",
        fillPathData = listOf(
            "M 4.5 14 L 4.5 9.5 A 3.5 3.5 0 0 1 9.01 6.15 A 4.5 4.5 0 1 1 17.97 7.04 A 3 3 0 0 1 20.5 10 L 20.5 14 Z",
            "M 9.5 6.8 A 1.8 1 0 1 1 9.5 8.8 A 1.8 1 0 1 1 9.5 6.8 Z",
            "M 7.5 15.5 L 9.7 15.5 L 8.2 21 L 6 21 Z",
            "M 11.5 15.5 L 13.7 15.5 L 12.2 21 L 10 21 Z",
            "M 15.5 15.5 L 17.7 15.5 L 16.2 21 L 14 21 Z"
        ),
        brightState = "cloud + three blue rain streaks at full length, lower position (650 ms bright state)"
    ),
    Ws4000Storm(
        appIconName = "Ws4000Thunderstorm",
        widgetDrawableName = "ic_widget_storm",
        fillPathData = listOf(
            "M 4.8 12.5 L 4.8 8 A 3.2 3.2 0 0 1 9.04 4.97 A 4 4 0 0 1 16.99 5.75 A 2.8 2.8 0 0 1 20.3 8.5 L 20.3 12.5 Z",
            "M 9.5 5.85 A 1.7 0.95 0 1 1 9.5 7.75 A 1.7 0.95 0 1 1 9.5 5.85 Z",
            "M 6.5 14 L 8.5 14 L 7.1 17.5 L 5.1 17.5 Z",
            "M 9.5 14 L 11.5 14 L 10.1 17.5 L 8.1 17.5 Z",
            "M 14.3 13.5 L 11.3 18.8 L 13.2 18.8 L 12 21 L 16.2 16.3 L 14.2 16.3 Z"
        ),
        brightState = "cloud + rain streaks + bolt fully lit (650 ms bright state)"
    ),
    Ws4000Snow(
        appIconName = "Ws4000Snow",
        widgetDrawableName = "ic_widget_snow",
        fillPathData = listOf(
            "M 4.5 14 L 4.5 9.5 A 3.5 3.5 0 0 1 9.01 6.15 A 4.5 4.5 0 1 1 17.97 7.04 A 3 3 0 0 1 20.5 10 L 20.5 14 Z",
            "M 9.5 6.8 A 1.8 1 0 1 1 9.5 8.8 A 1.8 1 0 1 1 9.5 6.8 Z",
            "M 7.5 15.8 L 8.03 17.09 L 9.41 16.9 L 8.55 18 L 9.41 19.1 L 8.03 18.91 L 7.5 20.2 L 6.98 18.91 L 5.59 19.1 L 6.45 18 L 5.59 16.9 L 6.97 17.09 Z",
            "M 12 17.3 L 12.53 18.59 L 13.91 18.4 L 13.05 19.5 L 13.91 20.6 L 12.53 20.41 L 12 21.7 L 11.47 20.41 L 10.09 20.6 L 10.95 19.5 L 10.09 18.4 L 11.47 18.59 Z",
            "M 16.5 15.8 L 17.02 17.09 L 18.41 16.9 L 17.55 18 L 18.41 19.1 L 17.02 18.91 L 16.5 20.2 L 15.97 18.91 L 14.59 19.1 L 15.45 18 L 14.59 16.9 L 15.97 17.09 Z"
        ),
        brightState = "cloud + three snowflakes at full brightness (650 ms bright state)"
    ),
    Ws4000Wind(
        appIconName = "Ws4000Wind",
        widgetDrawableName = "ic_widget_windy",
        // No fill paths: the wind glyph is three wavy lines, each drawn
        // twice (a black under-stroke for the outline, a white
        // over-stroke for the line itself), so the same pathData
        // appears twice in the stroke list — once per stroke.
        fillPathData = emptyList(),
        strokePathData = listOf(
            "M2 8 C5 5.5 8 5.5 10.5 8 C12.5 10 15 10 16.5 8 C18 6.5 20.5 6.5 20.5 8.5 C20.5 10 19 10.8 17.8 10",
            "M2 8 C5 5.5 8 5.5 10.5 8 C12.5 10 15 10 16.5 8 C18 6.5 20.5 6.5 20.5 8.5 C20.5 10 19 10.8 17.8 10",
            "M2 13 C5 10.5 8.5 10.5 11 13 C13 15 15.5 15 17 13 C18.5 11.5 21 11.5 21 13",
            "M2 13 C5 10.5 8.5 10.5 11 13 C13 15 15.5 15 17 13 C18.5 11.5 21 11.5 21 13",
            "M2 18 C4.5 15.5 7.5 15.5 9.5 18 C11 20 13.5 20 15 18 C16 17 17.5 17 17.5 18.5",
            "M2 18 C4.5 15.5 7.5 15.5 9.5 18 C11 20 13.5 20 15 18 C16 17 17.5 17 17.5 18.5"
        ),
        brightState = "three wind lines at full brightness (650 ms bright state)"
    )
}

/**
 * The app's artwork for a (condition, isDaytime) pair — a pure mirror
 * of `getWeatherIcon` in HomeScreen.kt (same branches, same day/night
 * splits). Partly cloudy is day/night-driven, not variant-driven, and
 * ClearDay at night is the moon, never a sun at night.
 */
fun appIconArtworkFor(condition: WeatherCondition, isDaytime: Boolean): AppIconArtwork =
    when (condition) {
        WeatherCondition.ClearDay -> if (isDaytime) AppIconArtwork.Ws4000Sun else AppIconArtwork.Ws4000Moon
        WeatherCondition.ClearNight -> AppIconArtwork.Ws4000Moon
        WeatherCondition.PartlyCloudyDay,
        WeatherCondition.PartlyCloudyNight -> if (isDaytime) AppIconArtwork.Ws4000PartlyDay else AppIconArtwork.Ws4000PartlyNight
        WeatherCondition.Cloudy -> AppIconArtwork.Ws4000Cloud
        WeatherCondition.Fog, WeatherCondition.Haze -> AppIconArtwork.Ws4000Fog
        WeatherCondition.Drizzle, WeatherCondition.Rain, WeatherCondition.HeavyRain -> AppIconArtwork.Ws4000Rain
        WeatherCondition.Thunderstorm -> AppIconArtwork.Ws4000Storm
        WeatherCondition.Snow, WeatherCondition.Sleet, WeatherCondition.FreezingRain -> AppIconArtwork.Ws4000Snow
        WeatherCondition.Windy -> AppIconArtwork.Ws4000Wind
        WeatherCondition.Unknown -> if (isDaytime) AppIconArtwork.Ws4000Sun else AppIconArtwork.Ws4000NightsStay
    }

/**
 * The app artwork the widget's selection draws: [conditionToWidgetIcon]
 * picks a [WidgetConditionIcon], and that icon's drawable must carry
 * the same artwork [appIconArtworkFor] names for the same pair — the
 * test pins the two functions agree for every condition, day and night.
 */
fun WidgetConditionIcon.appArtwork(): AppIconArtwork = when (this) {
    WidgetConditionIcon.Sunny -> AppIconArtwork.Ws4000Sun
    WidgetConditionIcon.Moon -> AppIconArtwork.Ws4000Moon
    WidgetConditionIcon.NightsStay -> AppIconArtwork.Ws4000NightsStay
    WidgetConditionIcon.PartlyCloudy -> AppIconArtwork.Ws4000PartlyDay
    WidgetConditionIcon.PartlyCloudyNight -> AppIconArtwork.Ws4000PartlyNight
    WidgetConditionIcon.Cloudy -> AppIconArtwork.Ws4000Cloud
    WidgetConditionIcon.Fog -> AppIconArtwork.Ws4000Fog
    WidgetConditionIcon.Rain -> AppIconArtwork.Ws4000Rain
    WidgetConditionIcon.Snow -> AppIconArtwork.Ws4000Snow
    WidgetConditionIcon.Storm -> AppIconArtwork.Ws4000Storm
    WidgetConditionIcon.Windy -> AppIconArtwork.Ws4000Wind
}
