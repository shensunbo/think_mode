package com.example.thinkingmode.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Pine = Color(0xFF104F42)
val Forest: Color @Composable get() = MaterialTheme.colorScheme.primary
val WarmPaper: Color @Composable get() = MaterialTheme.colorScheme.background

private val light = lightColorScheme(
    primary = Pine, onPrimary = Color.White, primaryContainer = Color(0xFFE0F0E7),
    onPrimaryContainer = Pine, secondary = Color(0xFF935321),
    secondaryContainer = Color(0xFFE0F0E7), onSecondaryContainer = Pine,
    background = Color(0xFFF6F7F3), surface = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF0F3EE), surfaceContainerHighest = Color(0xFFEBEFEA),
    surfaceContainerHigh = Color(0xFFFAFBF8), surfaceVariant = Color(0xFFEBEFEA),
    onSurface = Color(0xFF1A302B), onBackground = Color(0xFF1A302B),
    onSurfaceVariant = Color(0xFF596B65), outline = Color(0xFF73827B), outlineVariant = Color(0xFFE1E7E0)
)
private val dark = darkColorScheme(
    primary = Color(0xFFA1DDC4), onPrimary = Pine, primaryContainer = Color(0xFF194B3F),
    onPrimaryContainer = Color(0xFFCCF8E2), secondary = Color(0xFFFAC48D),
    secondaryContainer = Color(0xFF234C41), onSecondaryContainer = Color(0xFFD8F7E9),
    background = Color(0xFF101916), surface = Color(0xFF1B2824),
    surfaceContainer = Color(0xFF25342F), surfaceContainerHigh = Color(0xFF24332D),
    surfaceContainerHighest = Color(0xFF31433C), surfaceVariant = Color(0xFF31433C),
    onSurface = Color(0xFFECF4EE), onBackground = Color(0xFFECF4EE),
    onSurfaceVariant = Color(0xFFB4C6BD), outline = Color(0xFF93AAA0), outlineVariant = Color(0xFF32463D)
)

private val journalType = Typography(
    headlineLarge = TextStyle(fontSize = 29.sp, lineHeight = 39.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = 25.sp, lineHeight = 35.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 27.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun ThinkingTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light, typography = journalType, content = content)
}
