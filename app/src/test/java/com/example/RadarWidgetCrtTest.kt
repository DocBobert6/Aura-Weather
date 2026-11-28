package com.example

import com.example.ui.radar.engine.CrtFilter
import com.example.ui.widget.RadarWidgetCrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Widget-only radar CRT params (0.4.2 widget fix batch, audit #3
 * item 4): the widget bake must be LIGHTER than the in-app filter —
 * the full-size numbers read as black striping + a grille grid on
 * the small dark basemap — while the CRT stays faintly visible and
 * the in-app [CrtFilter] values stay exactly where they were.
 */
class RadarWidgetCrtTest {

    @Test
    fun scanlineAlphaIsStrictlyBelowInApp() {
        assertTrue(
            "widget scanline alpha ${RadarWidgetCrt.SCANLINE_ALPHA} must be below " +
                "in-app ${CrtFilter.SCANLINE_ALPHA}",
            RadarWidgetCrt.SCANLINE_ALPHA < CrtFilter.SCANLINE_ALPHA
        )
    }

    @Test
    fun scanlineAlphaIsStillVisible() {
        assertTrue(
            "widget scanline alpha must stay above 0 (lighter, not gone)",
            RadarWidgetCrt.SCANLINE_ALPHA > 0f
        )
        assertEquals(0.05f, RadarWidgetCrt.SCANLINE_ALPHA, 0.0001f)
    }

    @Test
    fun grilleIsDroppedBelowInApp() {
        assertTrue(
            "widget grille alpha ${RadarWidgetCrt.GRILLE_ALPHA} must be below " +
                "in-app ${CrtFilter.GRILLE_ALPHA}",
            RadarWidgetCrt.GRILLE_ALPHA < CrtFilter.GRILLE_ALPHA
        )
        assertEquals(0f, RadarWidgetCrt.GRILLE_ALPHA, 0.0001f)
    }

    @Test
    fun scanlineGeometryMatchesInAppPitch() {
        // Same pitch / line as in-app: only the alpha is lighter.
        assertEquals(CrtFilter.SCANLINE_SPACING_DP, RadarWidgetCrt.SCANLINE_SPACING_DP, 0.0001f)
        assertEquals(CrtFilter.SCANLINE_THICKNESS_DP, RadarWidgetCrt.SCANLINE_THICKNESS_DP, 0.0001f)
        // At the widget bitmap's assumed density ~2.6: ~7.8px pitch, ~2.6px line.
        assertEquals(7.8f, RadarWidgetCrt.scanlineSpacingPx(2.6f), 0.001f)
        assertEquals(2.6f, RadarWidgetCrt.scanlineThicknessPx(2.6f), 0.001f)
    }

    @Test
    fun scanlineCountCoversWidgetHeight() {
        // 290px tall widget bitmap at density 2.6: 290 / 7.8 = 37 lines.
        assertEquals(37, RadarWidgetCrt.scanlineCount(290f, 2.6f))
    }

    @Test
    fun paramsAreValid() {
        assertTrue(RadarWidgetCrt.isValid())
    }

    @Test
    fun inAppFilterUnchanged() {
        // Guard: this batch must not have lightened the in-app filter.
        assertEquals(0.10f, CrtFilter.SCANLINE_ALPHA, 0.0001f)
        assertEquals(0.03f, CrtFilter.GRILLE_ALPHA, 0.0001f)
        assertEquals(0.03f, CrtFilter.PHOSPHOR_TINT_ALPHA, 0.0001f)
    }
}
