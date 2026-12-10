package com.soumit.technovision.ui.common

import android.app.UiModeManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.window.core.layout.WindowSizeClass
import java.net.URLEncoder

enum class DeviceFormFactor {
    COMPACT,
    MEDIUM,
    EXPANDED,
    TV
}

@Immutable
data class DeviceUiConfig(
    val formFactor: DeviceFormFactor = DeviceFormFactor.COMPACT,
    val isTv: Boolean = false,
    val hasTelephony: Boolean = true
) {
    val isMediumOrWider: Boolean
        get() = formFactor != DeviceFormFactor.COMPACT

    val isExpanded: Boolean
        get() = formFactor == DeviceFormFactor.EXPANDED || formFactor == DeviceFormFactor.TV

    val screenHorizontalPadding: Dp
        get() = when (formFactor) {
            DeviceFormFactor.TV -> 48.dp
            DeviceFormFactor.EXPANDED -> 24.dp
            DeviceFormFactor.MEDIUM -> 20.dp
            DeviceFormFactor.COMPACT -> 16.dp
        }

    val screenVerticalPadding: Dp
        get() = when (formFactor) {
            DeviceFormFactor.TV -> 24.dp
            else -> 12.dp
        }

    val maxFormWidth: Dp
        get() = when (formFactor) {
            DeviceFormFactor.TV -> 840.dp
            DeviceFormFactor.EXPANDED -> 820.dp
            DeviceFormFactor.MEDIUM -> 680.dp
            DeviceFormFactor.COMPACT -> Dp.Unspecified
        }

    val gridMinCellWidth: Dp
        get() = when (formFactor) {
            DeviceFormFactor.TV -> 360.dp
            DeviceFormFactor.EXPANDED -> 340.dp
            DeviceFormFactor.MEDIUM -> 300.dp
            DeviceFormFactor.COMPACT -> 280.dp
        }

    val dashboardColumns: Int
        get() = when (formFactor) {
            DeviceFormFactor.TV -> 4
            DeviceFormFactor.EXPANDED -> 4
            DeviceFormFactor.MEDIUM -> 3
            DeviceFormFactor.COMPACT -> 2
        }
}

val LocalDeviceUiConfig = compositionLocalOf { DeviceUiConfig() }

@Composable
fun ProvideDeviceUiConfig(
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isInspection = LocalInspectionMode.current
    val windowSizeClass = currentWindowAdaptiveInfo(supportLargeAndXLargeWidth = true).windowSizeClass

    val isTvByConfig = (configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    val isTv = remember(context, isTvByConfig, isInspection) {
        if (isInspection) {
            isTvByConfig
        } else {
            val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
            val isTvUiMode = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
            val hasLeanbackOnly = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) &&
                !context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
            isTvByConfig || isTvUiMode || hasLeanbackOnly
        }
    }

    val hasTelephony = remember(context, isInspection, isTv) {
        if (isInspection) {
            !isTv
        } else {
            !isTv && context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        }
    }

    val formFactor = when {
        isTv -> DeviceFormFactor.TV
        windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) -> DeviceFormFactor.EXPANDED
        windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) -> DeviceFormFactor.MEDIUM
        else -> DeviceFormFactor.COMPACT
    }

    val config = remember(formFactor, isTv, hasTelephony) {
        DeviceUiConfig(
            formFactor = formFactor,
            isTv = isTv,
            hasTelephony = hasTelephony
        )
    }

    CompositionLocalProvider(LocalDeviceUiConfig provides config, content = content)
}

/**
 * Centers content and constrains width cleanly on Tablets and TVs while staying full-width on phones.
 */
fun Modifier.adaptiveMaxWidth(maxWidth: Dp = 840.dp): Modifier = composed {
    val uiConfig = LocalDeviceUiConfig.current
    if (uiConfig.isMediumOrWider) {
        this.widthIn(max = maxWidth)
    } else {
        this
    }
}

/**
 * Adds TV-safe overscan padding and tablet breathing room.
 */
fun Modifier.adaptiveScreenPadding(
    compactHorizontal: Dp = 16.dp,
    compactVertical: Dp = 12.dp
): Modifier = composed {
    val uiConfig = LocalDeviceUiConfig.current
    val horizontal = if (uiConfig.isTv) 48.dp else if (uiConfig.isExpanded) 24.dp else compactHorizontal
    val vertical = if (uiConfig.isTv) 24.dp else compactVertical
    this.padding(horizontal = horizontal, vertical = vertical)
}

/**
 * Adds a visible high-contrast focus border & gentle scale animation when focused on TV / keyboard navigation.
 */
fun Modifier.tvFocusHighlight(
    shape: Shape? = null,
    scaleOnFocus: Float = 1.03f
): Modifier = composed {
    val uiConfig = LocalDeviceUiConfig.current
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused && uiConfig.isTv) scaleOnFocus else 1f,
        label = "tv_focus_scale"
    )
    val resolvedShape = shape ?: MaterialTheme.shapes.medium
    val focusColor = MaterialTheme.colorScheme.primary

    this
        .scale(scale)
        .onFocusChanged { isFocused = it.isFocused }
        .then(
            if (isFocused) {
                Modifier.border(
                    BorderStroke(2.dp, focusColor),
                    shape = resolvedShape
                )
            } else {
                Modifier
            }
        )
}

/**
 * Intercepts D-pad Back / Escape inside text fields on TV/keyboard so focus leaves the field
 * instead of exiting the screen, and handles Enter/NumPadEnter for next/submit.
 */
fun Modifier.tvTextFieldKeyHandling(
    onEnterSubmit: (() -> Unit)? = null,
    moveFocusNextOnEnter: Boolean = true
): Modifier = composed {
    val focusManager = LocalFocusManager.current
    this.onPreviewKeyEvent { event ->
        when (event.key) {
            Key.Back, Key.Escape -> {
                if (event.type == KeyEventType.KeyUp) {
                    focusManager.clearFocus()
                }
                true
            }
            Key.Enter, Key.NumPadEnter -> {
                when {
                    onEnterSubmit != null -> {
                        if (event.type == KeyEventType.KeyDown) {
                            onEnterSubmit()
                        }
                        true
                    }
                    moveFocusNextOnEnter -> {
                        if (event.type == KeyEventType.KeyDown) {
                            focusManager.moveFocus(FocusDirection.Down)
                        }
                        true
                    }
                    else -> false
                }
            }
            else -> false
        }
    }
}

/**
 * Centered container for single-column forms & detail views on Tablets / TVs.
 */
@Composable
fun AdaptiveCenteredContainer(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 840.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            content = content
        )
    }
}

/**
 * Two-pane split layout for Expanded Tablets and TVs. Falls back to primaryPane on compact/medium screens.
 */
@Composable
fun AdaptiveTwoPaneLayout(
    primaryPane: @Composable () -> Unit,
    secondaryPane: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    primaryWeight: Float = 0.45f,
    secondaryWeight: Float = 0.55f,
    paneSpacing: Dp = 20.dp
) {
    val uiConfig = LocalDeviceUiConfig.current
    if (uiConfig.isExpanded) {
        Row(
            modifier = modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(paneSpacing)
        ) {
            Box(
                modifier = Modifier
                    .weight(primaryWeight)
                    .fillMaxHeight()
            ) {
                primaryPane()
            }
            Box(
                modifier = Modifier
                    .weight(secondaryWeight)
                    .fillMaxHeight()
            ) {
                secondaryPane()
            }
        }
    } else {
        Box(modifier = modifier.fillMaxSize()) {
            primaryPane()
        }
    }
}

/**
 * Safely launches the system dialer on phones/cellular tablets, or notifies gracefully on TV / Wi-Fi tablets.
 */
fun safeDialPhone(context: Context, phone: String) {
    val trimmed = phone.trim()
    if (trimmed.isBlank()) {
        Toast.makeText(context, "Phone number is not available", Toast.LENGTH_SHORT).show()
        return
    }
    val intent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", trimmed, null)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No dialer app available on this device ($trimmed)", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Safely launches WhatsApp or browser link, handling TVs/tablets without WhatsApp or a browser.
 */
fun safeOpenWhatsApp(
    context: Context,
    rawPhone: String,
    message: String = ""
) {
    val digits = rawPhone.filter { it.isDigit() }
    val formatted = when {
        digits.length == 10 -> "91$digits"
        digits.startsWith("0") && digits.length == 11 -> "91${digits.drop(1)}"
        else -> digits
    }
    if (formatted.isBlank()) {
        Toast.makeText(context, "Phone number is not available", Toast.LENGTH_SHORT).show()
        return
    }
    val url = if (message.isNotBlank()) {
        "https://wa.me/$formatted?text=${URLEncoder.encode(message, "UTF-8")}"
    } else {
        "https://wa.me/$formatted"
    }
    val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "WhatsApp or a browser is not available on this device", Toast.LENGTH_SHORT).show()
    }
}
