package com.jk.gogit.navigation

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable
    data object Login : AppRoute

    @Serializable
    data object Home : AppRoute

    @Serializable
    data class MyWorkList(
        val isPullRequest: Boolean,
        val initialFilter: String = "",
    ) : AppRoute

    @Serializable
    data object ActivityFeed : AppRoute

    @Serializable
    data object Search : AppRoute

    @Serializable
    data class UserProfile(
        val login: String,
    ) : AppRoute

    @Serializable
    data class UserList(
        val login: String,
        val filter: String,
        val repoName: String = "",
    ) : AppRoute

    @Serializable
    data class RepoList(
        val login: String,
        val isStarred: Boolean = false,
        val isOrg: Boolean = false,
        val filter: String = "",
        val repoName: String = "",
    ) : AppRoute

    @Serializable
    data class RepoDetail(
        val owner: String,
        val repoName: String,
        val branch: String = "",
    ) : AppRoute

    @Serializable
    data class PullRequests(
        val owner: String,
        val repoName: String,
        val isPullRequest: Boolean,
    ) : AppRoute

    @Serializable
    data class IssuePrDetail(
        val owner: String,
        val repoName: String,
        val number: Int,
        val isPullRequest: Boolean,
    ) : AppRoute

    @Serializable
    data class CreatePullRequest(
        val owner: String,
        val repoName: String,
        val initialHeadBranch: String = "",
        val initialLinkedIssueNumber: Int = 0,
    ) : AppRoute

    @Serializable
    data class CreateIssue(
        val owner: String,
        val repoName: String,
    ) : AppRoute

    @Serializable
    data class PrChangedFiles(
        val owner: String,
        val repoName: String,
        val number: Int,
        val commitSha: String = "",
        val commitTitle: String = "",
    ) : AppRoute

    @Serializable
    data class RepoTree(
        val owner: String,
        val repoName: String,
        val branch: String = "HEAD",
    ) : AppRoute

    @Serializable
    data class CommitList(
        val owner: String,
        val repoName: String,
        val branchName: String = "",
    ) : AppRoute

    @Serializable
    data class OrgList(
        val login: String,
    ) : AppRoute

    @Serializable
    data class OrgDetail(
        val login: String,
    ) : AppRoute

    @Serializable
    data class FileContent(
        val fileName: String,
        val owner: String,
        val repoName: String,
        val refPath: String,
        val contentKey: String,
    ) : AppRoute

    @Serializable
    data object Notifications : AppRoute
}

fun NavController.parentBackStackEntry(entry: NavBackStackEntry): NavBackStackEntry? {
    val stack = currentBackStack.value
    val index = stack.indexOfFirst { it.id == entry.id }
    return if (index > 0) stack[index - 1] else null
}
