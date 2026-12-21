package com.jk.gogit.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GitHubUrlParserTest {
    @Test
    fun parse_repoUrl_returnsRepoDetail() {
        val route = GitHubUrlParser.parse("https://github.com/jk2pr/GoGit-Android")
        assertEquals(
            AppRoute.RepoDetail(owner = "jk2pr", repoName = "GoGit-Android"),
            route,
        )
    }

    @Test
    fun parse_repoUrlWithGitSuffixAndQuery_stripsSuffixAndQuery() {
        val route = GitHubUrlParser.parse("https://www.github.com/jk2pr/GoGit-Android.git?tab=readme#top")
        assertEquals(
            AppRoute.RepoDetail(owner = "jk2pr", repoName = "GoGit-Android"),
            route,
        )
    }

    @Test
    fun parse_issueDetailUrl_returnsIssueRoute() {
        val route = GitHubUrlParser.parse("https://github.com/jk2pr/GoGit-Android/issues/42")
        assertEquals(
            AppRoute.IssuePrDetail(
                owner = "jk2pr",
                repoName = "GoGit-Android",
                number = 42,
                isPullRequest = false,
            ),
            route,
        )
    }

    @Test
    fun parse_pullRequestUrl_returnsPrRoute() {
        val route = GitHubUrlParser.parse("https://github.com/jk2pr/GoGit-Android/pull/54/files")
        assertEquals(
            AppRoute.IssuePrDetail(
                owner = "jk2pr",
                repoName = "GoGit-Android",
                number = 54,
                isPullRequest = true,
            ),
            route,
        )
    }

    @Test
    fun parse_issuesAndPullsLists_returnListRoutes() {
        assertEquals(
            AppRoute.PullRequests(owner = "jk2pr", repoName = "GoGit-Android", isPullRequest = false),
            GitHubUrlParser.parse("https://github.com/jk2pr/GoGit-Android/issues"),
        )
        assertEquals(
            AppRoute.PullRequests(owner = "jk2pr", repoName = "GoGit-Android", isPullRequest = true),
            GitHubUrlParser.parse("https://github.com/jk2pr/GoGit-Android/pulls"),
        )
    }

    @Test
    fun parse_blobUrl_returnsFileContentRoute() {
        val route =
            GitHubUrlParser.parse(
                "https://github.com/jk2pr/GoGit-Android/blob/master/app/build.gradle.kts",
            )
        assertEquals(
            AppRoute.FileContent(
                fileName = "build.gradle.kts",
                owner = "jk2pr",
                repoName = "GoGit-Android",
                refPath = "master:app/build.gradle.kts",
                contentKey = "jk2pr/GoGit-Android/master/app/build.gradle.kts",
            ),
            route,
        )
    }

    @Test
    fun parse_treeAndCommitsUrls_returnExpectedRoutes() {
        assertEquals(
            AppRoute.RepoTree(owner = "jk2pr", repoName = "GoGit-Android", branch = "master"),
            GitHubUrlParser.parse("https://github.com/jk2pr/GoGit-Android/tree/master"),
        )
        assertEquals(
            AppRoute.CommitList(owner = "jk2pr", repoName = "GoGit-Android", branchName = "master"),
            GitHubUrlParser.parse("https://github.com/jk2pr/GoGit-Android/commits/master"),
        )
        assertEquals(
            AppRoute.CommitList(owner = "jk2pr", repoName = "GoGit-Android", branchName = ""),
            GitHubUrlParser.parse("https://github.com/jk2pr/GoGit-Android/commits"),
        )
    }

    @Test
    fun parse_userProfileUrl_returnsUserProfileRoute() {
        assertEquals(
            AppRoute.UserProfile(login = "hopperslab"),
            GitHubUrlParser.parse("https://github.com/hopperslab"),
        )
    }

    @Test
    fun parse_nonGitHubAndReservedUrls_returnNull() {
        assertNull(GitHubUrlParser.parse("https://example.com/jk2pr/GoGit-Android"))
        assertNull(GitHubUrlParser.parse("https://github.com/settings/profile"))
        assertNull(GitHubUrlParser.parse("https://github.com/login"))
        assertNull(GitHubUrlParser.parse("https://github.com/"))
        assertNull(GitHubUrlParser.parse("ftp://github.com/jk2pr/GoGit-Android"))
        assertNull(GitHubUrlParser.parse(null))
    }

    @Test
    fun extractGitHubUrl_findsFirstUrlInSharedText() {
        val text = "Check out this repo: https://github.com/jk2pr/GoGit-Android/pull/54."
        assertEquals(
            "https://github.com/jk2pr/GoGit-Android/pull/54",
            GitHubUrlParser.extractGitHubUrl(text),
        )
        assertNull(GitHubUrlParser.extractGitHubUrl("No link here"))
    }
}
