package com.soumit.technovision.ui.screens.calls.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import com.soumit.technovision.data.model.CallLogModel
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun CallLogCard(
    call: CallLogModel,
    modifier: Modifier = Modifier
) {
    val formattedTime = remember(call.timestamp) {
        val dt = Instant.ofEpochMilli(call.timestamp).atZone(ZoneId.systemDefault())
        dt.format(DateTimeFormatter.ofPattern("dd MMM, hh:mm a"))
    }

    val callIcon = when (call.callType.lowercase()) {
        "incoming" -> Icons.AutoMirrored.Filled.CallReceived
        "missed" -> Icons.AutoMirrored.Filled.CallMissed
        else -> Icons.AutoMirrored.Filled.CallMade
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = callIcon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = call.enquiryName.ifBlank { "General Call" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (call.phone.isNotBlank()) {
                    Text(
                        text = call.phone,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SuggestionChip(
                        onClick = {},
                        label = { Text(call.outcome, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.height(24.dp)
                    )
                    if (call.callerStaffName.isNotBlank()) {
                        Text(
                            text = "by ${call.callerStaffName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (call.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = call.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------
// Previews
// -------------------------------------------------------------

@Preview(name = "Call Log Card - Light", showBackground = true)
@Composable
fun CallLogCardPreviewLight() {
    TechnoVisionTheme(darkTheme = false) {
        Box(modifier = Modifier.padding(16.dp)) {
            CallLogCard(
                call = CallLogModel(
                    id = "1",
                    enquiryName = "Rahul Sharma",
                    phone = "9876543210",
                    callType = "Outgoing",
                    outcome = "Answered",
                    callerStaffName = "Soumit",
                    notes = "Asked about Class 9 ICSE batch timings and fee structure."
                )
            )
        }
    }
}

@Preview(name = "Call Log Card - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CallLogCardPreviewDark() {
    TechnoVisionTheme(darkTheme = true) {
        Box(modifier = Modifier.padding(16.dp)) {
            CallLogCard(
                call = CallLogModel(
                    id = "2",
                    enquiryName = "",
                    phone = "9830012345",
                    callType = "Missed",
                    outcome = "No Answer",
                    callerStaffName = "Priya",
                    notes = ""
                )
            )
        }
    }
}
