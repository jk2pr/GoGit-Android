package com.jk.gogit.profile

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hoppers.networkmodule.AuthManager
import com.hoppers.networkmodule.LogoutReason
import com.jk.gogit.UiState
import com.jk.gogit.components.ComposeLocalWrapper
import com.jk.gogit.components.DropdownMenuItemContent
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.ShareIconButton
import com.jk.gogit.components.SignOutConfirmationDialog
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.overview.OverViewTab
import com.jk.gogit.overview.model.OverViewTabData
import com.jk.gogit.ui.theme.primerColors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun UserProfileScreen(login: String = AuthManager.getLogin().orEmpty()) {
    val localNavController = LocalNavController.current
    val currentSessionLogin = AuthManager.getLogin().orEmpty()
    val resolvedLogin = login.ifBlank { currentSessionLogin }
    val isOwnProfile =
        currentSessionLogin.isNotBlank() &&
            resolvedLogin.equals(currentSessionLogin, ignoreCase = true)
    val viewModel = koinViewModel<UserProfileViewModel>(parameters = { parametersOf(resolvedLogin) })
    val scrollState = rememberScrollState()
    val title = remember { mutableStateOf("") }
    var showSignOutDialog by remember { mutableStateOf(false) }

    if (showSignOutDialog) {
        SignOutConfirmationDialog(
            login = currentSessionLogin,
            onConfirm = {
                showSignOutDialog = false
                AuthManager.logout(LogoutReason.USER_REQUESTED)
            },
            onDismiss = { showSignOutDialog = false },
        )
    }

    Page(
        title = {
            Crossfade(targetState = title.value, label = "") { currentTitle ->
                Text(
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    text = currentTitle,
                )
            }
        },
        menuItems =
            buildList {
                if (resolvedLogin.isNotBlank()) {
                    add(
                        DropdownMenuItemContent {
                            ShareIconButton(
                                url = "https://github.com/$resolvedLogin",
                                title = title.value.ifBlank { "@$resolvedLogin" },
                            )
                        },
                    )
                }
                if (isOwnProfile) {
                    add(
                        DropdownMenuItemContent {
                            IconButton(onClick = { showSignOutDialog = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Sign out",
                                    tint = MaterialTheme.primerColors.fgClosed,
                                )
                            }
                        },
                    )
                }
            },
    ) {
        when (val result = viewModel.feedStateFlow.collectAsState().value) {
            is UiState.Loading ->
                CircularProgressIndicator(
                    modifier =
                        Modifier
                            .size(50.dp),
                )

            is UiState.Content<*> -> {
                if (result.data is OverViewTabData.OverViewScreenData) {
                    val overViewTabData = result.data

                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top),
                    ) {
                        overViewTabData.user?.let { user ->
                            UserProfileHeader(
                                data = user,
                                onFollow = { viewerIsFollowing ->
                                    if (viewerIsFollowing) {
                                        // if following
                                        viewModel.setState(
                                            UserProfileViewModel.MainState.UnFollowEvent(
                                                user.id,
                                            ),
                                        )
                                    } else {
                                        // Not following
                                        viewModel.setState(
                                            UserProfileViewModel.MainState.FollowEvent(
                                                user.id,
                                            ),
                                        )
                                    }
                                },
                            )
                        }

                        OverViewTab(overViewTabData = overViewTabData) { ownerName, repoName, defaultBranch ->
                            localNavController.navigate(
                                AppRoute.RepoDetail(
                                    owner = ownerName,
                                    repoName = repoName,
                                    branch = defaultBranch,
                                ),
                            )
                        }
                    }
                    title.value =
                        overViewTabData.user?.name ?: overViewTabData.user?.login.orEmpty()
                }
            }

            is UiState.Error ->
                OfflineError(
                    message = result.message,
                    retryHandler = { viewModel.retry() },
                )

            is UiState.Empty -> {}
        }
    }
}

@Preview
@Composable
fun UserProfileScreenPreview() {
    ComposeLocalWrapper {
        UserProfileScreen()
    }
}
