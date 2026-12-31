package com.sunami.supersearch.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.sunami.supersearch.SuperSearchApp
import com.sunami.supersearch.i18n.ProvideAppStrings

private val DarkColorScheme = darkColorScheme(
    primary = CoralRedDark,
    onPrimary = OnCoralRedDark,
    primaryContainer = CoralContainerDark,
    onPrimaryContainer = OnCoralContainerDark,
    secondary = SlateSecondaryDark,
    secondaryContainer = SlateContainerDark,
    tertiary = AccentBlueDark,
    surface = Color(0xFF1A1C20),
    surfaceContainer = Color(0xFF22252A),
    surfaceContainerHigh = Color(0xFF2B2F36),
)

private val LightColorScheme = lightColorScheme(
    primary = CoralRedLight,
    onPrimary = OnCoralRedLight,
    primaryContainer = CoralContainerLight,
    onPrimaryContainer = OnCoralContainerLight,
    secondary = SlateSecondaryLight,
    secondaryContainer = SlateContainerLight,
    tertiary = AccentBlueLight,
    surface = Color(0xFFFCFCFE),
    surfaceContainer = Color(0xFFF3F4F8),
    surfaceContainerHigh = Color(0xFFECEEF3),
)

@Composable
fun SuperSearchTheme(
    darkThemeMode: Int = 0, // 0 = Follow System, 1 = Light, 2 = Dark
    dynamicColor: Boolean = true,
    appLanguageTag: String? = null,
    content: @Composable () -> Unit,
) {
    val repo = SuperSearchApp.repoOrNull
    val effectiveLanguageTag = if (appLanguageTag != null) {
        appLanguageTag
    } else if (repo != null) {
        val prefs by repo.preferences.collectAsState()
        prefs.appLanguageTag
    } else {
        ""
    }

    val systemDark = isSystemInDarkTheme()
    val useDark = when (darkThemeMode) {
        1 -> false
        2 -> true
        else -> systemDark
    }
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> DarkColorScheme
        else -> LightColorScheme
    }

    ProvideAppStrings(appLanguageTag = effectiveLanguageTag) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
