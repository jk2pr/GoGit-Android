package com.hoppers.networkmodule

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.core.content.edit

object AuthManager {

    private lateinit var sharedPreferences: SharedPreferences
    private var onLogout: (() -> Unit) = { }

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
        onLogout: () -> Unit
    ) {
        this.onLogout = onLogout
        AuthManager.sharedPreferences = sharedPreferences
    }

    fun saveAccessToken(token: String, avatarUrl: String, login: String) {
        sharedPreferences.edit {
            putString("access_token", token)
                .putString("avatarUrl", avatarUrl)
                .putString("login", login)
        }
    }

    fun getAccessToken(): String? {
        return sharedPreferences.getString("access_token", null)
    }

    fun getLogin(): String? {
        return sharedPreferences.getString("login", null)
    }

    fun getAvatarUrl(): String? {
        return sharedPreferences.getString("avatarUrl", null)
    }

    fun logout() = onLogout.invoke()

}