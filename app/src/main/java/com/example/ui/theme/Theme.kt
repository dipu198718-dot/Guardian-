package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val AiraDarkColorScheme = darkColorScheme(
    primary = RoseGoldPrimary,
    onPrimary = Color(0xFF3F0B20),
    primaryContainer = RoseGoldContainer,
    onPrimaryContainer = RoseGoldOnContainer,
    secondary = AuroraCyanSecondary,
    onSecondary = Color(0xFF003544),
    secondaryContainer = AuroraCyanContainer,
    onSecondaryContainer = AuroraCyanOnContainer,
    tertiary = VioletTertiary,
    onTertiary = Color(0xFF2B1258),
    tertiaryContainer = VioletContainer,
    onTertiaryContainer = VioletOnContainer,
    background = MidnightVoid,
    onBackground = TextPrimaryDark,
    surface = MidnightSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = MidnightElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = MidnightElevated,
    surfaceContainerHigh = MidnightCard,
    outline = OutlineDark,
    error = GuardianDanger,
    onError = Color(0xFF49000E)
)

private val AiraNightColorScheme = darkColorScheme(
    primary = NightAmberRose,
    onPrimary = Color(0xFF2E120E),
    primaryContainer = NightAmberRoseContainer,
    onPrimaryContainer = Color(0xFFFAD7CE),
    secondary = NightMoonCyan,
    onSecondary = Color(0xFF09252E),
    secondaryContainer = Color(0xFF162F38),
    onSecondaryContainer = Color(0xFFC7E3ED),
    tertiary = Color(0xFFB39BC9),
    onTertiary = Color(0xFF241633),
    tertiaryContainer = Color(0xFF2B2138),
    onTertiaryContainer = Color(0xFFE6D9F2),
    background = NightObsidianVoid,
    onBackground = NightTextMuted,
    surface = NightObsidianSurface,
    onSurface = NightTextMuted,
    surfaceVariant = NightObsidianElevated,
    onSurfaceVariant = NightTextSubtle,
    surfaceContainerLow = NightObsidianSurface,
    surfaceContainer = NightObsidianElevated,
    surfaceContainerHigh = NightObsidianCard,
    outline = Color(0xFF2E2A38),
    error = Color(0xFFE27A84),
    onError = Color(0xFF3E0810)
)

private val AiraLightColorScheme = lightColorScheme(
    primary = RosePrimaryLight,
    onPrimary = Color.White,
    primaryContainer = RoseContainerLight,
    onPrimaryContainer = Color(0xFF3E001B),
    secondary = CyanSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = CyanContainerLight,
    onSecondaryContainer = Color(0xFF001F28),
    tertiary = VioletTertiaryLight,
    onTertiary = Color.White,
    tertiaryContainer = VioletOnContainer,
    onTertiaryContainer = Color(0xFF20005E),
    background = DaylightBg,
    onBackground = TextPrimaryLight,
    surface = DaylightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = DaylightCard,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight,
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

val AiraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun AiraCompanionTheme(
    darkTheme: Boolean = true,
    nightMode: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        nightMode -> AiraNightColorScheme
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> AiraDarkColorScheme
        else -> AiraLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AiraTypography,
        shapes = AiraShapes,
        content = content
    )
}
