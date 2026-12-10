package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/*
 * Premium type: Outfit (display/headings) + Plus Jakarta Sans (UI/body), from Google Fonts via
 * Fontsource (SIL Open Font License; licenses in assets/licenses). One static file per weight:
 * Compose caches fonts per resource, so a single variable file would render every weight the same.
 */

val OutfitFontFamily = FontFamily(
    Font(R.font.outfit_400, FontWeight.Normal),
    Font(R.font.outfit_500, FontWeight.Medium),
    Font(R.font.outfit_600, FontWeight.SemiBold),
    Font(R.font.outfit_700, FontWeight.Bold)
)

val PlusJakartaSansFontFamily = FontFamily(
    Font(R.font.jakarta_400, FontWeight.Normal),
    Font(R.font.jakarta_500, FontWeight.Medium),
    Font(R.font.jakarta_600, FontWeight.SemiBold),
    Font(R.font.jakarta_700, FontWeight.Bold)
)

/** Numbers (timer, points, times) use Outfit with tabular figures so ticking digits don't jiggle. */
val NumeralFontFamily = OutfitFontFamily

/** Every style uses tabular figures: digits line up in lists and counters never shift width. */
private const val TNUM = "tnum"

val DayFlowTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = OutfitFontFamily, fontWeight = FontWeight(600),
        fontSize = 56.sp, lineHeight = 60.sp, letterSpacing = (-1.5).sp, fontFeatureSettings = TNUM
    ),
    displayMedium = TextStyle(
        fontFamily = OutfitFontFamily, fontWeight = FontWeight(600),
        fontSize = 44.sp, lineHeight = 50.sp, letterSpacing = (-1.1).sp, fontFeatureSettings = TNUM
    ),
    displaySmall = TextStyle(
        fontFamily = OutfitFontFamily, fontWeight = FontWeight(600),
        fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.8).sp, fontFeatureSettings = TNUM
    ),
    headlineLarge = TextStyle(
        fontFamily = OutfitFontFamily, fontWeight = FontWeight(600),
        fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.6).sp, fontFeatureSettings = TNUM
    ),
    headlineMedium = TextStyle(
        fontFamily = OutfitFontFamily, fontWeight = FontWeight(600),
        fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.5).sp, fontFeatureSettings = TNUM
    ),
    headlineSmall = TextStyle(
        fontFamily = OutfitFontFamily, fontWeight = FontWeight(600),
        fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.3).sp, fontFeatureSettings = TNUM
    ),
    titleLarge = TextStyle(
        fontFamily = OutfitFontFamily, fontWeight = FontWeight(600),
        fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.2).sp, fontFeatureSettings = TNUM
    ),
    titleMedium = TextStyle(
        fontFamily = OutfitFontFamily, fontWeight = FontWeight(600),
        fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.sp, fontFeatureSettings = TNUM
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily, fontWeight = FontWeight(600),
        fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = TNUM
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily, fontWeight = FontWeight(400),
        fontSize = 16.sp, lineHeight = 24.sp, fontFeatureSettings = TNUM
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily, fontWeight = FontWeight(400),
        fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = TNUM
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily, fontWeight = FontWeight(500),
        fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = TNUM
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily, fontWeight = FontWeight(600),
        fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp, fontFeatureSettings = TNUM
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily, fontWeight = FontWeight(600),
        fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp, fontFeatureSettings = TNUM
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily, fontWeight = FontWeight(600),
        fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.3.sp, fontFeatureSettings = TNUM
    )
)
