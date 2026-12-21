package com.jk.gogit.navigation

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object GitHubUrlParser {
    private val ALLOWED_HOSTS = setOf("github.com", "www.github.com")
    private val ALLOWED_SCHEMES = setOf("http", "https")

    private val RESERVED_TOP_LEVEL_PATHS =
        setOf(
            "about",
            "advisories",
            "apps",
            "codespaces",
            "collections",
            "contact",
            "customer-stories",
            "dashboard",
            "enterprise",
            "events",
            "explore",
            "features",
            "gist",
            "integrations",
            "issues",
            "join",
            "login",
            "logout",
            "marketplace",
            "new",
            "notifications",
            "organizations",
            "orgs",
            "pricing",
            "privacy",
            "pulls",
            "readme",
            "resources",
            "search",
            "security",
            "settings",
            "signup",
            "site",
            "solutions",
            "sponsors",
            "stars",
            "team",
            "terms",
            "topics",
            "trending",
        )

    private val GITHUB_URL_REGEX =
        Regex("""https?://(?:www\.)?github\.com/[^\s<>"{}|\\^`\[\]]+""", RegexOption.IGNORE_CASE)

    fun extractGitHubUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        return GITHUB_URL_REGEX
            .find(text)
            ?.value
            ?.trimEnd('.', ',', ';', ')', ']')
    }

    fun parse(rawUrl: String?): AppRoute? {
        val candidate = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val uri = runCatching { URI(candidate) }.getOrNull() ?: return null

        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (scheme !in ALLOWED_SCHEMES || host !in ALLOWED_HOSTS) return null

        val rawPath = uri.rawPath.orEmpty()
        val segments =
            rawPath
                .split('/')
                .filter { it.isNotBlank() }
                .map { decodeSegment(it) }

        if (segments.isEmpty()) return null

        val owner = segments[0]
        if (owner.lowercase() in RESERVED_TOP_LEVEL_PATHS) return null

        if (segments.size == 1) {
            return AppRoute.UserProfile(login = owner)
        }

        val repo = segments[1].removeSuffix(".git")
        if (repo.isBlank()) return null

        if (segments.size == 2) {
            return AppRoute.RepoDetail(owner = owner, repoName = repo)
        }

        return when (segments[2].lowercase()) {
            "issues" -> parseIssues(owner, repo, segments)
            "pull" -> parsePull(owner, repo, segments)
            "pulls" -> AppRoute.PullRequests(owner = owner, repoName = repo, isPullRequest = true)
            "tree" -> parseTree(owner, repo, segments)
            "commits" -> parseCommits(owner, repo, segments)
            "blob" -> parseBlob(owner, repo, segments)
            else -> null
        }
    }

    private fun parseIssues(
        owner: String,
        repo: String,
        segments: List<String>,
    ): AppRoute? {
        if (segments.size == 3) {
            return AppRoute.PullRequests(owner = owner, repoName = repo, isPullRequest = false)
        }
        val number = segments[3].toIntOrNull()?.takeIf { it > 0 } ?: return null
        return AppRoute.IssuePrDetail(
            owner = owner,
            repoName = repo,
            number = number,
            isPullRequest = false,
        )
    }

    private fun parsePull(
        owner: String,
        repo: String,
        segments: List<String>,
    ): AppRoute? {
        if (segments.size < 4) return null
        val number = segments[3].toIntOrNull()?.takeIf { it > 0 } ?: return null
        return AppRoute.IssuePrDetail(
            owner = owner,
            repoName = repo,
            number = number,
            isPullRequest = true,
        )
    }

    private fun parseTree(
        owner: String,
        repo: String,
        segments: List<String>,
    ): AppRoute {
        val branch = segments.getOrNull(3).orEmpty().ifBlank { "HEAD" }
        return AppRoute.RepoTree(owner = owner, repoName = repo, branch = branch)
    }

    private fun parseCommits(
        owner: String,
        repo: String,
        segments: List<String>,
    ): AppRoute {
        val branch = segments.getOrNull(3).orEmpty()
        return AppRoute.CommitList(owner = owner, repoName = repo, branchName = branch)
    }

    private fun parseBlob(
        owner: String,
        repo: String,
        segments: List<String>,
    ): AppRoute? {
        if (segments.size < 5) return null
        val branch = segments[3]
        val pathSegments = segments.subList(4, segments.size)
        val fullPath = pathSegments.joinToString("/")
        val fileName = pathSegments.last()
        return AppRoute.FileContent(
            fileName = fileName,
            owner = owner,
            repoName = repo,
            refPath = "$branch:$fullPath",
            contentKey = "$owner/$repo/$branch/$fullPath",
        )
    }

    private fun decodeSegment(segment: String): String =
        runCatching {
            URLDecoder.decode(segment, StandardCharsets.UTF_8.name())
        }.getOrDefault(segment)
}
