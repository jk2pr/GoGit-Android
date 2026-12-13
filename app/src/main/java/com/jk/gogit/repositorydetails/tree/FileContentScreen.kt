package com.jk.gogit.repositorydetails.tree

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jk.gogit.components.Page
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.navigation.NavigationArgs
import dev.jeziellago.compose.markdowntext.MarkdownText

@Composable
fun FileContentScreen() {
    val localNavyController = LocalNavController.current
    val savedStateHandle =
        remember { localNavyController.previousBackStackEntry?.savedStateHandle }
    val fileContent =
        remember(savedStateHandle) {
            savedStateHandle?.get<String>(NavigationArgs.FILE_CONTENT).orEmpty()
        }
    val fileName =
        remember(savedStateHandle) {
            savedStateHandle?.get<String>(NavigationArgs.FILE_NAME).orEmpty()
        }

    Page(
        title = { Text(text = fileName) },
        contentAlignment = Alignment.TopStart,
    ) {
        MarkdownText(
            markdown = fileContent.ifEmpty { "Binary or empty file cannot be previewed." },
            modifier = Modifier.padding(8.dp),
            style =
                MaterialTheme.typography.bodyMedium.copy(
                    color = LocalContentColor.current,
                ),
        )
    }
}
