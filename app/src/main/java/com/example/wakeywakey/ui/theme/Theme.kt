package com.example.wakeywakey.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext

private fun parseColorFromHex(hexStr: String, fallback: Color): Color {
    return try {
        val cleanHex = if (hexStr.startsWith("#")) hexStr else "#$hexStr"
        Color(android.graphics.Color.parseColor(cleanHex))
    } catch (_: Exception) {
        fallback
    }
}

private fun generateCustomLightColorScheme(primaryColor: Color): ColorScheme {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(primaryColor.toArgb(), hsv)

    // Handle achromatic colors (black, white, grays where saturation is 0)
    val containerColor = if (hsv[1] < 0.05f) {
        Color(0xFFF1F3F4) // Clean neutral light container
    } else {
        val containerHsv = floatArrayOf(hsv[0], (hsv[1] * 0.15f).coerceAtMost(0.2f), 0.96f)
        Color(android.graphics.Color.HSVToColor(containerHsv))
    }

    val onContainerColor = if (hsv[1] < 0.05f) {
        Color(0xFF1F1F1F) // Clean neutral dark text
    } else {
        val onContainerHsv = floatArrayOf(hsv[0], (hsv[1] * 0.9f).coerceAtLeast(0.6f), 0.35f)
        Color(android.graphics.Color.HSVToColor(onContainerHsv))
    }

    // High contrast onPrimary text
    val onPrimaryColor = if (primaryColor.luminance() > 0.5f) Color.Black else Color.White

    return lightColorScheme(
        primary = primaryColor,
        secondary = onContainerColor,
        primaryContainer = containerColor,
        secondaryContainer = containerColor,
        onPrimary = onPrimaryColor,
        onPrimaryContainer = onContainerColor,
        onSecondaryContainer = onContainerColor
    )
}

private fun generateCustomDarkColorScheme(primaryColor: Color): ColorScheme {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(primaryColor.toArgb(), hsv)

    val darkPrimaryColor = if (hsv[1] < 0.05f) {
        if (hsv[2] < 0.2f) Color(0xFFE0E0E0) else primaryColor
    } else {
        val darkPrimaryHsv = floatArrayOf(hsv[0], (hsv[1] * 0.5f).coerceAtMost(0.6f), 0.9f)
        Color(android.graphics.Color.HSVToColor(darkPrimaryHsv))
    }

    val darkContainerColor = if (hsv[1] < 0.05f) {
        Color(0xFF242424) // Clean neutral dark container
    } else {
        val darkContainerHsv = floatArrayOf(hsv[0], (hsv[1] * 0.8f).coerceAtLeast(0.5f), 0.18f)
        Color(android.graphics.Color.HSVToColor(darkContainerHsv))
    }

    val darkOnContainerColor = if (hsv[1] < 0.05f) {
        Color(0xFFF1F3F4)
    } else {
        val darkOnContainerHsv = floatArrayOf(hsv[0], (hsv[1] * 0.15f).coerceAtMost(0.2f), 0.96f)
        Color(android.graphics.Color.HSVToColor(darkOnContainerHsv))
    }

    val onPrimaryColor = if (darkPrimaryColor.luminance() > 0.5f) Color.Black else Color.White

    return darkColorScheme(
        primary = darkPrimaryColor,
        secondary = darkPrimaryColor,
        primaryContainer = darkContainerColor,
        secondaryContainer = darkContainerColor,
        onPrimary = onPrimaryColor,
        onPrimaryContainer = darkOnContainerColor,
        onSecondaryContainer = darkOnContainerColor
    )
}

private fun getLightColorScheme(accent: String): ColorScheme {
    return when (accent) {
        "green" -> lightColorScheme(
            primary = GreenPrimaryLight,
            secondary = GreenSecondaryLight,
            primaryContainer = GreenContainerLight,
            secondaryContainer = GreenContainerLight,
            onPrimaryContainer = GreenOnContainerLight,
            onSecondaryContainer = GreenOnContainerLight
        )
        "orange" -> lightColorScheme(
            primary = OrangePrimaryLight,
            secondary = OrangeSecondaryLight,
            primaryContainer = OrangeContainerLight,
            secondaryContainer = OrangeContainerLight,
            onPrimaryContainer = OrangeOnContainerLight,
            onSecondaryContainer = OrangeOnContainerLight
        )
        "purple" -> lightColorScheme(
            primary = PurplePrimaryLight,
            secondary = PurpleSecondaryLight,
            primaryContainer = PurpleContainerLight,
            secondaryContainer = PurpleContainerLight,
            onPrimaryContainer = PurpleOnContainerLight,
            onSecondaryContainer = PurpleOnContainerLight
        )
        else -> lightColorScheme(
            primary = BluePrimaryLight,
            secondary = BlueSecondaryLight,
            primaryContainer = BlueContainerLight,
            secondaryContainer = BlueContainerLight,
            onPrimaryContainer = BlueOnContainerLight,
            onSecondaryContainer = BlueOnContainerLight
        )
    }
}

private fun getDarkColorScheme(accent: String): ColorScheme {
    return when (accent) {
        "green" -> darkColorScheme(
            primary = GreenPrimaryDark,
            secondary = GreenSecondaryDark,
            primaryContainer = GreenContainerDark,
            secondaryContainer = GreenContainerDark,
            onPrimaryContainer = GreenOnContainerDark,
            onSecondaryContainer = GreenOnContainerDark
        )
        "orange" -> darkColorScheme(
            primary = OrangePrimaryDark,
            secondary = OrangeSecondaryDark,
            primaryContainer = OrangeContainerDark,
            secondaryContainer = OrangeContainerDark,
            onPrimaryContainer = OrangeOnContainerDark,
            onSecondaryContainer = OrangeOnContainerDark
        )
        "purple" -> darkColorScheme(
            primary = PurplePrimaryDark,
            secondary = PurpleSecondaryDark,
            primaryContainer = PurpleContainerDark,
            secondaryContainer = PurpleContainerDark,
            onPrimaryContainer = PurpleOnContainerDark,
            onSecondaryContainer = PurpleOnContainerDark
        )
        else -> darkColorScheme(
            primary = BluePrimaryDark,
            secondary = BlueSecondaryDark,
            primaryContainer = BlueContainerDark,
            secondaryContainer = BlueContainerDark,
            onPrimaryContainer = BlueOnContainerDark,
            onSecondaryContainer = BlueOnContainerDark
        )
    }
}

@Composable
fun WakeyWakeyTheme(
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val sharedPrefs = remember(context) {
        context.getSharedPreferences("wakeywakey_prefs", Context.MODE_PRIVATE)
    }

    var themeMode by remember {
        mutableStateOf(sharedPrefs.getString("theme_mode", "system") ?: "system")
    }
    var accentTheme by remember {
        mutableStateOf(sharedPrefs.getString("accent_theme", "blue") ?: "blue")
    }
    var customHex by remember {
        mutableStateOf(sharedPrefs.getString("custom_accent_hex", "#1E88E5") ?: "#1E88E5")
    }

    DisposableEffect(sharedPrefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            if (key == "theme_mode") {
                themeMode = prefs.getString("theme_mode", "system") ?: "system"
            } else if (key == "accent_theme") {
                accentTheme = prefs.getString("accent_theme", "blue") ?: "blue"
            } else if (key == "custom_accent_hex") {
                customHex = prefs.getString("custom_accent_hex", "#1E88E5") ?: "#1E88E5"
            }
        }
        sharedPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            sharedPrefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    val isDark = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }

    val colorScheme = when {
        accentTheme == "custom" -> {
            val customColor = parseColorFromHex(customHex, BluePrimaryLight)
            if (isDark) generateCustomDarkColorScheme(customColor) else generateCustomLightColorScheme(customColor)
        }
        accentTheme == "dynamic" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> getDarkColorScheme(accentTheme)
        else -> getLightColorScheme(accentTheme)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}