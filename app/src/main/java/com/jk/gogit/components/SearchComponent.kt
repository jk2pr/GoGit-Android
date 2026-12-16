package com.jk.gogit.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun SearchComponent(
    query: String,
    isSearchActivated: MutableState<Boolean>,
    modifier: Modifier = Modifier,
    onSearchTextChanged: (String) -> Unit,
) {
    TextField(
        modifier =
            modifier
                .fillMaxWidth(0.9f),
        shape = MaterialTheme.shapes.small,
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
            ),
        maxLines = 1,
        value = query,
        onValueChange = {
            isSearchActivated.value = it.isNotEmpty()
            onSearchTextChanged(it)
        },
        placeholder = { Text("GitHub Search") },
        trailingIcon = {
            IconButton(
                onClick = {
                    if (isSearchActivated.value || query.isNotEmpty()) {
                        isSearchActivated.value = false
                        onSearchTextChanged("")
                    } else {
                        isSearchActivated.value = true
                    }
                },
            ) {
                Icon(
                    imageVector = if (isSearchActivated.value || query.isNotEmpty()) Icons.Outlined.Close else Icons.Outlined.Search,
                    contentDescription = if (isSearchActivated.value || query.isNotEmpty()) "Clear" else "Search",
                )
            }
        },
    )
}
