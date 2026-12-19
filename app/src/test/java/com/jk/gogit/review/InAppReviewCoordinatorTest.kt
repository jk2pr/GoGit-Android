package com.jk.gogit.review

import android.content.SharedPreferences
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InAppReviewCoordinatorTest {
    @Test
    fun `does not prompt before reaching minimum sessions`() =
        runTest {
            val prefs = InMemorySharedPreferences()
            var launchCount = 0

            repeat(2) {
                val coordinator =
                    InAppReviewCoordinator(
                        preferences = prefs,
                        clock = { 1_000L },
                    )
                val prompted =
                    coordinator.recordEngagementAndPromptIfEligible {
                        launchCount++
                    }
                assertFalse(prompted)
            }

            assertEquals(2, prefs.getInt(InAppReviewCoordinator.KEY_SESSION_COUNT, 0))
            assertEquals(0, launchCount)
        }

    @Test
    fun `records at most one session per process`() =
        runTest {
            val prefs = InMemorySharedPreferences()
            var launchCount = 0
            val coordinator =
                InAppReviewCoordinator(
                    preferences = prefs,
                    clock = { 1_000L },
                    minSessions = 2,
                )

            assertFalse(coordinator.recordEngagementAndPromptIfEligible { launchCount++ })
            assertFalse(coordinator.recordEngagementAndPromptIfEligible { launchCount++ })

            assertEquals(1, prefs.getInt(InAppReviewCoordinator.KEY_SESSION_COUNT, 0))
            assertEquals(0, launchCount)
        }

    @Test
    fun `prompts on third session and suppresses during cooldown`() =
        runTest {
            val prefs = InMemorySharedPreferences()
            var nowMs = 10_000L
            var launchCount = 0

            repeat(2) {
                val coordinator =
                    InAppReviewCoordinator(
                        preferences = prefs,
                        clock = { nowMs },
                    )
                assertFalse(coordinator.recordEngagementAndPromptIfEligible { launchCount++ })
            }

            // 3rd session triggers prompt
            val thirdCoordinator =
                InAppReviewCoordinator(
                    preferences = prefs,
                    clock = { nowMs },
                )
            assertTrue(thirdCoordinator.recordEngagementAndPromptIfEligible { launchCount++ })
            assertEquals(1, launchCount)
            assertEquals(nowMs, prefs.getLong(InAppReviewCoordinator.KEY_LAST_PROMPTED_AT_MS, 0L))

            // 4th session within cooldown is suppressed
            nowMs += InAppReviewCoordinator.DEFAULT_COOLDOWN_MS - 1L
            val fourthCoordinator =
                InAppReviewCoordinator(
                    preferences = prefs,
                    clock = { nowMs },
                )
            assertFalse(fourthCoordinator.recordEngagementAndPromptIfEligible { launchCount++ })
            assertEquals(1, launchCount)

            // 5th session after cooldown expires prompts again
            nowMs += 2L
            val fifthCoordinator =
                InAppReviewCoordinator(
                    preferences = prefs,
                    clock = { nowMs },
                )
            assertTrue(fifthCoordinator.recordEngagementAndPromptIfEligible { launchCount++ })
            assertEquals(2, launchCount)
        }

    @Test
    fun `does not start cooldown when Play Store launch fails`() =
        runTest {
            val prefs = InMemorySharedPreferences()
            prefs.edit().putInt(InAppReviewCoordinator.KEY_SESSION_COUNT, 2).apply()
            val coordinator =
                InAppReviewCoordinator(
                    preferences = prefs,
                    clock = { 50_000L },
                )

            val prompted =
                coordinator.recordEngagementAndPromptIfEligible {
                    throw IllegalStateException("Play Store unavailable")
                }

            assertFalse(prompted)
            assertEquals(0L, prefs.getLong(InAppReviewCoordinator.KEY_LAST_PROMPTED_AT_MS, 0L))

            // Next session retries because cooldown was not recorded
            val retryCoordinator =
                InAppReviewCoordinator(
                    preferences = prefs,
                    clock = { 60_000L },
                )
            var launchCount = 0
            assertTrue(retryCoordinator.recordEngagementAndPromptIfEligible { launchCount++ })
            assertEquals(1, launchCount)
            assertEquals(60_000L, prefs.getLong(InAppReviewCoordinator.KEY_LAST_PROMPTED_AT_MS, 0L))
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
