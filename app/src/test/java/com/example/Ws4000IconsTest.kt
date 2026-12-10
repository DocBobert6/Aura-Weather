package com.example

import com.example.data.mapper.WeatherMappers
import com.example.domain.model.WeatherCondition
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WS4000 illustrated icon set (Build 1, v0.5.0) — pure Kotlin, so it
 * runs in the kotlinc + JUnit harness.
 *
 * `getWeatherIcon` itself is Compose (CI-only), so — the same pattern
 * as WidgetAppIconArtworkTest — what is pinned here is everything pure
 * underneath it:
 *
 * 1. The pure name mirror [WeatherMappers.hourlyCellIconName] returns
 *    the new WS4000 glyph name for every condition, day and night.
 * 2. A source guard over HomeScreen.kt's `getWeatherIcon` body: no
 *    Material weather icon (WbSunny, Cloud, WaterDrop, AcUnit,
 *    Thunderstorm, Air, DarkMode, NightsStay) is reachable from it,
 *    and every WS4000 vector is referenced by it. The guard fails on
 *    the 0.4.3 tree (Material icons in the body) and passes on the fix
 *    — the discrimination the plan requires.
 * 3. The vectors themselves exist in Ws4000Icons.kt under their
 *    Ws4000 names.
 *
 * Source files are found via the `aura.repo.root` system property (the
 * pure-test script passes it); the fallback walks up from the working
 * directory, then tries this worker's scratch worktree.
 */
class Ws4000IconsTest {

    private fun repoRoot(): File {
        System.getProperty("aura.repo.root")?.let { return File(it) }
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            if (File(dir, "app/src/main/java/com/example/ui/home/HomeScreen.kt").exists()) return dir
            dir = dir.parentFile
        }
        val home = File(System.getProperty("user.home"), "workspace/aura-weather/repo-icons-A")
        if (File(home, "app/src/main/java/com/example/ui/home/HomeScreen.kt").exists()) return home
        throw IllegalStateException(
            "Could not locate the repo root: no aura.repo.root property, " +
                "no HomeScreen.kt walking up from user.dir=${System.getProperty("user.dir")}, " +
                "and no $home"
        )
    }

    private fun homeScreenSource(): String =
        File(repoRoot(), "app/src/main/java/com/example/ui/home/HomeScreen.kt").readText()

    private fun ws4000IconsSource(): String =
        File(repoRoot(), "app/src/main/java/com/example/ui/home/Ws4000Icons.kt").readText()

    /** The body of `fun getWeatherIcon(...)`, brace-matched. */
    private fun getWeatherIconBody(source: String): String {
        val start = source.indexOf("fun getWeatherIcon(")
        assertTrue("getWeatherIcon not found in HomeScreen.kt", start >= 0)
        val open = source.indexOf('{', start)
        var depth = 0
        var i = open
        while (i < source.length) {
            when (source[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return source.substring(open, i + 1)
                }
            }
            i++
        }
        throw IllegalStateException("getWeatherIcon body never closes")
    }

    // --- The pure mirror: every condition, day and night --------------

    @Test
    fun testMirrorMapsEveryConditionDayAndNightToWs4000Glyphs() {
        val expected = mapOf(
            (WeatherCondition.ClearDay to true) to "Ws4000Sun",
            (WeatherCondition.ClearDay to false) to "Ws4000Moon",
            (WeatherCondition.ClearNight to true) to "Ws4000Moon",
            (WeatherCondition.ClearNight to false) to "Ws4000Moon",
            (WeatherCondition.PartlyCloudyDay to true) to "Ws4000PartlyDay",
            (WeatherCondition.PartlyCloudyDay to false) to "Ws4000PartlyNight",
            (WeatherCondition.PartlyCloudyNight to true) to "Ws4000PartlyDay",
            (WeatherCondition.PartlyCloudyNight to false) to "Ws4000PartlyNight",
            (WeatherCondition.Cloudy to true) to "Ws4000Cloud",
            (WeatherCondition.Cloudy to false) to "Ws4000Cloud",
            (WeatherCondition.Fog to true) to "Ws4000Fog",
            (WeatherCondition.Fog to false) to "Ws4000Fog",
            (WeatherCondition.Haze to true) to "Ws4000Fog",
            (WeatherCondition.Haze to false) to "Ws4000Fog",
            (WeatherCondition.Drizzle to true) to "Ws4000Rain",
            (WeatherCondition.Drizzle to false) to "Ws4000Rain",
            (WeatherCondition.Rain to true) to "Ws4000Rain",
            (WeatherCondition.Rain to false) to "Ws4000Rain",
            (WeatherCondition.HeavyRain to true) to "Ws4000Rain",
            (WeatherCondition.HeavyRain to false) to "Ws4000Rain",
            (WeatherCondition.Thunderstorm to true) to "Ws4000Thunderstorm",
            (WeatherCondition.Thunderstorm to false) to "Ws4000Thunderstorm",
            (WeatherCondition.Snow to true) to "Ws4000Snow",
            (WeatherCondition.Snow to false) to "Ws4000Snow",
            (WeatherCondition.Sleet to true) to "Ws4000Snow",
            (WeatherCondition.Sleet to false) to "Ws4000Snow",
            (WeatherCondition.FreezingRain to true) to "Ws4000Snow",
            (WeatherCondition.FreezingRain to false) to "Ws4000Snow",
            (WeatherCondition.Windy to true) to "Ws4000Wind",
            (WeatherCondition.Windy to false) to "Ws4000Wind",
            (WeatherCondition.Unknown to true) to "Ws4000Sun",
            (WeatherCondition.Unknown to false) to "Ws4000NightsStay"
        )
        assertEquals(WeatherCondition.entries.size * 2, expected.size)
        for ((key, name) in expected) {
            val (condition, isDaytime) = key
            assertEquals(
                "$condition day=$isDaytime",
                name,
                WeatherMappers.hourlyCellIconName(condition, isDaytime)
            )
        }
    }

    @Test
    fun testMirrorNamesAreAllWs4000Names() {
        // No Material name can leak through the mirror for any pair.
        for (condition in WeatherCondition.entries) {
            for (isDaytime in listOf(true, false)) {
                val name = WeatherMappers.hourlyCellIconName(condition, isDaytime)
                assertTrue("$condition day=$isDaytime -> $name", name.startsWith("Ws4000"))
            }
        }
    }

    // --- Source guard over getWeatherIcon ------------------------------

    @Test
    fun testNoMaterialWeatherIconReachableFromGetWeatherIcon() {
        // Discrimination: this fails on the 0.4.3 tree, where the body
        // returns WbSunny / DarkMode / Cloud / WaterDrop / Thunderstorm
        // / AcUnit / Air / NightsStay. The body must contain no
        // Icons.Default reference at all — the WS4000 vectors are
        // plain vals, not Material icons.
        val body = getWeatherIconBody(homeScreenSource())
        assertFalse("getWeatherIcon still reaches a Material icon", body.contains("Icons.Default"))
        // Scoped to Icons.Default.*: the bare words appear legitimately
        // as WeatherCondition names (Cloudy, Thunderstorm), so only a
        // Material reference counts.
        for (material in listOf("WbSunny", "DarkMode", "Cloud", "WaterDrop", "Thunderstorm", "AcUnit", "Air", "NightsStay")) {
            assertFalse("getWeatherIcon still names $material", body.contains("Icons.Default.$material"))
        }
    }

    @Test
    fun testEveryWs4000GlyphReachableFromGetWeatherIcon() {
        val body = getWeatherIconBody(homeScreenSource())
        for (glyph in listOf(
            "Ws4000SunIcon",
            "Ws4000MoonIcon",
            "Ws4000PartlyDayIcon",
            "Ws4000PartlyNightIcon",
            "Ws4000CloudIcon",
            "Ws4000FogIcon",
            "Ws4000RainIcon",
            "Ws4000ThunderstormIcon",
            "Ws4000SnowIcon",
            "Ws4000WindIcon",
            "Ws4000NightsStayIcon"
        )) {
            assertTrue("getWeatherIcon never returns $glyph", body.contains(glyph))
        }
    }

    @Test
    fun testWs4000VectorsDefinedWithWs4000Names() {
        // Each vector's builder name is the mirror's name: the source
        // of truth for the icon-name agreement.
        val source = ws4000IconsSource()
        for (name in listOf(
            "Ws4000Sun",
            "Ws4000Moon",
            "Ws4000PartlyDay",
            "Ws4000PartlyNight",
            "Ws4000Cloud",
            "Ws4000Fog",
            "Ws4000Rain",
            "Ws4000Thunderstorm",
            "Ws4000Snow",
            "Ws4000Wind",
            "Ws4000NightsStay"
        )) {
            assertTrue("Ws4000Icons.kt never defines $name", source.contains("name = \"$name\""))
        }
    }
}
