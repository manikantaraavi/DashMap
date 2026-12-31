package com.dashmap.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// DashMap's palette: asphalt and road paper, with one signal orange for the thing to tap.
val Asphalt = Color(0xFF10151C)
val Kerb = Color(0xFF1B232D)
val Signal = Color(0xFFFF7A1A)
val Paper = Color(0xFFF4F1EA)
private val Card = Color(0xFFFFFFFF)
private val MistOnDark = Color(0xFFC6D0DB)
private val MistOnLight = Color(0xFF3F4A56)

val DashMapDark = darkColorScheme(
    primary = Signal, onPrimary = Asphalt,
    background = Asphalt, onBackground = Paper,
    surface = Asphalt, onSurface = Paper,
    surfaceVariant = Kerb, onSurfaceVariant = MistOnDark,
    surfaceContainerHighest = Kerb,
    outline = Color(0xFF6B7785), outlineVariant = Color(0xFF2C3743),
    tertiary = Color(0xFF5FC98A), error = Color(0xFFFF8A80), onError = Asphalt,
)

val DashMapLight = lightColorScheme(
    primary = Signal, onPrimary = Asphalt,
    background = Paper, onBackground = Asphalt,
    surface = Paper, onSurface = Asphalt,
    surfaceVariant = Card, onSurfaceVariant = MistOnLight,
    surfaceContainerHighest = Card,
    outline = Color(0xFF7A8591), outlineVariant = Color(0xFFD9D5CB),
    tertiary = Color(0xFF1F7A45), error = Color(0xFFB3261E), onError = Paper,
)
