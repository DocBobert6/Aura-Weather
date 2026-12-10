package com.example

import com.example.ui.radar.engine.CrtFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-Kotlin tests for the 90s CRT filter parameters ([CrtFilter]).
 * Run locally with run-pure-tests-crt-filter.sh (kotlinc + JUnit);
 * the draw layer itself is verified by CI (it compiles against the
 * real Compose runtime there).
 */
class CrtFilterTest {

    @Test
    fun `filter is on by default`() {
        assertTrue(CrtFilter.DEFAULT_ENABLED)
    }

    @Test
    fun `all parameters are in their valid ranges`() {
        assertTrue(CrtFilter.isValid())
    }

    @Test
    fun `scanline pitch is 3dp with a 1dp line at 0_10 alpha`() {
        assertEquals(3f, CrtFilter.SCANLINE_SPACING_DP, 0f)
        assertEquals(1f, CrtFilter.SCANLINE_THICKNESS_DP, 0f)
        assertEquals(0.10f, CrtFilter.SCANLINE_ALPHA, 0f)
    }

    @Test
    fun `aperture grille is fainter than the scanlines`() {
        assertEquals(3f, CrtFilter.GRILLE_SPACING_DP, 0f)
        assertEquals(1f, CrtFilter.GRILLE_THICKNESS_DP, 0f)
        assertEquals(0.03f, CrtFilter.GRILLE_ALPHA, 0f)
        assertTrue(CrtFilter.GRILLE_ALPHA < CrtFilter.SCANLINE_ALPHA)
    }

    @Test
    fun `vignette peaks at 0_28 black at the corners`() {
        assertEquals(0.28f, CrtFilter.VIGNETTE_EDGE_ALPHA, 0f)
        assertEquals(0.55f, CrtFilter.VIGNETTE_INNER_FRACTION, 0f)
    }

    @Test
    fun `phosphor tint is a warm white at 0_03 alpha`() {
        assertEquals(0xFFFFF3D6L, CrtFilter.PHOSPHOR_TINT_ARGB)
        assertEquals(0.03f, CrtFilter.PHOSPHOR_TINT_ALPHA, 0f)
    }

    @Test
    fun `spacing converts with density`() {
        // At density 2.625 (a ~400 dpi phone) a 3dp pitch is ~7.9px.
        assertEquals(7.875f, CrtFilter.scanlineSpacingPx(2.625f), 0.001f)
        assertEquals(2.625f, CrtFilter.scanlineThicknessPx(2.625f), 0.001f)
        assertEquals(7.875f, CrtFilter.grilleSpacingPx(2.625f), 0.001f)
    }

    @Test
    fun `scanline and grille counts cover the layer`() {
        // 2400px tall at density 2.625: 2400 / 7.875 = ~304 lines.
        assertEquals(304, CrtFilter.scanlineCount(2400f, 2.625f))
        // 1080px wide: 1080 / 7.875 = ~137 stripes.
        assertEquals(137, CrtFilter.grilleLineCount(1080f, 2.625f))
        // Degenerate sizes draw nothing, never a negative count.
        assertEquals(0, CrtFilter.scanlineCount(0f, 2.625f))
        assertEquals(0, CrtFilter.grilleLineCount(0f, 2.625f))
    }

    @Test
    fun `vignette is transparent inside the inner fraction and full at the corner`() {
        assertEquals(0f, CrtFilter.vignetteAlphaAt(0f), 0f)
        assertEquals(0f, CrtFilter.vignetteAlphaAt(0.55f), 0f)
        assertEquals(0.28f, CrtFilter.vignetteAlphaAt(1f), 0.001f)
        // Halfway through the ramp: half the edge alpha.
        assertEquals(0.14f, CrtFilter.vignetteAlphaAt(0.775f), 0.001f)
        // Past the corner clamps at the edge alpha.
        assertEquals(0.28f, CrtFilter.vignetteAlphaAt(1.5f), 0.001f)
    }

    @Test
    fun `vignette stops pin the 55 percent rule`() {
        // The layer draws these stops on a gradient whose radius is
        // the full centre-to-corner distance, so the fractions ARE
        // centre-to-corner fractions: transparent until 55%, then a
        // straight ramp to 0.28 at the corner.
        val stops = CrtFilter.vignetteStops()
        assertEquals(4, stops.size)
        assertEquals(0f, stops[0].first, 0f)
        assertEquals(0f, stops[0].second, 0f)
        assertEquals(0.55f, stops[1].first, 0f)
        assertEquals(0f, stops[1].second, 0f)
        assertEquals(0.775f, stops[2].first, 0.001f)
        assertEquals(0.14f, stops[2].second, 0.001f)
        assertEquals(1f, stops[3].first, 0f)
        assertEquals(0.28f, stops[3].second, 0.001f)
        // Every stop matches the helper, so the drawn gradient and the
        // documented ramp can never drift apart.
        stops.forEach { (fraction, alpha) ->
            assertEquals(CrtFilter.vignetteAlphaAt(fraction), alpha, 0.001f)
        }
    }

    @Test
    fun `centre-to-corner distance is the vignette gradient radius`() {
        // 1080x2400 layer: corner distance is sqrt(540^2 + 1200^2) = ~1316.2.
        // The layer uses this as the gradient radius, so the stop
        // fractions are centre-to-corner fractions.
        assertEquals(1316.2f, CrtFilter.cornerDistancePx(1080f, 2400f), 0.5f)
    }

    @Test
    fun `vignette alpha never decreases toward the corner`() {
        var previous = 0f
        var f = 0f
        while (f <= 1.001f) {
            val alpha = CrtFilter.vignetteAlphaAt(f)
            assertTrue("alpha fell at $f: $alpha < $previous", alpha >= previous)
            assertTrue(alpha <= CrtFilter.VIGNETTE_EDGE_ALPHA)
            previous = alpha
            f += 0.05f
        }
    }

    // ---- Build 3 (v0.5.3): per-screen strengths, pinned separately ----

    @Test
    fun `radar strength is the existing tuning pinned`() {
        // scanlines 0.10, grille 0.03, tint 0.03, vignette 0.28 edge.
        val radar = CrtFilter.RADAR_STRENGTH
        assertEquals(0.10f, radar.scanlineAlpha, 0f)
        assertEquals(0.03f, radar.grilleAlpha, 0f)
        assertEquals(0.03f, radar.tintAlpha, 0f)
        assertEquals(0.28f, radar.vignetteEdgeAlpha, 0f)
        assertEquals(0.02f, radar.grainAlpha, 0f)
        assertEquals(1.0f, radar.fringeMaxDp, 0f)
        assertEquals(0.05f, radar.fringeAlpha, 0f)
        assertTrue(radar.isValid())
    }

    @Test
    fun `app-wide strength is lighter than radar on every stage`() {
        val appWide = CrtFilter.APP_WIDE_STRENGTH
        assertEquals(0.06f, appWide.scanlineAlpha, 0f)
        assertEquals(0.02f, appWide.grilleAlpha, 0f)
        assertEquals(0.02f, appWide.tintAlpha, 0f)
        assertEquals(0.20f, appWide.vignetteEdgeAlpha, 0f)
        assertEquals(0.015f, appWide.grainAlpha, 0f)
        assertEquals(0.75f, appWide.fringeMaxDp, 0f)
        assertEquals(0.04f, appWide.fringeAlpha, 0f)
        assertTrue(appWide.isValid())
        val radar = CrtFilter.RADAR_STRENGTH
        assertTrue(appWide.scanlineAlpha < radar.scanlineAlpha)
        assertTrue(appWide.grilleAlpha < radar.grilleAlpha)
        assertTrue(appWide.tintAlpha < radar.tintAlpha)
        assertTrue(appWide.vignetteEdgeAlpha < radar.vignetteEdgeAlpha)
        assertTrue(appWide.grainAlpha < radar.grainAlpha)
        assertTrue(appWide.fringeMaxDp < radar.fringeMaxDp)
        assertTrue(appWide.fringeAlpha < radar.fringeAlpha)
    }

    @Test
    fun `text-dense strength is the lightest of the three`() {
        val dense = CrtFilter.TEXT_DENSE_STRENGTH
        assertEquals(0.04f, dense.scanlineAlpha, 0f)
        assertEquals(0.015f, dense.grilleAlpha, 0f)
        assertEquals(0.015f, dense.tintAlpha, 0f)
        assertEquals(0.14f, dense.vignetteEdgeAlpha, 0f)
        assertEquals(0.01f, dense.grainAlpha, 0f)
        assertEquals(0.5f, dense.fringeMaxDp, 0f)
        assertEquals(0.03f, dense.fringeAlpha, 0f)
        assertTrue(dense.isValid())
        val appWide = CrtFilter.APP_WIDE_STRENGTH
        assertTrue(dense.scanlineAlpha < appWide.scanlineAlpha)
        assertTrue(dense.grilleAlpha < appWide.grilleAlpha)
        assertTrue(dense.vignetteEdgeAlpha < appWide.vignetteEdgeAlpha)
        assertTrue(dense.grainAlpha < appWide.grainAlpha)
    }

    @Test
    fun `guard - radar and app-wide numbers are asserted independently`() {
        // A tune to one must never silently move the other: every
        // field of each tuning is pinned in its own test above, and
        // here the two tunings are asserted to be different objects
        // with different values on every field — so changing a
        // shared constant or aliasing one tuning to the other fails.
        val radar = CrtFilter.RADAR_STRENGTH
        val appWide = CrtFilter.APP_WIDE_STRENGTH
        val dense = CrtFilter.TEXT_DENSE_STRENGTH
        assertTrue(radar != appWide)
        assertTrue(radar != dense)
        assertTrue(appWide != dense)
        assertTrue(radar.scanlineAlpha != appWide.scanlineAlpha)
        assertTrue(radar.grilleAlpha != appWide.grilleAlpha)
        assertTrue(radar.tintAlpha != appWide.tintAlpha)
        assertTrue(radar.vignetteEdgeAlpha != appWide.vignetteEdgeAlpha)
        assertTrue(radar.grainAlpha != appWide.grainAlpha)
        assertTrue(radar.fringeMaxDp != appWide.fringeMaxDp)
        assertTrue(radar.fringeAlpha != appWide.fringeAlpha)
        // And the legacy constants are the radar numbers, not the
        // app-wide ones — the two sources of truth agree on radar.
        assertEquals(CrtFilter.SCANLINE_ALPHA, radar.scanlineAlpha, 0f)
        assertEquals(CrtFilter.GRILLE_ALPHA, radar.grilleAlpha, 0f)
        assertEquals(CrtFilter.PHOSPHOR_TINT_ALPHA, radar.tintAlpha, 0f)
        assertEquals(CrtFilter.VIGNETTE_EDGE_ALPHA, radar.vignetteEdgeAlpha, 0f)
        assertTrue(CrtFilter.SCANLINE_ALPHA != appWide.scanlineAlpha)
        assertTrue(CrtFilter.VIGNETTE_EDGE_ALPHA != appWide.vignetteEdgeAlpha)
    }

    @Test
    fun `strengthFor resolves every screen`() {
        assertEquals(CrtFilter.RADAR_STRENGTH, CrtFilter.strengthFor(CrtFilter.CrtScreen.Radar))
        assertEquals(CrtFilter.APP_WIDE_STRENGTH, CrtFilter.strengthFor(CrtFilter.CrtScreen.Home))
        assertEquals(CrtFilter.APP_WIDE_STRENGTH, CrtFilter.strengthFor(CrtFilter.CrtScreen.AirSky))
        assertEquals(CrtFilter.TEXT_DENSE_STRENGTH, CrtFilter.strengthFor(CrtFilter.CrtScreen.Alerts))
        assertEquals(CrtFilter.TEXT_DENSE_STRENGTH, CrtFilter.strengthFor(CrtFilter.CrtScreen.Settings))
    }

    @Test
    fun `invalid strength fails validation`() {
        assertTrue(!CrtFilter.RADAR_STRENGTH.copy(scanlineAlpha = 1.5f).isValid())
        assertTrue(!CrtFilter.APP_WIDE_STRENGTH.copy(grainAlpha = -0.1f).isValid())
        assertTrue(!CrtFilter.TEXT_DENSE_STRENGTH.copy(fringeMaxDp = -1f).isValid())
    }

    // ---- Build 3: sinusoidal scanline profile ----

    @Test
    fun `sinusoidal scanline profile is a smooth wave not hard lines`() {
        // 8 samples over one pitch at radar strength (peak 0.10).
        val profile = CrtFilter.scanlineProfile(8)
        assertEquals(8, profile.size)
        // Peak at phase 0, zero at the middle, peak again at the end.
        assertEquals(0.10f, profile[0], 0.001f)
        assertEquals(0f, profile[4], 0.001f)
        // Quarter points are exactly half the peak (cos pi/2 = 0).
        assertEquals(0.05f, profile[2], 0.001f)
        assertEquals(0.05f, profile[6], 0.001f)
        // Smooth: strictly decreasing over the first half, strictly
        // increasing over the second half — no step, no plateau.
        for (i in 0 until 4) {
            assertTrue("profile rose at $i: ${profile[i + 1]} >= ${profile[i]}", profile[i + 1] < profile[i])
        }
        for (i in 4 until 7) {
            assertTrue("profile fell at $i: ${profile[i + 1]} <= ${profile[i]}", profile[i + 1] > profile[i])
        }
        // Symmetric: first and second halves mirror each other.
        assertEquals(profile[1], profile[7], 0.001f)
        assertEquals(profile[2], profile[6], 0.001f)
        assertEquals(profile[3], profile[5], 0.001f)
        // Every sample stays inside the peak.
        profile.forEach { assertTrue(it in 0f..0.10f) }
    }

    @Test
    fun `scanline alpha table scales with strength`() {
        val radar = CrtFilter.scanlineProfile(8, CrtFilter.RADAR_STRENGTH)
        val dense = CrtFilter.scanlineProfile(8, CrtFilter.TEXT_DENSE_STRENGTH)
        assertEquals(0.10f, radar[0], 0.001f)
        assertEquals(0.04f, dense[0], 0.001f)
        assertEquals(0f, dense[4], 0.001f)
        // Same shape, different peak — the wave is the strength.
        for (i in radar.indices) {
            assertEquals(radar[i] * 0.4f, dense[i], 0.001f)
        }
        assertEquals(emptyList<Float>(), CrtFilter.scanlineProfile(1))
    }

    @Test
    fun `scanline alpha is periodic in the pitch`() {
        val density = 2.625f
        val pitch = CrtFilter.scanlineSpacingPx(density)
        // Peak at the boundary, zero halfway through, peak again.
        assertEquals(0.10f, CrtFilter.scanlineAlphaAt(0f, density), 0.001f)
        assertEquals(0f, CrtFilter.scanlineAlphaAt(pitch / 2f, density), 0.001f)
        assertEquals(0.10f, CrtFilter.scanlineAlphaAt(pitch, density), 0.001f)
        assertEquals(0.10f, CrtFilter.scanlineAlphaAt(3f * pitch, density), 0.001f)
        // Quarter pitch is half the peak; negative y wraps the same.
        assertEquals(0.05f, CrtFilter.scanlineAlphaAt(pitch / 4f, density), 0.001f)
        assertEquals(
            CrtFilter.scanlineAlphaAt(pitch / 4f, density),
            CrtFilter.scanlineAlphaAt(-3f * pitch / 4f, density),
            0.001f
        )
    }

    @Test
    fun `wave gradient stops pin the smooth wave`() {
        val stops = CrtFilter.scanlineGradientStops()
        assertEquals(5, stops.size)
        assertEquals(0f, stops[0].first, 0f)
        assertEquals(0.10f, stops[0].second, 0.001f)
        assertEquals(0.25f, stops[1].first, 0f)
        assertEquals(0.05f, stops[1].second, 0.001f)
        assertEquals(0.5f, stops[2].first, 0f)
        assertEquals(0f, stops[2].second, 0.001f)
        assertEquals(0.75f, stops[3].first, 0f)
        assertEquals(0.05f, stops[3].second, 0.001f)
        assertEquals(1f, stops[4].first, 0f)
        assertEquals(0.10f, stops[4].second, 0.001f)
        // Grille stops share the shape at the fainter grille alpha.
        val grille = CrtFilter.grilleGradientStops()
        assertEquals(0.03f, grille[0].second, 0.001f)
        assertEquals(0f, grille[2].second, 0.001f)
        // Every stop matches the wave helper, so the drawn gradient
        // and the documented profile can never drift apart.
        stops.forEach { (fraction, alpha) ->
            assertEquals(CrtFilter.scanlineAlphaAt(fraction * CrtFilter.scanlineSpacingPx(1f), 1f), alpha, 0.001f)
        }
    }

    // ---- Build 3: grain bounds ----

    @Test
    fun `grain values stay in bounds and are deterministic`() {
        for (x in -2..10) {
            for (y in -2..10) {
                for (frame in 0 until 16) {
                    val value = CrtFilter.grainValue(x, y, frame)
                    assertTrue("grain out of bounds at $x,$y,$frame: $value", value in 0f..1f)
                    assertEquals(value, CrtFilter.grainValue(x, y, frame), 0f)
                }
            }
        }
        // The noise actually varies across cells and frames — it is
        // not a constant masquerading as noise.
        val values = (0 until 16).map { CrtFilter.grainValue(it, 0, 0) }.toSet()
        assertTrue(values.size > 8)
        val frames = (0 until 16).map { CrtFilter.grainValue(3, 5, it) }.toSet()
        assertTrue(frames.size > 8)
    }

    @Test
    fun `grain alpha never exceeds the strength grain alpha`() {
        for (x in 0 until 20) {
            for (y in 0 until 20) {
                for (frame in 0 until 16) {
                    val alpha = CrtFilter.grainAlphaAt(x, y, frame)
                    assertTrue(alpha in 0f..CrtFilter.RADAR_STRENGTH.grainAlpha)
                    assertTrue(CrtFilter.grainAlphaAt(x, y, frame, CrtFilter.TEXT_DENSE_STRENGTH) <= 0.01f)
                }
            }
        }
    }

    @Test
    fun `grain frame advances every 250ms over a 4s cycle`() {
        assertEquals(0, CrtFilter.grainFrameFor(0L))
        assertEquals(0, CrtFilter.grainFrameFor(249L))
        assertEquals(1, CrtFilter.grainFrameFor(250L))
        assertEquals(2, CrtFilter.grainFrameFor(500L))
        assertEquals(15, CrtFilter.grainFrameFor(3999L))
        assertEquals(0, CrtFilter.grainFrameFor(4000L))
        assertEquals(0, CrtFilter.grainFrameFor(8000L))
        assertEquals(250L, CrtFilter.GRAIN_FRAME_MS)
        assertEquals(16, CrtFilter.GRAIN_FRAMES_PER_CYCLE)
        assertEquals(12f, CrtFilter.GRAIN_CELL_DP, 0f)
        assertEquals(31.5f, CrtFilter.grainCellSizePx(2.625f), 0.001f)
    }

    // ---- Build 3: fringing offsets ----

    @Test
    fun `fringing is zero at the centre and max at the corner`() {
        val density = 2.625f
        assertEquals(0f, CrtFilter.fringeOffsetPx(0f, density), 0f)
        // Quadratic growth: halfway out is a quarter of the max.
        assertEquals(0.65625f, CrtFilter.fringeOffsetPx(0.5f, density), 0.001f)
        // Corner: 1dp x density 2.625 = 2.625px at radar strength.
        assertEquals(2.625f, CrtFilter.fringeOffsetPx(1f, density), 0.001f)
        // Past the corner clamps at the max.
        assertEquals(2.625f, CrtFilter.fringeOffsetPx(1.5f, density), 0.001f)
        // Lighter screens fringe less: app-wide 0.75dp, text-dense 0.5dp.
        assertEquals(1.96875f, CrtFilter.fringeOffsetPx(1f, density, CrtFilter.APP_WIDE_STRENGTH), 0.001f)
        assertEquals(1.3125f, CrtFilter.fringeOffsetPx(1f, density, CrtFilter.TEXT_DENSE_STRENGTH), 0.001f)
    }

    @Test
    fun `fringing offsets grow monotonically toward the edge`() {
        var previous = 0f
        var f = 0f
        while (f <= 1.001f) {
            val offset = CrtFilter.fringeOffsetPx(f, 2.625f)
            assertTrue("fringe fell at $f", offset >= previous)
            assertTrue(offset <= CrtFilter.RADAR_STRENGTH.fringeMaxDp * 2.625f)
            previous = offset
            f += 0.05f
        }
        assertEquals(0f, CrtFilter.fringeAlphaAt(0f), 0f)
        assertEquals(0.05f, CrtFilter.fringeAlphaAt(1f), 0.001f)
        assertEquals(0.0125f, CrtFilter.fringeAlphaAt(0.5f), 0.001f)
    }

    // ---- Build 3: vignette unchanged, strength-aware ----

    @Test
    fun `vignette is unchanged at radar tuning and lighter app-wide`() {
        // The legacy no-arg helpers still return the radar ramp.
        assertEquals(0f, CrtFilter.vignetteAlphaAt(0.55f), 0f)
        assertEquals(0.28f, CrtFilter.vignetteAlphaAt(1f), 0.001f)
        assertEquals(0.14f, CrtFilter.vignetteAlphaAt(0.775f), 0.001f)
        assertEquals(CrtFilter.vignetteStops(), CrtFilter.vignetteStops(CrtFilter.RADAR_STRENGTH))
        // The same ramp shape at the lighter app-wide / text-dense edges.
        assertEquals(0.20f, CrtFilter.vignetteAlphaAt(1f, CrtFilter.APP_WIDE_STRENGTH), 0.001f)
        assertEquals(0.10f, CrtFilter.vignetteAlphaAt(0.775f, CrtFilter.APP_WIDE_STRENGTH), 0.001f)
        assertEquals(0.14f, CrtFilter.vignetteAlphaAt(1f, CrtFilter.TEXT_DENSE_STRENGTH), 0.001f)
        assertEquals(0f, CrtFilter.vignetteAlphaAt(0.55f, CrtFilter.APP_WIDE_STRENGTH), 0f)
        val stops = CrtFilter.vignetteStops(CrtFilter.APP_WIDE_STRENGTH)
        assertEquals(0.20f, stops[3].second, 0.001f)
        assertEquals(0.10f, stops[2].second, 0.001f)
    }
}
