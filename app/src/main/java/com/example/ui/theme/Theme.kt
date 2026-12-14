package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor

@Immutable
data class StudyLockExtendedColors(
    val softBlueCard: Color,
    val softBlueCardBorder: Color,
    val navyHeroStart: Color,
    val navyHeroEnd: Color,
    val positive: Color,
    val positiveContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val subtleText: Color
)

val LocalExtendedColors = staticCompositionLocalOf {
    StudyLockExtendedColors(
        softBlueCard = IceBlue100,
        softBlueCardBorder = IceBlueBorder,
        navyHeroStart = Navy800,
        navyHeroEnd = Navy600,
        positive = StatusEmerald,
        positiveContainer = StatusEmeraldSoft,
        warning = StatusAmber,
        warningContainer = StatusAmberSoft,
        danger = StatusCrimson,
        dangerContainer = StatusCrimsonSoft,
        subtleText = SlateMuted
    )
}

private val LightColorScheme = lightColorScheme(
    primary = Navy800,
    onPrimary = PureWhite,
    primaryContainer = IceBlue200,
    onPrimaryContainer = Navy900,
    secondary = Navy600,
    onSecondary = PureWhite,
    secondaryContainer = IceBlue100,
    onSecondaryContainer = Navy800,
    tertiary = Navy500,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = SlateInk,
    surface = PureWhite,
    onSurface = SlateInk,
    surfaceVariant = IceBlue50,
    onSurfaceVariant = SlateMuted,
    outline = IceBlueBorder,
    outlineVariant = IceBlue200,
    error = StatusCrimson,
    onError = PureWhite,
    errorContainer = StatusCrimsonSoft,
    onErrorContainer = StatusCrimson
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = Navy900,
    primaryContainer = DarkSurfaceVariant,
    onPrimaryContainer = DarkOnSurface,
    secondary = IceBlue200,
    onSecondary = Navy900,
    secondaryContainer = DarkSurface,
    onSecondaryContainer = DarkOnSurface,
    tertiary = DarkAccent,
    onTertiary = Navy900,
    background = DarkBg,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMuted,
    outline = DarkBorder,
    outlineVariant = DarkSurfaceVariant,
    error = Color(0xFFF87171),
    onError = Navy900,
    errorContainer = Color(0xFF3A161A),
    onErrorContainer = Color(0xFFFCA5A5)
)

private val StudyLockShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun StudyLockTheme(
    darkTheme: Boolean = false,
    language: AppLanguage = AppLanguage.EN,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) {
        StudyLockExtendedColors(
            softBlueCard = DarkSurface,
            softBlueCardBorder = DarkBorder,
            navyHeroStart = Color(0xFF0E2547),
            navyHeroEnd = Color(0xFF193C73),
            positive = Color(0xFF34D399),
            positiveContainer = Color(0xFF0B2E23),
            warning = Color(0xFFFBBF24),
            warningContainer = Color(0xFF33260B),
            danger = Color(0xFFF87171),
            dangerContainer = Color(0xFF3A161A),
            subtleText = DarkMuted
        )
    } else {
        StudyLockExtendedColors(
            softBlueCard = IceBlue100,
            softBlueCardBorder = IceBlueBorder,
            navyHeroStart = Navy800,
            navyHeroEnd = Navy600,
            positive = StatusEmerald,
            positiveContainer = StatusEmeraldSoft,
            warning = StatusAmber,
            warningContainer = StatusAmberSoft,
            danger = StatusCrimson,
            dangerContainer = StatusCrimsonSoft,
            subtleText = SlateMuted
        )
    }

    val strings: AppStrings = stringsFor(language)

    CompositionLocalProvider(
        LocalExtendedColors provides extendedColors,
        LocalAppStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = studyLockTypography(language),
            shapes = StudyLockShapes,
            content = content
        )
    }
}
