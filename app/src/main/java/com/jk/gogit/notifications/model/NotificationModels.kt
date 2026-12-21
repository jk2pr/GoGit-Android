package com.jk.gogit.notifications.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NotificationSubject(
    val title: String = "",
    val url: String? = null,
    @SerialName("latest_comment_url")
    val latestCommentUrl: String? = null,
    val type: String = "",
)

@Serializable
data class NotificationOwner(
    val login: String = "",
    @SerialName("avatar_url")
    val avatarUrl: String? = null,
)

@Serializable
data class NotificationRepository(
    val id: Long = 0,
    val name: String = "",
    @SerialName("full_name")
    val fullName: String = "",
    val owner: NotificationOwner = NotificationOwner(),
    val private: Boolean = false,
    @SerialName("html_url")
    val htmlUrl: String? = null,
)

@Serializable
data class NotificationItem(
    val id: String = "",
    val repository: NotificationRepository = NotificationRepository(),
    val subject: NotificationSubject = NotificationSubject(),
    val reason: String = "",
    val unread: Boolean = false,
    @SerialName("updated_at")
    val updatedAt: String = "",
    @SerialName("last_read_at")
    val lastReadAt: String? = null,
    val url: String? = null,
) {
    val repoOwner: String
        get() = repository.owner.login.ifBlank { repository.fullName.substringBefore('/', "") }

    val repoName: String
        get() = repository.name.ifBlank { repository.fullName.substringAfter('/', "") }

    val targetNumber: Int?
        get() {
            val targetUrl = subject.url ?: return null
            return targetUrl.split('/').lastOrNull()?.toIntOrNull()
        }
}

enum class NotificationFilter(
    val label: String,
) {
    UNREAD("Unread"),
    PARTICIPATING("Participating"),
    ALL("All"),
}
