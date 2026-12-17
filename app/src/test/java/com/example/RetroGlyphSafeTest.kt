package com.example

import com.example.ui.widget.retroCaps
import com.example.ui.widget.retroGlyphSafe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Pure tests for the Build 5 glyph/caps rules. Coverage was verified
 * from both TTF cmaps (Fjalla One Regular, Barlow Condensed Bold):
 * digits, degree, %, /, :, -, +, middot, parentheses, accented Latin,
 * micro sign, superscript 1/2/3, en/em dashes, ellipsis, bullet,
 * curly quotes, multiply and minus signs are present in BOTH faces
 * and pass through untouched. The one gap is subscript digits in
 * Barlow Condensed, so those still fold to plain digits. Caps are
 * enforced by retroCaps, since both faces have real lowercase.
 */
class RetroGlyphSafeTest {

    @Test
    fun testRetroGlyphSafe_microAndSuperscript3Survive() {
        // Both faces carry µ and ³ now; the app still writes UG/M3
        // (all-caps presentation), but nothing forces the rewrite.
        assertEquals("12.3 µg/m³", retroGlyphSafe("12.3 µg/m³"))
    }

    @Test
    fun testRetroGlyphSafe_superscriptsSurvive() {
        assertEquals("¹ ² ³", retroGlyphSafe("¹ ² ³"))
    }

    @Test
    fun testRetroGlyphSafe_subscriptsFold() {
        assertEquals("O3 Level", retroGlyphSafe("O₃ Level"))
        assertEquals("H2O", retroGlyphSafe("H₂O"))
        assertEquals("0123456789", retroGlyphSafe("₀₁₂₃₄₅₆₇₈₉"))
    }

    @Test
    fun testRetroGlyphSafe_middotSurvives() {
        assertEquals("LIVE NOW · 14:00", retroGlyphSafe("LIVE NOW · 14:00"))
    }

    @Test
    fun testRetroGlyphSafe_multiplyAndMinusSurvive() {
        assertEquals("2×2", retroGlyphSafe("2×2"))
        assertEquals("5−3", retroGlyphSafe("5−3"))
    }

    @Test
    fun testRetroGlyphSafe_dashesAndEllipsisSurvive() {
        assertEquals("A—B–C…", retroGlyphSafe("A—B–C…"))
    }

    @Test
    fun testRetroGlyphSafe_noSubscriptRemains() {
        val result = retroGlyphSafe("µg/m³ – — … · × − ¹²³ ₀₃")
        listOf('₀', '₁', '₂', '₃').forEach { ch ->
            assertFalse("U+${ch.code.toString(16).uppercase()} survived", result.contains(ch))
        }
        assertEquals("µg/m³ – — … · × − ¹²³ 03", result)
    }

    @Test
    fun testRetroGlyphSafe_inkedCharsSurvive() {
        assertEquals("72°F", retroGlyphSafe("72°F"))
        assertEquals("Cached • 5m ago", retroGlyphSafe("Cached • 5m ago"))
        assertEquals("COULDN’T LOAD", retroGlyphSafe("COULDN’T LOAD"))
        assertEquals("“QUOTED”", retroGlyphSafe("“QUOTED”"))
        assertEquals("CAFÉ 25° 50% (1/2) +3 -2:30", retroGlyphSafe("CAFÉ 25° 50% (1/2) +3 -2:30"))
    }

    @Test
    fun testRetroCaps_forcesAllCaps() {
        assertEquals("FEELS LIKE 25°", retroCaps("Feels like 25°"))
        assertEquals("CRITTENDEN, KY", retroCaps("Crittenden, KY"))
        assertEquals("12.3 UG/M3", retroCaps("12.3 ug/m3"))
        assertEquals("", retroCaps(""))
    }
}
