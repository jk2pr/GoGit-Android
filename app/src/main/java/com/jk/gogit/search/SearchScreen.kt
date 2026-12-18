package com.jk.gogit.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hoppers.fragment.Org
import com.hoppers.fragment.Repos
import com.hoppers.fragment.UserFields
import com.hoppers.type.SearchType
import com.jk.gogit.R
import com.jk.gogit.UiState
import com.jk.gogit.components.Chip
import com.jk.gogit.components.DropdownMenuItemContent
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.OrgItem
import com.jk.gogit.components.Page
import com.jk.gogit.components.RepositoryItem
import com.jk.gogit.components.SearchComponent
import com.jk.gogit.components.UserItem
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.ui.theme.primerColors
import org.koin.androidx.compose.koinViewModel

@Composable
fun SearchScreen() {
    val viewModel = koinViewModel<SearchViewModel>()
    val searchQuery = viewModel.searchQueryStateFlow.collectAsState().value
    val selectedType = viewModel.typeStateFlow.collectAsState().value
    val isSearchActivated = rememberSaveable { mutableStateOf(searchQuery.isNotEmpty()) }
    val navController = LocalNavController.current
    Page(
        menuItems =
            mutableListOf(
                DropdownMenuItemContent(menu = {
                    SearchComponent(
                        query = searchQuery,
                        isSearchActivated = isSearchActivated,
                    ) { query ->
                        viewModel.performSearch(query)
                    }
                }),
            ),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
            HorizontalDivider()
            AnimatedVisibility(visible = isSearchActivated.value || searchQuery.isNotEmpty()) {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    types = listOf(SearchType.REPOSITORY, SearchType.USER, SearchType.ISSUE),
                    selectedType = selectedType,
                ) {
                    viewModel.updateType(it)
                }
            }
            when (val result = viewModel.searchStateFlow.collectAsState().value) {
                is UiState.Loading ->
                    Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier =
                                Modifier
                                    .size(50.dp)
                                    .align(Alignment.Center),
                        )
                    }

                is UiState.Error ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        OfflineError(
                            message = result.message,
                            retryHandler = { viewModel.performSearch(debounceMs = 0L) },
                        )
                    }

                is UiState.Empty -> {}

                is UiState.Content<*> -> {
                    val nodes = result.data as List<*>
                    if (nodes.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No results found",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding(),
                            contentPadding = PaddingValues(bottom = 16.dp),
                        ) {
                            items(nodes.size) { index ->
                                if (index > 0) HorizontalDivider()
                                when (val node = nodes[index]) {
                                    is Repos -> RepositoryItem(node)
                                    is UserFields -> UserItem(node)
                                    is Org -> OrgItem(node)
                                    is SearchIssueItem ->
                                        SearchIssueRow(
                                            item = node,
                                            onClick = {
                                                navController.navigate(
                                                    AppRoute.IssuePrDetail(
                                                        owner = node.owner,
                                                        repoName = node.repoName,
                                                        number = node.number,
                                                        isPullRequest = node.isPullRequest,
                                                    ),
                                                )
                                            },
                                        )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchIssueRow(
    item: SearchIssueItem,
    onClick: () -> Unit,
) {
    val iconRes =
        if (item.isPullRequest) {
            if (item.isOpen) R.drawable.git_pull_request_merge else R.drawable.git_pull_request_svgrepo_com
        } else {
            if (item.isOpen) R.drawable.issue_opened_16 else R.drawable.issue_closed_svgrepo_com
        }
    val primerColors = MaterialTheme.primerColors
    val tint: Color =
        if (item.isPullRequest) {
            if (item.isOpen) primerColors.fgOpen else primerColors.fgDone
        } else {
            if (item.isOpen) primerColors.fgOpen else primerColors.fgDone
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(iconRes),
            contentDescription = item.stateLabel,
            tint = tint,
            modifier =
                Modifier
                    .padding(top = 2.dp)
                    .size(20.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "${item.owner}/${item.repoName} #${item.number}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val author = item.authorLogin.ifBlank { "unknown" }
            Text(
                text = "opened ${item.createdAt} by $author",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (item.commentCount > 0) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "Comments",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = item.commentCount.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
