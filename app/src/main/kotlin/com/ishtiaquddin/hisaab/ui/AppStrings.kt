package com.ishtiaquddin.hisaab.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalIsEnglish = staticCompositionLocalOf { false }
val LocalUsePakistaniCommas = staticCompositionLocalOf { true }
val LocalIsReadOnly = staticCompositionLocalOf { false }

@Composable
fun tr(ur: String, en: String): String = if (LocalIsEnglish.current) en else ur

fun tr(isEnglish: Boolean, ur: String, en: String): String = if (isEnglish) en else ur
