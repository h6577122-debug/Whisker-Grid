package com.example.data.ads

import android.app.Activity

enum class AdPlacement {
    LEVEL_COMPLETE_INTERSTITIAL,
    LEVEL_RETRY_INTERSTITIAL,
    HINT_REWARDED,
    SECOND_CHANCE_REWARDED,
    DAILY_BONUS_REWARDED
}

enum class AdLoadState { READY, LOADING, NO_FILL }

sealed interface AdResult {
    data object Shown : AdResult
    data object Rewarded : AdResult
    data object SkippedByCap : AdResult
    data object NoFill : AdResult
}

interface AdController {
    suspend fun awaitInitialized(): Boolean = true
    suspend fun preload(placement: AdPlacement): AdLoadState
    suspend fun show(placement: AdPlacement, activity: Activity? = null): AdResult
    fun isReady(placement: AdPlacement): Boolean
    fun updatePrivacyConsent(personalizedAllowed: Boolean) {}
}

/**
 * Injectable clock for deterministic unit testing of frequency caps.
 */
fun interface Clock {
    fun nowMs(): Long

    companion object {
        val SYSTEM: Clock = Clock { System.currentTimeMillis() }
    }
}

/**
 * Enforces all monetization frequency caps and family-safe ads-only rules.
 * All `canShow*` methods are pure — state mutation happens only in `record*`.
 */
class FrequencyCapper(
    private val minInterstitialGapMs: Long = 45_000L,
    private val maxInterstitialsPerSession: Int = 8,
    private val firstAdAfterLevel: Int = 2,
    private val interstitialEveryNLevels: Int = 2,
    private val retryFailsBeforeInterstitial: Int = 2,
    private val clock: Clock = Clock.SYSTEM,
    private val isAdsRemoved: () -> Boolean = { false }
) {
    private var lastInterstitialShownAtMs: Long = 0L
    private var sessionInterstitialsShown: Int = 0
    private var failsSinceRetryInterstitial: Int = 0

    fun canShowLevelCompleteInterstitial(
        totalLevelsWon: Int,
        levelsSinceLastInterstitial: Int,
        isZenMode: Boolean,
        nowMs: Long = clock.nowMs(),
        adsRemoved: Boolean = false
    ): Boolean {
        if (adsRemoved || isAdsRemoved() || isZenMode) return false
        if (totalLevelsWon < firstAdAfterLevel) return false
        if (levelsSinceLastInterstitial < interstitialEveryNLevels) return false
        if (sessionInterstitialsShown >= maxInterstitialsPerSession) return false
        if (lastInterstitialShownAtMs > 0L && nowMs - lastInterstitialShownAtMs < minInterstitialGapMs) {
            return false
        }
        return true
    }

    /**
     * Records a level failure / retry attempt. Separated from [canShowRetryInterstitial]
     * so querying cap eligibility has zero side effects.
     */
    fun recordFail() {
        failsSinceRetryInterstitial++
    }

    fun canShowRetryInterstitial(
        totalLevelsWon: Int,
        isZenMode: Boolean = false,
        nowMs: Long = clock.nowMs(),
        adsRemoved: Boolean = false
    ): Boolean {
        if (adsRemoved || isAdsRemoved() || isZenMode || totalLevelsWon < firstAdAfterLevel) return false
        if (failsSinceRetryInterstitial < retryFailsBeforeInterstitial) return false
        if (sessionInterstitialsShown >= maxInterstitialsPerSession) return false
        if (lastInterstitialShownAtMs > 0L && nowMs - lastInterstitialShownAtMs < minInterstitialGapMs) {
            return false
        }
        return true
    }

    fun recordInterstitialShown(nowMs: Long = clock.nowMs()) {
        lastInterstitialShownAtMs = nowMs
        sessionInterstitialsShown++
        failsSinceRetryInterstitial = 0
    }

    fun resetSession() {
        lastInterstitialShownAtMs = 0L
        sessionInterstitialsShown = 0
        failsSinceRetryInterstitial = 0
    }
}

/**
 * Deterministic test double for unit tests only. Never wired into production DI.
 */
class FakeAdController(
    val capper: FrequencyCapper = FrequencyCapper(),
    var nextRewardResult: AdResult = AdResult.Rewarded,
    var nextInterstitialResult: AdResult = AdResult.Shown,
    var ready: Boolean = true
) : AdController {
    val shownPlacements = mutableListOf<AdPlacement>()
    val preloadedPlacements = mutableListOf<AdPlacement>()

    override suspend fun preload(placement: AdPlacement): AdLoadState {
        preloadedPlacements.add(placement)
        return if (ready) AdLoadState.READY else AdLoadState.NO_FILL
    }

    override suspend fun show(placement: AdPlacement, activity: Activity?): AdResult {
        shownPlacements.add(placement)
        return when (placement) {
            AdPlacement.LEVEL_COMPLETE_INTERSTITIAL,
            AdPlacement.LEVEL_RETRY_INTERSTITIAL -> {
                if (nextInterstitialResult == AdResult.Shown) {
                    capper.recordInterstitialShown()
                }
                nextInterstitialResult
            }
            AdPlacement.HINT_REWARDED,
            AdPlacement.SECOND_CHANCE_REWARDED,
            AdPlacement.DAILY_BONUS_REWARDED -> nextRewardResult
        }
    }

    override fun isReady(placement: AdPlacement): Boolean = ready
}
