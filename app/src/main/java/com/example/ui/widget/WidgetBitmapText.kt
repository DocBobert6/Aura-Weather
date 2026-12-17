package com.example.ui.widget

import kotlin.math.ceil
import kotlin.math.max

/**
 * Pure bitmap-text helpers for the classic RemoteViews widgets (Item 3,
 * 0.3.2). The @font/ XML route failed on Robert's Pixel launcher — all
 * three widgets rendered system sans despite
 * `android:fontFamily="@font/..."` — so widget text is now drawn
 * with the bundled Typefaces on a Canvas into a bitmap and set via
 * `RemoteViews.setImageViewBitmap` (see [WidgetTextBitmapRenderer]).
 * This file holds the part of that pipeline that needs no Android:
 * sanitising, ellipsising, bitmap sizing, and the Binder budget check.
 * It is pure Kotlin, so it is unit-testable here and in CI.
 */

/** Which bundled face a widget text run uses. */
enum class WidgetTextFace {
    /** Numeral face (Fjalla One): temperatures and pure numbers. */
    Large,

    /** Word face (Barlow Condensed Bold): names, labels, mixed text. */
    Small
}

/**
 * All-caps presentation, enforced in code: both bundled faces have
 * real lowercase, so retro text is uppercased explicitly instead of
 * relying on caps-only glyphs. Pure, so the caps rule is unit-tested.
 */
fun retroCaps(text: String): String = text.uppercase(java.util.Locale.US)

/**
 * Glyph safety for the bundled faces, verified from both TTF cmaps
 * (Build 5): Fjalla One and Barlow Condensed Bold both carry digits,
 * degree, %, /, :, -, +, middot, parentheses, accented Latin, the
 * micro sign, superscript 1/2/3, en/em dashes, ellipsis, bullet,
 * curly quotes, multiply and minus signs — none of those need
 * rewriting any more. The one gap is subscript digits (U+2080-U+2089),
 * absent from Barlow Condensed (the word face), so subscripts still
 * fold to plain digits rather than rendering as a missing-glyph box.
 */
fun retroGlyphSafe(text: String): String =
    text.replace("\u2080", "0").replace("\u2081", "1").replace("\u2082", "2")
        .replace("\u2083", "3").replace("\u2084", "4").replace("\u2085", "5")
        .replace("\u2086", "6").replace("\u2087", "7").replace("\u2088", "8")
        .replace("\u2089", "9")

/** Bytes per pixel of Bitmap.Config.ARGB_8888 — the renderer's config. */
const val WIDGET_BITMAP_BYTES_PER_PIXEL = 4

/**
 * Binder budget for one RemoteViews update: a RemoteViews parcel travels
 * in a single Binder transaction, whose buffer is ~1 MB in total. Every
 * bitmap in one update shares that budget, so the renderer refuses any
 * single run that would eat it alone; the layout caps (see
 * WidgetRemoteViews) keep the real total far below it.
 */
const val WIDGET_BITMAP_BINDER_BUDGET_BYTES = 1_048_576L

/** ARGB_8888 byte size of a [widthPx] x [heightPx] bitmap. */
fun bitmapByteSize(widthPx: Int, heightPx: Int): Long =
    max(0, widthPx).toLong() * max(0, heightPx) * WIDGET_BITMAP_BYTES_PER_PIXEL

/** True when one bitmap of this size fits the Binder budget on its own. */
fun bitmapFitsBinderBudget(
    widthPx: Int,
    heightPx: Int,
    budgetBytes: Long = WIDGET_BITMAP_BINDER_BUDGET_BYTES
): Boolean = bitmapByteSize(widthPx, heightPx) <= budgetBytes

/** Pixel size of one rendered text run. */
data class BitmapTextSize(val widthPx: Int, val heightPx: Int)

/**
 * Bitmap size for one text run, from Paint measurements: [textWidthPx]
 * is `Paint.measureText`, [ascentPx]/[descentPx] are `Paint.ascent()` /
 * `Paint.descent()` (ascent is negative). [paddingPx] is added on all
 * four sides so no glyph edge is clipped. At least 1x1, never 0.
 */
fun computeBitmapSize(
    textWidthPx: Float,
    ascentPx: Float,
    descentPx: Float,
    paddingPx: Int
): BitmapTextSize {
    val width = ceil(textWidthPx).toInt() + paddingPx * 2
    val height = ceil(descentPx - ascentPx).toInt() + paddingPx * 2
    return BitmapTextSize(max(1, width), max(1, height))
}

/**
 * Ellipsize [text] to fit [maxWidthPx] as measured by [measure], keeping
 * as many leading characters as will fit and appending "..." (three
 * periods, matching the retro presentation). Text that already
 * fits is returned unchanged; text that cannot fit even "..." returns
 * "" so the caller can hide the view instead of drawing a stub.
 */
fun ellipsizeToWidth(
    text: String,
    maxWidthPx: Float,
    measure: (String) -> Float
): String {
    if (text.isEmpty() || measure(text) <= maxWidthPx) return text
    val ellipsis = "..."
    if (measure(ellipsis) > maxWidthPx) return ""
    var low = 0
    var high = text.length
    while (low < high) {
        val mid = (low + high + 1) / 2
        if (measure(text.substring(0, mid) + ellipsis) <= maxWidthPx) low = mid
        else high = mid - 1
    }
    return text.substring(0, low) + ellipsis
}
