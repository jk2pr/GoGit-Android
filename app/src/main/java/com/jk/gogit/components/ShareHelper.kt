package com.jk.gogit.components

import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

fun shareGitHubUrl(
    context: Context,
    url: String,
    title: String? = null,
) {
    val cleanUrl = url.trim()
    if (cleanUrl.isEmpty()) return

    val sendIntent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, cleanUrl)
            if (!title.isNullOrBlank()) {
                putExtra(Intent.EXTRA_TITLE, title)
            }
        }
    context.startActivity(Intent.createChooser(sendIntent, title))
}

@Composable
fun ShareIconButton(
    url: String,
    title: String? = null,
) {
    val context = LocalContext.current
    IconButton(
        onClick = {
            shareGitHubUrl(
                context = context,
                url = url,
                title = title,
            )
        },
    ) {
        Icon(
            imageVector = Icons.Default.Share,
            contentDescription = "Share",
        )
    }
}
