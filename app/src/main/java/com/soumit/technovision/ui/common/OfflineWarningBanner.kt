package com.soumit.technovision.ui.common

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.soumit.technovision.ui.theme.TechnoVisionTheme

@Composable
fun OfflineWarningBanner(
    modifier: Modifier = Modifier,
    title: String = "You're offline",
    message: String = "Connect to the internet to perform this action."
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.WifiOff,
                contentDescription = "Offline",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Preview(name = "Offline Banner - Light", showBackground = true)
@Composable
private fun OfflineWarningBannerLightPreview() {
    TechnoVisionTheme(darkTheme = false, dynamicColor = false, isOnline = false) {
        Surface(modifier = Modifier.padding(16.dp)) {
            OfflineWarningBanner()
        }
    }
}

@Preview(
    name = "Offline Banner - Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun OfflineWarningBannerDarkPreview() {
    TechnoVisionTheme(darkTheme = true, dynamicColor = false, isOnline = false) {
        Surface(modifier = Modifier.padding(16.dp)) {
            OfflineWarningBanner()
        }
    }
}
