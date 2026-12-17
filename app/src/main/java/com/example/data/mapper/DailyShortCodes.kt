package com.example.data.mapper

import com.example.domain.model.WeatherCondition

/**
 * Daily-row condition labels (0.3.3 UI/font audit, item 5; Build 1,
 * v0.5.0, full words where they fit).
 *
 * The row shows the FULL condition word wherever it fits the condition
 * column, and the 0.3.3 WeatherStar-4000-style short code ONLY where
 * the full word genuinely cannot fit. The full display name is what
 * the row's icon announces (its contentDescription) and what the hero
 * condition line shows — the code is a space-saving label, not a new
 * condition. Which one the row shows is decided here, purely, from
 * the screen width: the call site in DailyForecastCard reads the one
 * dailyDisplayCondition value and this helper, so text and icon can
 * never disagree.
 *
 * Width model (Barlow Condensed Bold measured with fontTools,
 * Build 5): capitals average 468/1000 em and the widest full word
 * (THUNDERSTORMS, 6174/1000 em over 13 chars) averages 475/1000 em
 * per char, so the model uses that worst-word average: at 14sp one
 * char is 475/1000 * 14 = 6.65dp, plus the bodyMedium letter spacing
 * of 0.25sp per char — 6.90dp per char. A space counts at the same
 * full advance, which overestimates words with spaces (a real space
 * advances 200/1000 em), so the estimate is conservative: a word the
 * model says fits really fits (THUNDERSTORMS itself measures 89.7dp
 * against the model's 89.7dp). The label is uppercased before measuring,
 * matching the row's all-caps style (day names and short codes are
 * already uppercase), so every measured char is a capital.
 *
 * Column budget (Build 1 — must match DailyForecastCard in
 * HomeScreen.kt exactly; DailyRowWidthsTest pins both ends):
 *
 *   screen width
 *   - 32dp list padding (LazyColumn contentPadding, 16dp each side)
 *   - 28dp card padding (RetroPanel Column, 14dp each side — was
 *     18dp; trimmed 4dp a side so the longest full words fit at
 *     411dp; vertical padding stays 18dp)
 *   - 40dp day column (was 48dp; longest day label "TODAY" is 5
 *     chars = 34.5dp, so 40dp leaves 5.5dp spare)
 *   - 40dp icon/pop column (icon is 40dp; untouched)
 *   - 50dp amount column (was 56dp; amount is labelSmall 11sp, so
 *     the longest formatted amount is 8 chars — "99.99 in" /
 *     "999.9 mm" — at 5.73dp a char = 45.8dp, leaving 4.2dp spare)
 *   - 54dp LO column, 54dp HI column (untouched — the temperatures
 *     are the row's most important numbers; worst imperial
 *     "LO -22°" is 7 chars = 48.3dp)
 *   -  4dp end padding on the condition Text (was 8dp; still a
 *     visible gap before the right-aligned amount)
 *   = screen width - 302dp for the condition column.
 *
 * That is 109dp on a 411dp screen — every full word fits, the
 * longest ("PARTLY CLOUDY", "FREEZING RAIN", 13 chars = 89.7dp)
 * with ~19dp to spare — and 58dp on a 360dp screen, where the
 * 10+ char words fall back to their short codes (which at 8 chars
 * = 55.2dp still fit, with 2.8dp to spare). Nothing is shrunk
 * below 14sp, nothing wraps, nothing clips.
 *
 * Pure (no Compose imports).
 */

/** Barlow Condensed Bold advance at 14sp bodyMedium, per char, in dp. */
fun conditionTextAdvanceDpPerChar(): Float = 475f / 1000f * 14f + 0.25f

/** Estimated rendered width of [text] at 14sp Barlow Condensed Bold, in dp. */
fun estimatedConditionTextWidthDp(text: String): Float =
    text.length * conditionTextAdvanceDpPerChar()

/** Width of the daily-row condition column for a screen [screenWidthDp] wide, in dp. */
fun dailyConditionColumnWidthDp(screenWidthDp: Float): Float {
    val listSidePaddingDp = 32f // LazyColumn contentPadding, 16dp each side
    val cardHorizontalPaddingDp = 28f // RetroPanel Column, 14dp each side
    val dayColumnDp = 40f
    val iconColumnDp = 40f
    val amountColumnDp = 50f
    val loColumnDp = 54f
    val hiColumnDp = 54f
    val conditionEndPaddingDp = 4f
    return screenWidthDp - listSidePaddingDp - cardHorizontalPaddingDp -
        dayColumnDp - iconColumnDp - amountColumnDp - loColumnDp -
        hiColumnDp - conditionEndPaddingDp
}

/**
 * The daily-row label for [condition] on a screen [screenWidthDp]
 * dp wide: the full display name (uppercased) when its estimated
 * width fits the condition column, else the 0.3.3 short code.
 * Never a new abbreviation — the short code is the only fallback.
 */
fun dailyConditionLabel(condition: WeatherCondition, screenWidthDp: Float): String {
    val full = condition.displayName.uppercase()
    return if (estimatedConditionTextWidthDp(full) <= dailyConditionColumnWidthDp(screenWidthDp)) {
        full
    } else {
        shortConditionCode(condition)
    }
}

fun shortConditionCode(condition: WeatherCondition): String = when (condition) {
    WeatherCondition.ClearDay, WeatherCondition.ClearNight -> "CLEAR"
    WeatherCondition.PartlyCloudyDay, WeatherCondition.PartlyCloudyNight -> "PT CLDY"
    WeatherCondition.Cloudy -> "CLOUDY"
    WeatherCondition.Fog -> "FOG"
    WeatherCondition.Haze -> "HAZY"
    WeatherCondition.Drizzle -> "DRIZZLE"
    WeatherCondition.Rain -> "RAIN"
    WeatherCondition.HeavyRain -> "HVY RAIN"
    WeatherCondition.Thunderstorm -> "T-STORMS"
    WeatherCondition.Snow -> "SNOW"
    WeatherCondition.Sleet -> "SLEET"
    WeatherCondition.FreezingRain -> "FRZ RAIN"
    WeatherCondition.Windy -> "WINDY"
    WeatherCondition.Unknown -> "FAIR"
}
