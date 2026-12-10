package com.example.ui.home

import android.os.SystemClock
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.domain.model.WeatherCondition
import kotlinx.coroutines.delay

/**
 * WS4000-style illustrated condition glyphs (Build 1, v0.5.0).
 *
 * Redrawn from the WeatherStar 4000 emulator's look — chunky, black
 * outline, shaded — as Aura's own vectors. The emulator's GIF files
 * were NOT lifted: these are hand-built 24x24 ImageVectors in the same
 * visual language (yellow rayed sun, grey shaded cloud, blue rain
 * streaks, yellow bolt), verified against the reference frames at
 * /tmp/ws_Sunny.gif, /tmp/ws_Partly-Cloudy.gif and /tmp/ws_Rain.gif.
 *
 * Colours are baked into the vectors (a single Icon tint would flatten
 * the yellow sun, grey cloud and blue rain into one colour), so call
 * sites draw them with `tint = Color.Unspecified` — see
 * [Ws4000WeatherIcon]. The black outline sits on the light fill, so it
 * reads on the app's navy panels exactly as it does on the emulator's
 * light field. The shimmer is a draw-time transform (alpha / offset),
 * not a second copy of each vector: one vector per glyph.
 *
 * The old private vectors in HomeScreen.kt (FogIcon,
 * PartlyCloudyDayIcon, PartlyCloudyNightIcon) are replaced by
 * [Ws4000FogIcon], [Ws4000PartlyDayIcon] and [Ws4000PartlyNightIcon].
 * The widget drawables are NOT moved here — widgets stay on their own
 * artwork until their own step (Build 1's widget move is out of this
 * worker's scope; see the coordinator's brief).
 */

// Sun yellow, moon cream, cloud grey, cloud shade, rain blue,
// snowflake pale blue, wind pale slate, highlight pale yellow.
private val WsSunYellow = Color(0xFFFFC81E)
private val WsSunHighlight = Color(0xFFFFE98A)
private val WsBoltYellow = Color(0xFFFFD21F)
private val WsMoonCream = Color(0xFFFFF6C9)
private val WsMoonCrater = Color(0xFFD9C98A)
private val WsCloudGrey = Color(0xFFD7D7D7)
private val WsCloudShade = Color(0xFFA9A9A9)
private val WsRainBlue = Color(0xFF2E7DE9)
private val WsSnowBlue = Color(0xFFD6ECFF)
private val WsFogLine = Color(0xFFC7D6E2)
private val WsWindLine = Color(0xFFB9CBD9)
private val WsOutline = Color.Black

/**
 * Clear day: yellow disc with eight triangular rays and a pale
 * highlight ellipse — the emulator's sun. Rays are drawn first so the
 * disc covers their inner base chords; the highlight sits on top.
 */
val Ws4000SunIcon: ImageVector = ImageVector.Builder(
    name = "Ws4000Sun",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(
        fill = SolidColor(WsSunYellow),
        stroke = SolidColor(WsOutline),
        strokeLineWidth = 1.0f,
        strokeLineJoin = StrokeJoin.Round
    ) {
        // Eight triangular rays: inner radius 5.0 (inside the disc, so
        // the disc covers the base chords), tip radius 9.6.
        moveTo(17f, 10.5f)
        lineTo(21.6f, 12f)
        lineTo(17f, 13.5f)
        close()
        moveTo(16.6f, 9.52f)
        lineTo(18.79f, 5.21f)
        lineTo(14.48f, 7.4f)
        close()
        moveTo(13.5f, 7f)
        lineTo(12f, 2.4f)
        lineTo(10.5f, 7f)
        close()
        moveTo(9.52f, 7.4f)
        lineTo(5.21f, 5.21f)
        lineTo(7.4f, 9.52f)
        close()
        moveTo(7f, 13.5f)
        lineTo(2.4f, 12f)
        lineTo(7f, 10.5f)
        close()
        moveTo(7.4f, 14.48f)
        lineTo(5.21f, 18.79f)
        lineTo(9.52f, 16.6f)
        close()
        moveTo(10.5f, 17f)
        lineTo(12f, 21.6f)
        lineTo(13.5f, 17f)
        close()
        moveTo(14.48f, 16.6f)
        lineTo(18.79f, 18.79f)
        lineTo(16.6f, 14.48f)
        close()
    }
    path(
        fill = SolidColor(WsSunYellow),
        stroke = SolidColor(WsOutline),
        strokeLineWidth = 1.2f
    ) {
        // Sun disc, centre (12, 12), r 5.2.
        moveTo(12f, 6.8f)
        arcTo(5.2f, 5.2f, 0f, true, true, 12f, 17.2f)
        arcTo(5.2f, 5.2f, 0f, true, true, 12f, 6.8f)
        close()
    }
    path(fill = SolidColor(WsSunHighlight)) {
        // Pale highlight ellipse, top-left of the disc.
        moveTo(9.9f, 8.6f)
        arcTo(2.0f, 1.3f, 0f, true, true, 9.9f, 11.2f)
        arcTo(2.0f, 1.3f, 0f, true, true, 9.9f, 8.6f)
        close()
    }
}.build()

/**
 * Clear night: a full shaded moon disc with crater detail and three
 * small stars — never a bare crescent (the plan's device-gate line:
 * night shows moon + stars). The moon is a disc, not a crescent, so
 * clear night can never read as partly night.
 */
val Ws4000MoonIcon: ImageVector = ImageVector.Builder(
    name = "Ws4000Moon",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(
        fill = SolidColor(WsMoonCream),
        stroke = SolidColor(WsOutline),
        strokeLineWidth = 1.2f
    ) {
        // Moon disc, centre (12, 12), r 6.3.
        moveTo(12f, 5.7f)
        arcTo(6.3f, 6.3f, 0f, true, true, 12f, 18.3f)
        arcTo(6.3f, 6.3f, 0f, true, true, 12f, 5.7f)
        close()
    }
    path(fill = SolidColor(WsMoonCrater)) {
        // Crater dots on the disc.
        moveTo(10f, 8.9f)
        arcTo(1.1f, 1.1f, 0f, true, true, 10f, 11.1f)
        arcTo(1.1f, 1.1f, 0f, true, true, 10f, 8.9f)
        close()
        moveTo(14.5f, 12.1f)
        arcTo(1.4f, 1.4f, 0f, true, true, 14.5f, 14.9f)
        arcTo(1.4f, 1.4f, 0f, true, true, 14.5f, 12.1f)
        close()
        moveTo(11f, 14.9f)
        arcTo(0.9f, 0.9f, 0f, true, true, 11f, 16.7f)
        arcTo(0.9f, 0.9f, 0f, true, true, 11f, 14.9f)
        close()
    }
    path(fill = SolidColor(WsSunHighlight)) {
        // Three four-point stars around the disc.
        moveTo(4.6f, 3.1f)
        lineTo(5.12f, 4.48f)
        lineTo(6.5f, 5.0f)
        lineTo(5.12f, 5.52f)
        lineTo(4.6f, 6.9f)
        lineTo(4.08f, 5.52f)
        lineTo(2.7f, 5.0f)
        lineTo(4.08f, 4.48f)
        close()
        moveTo(19.3f, 4.7f)
        lineTo(19.71f, 5.79f)
        lineTo(20.8f, 6.2f)
        lineTo(19.71f, 6.61f)
        lineTo(19.3f, 7.7f)
        lineTo(18.89f, 6.61f)
        lineTo(17.8f, 6.2f)
        lineTo(18.89f, 5.79f)
        close()
        moveTo(20f, 15.7f)
        lineTo(20.36f, 16.64f)
        lineTo(21.3f, 17f)
        lineTo(20.36f, 17.36f)
        lineTo(20f, 18.3f)
        lineTo(19.64f, 17.36f)
        lineTo(18.7f, 17f)
        lineTo(19.64f, 16.64f)
        close()
    }
}.build()

/**
 * Unknown at night: crescent + one large star — distinct from the plain
 * moon disc, so a missing condition never reads as a clear night (the
 * 0.4.3 distinction: the app's Unknown at night was NightsStay, and the
 * widget still is). The crescent is one EvenOdd path: the moon disc
 * with an offset disc cut out of its right side, so the inner curve is
 * a real outlined edge, not a painted-over hole.
 */
val Ws4000NightsStayIcon: ImageVector = ImageVector.Builder(
    name = "Ws4000NightsStay",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(
        fill = SolidColor(WsMoonCream),
        stroke = SolidColor(WsOutline),
        strokeLineWidth = 1.2f,
        pathFillType = PathFillType.EvenOdd
    ) {
        // Outer disc, centre (11, 12), r 6.3 — same disc as the moon.
        moveTo(11f, 5.7f)
        arcTo(6.3f, 6.3f, 0f, true, true, 11f, 18.3f)
        arcTo(6.3f, 6.3f, 0f, true, true, 11f, 5.7f)
        close()
        // Cut-out disc, centre (16, 12), r 6.3 — carves the right side
        // out; the circles meet at (13.5, 6.2) and (13.5, 17.8), the
        // crescent's tips.
        moveTo(16f, 5.7f)
        arcTo(6.3f, 6.3f, 0f, true, true, 16f, 18.3f)
        arcTo(6.3f, 6.3f, 0f, true, true, 16f, 5.7f)
        close()
    }
    path(fill = SolidColor(WsSunHighlight)) {
        // One large four-point star, top-right.
        moveTo(19f, 2.8f)
        lineTo(19.6f, 4.9f)
        lineTo(21.7f, 5.5f)
        lineTo(19.6f, 6.1f)
        lineTo(19f, 8.2f)
        lineTo(18.4f, 6.1f)
        lineTo(16.3f, 5.5f)
        lineTo(18.4f, 4.9f)
        close()
    }
}.build()

/**
 * Partly cloudy, day: small rayed sun top-left + grey cloud
 * bottom-right. The sun is small but keeps its triangular rays, so the
 * glyph still reads as sun-behind-cloud, never as clear.
 */
val Ws4000PartlyDayIcon: ImageVector = ImageVector.Builder(
    name = "Ws4000PartlyDay",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(
        fill = SolidColor(WsSunYellow),
        stroke = SolidColor(WsOutline),
        strokeLineWidth = 1.0f,
        strokeLineJoin = StrokeJoin.Round
    ) {
        // Small sun rays, centre (7.5, 7.5): inner r 3.6, tip r 6.0.
        moveTo(11.1f, 6.5f)
        lineTo(13.5f, 7.5f)
        lineTo(11.1f, 8.5f)
        close()
        moveTo(10.76f, 4.24f)
        lineTo(11.74f, 3.26f)
        lineTo(9.34f, 5.66f)
        close()
        moveTo(6.5f, 3.9f)
        lineTo(7.5f, 1.5f)
        lineTo(8.5f, 3.9f)
        close()
        moveTo(5.66f, 4.24f)
        lineTo(3.26f, 3.26f)
        lineTo(4.24f, 5.66f)
        close()
        moveTo(3.9f, 8.5f)
        lineTo(1.5f, 7.5f)
        lineTo(3.9f, 6.5f)
        close()
        moveTo(4.24f, 9.34f)
        lineTo(3.26f, 11.74f)
        lineTo(5.66f, 10.76f)
        close()
        moveTo(8.5f, 11.1f)
        lineTo(7.5f, 13.5f)
        lineTo(6.5f, 11.1f)
        close()
        moveTo(9.34f, 10.76f)
        lineTo(11.74f, 11.74f)
        lineTo(10.76f, 9.34f)
        close()
    }
    path(
        fill = SolidColor(WsSunYellow),
        stroke = SolidColor(WsOutline),
        strokeLineWidth = 1.1f
    ) {
        // Small sun disc, centre (7.5, 7.5), r 3.0.
        moveTo(7.5f, 4.5f)
        arcTo(3f, 3f, 0f, true, true, 7.5f, 10.5f)
        arcTo(3f, 3f, 0f, true, true, 7.5f, 4.5f)
        close()
    }
    path(
        fill = SolidColor(WsCloudGrey),
        stroke = SolidColor(WsOutline),
        strokeLineWidth = 1.1f
    ) {
        // Cloud, bottom-right: three discs + base (the widget's
        // ic_widget_partly geometry, so app and widget agree).
        moveTo(12f, 13.3f)
        arcTo(3.2f, 3.2f, 0f, true, true, 12f, 19.7f)
        arcTo(3.2f, 3.2f, 0f, true, true, 12f, 13.3f)
        close()
        moveTo(16.5f, 10.2f)
        arcTo(3.8f, 3.8f, 0f, true, true, 16.5f, 17.8f)
        arcTo(3.8f, 3.8f, 0f, true, true, 16.5f, 10.2f)
        close()
        moveTo(19.5f, 14.6f)
        arcTo(2.4f, 2.4f, 0f, true, true, 19.5f, 19.4f)
        arcTo(2.4f, 2.4f, 0f, true, true, 19.5f, 14.6f)
        close()
        moveTo(9f, 16f)
        lineTo(21f, 16f)
        lineTo(21f, 19.8f)
        lineTo(9f, 19.8f)
        close()
    }
}.build()

/**
 * Partly cloudy, night: crescent moon top-left + grey cloud
 * bottom-right, with one small star. The crescent is EvenOdd (two
 * discs), the cloud NonZero — separate paths, as before.
 */
val Ws4000PartlyNightIcon: ImageVector = ImageVector.Builder(
    name = "Ws4000PartlyNight",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(fill = SolidColor(WsMoonCream), pathFillType = PathFillType.EvenOdd) {
        // Crescent moon: outer disc (7.5, 7.5) r 4.2, cut by inner disc
        // (9.6, 6.4) r 3.6.
        moveTo(7.5f, 3.3f)
        arcTo(4.2f, 4.2f, 0f, true, true, 7.5f, 11.7f)
        arcTo(4.2f, 4.2f, 0f, true, true, 7.5f, 3.3f)
        close()
        moveTo(9.6f, 2.8f)
        arcTo(3.6f, 3.6f, 0f, true, true, 9.6f, 10f)
        arcTo(3.6f, 3.6f, 0f, true, true, 9.6f, 2.8f)
        close()
    }
    path(fill = SolidColor(WsSunHighlight)) {
        // One small star above the cloud.
        moveTo(13.5f, 3.1f)
        lineTo(13.87f, 4.13f)
        lineTo(14.9f, 4.5f)
        lineTo(13.87f, 4.87f)
        lineTo(13.5f, 5.9f)
        lineTo(13.13f, 4.87f)
        lineTo(12.1f, 4.5f)
        lineTo(13.13f, 4.13f)
        close()
    }
    path(
        fill = SolidColor(WsCloudGrey),
        stroke = SolidColor(WsOutline),
        strokeLineWidth = 1.1f
    ) {
        // Cloud, bottom-right (same geometry as the day variant).
        moveTo(12f, 13.3f)
        arcTo(3.2f, 3.2f, 0f, true, true, 12f, 19.7f)
        arcTo(3.2f, 3.2f, 0f, true, true, 12f, 13.3f)
        close()
        moveTo(16.5f, 10.2f)
        arcTo(3.8f, 3.8f, 0f, true, true, 16.5f, 17.8f)
        arcTo(3.8f, 3.8f, 0f, true, true, 16.5f, 10.2f)
        close()
        moveTo(19.5f, 14.6f)
        arcTo(2.4f, 2.4f, 0f, true, true, 19.5f, 19.4f)
        arcTo(2.4f, 2.4f, 0f, true, true, 19.5f, 14.6f)
        close()
        moveTo(9f, 16f)
        lineTo(21f, 16f)
        lineTo(21f, 19.8f)
        lineTo(9f, 19.8f)
        close()
    }
}.build()

/**
 * Cloudy: one big grey cloud, three discs + base, with a darker shade
 * band along the bottom — the emulator's shaded cloud. The internal
 * arc strokes read as the WS4000 line shading.
 */
val Ws4000CloudIcon: ImageVector = ImageVector.Builder(
    name = "Ws4000Cloud",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(
        fill = SolidColor(WsCloudGrey),
        stroke = SolidColor(WsOutline),
        strokeLineWidth = 1.2f
    ) {
        moveTo(9.5f, 11.7f)
        arcTo(3.8f, 3.8f, 0f, true, true, 9.5f, 19.3f)
        arcTo(3.8f, 3.8f, 0f, true, true, 9.5f, 11.7f)
        close()
        moveTo(14.5f, 8f)
        arcTo(4.5f, 4.5f, 0f, true, true, 14.5f, 17f)
        arcTo(4.5f, 4.5f, 0f, true, true, 14.5f, 8f)
        close()
        moveTo(18.5f, 13f)
        arcTo(3f, 3f, 0f, true, true, 18.5f, 19f)
        arcTo(3f, 3f, 0f, true, true, 18.5f, 13f)
        close()
        moveTo(6f, 15.5f)
        lineTo(21f, 15.5f)
        lineTo(21f, 19.5f)
        lineTo(6f, 19.5f)
        close()
    }
    path(fill = SolidColor(WsCloudShade)) {
        // Darker shade band along the cloud's bottom.
        moveTo(8f, 17.6f)
        quadTo(13.5f, 19.2f, 19.5f, 17.6f)
        lineTo(19.5f, 19.5f)
        lineTo(8f, 19.5f)
        close()
    }
}.build()

/**
 * Fog / haze: grey cloud shifted up + three horizontal ground lines
 * beneath — cloud + lines, never a plain overcast cloud.
 */
val Ws4000FogIcon: ImageVector = ImageVector.Builder(
    name = "Ws4000Fog",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(
        fill = SolidColor(WsCloudGrey),
        stroke = SolidColor(WsOutline),
        strokeLineWidth = 1.1f
    ) {
        // Cloud, shifted up 3.5 from the plain cloud.
        moveTo(8f, 6.5f)
        arcTo(3.5f, 3.5f, 0f, true, true, 8f, 13.5f)
        arcTo(3.5f, 3.5f, 0f, true, true, 8f, 6.5f)
        close()
        moveTo(13.5f, 3.5f)
        arcTo(4.5f, 4.5f, 0f, true, true, 13.5f, 12.5f)
        arcTo(4.5f, 4.5f, 0f, true, true, 13.5f, 3.5f)
        close()
        moveTo(17.5f, 8f)
        arcTo(3f, 3f, 0f, true, true, 17.5f, 14f)
        arcTo(3f, 3f, 0f, true, true, 17.5f, 8f)
        close()
        moveTo(5f, 10.5f)
        lineTo(19f, 10.5f)
        lineTo(19f, 15f)
        lineTo(5f, 15f)
        close()
    }
    path(
        stroke = SolidColor(WsFogLine),
        strokeLineWidth = 1.6f,
        strokeLineCap = StrokeCap.Round
    ) {
        // Three ground lines, shortening toward the bottom.
        moveTo(5f, 17.5f)
        lineTo(19f, 17.5f)
        moveTo(7f, 20f)
        lineTo(17f, 20f)
        moveTo(9f, 22.5f)
        lineTo(15f, 22.5f)
    }
}.build()

/**
 * Drizzle / rain / heavy rain: grey shaded cloud + three blue rain
 * streaks slanting down-left. One glyph for all three — the plan
 * groups them under the same artwork.
 */
val Ws4000RainIcon: ImageVector = ImageVector.Builder(
    name = "Ws4000Rain",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(
        fill = SolidColor(WsCloudGrey),
        stroke = SolidColor(WsOutline),
        strokeLineWidth = 1.1f
    ) {
        // Cloud, shifted up so the streaks fit below.
        moveTo(9f, 10.9f)
        arcTo(3.6f, 3.6f, 0f, true, true, 9f, 18.1f)
        arcTo(3.6f, 3.6f, 0f, true, true, 9f, 10.9f)
        close()
        moveTo(14f, 7.7f)
        arcTo(4.3f, 4.3f, 0f, true, true, 14f, 16.3f)
        arcTo(4.3f, 4.3f, 0f, true, true, 14f, 7.7f)
        close()
        moveTo(18.5f, 12.1f)
        arcTo(2.9f, 2.9f, 0f, true, true, 18.5f, 17.9f)
        arcTo(2.9f, 2.9f, 0f, true, true, 18.5f, 12.1f)
        close()
        moveTo(5.8f, 14.5f)
        lineTo(21f, 14.5f)
        lineTo(21f, 18.3f)
        lineTo(5.8f, 18.3f)
        close()
    }
    path(fill = SolidColor(WsCloudShade)) {
        // Darker shade band along the cloud's bottom.
        moveTo(7.5f, 16.4f)
        quadTo(13.5f, 18f, 19.5f, 16.4f)
        lineTo(19.5f, 18.3f)
        lineTo(7.5f, 18.3f)
        close()
    }
    path(
        stroke = SolidColor(WsRainBlue),
        strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round
    ) {
        // Three blue rain streaks, slanting down-left.
        moveTo(8.5f, 19.8f)
        lineTo(7f, 22.8f)
        moveTo(12.8f, 19.8f)
        lineTo(11.3f, 22.8f)
        moveTo(17f, 19.8f)
        lineTo(15.5f, 22.8f)
    }
}.build()

/**
 * Thunderstorm: grey cloud + a yellow lightning bolt with a black
 * outline, flanked by two short blue rain streaks. The bolt flashes
 * on the shimmer's bright state (alpha pulse); the streaks fall with
 * it (rain offset).
 */
val Ws4000ThunderstormIcon: ImageVector = ImageVector.Builder(
    name = "Ws4000Thunderstorm",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(
        fill = SolidColor(WsCloudGrey),
        stroke = SolidColor(WsOutline),
        strokeLineWidth = 1.1f
    ) {
        // Cloud, smaller and higher so the bolt fits below.
        moveTo(9.5f, 9.5f)
        arcTo(3.5f, 3.5f, 0f, true, true, 9.5f, 16.5f)
        arcTo(3.5f, 3.5f, 0f, true, true, 9.5f, 9.5f)
        close()
        moveTo(14f, 6.3f)
        arcTo(4.2f, 4.2f, 0f, true, true, 14f, 14.7f)
        arcTo(4.2f, 4.2f, 0f, true, true, 14f, 6.3f)
        close()
        moveTo(18f, 10.7f)
        arcTo(2.8f, 2.8f, 0f, true, true, 18f, 16.3f)
        arcTo(2.8f, 2.8f, 0f, true, true, 18f, 10.7f)
        close()
        moveTo(6.5f, 13f)
        lineTo(20.5f, 13f)
        lineTo(20.5f, 17f)
        lineTo(6.5f, 17f)
        close()
    }
    path(
        stroke = SolidColor(WsRainBlue),
        strokeLineWidth = 1.6f,
        strokeLineCap = StrokeCap.Round
    ) {
        // Two short rain streaks flanking the bolt.
        moveTo(7.5f, 18.5f)
        lineTo(6.5f, 21.5f)
        moveTo(19.5f, 18.5f)
        lineTo(18.5f, 21.5f)
    }
    path(
        fill = SolidColor(WsBoltYellow),
        stroke = SolidColor(WsOutline),
        strokeLineWidth = 1.0f,
        strokeLineJoin = StrokeJoin.Round
    ) {
        // Lightning bolt, emerging from under the cloud.
        moveTo(14.8f, 15.5f)
        lineTo(11.2f, 20f)
        lineTo(13.4f, 20f)
        lineTo(12f, 23f)
        lineTo(16.8f, 17.8f)
        lineTo(14.6f, 17.8f)
        close()
    }
}.build()

/**
 * Snow / sleet / freezing rain: grey shaded cloud + three six-spoke
 * snowflakes below. A snowflake, never a raindrop.
 */
val Ws4000SnowIcon: ImageVector = ImageVector.Builder(
    name = "Ws4000Snow",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(
        fill = SolidColor(WsCloudGrey),
        stroke = SolidColor(WsOutline),
        strokeLineWidth = 1.1f
    ) {
        // Cloud (same geometry as the rain cloud).
        moveTo(9f, 10.9f)
        arcTo(3.6f, 3.6f, 0f, true, true, 9f, 18.1f)
        arcTo(3.6f, 3.6f, 0f, true, true, 9f, 10.9f)
        close()
        moveTo(14f, 7.7f)
        arcTo(4.3f, 4.3f, 0f, true, true, 14f, 16.3f)
        arcTo(4.3f, 4.3f, 0f, true, true, 14f, 7.7f)
        close()
        moveTo(18.5f, 12.1f)
        arcTo(2.9f, 2.9f, 0f, true, true, 18.5f, 17.9f)
        arcTo(2.9f, 2.9f, 0f, true, true, 18.5f, 12.1f)
        close()
        moveTo(5.8f, 14.5f)
        lineTo(21f, 14.5f)
        lineTo(21f, 18.3f)
        lineTo(5.8f, 18.3f)
        close()
    }
    path(fill = SolidColor(WsCloudShade)) {
        // Darker shade band along the cloud's bottom.
        moveTo(7.5f, 16.4f)
        quadTo(13.5f, 18f, 19.5f, 16.4f)
        lineTo(19.5f, 18.3f)
        lineTo(7.5f, 18.3f)
        close()
    }
    path(
        stroke = SolidColor(WsSnowBlue),
        strokeLineWidth = 1.3f,
        strokeLineCap = StrokeCap.Round
    ) {
        // Three six-spoke snowflakes (three crossed lines each).
        moveTo(6.4f, 20.8f)
        lineTo(9.6f, 20.8f)
        moveTo(7.2f, 19.41f)
        lineTo(8.8f, 22.19f)
        moveTo(7.2f, 22.19f)
        lineTo(8.8f, 19.41f)
        moveTo(10.9f, 21.3f)
        lineTo(14.1f, 21.3f)
        moveTo(11.7f, 19.91f)
        lineTo(13.3f, 22.69f)
        moveTo(11.7f, 22.69f)
        lineTo(13.3f, 19.91f)
        moveTo(15.4f, 20.8f)
        lineTo(18.6f, 20.8f)
        moveTo(16.2f, 19.41f)
        lineTo(17.8f, 22.19f)
        moveTo(16.2f, 22.19f)
        lineTo(17.8f, 19.41f)
    }
}.build()

/**
 * Windy: three hand-drawn swoosh lines with curled ends — the
 * style-matched wind glyph (Material's Air is a set of straight
 * arrows; this one is drawn in the WS4000 line language).
 */
val Ws4000WindIcon: ImageVector = ImageVector.Builder(
    name = "Ws4000Wind",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(
        stroke = SolidColor(WsWindLine),
        strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round
    ) {
        // Top line with a hook curling down at the right end.
        moveTo(3f, 8f)
        lineTo(15f, 8f)
        quadTo(20f, 8f, 20f, 11f)
        quadTo(20f, 14f, 17f, 14f)
        // Middle line, straight.
        moveTo(4f, 15.5f)
        lineTo(19f, 15.5f)
        // Bottom line with a hook curling down at the right end.
        moveTo(3f, 20f)
        lineTo(13f, 20f)
        quadTo(17f, 20f, 17f, 22.5f)
    }
}.build()

/**
 * The animated WS4000 condition icon: [getWeatherIcon]'s vector drawn
 * with the slow smooth shimmer ([Ws4000Shimmer]) as a draw-time
 * transform — a 2400 ms alpha breath for every glyph, plus a small
 * vertical glide for rain-family glyphs so the streaks read as
 * falling. The brightness eases over 600 ms at each transition
 * instead of snapping (0.5.0's instant jump read as flashing on
 * device).
 *
 * Icon-local by construction: the vector is memoised on
 * (condition, isDaytime), and the only state that changes lives in
 * this composable ([elapsedMs]). Its coroutine sleeps through the
 * steady plateaus and wakes in 50 ms steps only while a fade is
 * running (via [Ws4000Shimmer.millisUntilNextWake]), never every
 * frame — so a state change recomposes this icon alone and never the
 * screen around it. That is the PR #9 lesson: a screen-level ticker
 * once recomposed ~300 nodes; this one cannot.
 *
 * Colours are baked into the vectors, so the icon is drawn with
 * `tint = Color.Unspecified` — a tint would flatten the yellow sun,
 * grey cloud and blue rain into a single colour.
 */
@Composable
fun Ws4000WeatherIcon(
    condition: WeatherCondition,
    isDaytime: Boolean = true,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val icon = remember(condition, isDaytime) { getWeatherIcon(condition, isDaytime) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val startMs = SystemClock.uptimeMillis()
        while (true) {
            elapsedMs = SystemClock.uptimeMillis() - startMs
            delay(Ws4000Shimmer.millisUntilNextWake(elapsedMs).coerceAtLeast(1L))
        }
    }
    val density = LocalDensity.current
    val rainOffsetPx = if (Ws4000Shimmer.isRainFamily(condition)) {
        with(density) { Ws4000Shimmer.rainOffsetDpAt(elapsedMs).dp.toPx() }
    } else {
        0f
    }
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = Color.Unspecified,
        modifier = modifier.graphicsLayer {
            alpha = Ws4000Shimmer.alphaAt(elapsedMs)
            translationY = rainOffsetPx
        }
    )
}
