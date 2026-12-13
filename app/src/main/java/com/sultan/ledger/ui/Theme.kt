package com.sultan.ledger.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Emerald = Color(0xFF0F766E)
val DebtRed = Color(0xFFDC2626)
val PaidGreen = Color(0xFF16A34A)
val PageBg = Color(0xFFF7F5F0)
val Ink = Color(0xFF1F2937)
val Dim = Color(0xFF6B7280)

private val scheme = lightColorScheme(
    primary = Emerald,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCE7E4),
    onPrimaryContainer = Color(0xFF0B3B37),
    background = PageBg,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    error = DebtRed
)

@Composable
fun LedgerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
