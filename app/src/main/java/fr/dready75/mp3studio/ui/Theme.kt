package fr.dready75.mp3studio.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val HeroStart = Color(0xFF143F33)
val HeroEnd = Color(0xFF2A7358)
val HeroAccent = Color(0xFFFFC68C)
val HeroWhite = Color(0xFFFDFDF8)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B6049),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD0F0DF),
    onPrimaryContainer = Color(0xFF082F22),
    secondary = Color(0xFFA34E30),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE0D0),
    onSecondaryContainer = Color(0xFF3A1407),
    tertiary = Color(0xFF725C00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF6E5A6),
    onTertiaryContainer = Color(0xFF3E3300),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD5),
    onErrorContainer = Color(0xFF410001),
    background = Color(0xFFF7F3EB),
    onBackground = Color(0xFF1A211C),
    surface = Color(0xFFFFFCF7),
    onSurface = Color(0xFF1A211C),
    surfaceVariant = Color(0xFFECE9E0),
    onSurfaceVariant = Color(0xFF58615A),
    outline = Color(0xFF7C877F),
    outlineVariant = Color(0xFFD8D7CC),
    inverseSurface = Color(0xFF2D332F),
    inverseOnSurface = Color(0xFFEEF1EA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AD8B8),
    onPrimary = Color(0xFF003827),
    primaryContainer = Color(0xFF124C3B),
    onPrimaryContainer = Color(0xFFB4F1D7),
    secondary = Color(0xFFFFB596),
    onSecondary = Color(0xFF5D1B00),
    secondaryContainer = Color(0xFF4B2A1D),
    onSecondaryContainer = Color(0xFFFFDBCB),
    tertiary = Color(0xFFE4C650),
    onTertiary = Color(0xFF3D3200),
    tertiaryContainer = Color(0xFF5C4F00),
    onTertiaryContainer = Color(0xFFFFE68A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5C1A14),
    onErrorContainer = Color(0xFFFFDAD5),
    background = Color(0xFF101713),
    onBackground = Color(0xFFE1E8E1),
    surface = Color(0xFF18201B),
    onSurface = Color(0xFFE1E8E1),
    surfaceVariant = Color(0xFF28332D),
    onSurfaceVariant = Color(0xFFBAC8BD),
    outline = Color(0xFF86958A),
    outlineVariant = Color(0xFF3A463F),
    inverseSurface = Color(0xFFE1E8E1),
    inverseOnSurface = Color(0xFF2A322D),
)

private val StudioTypography = Typography().let { base ->
    base.copy(
        headlineLarge = base.headlineLarge.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.7).sp,
            lineHeight = 40.sp,
        ),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelSmall = base.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp),
    )
}

@Composable
fun MP3StudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = StudioTypography,
        content = content,
    )
}

