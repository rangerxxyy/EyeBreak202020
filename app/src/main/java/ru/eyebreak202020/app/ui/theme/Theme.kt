package ru.eyebreak202020.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import ru.eyebreak202020.app.model.ThemeMode

// Спокойная офтальмологически комфортная палитра (глубокий сине-зелёный и мягкий шалфей)
private val LightColors = lightColorScheme(
    primary = Color(0xFF0F6B6E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCDECEE),
    onPrimaryContainer = Color(0xFF052B2D),
    secondary = Color(0xFF3E6658),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6EBE2),
    onSecondaryContainer = Color(0xFF102A21),
    background = Color(0xFFF6F9F8),
    onBackground = Color(0xFF171D1C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171D1C),
    surfaceVariant = Color(0xFFE5ECEB),
    onSurfaceVariant = Color(0xFF424E4D)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7AD2D5),
    onPrimary = Color(0xFF003739),
    primaryContainer = Color(0xFF004F52),
    onPrimaryContainer = Color(0xFFA7F0F3),
    secondary = Color(0xFFA5D0BF),
    onSecondary = Color(0xFF0E372B),
    secondaryContainer = Color(0xFF274E41),
    onSecondaryContainer = Color(0xFFC0ECD9),
    background = Color(0xFF101515),
    onBackground = Color(0xFFDFE4E3),
    surface = Color(0xFF182020),
    onSurface = Color(0xFFDFE4E3),
    surfaceVariant = Color(0xFF2B3635),
    onSurfaceVariant = Color(0xFFBDC9C7)
)

private val AmoledColors = DarkColors.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF0A0F0F),
    surfaceVariant = Color(0xFF162020)
)

@Composable
fun EyeBreakTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }

    val context = LocalContext.current
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = when {
        useDynamic && themeMode == ThemeMode.AMOLED -> dynamicDarkColorScheme(context).copy(
            background = Color(0xFF000000),
            surface = Color(0xFF0A0F0F)
        )
        useDynamic && isDark -> dynamicDarkColorScheme(context)
        useDynamic && !isDark -> dynamicLightColorScheme(context)
        themeMode == ThemeMode.AMOLED -> AmoledColors
        isDark -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
