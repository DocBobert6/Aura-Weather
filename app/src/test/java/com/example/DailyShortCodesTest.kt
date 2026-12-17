package com.example

import com.example.data.mapper.shortConditionCode
import com.example.domain.model.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyShortCodesTest {

    @Test
    fun allConditionsHaveUppercaseCodes() {
        for (condition in WeatherCondition.values()) {
            val code = shortConditionCode(condition)
            assertTrue(condition.name, code.isNotBlank())
            assertEquals(condition.name, code, code.uppercase())
        }
    }

    @Test
    fun truncatedCasesAreFixed() {
        // The two truncations on Robert's screenshots.
        assertEquals("PT CLDY", shortConditionCode(WeatherCondition.PartlyCloudyDay))
        assertEquals("PT CLDY", shortConditionCode(WeatherCondition.PartlyCloudyNight))
        assertEquals("DRIZZLE", shortConditionCode(WeatherCondition.Drizzle))
    }

    @Test
    fun widestConditionsHaveShortCodes() {
        assertEquals("T-STORMS", shortConditionCode(WeatherCondition.Thunderstorm))
        assertEquals("HVY RAIN", shortConditionCode(WeatherCondition.HeavyRain))
        assertEquals("FRZ RAIN", shortConditionCode(WeatherCondition.FreezingRain))
    }

    @Test
    fun remainingConditions() {
        assertEquals("CLEAR", shortConditionCode(WeatherCondition.ClearDay))
        assertEquals("CLEAR", shortConditionCode(WeatherCondition.ClearNight))
        assertEquals("CLOUDY", shortConditionCode(WeatherCondition.Cloudy))
        assertEquals("FOG", shortConditionCode(WeatherCondition.Fog))
        assertEquals("HAZY", shortConditionCode(WeatherCondition.Haze))
        assertEquals("RAIN", shortConditionCode(WeatherCondition.Rain))
        assertEquals("SNOW", shortConditionCode(WeatherCondition.Snow))
        assertEquals("SLEET", shortConditionCode(WeatherCondition.Sleet))
        assertEquals("WINDY", shortConditionCode(WeatherCondition.Windy))
        assertEquals("FAIR", shortConditionCode(WeatherCondition.Unknown))
    }

    @Test
    fun widestCodeFitsTheDailyColumn() {
        // Barlow Condensed Bold, measured with fontTools: the widest full word averages
        // 475/1000 em, so at 14sp one char is 475/1000 * 14 = 6.65dp, plus
        // the bodyMedium letter spacing of 0.25sp per char.
        val advanceDpPerChar = 475.0 / 1000.0 * 14.0 + 0.25
        var widest = 0
        for (condition in WeatherCondition.values()) {
            widest = maxOf(widest, shortConditionCode(condition).length)
        }
        assertEquals(8, widest)
        val widestWidthDp = widest * advanceDpPerChar
        // Build 1 column budget (see DailyShortCodes.kt): the condition
        // column is screen width - 302dp (32dp list padding + 28dp card
        // padding + 238dp fixed columns + 4dp end padding) — 109dp on a
        // 411dp screen, 58dp on a 360dp screen. The widest code must fit
        // even the tighter 360dp column.
        assertTrue("widest code renders $widestWidthDp dp, over the 58dp 360dp column", widestWidthDp < 58.0)
        // And the full names it replaces would NOT have fit at 360dp:
        // the longest full name is 13 chars ("PARTLY CLOUDY",
        // "FREEZING RAIN").
        assertTrue("13 chars at 14sp must exceed the 58dp column", 13 * advanceDpPerChar > 58.0)
        // But at 411dp the same 13 chars DO fit now (109dp column) —
        // that is the point of the Build 1 trims.
        assertTrue("13 chars at 14sp must fit the 109dp column", 13 * advanceDpPerChar < 109.0)
    }
}
