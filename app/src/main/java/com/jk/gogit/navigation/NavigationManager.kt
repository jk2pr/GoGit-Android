package com.jk.gogit.navigation
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.hoppers.networkmodule.AuthManager
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.home.HomeScreen
import com.jk.gogit.login.screen.LoginScreen
import com.jk.gogit.organisation.OrgListScreen
import com.jk.gogit.orgdetails.OrgDetailsScreen
import com.jk.gogit.profile.UserProfileScreen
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
fun Start() {
    NavHost(
        navController = LocalNavController.current,
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        startDestination = if (AuthManager.getAccessToken().isNullOrEmpty()) AppScreens.LOGIN.route else AppScreens.HOME.route,
    ) {
        composable(route = AppScreens.LOGIN.route) {
            LoginScreen()
        }
        composable(route = AppScreens.USERPROFILE.route) {
            UserProfileScreen()
        }
        composable(route = AppScreens.HOME.route) {
            HomeScreen()
        }
        composable(route = AppScreens.USERLIST.route) {
            UserListScreen()
        }
        composable(route = AppScreens.REPOLIST.route) {
            RepositoryListScreen()
        }
        composable(route = AppScreens.SEARCH.route) {
            SearchScreen()
        }
        composable(route = AppScreens.REPODETAIL.route) {
            RepoDetailScreen()
        }
        composable(route = AppScreens.PULLREQUESTS.route) {
            PullRequestListScreen()
        }
        composable(route = AppScreens.REPOTREESCREEN.route) {
            RepoTreeScreen()
        }
        composable(route = AppScreens.ORGLIST.route) {
            OrgListScreen()
        }
        composable(route = AppScreens.ORGDETAIL.route) {
            OrgDetailsScreen()
        }
        composable(route = AppScreens.COMMITLIST.route) {
            CommitListScreen()
        }
        composable(route = AppScreens.FILECONTENT.route) {
            FileContentScreen()
        }
        composable(route = AppScreens.ISSUEPRDETAIL.route) {
            IssuePrDetailScreen()
        }
        composable(route = AppScreens.PRCHANGEDFILES.route) {
            PrChangedFilesScreen()
        }
    }
}
