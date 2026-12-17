package com.example

import com.example.data.mapper.dailyConditionColumnWidthDp
import com.example.data.mapper.dailyConditionLabel
import com.example.data.mapper.estimatedConditionTextWidthDp
import com.example.data.mapper.shortConditionCode
import com.example.domain.model.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Build 1 (v0.5.0) daily-row widths: full condition words where they
 * fit, the 0.3.3 short code only where they cannot. The width model is
 * the documented Barlow Condensed advance math (475/1000 em at 14sp + 0.25sp
 * letter spacing = 6.90dp per char); the column is screen width minus
 * the row's real fixed columns + paddings (see DailyShortCodes.kt).
 * Every test recomputes the numbers independently of the helper where
 * it matters, so a drift in either side fails loudly.
 */
class DailyRowWidthsTest {

    // Independently recomputed advance, same documented basis as the
    // helper (Double here, Float there — the 0.01dp tolerance below
    // covers the rounding).
    private val advanceDpPerChar = 475.0 / 1000.0 * 14.0 + 0.25

    private fun fullWord(condition: WeatherCondition): String =
        condition.displayName.uppercase()

    @Test
    fun columnWidthDerivation() {
        // 32dp list padding + 28dp card padding + 238dp fixed columns
        // (day 40 + icon/pop 40 + amount 50 + LO 54 + HI 54) + 4dp end
        // padding = 302dp of non-condition row.
        assertEquals(302.0, 32.0 + 28.0 + (40.0 + 40.0 + 50.0 + 54.0 + 54.0) + 4.0, 0.001)
        assertEquals(109f, dailyConditionColumnWidthDp(411f), 0.01f)
        assertEquals(58f, dailyConditionColumnWidthDp(360f), 0.01f)
        // The helper's per-char advance matches the documented math.
        assertEquals(advanceDpPerChar.toFloat(), estimatedConditionTextWidthDp("X"), 0.01f)
        // And the helper's word widths match an independent recompute.
        assertEquals(
            (13 * advanceDpPerChar).toFloat(),
            estimatedConditionTextWidthDp("PARTLY CLOUDY"),
            0.01f
        )
    }

    @Test
    fun allFullWordsAt411dp() {
        val column = dailyConditionColumnWidthDp(411f)
        for (condition in WeatherCondition.values()) {
            val label = dailyConditionLabel(condition, 411f)
            assertEquals(condition.name, fullWord(condition), label)
            val width = estimatedConditionTextWidthDp(label)
            assertTrue(
                "$label renders $width dp, over the $column dp column at 411dp",
                width <= column
            )
            // Cross-check against the independent recompute.
            assertEquals(label.length * advanceDpPerChar, width.toDouble(), 0.05)
        }
    }

    @Test
    fun fallbackExactlyForLongWordsAt360dp() {
        // The exact expected label per condition at 360dp (58dp column):
        // full words up to 8 chars fit; the four 10+ char words fall
        // back to their short codes — and only those four.
        val expected = mapOf(
            WeatherCondition.ClearDay to "CLEAR",
            WeatherCondition.ClearNight to "CLEAR",
            WeatherCondition.PartlyCloudyDay to "PT CLDY",
            WeatherCondition.PartlyCloudyNight to "PT CLDY",
            WeatherCondition.Cloudy to "CLOUDY",
            WeatherCondition.Fog to "FOG",
            WeatherCondition.Haze to "HAZY",
            WeatherCondition.Drizzle to "DRIZZLE",
            WeatherCondition.Rain to "RAIN",
            WeatherCondition.HeavyRain to "HVY RAIN",
            WeatherCondition.Thunderstorm to "T-STORMS",
            WeatherCondition.Snow to "SNOW",
            WeatherCondition.Sleet to "SLEET",
            WeatherCondition.FreezingRain to "FRZ RAIN",
            WeatherCondition.Windy to "WINDY",
            WeatherCondition.Unknown to "FAIR"
        )
        assertEquals(WeatherCondition.values().size, expected.size)
        val column = dailyConditionColumnWidthDp(360f)
        for ((condition, want) in expected) {
            val label = dailyConditionLabel(condition, 360f)
            assertEquals(condition.name, want, label)
            val width = estimatedConditionTextWidthDp(label)
            assertTrue(
                "$label renders $width dp, over the $column dp column at 360dp",
                width <= column
            )
            // The fallback is the existing short code, never a new
            // abbreviation — and a full word is shown exactly when it
            // is the full word.
            if (label != fullWord(condition)) {
                assertEquals(condition.name, shortConditionCode(condition), label)
            }
        }
    }

    @Test
    fun midWidthBoundaryAt390dp() {
        // 390dp -> 88dp column: the 12-char THUNDERSTORM (82.8dp) fits,
        // the 13-char PARTLY CLOUDY (89.7dp) does not. The decision is
        // continuous in the width, not a two-bucket special case.
        assertEquals(88f, dailyConditionColumnWidthDp(390f), 0.01f)
        assertEquals(
            "THUNDERSTORM",
            dailyConditionLabel(WeatherCondition.Thunderstorm, 390f)
        )
        assertEquals(
            "PT CLDY",
            dailyConditionLabel(WeatherCondition.PartlyCloudyDay, 390f)
        )
    }

    @Test
    fun noNewAbbreviations() {
        // At either width, the label is always the full word or the
        // existing short code — never an invented third form.
        for (condition in WeatherCondition.values()) {
            for (width in listOf(360f, 390f, 411f, 480f)) {
                val label = dailyConditionLabel(condition, width)
                assertTrue(
                    "${condition.name} at ${width}dp: $label is neither full word nor short code",
                    label == fullWord(condition) || label == shortConditionCode(condition)
                )
            }
        }
    }

    @Test
    fun trimmedColumnsStillFitTheirContent() {
        // The Build 1 trims are proven here, not assumed:
        // - Day 40dp: longest day label "TODAY", 5 chars at 14sp.
        assertTrue("TODAY must fit the 40dp day column", 5 * advanceDpPerChar <= 40.0)
        // - Amount 50dp: longest formatted amount is 8 chars
        //   ("99.99 in" / "999.9 mm") at labelSmall 11sp + 0.5sp
        //   letter spacing = 5.73dp a char.
        val amountAdvance = 475.0 / 1000.0 * 11.0 + 0.5
        assertTrue("8-char amount must fit the 50dp amount column", 8 * amountAdvance <= 50.0)
        // - LO/HI 54dp (untouched): worst imperial "LO -22°",
        //   7 chars at 14sp.
        assertTrue("LO -22° must fit the 54dp LO column", 7 * advanceDpPerChar <= 54.0)
        // - Icon/pop 40dp: the icon is 40dp, untouched.
        // - The fixed columns + paddings leave the columns above:
        //   411 - 302 = 109dp, 360 - 302 = 58dp (see columnWidthDerivation).
    }
}
