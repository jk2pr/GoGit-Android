package com.jk.gogit.notifications

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
private data class TokenRegistrationRequest(
    val username: String,
    val fcmToken: String,
)

object FcmTokenRegistrar {
    private const val RENDER_BACKEND_URL =
        "https://gogit-webhook-server.onrender.com/register-token"

    private var lastRegisteredUserToken: String? = null

    fun registerToken(
        client: HttpClient,
        username: String,
    ) {
        if (username.isBlank()) return

        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (!task.isSuccessful) {
                Log.w("FcmTokenRegistrar", "Fetching FCM registration token failed", task.exception)
                return@addOnCompleteListener
            }

            val token = task.result ?: return@addOnCompleteListener
            val key = "$username:$token"
            if (lastRegisteredUserToken == key) return@addOnCompleteListener
            lastRegisteredUserToken = key

            Log.d("FcmTokenRegistrar", "Retrieved FCM Token for $username")

            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    client.post {
                        url(RENDER_BACKEND_URL)
                        contentType(ContentType.Application.Json)
                        setBody(TokenRegistrationRequest(username = username, fcmToken = token))
                    }
                }.onSuccess { response ->
                    Log.d("FcmTokenRegistrar", "Registered FCM token on Render server (${response.status})")
                }.onFailure { e ->
                    lastRegisteredUserToken = null
                    Log.e("FcmTokenRegistrar", "Failed to register FCM token on Render server", e)
                }
            }
        }
    }
}
