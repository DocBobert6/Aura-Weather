package com.example.ui.radar.engine

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import kotlin.math.ceil

/**
 * 90s CRT filter layer — the mask part of a period CRT (soft
 * sinusoidal scanlines, aperture grille, warm phosphor tint,
 * vignette, subtle animated grain, edge chromatic aberration). No
 * glow, no bloom, no halation, no curvature.
 *
 * Placement: between the screen content and the chrome, so the whole
 * screen gets the treatment and the header / ticker / nav bar (and,
 * on the radar tab, the legend / transport / pills / header) stay
 * crisp above it. The layer draws the full size of the screen's
 * Box, so it covers the whole screen including on pan and zoom — it
 * is a screen-space overlay, not a map layer, so the map moving
 * underneath it never leaves an uncovered edge.
 *
 * Touch: this layer intercepts NOTHING. It is a plain Box with draw
 * modifiers only — no clickable, no pointerInput, no semantics —
 * so hit-testing skips it entirely and pan / zoom / pinch reach the
 * content below, and the chrome controls above it work exactly as
 * before.
 *
 * Cost: the static stages (tint, scanlines, grille, vignette,
 * fringing) hold no per-frame state — [drawWithCache] builds the
 * brushes once per size and replays the cached draws only when the
 * layer is invalidated (a size change, a strength change, a toggle
 * flip). The 750ms loop tick, the ticker rotation and the map's own
 * redraws never touch them, and the layer holds no bitmap and reads
 * no pixels. The grain is the only animated stage, and it lives in
 * its own [drawBehind] pass that re-runs only when the grain frame
 * advances (once per 250ms, [CrtFilter.GRAIN_FRAME_MS]) — the
 * cached static stages are not rebuilt for it. When the toggle is
 * off the caller composes nothing here, so the cost is zero.
 *
 * Strength: [strength] is the whole tuning ([CrtFilter.CrtStrength]).
 * The radar tab passes [CrtFilter.RADAR_STRENGTH]; the nav-level
 * overlay passes the per-screen strength from
 * [CrtFilter.strengthFor]. The two tunings are pinned separately in
 * the tests, so tuning one cannot silently move the other.
 */
@Composable
fun CrtFilterLayer(
    modifier: Modifier = Modifier,
    strength: CrtFilter.CrtStrength = CrtFilter.RADAR_STRENGTH,
    grainFrame: Int = 0
) {
    Box(
        modifier = modifier.fillMaxSize()
    ) {
        // Static stages, cached per size / strength.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val density = this.density
                    val scanPitch = CrtFilter.scanlineSpacingPx(density)
                    val grillePitch = CrtFilter.grilleSpacingPx(density)
                    val tintColor = Color(CrtFilter.PHOSPHOR_TINT_ARGB)
                        .copy(alpha = strength.tintAlpha)
                    // Soft scanlines: a smooth sinusoidal wave over
                    // each pitch, drawn as a repeating vertical
                    // gradient sampled from CrtFilter's wave table —
                    // peak at the pitch boundary, zero halfway
                    // through, never a hard 1dp black line.
                    val scanBrush = Brush.verticalGradient(
                        colorStops = CrtFilter.scanlineGradientStops(strength)
                            .map { (fraction, alpha) ->
                                fraction to Color.Black.copy(alpha = alpha)
                            }.toTypedArray(),
                        startY = 0f,
                        endY = scanPitch,
                        tileMode = TileMode.Repeated
                    )
                    // Aperture grille: the same smooth wave, vertical
                    // stripes, at the grille's fainter alpha.
                    val grilleBrush = Brush.horizontalGradient(
                        colorStops = CrtFilter.grilleGradientStops(strength)
                            .map { (fraction, alpha) ->
                                fraction to Color.Black.copy(alpha = alpha)
                            }.toTypedArray(),
                        startX = 0f,
                        endX = grillePitch,
                        tileMode = TileMode.Repeated
                    )
                    // CacheDrawScope has size but no center — compute
                    // it from the size (center is a DrawScope
                    // property, only available inside onDrawBehind).
                    val layerCenter = Offset(size.width / 2f, size.height / 2f)
                    // Vignette: transparent until 55% of the way from
                    // centre to corner, then a straight ramp to the
                    // strength's edge alpha at the corner — the
                    // documented vignette, and the slight version
                    // Robert approved (edge-only, not
                    // centre-darkening). The gradient radius IS the
                    // full centre-to-corner distance, so the stop
                    // fractions from CrtFilter.vignetteStops() are
                    // centre-to-corner fractions. (The old two-stop
                    // gradient on a 0.75x radius darkened from the
                    // centre: at 55% of centre-to-corner it was
                    // already ~0.21 black.)
                    val vignetteBrush = Brush.radialGradient(
                        colorStops = CrtFilter.vignetteStops(strength)
                            .map { (fraction, alpha) ->
                                fraction to Color.Black.copy(alpha = alpha)
                            }.toTypedArray(),
                        center = layerCenter,
                        radius = CrtFilter.cornerDistancePx(size.width, size.height)
                    )
                    // Edge chromatic aberration: the tube's guns never
                    // quite converge at the edges. The layer cannot
                    // shift the pixels underneath (it never reads
                    // them), so the fringing is drawn as it reads on
                    // a tube — a faint red cast on the left/top edges
                    // and a faint blue cast on the right/bottom
                    // edges, one offset wide
                    // ([CrtFilter.fringeOffsetPx] at the corner) and
                    // at the strength's fringe alpha. Subtle by
                    // design: at most a 1dp band at 0.05 alpha.
                    val fringePx = CrtFilter.fringeOffsetPx(1f, density, strength)
                    val fringeRed = Color.Red.copy(alpha = strength.fringeAlpha)
                    val fringeBlue = Color.Blue.copy(alpha = strength.fringeAlpha)
                    onDrawBehind {
                        // Warm phosphor glass over the whole screen.
                        drawRect(tintColor)
                        // Soft sinusoidal scanlines, top to bottom.
                        drawRect(brush = scanBrush)
                        // Vertical aperture-grille stripes, left to right.
                        drawRect(brush = grilleBrush)
                        // Edge fringing: red on the left and top,
                        // blue on the right and bottom.
                        if (fringePx > 0f) {
                            drawRect(
                                color = fringeRed,
                                topLeft = Offset(0f, 0f),
                                size = Size(fringePx, size.height)
                            )
                            drawRect(
                                color = fringeBlue,
                                topLeft = Offset(size.width - fringePx, 0f),
                                size = Size(fringePx, size.height)
                            )
                            drawRect(
                                color = fringeRed,
                                topLeft = Offset(0f, 0f),
                                size = Size(size.width, fringePx)
                            )
                            drawRect(
                                color = fringeBlue,
                                topLeft = Offset(0f, size.height - fringePx),
                                size = Size(size.width, fringePx)
                            )
                        }
                        // Vignette: the glass darkens toward the
                        // corners only — transparent until 55% of
                        // centre-to-corner, then a ramp to the
                        // strength's edge alpha at the corner.
                        drawRect(brush = vignetteBrush)
                    }
                }
        )
        // Animated grain: deterministic per-cell analog noise, one
        // frame every 250ms (slow drift, never a shimmer). Only the
        // sparse speckles draw — cells whose noise value clears
        // 0.85 — so a frame is a few hundred tiny dots at most, at
        // the strength's low grain alpha. Its own draw pass, so the
        // cached static stages above are never rebuilt for it.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val density = this.density
                    val cellPx = CrtFilter.grainCellSizePx(density)
                    if (cellPx <= 0f || strength.grainAlpha <= 0f) return@drawBehind
                    val cols = ceil(size.width / cellPx).toInt()
                    val rows = ceil(size.height / cellPx).toInt()
                    val dot = cellPx * 0.35f
                    var cy = 0
                    while (cy < rows) {
                        var cx = 0
                        while (cx < cols) {
                            val value = CrtFilter.grainValue(cx, cy, grainFrame)
                            if (value > 0.85f) {
                                val alpha = strength.grainAlpha * ((value - 0.85f) / 0.15f)
                                // Black and white speckles alternate
                                // by cell, the way analog noise does.
                                val speckle = if ((cx + cy + grainFrame) % 2 == 0) {
                                    Color.White.copy(alpha = alpha)
                                } else {
                                    Color.Black.copy(alpha = alpha)
                                }
                                drawRect(
                                    color = speckle,
                                    topLeft = Offset(cx * cellPx, cy * cellPx),
                                    size = Size(dot, dot)
                                )
                            }
                            cx++
                        }
                        cy++
                    }
                }
        )
    }
}

/**
 * The app-wide CRT overlay: [CrtFilterLayer] at a per-screen
 * [strength], with the grain drifting on a slow 4-second cycle
 * (16 frames x 250ms). This is the one overlay call site for the
 * nav level — [WeatherNavDisplay] composes it above the current
 * screen content and below the header / ticker / nav bar, resolving
 * [strength] from the current destination with
 * [CrtFilter.strengthFor] — and for the radar tab, where
 * [RadarEngineScreen] composes it at [CrtFilter.RADAR_STRENGTH].
 *
 * The next builder can compose this directly in `SunMoonScreen.kt`
 * if a screen ever needs its own overlay instead of the nav-level
 * one: `CrtAppWideOverlay(strength = CrtFilter.strengthFor(CrtFilter.CrtScreen.AirSky))`
 * inside that screen's root Box, after its content, with
 * `enabled = crtFilterEnabled` — no other parameters are needed.
 * The grain animation is owned here (a single infinite transition
 * per overlay), so callers never manage grain state themselves.
 *
 * @param strength the per-screen tuning; radar passes
 *   [CrtFilter.RADAR_STRENGTH], the nav level passes
 *   `CrtFilter.strengthFor(screen)`.
 * @param enabled when false, composes nothing (the Settings toggle
 *   off state) — zero cost, no overlay at all.
 */
@Composable
fun CrtAppWideOverlay(
    modifier: Modifier = Modifier,
    strength: CrtFilter.CrtStrength = CrtFilter.APP_WIDE_STRENGTH,
    enabled: Boolean = true
) {
    if (!enabled) return
    // Slow drift: one full grain cycle every 4 seconds, linear, so
    // the frame advances once per 250ms — the grain visibly drifts
    // without ever shimmering.
    val grainTransition = rememberInfiniteTransition(label = "crt-grain")
    val grainPhase by grainTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (CrtFilter.GRAIN_FRAME_MS * CrtFilter.GRAIN_FRAMES_PER_CYCLE).toInt(),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "crt-grain-phase"
    )
    val grainFrame = (grainPhase * CrtFilter.GRAIN_FRAMES_PER_CYCLE)
        .toInt()
        .coerceIn(0, CrtFilter.GRAIN_FRAMES_PER_CYCLE - 1)
    CrtFilterLayer(
        modifier = modifier,
        strength = strength,
        grainFrame = grainFrame
    )
}
