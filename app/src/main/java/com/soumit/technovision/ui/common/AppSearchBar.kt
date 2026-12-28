package com.soumit.technovision.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.soumit.technovision.R

/**
 * Title slot for a TopAppBar that displays either the screen [title]
 * or an auto-focused search TextField when [isSearchActive] is true.
 */
@Composable
fun TopBarSearchTitle(
    title: String,
    isSearchActive: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            focusRequester.requestFocus()
        }
    }

    if (isSearchActive) {
        TextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(placeholder) },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            modifier = modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
        )
    } else {
        Text(text = title)
    }
}

/**
 * Action icon button for a TopAppBar that toggles search mode
 * and clears or closes the active search query.
 */
@Composable
fun TopBarSearchAction(
    isSearchActive: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onSearchActiveChange: (Boolean) -> Unit
) {
    if (isSearchActive) {
        IconButton(onClick = {
            if (query.isNotEmpty()) {
                onQueryChange("")
            } else {
                onSearchActiveChange(false)
            }
        }) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close search"
            )
        }
    } else {
        IconButton(onClick = { onSearchActiveChange(true) }) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = stringResource(R.string.common_search)
            )
        }
    }
}
