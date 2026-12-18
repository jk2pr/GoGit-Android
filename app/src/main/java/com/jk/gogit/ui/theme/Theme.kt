package com.jk.gogit.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Immutable
data class PrimerColors(
    val fgOpen: Color,
    val bgOpenEmphasis: Color,
    val onOpenEmphasis: Color,
    val bgOpenMuted: Color,
    val fgClosed: Color,
    val bgClosedEmphasis: Color,
    val onClosedEmphasis: Color,
    val bgClosedMuted: Color,
    val fgDone: Color,
    val bgDoneEmphasis: Color,
    val onDoneEmphasis: Color,
    val bgDoneMuted: Color,
    val fgAttention: Color,
    val bgAttentionEmphasis: Color,
    val onAttentionEmphasis: Color,
    val bgAttentionMuted: Color,
    val fgAccent: Color,
    val bgAccentEmphasis: Color,
    val onAccentEmphasis: Color,
    val bgAccentMuted: Color,
    val bgInset: Color,
    val bgMuted: Color,
    val bgNeutralMuted: Color,
    val fgMuted: Color,
    val borderDefault: Color,
    val star: Color,
    val folder: Color,
)

private val LightPrimerColors =
    PrimerColors(
        fgOpen = primerLightFgOpen,
        bgOpenEmphasis = primerLightBgOpenEmphasis,
        onOpenEmphasis = primerLightFgOnEmphasis,
        bgOpenMuted = primerLightBgOpenMuted,
        fgClosed = primerLightFgClosed,
        bgClosedEmphasis = primerLightBgClosedEmphasis,
        onClosedEmphasis = primerLightFgOnEmphasis,
        bgClosedMuted = primerLightBgClosedMuted,
        fgDone = primerLightFgDone,
        bgDoneEmphasis = primerLightBgDoneEmphasis,
        onDoneEmphasis = primerLightFgOnEmphasis,
        bgDoneMuted = primerLightBgDoneMuted,
        fgAttention = primerLightFgAttention,
        bgAttentionEmphasis = primerLightBgAttentionEmphasis,
        onAttentionEmphasis = primerLightFgOnEmphasis,
        bgAttentionMuted = primerLightBgAttentionMuted,
        fgAccent = primerLightFgAccent,
        bgAccentEmphasis = primerLightBgAccentEmphasis,
        onAccentEmphasis = primerLightFgOnEmphasis,
        bgAccentMuted = primerLightBgAccentMuted,
        bgInset = primerLightBgInset,
        bgMuted = primerLightBgMuted,
        bgNeutralMuted = primerLightBgNeutralMuted,
        fgMuted = primerLightFgMuted,
        borderDefault = primerLightBorderDefault,
        star = primerLightStar,
        folder = primerLightFolder,
    )

private val DarkPrimerColors =
    PrimerColors(
        fgOpen = primerDarkFgOpen,
        bgOpenEmphasis = primerDarkBgOpenEmphasis,
        onOpenEmphasis = primerDarkFgOnEmphasis,
        bgOpenMuted = primerDarkBgOpenMuted,
        fgClosed = primerDarkFgClosed,
        bgClosedEmphasis = primerDarkBgClosedEmphasis,
        onClosedEmphasis = primerDarkFgOnEmphasis,
        bgClosedMuted = primerDarkBgClosedMuted,
        fgDone = primerDarkFgDone,
        bgDoneEmphasis = primerDarkBgDoneEmphasis,
        onDoneEmphasis = primerDarkFgOnEmphasis,
        bgDoneMuted = primerDarkBgDoneMuted,
        fgAttention = primerDarkFgAttention,
        bgAttentionEmphasis = primerDarkBgAttentionEmphasis,
        onAttentionEmphasis = primerDarkFgOnEmphasis,
        bgAttentionMuted = primerDarkBgAttentionMuted,
        fgAccent = primerDarkFgAccent,
        bgAccentEmphasis = primerDarkBgAccentEmphasis,
        onAccentEmphasis = primerDarkFgOnEmphasis,
        bgAccentMuted = primerDarkBgAccentMuted,
        bgInset = primerDarkBgInset,
        bgMuted = primerDarkBgMuted,
        bgNeutralMuted = primerDarkBgNeutralMuted,
        fgMuted = primerDarkFgMuted,
        borderDefault = primerDarkBorderDefault,
        star = primerDarkStar,
        folder = primerDarkFolder,
    )

val LocalPrimerColors = staticCompositionLocalOf { LightPrimerColors }

val MaterialTheme.primerColors: PrimerColors
    @Composable
    @ReadOnlyComposable
    get() = LocalPrimerColors.current

private val lightScheme =
    lightColorScheme(
        primary = primerLightFgAccent,
        onPrimary = primerLightFgOnEmphasis,
        primaryContainer = primerLightBgAccentMuted,
        onPrimaryContainer = primerLightOnAccentMuted,
        secondary = primerLightFgMuted,
        onSecondary = primerLightFgOnEmphasis,
        secondaryContainer = primerLightBgDisabled,
        onSecondaryContainer = primerLightFgDefault,
        tertiary = primerLightFgDone,
        onTertiary = primerLightFgOnEmphasis,
        tertiaryContainer = primerLightBgDoneMuted,
        onTertiaryContainer = primerLightOnDoneMuted,
        error = primerLightBgClosedEmphasis,
        onError = primerLightFgOnEmphasis,
        errorContainer = primerLightBgClosedMuted,
        onErrorContainer = primerLightOnClosedMuted,
        background = primerLightBgDefault,
        onBackground = primerLightFgDefault,
        surface = primerLightBgDefault,
        onSurface = primerLightFgDefault,
        surfaceVariant = primerLightBgMuted,
        onSurfaceVariant = primerLightFgMuted,
        outline = primerLightBorderDefault,
        outlineVariant = primerLightBorderDefault,
        scrim = Color.Black,
        inverseSurface = primerLightBgEmphasis,
        inverseOnSurface = primerLightFgOnEmphasis,
        inversePrimary = primerDarkFgAccent,
        surfaceDim = primerLightBgDisabled,
        surfaceBright = primerLightBgDefault,
        surfaceContainerLowest = primerLightBgDefault,
        surfaceContainerLow = primerLightBgMuted,
        surfaceContainer = primerLightBgMuted,
        surfaceContainerHigh = primerLightBgDisabled,
        surfaceContainerHighest = primerLightBgNeutralHigh,
    )

private val darkScheme =
    darkColorScheme(
        primary = primerDarkFgAccent,
        onPrimary = primerDarkBgInset,
        primaryContainer = primerDarkBgAccentContainer,
        onPrimaryContainer = primerDarkOnAccentContainer,
        secondary = primerDarkFgMuted,
        onSecondary = primerDarkBgDefault,
        secondaryContainer = primerDarkBgNeutral,
        onSecondaryContainer = primerDarkFgDefault,
        tertiary = primerDarkFgDone,
        onTertiary = primerDarkBgDefault,
        tertiaryContainer = primerDarkBgDoneContainer,
        onTertiaryContainer = primerDarkOnDoneContainer,
        error = primerDarkFgClosed,
        onError = primerDarkBgDefault,
        errorContainer = primerDarkBgClosedContainer,
        onErrorContainer = primerDarkOnClosedContainer,
        background = primerDarkBgDefault,
        onBackground = primerDarkFgDefault,
        surface = primerDarkBgDefault,
        onSurface = primerDarkFgDefault,
        surfaceVariant = primerDarkBgMuted,
        onSurfaceVariant = primerDarkFgMuted,
        outline = primerDarkBorderDefault,
        outlineVariant = primerDarkBorderDefault,
        scrim = Color.Black,
        inverseSurface = primerDarkFgDefault,
        inverseOnSurface = primerLightFgDefault,
        inversePrimary = primerLightFgAccent,
        surfaceDim = primerDarkBgInset,
        surfaceBright = primerDarkBgNeutral,
        surfaceContainerLowest = primerDarkBgInset,
        surfaceContainerLow = primerDarkBgMuted,
        surfaceContainer = primerDarkBgMuted,
        surfaceContainerHigh = primerDarkBgNeutral,
        surfaceContainerHighest = primerDarkBgNeutralHigh,
    )

@Composable
fun GoGitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Disabled by default so GitHub Primer palette is preserved on Android 12+
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            darkTheme -> darkScheme
            else -> lightScheme
        }

    val primerColors = if (darkTheme) DarkPrimerColors else LightPrimerColors

    CompositionLocalProvider(LocalPrimerColors provides primerColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content,
        )
    }
}
