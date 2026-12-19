package raiyan.student.bopandbloom.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import raiyan.student.bopandbloom.model.AgeMode

private val HighContrastColorScheme = darkColorScheme(
    primary = Color(0xFFFFEA00),       // Stark Gold
    onPrimary = Color.Black,
    secondary = Color(0xFF00E5FF),     // Electric Cyan
    onSecondary = Color.Black,
    tertiary = Color(0xFFFF1744),      // Vivid Crimson
    background = Color(0xFF070B14),    // Deepest Black-Blue
    onBackground = Color.White,
    surface = Color(0xFF0D1322),
    onSurface = Color.White
)

private val PastelColorScheme = lightColorScheme(
    primary = Color(0xFF90E0EF),       // Soft Sky Blue
    onPrimary = Color(0xFF1D2A44),
    secondary = Color(0xFFFFCAD4),     // Pastel Pink
    onSecondary = Color(0xFF4A2838),
    tertiary = Color(0xFFB5EAD7),      // Pastel Mint
    background = Color(0xFFF8F9FA),
    onBackground = Color(0xFF212529),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF212529)
)

// Parent Controls is an adult screen, so it keeps one calm light palette whatever the child's
// age mode. The hues are the game's sky blue, pink and mint, deepened to read as controls.
private val ParentColorScheme = lightColorScheme(
    primary = Color(0xFF0077B6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD4F1FA),
    onPrimaryContainer = Color(0xFF03304F),
    secondary = Color(0xFFB8456B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE3EA),
    onSecondaryContainer = Color(0xFF4A1F2F),
    tertiary = Color(0xFF2A7F65),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD9F5EA),
    onTertiaryContainer = Color(0xFF0F3A2D),
    background = Color(0xFFF3F8FB),
    onBackground = Color(0xFF16202B),
    surface = Color.White,
    onSurface = Color(0xFF16202B),
    surfaceVariant = Color(0xFFE6EEF3),
    onSurfaceVariant = Color(0xFF4A5A68),
    outline = Color(0xFF8A9AA8),
    outlineVariant = Color(0xFFD3DEE6),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFFE5E2),
    onErrorContainer = Color(0xFF5C0F0B)
)

@Composable
fun ParentControlsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ParentColorScheme,
        typography = Typography,
        content = content
    )
}

@Composable
fun BopAndBloomTheme(
    ageMode: AgeMode = AgeMode.TODDLER_12_24M,
    content: @Composable () -> Unit
) {
    val colorScheme = if (ageMode == AgeMode.INFANT_6_12M) {
        HighContrastColorScheme
    } else {
        PastelColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
