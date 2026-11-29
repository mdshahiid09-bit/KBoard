package com.kboard.shahid.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.kboard.shahid.app.data.preferences.ThemeMode
import com.kboard.shahid.app.data.preferences.ThemePreset
import com.kboard.shahid.app.data.preferences.ThemeSettings

@Composable
fun KBoardTheme(
    themeSettings: ThemeSettings,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeSettings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        themeSettings.preset == ThemePreset.MATERIAL_YOU && themeSettings.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> ThemePresets.appColorSchemeFor(themeSettings.preset, useDark)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
