package com.halstar.practice.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.halstar.practice.data.ThemeModes

@Composable
fun isAppDarkTheme(themeMode: String): Boolean = when (themeMode) {
    ThemeModes.DARK -> true
    ThemeModes.LIGHT -> false
    else -> isSystemInDarkTheme()
}

fun themeModeLabel(themeMode: String): String = when (themeMode) {
    ThemeModes.LIGHT -> "浅色模式"
    ThemeModes.DARK -> "深色模式"
    else -> "跟随系统"
}

fun themeModeOptions(): List<String> = listOf("浅色模式", "深色模式", "跟随系统")

fun themeModeFromIndex(index: Int): String = when (index) {
    0 -> ThemeModes.LIGHT
    1 -> ThemeModes.DARK
    else -> ThemeModes.SYSTEM
}

fun themeModeIndex(themeMode: String): Int = when (themeMode) {
    ThemeModes.LIGHT -> 0
    ThemeModes.DARK -> 1
    else -> 2
}
