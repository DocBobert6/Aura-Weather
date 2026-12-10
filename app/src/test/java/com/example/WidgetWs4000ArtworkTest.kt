package com.example

import com.example.ui.widget.AppIconArtwork
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Build 1 (0.5.0): the widget drawables are WS4000 illustrated glyphs,
 * not the old flat Material art — and the widget render path no longer
 * tints them. Pure Kotlin — no Compose, no Android — so it runs in the
 * kotlinc + JUnit harness, reading the shipped drawable XMLs and the
 * WidgetRemoteViews source via the `aura.repo.root` system property
 * (the pure-test script passes it) with a walk-up fallback for CI.
 *
 * Discrimination: these tests FAIL on the 0.4.3 tree (all-white
 * Material drawables, no WS4000 marker, no black outline, tint calls
 * in WidgetRemoteViews) and pass on the fix.
 */
class WidgetWs4000ArtworkTest {

    private fun repoRoot(): File {
        System.getProperty("aura.repo.root")?.let { return File(it) }
        System.getenv("AURA_REPO")?.let { return File(it) }
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            if (File(dir, "app/src/main/res/drawable/ic_widget_sunny.xml").isFile) return dir
            dir = dir.parentFile
        }
        val home = File(System.getProperty("user.home"), "workspace/aura-weather/repo-icons-B")
        if (File(home, "app/src/main/res/drawable/ic_widget_sunny.xml").isFile) return home
        throw AssertionError(
            "Could not locate the repo root: no aura.repo.root property, " +
                "no AURA_REPO env, no app/src/main/res/drawable/ic_widget_sunny.xml " +
                "walking up from user.dir=${System.getProperty("user.dir")}, " +
                "and not under $home"
        )
    }

    private fun drawableXml(artwork: AppIconArtwork): String {
        val file = File(repoRoot(), "app/src/main/res/drawable/${artwork.widgetDrawableName}.xml")
        assertTrue("missing drawable ${artwork.widgetDrawableName}.xml", file.isFile)
        return file.readText()
    }

    /** Distinctive fragments of the old 0.4.3 Material pathData. */
    private val oldMaterialFragments = listOf(
        "m6.76 4.84l-1.8-1.79", // WbSunny
        "M12 3a9 9 0 1 0 9 9", // DarkMode
        "M19.35 10.04A7.49", // Cloud
        "M12 2c-5.33 4.55-8 8.48", // WaterDrop
        "M22 11h-4.17l3.24-3.24", // AcUnit
        "M14.5 17c0 1.65-1.35 3-3 3", // Air
        "M17.92 7.02C17.45 4.18" // Thunderstorm
    )

    @Test
    fun testNoWidgetDrawableIsOldFlatMaterialArt() {
        // Every drawable must be the new illustrated construction:
        // a WS4000 marker, a chunky black outline, more than one
        // path (a glyph, not a single flat shape) — and none of the
        // old Material geometry may survive in any of them.
        for (artwork in AppIconArtwork.entries) {
            val xml = drawableXml(artwork)
            assertTrue("${artwork.widgetDrawableName}: WS4000 marker", xml.contains("WS4000"))
            assertTrue(
                "${artwork.widgetDrawableName}: black outline",
                xml.contains("android:strokeColor=\"#000000\"")
            )
            val pathCount = Regex("android:pathData=").findAll(xml).count()
            assertTrue("${artwork.widgetDrawableName}: illustrated construction, not one flat path", pathCount >= 2)
            for (fragment in oldMaterialFragments) {
                assertTrue(
                    "${artwork.widgetDrawableName}: old Material geometry survives: $fragment",
                    !xml.contains(fragment)
                )
            }
        }
    }

    @Test
    fun testWidgetDrawablesAreBrightState() {
        // Widgets are static — every drawable is the bright state of
        // the emulator's two-state shimmer (650 ms bright / 260 ms
        // dim). The XML carries the marker and the enum names what
        // bright means for that glyph.
        for (artwork in AppIconArtwork.entries) {
            val xml = drawableXml(artwork)
            assertTrue("${artwork.widgetDrawableName}: Bright state marker", xml.contains("Bright state"))
            assertTrue("${artwork.widgetDrawableName}: bright state named", artwork.brightState.isNotBlank())
            assertTrue(
                "${artwork.widgetDrawableName}: bright state is the 650 ms state",
                artwork.brightState.contains("650 ms")
            )
        }
        // The rain bright state is specific: full-length streaks in
        // the lower position — the streaks must reach y=21, not stop
        // short as the dim state would.
        val rainXml = drawableXml(AppIconArtwork.Ws4000Rain)
        assertTrue("rain: full-length bright streaks", rainXml.contains("L 8.2 21"))
        // The storm bright state is specific: the bolt fully lit.
        val stormXml = drawableXml(AppIconArtwork.Ws4000Storm)
        assertTrue("storm: yellow bolt", stormXml.contains("android:fillColor=\"#FFD600\""))
    }

    @Test
    fun testMoonAndNightsStayStayDistinct() {
        // The two night drawables keep their distinct roles as they
        // exist today, redrawn in the new style: clear night is a
        // full moon disc + three stars; unknown at night is a crescent
        // (evenOdd) + one large star. Neither may be the other's art.
        val moonXml = drawableXml(AppIconArtwork.Ws4000Moon)
        val nightsStayXml = drawableXml(AppIconArtwork.Ws4000NightsStay)
        assertTrue("moon: full disc", moonXml.contains("M 11 4 A 7 7"))
        assertTrue("moon: three stars", Regex("android:pathData=\"M 19").findAll(moonXml).count() >= 2)
        assertTrue("moon: not a crescent", !moonXml.contains("evenOdd"))
        assertTrue("nightsStay: crescent", nightsStayXml.contains("evenOdd"))
        assertTrue("nightsStay: one large star", nightsStayXml.contains("M 18.5 14.2"))
        assertTrue("moon vs nightsStay: different art", moonXml != nightsStayXml)
        // Partly day and partly night differ the same way: sun vs
        // crescent moon over the same cloud.
        val partlyXml = drawableXml(AppIconArtwork.Ws4000PartlyDay)
        val partlyNightXml = drawableXml(AppIconArtwork.Ws4000PartlyNight)
        assertTrue("partly: rayed sun", partlyXml.contains("M 17 1.4"))
        assertTrue("partly: not a crescent", !partlyXml.contains("evenOdd"))
        assertTrue("partly night: crescent", partlyNightXml.contains("evenOdd"))
        assertTrue("partly vs partly night: different art", partlyXml != partlyNightXml)
    }

    @Test
    fun testWidgetRenderPathDoesNotTint() {
        // The illustrated drawables carry their own colours; a tint
        // would flatten them to one colour and destroy the black
        // outline. WidgetRemoteViews must contain no tint call for
        // condition icons and no tint helper. (The word "tint" may
        // still appear in an explanatory comment; the calls may not.)
        val source = File(
            repoRoot(),
            "app/src/main/java/com/example/ui/widget/WidgetRemoteViews.kt"
        ).readText()
        assertTrue("no setTint call", !source.contains("setTint("))
        assertTrue("no setColorFilter call", !source.contains("\"setColorFilter\""))
        assertTrue("no tint helper", !source.contains("conditionIconTintRes"))
    }

    @Test
    fun testEveryArtworkHasOneDistinctDrawable() {
        // Eleven glyphs, eleven files, no sharing: a redraw of one
        // condition must never silently move another.
        val names = AppIconArtwork.entries.map { it.widgetDrawableName }
        assertEquals(11, names.size)
        assertEquals(11, names.distinct().size)
        for (name in names) {
            assertTrue(name, File(repoRoot(), "app/src/main/res/drawable/$name.xml").isFile)
        }
    }
}
