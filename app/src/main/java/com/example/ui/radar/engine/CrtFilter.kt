package com.example.ui.radar.engine

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * 90s CRT filter parameters — the mask part of a period CRT, plus
 * (Build 4, v0.5.4) the pixel-level softness and bloom passes.
 *
 * The filter is a static overlay drawn between the screen content and
 * the chrome: horizontal scanlines, a vertical aperture-grille mask,
 * a warm phosphor tint and a vignette. Since Build 3 (v0.5.3) it
 * covers the whole app — applied once at the navigation level in
 * [WeatherNavDisplay] (above the current screen, below the header /
 * ticker / nav bar), with the radar tab keeping its own in-screen
 * layer at the radar tuning. The overlay never reads the screen's
 * pixels, so the mask stages alone cannot blur or soften anything
 * underneath — Build 4 adds a real pixel pass ([CrtFilterLayer]'s
 * `crtTubeSoftness` modifier): an Android [RenderEffect] blur of
 * the composited content (softness) plus a thresholded bloom
 * (bright yellows / whites bloom softly, dark navy stays clean),
 * both gated to API 31+ ([RENDER_EFFECT_MIN_API]) and a no-op
 * below it — minSdk is 24, so older devices simply get the mask
 * stages, exactly as in 0.5.3.
 *
 * Device verdict, 0.5.3 (Robert, 2026-12-10): "isn't quite the
 * best or era accurate, and it's hardly noticable. But what is
 * noticeable just appears to be like a grid." The grille stripes
 * crossed with the scanlines read as a mesh, while the soft tube
 * elements were too weak to register. Build 4 (Robert, 2026-12-10):
 * "I like that blur and glow that it has in the reference photo for
 * sure." — that APPROVES blur + glow for this treatment and
 * REVERSES the 2026-11-17 glow cancellation. The grille is OFF
 * (0.0) on the app-wide and text-dense tunings; the radar keeps
 * its 0.03 grille, which did not read as a grid in the device
 * screenshots. Reference photo: a real WS4000 Regional Observations
 * broadcast — soft horizontal banding, bright yellows bleeding
 * softly into the dark (halation), soft edges, slight vignette,
 * warm colours, NO vertical grid anywhere.
 *
 * Pure Kotlin, no Compose / Android imports, so every number here is
 * unit-testable ([CrtFilterTest]) and adjustable from one place. All
 * spacings are in dp and converted with the display density at draw
 * time; all alphas are 0..1 fractions.
 *
 * Numbers (chosen for a ~400 dpi phone screen — at density 2.625 a
 * 3dp pitch is ~8px, a 1dp line ~2.6px):
 * - Scanlines: 3dp pitch, 1dp line, 0.10 alpha on radar — visible on
 *   the dark radar basemap without banding the dBZ colours.
 * - Aperture grille: 3dp pitch, 1dp line, 0.03 alpha on radar — about
 *   a third of the scanline strength, so the vertical stripes read as
 *   phosphor mask, not a grid. (A Trinitron-style grille is vertical
 *   stripes only; a shadow-mask dot grid would need both axes at full
 *   strength and would moire at this pitch.) OFF (0.0) on the
 *   app-wide and text-dense tunings since Build 4 — the grille +
 *   scanlines crossed into a visible mesh on app screens.
 * - Phosphor tint: warm white 0xFFFFF3D6 at 0.03 alpha — a whisper of
 *   warm glass over the whole map. The radar tint stays 0.03: the
 *   number is shared with the radar widget bake
 *   ([RadarWidgetCompositor] draws the in-app tint and vignette
 *   unchanged), and the widget bake stays unchanged in this build —
 *   so the radar tint and vignette are frozen, and the strengthening
 *   lands on the app-wide / text-dense tunings instead (0.025 /
 *   0.02), under the radar ceiling.
 * - Vignette: transparent until 55% of the way from centre to corner,
 *   ramping to 0.28 black at the corner ([vignetteAlphaAt] defines the
 *   ramp; [vignetteStops] is the gradient-stop table the layer draws).
 *   The gradient radius is the FULL centre-to-corner distance, so the
 *   stop fractions are centre-to-corner fractions. (The first version
 *   drew a plain two-stop gradient on a 0.75x radius instead, which
 *   darkened from the centre — at 55% of centre-to-corner it was
 *   already ~0.21 black. Fixed in the 0.3.0 batch.)
 * - Softness blur (Build 4): a real RenderEffect blur of the
 *   composited content — 0.5dp on app-wide screens and radar
 *   (small map labels stay legible), 0.25dp on text-dense screens
 *   (small Barlow Condensed text stays legible).
 * - Bloom (Build 4): a thresholded bloom — the content is blurred
 *   at the strength's glow radius, passed through a threshold
 *   ([GLOW_THRESHOLD]) so only brights survive, and Screen-blended
 *   back over the softened content at the strength's glow alpha.
 *   Dark navy contributes ~nothing ([bloomContribution]), so the
 *   basemap and navy panels stay clean while yellow headers, white
 *   text and bright icons halo softly, the way the reference photo's
 *   numbers bleed into the dark.
 *
 * Build 3 chain additions (all pure, all in this file):
 * - Soft scanlines: the scanline alpha is a smooth sinusoidal wave
 *   over each pitch ([scanlineAlphaAt], [scanlineProfile]), not a
 *   hard 1dp black line — the layer draws it as a repeating gradient
 *   sampled from the wave ([scanlineGradientStops]).
 * - Animated grain: deterministic per-cell analog noise
 *   ([grainValue], [grainAlphaAt]) that drifts one frame every
 *   [GRAIN_FRAME_MS] — low alpha, slow drift, never a shimmer.
 * - Edge chromatic aberration: the tube's guns never quite converge
 *   at the edges, so red/blue fringing grows quadratically from the
 *   centre to a [CrtStrength.fringeMaxDp] offset at the corner
 *   ([fringeOffsetPx]).
 * - Per-screen strength ([CrtStrength], [strengthFor]): lighter on
 *   text-dense screens (daily list, Settings) than on radar, so
 *   legibility holds. The radar numbers are pinned separately from
 *   the app-wide numbers ([RADAR_STRENGTH] vs [APP_WIDE_STRENGTH] /
 *   [TEXT_DENSE_STRENGTH]) and asserted independently in the tests,
 *   so a tune to one cannot silently move the other. The legacy
 *   top-level constants below ARE the radar numbers, unchanged.
 */
object CrtFilter {

    /** Default: on — Robert asked for the filter; the Settings toggle turns it off. */
    const val DEFAULT_ENABLED = true

    const val SCANLINE_SPACING_DP = 3f
    const val SCANLINE_THICKNESS_DP = 1f
    const val SCANLINE_ALPHA = 0.10f

    const val GRILLE_SPACING_DP = 3f
    const val GRILLE_THICKNESS_DP = 1f
    const val GRILLE_ALPHA = 0.03f

    /** Warm phosphor glass, ARGB. */
    const val PHOSPHOR_TINT_ARGB = 0xFFFFF3D6L
    const val PHOSPHOR_TINT_ALPHA = 0.03f

    const val VIGNETTE_EDGE_ALPHA = 0.28f

    /** Vignette stays transparent inside this fraction of the centre-to-corner distance. */
    const val VIGNETTE_INNER_FRACTION = 0.55f

    /**
     * One screen's CRT tuning. Every stage's strength lives here, so
     * the radar variant and the app-wide overlay are the same chain
     * at different numbers — never two chains that can drift apart.
     * All alphas are 0..1 fractions; [fringeMaxDp] is the red/blue
     * edge offset at the screen corner, in dp. Build 4 adds the
     * pixel-pass stages: [blurRadiusDp] is the softness-blur radius
     * of the composited content, [glowAlpha] scales the thresholded
     * bloom blended back over it, and [glowBlurRadiusDp] is the
     * radius the bloom copy is blurred at — a wide soft halo, not a
     * tight one. The mask stages (scanlines, tint, vignette) stay
     * strongest on radar; the pixel stages run strongest on
     * app-wide screens, where the content is large enough to take
     * them, and lightest on text-dense screens, where small
     * Barlow Condensed text must stay legible — so blur/glow order
     * TEXT_DENSE < RADAR < APP_WIDE while the mask order stays
     * RADAR > APP_WIDE > TEXT_DENSE.
     */
    data class CrtStrength(
        val scanlineAlpha: Float,
        val grilleAlpha: Float,
        val tintAlpha: Float,
        val vignetteEdgeAlpha: Float,
        val grainAlpha: Float,
        val fringeMaxDp: Float,
        val fringeAlpha: Float,
        val blurRadiusDp: Float,
        val glowAlpha: Float,
        val glowBlurRadiusDp: Float
    ) {
        fun isValid(): Boolean =
            scanlineAlpha in 0f..1f &&
                grilleAlpha in 0f..1f &&
                tintAlpha in 0f..1f &&
                vignetteEdgeAlpha in 0f..1f &&
                grainAlpha in 0f..1f &&
                fringeMaxDp >= 0f &&
                fringeAlpha in 0f..1f &&
                blurRadiusDp in 0f..MAX_BLUR_RADIUS_DP &&
                glowAlpha in 0f..1f &&
                glowBlurRadiusDp in 0f..MAX_GLOW_BLUR_RADIUS_DP
    }

    /** Softness blur is a whisper — never more than 4dp, or text dissolves. */
    const val MAX_BLUR_RADIUS_DP = 4f

    /** The bloom halo is wide and soft — never more than 16dp. */
    const val MAX_GLOW_BLUR_RADIUS_DP = 16f

    /**
     * Radar tuning — the existing numbers, pinned: scanlines 0.10,
     * grille 0.03, tint 0.03, vignette 0.28 edge. The mask numbers
     * are UNCHANGED from 0.5.3: the tint and vignette are shared
     * with the radar widget bake (the compositor draws the in-app
     * numbers unchanged), and the widget bake stays unchanged in
     * this build — so the radar mask is frozen and the strengthening
     * lands on the app-wide / text-dense tunings instead. Identical
     * to the legacy top-level constants above; the tests assert
     * both, so a tune to the app-wide numbers cannot silently move
     * the radar. Pixel pass glow is lighter than app-wide so small
     * map labels stay legible: blur 0.5dp, glow 0.10 at a 6dp halo.
     */
    val RADAR_STRENGTH = CrtStrength(
        scanlineAlpha = 0.10f,
        grilleAlpha = 0.03f,
        tintAlpha = 0.03f,
        vignetteEdgeAlpha = 0.28f,
        grainAlpha = 0.02f,
        fringeMaxDp = 1.0f,
        fringeAlpha = 0.05f,
        blurRadiusDp = 0.5f,
        glowAlpha = 0.10f,
        glowBlurRadiusDp = 6f
    )

    /**
     * App-wide tuning (Home, Air Quality / Sun & Moon): the grille
     * is OFF (0.0) since Build 4 — grille + scanlines crossed into
     * a visible mesh on app screens (device verdict 0.5.3). The
     * scanline wave, tint and vignette are all strengthened so the
     * soft tube elements actually read (0.06 -> 0.09, 0.02 -> 0.025,
     * 0.20 -> 0.24), staying under the radar ceiling — the radar
     * numbers are shared with the widget bake and frozen. Pixel
     * pass glow runs strongest here — the content is large enough
     * to take it: blur 0.5dp, glow 0.12 at an 8dp halo.
     */
    val APP_WIDE_STRENGTH = CrtStrength(
        scanlineAlpha = 0.09f,
        grilleAlpha = 0.0f,
        tintAlpha = 0.025f,
        vignetteEdgeAlpha = 0.24f,
        grainAlpha = 0.015f,
        fringeMaxDp = 0.75f,
        fringeAlpha = 0.04f,
        blurRadiusDp = 0.5f,
        glowAlpha = 0.12f,
        glowBlurRadiusDp = 8f
    )

    /**
     * Text-dense tuning (daily list is inside Home, so this is the
     * Alerts and Settings screens): lightest of the three, so
     * small Barlow Condensed text stays legible with no shimmer
     * against the scanlines. Grille OFF (0.0) like app-wide.
     * Scanlines, tint and vignette strengthened with the rest of
     * the treatment (0.04 -> 0.06, 0.015 -> 0.02, 0.14 -> 0.18)
     * but still the lightest; pixel pass lightest too (blur
     * 0.25dp, glow 0.06 at
     * a 6dp halo).
     */
    val TEXT_DENSE_STRENGTH = CrtStrength(
        scanlineAlpha = 0.06f,
        grilleAlpha = 0.0f,
        tintAlpha = 0.02f,
        vignetteEdgeAlpha = 0.18f,
        grainAlpha = 0.01f,
        fringeMaxDp = 0.5f,
        fringeAlpha = 0.03f,
        blurRadiusDp = 0.25f,
        glowAlpha = 0.06f,
        glowBlurRadiusDp = 6f
    )

    /** The screens the nav-level overlay resolves a strength for. */
    enum class CrtScreen {
        Home,
        Radar,
        Alerts,
        AirSky,
        Settings
    }

    /**
     * Per-screen strength, resolved at the nav level from the current
     * destination. Radar keeps its own numbers; text-dense screens
     * (Alerts, Settings) get the lightest tuning; everything else
     * gets the app-wide tuning.
     */
    fun strengthFor(screen: CrtScreen): CrtStrength = when (screen) {
        CrtScreen.Radar -> RADAR_STRENGTH
        CrtScreen.Alerts, CrtScreen.Settings -> TEXT_DENSE_STRENGTH
        CrtScreen.Home, CrtScreen.AirSky -> APP_WIDE_STRENGTH
    }

    // ---- Build 4 (v0.5.4): pixel-level softness + thresholded bloom ----

    /**
     * The softness / bloom pixel pass is built on
     * android.graphics.RenderEffect, added in API 31 — so on API 31+
     * the content gets a real blur and bloom, and below API 31 the
     * pass is a no-op (the mask stages still draw, exactly as in
     * 0.5.3). minSdk is 24, so the gate is load-bearing, not
     * decorative: the layer checks this before touching RenderEffect.
     */
    const val RENDER_EFFECT_MIN_API = 31

    /** Whether the pixel pass runs on a device at [apiLevel]. */
    fun softnessAvailable(apiLevel: Int): Boolean = apiLevel >= RENDER_EFFECT_MIN_API

    /** Softness-blur radius in px for a display density. */
    fun blurRadiusPx(density: Float, strength: CrtStrength = RADAR_STRENGTH): Float =
        strength.blurRadiusDp * density

    /** Bloom-halo blur radius in px for a display density. */
    fun glowBlurRadiusPx(density: Float, strength: CrtStrength = RADAR_STRENGTH): Float =
        strength.glowBlurRadiusDp * density

    /**
     * Bloom threshold, 0..1 luminance: a pixel at or below this
     * contributes nothing to the bloom ([bloomContribution] is 0
     * there), so dark navy and the dark basemap stay clean while
     * bright yellows and whites halo. 0.35 sits above navy
     * (~0.05–0.15 luminance) and below bright text / headers
     * (~0.7–1.0), with the mid-tones (grey map land, ~0.3–0.4)
     * contributing only a whisper at the threshold's foot.
     */
    const val GLOW_THRESHOLD = 0.35f

    /**
     * Bloom gain: how hard the above-threshold luminance is driven
     * before it is scaled by the strength's glow alpha. 2.0 means a
     * full-white pixel contributes 2.0 * (1 - 0.35) * glowAlpha —
     * 0.156 at the app-wide 0.12 — a soft halo, not a blow-out.
     */
    const val GLOW_GAIN = 2.0f

    /**
     * The thresholded bloom's contribution for one pixel at
     * [luminance] (0..1), for a [strength]: zero at or below
     * [GLOW_THRESHOLD], then a straight ramp at [GLOW_GAIN] scaled
     * by the strength's glow alpha, clamped to 0..1. This is the
     * pure model of what the layer's ColorMatrix does to the blurred
     * copy before Screen-blending it back over the sharp content —
     * the tests pin it, so the threshold can never silently drift.
     * Dark navy (~0.08) contributes exactly 0; white (1.0)
     * contributes 0.156 app-wide, 0.13 on radar, 0.078 text-dense.
     */
    fun bloomContribution(luminance: Float, strength: CrtStrength = RADAR_STRENGTH): Float =
        ((luminance - GLOW_THRESHOLD).coerceAtLeast(0f) * GLOW_GAIN * strength.glowAlpha)
            .coerceIn(0f, 1f)

    /**
     * The ColorMatrix scale for the bloom threshold pass, for a
     * [strength]: the blurred copy's channels are multiplied by
     * this ([GLOW_GAIN] x glow alpha). In 0..1 units — the layer
     * multiplies the OFFSET by 255, because android.graphics
     * .ColorMatrix offsets are 0..255 units (its result is clamped
     * to 0..255; the invert example shifts by 255).
     */
    fun glowMatrixScale(strength: CrtStrength): Float = GLOW_GAIN * strength.glowAlpha

    /**
     * The ColorMatrix offset for the bloom threshold pass, for a
     * [strength], in 0..1 units: out = scale * in + offset, so a
     * pixel at exactly [GLOW_THRESHOLD] maps to 0 and anything
     * darker clamps to 0 — the threshold, as a matrix row. The
     * layer applies `offset * 255f` in the matrix itself.
     */
    fun glowMatrixOffset(strength: CrtStrength): Float =
        -GLOW_THRESHOLD * GLOW_GAIN * strength.glowAlpha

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

    /** How many vertical grille stripes cover a layer [widthPx] wide. */
    fun grilleLineCount(widthPx: Float, density: Float): Int =
        (widthPx / grilleSpacingPx(density)).toInt().coerceAtLeast(0)

    /** Centre-to-corner distance of a layer, in px. */
    fun cornerDistancePx(widthPx: Float, heightPx: Float): Float =
        sqrt((widthPx / 2f) * (widthPx / 2f) + (heightPx / 2f) * (heightPx / 2f))

    /**
     * Soft scanline profile: the black alpha of the scanline wave at
     * a vertical position [yPx], for a display [density] and a
     * [strength]. A smooth sinusoid over each pitch — peak
     * ([strength] scanline alpha) at the pitch boundary, falling to
     * zero halfway through the pitch, back to peak at the next
     * boundary — never a hard 1dp line. Periodic in the pitch, so
     * [scanlineAlphaAt] at y and at y + pitch agree exactly.
     */
    fun scanlineAlphaAt(yPx: Float, density: Float, strength: CrtStrength = RADAR_STRENGTH): Float {
        val pitch = scanlineSpacingPx(density)
        if (pitch <= 0f) return 0f
        val phase = ((yPx / pitch) % 1f + 1f) % 1f
        return strength.scanlineAlpha * (0.5f + 0.5f * cos(2f * PI.toFloat() * phase))
    }

    /**
     * The sinusoidal scanline wave sampled over one pitch, [steps]
     * samples from phase 0 (peak) to just before phase 1. The first
     * sample is the peak, the middle sample is ~0, and the wave is
     * symmetric — the table the tests pin, and what the layer's
     * repeating gradient is sampled from.
     */
    fun scanlineProfile(steps: Int, strength: CrtStrength = RADAR_STRENGTH): List<Float> {
        if (steps < 2) return emptyList()
        return (0 until steps).map { i ->
            val phase = i.toFloat() / steps.toFloat()
            strength.scanlineAlpha * (0.5f + 0.5f * cos(2f * PI.toFloat() * phase))
        }
    }

    /**
     * Gradient stops for one sinusoidal wave of peak alpha
     * [peakAlpha]: peak at the pitch boundary, half at the quarter
     * points, zero at the middle — the smooth wave, not a square
     * wave. The layer draws these as a repeating gradient over one
     * pitch, so the drawn scanlines/grille match this table exactly.
     */
    fun waveStops(peakAlpha: Float): List<Pair<Float, Float>> = listOf(
        0f to peakAlpha,
        0.25f to peakAlpha * 0.5f,
        0.5f to 0f,
        0.75f to peakAlpha * 0.5f,
        1f to peakAlpha
    )

    /** Scanline gradient stops for a [strength] (peak = its scanline alpha). */
    fun scanlineGradientStops(strength: CrtStrength = RADAR_STRENGTH): List<Pair<Float, Float>> =
        waveStops(strength.scanlineAlpha)

    /** Aperture-grille gradient stops for a [strength] (peak = its grille alpha). */
    fun grilleGradientStops(strength: CrtStrength = RADAR_STRENGTH): List<Pair<Float, Float>> =
        waveStops(strength.grilleAlpha)

    /** Grain advances one frame every 250 ms — slow drift, never a shimmer. */
    const val GRAIN_FRAME_MS = 250L

    /** Grain frames per full drift cycle (16 frames x 250 ms = 4 s). */
    const val GRAIN_FRAMES_PER_CYCLE = 16

    /** Grain cell size, in dp — one speckle cell per 12dp square. */
    const val GRAIN_CELL_DP = 12f

    /** Grain cell size in px for a display density. */
    fun grainCellSizePx(density: Float): Float = GRAIN_CELL_DP * density

    /** Which grain frame a [timeMs] timestamp falls in (0..15, wraps). */
    fun grainFrameFor(timeMs: Long): Int =
        ((timeMs / GRAIN_FRAME_MS) % GRAIN_FRAMES_PER_CYCLE).toInt().coerceIn(0, GRAIN_FRAMES_PER_CYCLE - 1)

    /**
     * Deterministic analog-noise value for one grain cell
     * ([cellX], [cellY]) at a grain [frame]: a stable 0..1 value
     * (integer hash, so the same cell + frame always gives the same
     * value on every device and every run — the tests pin it, and the
     * layer's drift is just the frame advancing). No randomness, no
     * per-frame allocation, no state to seed.
     */
    fun grainValue(cellX: Int, cellY: Int, frame: Int): Float {
        var h = cellX * 374761393 + cellY * 668265263 + frame * 144665
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return ((h and 0x7fffffff) % 1000) / 1000f
    }

    /**
     * Grain black/white speckle alpha for one cell at a [frame]:
     * the strength's grain alpha scaled by the cell's noise value —
     * always in 0..[CrtStrength.grainAlpha], so the grain can never
     * overpower the content no matter what the hash returns.
     */
    fun grainAlphaAt(cellX: Int, cellY: Int, frame: Int, strength: CrtStrength = RADAR_STRENGTH): Float =
        strength.grainAlpha * grainValue(cellX, cellY, frame)

    /**
     * Edge chromatic aberration: the red/blue offset in px at a point
     * [distanceFraction] of the way from the centre (0) to the corner
     * (1), for a display [density] and a [strength]. Zero at the
     * centre (the guns converge there), growing quadratically to
     * [CrtStrength.fringeMaxDp] at the corner — the way a tube's guns
     * never quite converge out at the edges.
     */
    fun fringeOffsetPx(distanceFraction: Float, density: Float, strength: CrtStrength = RADAR_STRENGTH): Float {
        val f = distanceFraction.coerceIn(0f, 1f)
        return strength.fringeMaxDp * density * f * f
    }

    /** Fringe tint alpha at a [distanceFraction] from the centre (0 at centre, peak at the corner). */
    fun fringeAlphaAt(distanceFraction: Float, strength: CrtStrength = RADAR_STRENGTH): Float {
        val f = distanceFraction.coerceIn(0f, 1f)
        return strength.fringeAlpha * f * f
    }

    /**
     * Vignette black alpha at a point [distanceFraction] of the way
     * from the centre (0) to the corner (1): transparent inside
     * [VIGNETTE_INNER_FRACTION], then a straight ramp to the
     * strength's edge alpha at the corner.
     */
    fun vignetteAlphaAt(distanceFraction: Float, strength: CrtStrength): Float {
        if (distanceFraction <= VIGNETTE_INNER_FRACTION) return 0f
        val t = (distanceFraction - VIGNETTE_INNER_FRACTION) / (1f - VIGNETTE_INNER_FRACTION)
        return (strength.vignetteEdgeAlpha * t.coerceIn(0f, 1f))
    }

    /** Vignette black alpha at the radar tuning (the legacy behaviour). */
    fun vignetteAlphaAt(distanceFraction: Float): Float =
        vignetteAlphaAt(distanceFraction, RADAR_STRENGTH)

    /**
     * Gradient stops for the vignette at a [strength], as
     * (centre-to-corner fraction, black alpha) pairs, sampled from
     * [vignetteAlphaAt]: transparent until [VIGNETTE_INNER_FRACTION],
     * then a straight ramp to the strength's edge alpha at the corner.
     * The layer draws these stops on a radial gradient whose radius
     * is the full centre-to-corner distance, so the fractions here
     * ARE centre-to-corner fractions and the drawn gradient matches
     * this helper exactly. The midpoint stop is redundant for a
     * linear ramp but keeps the table explicit (and pins the ramp's
     * midpoint in the test).
     */
    fun vignetteStops(strength: CrtStrength): List<Pair<Float, Float>> {
        val mid = (VIGNETTE_INNER_FRACTION + 1f) / 2f
        return listOf(
            0f to 0f,
            VIGNETTE_INNER_FRACTION to 0f,
            mid to vignetteAlphaAt(mid, strength),
            1f to strength.vignetteEdgeAlpha
        )
    }

    /** Vignette gradient stops at the radar tuning (the legacy behaviour). */
    fun vignetteStops(): List<Pair<Float, Float>> = vignetteStops(RADAR_STRENGTH)

    /** Sanity: every spacing exceeds its line thickness, every alpha is 0..1, every strength is valid. */
    fun isValid(): Boolean =
        SCANLINE_SPACING_DP > SCANLINE_THICKNESS_DP &&
            SCANLINE_THICKNESS_DP > 0f &&
            GRILLE_SPACING_DP > GRILLE_THICKNESS_DP &&
            GRILLE_THICKNESS_DP > 0f &&
            SCANLINE_ALPHA in 0f..1f &&
            GRILLE_ALPHA in 0f..1f &&
            PHOSPHOR_TINT_ALPHA in 0f..1f &&
            VIGNETTE_EDGE_ALPHA in 0f..1f &&
            VIGNETTE_INNER_FRACTION in 0f..1f &&
            RADAR_STRENGTH.isValid() &&
            APP_WIDE_STRENGTH.isValid() &&
            TEXT_DENSE_STRENGTH.isValid() &&
            // The legacy constants ARE the radar strength — if a tune
            // moves one without the other, the two sources of truth
            // have drifted apart and the guard tests must fail.
            RADAR_STRENGTH.scanlineAlpha == SCANLINE_ALPHA &&
            RADAR_STRENGTH.grilleAlpha == GRILLE_ALPHA &&
            RADAR_STRENGTH.tintAlpha == PHOSPHOR_TINT_ALPHA &&
            RADAR_STRENGTH.vignetteEdgeAlpha == VIGNETTE_EDGE_ALPHA
}
