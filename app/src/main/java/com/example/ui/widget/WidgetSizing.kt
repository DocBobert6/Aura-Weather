package com.example.ui.widget

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Size-aware widget sizing (0.4.2, widget audit #3, item 3).
 *
 * Root cause it fixes: all three providers declare resizeMode, but no
 * receiver implemented `onAppWidgetOptionsChanged`, so the app never
 * re-rendered for a new size — and every icon/text size was a fixed
 * dp/sp constant. Dragging a widget bigger left the same small
 * content centred in more navy; dragging it smaller overflowed the
 * fixed content and the launcher clipped it at the edges (Robert's
 * 2026-11-28 report + screenshot). At the DEFAULT sizes the icons
 * were whole (verified by zoomed crops) — the cutoff is a resize
 * behaviour, not a default-size rendering bug.
 *
 * How it works: the receivers re-render on resize (see the three
 * `*Receiver` classes), and the renderers size icons + bitmap text
 * from the widget's ACTUAL allocated size (the
 * `OPTION_APPWIDGET_MIN_WIDTH` / `MIN_HEIGHT` options), through
 * this pure module — so every number below is unit-testable here
 * and in CI ([WidgetSizingTest]).
 *
 * Buckets, not continuous scaling: RemoteViews cannot do true
 * continuous scaling (a view's size is fixed by its layout, and
 * `setViewLayoutWidth/Height` needs API 31+), so each widget picks
 * one of three buckets — SMALL (0.75x), DEFAULT (1.0x), LARGE
 * (1.5x) — keyed on its allocated size, with the boundaries
 * documented on each `*SizeBucket` function. The DEFAULT bucket
 * reproduces today's rendering EXACTLY (same icon dp, same text
 * sp) at any placement whose content fits; a height-fit cap (below)
 * only engages where today's sizes would overflow, so a placement
 * that fits today renders byte-identical to today — except the hero
 * temp, which audit #4 item D raised from 34sp to 44sp to match the
 * app's proportions (see MAIN_TEMP_SP).
 *
 * Height-fit cap: the bucket is chosen by the constraining
 * dimension, but the content STACK (logo + icon row + text lines
 * for the main widget; place + label + icon + gap + temp for the
 * strip) is taller than the bucket scale alone guarantees — e.g.
 * a 4x2 main widget is wide but only ~140dp tall, so LARGE text
 * would clip top/bottom. The effective scale is therefore
 * `min(bucketScale, allocatedHeight / stackHeightAtScale1)`:
 * bigger grows only where there is room, smaller shrinks to fit,
 * and content NEVER clips at the widget bounds. The cap is
 * computed from the ACTUAL options at runtime — and real
 * allocations are far larger than the declared minima (measured
 * from Robert's 2026-11-28 screenshot, 912x2048 px at ~2.22
 * px/dp: his main widget is ~375x281dp, his strip ~375x90dp,
 * against declared minima of 110x110 / 180x40). At those real
 * sizes the main widget grows to LARGE. The strip is the
 * exception: its scale is height-bound to ONE row
 * ([stripHeightFitScale]), never to the allocated height — see
 * "Strip height" below.
 *
 * Strip height (0.4.3, widget audit #4, item B — CORRECTED):
 * the strip's resizeMode is horizontal-only and its height is
 * one launcher row (~90dp on Robert's phone), so its scale is
 * governed by the height of ONE row, never by the allocated
 * height: any height at or above one row renders exactly
 * DEFAULT (1.0x — 28dp icon, 12/11/15sp), and only a shorter
 * allocation shrinks the scale by the height-fit cap (see
 * [stripHeightFitScale]). Width growth shows as MORE COLUMNS
 * ([stripHourCount] is unchanged: 4 narrow, 5 middle, 6 wide)
 * and wider columns, not bigger glyphs.
 *
 * Why the 0.4.2 claim was wrong: it said the strip "sits just
 * under DEFAULT (~0.94x)" at Robert's size — but that assumed
 * a ~90dp placement. The launcher actually gave him a ~189dp-
 * tall placement (navy panel 420px, measured 2026-11-28), where
 * the old cap — `allocatedHeight / stackHeightAtScale1` —
 * released (189 / 95.6 ≈ 1.98) and the width-keyed LARGE bucket
 * scaled the glyphs to 1.5x: icons 28 -> ~37dp, temps 15 ->
 * ~22sp (measured 82px vs 56px before), the opposite of the
 * claim. And the ~0.94x itself was a needless shrink: the
 * DEFAULT sizes are the proven 1-row rendering (the pre-0.4.2
 * fixed sizes rendered in an ~88dp row on 2026-11-28 11:40 with
 * no clipping), while the 99.6dp stack estimate is conservative
 * (the 1.2x line-height estimate plus 2dp padding per run
 * overstates the true bitmap heights) — so one full row renders
 * exactly DEFAULT, and the estimate only governs sub-row
 * placements. The 0.90 -> 1.0 step at exactly one row is that
 * deliberate boundary, documented on [stripHeightFitScale].
 * The strip's no-clip fix is therefore mostly the width caps:
 * every text run is ellipsised to the allocated width / column
 * width instead of the old fixed 320dp / 56dp caps, which is
 * what let runs spill past the widget's edges when dragged narrow.
 *
 * Text stays bitmap-rendered retro type throughout
 * ([WidgetTextBitmapRenderer]): scaling changes the BITMAP
 * rendering size (sp), never switches to a TextView — the @font/
 * XML route failed on Robert's Pixel launcher (all widgets
 * rendered system sans, proved 2026-11-16). No `<TextView` /
 * `fontFamily` in any widget layout.
 */

/** One of the three size buckets; [scale] multiplies every base size. */
enum class WidgetSizeBucket(val scale: Float) {
    /** 0.75x — a widget dragged to (or placed at) its minimum. */
    SMALL(0.75f),

    /** 1.0x — today's rendering, exactly (same icon dp, same text sp). */
    DEFAULT(1.0f),

    /** 1.5x — a widget given substantially more room than default. */
    LARGE(1.5f)
}

/** Declared minima from the widget-info XMLs (the placement floors). */
const val MAIN_DEFAULT_MIN_WIDTH_DP: Int = 110
const val MAIN_DEFAULT_MIN_HEIGHT_DP: Int = 110
const val STRIP_DEFAULT_MIN_WIDTH_DP: Int = 180
const val STRIP_DEFAULT_MIN_HEIGHT_DP: Int = 40
const val RADAR_DEFAULT_MIN_WIDTH_DP: Int = 250
const val RADAR_DEFAULT_MIN_HEIGHT_DP: Int = 110

/**
 * Bucket boundaries (dp), chosen so the DEFAULT band covers every
 * placement at or near the declared default size, and LARGE needs
 * real extra room in the constraining dimension:
 * - main: keyed on min(width, height) — the square widget's stack
 *   is height-bound, so a wide-but-short 4x2 stays DEFAULT.
 *   SMALL below the 110dp declared minimum, LARGE at 180dp+
 *   (both dimensions that big hold the 1.5x stack, modulo the
 *   height-fit cap).
 * - strip: keyed on width (height is one fixed row). SMALL below
 *   the 180dp declared minimum, LARGE at 300dp+ — the same
 *   threshold where [stripHourCount] shows 6 columns. The bucket
 *   is only an upper bound for narrow widths now: the effective
 *   scale additionally never exceeds DEFAULT — see the one-row
 *   height rule ([stripHeightFitScale]) — so a wide strip shows
 *   more columns, not bigger glyphs.
 * - radar: keyed on width. SMALL below the 250dp declared
 *   minimum, LARGE at 400dp+ (wider than any standard 4-cell
 *   placement on a phone grid).
 */
fun mainSizeBucket(minWidthDp: Int, minHeightDp: Int): WidgetSizeBucket {
    val d = min(minWidthDp, minHeightDp)
    return when {
        d < 110 -> WidgetSizeBucket.SMALL
        d < 180 -> WidgetSizeBucket.DEFAULT
        else -> WidgetSizeBucket.LARGE
    }
}

fun stripSizeBucket(minWidthDp: Int, minHeightDp: Int): WidgetSizeBucket = when {
    minWidthDp < 180 -> WidgetSizeBucket.SMALL
    minWidthDp < 300 -> WidgetSizeBucket.DEFAULT
    else -> WidgetSizeBucket.LARGE
}

fun radarSizeBucket(minWidthDp: Int, minHeightDp: Int): WidgetSizeBucket = when {
    minWidthDp < 250 -> WidgetSizeBucket.SMALL
    minWidthDp < 400 -> WidgetSizeBucket.DEFAULT
    else -> WidgetSizeBucket.LARGE
}

// ---------------------------------------------------------------------------
// Base sizes: today's values, exactly (the DEFAULT bucket).
// ---------------------------------------------------------------------------

/** Main widget condition icon, dp (widget_main.xml, 44dp). */
const val MAIN_ICON_DP: Float = 44f

/** Main widget text sizes, sp (WidgetRemoteViews, before this change).
 * Audit #4 item D: the hero temp was 34sp while every other widget
 * size already sat at 0.59–0.92x its app counterpart — the temp was
 * the outlier (0.47x the app's 72sp displayLarge hero). 44sp restores
 * the app's proportions at the widget's 44dp icon: temp/icon 44/44 =
 * 1.0 against the app's 72sp/68dp = 1.06, and temp/place 44/13 = 3.38
 * against the app's 72/22 = 3.27. At a LARGE placement it renders
 * 66sp, close to the app's 72sp hero. The temp view is wrap_content
 * and the icon row's spacers absorb the +10.8dp stack growth, so no
 * layout change is needed; the height-fit cap still governs small
 * placements. All other sizes are unchanged: the strip already
 * matches the app (label 11sp = labelSmall 11sp, temp 15sp vs
 * titleMedium 16sp, icon 28dp vs 32dp). */
const val MAIN_LOGO_SP: Float = 12f
const val MAIN_TEMP_SP: Float = 44f
const val MAIN_PLACE_SP: Float = 13f
const val MAIN_CONDITION_SP: Float = 12f
const val MAIN_HIGHLOW_SP: Float = 12f
const val MAIN_UPDATED_SP: Float = 10f
const val MAIN_TICKER_SP: Float = 11f

/** Strip widget hour icon, dp (widget_strip.xml, 28dp). */
const val STRIP_ICON_DP: Float = 28f

/** Strip widget text sizes, sp (WidgetRemoteViews, before this change). */
const val STRIP_PLACE_SP: Float = 12f
const val STRIP_LABEL_SP: Float = 11f
const val STRIP_TEMP_SP: Float = 15f

/** Radar widget label text size, sp (WidgetRemoteViews, before this change). */
const val RADAR_LABEL_SP: Float = 11f

/**
 * Bitmap-text line height per sp of text size: The bundled faces'
 * ascent+descent is ~1.2x the text size, plus the renderer's 1dp
 * padding on each side ([WidgetTextBitmapRenderer.PADDING_DP]).
 * An estimate for stack-height math (the renderer measures exactly
 * at draw time); the 0.5dp slack in the fit checks absorbs it.
 */
const val WIDGET_TEXT_LINE_HEIGHT_FACTOR: Float = 1.2f
const val WIDGET_TEXT_LINE_PADDING_DP: Float = 2f

/** Height of one bitmap text run at [textSp], in dp (estimate). */
fun widgetTextLineHeightDp(textSp: Float): Float =
    textSp * WIDGET_TEXT_LINE_HEIGHT_FACTOR + WIDGET_TEXT_LINE_PADDING_DP

/** Pixels for [dp] at [density] (displayMetrics.density), at least 1. */
fun widgetDpToPx(dp: Float, density: Float): Int =
    max(1, (dp * density).roundToInt())

// ---------------------------------------------------------------------------
// Height-fit cap: the effective scale never overflows the allocation.
// ---------------------------------------------------------------------------

/**
 * The main widget's content-stack height at [scale], in dp:
 * logo box + icon/temp row + place + condition + high/low +
 * updated + ticker + root padding (8dp each side) + the place
 * (2dp) and ticker (6dp) top margins. At scale 1.0 this is
 * ~185dp — taller than the 110dp declared minimum, which is why
 * the fit cap (not the bucket) governs a literal-minimum
 * placement; real 2-row allocations are ~280dp (measured).
 */
fun mainStackHeightDp(scale: Float): Float {
    val logo = widgetTextLineHeightDp(MAIN_LOGO_SP) + 4f
    val iconRow = max(MAIN_ICON_DP, widgetTextLineHeightDp(MAIN_TEMP_SP))
    val lines = widgetTextLineHeightDp(MAIN_PLACE_SP) +
        widgetTextLineHeightDp(MAIN_CONDITION_SP) +
        widgetTextLineHeightDp(MAIN_HIGHLOW_SP) +
        widgetTextLineHeightDp(MAIN_UPDATED_SP)
    val ticker = widgetTextLineHeightDp(MAIN_TICKER_SP) + 6f
    val chrome = 16f + 2f + 6f
    return (logo + iconRow + lines + ticker + chrome) * scale
}

/**
 * The strip's content-stack height at [scale], in dp: place line +
 * one hour column (label + icon + icon/temp gap + temp) + root
 * padding (8dp each side). At scale 1.0 this is 99.6dp — taller
 * than the 40dp declared minimum, and just over a real 1-row
 * allocation (~90dp, measured). The estimate is conservative
 * (see the "Strip height" note above), so it governs only
 * sub-row placements via [stripHeightFitScale]; at one row or
 * taller the strip renders exactly DEFAULT.
 */
fun stripStackHeightDp(scale: Float): Float {
    val column = widgetTextLineHeightDp(STRIP_LABEL_SP) +
        STRIP_ICON_DP +
        STRIP_ICON_TEMP_GAP_DP +
        widgetTextLineHeightDp(STRIP_TEMP_SP)
    return (widgetTextLineHeightDp(STRIP_PLACE_SP) + column + 16f) * scale
}

/**
 * Largest scale whose stack of height [stackHeightAtScale1] fits
 * in [minHeightDp]. Unknown/non-positive heights (no options
 * reported) return 1.0 — no cap, the bucket decides. Clamped to
 * [0.25, 2.0]: below 0.25 the text is unreadable and the
 * allocation is degenerate; above 2.0 the bucket is the binding
 * limit anyway.
 */
fun heightFitScale(stackHeightAtScale1: Float, minHeightDp: Int): Float {
    if (minHeightDp <= 0 || stackHeightAtScale1 <= 0f) return 1.0f
    return (minHeightDp / stackHeightAtScale1).coerceIn(0.25f, 2.0f)
}

/**
 * Effective scale: the bucket's target, pulled down by the
 * height-fit cap where the stack would overflow. Never above the
 * bucket scale (width alone never grows content the height cannot
 * hold), never below 0.25.
 */
fun effectiveScale(bucketScale: Float, fitScale: Float): Float =
    min(bucketScale, fitScale).coerceIn(0.25f, 1.5f)

// ---------------------------------------------------------------------------
// Strip one-row rule (0.4.3, audit #4 item B) + icon/temp gap (item C).
// ---------------------------------------------------------------------------

/**
 * Height of one launcher row for the strip, in dp. The strip's
 * resizeMode is horizontal-only, so its height is one row
 * (~88–90dp measured on Robert's phone) — except when the
 * launcher hands it more, as it did on 2026-11-28 (~189dp).
 */
const val STRIP_ONE_ROW_HEIGHT_DP: Int = 90

/**
 * Reserved gap between an hour icon's bottom and its temp's top,
 * in dp at scale 1.0 (0.4.3, audit #4 item C). The measured gap
 * was 5px at LARGE / 2px at DEFAULT — tight enough to read as
 * touching; 4dp (≈9px at Robert's ~2.22 px/dp) is visibly open
 * without pushing the stack taller than one row can hold.
 * [WidgetRemoteViews.buildStrip] applies it as transparent space at the bottom of
 * the rendered icon bitmap, so it works on every API level
 * (minSdk 24 — RemoteViews cannot set a margin below API 31).
 */
const val STRIP_ICON_TEMP_GAP_DP: Float = 4f

/** Icon/temp gap at [scale], in dp (see [STRIP_ICON_TEMP_GAP_DP]). */
fun stripIconTempGapDp(scale: Float): Float = STRIP_ICON_TEMP_GAP_DP * scale

/**
 * Height-fit scale for the strip, bound to ONE row (0.4.3, audit
 * #4 item B). At or above one row ([STRIP_ONE_ROW_HEIGHT_DP])
 * this is exactly 1.0 — extra allocated height NEVER grows the
 * glyphs (that is what 0.4.2 got wrong: at Robert's 189dp
 * placement the old cap released and the width-keyed LARGE
 * bucket scaled the strip to 1.5x). Below one row the
 * conservative stack fit governs, so a sub-row placement shrinks
 * instead of clipping. The 0.90 -> 1.0 step at exactly one row
 * is deliberate: the stack estimate (see [stripStackHeightDp])
 * is conservative, and DEFAULT is the proven 1-row rendering
 * (pre-0.4.2 fixed sizes in an ~88dp row, measured 2026-11-28
 * 11:40) — so one full row renders exactly DEFAULT rather than
 * the estimate's 0.90x.
 */
fun stripHeightFitScale(minHeightDp: Int): Float {
    if (minHeightDp >= STRIP_ONE_ROW_HEIGHT_DP) return 1.0f
    return heightFitScale(stripStackHeightDp(1.0f), minHeightDp)
}

/** True when the allocated size is known (both dimensions positive). */
fun hasKnownSize(minWidthDp: Int, minHeightDp: Int): Boolean =
    minWidthDp > 0 && minHeightDp > 0

// ---------------------------------------------------------------------------
// Main widget sizing
// ---------------------------------------------------------------------------

/** Every size the main widget renders with, for one placement. */
data class MainWidgetSizing(
    val bucket: WidgetSizeBucket,
    /** Effective scale (bucket scale, height-fit capped). */
    val scale: Float,
    val iconDp: Float,
    val logoSp: Float,
    val tempSp: Float,
    val placeSp: Float,
    val conditionSp: Float,
    val highLowSp: Float,
    val updatedSp: Float,
    val tickerSp: Float,
    /**
     * Max width of a short text run (place / condition / high-low /
     * updated / temp), in dp: the allocated width minus the 8dp
     * root padding on each side. The renderer ellipsises to this,
     * so a long place name can never spill past the widget's edges
     * (the old fixed 180dp cap could — in a 110dp widget).
     */
    val maxTextWidthDp: Float,
    /**
     * Max width of the logo / ticker / empty-prompt runs, in dp:
     * same allocated-width cap (the old fixed 320dp cap could
     * overflow any real placement).
     */
    val maxWideWidthDp: Float,
    /** Estimated stack height at [scale], in dp (see [mainStackHeightDp]). */
    val stackHeightDp: Float
)

/** Today's rendering, exactly: DEFAULT bucket, scale 1.0. (Audit #4
 * item D moved the hero temp 34sp -> 44sp; every other value here is
 * still 0.4.2's.) */
fun defaultMainWidgetSizing(): MainWidgetSizing = MainWidgetSizing(
    bucket = WidgetSizeBucket.DEFAULT,
    scale = 1.0f,
    iconDp = MAIN_ICON_DP,
    logoSp = MAIN_LOGO_SP,
    tempSp = MAIN_TEMP_SP,
    placeSp = MAIN_PLACE_SP,
    conditionSp = MAIN_CONDITION_SP,
    highLowSp = MAIN_HIGHLOW_SP,
    updatedSp = MAIN_UPDATED_SP,
    tickerSp = MAIN_TICKER_SP,
    maxTextWidthDp = 180f,
    maxWideWidthDp = 320f,
    stackHeightDp = mainStackHeightDp(1.0f)
)

/** Sizing for a placement [minWidthDp] x [minHeightDp] (options dp). */
fun mainWidgetSizing(minWidthDp: Int, minHeightDp: Int): MainWidgetSizing {
    if (!hasKnownSize(minWidthDp, minHeightDp)) return defaultMainWidgetSizing()
    val bucket = mainSizeBucket(minWidthDp, minHeightDp)
    val scale = effectiveScale(
        bucket.scale,
        heightFitScale(mainStackHeightDp(1.0f), minHeightDp)
    )
    val maxWidth = max(48f, minWidthDp - 16f)
    return MainWidgetSizing(
        bucket = bucket,
        scale = scale,
        iconDp = MAIN_ICON_DP * scale,
        logoSp = MAIN_LOGO_SP * scale,
        tempSp = MAIN_TEMP_SP * scale,
        placeSp = MAIN_PLACE_SP * scale,
        conditionSp = MAIN_CONDITION_SP * scale,
        highLowSp = MAIN_HIGHLOW_SP * scale,
        updatedSp = MAIN_UPDATED_SP * scale,
        tickerSp = MAIN_TICKER_SP * scale,
        maxTextWidthDp = maxWidth,
        maxWideWidthDp = maxWidth,
        stackHeightDp = mainStackHeightDp(scale)
    )
}

/**
 * No-clip guarantee for the main widget at this placement: the
 * icon fits the allocated height with margin, the estimated stack
 * fits the allocated height (0.5dp slack for the line-height
 * estimate), and every text-run cap fits the allocated width with
 * margin. The renderer ellipsises every run to its cap, so a run
 * can never exceed the cap it is checked against.
 */
fun mainWidgetContentFits(minWidthDp: Int, minHeightDp: Int): Boolean {
    if (!hasKnownSize(minWidthDp, minHeightDp)) return true
    val sizing = mainWidgetSizing(minWidthDp, minHeightDp)
    return sizing.iconDp <= minHeightDp - 16f &&
        sizing.stackHeightDp <= minHeightDp + 0.5f &&
        sizing.maxTextWidthDp <= minWidthDp - 8f &&
        sizing.maxWideWidthDp <= minWidthDp - 8f
}

// ---------------------------------------------------------------------------
// Strip widget sizing
// ---------------------------------------------------------------------------

/** Every size the hourly strip renders with, for one placement. */
data class StripWidgetSizing(
    val bucket: WidgetSizeBucket,
    /** Effective scale (bucket scale, height-fit capped). */
    val scale: Float,
    val iconDp: Float,
    val placeSp: Float,
    val labelSp: Float,
    val tempSp: Float,
    /** Reserved gap between icon bottom and temp top, in dp (item C). */
    val iconTempGapDp: Float,
    /** Hour columns shown at this width ([stripHourCount], unchanged). */
    val hourCount: Int,
    /** Width of one hour column, in dp (allocated width / count). */
    val columnWidthDp: Float,
    /**
     * Max width of one column's label/temp run, in dp: the column
     * width minus 4dp. The renderer ellipsises to this, so a run
     * can never spill into the next column or past the widget edge
     * (the old fixed 56dp cap could — a 180dp placement's columns
     * are only 45dp wide).
     */
    val maxColumnWidthDp: Float,
    /** Max width of the place / empty-prompt runs, in dp. */
    val maxWideWidthDp: Float,
    /** Estimated stack height at [scale], in dp (see [stripStackHeightDp]). */
    val stackHeightDp: Float
)

/** Today's rendering, exactly: DEFAULT bucket, scale 1.0. */
fun defaultStripWidgetSizing(): StripWidgetSizing = StripWidgetSizing(
    bucket = WidgetSizeBucket.DEFAULT,
    scale = 1.0f,
    iconDp = STRIP_ICON_DP,
    placeSp = STRIP_PLACE_SP,
    labelSp = STRIP_LABEL_SP,
    tempSp = STRIP_TEMP_SP,
    iconTempGapDp = STRIP_ICON_TEMP_GAP_DP,
    hourCount = stripHourCount(STRIP_DEFAULT_MIN_WIDTH_DP),
    columnWidthDp = STRIP_DEFAULT_MIN_WIDTH_DP / 4f,
    maxColumnWidthDp = 56f,
    maxWideWidthDp = 320f,
    stackHeightDp = stripStackHeightDp(1.0f)
)

/** Sizing for a placement [minWidthDp] x [minHeightDp] (options dp). */
fun stripWidgetSizing(minWidthDp: Int, minHeightDp: Int): StripWidgetSizing {
    if (!hasKnownSize(minWidthDp, minHeightDp)) return defaultStripWidgetSizing()
    val bucket = stripSizeBucket(minWidthDp, minHeightDp)
    // 0.4.3 (audit #4 item B): height-bound to ONE row — the
    // allocated height never grows the glyphs (see
    // [stripHeightFitScale]); the width-keyed bucket only caps
    // narrow placements.
    val scale = effectiveScale(
        bucket.scale,
        stripHeightFitScale(minHeightDp)
    )
    val count = stripHourCount(minWidthDp)
    val columnWidth = minWidthDp / count.toFloat()
    return StripWidgetSizing(
        bucket = bucket,
        scale = scale,
        iconDp = STRIP_ICON_DP * scale,
        placeSp = STRIP_PLACE_SP * scale,
        labelSp = STRIP_LABEL_SP * scale,
        tempSp = STRIP_TEMP_SP * scale,
        iconTempGapDp = stripIconTempGapDp(scale),
        hourCount = count,
        columnWidthDp = columnWidth,
        maxColumnWidthDp = max(24f, columnWidth - 4f),
        maxWideWidthDp = max(48f, minWidthDp - 16f),
        stackHeightDp = stripStackHeightDp(scale)
    )
}

/**
 * No-clip guarantee for the strip at this placement: the icon
 * fits the allocated height with margin, every column run is
 * capped inside its column (which is inside the widget), and
 * the stack fits — with one carve-out (0.4.3 item B): at or
 * above one row the stack ESTIMATE (99.6dp at scale 1.0) exceeds
 * the allocation, but DEFAULT is the proven 1-row rendering
 * (pre-0.4.2 fixed sizes in an ~88dp row, no clipping), so the
 * estimate does not count against a full row; below one row the
 * estimated stack must fit the allocated height (0.5dp slack).
 */
fun stripWidgetContentFits(minWidthDp: Int, minHeightDp: Int): Boolean {
    if (!hasKnownSize(minWidthDp, minHeightDp)) return true
    val sizing = stripWidgetSizing(minWidthDp, minHeightDp)
    val heightOk = minHeightDp >= STRIP_ONE_ROW_HEIGHT_DP ||
        sizing.stackHeightDp <= minHeightDp + 0.5f
    return sizing.iconDp <= minHeightDp - 8f &&
        heightOk &&
        sizing.maxColumnWidthDp <= sizing.columnWidthDp &&
        sizing.maxWideWidthDp <= minWidthDp - 8f
}

// ---------------------------------------------------------------------------
// Radar widget sizing (label + bake size)
// ---------------------------------------------------------------------------

/** The composited radar bitmap's pixel size for one placement. */
data class RadarBakeSize(val widthPx: Int, val heightPx: Int)

/** Every size the radar widget renders with, for one placement. */
data class RadarWidgetSizing(
    val bucket: WidgetSizeBucket,
    /** Label scale (bucket scale — the label is one line, no stack). */
    val scale: Float,
    val labelSp: Float,
    /** Max width of the label run, in dp (allocated width, padded). */
    val maxLabelWidthDp: Float,
    /** Bake size in px (see [radarBakeSizePx]). */
    val bakeSize: RadarBakeSize
)

/** Today's rendering, exactly: DEFAULT bucket, 830x290 bake. */
fun defaultRadarWidgetSizing(): RadarWidgetSizing = RadarWidgetSizing(
    bucket = WidgetSizeBucket.DEFAULT,
    scale = 1.0f,
    labelSp = RADAR_LABEL_SP,
    maxLabelWidthDp = 320f,
    bakeSize = RadarBakeSize(RADAR_WIDGET_WIDTH_PX, RADAR_WIDGET_HEIGHT_PX)
)

/**
 * Bake size in px for a placement [minWidthDp] x [minHeightDp].
 * (Pixel sizes, like today's fixed 830x290 — the compositor has
 * always assumed a ~2.6 density, and this keeps that assumption
 * rather than re-deriving it per device.)
 *
 * - DEFAULT bucket: exactly today's 830x290 — the bake is
 *   byte-identical to today, and the layout's centerCrop handles
 *   the placement aspect exactly as it does today.
 * - SMALL / LARGE: the bake is scaled by the bucket, then matched
 *   to the placement's aspect (so centerCrop wastes less of the
 *   bake — a narrow widget gets a narrower image, not a cropped
 *   wide one), then capped so the RGB_565 byte count never exceeds
 *   today's 830x290 (481,400 B): a resize never grows the
 *   RemoteViews Binder load. The blip radii stay fixed px (the
 *   pure blip spec), so the dot is the same size on every bake.
 */
fun radarBakeSizePx(
    minWidthDp: Int,
    minHeightDp: Int
): RadarBakeSize {
    if (!hasKnownSize(minWidthDp, minHeightDp)) {
        return RadarBakeSize(RADAR_WIDGET_WIDTH_PX, RADAR_WIDGET_HEIGHT_PX)
    }
    val bucket = radarSizeBucket(minWidthDp, minHeightDp)
    if (bucket == WidgetSizeBucket.DEFAULT) {
        return RadarBakeSize(RADAR_WIDGET_WIDTH_PX, RADAR_WIDGET_HEIGHT_PX)
    }
    val scale = bucket.scale
    var width = RADAR_WIDGET_WIDTH_PX * scale
    var height = RADAR_WIDGET_HEIGHT_PX * scale
    val placementAspect = minWidthDp.toFloat() / minHeightDp
    if (width / height > placementAspect) {
        width = height * placementAspect
    } else {
        height = width / placementAspect
    }
    val maxPixels = RADAR_WIDGET_WIDTH_PX * RADAR_WIDGET_HEIGHT_PX
    val pixels = width * height
    if (pixels > maxPixels) {
        val shrink = sqrt(maxPixels / pixels)
        width *= shrink
        height *= shrink
    }
    return RadarBakeSize(
        widthPx = max(1, width.roundToInt()),
        heightPx = max(1, height.roundToInt())
    )
}

/** Sizing for a placement [minWidthDp] x [minHeightDp] (options dp). */
fun radarWidgetSizing(
    minWidthDp: Int,
    minHeightDp: Int
): RadarWidgetSizing {
    if (!hasKnownSize(minWidthDp, minHeightDp)) return defaultRadarWidgetSizing()
    val bucket = radarSizeBucket(minWidthDp, minHeightDp)
    return RadarWidgetSizing(
        bucket = bucket,
        scale = bucket.scale,
        labelSp = RADAR_LABEL_SP * bucket.scale,
        maxLabelWidthDp = max(48f, minWidthDp - 16f),
        bakeSize = radarBakeSizePx(minWidthDp, minHeightDp)
    )
}

/**
 * No-clip guarantee for the radar widget at this placement: the
 * bake never exceeds today's Binder load (RGB_565 byte count at
 * or under 830x290), and the label run is capped inside the
 * allocated width with margin (the renderer ellipsises to it).
 */
fun radarWidgetContentFits(minWidthDp: Int, minHeightDp: Int): Boolean {
    if (!hasKnownSize(minWidthDp, minHeightDp)) return true
    val sizing = radarWidgetSizing(minWidthDp, minHeightDp)
    val bytes = radarWidgetBitmapByteCount(sizing.bakeSize.widthPx, sizing.bakeSize.heightPx)
    val todayBytes = radarWidgetBitmapByteCount(
        RADAR_WIDGET_WIDTH_PX, RADAR_WIDGET_HEIGHT_PX
    )
    return bytes <= todayBytes &&
        sizing.maxLabelWidthDp <= minWidthDp - 8f
}
