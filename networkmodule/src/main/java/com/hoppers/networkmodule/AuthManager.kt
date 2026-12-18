package com.hoppers.networkmodule

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LogoutReason {
    USER_REQUESTED,
    SESSION_EXPIRED,
}

object AuthManager {

    private var sharedPreferences: SharedPreferences? = null
    private var onLogout: ((LogoutReason) -> Unit) = { _ -> }

    private val _isAuthenticatedFlow = MutableStateFlow(false)
    val isAuthenticatedFlow: StateFlow<Boolean> = _isAuthenticatedFlow.asStateFlow()

    private val _logoutEvents = MutableSharedFlow<LogoutReason>(extraBufferCapacity = 4)
    val logoutEvents: SharedFlow<LogoutReason> = _logoutEvents.asSharedFlow()

    @Suppress("DEPRECATION")
    fun createEncryptedSharedPreferences(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "auth_encrypted_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            Log.e("AuthManager", "Failed to create EncryptedSharedPreferences, falling back to standard", e)
            context.getSharedPreferences("auth", Context.MODE_PRIVATE)
        }
    }

    fun initialize(
        sharedPreferences: SharedPreferences,
        onLogout: (LogoutReason) -> Unit = { _ -> },
    ) {
        this.onLogout = onLogout
        AuthManager.sharedPreferences = sharedPreferences
        _isAuthenticatedFlow.value = !getAccessToken().isNullOrBlank()
    }

    fun saveAccessToken(token: String, avatarUrl: String, login: String) {
        sharedPreferences?.edit {
            putString("access_token", token)
                .putString("avatarUrl", avatarUrl)
                .putString("login", login)
        }
        _isAuthenticatedFlow.value = token.isNotBlank()
    }

    fun getAccessToken(): String? = sharedPreferences?.getString("access_token", null)

    fun getLogin(): String? = sharedPreferences?.getString("login", null)

    fun getAvatarUrl(): String? = sharedPreferences?.getString("avatarUrl", null)

    fun logout(reason: LogoutReason = LogoutReason.USER_REQUESTED) {
        val shouldNotify =
            synchronized(this) {
                val hadSession = !getAccessToken().isNullOrBlank() || _isAuthenticatedFlow.value
                sharedPreferences?.edit { clear() }
                _isAuthenticatedFlow.value = false
                hadSession || reason == LogoutReason.USER_REQUESTED
            }
        if (shouldNotify) {
            onLogout.invoke(reason)
            _logoutEvents.tryEmit(reason)
        }
    }
}