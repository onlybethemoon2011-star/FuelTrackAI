package com.fueltrack.ai.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Bg = Color(0xFF070B09)
val Surface1 = Color(0xFF111713)
val Surface2 = Color(0xFF1B241E)
val Outline = Color(0xFF2A352D)
val Green = Color(0xFF3BE48F)
val OnGreen = Color(0xFF04210F)
val TextHi = Color(0xFFEAF2EC)
val TextDim = Color(0xFF8C9C91)
val Amber = Color(0xFFFFC24D)
val Coral = Color(0xFFFF7A6B)
val Blue = Color(0xFF5CC8FF)

val ProteinColor = Green
val CarbColor = Amber
val FatColor = Blue

private val Scheme = darkColorScheme(
    primary = Green, onPrimary = OnGreen,
    secondary = Green, onSecondary = OnGreen,
    background = Bg, onBackground = TextHi,
    surface = Surface1, onSurface = TextHi,
    surfaceVariant = Surface2, onSurfaceVariant = TextDim,
    outline = Outline, outlineVariant = Outline,
    error = Coral
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp),
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
)

@Composable
fun FuelTrackTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = AppTypography, content = content)
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Green, unfocusedBorderColor = Outline,
    focusedLabelColor = Green, unfocusedLabelColor = TextDim,
    cursorColor = Green,
    focusedTextColor = TextHi, unfocusedTextColor = TextHi,
    focusedContainerColor = Surface2, unfocusedContainerColor = Surface2,
    focusedSuffixColor = TextDim, unfocusedSuffixColor = TextDim
)
