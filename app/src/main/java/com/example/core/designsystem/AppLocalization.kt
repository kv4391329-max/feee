package com.example.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalAppLanguage = staticCompositionLocalOf { "ru" }

@Composable
@ReadOnlyComposable
fun tr(ru: String, en: String): String {
    return if (LocalAppLanguage.current == "en") en else ru
}

fun tr(lang: String, ru: String, en: String): String {
    return if (lang == "en") en else ru
}
