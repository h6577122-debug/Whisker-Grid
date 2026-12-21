package com.example.data.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import com.unity3d.ads.metadata.MetaData
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * Production Unity Ads implementation behind [AdController].
 *
 * - Uses Game ID and placement IDs from [BuildConfig] (`UNITY_GAME_ID`,
 *   `UNITY_BANNER_PLACEMENT_ID`, `UNITY_INTERSTITIAL_PLACEMENT_ID`,
 *   `UNITY_REWARDED_PLACEMENT_ID`).
 * - Rewarded ads are restricted strictly to [AdPlacement.HINT_REWARDED].
 * - Enables test mode strictly in debug builds (`BuildConfig.UNITY_TEST_MODE`).
 * - Applies GDPR (`gdpr.consent`), CCPA (`privacy.consent`), and non-behavioral
 *   (`user.nonbehavioral`) metadata before initialization and on consent updates.
 * - Coalesces concurrent `preload()` requests per placement so on-demand `show()`
 *   awaits an in-flight load instead of falsely returning `NoFill`.
 * - Never blocks gameplay or throws on no-fill, offline, or test environments.
 */
class UnityAdsController(
    private val context: Context,
    val capper: FrequencyCapper,
    private val isPersonalizedAdsAllowed: () -> Boolean,
    private val isAdsRemoved: () -> Boolean = { false },
    private val gameId: String = BuildConfig.UNITY_GAME_ID,
    val bannerPlacementId: String = BuildConfig.UNITY_BANNER_PLACEMENT_ID,
    private val interstitialPlacementId: String = BuildConfig.UNITY_INTERSTITIAL_PLACEMENT_ID,
    private val rewardedPlacementId: String = BuildConfig.UNITY_REWARDED_PLACEMENT_ID,
    private val testMode: Boolean = BuildConfig.UNITY_TEST_MODE
) : AdController {

    private val initMutex = Mutex()

    @Volatile
    private var initialized: Boolean = false

    private val readyPlacements = ConcurrentHashMap<String, Boolean>()
    private val inFlightLoads = ConcurrentHashMap<String, CompletableDeferred<AdLoadState>>()

    override fun updatePrivacyConsent(personalizedAllowed: Boolean) {
        applyPrivacyMetadata(personalizedAllowed)
    }

    private fun applyPrivacyMetadata(personalizedAllowed: Boolean) {
        runCatching {
            MetaData(context).apply {
                set("gdpr.consent", personalizedAllowed)
                commit()
            }
            MetaData(context).apply {
                set("privacy.consent", personalizedAllowed)
                commit()
            }
            MetaData(context).apply {
                set("user.nonbehavioral", !personalizedAllowed)
                commit()
            }
        }.onFailure { err ->
            if (BuildConfig.DEBUG) Log.w(TAG, "Failed to commit Unity Ads privacy metadata: ${err.message}")
        }
    }

    private fun placementIdFor(placement: AdPlacement): String {
        return when (placement) {
            AdPlacement.LEVEL_COMPLETE_INTERSTITIAL,
            AdPlacement.LEVEL_RETRY_INTERSTITIAL -> interstitialPlacementId
            AdPlacement.HINT_REWARDED,
            AdPlacement.SECOND_CHANCE_REWARDED,
            AdPlacement.DAILY_BONUS_REWARDED -> rewardedPlacementId
        }
    }

    private fun isRewarded(placement: AdPlacement): Boolean = when (placement) {
        AdPlacement.HINT_REWARDED,
        AdPlacement.SECOND_CHANCE_REWARDED,
        AdPlacement.DAILY_BONUS_REWARDED -> true
        AdPlacement.LEVEL_COMPLETE_INTERSTITIAL,
        AdPlacement.LEVEL_RETRY_INTERSTITIAL -> false
    }

    override suspend fun awaitInitialized(): Boolean = ensureInitialized()

    private suspend fun ensureInitialized(): Boolean {
        if (gameId.isBlank()) return false
        if (initialized || runCatching { UnityAds.isInitialized }.getOrDefault(false)) {
            initialized = true
            return true
        }

        return initMutex.withLock {
            if (initialized || runCatching { UnityAds.isInitialized }.getOrDefault(false)) {
                initialized = true
                return@withLock true
            }

            applyPrivacyMetadata(isPersonalizedAdsAllowed())

            val result = CompletableDeferred<Boolean>()
            val started = withContext(Dispatchers.Main) {
                runCatching {
                    UnityAds.initialize(
                        context.applicationContext,
                        gameId,
                        testMode,
                        object : IUnityAdsInitializationListener {
                            override fun onInitializationComplete() {
                                initialized = true
                                result.complete(true)
                            }

                            override fun onInitializationFailed(
                                error: UnityAds.UnityAdsInitializationError?,
                                message: String?
                            ) {
                                if (BuildConfig.DEBUG) Log.w(TAG, "UnityAds init failed: $error - $message")
                                result.complete(false)
                            }
                        }
                    )
                }
            }
            if (started.isFailure) {
                if (BuildConfig.DEBUG) Log.w(TAG, "UnityAds.initialize threw: ${started.exceptionOrNull()?.message}")
                return@withLock false
            }

            withTimeoutOrNull(INIT_TIMEOUT_MS) { result.await() } ?: false
        }
    }

    override suspend fun preload(placement: AdPlacement): AdLoadState {
        if (!isRewarded(placement) && isAdsRemoved()) return AdLoadState.NO_FILL
        val placementId = placementIdFor(placement)
        if (placementId.isBlank() || !ensureInitialized()) return AdLoadState.NO_FILL
        if (readyPlacements[placementId] == true) return AdLoadState.READY

        // Coalesce concurrent loads: if a load is already in flight, await its outcome.
        val existing = inFlightLoads[placementId]
        if (existing != null) {
            return withTimeoutOrNull(LOAD_TIMEOUT_MS) { existing.await() } ?: AdLoadState.NO_FILL
        }

        val deferred = CompletableDeferred<AdLoadState>()
        val prior = inFlightLoads.putIfAbsent(placementId, deferred)
        if (prior != null) {
            return withTimeoutOrNull(LOAD_TIMEOUT_MS) { prior.await() } ?: AdLoadState.NO_FILL
        }

        applyPrivacyMetadata(isPersonalizedAdsAllowed())

        val started = withContext(Dispatchers.Main) {
            runCatching {
                UnityAds.load(
                    placementId,
                    object : IUnityAdsLoadListener {
                        override fun onUnityAdsAdLoaded(loadedId: String?) {
                            readyPlacements[placementId] = true
                            inFlightLoads.remove(placementId, deferred)
                            deferred.complete(AdLoadState.READY)
                        }

                        override fun onUnityAdsFailedToLoad(
                            failedId: String?,
                            error: UnityAds.UnityAdsLoadError?,
                            message: String?
                        ) {
                            if (BuildConfig.DEBUG) Log.w(TAG, "UnityAds load failed ($placementId): $error - $message")
                            readyPlacements[placementId] = false
                            inFlightLoads.remove(placementId, deferred)
                            deferred.complete(AdLoadState.NO_FILL)
                        }
                    }
                )
            }
        }
        if (started.isFailure) {
            readyPlacements[placementId] = false
            inFlightLoads.remove(placementId, deferred)
            deferred.complete(AdLoadState.NO_FILL)
            return AdLoadState.NO_FILL
        }

        val outcome = withTimeoutOrNull(LOAD_TIMEOUT_MS) { deferred.await() }
        if (outcome == null) {
            inFlightLoads.remove(placementId, deferred)
            deferred.complete(AdLoadState.NO_FILL)
            return AdLoadState.NO_FILL
        }
        return outcome
    }

    override suspend fun show(placement: AdPlacement, activity: Activity?): AdResult {
        if (!isRewarded(placement) && isAdsRemoved()) return AdResult.SkippedByCap
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            return AdResult.NoFill
        }
        val placementId = placementIdFor(placement)
        if (placementId.isBlank()) return AdResult.NoFill

        if (!ensureInitialized()) return AdResult.NoFill

        if (readyPlacements[placementId] != true) {
            val loaded = preload(placement)
            if (loaded != AdLoadState.READY) return AdResult.NoFill
        }

        readyPlacements[placementId] = false
        val rewarded = isRewarded(placement)

        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val showResult = runCatching {
                    UnityAds.show(
                        activity,
                        placementId,
                        UnityAdsShowOptions(),
                        object : IUnityAdsShowListener {
                            override fun onUnityAdsShowFailure(
                                failedId: String?,
                                error: UnityAds.UnityAdsShowError?,
                                message: String?
                            ) {
                                if (BuildConfig.DEBUG) Log.w(TAG, "UnityAds show failed ($placementId): $error - $message")
                                if (cont.isActive) cont.resume(AdResult.NoFill)
                            }

                            override fun onUnityAdsShowStart(startedId: String?) {
                                if (!rewarded) {
                                    capper.recordInterstitialShown()
                                }
                            }

                            override fun onUnityAdsShowClick(clickedId: String?) = Unit

                            override fun onUnityAdsShowComplete(
                                completedId: String?,
                                state: UnityAds.UnityAdsShowCompletionState?
                            ) {
                                if (!cont.isActive) return
                                if (rewarded) {
                                    if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) {
                                        cont.resume(AdResult.Rewarded)
                                    } else {
                                        cont.resume(AdResult.NoFill)
                                    }
                                } else {
                                    cont.resume(AdResult.Shown)
                                }
                            }
                        }
                    )
                }
                if (showResult.isFailure) {
                    if (BuildConfig.DEBUG) Log.w(TAG, "UnityAds.show threw: ${showResult.exceptionOrNull()?.message}")
                    if (cont.isActive) cont.resume(AdResult.NoFill)
                }
            }
        }
    }

    override fun isReady(placement: AdPlacement): Boolean {
        val placementId = placementIdFor(placement)
        return readyPlacements[placementId] == true
    }

    companion object {
        private const val TAG = "WhiskerUnityAds"
        private const val INIT_TIMEOUT_MS = 10_000L
        private const val LOAD_TIMEOUT_MS = 12_000L
    }
}
