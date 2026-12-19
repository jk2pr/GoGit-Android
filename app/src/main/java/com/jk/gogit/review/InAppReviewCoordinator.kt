package com.jk.gogit.review

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.CancellationException

interface ReviewPromptLauncher {
    suspend fun launch(activity: Activity)
}

class PlayStoreReviewPromptLauncher : ReviewPromptLauncher {
    override suspend fun launch(activity: Activity) {
        val manager = ReviewManagerFactory.create(activity)
        val reviewInfo = manager.requestReview()
        manager.launchReview(activity, reviewInfo)
    }
}

class InAppReviewCoordinator(
    private val preferences: SharedPreferences,
    private val launcher: ReviewPromptLauncher = PlayStoreReviewPromptLauncher(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val minSessions: Int = DEFAULT_MIN_SESSIONS,
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS,
) {
    private var hasRecordedSessionInProcess = false

    suspend fun recordEngagementAndPromptIfEligible(activity: Activity): Boolean =
        recordEngagementAndPromptIfEligible {
            launcher.launch(activity)
        }

    internal suspend fun recordEngagementAndPromptIfEligible(launchAction: suspend () -> Unit): Boolean {
        if (hasRecordedSessionInProcess) {
            return false
        }
        hasRecordedSessionInProcess = true

        val updatedSessions = preferences.getInt(KEY_SESSION_COUNT, 0) + 1
        preferences.edit {
            putInt(KEY_SESSION_COUNT, updatedSessions)
        }

        if (updatedSessions < minSessions) {
            return false
        }

        val nowMs = clock()
        val lastPromptedAtMs = preferences.getLong(KEY_LAST_PROMPTED_AT_MS, 0L)
        if (lastPromptedAtMs > 0L && (nowMs - lastPromptedAtMs) < cooldownMs) {
            return false
        }

        return try {
            launchAction()
            preferences.edit {
                putLong(KEY_LAST_PROMPTED_AT_MS, nowMs)
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            false
        }
    }

    companion object {
        const val PREFS_NAME = "gogit_in_app_review"
        const val KEY_SESSION_COUNT = "session_count"
        const val KEY_LAST_PROMPTED_AT_MS = "last_prompted_at_ms"
        const val DEFAULT_MIN_SESSIONS = 3
        const val DEFAULT_COOLDOWN_MS = 60L * 24L * 60L * 60L * 1000L

        fun createDefault(context: Context): InAppReviewCoordinator {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return InAppReviewCoordinator(preferences = prefs)
        }
    }
}
