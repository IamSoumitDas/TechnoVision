package com.soumit.technovision.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A reusable horizontally scrollable row of Material 3 [FilterChip]s.
 * Serves as the single source of truth for filter chip styling and spacing across screens.
 */
@Composable
fun <T> AppFilterChipRow(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 8.dp,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    leadingIcon: (@Composable (T) -> Unit)? = null,
    colors: (@Composable (item: T, selected: Boolean) -> SelectableChipColors)? = null,
    border: (@Composable (item: T, selected: Boolean) -> BorderStroke?)? = null,
    boldSelectedLabel: Boolean = false,
    trailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    if (items.isEmpty() && trailingContent == null) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            val selected = item == selectedItem
            FilterChip(
                selected = selected,
                onClick = { onItemSelected(item) },
                label = {
                    Text(
                        text = label(item),
                        fontWeight = if (boldSelectedLabel && selected) FontWeight.Bold else null
                    )
                },
                leadingIcon = leadingIcon?.let { icon -> { icon(item) } },
                colors = colors?.invoke(item, selected) ?: FilterChipDefaults.filterChipColors(),
                border = border?.invoke(item, selected) ?: FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected
                )
            )
        }
        trailingContent?.invoke(this)
    }
}
