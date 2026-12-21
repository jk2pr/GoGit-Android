package com.jk.gogit.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.toRoute
import com.hoppers.networkmodule.AuthManager
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.home.ActivityFeedScreen
import com.jk.gogit.home.HomeScreen
import com.jk.gogit.home.MyWorkListScreen
import com.jk.gogit.login.screen.LoginScreen
import com.jk.gogit.notifications.NotificationScreen
import com.jk.gogit.organisation.OrgListScreen
import com.jk.gogit.orgdetails.OrgDetailsScreen
import com.jk.gogit.profile.UserProfileScreen
import com.jk.gogit.pullrequest.CreateIssueScreen
import com.jk.gogit.pullrequest.CreatePullRequestScreen
import com.jk.gogit.pullrequest.IssuePrDetailScreen
import com.jk.gogit.pullrequest.PrChangedFilesScreen
import com.jk.gogit.pullrequest.PullRequestListScreen
import com.jk.gogit.repos.RepositoryListScreen
import com.jk.gogit.repositorydetails.RepoDetailScreen
import com.jk.gogit.repositorydetails.commits.CommitListScreen
import com.jk.gogit.repositorydetails.tree.FileContentScreen
import com.jk.gogit.repositorydetails.tree.RepoTreeScreen
import com.jk.gogit.search.SearchScreen
import com.jk.gogit.users.UserListScreen

@Composable
fun Start(
    pendingDeepLinkRoute: AppRoute? = null,
    onDeepLinkConsumed: () -> Unit = {},
) {
    val navController = LocalNavController.current
    val startDestination: AppRoute =
        if (AuthManager.getAccessToken().isNullOrEmpty()) AppRoute.Login else AppRoute.Home
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    LaunchedEffect(navController) {
        AuthManager.logoutEvents.collect {
            navController.navigate(AppRoute.Login) {
                popUpTo(navController.graph.id) {
                    inclusive = true
                }
                launchSingleTop = true
            }
        }
    }
    LaunchedEffect(pendingDeepLinkRoute, currentBackStackEntry) {
        val target = pendingDeepLinkRoute ?: return@LaunchedEffect
        val isSignedIn = !AuthManager.getAccessToken().isNullOrEmpty()
        val isOnLogin = currentBackStackEntry?.destination?.hasRoute<AppRoute.Login>() == true
        if (isSignedIn && !isOnLogin) {
            navController.navigate(target) {
                launchSingleTop = true
            }
            onDeepLinkConsumed()
        }
    }
    NavHost(
        navController = navController,
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        startDestination = startDestination,
    ) {
        composable<AppRoute.Login> {
            LoginScreen()
        }
        composable<AppRoute.Home> { backStackEntry ->
            HomeScreen(currentBackStackEntry = backStackEntry)
        }
        composable<AppRoute.MyWorkList> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.MyWorkList>()
            MyWorkListScreen(
                isPullRequest = route.isPullRequest,
                initialFilter = route.initialFilter,
                currentBackStackEntry = backStackEntry,
                onNeedsParentRefresh = {
                    navController.parentBackStackEntry(backStackEntry)?.savedStateHandle?.set(
                        NavigationArgs.NEEDS_REFRESH,
                        true,
                    )
                },
            )
        }
        composable<AppRoute.ActivityFeed> {
            ActivityFeedScreen()
        }
        composable<AppRoute.Search> {
            SearchScreen()
        }
        composable<AppRoute.UserProfile> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.UserProfile>()
            UserProfileScreen(login = route.login)
        }
        composable<AppRoute.UserList> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.UserList>()
            UserListScreen(
                login = route.login,
                filter = route.filter,
                repoName = route.repoName,
            )
        }
        composable<AppRoute.RepoList> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.RepoList>()
            RepositoryListScreen(
                login = route.login,
                isStarred = route.isStarred,
                isOrg = route.isOrg,
                filter = route.filter,
                repoName = route.repoName,
            )
        }
        composable<AppRoute.RepoDetail> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.RepoDetail>()
            RepoDetailScreen(
                login = route.owner,
                repoName = route.repoName,
                rawPath = route.branch,
                currentBackStackEntry = backStackEntry,
            )
        }
        composable<AppRoute.PullRequests> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.PullRequests>()
            PullRequestListScreen(
                owner = route.owner,
                repoName = route.repoName,
                isPullRequest = route.isPullRequest,
                currentBackStackEntry = backStackEntry,
                onNeedsParentRefresh = {
                    navController.parentBackStackEntry(backStackEntry)?.savedStateHandle?.set(
                        NavigationArgs.NEEDS_REFRESH,
                        true,
                    )
                },
            )
        }
        composable<AppRoute.RepoTree> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.RepoTree>()
            RepoTreeScreen(
                login = route.owner,
                repoName = route.repoName,
                rawBranch = route.branch,
            )
        }
        composable<AppRoute.OrgList> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.OrgList>()
            OrgListScreen(login = route.login)
        }
        composable<AppRoute.OrgDetail> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.OrgDetail>()
            OrgDetailsScreen(login = route.login)
        }
        composable<AppRoute.CommitList> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.CommitList>()
            CommitListScreen(
                login = route.owner,
                branchName = route.branchName,
                repoName = route.repoName,
            )
        }
        composable<AppRoute.FileContent> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.FileContent>()
            FileContentScreen(
                fileName = route.fileName,
                owner = route.owner,
                repo = route.repoName,
                refPath = route.refPath,
                contentKey = route.contentKey,
            )
        }
        composable<AppRoute.IssuePrDetail> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.IssuePrDetail>()
            IssuePrDetailScreen(
                owner = route.owner,
                repo = route.repoName,
                number = route.number,
                isPullRequest = route.isPullRequest,
                currentBackStackEntry = backStackEntry,
                onNeedsParentRefresh = {
                    navController.parentBackStackEntry(backStackEntry)?.savedStateHandle?.set(
                        NavigationArgs.NEEDS_REFRESH,
                        true,
                    )
                },
            )
        }
        composable<AppRoute.PrChangedFiles> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.PrChangedFiles>()
            PrChangedFilesScreen(
                owner = route.owner,
                repo = route.repoName,
                number = route.number,
                commitSha = route.commitSha,
                commitTitle = route.commitTitle,
            )
        }
        composable<AppRoute.CreatePullRequest> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.CreatePullRequest>()
            CreatePullRequestScreen(
                owner = route.owner,
                repoName = route.repoName,
                initialHeadBranch = route.initialHeadBranch,
                initialLinkedIssueNumber = route.initialLinkedIssueNumber,
                onPullRequestCreated = {
                    navController.parentBackStackEntry(backStackEntry)?.savedStateHandle?.set(
                        NavigationArgs.NEEDS_REFRESH,
                        true,
                    )
                },
            )
        }
        composable<AppRoute.CreateIssue> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.CreateIssue>()
            CreateIssueScreen(
                owner = route.owner,
                repoName = route.repoName,
                onIssueCreated = {
                    navController
                        .parentBackStackEntry(backStackEntry)
                        ?.savedStateHandle
                        ?.set(NavigationArgs.NEEDS_REFRESH, true)
                },
            )
        }
        composable<AppRoute.Notifications> {
            NotificationScreen()
        }
    }
}
