package com.soumit.technovision.ui.common

import android.content.res.Configuration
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
