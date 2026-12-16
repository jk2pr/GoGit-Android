package com.jk.gogit.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hoppers.type.SearchType

@Composable
fun Chip(
    modifier: Modifier = Modifier,
    types: List<SearchType>,
    selectedType: SearchType = types.first(),
    onTypeSelected: (SearchType) -> Unit = {},
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        types.forEach { type ->
            val isSelected = selectedType == type
            FilterChip(
                label = {
                    Text(
                        text = type.name,
                        modifier = Modifier.padding(8.dp),
                    )
                },
                selected = isSelected,
                onClick = {
                    onTypeSelected(type)
                },
            )
        }
    }
}
