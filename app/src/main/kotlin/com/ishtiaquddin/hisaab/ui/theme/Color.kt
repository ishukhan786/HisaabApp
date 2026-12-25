package com.ishtiaquddin.hisaab.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Desktop Hisaab exact Emerald / Mint palette — enhanced for modern mobile fintech polish
val HisaabEmerald = Color(0xFF13745B)
val HisaabEmeraldDark = Color(0xFF0B5845)
val HisaabEmeraldDeep = Color(0xFF073B31)
val HisaabEmeraldLight = Color(0xFF35A884)
val HisaabGold = Color(0xFFFFD166)
val HisaabGoldSoft = Color(0xFFFFF6DC)
val HisaabMintSoft = Color(0xFFF0F6F2)
val HisaabMintContainer = Color(0xFFD9F0E5)
val HisaabBackground = Color(0xFFF5F8F6)
val HisaabSurface = Color(0xFFFFFFFF)
val HisaabInk = Color(0xFF142D26)
val HisaabMuted = Color(0xFF657B72)
val HisaabLine = Color(0xFFDCE8E0)

// Semantic status colors
val HisaabDebitRed = Color(0xFFC53030)
val HisaabDebitRedBg = Color(0xFFFEF2F2)
val HisaabCreditGreen = Color(0xFF15803D)
val HisaabCreditGreenBg = Color(0xFFECFDF5)
val HisaabAmber = Color(0xFF9A5B08)
val HisaabAmberBg = Color(0xFFFEF7E0)

// Dark theme palette
val HisaabDarkBg = Color(0xFF0C1411)
val HisaabDarkSurface = Color(0xFF14211C)
val HisaabDarkSurfaceVariant = Color(0xFF1B2E27)
val HisaabDarkPrimary = Color(0xFF4CC39B)
val HisaabDarkOnPrimary = Color(0xFF06261B)
val HisaabDarkPrimaryContainer = Color(0xFF124535)
val HisaabDarkOnSurface = Color(0xFFE9F2ED)
val HisaabDarkMuted = Color(0xFF99B2A7)
val HisaabDarkLine = Color(0xFF273D35)

// Premium emerald hero gradient (works beautifully in both light & dark modes)
val HisaabHeroGradient = Brush.linearGradient(
    colors = listOf(HisaabEmeraldDeep, HisaabEmerald, HisaabEmeraldLight)
)
