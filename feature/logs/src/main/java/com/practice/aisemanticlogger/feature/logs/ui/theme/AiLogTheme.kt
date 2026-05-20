package com.practice.aisemanticlogger.feature.logs.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.practice.aisemanticlogger.core.domain.model.Severity

object AiLogTheme {
    // Background palette
    val BgBase = Color(0xFF0D0D0D)   // terminal black
    val BgSurface = Color(0xFF151515)   // card / sheet background
    val BgElevated = Color(0xFF1E1E1E)   // chips, search bar

    // Severity colors
    val ColorDebug = Color(0xFF6B7280)   // muted gray
    val ColorInfo = Color(0xFF34D399)   // emerald green
    val ColorWarn = Color(0xFFFBBF24)   // amber
    val ColorError = Color(0xFFF87171)   // soft red
    val ColorFatal = Color(0xFFFF2D55)   // vivid pink-red

    // Text
    val TextPrimary = Color(0xFFE5E7EB)
    val TextSecondary = Color(0xFF6B7280)
    val TextMono = Color(0xFFD1D5DB)

    // AI badge
    val AiBadge = Color(0xFF6366F1)   // indigo

    val MonoFont = FontFamily.Monospace
}

fun Severity.color(): Color = when (this) {
    Severity.DEBUG -> AiLogTheme.ColorDebug
    Severity.INFO -> AiLogTheme.ColorInfo
    Severity.WARN -> AiLogTheme.ColorWarn
    Severity.ERROR -> AiLogTheme.ColorError
    Severity.FATAL -> AiLogTheme.ColorFatal
}

@Composable
fun AiSemanticLoggerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = AiLogTheme.AiBadge,
            background = AiLogTheme.BgBase,
            surface = AiLogTheme.BgSurface,
            onBackground = AiLogTheme.TextPrimary,
            onSurface = AiLogTheme.TextPrimary
        ),
        content = content
    )
}
