package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Two-font retro type (Build 5, v0.5.6). Fjalla One (Regular) carries
 * numerals and temperatures; Barlow Condensed (Bold) carries names,
 * headers, and body/sentence text. Both are SIL Open Font License 1.1
 * (see licenses/ in the repo root, credited in Settings > Data
 * Sources & Attribution). Mapping rule: a style whose content is a
 * number or temperature uses Fjalla One; a style whose content is
 * words — including mixed label-plus-value strings such as
 * "FEELS LIKE 25°" and ticker facts — uses Barlow Condensed, so a
 * mixed string never changes face mid-line. Pure-temperature runs
 * inside word-styled surfaces (hourly strip, regional map) override
 * to Fjalla One explicitly at the call site. All retro text stays
 * all-caps: both faces have lowercase, so call sites uppercase
 * explicitly (see retroCaps) instead of relying on caps-only glyphs.
 */
val FjallaOne = FontFamily(
    Font(R.font.fjalla_one_regular, FontWeight.Normal),
    Font(R.font.fjalla_one_regular, FontWeight.Medium),
    Font(R.font.fjalla_one_regular, FontWeight.SemiBold),
    Font(R.font.fjalla_one_regular, FontWeight.Bold)
)

val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_bold, FontWeight.Normal),
    Font(R.font.barlow_condensed_bold, FontWeight.Medium),
    Font(R.font.barlow_condensed_bold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold)
)

// Set of Material typography styles (Phase 2.2 type tokens). L-8:
// every style the app actually uses is defined here at its Material 3
// default size, so the retro faces apply app-wide instead of falling
// back to default sans for most text. Glyph coverage was verified
// from both TTF cmaps: digits, degree, %, /, :, -, +, middot,
// parentheses, accented Latin, micro sign and superscript three are
// all present in both faces; only subscript digits are missing from
// Barlow Condensed (see retroGlyphSafe).
// The hero temperature is a display token with tabular
// numbers ("tnum"), so the temperature cannot jitter as its digits change.
val Typography =
  Typography(
    // Hero temperature (Home): large display style, tabular figures.
    displayLarge =
      TextStyle(
        fontFamily = FjallaOne,
        fontWeight = FontWeight.Bold,
        fontSize = 72.sp,
        lineHeight = 76.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
      ),
    // Big AQI number (Air Quality screen): the numeral face at the
    // Material 3 default size — the size is unchanged, only the face.
    displayMedium =
      TextStyle(
        fontFamily = FjallaOne,
        fontWeight = FontWeight.Normal,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp,
      ),
    // Detail-card main values (Home): numeral face, M3 default size.
    headlineSmall =
      TextStyle(
        fontFamily = FjallaOne,
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp,
      ),
    // Place name in the floating top bar (words: Barlow).
    titleLarge =
      TextStyle(
        fontFamily = BarlowCondensed,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp,
      ),
    // Condition line under the hero temperature (words: Barlow).
    titleMedium =
      TextStyle(
        fontFamily = BarlowCondensed,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
      ),
    // Settings headings: label/body face, M3 default size.
    titleSmall =
      TextStyle(
        fontFamily = BarlowCondensed,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
      ),
    bodyLarge =
      TextStyle(
        fontFamily = BarlowCondensed,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp,
      ),
    // Daily rows, hero "FEELS LIKE" line, guidance text: M3 default size.
    bodyMedium =
      TextStyle(
        fontFamily = BarlowCondensed,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp,
      ),
    // Settings body, allergy-index notes: M3 default size.
    bodySmall =
      TextStyle(
        fontFamily = BarlowCondensed,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
      ),
    // Section headings, category pills: M3 default size.
    labelMedium =
      TextStyle(
        fontFamily = BarlowCondensed,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
      ),
    // Freshness pill / caption text.
    labelSmall =
      TextStyle(
        fontFamily = BarlowCondensed,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
      ),
  )
