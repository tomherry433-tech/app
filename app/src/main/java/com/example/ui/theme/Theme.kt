package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DoctorsLightColorScheme = lightColorScheme(
    primary = DeepPurple,
    onPrimary = PureWhite,
    primaryContainer = MistLavender,
    onPrimaryContainer = RoyalIndigo,
    secondary = SoftBlue,
    onSecondary = PureWhite,
    secondaryContainer = SoftBlueContainer,
    onSecondaryContainer = RoyalIndigo,
    tertiary = LavenderAccent,
    onTertiary = PureWhite,
    tertiaryContainer = SoftLavender,
    onTertiaryContainer = RoyalIndigo,
    background = SoftLavender,
    onBackground = TextPrimary,
    surface = PureWhite,
    onSurface = TextPrimary,
    surfaceVariant = SoftGreyBg,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    outlineVariant = LavenderBorder,
    error = RoseError,
    onError = PureWhite,
    errorContainer = RoseContainer,
    onErrorContainer = RoseError
)

private val DoctorsShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DoctorsStudyTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DoctorsLightColorScheme,
        typography = DoctorsTypography,
        shapes = DoctorsShapes,
        content = content
    )
}
