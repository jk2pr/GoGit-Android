package com.jk.gogit.notifications.services

import com.jk.gogit.notifications.model.NotificationItem
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.put
import io.ktor.client.request.url

class NotificationExecutor(
    private val client: HttpClient,
) {
    suspend fun getNotifications(
        all: Boolean = false,
        participating: Boolean = false,
        page: Int = 1,
        perPage: Int = 50,
    ): List<NotificationItem> =
        client
            .get {
                url("notifications")
                parameter("all", all)
                parameter("participating", participating)
                parameter("page", page)
                parameter("per_page", perPage)
            }.body()

    suspend fun markThreadAsRead(threadId: String): Boolean {
        val response =
            client.patch {
                url("notifications/threads/$threadId")
            }
        return response.status.value in 200..299
    }

    suspend fun markAllAsRead(): Boolean {
        val response =
            client.put {
                url("notifications")
            }
        return response.status.value in 200..299
    }
}
