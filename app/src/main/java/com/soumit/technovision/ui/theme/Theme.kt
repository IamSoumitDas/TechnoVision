package com.soumit.technovision.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.soumit.technovision.ui.common.ProvideDeviceUiConfig

private val DarkColorScheme = darkColorScheme()
private val LightColorScheme = expressiveLightColorScheme()

val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TechnoVisionTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    isOnline: Boolean = true,
    content: @Composable () -> Unit
) {
    val baseScheme = when {
        dynamicColor && (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    // Offline / Read-Only mode: Shift primary, secondary, and tertiary to muted neutral slate
    // so error/errorContainer remain distinct for OfflineWarningBanner, overdue fees, and rejections
    val colorScheme = if (!isOnline) {
        if (darkTheme) {
            baseScheme.copy(
                primary = OfflineDarkPrimary,
                onPrimary = OfflineDarkOnPrimary,
                primaryContainer = OfflineDarkPrimaryContainer,
                onPrimaryContainer = OfflineDarkOnPrimaryContainer,
                secondary = OfflineDarkSecondary,
                onSecondary = OfflineDarkOnSecondary,
                secondaryContainer = OfflineDarkSecondaryContainer,
                onSecondaryContainer = OfflineDarkOnSecondaryContainer,
                tertiary = OfflineDarkTertiary,
                onTertiary = OfflineDarkOnTertiary,
                tertiaryContainer = OfflineDarkTertiaryContainer,
                onTertiaryContainer = OfflineDarkOnTertiaryContainer,
                surfaceTint = OfflineDarkPrimary
            )
        } else {
            baseScheme.copy(
                primary = OfflineLightPrimary,
                onPrimary = OfflineLightOnPrimary,
                primaryContainer = OfflineLightPrimaryContainer,
                onPrimaryContainer = OfflineLightOnPrimaryContainer,
                secondary = OfflineLightSecondary,
                onSecondary = OfflineLightOnSecondary,
                secondaryContainer = OfflineLightSecondaryContainer,
                onSecondaryContainer = OfflineLightOnSecondaryContainer,
                tertiary = OfflineLightTertiary,
                onTertiary = OfflineLightOnTertiary,
                tertiaryContainer = OfflineLightTertiaryContainer,
                onTertiaryContainer = OfflineLightOnTertiaryContainer,
                surfaceTint = OfflineLightPrimary
            )
        }
    } else {
        baseScheme
    }

    ProvideDeviceUiConfig {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = Typography,
            shapes = ExpressiveShapes,
            content = content
        )
    }
}