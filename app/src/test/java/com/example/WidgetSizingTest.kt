package com.example

import com.example.ui.widget.RADAR_WIDGET_HEIGHT_PX
import com.example.ui.widget.RADAR_WIDGET_WIDTH_PX
import com.example.ui.widget.WidgetSizeBucket
import com.example.ui.widget.defaultMainWidgetSizing
import com.example.ui.widget.defaultRadarWidgetSizing
import com.example.ui.widget.defaultStripWidgetSizing
import com.example.ui.widget.effectiveScale
import com.example.ui.widget.heightFitScale
import com.example.ui.widget.mainSizeBucket
import com.example.ui.widget.mainStackHeightDp
import com.example.ui.widget.mainWidgetContentFits
import com.example.ui.widget.mainWidgetSizing
import com.example.ui.widget.radarBakeSizePx
import com.example.ui.widget.radarSizeBucket
import com.example.ui.widget.radarWidgetBitmapByteCount
import com.example.ui.widget.radarWidgetContentFits
import com.example.ui.widget.radarWidgetSizing
import com.example.ui.widget.stripSizeBucket
import com.example.ui.widget.stripStackHeightDp
import com.example.ui.widget.stripWidgetContentFits
import com.example.ui.widget.stripWidgetSizing
import com.example.ui.widget.widgetDpToPx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure tests for size-aware widget sizing (0.4.2, widget audit #3,
 * item 3): buckets + boundaries, scale factors, the DEFAULT bucket
 * reproducing today's rendering exactly, the no-clip guarantee at
 * the declared minimum sizes, larger placements growing content,
 * and the strip keeping fewer columns at narrow widths. They also
 * run in CI (testDebugUnitTest); run-pure-tests-widget3-B.sh
 * compiles this file so they run locally too.
 */
class WidgetSizingTest {

    private fun assertFloatEquals(expected: Float, actual: Float, delta: Float = 0.01f) {
        assertTrue(
            "expected $expected but was $actual",
            kotlin.math.abs(expected - actual) <= delta
        )
    }

    // -- Bucket selection, including boundaries ---------------------------

    @Test
    fun `main bucket is keyed on the smaller dimension`() {
        assertEquals(WidgetSizeBucket.SMALL, mainSizeBucket(109, 200))
        assertEquals(WidgetSizeBucket.SMALL, mainSizeBucket(200, 109))
        assertEquals(WidgetSizeBucket.DEFAULT, mainSizeBucket(110, 110))
        assertEquals(WidgetSizeBucket.DEFAULT, mainSizeBucket(179, 300))
        assertEquals(WidgetSizeBucket.DEFAULT, mainSizeBucket(300, 179))
        assertEquals(WidgetSizeBucket.LARGE, mainSizeBucket(180, 180))
        assertEquals(WidgetSizeBucket.LARGE, mainSizeBucket(375, 281))
        // A wide-but-short 4x2 stays DEFAULT: the stack is height-bound.
        assertEquals(WidgetSizeBucket.DEFAULT, mainSizeBucket(250, 110))
    }

    @Test
    fun `strip bucket is keyed on width`() {
        assertEquals(WidgetSizeBucket.SMALL, stripSizeBucket(179, 90))
        assertEquals(WidgetSizeBucket.DEFAULT, stripSizeBucket(180, 90))
        assertEquals(WidgetSizeBucket.DEFAULT, stripSizeBucket(299, 90))
        assertEquals(WidgetSizeBucket.LARGE, stripSizeBucket(300, 90))
        assertEquals(WidgetSizeBucket.LARGE, stripSizeBucket(375, 90))
    }

    @Test
    fun `radar bucket is keyed on width`() {
        assertEquals(WidgetSizeBucket.SMALL, radarSizeBucket(249, 110))
        assertEquals(WidgetSizeBucket.DEFAULT, radarSizeBucket(250, 110))
        assertEquals(WidgetSizeBucket.DEFAULT, radarSizeBucket(399, 180))
        assertEquals(WidgetSizeBucket.LARGE, radarSizeBucket(400, 180))
    }

    // -- Scale factors ------------------------------------------------------

    @Test
    fun `bucket scales are 075 10 and 15`() {
        assertFloatEquals(0.75f, WidgetSizeBucket.SMALL.scale)
        assertFloatEquals(1.0f, WidgetSizeBucket.DEFAULT.scale)
        assertFloatEquals(1.5f, WidgetSizeBucket.LARGE.scale)
    }

    @Test
    fun `height-fit cap pulls the scale down but never above the bucket`() {
        assertFloatEquals(0.5f, heightFitScale(200f, 100))
        assertFloatEquals(1.5f, heightFitScale(200f, 300))
        assertFloatEquals(1.0f, heightFitScale(200f, 0))
        assertFloatEquals(1.0f, heightFitScale(200f, -10))
        assertFloatEquals(0.8f, effectiveScale(1.5f, 0.8f))
        assertFloatEquals(1.0f, effectiveScale(1.0f, 2.0f))
        assertFloatEquals(0.25f, effectiveScale(0.75f, 0.1f))
    }

    @Test
    fun `stack heights match the layout arithmetic`() {
        // Main at scale 1: logo 20.4 + icon row 54.8 + lines 64.4 +
        // ticker 21.2 + chrome 24 = 184.8 (audit #4 item D: the hero
        // temp went 34sp -> 44sp, so the icon row is max(44, 54.8)).
        assertFloatEquals(184.8f, mainStackHeightDp(1.0f), 0.5f)
        assertFloatEquals(277.2f, mainStackHeightDp(1.5f), 0.5f)
        // Strip at scale 1: place 16.4 + label 15.2 + icon 28 +
        // icon/temp gap 4 + temp 20 + padding 16 = 99.6.
        assertFloatEquals(99.6f, stripStackHeightDp(1.0f), 0.5f)
    }

    @Test
    fun `dp to px rounds and never returns zero`() {
        assertEquals(73, widgetDpToPx(28f, 2.6f))
        assertEquals(114, widgetDpToPx(44f, 2.6f))
        assertEquals(1, widgetDpToPx(0.1f, 2.6f))
    }

    // -- DEFAULT bucket == today's rendering, exactly ----------------------

    @Test
    fun `default main sizing is the aligned rendering`() {
        // Audit #4 item D: the hero temp is 44sp now (was 34sp) to
        // match the app's proportions; every other value is still
        // 0.4.2's.
        val sizing = defaultMainWidgetSizing()
        assertEquals(WidgetSizeBucket.DEFAULT, sizing.bucket)
        assertFloatEquals(1.0f, sizing.scale)
        assertFloatEquals(44f, sizing.iconDp)
        assertFloatEquals(44f, sizing.tempSp)
        assertFloatEquals(13f, sizing.placeSp)
        assertFloatEquals(12f, sizing.conditionSp)
        assertFloatEquals(12f, sizing.highLowSp)
        assertFloatEquals(10f, sizing.updatedSp)
        assertFloatEquals(12f, sizing.logoSp)
        assertFloatEquals(11f, sizing.tickerSp)
    }

    @Test
    fun `default strip sizing is todays exact values`() {
        val sizing = defaultStripWidgetSizing()
        assertEquals(WidgetSizeBucket.DEFAULT, sizing.bucket)
        assertFloatEquals(1.0f, sizing.scale)
        assertFloatEquals(28f, sizing.iconDp)
        assertFloatEquals(12f, sizing.placeSp)
        assertFloatEquals(11f, sizing.labelSp)
        assertFloatEquals(15f, sizing.tempSp)
    }

    @Test
    fun `default radar sizing is todays exact values`() {
        val sizing = defaultRadarWidgetSizing()
        assertEquals(WidgetSizeBucket.DEFAULT, sizing.bucket)
        assertFloatEquals(1.0f, sizing.scale)
        assertFloatEquals(11f, sizing.labelSp)
        assertEquals(RADAR_WIDGET_WIDTH_PX, sizing.bakeSize.widthPx)
        assertEquals(RADAR_WIDGET_HEIGHT_PX, sizing.bakeSize.heightPx)
    }

    @Test
    fun `a real 2x2 placement keeps scale 10`() {
        // A 2-row allocation with room for the stack renders at
        // exactly today's scale (the fit cap does not engage).
        val sizing = mainWidgetSizing(160, 280)
        assertEquals(WidgetSizeBucket.DEFAULT, sizing.bucket)
        assertFloatEquals(1.0f, sizing.scale)
        assertFloatEquals(44f, sizing.iconDp)
        assertFloatEquals(44f, sizing.tempSp)
    }

    @Test
    fun `unknown size falls back to todays rendering`() {
        assertFloatEquals(1.0f, mainWidgetSizing(0, 0).scale)
        assertFloatEquals(1.0f, stripWidgetSizing(-5, 40).scale)
        assertFloatEquals(1.0f, radarWidgetSizing(250, 0).scale)
        assertEquals(RADAR_WIDGET_WIDTH_PX, radarBakeSizePx(0, 0).widthPx)
    }

    // -- No-clip guarantee at the declared minimum sizes -------------------

    @Test
    fun `main content fits at its 110x110 minimum`() {
        assertTrue(mainWidgetContentFits(110, 110))
        val sizing = mainWidgetSizing(110, 110)
        // The height-fit cap shrinks it to fit instead of clipping:
        // icon and stack inside the allocation with margin.
        assertTrue(sizing.iconDp <= 110f - 16f)
        assertTrue(sizing.stackHeightDp <= 110f + 0.5f)
        assertTrue(sizing.maxTextWidthDp <= 110f - 8f)
        assertTrue(sizing.maxWideWidthDp <= 110f - 8f)
    }

    @Test
    fun `strip content fits at its 180x40 minimum`() {
        assertTrue(stripWidgetContentFits(180, 40))
        val sizing = stripWidgetSizing(180, 40)
        assertTrue(sizing.iconDp <= 40f - 8f)
        assertTrue(sizing.stackHeightDp <= 40f + 0.5f)
        assertTrue(sizing.maxColumnWidthDp <= sizing.columnWidthDp)
        assertTrue(sizing.maxWideWidthDp <= 180f - 8f)
    }

    @Test
    fun `radar content fits at its 250x110 minimum`() {
        assertTrue(radarWidgetContentFits(250, 110))
        val sizing = radarWidgetSizing(250, 110)
        assertEquals(RADAR_WIDGET_WIDTH_PX, sizing.bakeSize.widthPx)
        assertEquals(RADAR_WIDGET_HEIGHT_PX, sizing.bakeSize.heightPx)
        assertTrue(sizing.maxLabelWidthDp <= 250f - 8f)
    }

    @Test
    fun `content fits at realistic and large placements too`() {
        // Robert's screenshot sizes: main ~375x281, strip ~375x90.
        assertTrue(mainWidgetContentFits(375, 281))
        assertTrue(stripWidgetContentFits(375, 90))
        assertTrue(radarWidgetContentFits(375, 180))
        assertTrue(mainWidgetContentFits(400, 400))
        assertTrue(stripWidgetContentFits(320, 90))
        assertTrue(radarWidgetContentFits(400, 180))
        assertTrue(mainWidgetContentFits(250, 110))
        assertTrue(stripWidgetContentFits(250, 110))
    }

    // -- Larger yields larger content ----------------------------------------

    @Test
    fun `a larger main placement grows icons and text`() {
        val small = mainWidgetSizing(110, 110)
        val large = mainWidgetSizing(400, 400)
        assertTrue(large.iconDp > small.iconDp)
        assertTrue(large.tempSp > small.tempSp)
        assertTrue(large.placeSp > small.placeSp)
        assertFloatEquals(66f, large.iconDp)
        assertFloatEquals(66f, large.tempSp)
    }

    @Test
    fun `a wider strip grows columns not glyphs and keeps the height cap`() {
        val narrow = stripWidgetSizing(180, 40)
        val wide = stripWidgetSizing(320, 90)
        assertTrue(wide.iconDp > narrow.iconDp)
        assertTrue(wide.tempSp > narrow.tempSp)
        // 0.4.3 (audit #4 item B, corrected): at Robert's real
        // size the 1-row height rule holds the strip at exactly
        // DEFAULT — width grows columns, not glyphs. The 0.4.2
        // version of this test pinned ~0.94x here; that shrink
        // was needless, and the rule that produced it released
        // entirely at his real 189dp-tall placement (1.5x).
        val robert = stripWidgetSizing(375, 90)
        assertFloatEquals(1.0f, robert.scale)
        assertFloatEquals(28f, robert.iconDp)
        assertFloatEquals(15f, robert.tempSp)
        assertEquals(6, robert.hourCount)
    }

    @Test
    fun `a larger radar placement grows the label and matches aspect`() {
        val small = radarWidgetSizing(250, 110)
        val large = radarWidgetSizing(400, 180)
        assertTrue(large.labelSp > small.labelSp)
        assertFloatEquals(16.5f, large.labelSp)
        // Aspect-matched bake: close to the placement's 400/180 aspect.
        val bakeAspect = large.bakeSize.widthPx.toFloat() / large.bakeSize.heightPx
        assertTrue(kotlin.math.abs(bakeAspect - 400f / 180f) < 0.05f)
        // ...and never over today's Binder load.
        val bytes = radarWidgetBitmapByteCount(large.bakeSize.widthPx, large.bakeSize.heightPx)
        val today = radarWidgetBitmapByteCount(RADAR_WIDGET_WIDTH_PX, RADAR_WIDGET_HEIGHT_PX)
        assertTrue(bytes <= today)
    }

    @Test
    fun `a narrow radar placement bakes narrower not cropped`() {
        val sizing = radarWidgetSizing(180, 110)
        assertEquals(WidgetSizeBucket.SMALL, sizing.bucket)
        // Narrower bake than default, matched to the placement aspect.
        assertTrue(sizing.bakeSize.widthPx < RADAR_WIDGET_WIDTH_PX)
        val bakeAspect = sizing.bakeSize.widthPx.toFloat() / sizing.bakeSize.heightPx
        assertTrue(kotlin.math.abs(bakeAspect - 180f / 110f) < 0.05f)
    }

    // -- Strip keeps fewer columns at narrow widths -------------------------

    @Test
    fun `strip keeps fewer columns at narrow widths`() {
        assertEquals(4, stripWidgetSizing(180, 40).hourCount)
        assertEquals(4, stripWidgetSizing(249, 90).hourCount)
        assertEquals(5, stripWidgetSizing(250, 90).hourCount)
        assertEquals(6, stripWidgetSizing(300, 90).hourCount)
        assertEquals(6, stripWidgetSizing(375, 90).hourCount)
        // Column runs are capped inside their column at every width.
        assertTrue(stripWidgetSizing(180, 40).maxColumnWidthDp <= 45f)
        assertTrue(stripWidgetSizing(375, 90).maxColumnWidthDp <= 62.5f)
    }
}
