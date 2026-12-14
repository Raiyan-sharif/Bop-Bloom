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
