package com.example.data.analytics

import android.util.Log
import com.example.BuildConfig

sealed interface AnalyticsEvent {
    val name: String
    fun params(): Map<String, Any>

    data class AppOpen(val firstOpen: Boolean, val consentAds: Boolean, val consentAnalytics: Boolean) : AnalyticsEvent {
        override val name = "app_open"
        override fun params() = mapOf(
            "first_open" to firstOpen,
            "consent_ads" to consentAds,
            "consent_analytics" to consentAnalytics
        )
    }

    data class TutorialStep(val step: Int, val completed: Boolean) : AnalyticsEvent {
        override val name = "tutorial_step"
        override fun params() = mapOf("step" to step, "completed" to completed)
    }

    data class LevelStart(val levelId: Long, val tier: Int, val mode: String, val size: Int, val cats: Int) : AnalyticsEvent {
        override val name = "level_start"
        override fun params() = mapOf(
            "level_id" to levelId, "tier" to tier, "mode" to mode, "board_size" to size, "cat_count" to cats
        )
    }

    data class LevelComplete(val levelId: Long, val tier: Int, val mode: String, val durationMs: Long, val mistakes: Int, val hints: Int, val paws: Int) : AnalyticsEvent {
        override val name = "level_complete"
        override fun params() = mapOf(
            "level_id" to levelId, "tier" to tier, "mode" to mode,
            "duration_ms" to durationMs, "mistakes" to mistakes, "hints" to hints, "paws" to paws
        )
    }

    data class LevelFail(val levelId: Long, val tier: Int, val mistakes: Int, val durationMs: Long, val nearWin: Boolean) : AnalyticsEvent {
        override val name = "level_fail"
        override fun params() = mapOf(
            "level_id" to levelId, "tier" to tier, "mistakes" to mistakes, "duration_ms" to durationMs, "near_win" to nearWin
        )
    }

    data class HintUsed(val levelId: Long, val source: String, val remaining: Int) : AnalyticsEvent {
        override val name = "hint_used"
        override fun params() = mapOf("level_id" to levelId, "source" to source, "remaining" to remaining)
    }

    data class RewardedAdStarted(val placement: String) : AnalyticsEvent {
        override val name = "rewarded_ad_started"
        override fun params() = mapOf("placement" to placement)
    }

    data class RewardedAdCompleted(val placement: String, val rewarded: Boolean) : AnalyticsEvent {
        override val name = "rewarded_ad_completed"
        override fun params() = mapOf("placement" to placement, "rewarded" to rewarded)
    }

    data class DailyChallengeStarted(val dateKey: String) : AnalyticsEvent {
        override val name = "daily_challenge_started"
        override fun params() = mapOf("date_key" to dateKey)
    }

    data class DailyChallengeCompleted(val dateKey: String, val streak: Int, val durationMs: Long) : AnalyticsEvent {
        override val name = "daily_challenge_completed"
        override fun params() = mapOf("date_key" to dateKey, "streak" to streak, "duration_ms" to durationMs)
    }

    data class DailyClaim(val streak: Int, val reward: Int, val doubled: Boolean) : AnalyticsEvent {
        override val name = "daily_claim"
        override fun params() = mapOf("streak" to streak, "reward" to reward, "doubled" to doubled)
    }

    data class SettingChanged(val setting: String, val value: String) : AnalyticsEvent {
        override val name = "setting_changed"
        override fun params() = mapOf("setting" to setting, "value" to value)
    }

    data class ConsentUpdated(val ads: Boolean, val analytics: Boolean, val source: String) : AnalyticsEvent {
        override val name = "consent_updated"
        override fun params() = mapOf("ads" to ads, "analytics" to analytics, "source" to source)
    }
}

interface Analytics {
    fun track(event: AnalyticsEvent)
}

class LocalAnalytics(
    private val isEnabled: () -> Boolean
) : Analytics {
    override fun track(event: AnalyticsEvent) {
        if (!isEnabled()) return
        if (BuildConfig.DEBUG) {
            Log.d("WhiskerAnalytics", "${event.name} -> ${event.params()}")
        }
    }
}
