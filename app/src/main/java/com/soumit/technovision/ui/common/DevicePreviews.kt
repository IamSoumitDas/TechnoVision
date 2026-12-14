package com.soumit.technovision.ui.common

import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.PhoneCallback
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview

/**
 * Multi-preview annotation for Tablet and TV form factors in Light mode.
 */
@Preview(
    name = "Tablet - Light",
    device = Devices.TABLET,
    showBackground = true,
    group = "Tablet & TV"
)
@Preview(
    name = "TV - Light",
    device = Devices.TV_1080p,
    showBackground = true,
    uiMode = Configuration.UI_MODE_TYPE_TELEVISION,
    group = "Tablet & TV"
)
annotation class TabletAndTvLightPreviews

/**
 * Multi-preview annotation for Tablet and TV form factors in Dark mode.
 */
@Preview(
    name = "Tablet - Dark",
    device = Devices.TABLET,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    group = "Tablet & TV"
)
@Preview(
    name = "TV - Dark",
    device = Devices.TV_1080p,
    showBackground = true,
    uiMode = Configuration.UI_MODE_TYPE_TELEVISION or Configuration.UI_MODE_NIGHT_YES,
    group = "Tablet & TV"
)
annotation class TabletAndTvDarkPreviews

enum class PreviewNavTab {
    HOME,
    CALLS,
    STUDENTS,
    ATTENDANCE,
    PAYMENTS,
    TIMINGS,
    SETTINGS
}

/**
 * Mirrors the runtime Surface + NavigationSuiteScaffold shell from MainActivity and AppNavHost
 * so Tablet and TV previews accurately show the navigation rail and resulting content width.
 */
@Composable
fun PreviewAdaptiveNavScaffold(
    selectedTab: PreviewNavTab? = null,
    role: String = "owner",
    content: @Composable () -> Unit
) {
    val uiConfig = LocalDeviceUiConfig.current
    val normalizedRole = role.lowercase()
    val navSuiteType = when {
        !uiConfig.isMediumOrWider -> NavigationSuiteType.None
        uiConfig.isTv -> NavigationSuiteType.WideNavigationRailExpanded
        else -> NavigationSuiteType.WideNavigationRailCollapsed
    }

    val navItems = buildList {
        add(Triple(PreviewNavTab.HOME, "Home", Icons.Default.Dashboard))
        if (normalizedRole != "faculty") {
            add(Triple(PreviewNavTab.CALLS, "Calls", Icons.AutoMirrored.Filled.PhoneCallback))
        }
        add(Triple(PreviewNavTab.STUDENTS, "Students", Icons.Default.People))
        add(
            Triple(
                PreviewNavTab.ATTENDANCE,
                "Attendance",
                if (normalizedRole == "receptionist") {
                    Icons.AutoMirrored.Filled.FactCheck
                } else {
                    Icons.Default.CheckCircle
                }
            )
        )
        if (normalizedRole != "faculty") {
            add(Triple(PreviewNavTab.PAYMENTS, "Payments", Icons.Default.Payment))
        }
        add(Triple(PreviewNavTab.TIMINGS, "Timings", Icons.Default.School))
        add(Triple(PreviewNavTab.SETTINGS, "Settings", Icons.Default.Settings))
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        NavigationSuiteScaffold(
            layoutType = navSuiteType,
            navigationSuiteItems = {
                navItems.forEach { (tab, label, icon) ->
                    item(
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) },
                        selected = tab == selectedTab,
                        onClick = {}
                    )
                }
            },
            content = content
        )
    }
}
