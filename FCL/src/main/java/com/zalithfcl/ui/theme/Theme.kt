package com.zalithfcl.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private fun buildLightScheme(theme: ColorThemeType): ColorScheme = lightColorScheme(
    primary = primaryLight.pick(theme),
    onPrimary = onPrimaryLight.pick(theme),
    primaryContainer = primaryContainerLight.pick(theme),
    onPrimaryContainer = onPrimaryContainerLight.pick(theme),
    secondary = secondaryLight.pick(theme),
    onSecondary = onSecondaryLight.pick(theme),
    secondaryContainer = secondaryContainerLight.pick(theme),
    onSecondaryContainer = onSecondaryContainerLight.pick(theme),
    tertiary = tertiaryLight.pick(theme),
    onTertiary = onTertiaryLight.pick(theme),
    tertiaryContainer = tertiaryContainerLight.pick(theme),
    onTertiaryContainer = onTertiaryContainerLight.pick(theme),
    background = backgroundLight.pick(theme),
    onBackground = onBackgroundLight.pick(theme),
    surface = surfaceLight.pick(theme),
    onSurface = onSurfaceLight.pick(theme),
    surfaceVariant = surfaceVariantLight.pick(theme),
    onSurfaceVariant = onSurfaceVariantLight.pick(theme),
    outline = outlineLight.pick(theme),
    outlineVariant = outlineVariantLight.pick(theme),
    surfaceContainerLowest = surfaceContainerLowestLight.pick(theme),
    surfaceContainerLow = surfaceContainerLowLight.pick(theme),
    surfaceContainer = surfaceContainerLight.pick(theme),
    surfaceContainerHigh = surfaceContainerHighLight.pick(theme),
    surfaceContainerHighest = surfaceContainerHighestLight.pick(theme),
)

private fun buildDarkScheme(theme: ColorThemeType): ColorScheme = darkColorScheme(
    primary = primaryDark.pick(theme),
    onPrimary = onPrimaryDark.pick(theme),
    primaryContainer = primaryContainerDark.pick(theme),
    onPrimaryContainer = onPrimaryContainerDark.pick(theme),
    secondary = secondaryDark.pick(theme),
    onSecondary = onSecondaryDark.pick(theme),
    secondaryContainer = secondaryContainerDark.pick(theme),
    onSecondaryContainer = onSecondaryContainerDark.pick(theme),
    tertiary = tertiaryDark.pick(theme),
    onTertiary = onTertiaryDark.pick(theme),
    tertiaryContainer = tertiaryContainerDark.pick(theme),
    onTertiaryContainer = onTertiaryContainerDark.pick(theme),
    background = backgroundDark.pick(theme),
    onBackground = onBackgroundDark.pick(theme),
    surface = surfaceDark.pick(theme),
    onSurface = onSurfaceDark.pick(theme),
    surfaceVariant = surfaceVariantDark.pick(theme),
    onSurfaceVariant = onSurfaceVariantDark.pick(theme),
    outline = outlineDark.pick(theme),
    outlineVariant = outlineVariantDark.pick(theme),
    surfaceContainerLowest = surfaceContainerLowestDark.pick(theme),
    surfaceContainerLow = surfaceContainerLowDark.pick(theme),
    surfaceContainer = surfaceContainerDark.pick(theme),
    surfaceContainerHigh = surfaceContainerHighDark.pick(theme),
    surfaceContainerHighest = surfaceContainerHighestDark.pick(theme),
)

private val ZalithShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ZalithFclTheme(
    colorTheme: ColorThemeType = ColorThemeType.GLACIER,
    darkTheme: Boolean = isSystemInDarkTheme(),
    hasCustomBackground: Boolean = false,
    cardOpacity: Float = 1f,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val baseScheme = when {
        colorTheme == ColorThemeType.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> buildDarkScheme(colorTheme)
        else -> buildLightScheme(colorTheme)
    }

    val colorScheme = if (hasCustomBackground) {
        val alpha = cardOpacity.coerceIn(0.15f, 1f)
        baseScheme.copy(
            background = baseScheme.background.copy(alpha = 0f),
            surfaceContainerLowest = baseScheme.surfaceContainerLowest.copy(alpha = alpha),
            surfaceContainerLow = baseScheme.surfaceContainerLow.copy(alpha = alpha),
            surfaceContainer = baseScheme.surfaceContainer.copy(alpha = alpha),
            surfaceContainerHigh = baseScheme.surfaceContainerHigh.copy(alpha = alpha),
            surfaceContainerHighest = baseScheme.surfaceContainerHighest.copy(alpha = alpha)
        )
    } else {
        baseScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = ZalithShapes,
        content = content
    )
}
