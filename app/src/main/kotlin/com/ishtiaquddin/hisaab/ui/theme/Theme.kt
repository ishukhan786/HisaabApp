package com.ishtiaquddin.hisaab.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.ishtiaquddin.hisaab.ui.LocalIsEnglish

private val LightColors = lightColorScheme(
    primary = HisaabEmerald,
    onPrimary = Color.White,
    primaryContainer = HisaabMintContainer,
    onPrimaryContainer = HisaabEmeraldDark,
    secondary = HisaabEmeraldLight,
    onSecondary = Color.White,
    secondaryContainer = HisaabMintSoft,
    onSecondaryContainer = HisaabInk,
    background = HisaabBackground,
    onBackground = HisaabInk,
    surface = HisaabSurface,
    onSurface = HisaabInk,
    surfaceVariant = HisaabMintSoft,
    onSurfaceVariant = HisaabMuted,
    outline = HisaabLine,
    outlineVariant = HisaabLine,
    error = HisaabDebitRed,
    onError = Color.White,
    errorContainer = HisaabDebitRedBg,
    onErrorContainer = HisaabDebitRed
)

private val DarkColors = darkColorScheme(
    primary = HisaabDarkPrimary,
    onPrimary = HisaabDarkOnPrimary,
    primaryContainer = HisaabDarkPrimaryContainer,
    onPrimaryContainer = Color(0xFFCCF5E5),
    secondary = Color(0xFF81D4B6),
    onSecondary = HisaabDarkOnPrimary,
    secondaryContainer = HisaabDarkSurfaceVariant,
    onSecondaryContainer = HisaabDarkOnSurface,
    background = HisaabDarkBg,
    onBackground = HisaabDarkOnSurface,
    surface = HisaabDarkSurface,
    onSurface = HisaabDarkOnSurface,
    surfaceVariant = HisaabDarkSurfaceVariant,
    onSurfaceVariant = HisaabDarkMuted,
    outline = HisaabDarkLine,
    outlineVariant = HisaabDarkLine,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5C1919),
    onErrorContainer = Color(0xFFFEE2E2)
)

@Composable
fun HisaabTheme(
    darkTheme: Boolean = false,
    isEnglish: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val layoutDir = if (isEnglish) LayoutDirection.Ltr else LayoutDirection.Rtl
    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDir,
        LocalIsEnglish provides isEnglish
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HisaabTypography,
            content = content
        )
    }
}
