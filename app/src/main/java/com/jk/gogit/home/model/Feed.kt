package com.jk.gogit.home.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * @author Jitendra Prajapati (jk2praj@gmail.com) on 02/03/2018 (MM/DD/YYYY )
 */

@Serializable
data class Feed(
    val id: String,
    val type: String,
    val actor: Actor,
    val repo: Repo,
    val payload: Payload? = null,
    val public: Boolean,
    @SerialName("created_at")
    val createdAt: String,
    val org: Org? = null,
) {
    @Serializable
    data class Payload(
        // val ref: Any,
        val action: String? = null,
        @SerialName(value = "ref_type")
        val refType: String? = null,
        @SerialName(value = "master_branch")
        val masterBranch: String? = null,
        val description: String? = null,
        @SerialName(value = "pusher_type")
        val pusherType: String? = null,
    )

    @Serializable
    data class Org(
        val id: Int,
        val login: String,
        @SerialName(value = "gravatar_id")
        val gravatarId: String,
        @SerialName(value = "avatar_url")
        val avatarUrl: String,
        val url: String,
    )

    @Serializable
    data class Actor(
        val id: Int,
        val login: String,
        val display_login: String,
        val gravatar_id: String,
        val url: String,
        val avatar_url: String,
    )

    @Serializable
    data class Repo(
        val id: Int,
        val name: String,
        val url: String,
    )

    fun getEventName(): String =
        when (type) {
            "CreateEvent" ->
                when (val refType = payload?.refType) {
                    null, "", "repository" -> "created a repository"
                    else -> "created a $refType"
                }

            "DeleteEvent" ->
                when (val refType = payload?.refType) {
                    null, "" -> "deleted a repository"
                    else -> "deleted a $refType"
                }

            "MemberEvent" ->
                "added a member to repository"

            "ReleaseEvent" ->
                "published a release"

            "ForkEvent" ->
                "forked a repository"

            "WatchEvent" ->
                if (!payload?.action.isNullOrBlank()) {
                    "${payload.action} watching a repository"
                } else {
                    "starred a repository"
                }

            "PushEvent" ->
                "pushed to a repository"

            "PullRequestEvent" ->
                "${payload?.action?.takeIf { it.isNotBlank() } ?: "updated"} a pull request"

            "PullRequestReviewEvent" ->
                "reviewed a pull request"

            "PullRequestReviewCommentEvent" ->
                "commented on a pull request review"

            "IssuesEvent" ->
                "${payload?.action?.takeIf { it.isNotBlank() } ?: "updated"} an issue"

            "IssueCommentEvent" ->
                "commented on an issue"

            "CommitCommentEvent" ->
                "commented on a commit"

            "PublicEvent" ->
                "made repository public"

            else -> {
                type
                    .removeSuffix("Event")
                    .replace(CAMEL_CASE_REGEX, "$1 $2")
                    .lowercase()
                    .ifBlank { type }
            }
        }

    private companion object {
        val CAMEL_CASE_REGEX = Regex("([a-z])([A-Z])")
    }
}
