package com.example.ui.radar.engine

import android.graphics.BlendMode
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.ceil

/**
 * 90s CRT filter layer — the mask part of a period CRT (soft
 * sinusoidal scanlines, aperture grille, warm phosphor tint,
 * vignette, subtle animated grain, edge chromatic aberration) plus,
 * since Build 4 (v0.5.4), the pixel pass that lives on the content
 * itself: a real softness blur and a thresholded bloom
 * ([Modifier.crtTubeSoftness]). No curvature.
 *
 * Placement: between the screen content and the chrome, so the whole
 * screen gets the treatment and the header / ticker / nav bar (and,
 * on the radar tab, the legend / transport / pills / header) stay
 * crisp above it. The layer draws the full size of the screen's
 * Box, so it covers the whole screen including on pan and zoom — it
 * is a screen-space overlay, not a map layer, so the map moving
 * underneath it never leaves an uncovered edge.
 *
 * The mask stages here never read the screen's pixels — they cannot
 * soften anything underneath. The softness and bloom DO read pixels:
 * they are a [RenderEffect] on the content's own layer (see
 * [Modifier.crtTubeSoftness]), applied to the content Box at the
 * call site, not to this overlay — an overlay sibling cannot blur
 * the content below it. The overlay's own scanlines / tint /
 * vignette stay crisp above the softened content, the way the
 * phosphor mask sits on top of a tube's soft image.
 *
 * Touch: this layer intercepts NOTHING. It is a plain Box with draw
 * modifiers only — no clickable, no pointerInput, no semantics —
 * so hit-testing skips it entirely and pan / zoom / pinch reach the
 * content below, and the chrome controls above it work exactly as
 * before. The softness modifier is a plain graphicsLayer effect on
 * the content — it does not touch input either.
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
 * The pixel pass is the expensive part, and it is honest about it:
 * a full-screen GPU blur (softness) plus a second wide blur (the
 * bloom halo) re-render whenever the content changes — scrolling a
 * list, panning the map, the ticker ticking. Static screens pay it
 * once (the layer caches); scrolling / panning pays it per frame.
 * That is the price of a real tube softness, and the device gate
 * should watch for jank on scroll and map pan. Below API 31 the
 * pixel pass is a no-op and the cost is zero.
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
                        // Vertical aperture-grille stripes, left to
                        // right — skipped entirely when the strength
                        // turns the grille off (0.0 on app-wide /
                        // text-dense since Build 4): a zero-alpha
                        // gradient would draw nothing anyway, but
                        // skipping keeps the pass honest and the
                        // grille out of the frame for good.
                        if (strength.grilleAlpha > 0f) {
                            drawRect(brush = grilleBrush)
                        }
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

/**
 * The Build 4 pixel pass: the [RenderEffect] chain that gives the
 * content its tube softness and bloom. Built from a [CrtStrength]
 * and a display [density] (radii are dp in the strength, px in the
 * effect — [CrtFilter.blurRadiusPx] / [CrtFilter.glowBlurRadiusPx]
 * do the conversion).
 *
 * The chain is built on android.graphics.RenderEffect (the platform
 * class, API 31+) and converted with asComposeRenderEffect() for
 * the graphics layer: this Compose version's own RenderEffect is a
 * sealed class with only BlurEffect / OffsetEffect subclasses — it
 * has no color-filter or blend-mode factories, so the thresholded
 * bloom can only be built on the platform class. The chain:
 * 1. Softness (base): a plain blur at the strength's blur radius
 *    over the content — the overall softness of the tube. The
 *    overlay's own scanlines / tint / vignette are NOT in this
 *    chain (they sit above it, crisp), so the mask stays readable
 *    while the picture underneath softens.
 * 2. Bloom: the content blurred wide at the strength's glow
 *    radius, then passed through a threshold [ColorMatrix] so only
 *    brights survive — [CrtFilter.glowMatrixScale] /
 *    [CrtFilter.glowMatrixOffset] are the matrix row, the pure model
 *    of which is [CrtFilter.bloomContribution] (dark navy maps to
 *    exactly 0, white maps to ~0.13–0.16) — then Screen-blended
 *    over the softened base. The result is softened content plus a
 *    soft halo around the brights, the way the reference photo's
 *    yellow numbers bleed into the dark. The threshold is
 *    per-channel, so yellow blooms yellow and white blooms white.
 *
 * Bounds (the 0.5.5 black bar): a blur's output bounds expand past
 * the layer by its kernel extent, so the wide bloom blur's output
 * reaches well outside the content Box on every side. In that
 * expanded region the thresholded copy is opaque black — CLAMP
 * replicates the opaque navy edge pixel and the matrix maps navy
 * to 0 while its alpha row keeps alpha 1 — so blending it against
 * a sharp copy (transparent outside the layer) Screen-blends to
 * opaque black there. With no clip on the layer that black strip
 * painted over whatever was drawn before the content: on device
 * a pure-black bar over the header's bottom edge, exactly the
 * bloom kernel's extent tall, with the softness blur then mixing
 * that black into the content's first rows as a dark gradient.
 * Two guards, neither of which moves a tuning number: the layer
 * is clipped to its bounds in [Modifier.crtTubeSoftness] (the
 * same clip Modifier.blur applies, because blurred content
 * renders a larger area than its bounds), and the softness blur
 * is the blend's base instead of a blur over the blend, so the
 * content's edge rows sample the CLAMP-replicated edge colour
 * rather than the expanded region's black. The halo is no longer
 * softened by the extra 0.5dp on top of its own wide blur — a
 * negligible change to an 8dp (6dp radar/text-dense) halo.
 *
 * Returns null when the strength asks for no pixel pass at all
 * (blur 0 and glow 0). API gate: this is @RequiresApi(S) and is
 * only ever called from [Modifier.crtTubeSoftness] after its
 * runtime SDK check — never on API < 31, where the platform
 * factories do not exist.
 *
 * Cost, stated plainly: two full-screen GPU blurs that re-render
 * whenever the content changes (scroll, map pan, ticker tick).
 * Static screens pay once; scrolling / panning pays per frame.
 */
@RequiresApi(Build.VERSION_CODES.S)
fun tubeRenderEffect(
    strength: CrtFilter.CrtStrength,
    density: Float
): RenderEffect? {
    // Softness (base): blur the content itself. This is the blend's
    // base input, NOT a blur over the blend — see the bounds note
    // above: a blur over the blend would sample the blend's
    // expanded opaque-black region into the content's edge rows.
    // With no softness the base is the sharp content (offset 0,0
    // is the identity input).
    val softPx = if (strength.blurRadiusDp > 0f) {
        CrtFilter.blurRadiusPx(density, strength)
    } else {
        0f
    }
    val base: PlatformRenderEffect = if (softPx > 0f) {
        PlatformRenderEffect.createBlurEffect(softPx, softPx, Shader.TileMode.CLAMP)
    } else {
        PlatformRenderEffect.createOffsetEffect(0f, 0f)
    }
    var effect: PlatformRenderEffect? = null
    // Bloom: wide blur -> threshold -> Screen over the softened base.
    if (strength.glowAlpha > 0f) {
        val glowPx = CrtFilter.glowBlurRadiusPx(density, strength)
        if (glowPx > 0f) {
            val scale = CrtFilter.glowMatrixScale(strength)
            // ColorMatrix offsets are 0..255 units (its result is
            // clamped to 0..255; the invert example shifts by 255),
            // while the pure offset is 0..1 — the one unit
            // conversion in the chain, done here and nowhere else.
            val offset255 = CrtFilter.glowMatrixOffset(strength) * 255f
            val matrix = ColorMatrix(
                floatArrayOf(
                    scale, 0f, 0f, 0f, offset255,
                    0f, scale, 0f, 0f, offset255,
                    0f, 0f, scale, 0f, offset255,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            val thresholdedBlur = PlatformRenderEffect.createChainEffect(
                PlatformRenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix)),
                PlatformRenderEffect.createBlurEffect(glowPx, glowPx, Shader.TileMode.CLAMP)
            )
            effect = PlatformRenderEffect.createBlendModeEffect(
                thresholdedBlur,
                base,
                BlendMode.SCREEN
            )
        }
    }
    // No bloom: the softness blur alone, if the strength asks for
    // one. (Blur 0 and glow 0 returns null, as before.)
    if (effect == null && softPx > 0f) {
        effect = base
    }
    return effect?.asComposeRenderEffect()
}

/**
 * The Build 4 pixel pass as a [Modifier]: a real softness blur plus
 * a thresholded bloom on the composited content — the part of the
 * CRT treatment an overlay can never do, because an overlay never
 * reads the pixels underneath it. Apply it to the CONTENT Box at
 * the call site (the nav-level content Box in [WeatherNavDisplay],
 * the map view in the radar screen), with the same [strength] the
 * overlay above it uses — never to the overlay itself, which would
 * only blur the scanlines.
 *
 * Gating: below API 31 ([CrtFilter.RENDER_EFFECT_MIN_API]) this
 * returns the receiver unchanged — minSdk is 24, so older devices
 * simply get the mask stages, exactly as in 0.5.3, with no crash
 * and no half-effect. When the toggle is off the caller does not
 * apply this at all (same [enabled] flag as the overlay).
 * The effect is remembered per strength / density, so it is built
 * once and replayed — the per-frame cost is the GPU re-rendering
 * the blurred layer when the content changes, not rebuilding the
 * effect.
 *
 * @param strength the per-screen tuning; radar passes
 *   [CrtFilter.RADAR_STRENGTH], the nav level passes
 *   `CrtFilter.strengthFor(screen)`.
 * @param enabled when false, returns the receiver unchanged.
 */
@Composable
fun Modifier.crtTubeSoftness(
    strength: CrtFilter.CrtStrength,
    enabled: Boolean = true
): Modifier {
    if (!enabled) return this
    if (Build.VERSION.SDK_INT < CrtFilter.RENDER_EFFECT_MIN_API) return this
    val density = LocalDensity.current.density
    val effect = remember(strength, density) { tubeRenderEffect(strength, density) }
    if (effect == null) return this
    return graphicsLayer {
        // Clip to the layer's bounds: the bloom blur's output
        // expands past them (see tubeRenderEffect's bounds note),
        // and unclipped that expanded region painted opaque black
        // over the header above the content — the 0.5.5 black bar.
        // Modifier.blur clips its layer for the same reason. The
        // content itself never needs to draw outside its Box: the
        // header / ticker / nav chrome are siblings in flow, and
        // the radar chrome is composed above the map, not in it.
        clip = true
        renderEffect = effect
    }
}
