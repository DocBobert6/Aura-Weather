package com.example.ui.widget

/**
 * Widget-only CRT parameters for the radar widget bake
 * ([RadarWidgetCompositor.bakeCrt]) — 0.4.2 widget fix batch, audit #3
 * item 4.
 *
 * Why widget-only: the in-app filter ([CrtFilter]) is tuned for a
 * ~400 dpi phone screen, where a 3dp pitch / 1dp line at 0.10 alpha
 * reads as faint phosphor gaps. Baked onto the widget's 830x290
 * bitmap over the dark Esri basemap, those same numbers read as
 * black striping — ~2.6px lines every ~7.8px — plus a visible
 * grille grid (audit #3, Robert's 2026-11-28 screenshot). The
 * widget is small and dark, so the mask must be lighter, not gone:
 * it is still a retro widget, and the baked label text must stay
 * readable.
 *
 * Lighter values (in-app [CrtFilter] values in brackets):
 * - Scanlines: same 3dp pitch / 1dp line, alpha 0.05 [0.10] — half
 *   strength, still faintly visible.
 * - Aperture grille: DROPPED, alpha 0.0 [0.03] — the vertical
 *   stripes at this pitch were the grid the audit saw, and the
 *   scanlines alone carry the retro read. The compositor skips the
 *   grille pass entirely when this is 0, so no grille pixels are
 *   baked at all. (Re-enable by raising this above 0; the pitch /
 *   thickness stay 3dp / 1dp, matching the in-app grille geometry.)
 * - Phosphor tint and vignette are NOT lightened here: they stay
 *   the in-app [CrtFilter] numbers, drawn by the compositor
 *   unchanged. Only the scanline / grille mask is widget-only.
 *
 * Pure Kotlin, no Android imports — unit-testable
 * ([RadarWidgetCrtTest]). The in-app [CrtFilter] is untouched.
 */
object RadarWidgetCrt {

    const val SCANLINE_SPACING_DP = 3f
    const val SCANLINE_THICKNESS_DP = 1f

    /** Half the in-app scanline alpha (CrtFilter.SCANLINE_ALPHA = 0.10f). */
    const val SCANLINE_ALPHA = 0.05f

    /** Grille dropped for the widget bake (in-app CrtFilter.GRILLE_ALPHA = 0.03f). */
    const val GRILLE_ALPHA = 0f

    /** Grille geometry, kept so the grille can be re-enabled without re-deriving it. */
    const val GRILLE_SPACING_DP = 3f
    const val GRILLE_THICKNESS_DP = 1f

    /** Scanline pitch in px for a display density. */
    fun scanlineSpacingPx(density: Float): Float = SCANLINE_SPACING_DP * density

    /** Scanline thickness in px for a display density. */
    fun scanlineThicknessPx(density: Float): Float = SCANLINE_THICKNESS_DP * density

    /** Aperture-grille pitch in px for a display density. */
    fun grilleSpacingPx(density: Float): Float = GRILLE_SPACING_DP * density

    /** Aperture-grille thickness in px for a display density. */
    fun grilleThicknessPx(density: Float): Float = GRILLE_THICKNESS_DP * density

    /** How many horizontal scanlines cover a layer [heightPx] tall. */
    fun scanlineCount(heightPx: Float, density: Float): Int =
        (heightPx / scanlineSpacingPx(density)).toInt().coerceAtLeast(0)

    /** Sanity: spacing exceeds line thickness, alphas are 0..1, scanlines still visible. */
    fun isValid(): Boolean =
        SCANLINE_SPACING_DP > SCANLINE_THICKNESS_DP &&
            SCANLINE_THICKNESS_DP > 0f &&
            GRILLE_SPACING_DP > GRILLE_THICKNESS_DP &&
            GRILLE_THICKNESS_DP > 0f &&
            SCANLINE_ALPHA in 0f..1f &&
            GRILLE_ALPHA in 0f..1f &&
            SCANLINE_ALPHA > 0f
}
