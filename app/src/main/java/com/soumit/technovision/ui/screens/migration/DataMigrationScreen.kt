package com.soumit.technovision.ui.screens.migration

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import com.soumit.technovision.ui.theme.TechnoVisionTheme

@Composable
fun DataMigrationScreen(
    onBack: () -> Unit,
    viewModel: DataMigrationViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    DataMigrationContent(
        uiState = uiState,
        onBack = onBack,
        onScan = viewModel::scan,
        onMigrate = viewModel::migrate
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataMigrationContent(
    uiState: DataMigrationUiState,
    onBack: () -> Unit,
    onScan: (MigrationCollection) -> Unit,
    onMigrate: (MigrationCollection) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Data Migration") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Scan each collection first (dry run) to preview changes and check for unmatched names before migrating.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(MigrationCollection.entries, key = { it.name }) { collection ->
                val cardState = uiState.cards[collection] ?: CollectionMigrationState(collection)
                MigrationCard(
                    state = cardState,
                    onScan = { onScan(collection) },
                    onMigrate = { onMigrate(collection) }
                )
            }
        }
    }
}

@Composable
private fun MigrationCard(
    state: CollectionMigrationState,
    onScan: () -> Unit,
    onMigrate: () -> Unit
) {
    val isBusy = state.status == MigrationStatus.SCANNING || state.status == MigrationStatus.MIGRATING
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.collection.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = state.collection.firestoreName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(status = state.status)
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = state.collection.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (state.status != MigrationStatus.IDLE && state.status != MigrationStatus.SCANNING) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatItem("Total", state.totalDocs.toString())
                    StatItem("Clean", state.alreadyClean.toString())
                    StatItem("To Migrate", state.readyToMigrate.toString())
                    StatItem("Unmatched", state.unmatchedValues.size.toString())
                }
            }

            if (state.migratedCount > 0 && state.status == MigrationStatus.DONE) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Migrated ${state.migratedCount} documents.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (state.unmatchedValues.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Unmatched (kept as-is):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
                state.unmatchedValues.take(10).forEach { entry ->
                    Text(
                        text = "• ${entry.value}  |  ${entry.timestampLabel}  |  ${entry.docId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (state.unmatchedValues.size > 10) {
                    Text(
                        text = "(+${state.unmatchedValues.size - 10} more)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onScan,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.status == MigrationStatus.SCANNING) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("Scan")
                }

                Button(
                    onClick = onMigrate,
                    enabled = !isBusy && state.readyToMigrate > 0,
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.status == MigrationStatus.MIGRATING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("Migrate")
                }
            }
        }
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatusBadge(status: MigrationStatus) {
    val (label, containerColor, contentColor) = when (status) {
        MigrationStatus.IDLE -> Triple(
            "Not Scanned",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        MigrationStatus.SCANNING -> Triple(
            "Scanning",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        MigrationStatus.READY -> Triple(
            "Ready",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        MigrationStatus.MIGRATING -> Triple(
            "Migrating",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        MigrationStatus.DONE -> Triple(
            "Done",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        MigrationStatus.PARTIAL -> Triple(
            "Partial",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        MigrationStatus.ERROR -> Triple(
            "Error",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
    }
    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.Medium
        )
    }
}

private val sampleMigrationUiState = DataMigrationUiState(
    cards = mapOf(
        MigrationCollection.FEE_PAYMENTS to CollectionMigrationState(
            collection = MigrationCollection.FEE_PAYMENTS,
            status = MigrationStatus.READY,
            totalDocs = 128,
            alreadyClean = 12,
            readyToMigrate = 114,
            unmatchedValues = listOf(
                UnmatchedEntry("LmcTdKZVpfq15trpL2yy", "OLD STAFF", "24 Oct 2026, 12:01 PM"),
                UnmatchedEntry("11DAN6FJamjgS6MepVR6", "unknown@example.com", "31 Oct 2026, 11:56 AM")
            )
        ),
        MigrationCollection.ATTENDANCE to CollectionMigrationState(
            collection = MigrationCollection.ATTENDANCE,
            status = MigrationStatus.DONE,
            totalDocs = 94,
            alreadyClean = 94,
            readyToMigrate = 0,
            migratedCount = 86
        ),
        MigrationCollection.TEACHER_ATTENDANCE to CollectionMigrationState(
            collection = MigrationCollection.TEACHER_ATTENDANCE,
            status = MigrationStatus.PARTIAL,
            totalDocs = 45,
            alreadyClean = 43,
            readyToMigrate = 0,
            unmatchedValues = listOf(
                UnmatchedEntry("OAu1GDX9KJDuSJhrVPEN", "GUEST TEACHER", "06 Dec 2026, 11:51 AM")
            )
        ),
        MigrationCollection.SYSTEM_LOGS to CollectionMigrationState(
            collection = MigrationCollection.SYSTEM_LOGS,
            status = MigrationStatus.IDLE
        )
    ),
    staffCount = 6
)

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun DataMigrationScreenPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        DataMigrationContent(
            uiState = sampleMigrationUiState,
            onBack = {},
            onScan = {},
            onMigrate = {}
        )
    }
}

@Preview(name = "Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun DataMigrationScreenPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        DataMigrationContent(
            uiState = sampleMigrationUiState,
            onBack = {},
            onScan = {},
            onMigrate = {}
        )
    }
}
