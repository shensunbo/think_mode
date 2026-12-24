package com.example.thinkingmode.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Forest = Color(0xFF245A48)
val WarmPaper = Color(0xFFFAF8F2)
val SoftOrange = Color(0xFFF2D5B5)
@Composable fun ThinkingTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Forest, onPrimary = Color.White, primaryContainer = Color(0xFFE1ECE4), onPrimaryContainer = Color(0xFF153B2E), secondary = Color(0xFF8B5B32), secondaryContainer = SoftOrange, background = WarmPaper, surface = Color(0xFFFFFEFA), surfaceVariant = Color(0xFFF0EEE5), onBackground = Color(0xFF24382F), onSurface = Color(0xFF24382F), outline = Color(0xFFACB4A8)), typography = Typography(
        headlineLarge = TextStyle(fontSize=32.sp, lineHeight=42.sp, fontWeight=FontWeight.Bold),
        headlineMedium = TextStyle(fontSize=27.sp, lineHeight=36.sp, fontWeight=FontWeight.Bold),
        titleLarge = TextStyle(fontSize=21.sp, lineHeight=30.sp, fontWeight=FontWeight.Bold),
        titleMedium = TextStyle(fontSize=17.sp, lineHeight=26.sp, fontWeight=FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize=16.sp, lineHeight=27.sp),
        bodyMedium = TextStyle(fontSize=14.sp, lineHeight=23.sp),
        labelLarge = TextStyle(fontSize=14.sp, lineHeight=22.sp, fontWeight=FontWeight.SemiBold),
    ), content = content)
}
