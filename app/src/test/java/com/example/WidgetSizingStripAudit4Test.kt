package com.example

import com.example.ui.widget.STRIP_ICON_TEMP_GAP_DP
import com.example.ui.widget.STRIP_ONE_ROW_HEIGHT_DP
import com.example.ui.widget.WidgetSizeBucket
import com.example.ui.widget.defaultStripWidgetSizing
import com.example.ui.widget.stripHeightFitScale
import com.example.ui.widget.stripIconTempGapDp
import com.example.ui.widget.stripStackHeightDp
import com.example.ui.widget.stripWidgetContentFits
import com.example.ui.widget.stripWidgetSizing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure tests for the 0.4.3 strip fixes (widget audit #4, items B + C):
 * the strip's scale is height-bound to ONE row (a tall placement can
 * never scale a 1-row strip to LARGE), and the hour column reserves a
 * real, visible gap between icon bottom and temp top at every scale.
 * They also run in CI (testDebugUnitTest); run-pure-tests-widget4-B.sh
 * compiles this file so they run locally too.
 *
 * Discrimination: on the 0.4.2 code the tall-placement test fails
 * outright — stripWidgetSizing(375, 189).scale was 1.5 (LARGE), not
 * 1.0 — and the gap tests cannot even compile there (no
 * iconTempGapDp / stripIconTempGapDp). Verified against the 0.4.2
 * sources; see the 0.4.3 report.
 */
class WidgetSizingStripAudit4Test {

    private fun assertFloatEquals(expected: Float, actual: Float, delta: Float = 0.01f) {
        assertTrue(
            "expected $expected but was $actual",
            kotlin.math.abs(expected - actual) <= delta
        )
    }

    // -- Item B: the strip scale is height-bound to one row --------------

    @Test
    fun `tall placement never scales the strip to LARGE`() {
        // Robert's real placement: 375dp wide, ~189dp tall (navy
        // panel 420px at ~2.22 px/dp, measured 2026-11-28). 0.4.2
        // rendered this at 1.5x (icons ~37dp, temps ~22sp).
        val sizing = stripWidgetSizing(375, 189)
        // The width-keyed bucket is still LARGE — the height rule
        // is what stops the glyphs growing, not the bucket.
        assertEquals(WidgetSizeBucket.LARGE, sizing.bucket)
        assertFloatEquals(1.0f, sizing.scale)
        assertFloatEquals(28f, sizing.iconDp)
        assertFloatEquals(12f, sizing.placeSp)
        assertFloatEquals(11f, sizing.labelSp)
        assertFloatEquals(15f, sizing.tempSp)
        assertEquals(6, sizing.hourCount)
        assertTrue(stripWidgetContentFits(375, 189))
    }

    @Test
    fun `one row renders exactly DEFAULT`() {
        // At ~90dp tall the glyphs are today's values exactly —
        // 28dp icon, place 12sp / label 11sp / temp 15sp — at
        // every width, not the 0.4.2 ~0.94x shrink.
        for (width in listOf(250, 320, 375)) {
            val sizing = stripWidgetSizing(width, 90)
            assertFloatEquals(1.0f, sizing.scale)
            assertFloatEquals(28f, sizing.iconDp)
            assertFloatEquals(12f, sizing.placeSp)
            assertFloatEquals(11f, sizing.labelSp)
            assertFloatEquals(15f, sizing.tempSp)
        }
        assertFloatEquals(1.0f, defaultStripWidgetSizing().scale)
    }

    @Test
    fun `very wide and tall still stays DEFAULT`() {
        // Width growth shows as more / wider columns, not bigger
        // glyphs — even at an extreme 600x200dp placement.
        val sizing = stripWidgetSizing(600, 200)
        assertEquals(WidgetSizeBucket.LARGE, sizing.bucket)
        assertFloatEquals(1.0f, sizing.scale)
        assertFloatEquals(28f, sizing.iconDp)
        assertEquals(6, sizing.hourCount)
        assertTrue(sizing.columnWidthDp > stripWidgetSizing(375, 189).columnWidthDp)
    }

    @Test
    fun `stripHeightFitScale binds to one row`() {
        assertFloatEquals(1.0f, stripHeightFitScale(STRIP_ONE_ROW_HEIGHT_DP))
        assertFloatEquals(1.0f, stripHeightFitScale(189))
        assertFloatEquals(1.0f, stripHeightFitScale(400))
        // Below one row the conservative stack fit governs.
        assertFloatEquals(40f / 99.6f, stripHeightFitScale(40))
        assertTrue(stripHeightFitScale(89) < 1.0f)
    }

    @Test
    fun `sub-row placement shrinks to fit`() {
        val sizing = stripWidgetSizing(375, 40)
        assertFloatEquals(40f / 99.6f, sizing.scale)
        assertFloatEquals(28f * 40f / 99.6f, sizing.iconDp)
        assertTrue(stripWidgetContentFits(375, 40))
        assertTrue(stripWidgetContentFits(180, 40))
        val minimum = stripWidgetSizing(180, 40)
        assertTrue(minimum.iconDp <= 40f - 8f)
        assertTrue(minimum.stackHeightDp <= 40f + 0.5f)
    }

    @Test
    fun `narrow width still caps the scale`() {
        // The width-keyed SMALL bucket still binds a narrow
        // placement even when it is tall: 150dp wide x 120dp tall
        // stays at 0.75x, not DEFAULT.
        val sizing = stripWidgetSizing(150, 120)
        assertEquals(WidgetSizeBucket.SMALL, sizing.bucket)
        assertFloatEquals(0.75f, sizing.scale)
        assertFloatEquals(21f, sizing.iconDp)
        assertFloatEquals(11.25f, sizing.tempSp)
    }

    // -- Item C: the icon/temp gap ----------------------------------------

    @Test
    fun `icon temp gap scales with the placement`() {
        assertFloatEquals(4f, stripIconTempGapDp(1.0f))
        assertFloatEquals(3f, stripIconTempGapDp(0.75f))
        assertFloatEquals(6f, stripIconTempGapDp(1.5f))
        assertFloatEquals(STRIP_ICON_TEMP_GAP_DP, stripIconTempGapDp(1.0f))
    }

    @Test
    fun `sizing carries a visible gap at every scale`() {
        // DEFAULT: 4dp (~9px at Robert's ~2.22 px/dp, vs the
        // measured 2px before — visibly open, not touching).
        assertFloatEquals(4f, stripWidgetSizing(375, 90).iconTempGapDp)
        assertFloatEquals(4f, defaultStripWidgetSizing().iconTempGapDp)
        // SMALL bucket, tall placement: 3dp (~7px) — still open.
        assertFloatEquals(3f, stripWidgetSizing(150, 120).iconTempGapDp)
        // Sub-row: the gap shrinks with everything else, but a
        // real gap is still reserved — never zero.
        val minimum = stripWidgetSizing(180, 40)
        assertTrue(minimum.iconTempGapDp > 0f)
        assertFloatEquals(4f * minimum.scale, minimum.iconTempGapDp)
    }

    @Test
    fun `stack height reserves the gap`() {
        // Scale 1: place 16.4 + label 15.2 + icon 28 + gap 4 +
        // temp 20 + padding 16 = 99.6 — the gap is inside the
        // stack at every scale, so the fit math accounts for it.
        assertFloatEquals(99.6f, stripStackHeightDp(1.0f), 0.5f)
        assertFloatEquals(95.6f, stripStackHeightDp(1.0f) - stripIconTempGapDp(1.0f), 0.5f)
        assertFloatEquals(74.7f, stripStackHeightDp(0.75f), 0.5f)
        assertFloatEquals(149.4f, stripStackHeightDp(1.5f), 0.5f)
    }
}
