package com.jk.gogit.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.hoppers.networkmodule.AuthManager
import com.jk.gogit.R
import com.jk.gogit.UiState
import com.jk.gogit.components.DropdownMenuItemContent
import com.jk.gogit.components.HyperLinkText
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.home.model.Feed
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.ui.theme.GoGitTheme
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ActivityFeedScreen() {
    val login = AuthManager.getLogin().orEmpty()
    val viewModel = koinViewModel<FeedViewModel>(parameters = { parametersOf(login) })
    val navController = LocalNavController.current

    Page(
        title = { Text("Following Activity") },
        menuItems =
            listOf(
                DropdownMenuItemContent {
                    IconButton(onClick = { viewModel.retry() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                        )
                    }
                },
            ),
    ) {
        when (val result = viewModel.feedStateFlow.collectAsState().value) {
            is UiState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.size(50.dp))
            }

            is UiState.Content<*> -> {
                @Suppress("UNCHECKED_CAST")
                val items = result.data as List<Feed>
                if (items.isEmpty()) {
                    Text(
                        text = "No recent activity from people you follow.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                } else {
                    LazyColumn(
                        modifier =
                            Modifier
                                .padding(horizontal = 12.dp)
                                .navigationBarsPadding()
                                .fillMaxSize(),
                    ) {
                        items(items.size) { index ->
                            if (index > 0) HorizontalDivider()
                            FeedItem(
                                feed = items[index],
                                onActorClick = { feed ->
                                    navController.navigate(
                                        AppRoute.UserProfile(login = feed.actor.login),
                                    )
                                },
                                onRepoClick = { url ->
                                    val parts = url.trimEnd('/').split("/")
                                    val owner = parts.getOrNull(4).orEmpty()
                                    val repo = parts.getOrNull(5).orEmpty()
                                    if (owner.isNotBlank() && repo.isNotBlank()) {
                                        navController.navigate(
                                            AppRoute.RepoDetail(
                                                owner = owner,
                                                repoName = repo,
                                            ),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }

            is UiState.Error -> {
                OfflineError(
                    message = result.message,
                    retryHandler = { viewModel.retry() },
                )
            }

            is UiState.Empty -> Unit
        }
    }
}

@Composable
fun FeedItem(
    feed: Feed,
    onActorClick: (Feed) -> Unit = {},
    onRepoClick: (String) -> Unit = {},
) {
    val actorName = feed.actor.display_login
    val eventName = feed.getEventName()
    val time = feed.createdAt

    val painter =
        rememberAsyncImagePainter(
            model =
                ImageRequest
                    .Builder(LocalContext.current)
                    .data(feed.actor.avatar_url)
                    .placeholder(R.drawable.ic_image_black_24dp)
                    .error(R.drawable.ic_broken_image_black_24dp)
                    .crossfade(enable = true)
                    .build(),
            contentScale = ContentScale.Inside,
        )

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .wrapContentHeight(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Image(
            painter = painter,
            contentDescription = "Image",
            modifier =
                Modifier
                    .align(Alignment.Top)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onActorClick(feed) },
            contentScale = ContentScale.FillBounds,
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            HyperLinkText(
                hyperLink = actorName,
                localStringStyle = LocalTextStyle.current,
                modifier = Modifier,
                localString = " $eventName",
                startIndex = 0,
                endIndex = actorName.length,
                action = { onActorClick(feed) },
            )

            Text(
                text = time,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.End,
            )
            val data = feed.repo
            TextButton(
                contentPadding = PaddingValues(0.dp),
                onClick = { onRepoClick(data.url) },
                content = {
                    Text(text = data.name)
                },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ActivityFeedItemPreview() {
    GoGitTheme {
        FeedItem(
            feed =
                Feed(
                    id = "1",
                    type = "WatchEvent",
                    actor = Feed.Actor(0, "octocat", "octocat", "", "", ""),
                    repo = Feed.Repo(0, "jk2pr/GoGit-Android", ""),
                    payload = null,
                    public = true,
                    createdAt = "2 hours ago",
                ),
        )
    }
}
