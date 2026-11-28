package com.example.ui.widget

import com.example.domain.model.WeatherCondition

/**
 * Widget audit #4, item D: the widget draws the SAME artwork as the app.
 *
 * The mismatch it closes: the widget used its own simplified 24dp icon
 * set (an 8-ray sun, a two-disc crescent, a three-disc cloud, cloud +
 * drops / flakes / bolt) while the app renders Material filled icons
 * (WbSunny, DarkMode, Cloud, WaterDrop, Thunderstorm, AcUnit, Air)
 * plus three custom vectors (Fog, PartlyCloudyDay, PartlyCloudyNight)
 * in HomeScreen.getWeatherIcon — different artwork for the same
 * conditions, and two conditions with no widget artwork at all (Windy
 * read as a cloud; Unknown at night read as the plain moon).
 *
 * The fix is replaced drawables, not a new render path: each
 * `ic_widget_*` drawable now carries the app's exact geometry (the
 * Material icons' path data verbatim, Google Material Icons baseline
 * theme, Apache 2.0; the three custom vectors' geometry verbatim from
 * the widget drawables they were built from — see HomeScreen.kt).
 * The widget still renders drawables (main via setImageViewResource +
 * setColorFilter, strip via renderIconBitmap + setTint), still white-
 * filled so the existing tinting (yellow sun, white everything else)
 * works unchanged, and still at 44dp / 28dp at DEFAULT scale.
 *
 * This file is the pure, unit-testable half of that fix (no Android,
 * no Compose — getWeatherIcon itself is Compose and CI-only):
 *
 * - [AppIconArtwork] names the app's icon for a condition and the
 *   widget drawable that carries the identical 24x24 geometry, with
 *   the exact `android:pathData` strings of that drawable, so a test
 *   can prove the shipped XML matches the app's vector by
 *   path/geometry, not just by name.
 * - [appIconArtworkFor] mirrors `getWeatherIcon`'s branches (same
 *   day/night splits — the mirror pattern `hourlyCellIconName` in
 *   WeatherMappers already uses for the same function).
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
    /** The icon the app renders: a Material icon name, or a custom vector name. */
    val appIconName: String,
    /** Widget drawable file (res/drawable, without ".xml") carrying the identical geometry. */
    val widgetDrawableName: String,
    /** `android:pathData` of the drawable's fill paths, in file order. */
    val fillPathData: List<String>,
    /** `android:pathData` of the drawable's stroke paths, in file order (empty when none). */
    val strokePathData: List<String> = emptyList(),
    /** True when a fill path uses `android:fillType="evenOdd"` (the crescents). */
    val usesEvenOddFill: Boolean = false
) {
    WbSunny(
        appIconName = "WbSunny",
        widgetDrawableName = "ic_widget_sunny",
        fillPathData = listOf(
            "m6.76 4.84l-1.8-1.79l-1.41 1.41l1.79 1.79zM4 10.5H1v2h3zm9-9.95h-2V3.5h2zm7.45 3.91l-1.41-1.41l-1.79 1.79l1.41 1.41zm-3.21 13.7l1.79 1.8l1.41-1.41l-1.8-1.79zM20 10.5v2h3v-2zm-8-5c-3.31 0-6 2.69-6 6s2.69 6 6 6s6-2.69 6-6s-2.69-6-6-6m-1 16.95h2V19.5h-2zm-7.45-3.91l1.41 1.41l1.79-1.8l-1.41-1.41z"
        )
    ),
    DarkMode(
        appIconName = "DarkMode",
        widgetDrawableName = "ic_widget_moon",
        fillPathData = listOf(
            "M12 3a9 9 0 1 0 9 9c0-.46-.04-.92-.1-1.36a5.39 5.39 0 0 1-4.4 2.26a5.403 5.403 0 0 1-3.14-9.8c-.44-.06-.9-.1-1.36-.1"
        )
    ),
    NightsStay(
        appIconName = "NightsStay",
        widgetDrawableName = "ic_widget_nights_stay",
        fillPathData = listOf(
            "M11.1 12.08c-2.33-4.51-.5-8.48.53-10.07C6.27 2.2 1.98 6.59 1.98 12c0 .14.02.28.02.42.62-.27 1.29-.42 2-.42 1.66 0 3.18.83 4.1 2.15A4.01 4.01 0 0111 18c0 1.52-.87 2.83-2.12 3.51.98.32 2.03.5 3.11.5 3.5 0 6.58-1.8 8.37-4.52-2.36.23-6.98-.97-9.26-5.41z",
            "M7 16h-.18C6.4 14.84 5.3 14 4 14c-1.66 0-3 1.34-3 3s1.34 3 3 3h3c1.1 0 2-.9 2-2s-.9-2-2-2z"
        )
    ),
    PartlyCloudyDay(
        appIconName = "PartlyCloudyDayIcon",
        widgetDrawableName = "ic_widget_partly",
        fillPathData = listOf(
            "M8 5.5 A2.5 2.5 0 1 1 8 10.5 A2.5 2.5 0 1 1 8 5.5 Z M12 12.5 A3.5 3.5 0 1 1 12 19.5 A3.5 3.5 0 1 1 12 12.5 Z M16.5 10 A4 4 0 1 1 16.5 18 A4 4 0 1 1 16.5 10 Z M19.5 14 A2.5 2.5 0 1 1 19.5 19 A2.5 2.5 0 1 1 19.5 14 Z M9 16 L21 16 L21 20 L9 20 Z"
        ),
        strokePathData = listOf(
            "M8 2 L8 4 M2 8 L4 8 M3.8 3.8 L5.2 5.2 M12.2 3.8 L10.8 5.2"
        )
    ),
    PartlyCloudyNight(
        appIconName = "PartlyCloudyNightIcon",
        widgetDrawableName = "ic_widget_partly_night",
        fillPathData = listOf(
            "M7.5 3.3 A4.2 4.2 0 1 1 7.5 11.7 A4.2 4.2 0 1 1 7.5 3.3 Z M9.6 2.8 A3.6 3.6 0 1 1 9.6 10 A3.6 3.6 0 1 1 9.6 2.8 Z",
            "M12 12.5 A3.5 3.5 0 1 1 12 19.5 A3.5 3.5 0 1 1 12 12.5 Z M16.5 10 A4 4 0 1 1 16.5 18 A4 4 0 1 1 16.5 10 Z M19.5 14 A2.5 2.5 0 1 1 19.5 19 A2.5 2.5 0 1 1 19.5 14 Z M9 16 L21 16 L21 20 L9 20 Z"
        ),
        usesEvenOddFill = true
    ),
    Cloud(
        appIconName = "Cloud",
        widgetDrawableName = "ic_widget_cloud",
        fillPathData = listOf(
            "M19.35 10.04A7.49 7.49 0 0012 4C9.11 4 6.6 5.64 5.35 8.04A5.994 5.994 0 000 14c0 3.31 2.69 6 6 6h13c2.76 0 5-2.24 5-5 0-2.64-2.05-4.78-4.65-4.96z"
        )
    ),
    Fog(
        appIconName = "FogIcon",
        widgetDrawableName = "ic_widget_fog",
        fillPathData = listOf(
            "M8 6.5 A3.5 3.5 0 1 1 8 13.5 A3.5 3.5 0 1 1 8 6.5 Z M13.5 3.5 A4.5 4.5 0 1 1 13.5 12.5 A4.5 4.5 0 1 1 13.5 3.5 Z M17.5 8 A3 3 0 1 1 17.5 14 A3 3 0 1 1 17.5 8 Z M5 10.5 L19 10.5 L19 15 L5 15 Z"
        ),
        strokePathData = listOf(
            "M5 17.5 L19 17.5 M7 20 L17 20 M9 22.5 L15 22.5"
        )
    ),
    WaterDrop(
        appIconName = "WaterDrop",
        widgetDrawableName = "ic_widget_rain",
        fillPathData = listOf(
            "M12 2c-5.33 4.55-8 8.48-8 11.8c0 4.98 3.8 8.2 8 8.2s8-3.22 8-8.2c0-3.32-2.67-7.25-8-11.8M7.83 14c.37 0 .67.26.74.62c.41 2.22 2.28 2.98 3.64 2.87c.43-.02.79.32.79.75c0 .4-.32.73-.72.75c-2.13.13-4.62-1.09-5.19-4.12a.75.75 0 0 1 .74-.87"
        )
    ),
    Thunderstorm(
        appIconName = "Thunderstorm",
        widgetDrawableName = "ic_widget_storm",
        fillPathData = listOf(
            "M17.92 7.02C17.45 4.18 14.97 2 12 2 9.82 2 7.83 3.18 6.78 5.06 4.09 5.41 2 7.74 2 10.5 2 13.53 4.47 16 7.5 16h10c2.48 0 4.5-2.02 4.5-4.5a4.5 4.5 0 00-4.08-4.48zM14.8 17l-2.9 3.32 2 1L11.55 24h2.65l2.9-3.32-2-1L17.45 17zm-6 0-2.9 3.32 2 1L5.55 24H8.2l2.9-3.32-2-1L11.45 17z"
        )
    ),
    AcUnit(
        appIconName = "AcUnit",
        widgetDrawableName = "ic_widget_snow",
        fillPathData = listOf(
            "M22 11h-4.17l3.24-3.24-1.41-1.42L15 11h-2V9l4.66-4.66-1.42-1.41L13 6.17V2h-2v4.17L7.76 2.93 6.34 4.34 11 9v2H9L4.34 6.34 2.93 7.76 6.17 11H2v2h4.17l-3.24 3.24 1.41 1.42L9 13h2v2l-4.66 4.66 1.42 1.41L11 17.83V22h2v-4.17l3.24 3.24 1.42-1.41L13 15v-2h2l4.66 4.66 1.41-1.42L17.83 13H22z"
        )
    ),
    Air(
        appIconName = "Air",
        widgetDrawableName = "ic_widget_windy",
        fillPathData = listOf(
            "M14.5 17c0 1.65-1.35 3-3 3s-3-1.35-3-3h2c0 .55.45 1 1 1s1-.45 1-1s-.45-1-1-1H2v-2h9.5c1.65 0 3 1.35 3 3M19 6.5C19 4.57 17.43 3 15.5 3S12 4.57 12 6.5h2c0-.83.67-1.5 1.5-1.5s1.5.67 1.5 1.5S16.33 8 15.5 8H2v2h13.5c1.93 0 3.5-1.57 3.5-3.5m-.5 4.5H2v2h16.5c.83 0 1.5.67 1.5 1.5s-.67 1.5-1.5 1.5v2c1.93 0 3.5-1.57 3.5-3.5S20.43 11 18.5 11"
        )
    )
}

/**
 * The app's artwork for a (condition, isDaytime) pair — a pure mirror
 * of `getWeatherIcon` in HomeScreen.kt (same branches, same day/night
 * splits). Partly cloudy is day/night-driven, not variant-driven, and
 * ClearDay at night is the DarkMode moon, never a sun at night.
 */
fun appIconArtworkFor(condition: WeatherCondition, isDaytime: Boolean): AppIconArtwork =
    when (condition) {
        WeatherCondition.ClearDay -> if (isDaytime) AppIconArtwork.WbSunny else AppIconArtwork.DarkMode
        WeatherCondition.ClearNight -> AppIconArtwork.DarkMode
        WeatherCondition.PartlyCloudyDay,
        WeatherCondition.PartlyCloudyNight -> if (isDaytime) AppIconArtwork.PartlyCloudyDay else AppIconArtwork.PartlyCloudyNight
        WeatherCondition.Cloudy -> AppIconArtwork.Cloud
        WeatherCondition.Fog, WeatherCondition.Haze -> AppIconArtwork.Fog
        WeatherCondition.Drizzle, WeatherCondition.Rain, WeatherCondition.HeavyRain -> AppIconArtwork.WaterDrop
        WeatherCondition.Thunderstorm -> AppIconArtwork.Thunderstorm
        WeatherCondition.Snow, WeatherCondition.Sleet, WeatherCondition.FreezingRain -> AppIconArtwork.AcUnit
        WeatherCondition.Windy -> AppIconArtwork.Air
        WeatherCondition.Unknown -> if (isDaytime) AppIconArtwork.WbSunny else AppIconArtwork.NightsStay
    }

/**
 * The app artwork the widget's selection draws: [conditionToWidgetIcon]
 * picks a [WidgetConditionIcon], and that icon's drawable must carry
 * the same artwork [appIconArtworkFor] names for the same pair — the
 * test pins the two functions agree for every condition, day and night.
 */
fun WidgetConditionIcon.appArtwork(): AppIconArtwork = when (this) {
    WidgetConditionIcon.Sunny -> AppIconArtwork.WbSunny
    WidgetConditionIcon.Moon -> AppIconArtwork.DarkMode
    WidgetConditionIcon.NightsStay -> AppIconArtwork.NightsStay
    WidgetConditionIcon.PartlyCloudy -> AppIconArtwork.PartlyCloudyDay
    WidgetConditionIcon.PartlyCloudyNight -> AppIconArtwork.PartlyCloudyNight
    WidgetConditionIcon.Cloudy -> AppIconArtwork.Cloud
    WidgetConditionIcon.Fog -> AppIconArtwork.Fog
    WidgetConditionIcon.Rain -> AppIconArtwork.WaterDrop
    WidgetConditionIcon.Snow -> AppIconArtwork.AcUnit
    WidgetConditionIcon.Storm -> AppIconArtwork.Thunderstorm
    WidgetConditionIcon.Windy -> AppIconArtwork.Air
}
