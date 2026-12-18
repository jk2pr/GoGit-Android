package com.jk.gogit.login

import android.content.SharedPreferences
import app.cash.turbine.test
import com.hoppers.networkmodule.AuthManager
import com.hoppers.networkmodule.LogoutReason
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthManagerTest {
    @After
    fun tearDown() {
        AuthManager.initialize(InMemorySharedPreferences())
    }

    @Test
    fun `initialize reflects existing access token state`() {
        val prefs = InMemorySharedPreferences()
        AuthManager.initialize(prefs)
        assertFalse(AuthManager.isAuthenticatedFlow.value)

        prefs.edit().putString("access_token", "gho_existing").apply()
        AuthManager.initialize(prefs)
        assertTrue(AuthManager.isAuthenticatedFlow.value)
    }

    @Test
    fun `saveAccessToken stores credentials and marks session authenticated`() {
        val prefs = InMemorySharedPreferences()
        AuthManager.initialize(prefs)

        AuthManager.saveAccessToken(
            token = "gho_token_123",
            avatarUrl = "https://avatars.githubusercontent.com/u/1?v=4",
            login = "jk2pr",
        )

        assertTrue(AuthManager.isAuthenticatedFlow.value)
        assertEquals("gho_token_123", AuthManager.getAccessToken())
        assertEquals("jk2pr", AuthManager.getLogin())
        assertEquals("https://avatars.githubusercontent.com/u/1?v=4", AuthManager.getAvatarUrl())
    }

    @Test
    fun `logout user requested clears credentials invokes callback and emits event`() =
        runTest {
            val prefs = InMemorySharedPreferences()
            val reasons = mutableListOf<LogoutReason>()
            AuthManager.initialize(prefs) { reason ->
                reasons += reason
            }
            AuthManager.saveAccessToken(
                token = "gho_token_123",
                avatarUrl = "https://avatars.githubusercontent.com/u/1?v=4",
                login = "jk2pr",
            )

            AuthManager.logoutEvents.test {
                AuthManager.logout(LogoutReason.USER_REQUESTED)

                assertEquals(LogoutReason.USER_REQUESTED, awaitItem())
            }

            assertFalse(AuthManager.isAuthenticatedFlow.value)
            assertNull(AuthManager.getAccessToken())
            assertNull(AuthManager.getLogin())
            assertNull(AuthManager.getAvatarUrl())
            assertEquals(listOf(LogoutReason.USER_REQUESTED), reasons)
        }

    @Test
    fun `logout session expired is deduplicated once session is cleared`() =
        runTest {
            val prefs = InMemorySharedPreferences()
            val reasons = mutableListOf<LogoutReason>()
            AuthManager.initialize(prefs) { reason ->
                reasons += reason
            }
            AuthManager.saveAccessToken(
                token = "gho_token_123",
                avatarUrl = "https://avatars.githubusercontent.com/u/1?v=4",
                login = "jk2pr",
            )

            AuthManager.logoutEvents.test {
                AuthManager.logout(LogoutReason.SESSION_EXPIRED)
                AuthManager.logout(LogoutReason.SESSION_EXPIRED)

                assertEquals(LogoutReason.SESSION_EXPIRED, awaitItem())
                expectNoEvents()
            }

            assertEquals(listOf(LogoutReason.SESSION_EXPIRED), reasons)
            assertFalse(AuthManager.isAuthenticatedFlow.value)
        }

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = linkedMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = data.toMutableMap()

        override fun getString(
            key: String?,
            defValue: String?,
        ): String? = data[key] as? String ?: defValue

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(
            key: String?,
            defValues: MutableSet<String>?,
        ): MutableSet<String>? = (data[key] as? Set<String>)?.toMutableSet() ?: defValues

        override fun getInt(
            key: String?,
            defValue: Int,
        ): Int = data[key] as? Int ?: defValue

        override fun getLong(
            key: String?,
            defValue: Long,
        ): Long = data[key] as? Long ?: defValue

        override fun getFloat(
            key: String?,
            defValue: Float,
        ): Float = data[key] as? Float ?: defValue

        override fun getBoolean(
            key: String?,
            defValue: Boolean,
        ): Boolean = data[key] as? Boolean ?: defValue

        override fun contains(key: String?): Boolean = data.containsKey(key)

        override fun edit(): SharedPreferences.Editor = Editor(data)

        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

        private class Editor(
            private val backing: MutableMap<String, Any?>,
        ) : SharedPreferences.Editor {
            private val updates = linkedMapOf<String, Any?>()
            private var clearRequested = false

            override fun putString(
                key: String?,
                value: String?,
            ): SharedPreferences.Editor =
                apply {
                    if (key != null) updates[key] = value
                }

            override fun putStringSet(
                key: String?,
                values: MutableSet<String>?,
            ): SharedPreferences.Editor =
                apply {
                    if (key != null) updates[key] = values?.toSet()
                }

            override fun putInt(
                key: String?,
                value: Int,
            ): SharedPreferences.Editor =
                apply {
                    if (key != null) updates[key] = value
                }

            override fun putLong(
                key: String?,
                value: Long,
            ): SharedPreferences.Editor =
                apply {
                    if (key != null) updates[key] = value
                }

            override fun putFloat(
                key: String?,
                value: Float,
            ): SharedPreferences.Editor =
                apply {
                    if (key != null) updates[key] = value
                }

            override fun putBoolean(
                key: String?,
                value: Boolean,
            ): SharedPreferences.Editor =
                apply {
                    if (key != null) updates[key] = value
                }

            override fun remove(key: String?): SharedPreferences.Editor =
                apply {
                    if (key != null) updates[key] = null
                }

            override fun clear(): SharedPreferences.Editor =
                apply {
                    clearRequested = true
                }

            override fun commit(): Boolean {
                apply()
                return true
            }

            override fun apply() {
                if (clearRequested) {
                    backing.clear()
                }
                updates.forEach { (key, value) ->
                    if (value == null) backing.remove(key) else backing[key] = value
                }
            }
        }
    }
}
