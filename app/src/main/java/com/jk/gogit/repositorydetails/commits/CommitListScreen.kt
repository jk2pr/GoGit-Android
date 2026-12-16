package com.jk.gogit.repositorydetails.commits

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hoppers.networkmodule.AuthManager
import com.jk.gogit.UiState
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.navigation.AppScreens
import com.jk.gogit.repositorydetails.commits.CommitListExecutor.CommitData
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun CommitListScreen() {
    val localNavyController = LocalNavController.current
    val savedStateHandle =
        remember { localNavyController.previousBackStackEntry?.savedStateHandle }

    val login =
        remember(savedStateHandle) {
            savedStateHandle?.get<String>(AppScreens.USERPROFILE.route)
                ?: AuthManager.getLogin().orEmpty()
        }
    val branchName =
        remember(savedStateHandle) {
            savedStateHandle?.get<String>(AppScreens.REPOLIST.route).orEmpty()
        }
    val repoName =
        remember(savedStateHandle) {
            savedStateHandle?.get<String>(AppScreens.REPODETAIL.route).orEmpty()
        }

    if (login.isBlank() || repoName.isBlank()) {
        Page(title = { Text(text = "Commits") }) {
            OfflineError(message = "Commits are unavailable.")
        }
        return
    }

    val viewModel =
        koinViewModel<CommitListViewModel>(
            parameters = { parametersOf(login, branchName, repoName) },
        )

    Page(title = {
        Text(text = "Commits")
    }) {
        when (val result = viewModel.commListStateFlow.collectAsState().value) {
            is UiState.Loading -> CircularProgressIndicator()

            is UiState.Error -> OfflineError(message = result.message)
            is UiState.Empty -> {}
            is UiState.Content<*> -> {
                @Suppress("UNCHECKED_CAST")
                val commits = result.data as List<CommitData>
                if (commits.isEmpty()) {
                    Text(
                        text = "No commits found",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxSize(),
                        textAlign = TextAlign.Center,
                    )
                } else {
                    LazyColumn(
                        Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.Top,
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        itemsIndexed(
                            items = commits,
                            key = { _, item -> item.date },
                        ) { _, commitData ->
                            CommitsItem(commitData)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommitsItem(commitGroup: CommitData) {
    OutlinedCard(
        modifier =
            Modifier
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .fillMaxWidth(),
    ) {
        Column {
            Text(
                text = commitGroup.date,
                style = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                modifier =
                    Modifier
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .fillMaxWidth()
                        .padding(10.dp),
            )

            Column {
                commitGroup.commits.filterNotNull().forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider()
                    }
                    val headline = item.description.ifBlank { item.message }.trim()
                    val body =
                        item.message
                            .trim()
                            .removePrefix(item.description.trim())
                            .trim()
                    val shortSha =
                        item.oid
                            .toString()
                            .trim()
                            .take(7)

                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = headline,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            if (shortSha.isNotEmpty()) {
                                Text(
                                    text = shortSha,
                                    style =
                                        MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.primary,
                                        ),
                                )
                            }
                        }
                        if (body.isNotEmpty()) {
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val authorName =
                            item.author
                                ?.name
                                ?.trim()
                                .orEmpty()
                        if (authorName.isNotEmpty()) {
                            Text(
                                text = authorName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
