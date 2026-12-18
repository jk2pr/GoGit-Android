package com.hoppers.networkmodule.network

import android.util.Log
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.network.okHttpClient
import com.hoppers.networkmodule.AuthManager
import com.hoppers.networkmodule.BuildConfig
import com.hoppers.networkmodule.LogoutReason
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.authProvider
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.observer.ResponseObserver
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

private const val TIME_OUT = 60_000
private const val GRAPHQL_TIMEOUT_SECONDS = 30L


val loggingInterceptor = HttpLoggingInterceptor().apply {
    redactHeader("Authorization")
    level = if (BuildConfig.DEBUG) {
        HttpLoggingInterceptor.Level.BODY
    } else {
        HttpLoggingInterceptor.Level.NONE
    }
}
val apolloClient = ApolloClient.Builder()
    .serverUrl("https://api.github.com/graphql")
    .okHttpClient(
        OkHttpClient.Builder()
            .connectTimeout(GRAPHQL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(GRAPHQL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(GRAPHQL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor(AuthorizationInterceptor())
            .addInterceptor(loggingInterceptor)
            .build()
    )
    .build()


class AuthorizationInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val requestBuilder = chain.request().newBuilder()
        val token = AuthManager.getAccessToken()
        if (!token.isNullOrBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer $token")
        }
        val response = chain.proceed(requestBuilder.build())
        if (response.code == 401 && !token.isNullOrBlank()) {
            AuthManager.logout(LogoutReason.SESSION_EXPIRED)
        }
        return response
    }

}

val ktorHttpClient = HttpClient(Android) {
    followRedirects = false
    engine {
        connectTimeout = TIME_OUT
        socketTimeout = TIME_OUT
    }
    install(Auth) {
        bearer {
            loadTokens {
                val token = AuthManager.getAccessToken()
                if (!token.isNullOrBlank()) {
                    BearerTokens(token, "")
                } else {
                    null
                }
            }
            sendWithoutRequest { request ->
                request.url.host == "api.github.com"
            }
        }
    }
    defaultRequest {
        url("https://api.github.com/")
    }
    install(ContentNegotiation) {
        json(
            Json {
                prettyPrint = true
                isLenient = true
                ignoreUnknownKeys = true
            }
        )


    }
    if (BuildConfig.DEBUG) {
        install(Logging) {
            logger = object : Logger {
                override fun log(message: String) {
                    Log.v("Logger Ktor =>", message)
                }
            }
            level = LogLevel.BODY
            sanitizeHeader { header -> header.equals(HttpHeaders.Authorization, ignoreCase = true) }
        }
    }

    install(ResponseObserver) {
        onResponse { response ->
            if (BuildConfig.DEBUG) {
                Log.d("HTTP status:", "${response.status.value}")
            }
            if (response.status.value == 401 && !AuthManager.getAccessToken().isNullOrBlank()) {
                AuthManager.logout(LogoutReason.SESSION_EXPIRED)
            }
        }
    }

    install(DefaultRequest) {
        header(HttpHeaders.ContentType, ContentType.Application.Json)
    }
}

fun clearCachedAuthTokens() {
    ktorHttpClient.authProvider<BearerAuthProvider>()?.clearToken()
}
