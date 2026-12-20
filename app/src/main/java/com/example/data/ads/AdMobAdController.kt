package com.example.data.ads

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * Production Google AdMob implementation behind [AdController] (W3).
 *
 * - Enforces family-safe max ad content rating (`G`).
 * - Respects UMP consent and [isPersonalizedAdsAllowed] (`npa=1` when off).
 * - Never blocks gameplay or throws on no-fill / offline / missing release IDs.
 * - Uses official Google test ad unit IDs strictly in debug builds (via BuildConfig).
 */
class AdMobAdController(
    private val context: Context,
    private val consentManager: ConsentManager,
    val capper: FrequencyCapper,
    private val isPersonalizedAdsAllowed: () -> Boolean,
    private val interstitialUnitId: String = BuildConfig.ADMOB_INTERSTITIAL_ID,
    private val rewardedUnitId: String = BuildConfig.ADMOB_REWARDED_ID
) : AdController {

    private val initialized = AtomicBoolean(false)

    @Volatile
    private var cachedInterstitial: InterstitialAd? = null

    @Volatile
    private var cachedRewarded: RewardedAd? = null

    @Volatile
    private var interstitialLoading: Boolean = false

    @Volatile
    private var rewardedLoading: Boolean = false

    private fun hasValidAppId(): Boolean {
        return runCatching {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getApplicationInfo(
                    context.packageName,
                    PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getApplicationInfo(
                    context.packageName,
                    PackageManager.GET_META_DATA
                )
            }
            val appId = appInfo.metaData?.getString("com.google.android.gms.ads.APPLICATION_ID").orEmpty()
            appId.startsWith("ca-app-pub-") && appId.contains("~")
        }.getOrDefault(false)
    }

    private fun ensureInitialized(): Boolean {
        if (!hasValidAppId()) return false
        if (initialized.compareAndSet(false, true)) {
            runCatching {
                val requestConfig = RequestConfiguration.Builder()
                    .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                    .build()
                MobileAds.setRequestConfiguration(requestConfig)
                MobileAds.initialize(context)
            }.onFailure { err ->
                Log.w(TAG, "MobileAds.initialize failed: ${err.message}")
                initialized.set(false)
                return false
            }
        }
        return true
    }

    override suspend fun preload(placement: AdPlacement): AdLoadState {
        return when (placement) {
            AdPlacement.LEVEL_COMPLETE_INTERSTITIAL,
            AdPlacement.LEVEL_RETRY_INTERSTITIAL -> preloadInterstitial()
            AdPlacement.HINT_REWARDED -> preloadRewarded()
        }
    }

    override suspend fun show(placement: AdPlacement, activity: Activity?): AdResult {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            return AdResult.NoFill
        }
        if (!ensureInitialized()) return AdResult.NoFill

        return when (placement) {
            AdPlacement.LEVEL_COMPLETE_INTERSTITIAL,
            AdPlacement.LEVEL_RETRY_INTERSTITIAL -> showInterstitial(activity)
            AdPlacement.HINT_REWARDED -> showRewarded(activity)
        }
    }

    override fun isReady(placement: AdPlacement): Boolean {
        return when (placement) {
            AdPlacement.LEVEL_COMPLETE_INTERSTITIAL,
            AdPlacement.LEVEL_RETRY_INTERSTITIAL -> cachedInterstitial != null
            AdPlacement.HINT_REWARDED -> cachedRewarded != null
        }
    }

    private suspend fun preloadInterstitial(): AdLoadState {
        if (interstitialUnitId.isBlank() || !ensureInitialized()) return AdLoadState.NO_FILL
        if (cachedInterstitial != null) return AdLoadState.READY
        if (interstitialLoading) return AdLoadState.LOADING
        interstitialLoading = true

        val request = consentManager.buildAdRequest(isPersonalizedAdsAllowed())
        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                InterstitialAd.load(
                    context,
                    interstitialUnitId,
                    request,
                    object : InterstitialAdLoadCallback() {
                        override fun onAdLoaded(ad: InterstitialAd) {
                            cachedInterstitial = ad
                            interstitialLoading = false
                            if (cont.isActive) cont.resume(AdLoadState.READY)
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            cachedInterstitial = null
                            interstitialLoading = false
                            if (cont.isActive) cont.resume(AdLoadState.NO_FILL)
                        }
                    }
                )
            }
        }
    }

    private suspend fun preloadRewarded(): AdLoadState {
        if (rewardedUnitId.isBlank() || !ensureInitialized()) return AdLoadState.NO_FILL
        if (cachedRewarded != null) return AdLoadState.READY
        if (rewardedLoading) return AdLoadState.LOADING
        rewardedLoading = true

        val request = consentManager.buildAdRequest(isPersonalizedAdsAllowed())
        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                RewardedAd.load(
                    context,
                    rewardedUnitId,
                    request,
                    object : RewardedAdLoadCallback() {
                        override fun onAdLoaded(ad: RewardedAd) {
                            cachedRewarded = ad
                            rewardedLoading = false
                            if (cont.isActive) cont.resume(AdLoadState.READY)
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            cachedRewarded = null
                            rewardedLoading = false
                            if (cont.isActive) cont.resume(AdLoadState.NO_FILL)
                        }
                    }
                )
            }
        }
    }

    private suspend fun showInterstitial(activity: Activity): AdResult {
        val ad = cachedInterstitial ?: return AdResult.NoFill
        cachedInterstitial = null

        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdShowedFullScreenContent() {
                        capper.recordInterstitialShown()
                    }

                    override fun onAdDismissedFullScreenContent() {
                        if (cont.isActive) cont.resume(AdResult.Shown)
                    }

                    override fun onAdFailedToShowFullScreenContent(error: AdError) {
                        if (cont.isActive) cont.resume(AdResult.NoFill)
                    }
                }
                runCatching { ad.show(activity) }.onFailure {
                    if (cont.isActive) cont.resume(AdResult.NoFill)
                }
            }
        }
    }

    private suspend fun showRewarded(activity: Activity): AdResult {
        val ad = cachedRewarded ?: return AdResult.NoFill
        cachedRewarded = null

        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                var earned = false
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        if (cont.isActive) {
                            cont.resume(if (earned) AdResult.Rewarded else AdResult.NoFill)
                        }
                    }

                    override fun onAdFailedToShowFullScreenContent(error: AdError) {
                        if (cont.isActive) cont.resume(AdResult.NoFill)
                    }
                }
                runCatching {
                    ad.show(activity) {
                        earned = true
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(AdResult.NoFill)
                }
            }
        }
    }

    companion object {
        private const val TAG = "WhiskerAds"
    }
}
