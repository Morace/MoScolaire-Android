package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = NavyOnPrimary,
    primaryContainer = NavyPrimaryContainer,
    onPrimaryContainer = NavyOnPrimaryContainer,
    secondary = EmeraldSecondary,
    onSecondary = EmeraldOnSecondary,
    secondaryContainer = EmeraldSecondaryContainer,
    onSecondaryContainer = EmeraldOnSecondaryContainer,
    tertiary = GoldTertiary,
    onTertiary = GoldOnTertiary,
    tertiaryContainer = GoldTertiaryContainer,
    onTertiaryContainer = GoldOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = StatusError,
    errorContainer = StatusErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = StatusError
)

private val SchoolBlueColorScheme = lightColorScheme(
    primary = SchoolBluePrimary,
    onPrimary = SchoolBlueOnPrimary,
    primaryContainer = SchoolBluePrimaryContainer,
    onPrimaryContainer = SchoolBlueOnPrimaryContainer,
    secondary = SchoolBlueSecondary,
    onSecondary = SchoolBlueOnSecondary,
    secondaryContainer = SchoolBlueSecondaryContainer,
    onSecondaryContainer = SchoolBlueOnSecondaryContainer,
    tertiary = SchoolBlueTertiary,
    onTertiary = SchoolBlueOnTertiary,
    tertiaryContainer = SchoolBlueTertiaryContainer,
    onTertiaryContainer = SchoolBlueOnTertiaryContainer,
    background = SchoolBlueBackground,
    onBackground = SchoolBlueOnBackground,
    surface = SchoolBlueSurface,
    onSurface = SchoolBlueOnSurface,
    surfaceVariant = SchoolBlueSurfaceVariant,
    onSurfaceVariant = SchoolBlueOnSurfaceVariant,
    outline = SchoolBlueOutline,
    outlineVariant = SchoolBlueOutlineVariant,
    error = StatusError,
    errorContainer = StatusErrorContainer
)

val MoScolaireShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MoScolaireTheme(
    themeKey: String = "clair",
    fontKey: String = "moderne",
    sizeKey: String = "normale",
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeKey) {
        "sombre" -> DarkColorScheme
        "bleu" -> SchoolBlueColorScheme
        else -> LightColorScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildTypography(fontKey, sizeKey),
        shapes = MoScolaireShapes,
        content = content
    )
}
