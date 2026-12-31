package com.dashmap.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/** Dark or light as the phone is set: light reads better in the sun. */
@Composable
fun DashMapTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) DashMapDark else DashMapLight, typography = DashMapTypography, content = content)
