package com.modonmc.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.modonmc.app.R
import com.modonmc.app.data.SettingsStore

/**
 * Colours are the exact tokens from modon_mc_design_system.md.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF903F00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB45309),
    onPrimaryContainer = Color(0xFFFFF1EB),
    inversePrimary = Color(0xFFFFB68E),
    secondary = Color(0xFF4E45D5),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF6860EF),
    onSecondaryContainer = Color(0xFFFFFBFF),
    tertiary = Color(0xFF005998),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF0072C0),
    onTertiaryContainer = Color(0xFFEEF3FF),
    background = Color(0xFFFCF9F4),
    onBackground = Color(0xFF1C1C19),
    surface = Color(0xFFFCF9F4),
    onSurface = Color(0xFF1C1C19),
    surfaceVariant = Color(0xFFFADDCE),
    onSurfaceVariant = Color(0xFF564338),
    surfaceTint = Color(0xFF903F00),
    surfaceBright = Color(0xFFFCF9F4),
    surfaceDim = Color(0xFFDCDAD5),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F3EE),
    surfaceContainer = Color(0xFFF0EDE9),
    surfaceContainerHigh = Color(0xFFEBE8E3),
    surfaceContainerHighest = Color(0xFFE5E2DD),
    inverseSurface = Color(0xFF31302D),
    inverseOnSurface = Color(0xFFF3F0EB),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF897267),
    outlineVariant = Color(0xFFDDC1B3),
    scrim = Color(0xFF000000)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB68E),
    onPrimary = Color(0xFF532200),
    primaryContainer = Color(0xFFB45309),
    onPrimaryContainer = Color(0xFFFFF1EB),
    inversePrimary = Color(0xFF9B4500),
    secondary = Color(0xFFC3C0FF),
    onSecondary = Color(0xFF1F00A4),
    secondaryContainer = Color(0xFF3A2DC2),
    onSecondaryContainer = Color(0xFFB4B0FF),
    tertiary = Color(0xFF9FCAFF),
    onTertiary = Color(0xFF003259),
    tertiaryContainer = Color(0xFF0072C0),
    onTertiaryContainer = Color(0xFFEEF3FF),
    background = Color(0xFF131411),
    onBackground = Color(0xFFE5E2DD),
    surface = Color(0xFF131411),
    onSurface = Color(0xFFE5E2DD),
    surfaceVariant = Color(0xFF564338),
    onSurfaceVariant = Color(0xFFDDC1B3),
    surfaceTint = Color(0xFFFFB68E),
    surfaceBright = Color(0xFF3A3936),
    surfaceDim = Color(0xFF131411),
    surfaceContainerLowest = Color(0xFF0E0E0C),
    surfaceContainerLow = Color(0xFF1C1C19),
    surfaceContainer = Color(0xFF20201D),
    surfaceContainerHigh = Color(0xFF2A2A27),
    surfaceContainerHighest = Color(0xFF353532),
    inverseSurface = Color(0xFFE5E2DD),
    inverseOnSurface = Color(0xFF31302D),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFFA48C7F),
    outlineVariant = Color(0xFF564338),
    scrim = Color(0xFF000000)
)

/** Semantic status tokens, used only for the handoff chips and callouts. */
object ModonSemantic {
    val SuccessContainer = Color(0xFFDCFCE7)
    val OnSuccessContainer = Color(0xFF14532D)
    val WarningContainer = Color(0xFFFEF3C7)
    val OnWarningContainer = Color(0xFF78350F)
}

val ModonFontFamily = FontFamily(
    Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic_semibold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold)
)

/** IBM Plex Mono is not bundled; the platform monospace keeps filenames LTR. */
val ModonMonoFamily = FontFamily.Monospace

private val ModonTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = ModonFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.25).sp
    ),
    displayMedium = TextStyle(
        fontFamily = ModonFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = ModonFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = ModonFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = ModonFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = ModonFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = ModonFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = ModonFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp
    ),
    bodySmall = TextStyle(
        fontFamily = ModonFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = ModonFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = ModonFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelSmall = TextStyle(
        fontFamily = ModonFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun ModonTheme(themeMode: String, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        SettingsStore.LIGHT -> false
        SettingsStore.DARK -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = ModonTypography,
        content = content
    )
}
