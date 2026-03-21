package io.github.rtarik.pcm.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font
import pcm.composeapp.generated.resources.Res
import pcm.composeapp.generated.resources.lora

// ─── Colors ────────────────────────────────────────────────────────────────

// Warm canvas/parchment palette — evokes a painter's studio.
// Surface is ~70-75% luminance warm beige: neutral enough for accurate colour
// perception, warm enough to feel artistic and inviting.

private val CanvasColors = lightColorScheme(
    // Primary: terracotta / burnt sienna — warm, distinctive, artistic.
    primary = Color(0xFFB5654A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEDC4B4),
    onPrimaryContainer = Color(0xFF3E1A0C),

    // Secondary: deep olive umber — grounding, earthy.
    secondary = Color(0xFF6B5D4F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9CDBF),
    onSecondaryContainer = Color(0xFF2A2118),

    // Tertiary: muted sage green — organic accent.
    tertiary = Color(0xFF6D7C5E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCDDCBD),
    onTertiaryContainer = Color(0xFF1E2A15),

    // Error.
    error = Color(0xFFC23A22),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF5D0CA),
    onErrorContainer = Color(0xFF410002),

    // Surfaces — warm canvas / parchment tones.
    background = Color(0xFFEDE4D8),
    onBackground = Color(0xFF33302B),
    surface = Color(0xFFEDE4D8),
    onSurface = Color(0xFF33302B),
    surfaceVariant = Color(0xFFE0D5C7),
    onSurfaceVariant = Color(0xFF524C44),
    surfaceTint = Color(0xFFB5654A),
    surfaceContainerLowest = Color(0xFFF7F1E9),
    surfaceContainerLow = Color(0xFFF2EBE0),
    surfaceContainer = Color(0xFFECE5DA),
    surfaceContainerHigh = Color(0xFFE6DFD4),
    surfaceContainerHighest = Color(0xFFE0D9CE),

    // Outlines.
    outline = Color(0xFF9E9588),
    outlineVariant = Color(0xFFCFC6B8),

    // Inverse (snackbars etc.).
    inverseSurface = Color(0xFF33302B),
    inverseOnSurface = Color(0xFFF5EEE5),
    inversePrimary = Color(0xFFE8A990),
)

// ─── Typography ────────────────────────────────────────────────────────────

@Composable
private fun loraFontFamily(): FontFamily = FontFamily(
    Font(Res.font.lora, weight = FontWeight.Normal),
    Font(Res.font.lora, weight = FontWeight.Medium),
    Font(Res.font.lora, weight = FontWeight.SemiBold),
    Font(Res.font.lora, weight = FontWeight.Bold),
)

@Composable
private fun appTypography(): Typography {
    val family = loraFontFamily()
    return Typography(
        displayLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 57.sp, lineHeight = 64.sp, letterSpacing = (-0.25).sp),
        displayMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 45.sp, lineHeight = 52.sp),
        displaySmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 36.sp, lineHeight = 44.sp),
        headlineLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 32.sp, lineHeight = 40.sp),
        headlineMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 28.sp, lineHeight = 36.sp),
        headlineSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
        titleLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
        titleMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.15.sp),
        titleSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
        bodyLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp),
        bodyMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.25.sp),
        bodySmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
        labelLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
        labelMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp),
        labelSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp),
    )
}

// ─── Shapes ────────────────────────────────────────────────────────────────

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

// ─── Theme ─────────────────────────────────────────────────────────────────

@Composable
fun PcmTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = CanvasColors,
        typography = appTypography(),
        shapes = AppShapes,
        content = content,
    )
}
