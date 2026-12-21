@file:Suppress("DEPRECATION")

package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.BuildConfig
import com.unity3d.services.banners.BannerErrorInfo
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val BANNER_TAG = "WhiskerUnityBanner"
private const val MAX_BANNER_RETRIES = 2
private const val BANNER_RETRY_DELAY_MS = 5_000L

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Renders a standard 320x50 Unity Ads banner placement (`BP_Banner_Android`).
 *
 * - Waits for [awaitSdkInitialized] so privacy metadata is always committed first.
 * - Mounts [BannerView] immediately inside the window hierarchy with exact 320x50dp bounds
 *   so WebView/ad rendering completes reliably once loaded, while remaining invisible (1dp)
 *   until `onBannerLoaded` fires.
 * - Retries up to [MAX_BANNER_RETRIES] times on transient load failures and destroys on dispose.
 */
@Composable
fun UnityBannerAd(
    awaitSdkInitialized: suspend () -> Boolean,
    placementId: String = BuildConfig.UNITY_BANNER_PLACEMENT_ID,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var sdkReady by remember { mutableStateOf(false) }
    var bannerLoaded by remember { mutableStateOf(false) }
    var bannerFailed by remember { mutableStateOf(false) }
    var retryCount by remember { mutableIntStateOf(0) }
    var bannerViewRef by remember { mutableStateOf<BannerView?>(null) }

    LaunchedEffect(placementId) {
        if (placementId.isNotBlank() && activity != null) {
            sdkReady = awaitSdkInitialized()
        }
    }

    LaunchedEffect(bannerFailed, retryCount, sdkReady) {
        if (sdkReady && bannerFailed && !bannerLoaded && retryCount < MAX_BANNER_RETRIES) {
            delay(BANNER_RETRY_DELAY_MS)
            bannerFailed = false
            retryCount += 1
        }
    }

    DisposableEffect(sdkReady, placementId, retryCount) {
        val currentActivity = activity
        if (!sdkReady || placementId.isBlank() || currentActivity == null) {
            return@DisposableEffect onDispose {}
        }

        bannerLoaded = false
        bannerFailed = false

        val banner = runCatching {
            BannerView(currentActivity, placementId, UnityBannerSize(320, 50)).apply {
                listener = object : BannerView.IListener {
                    override fun onBannerLoaded(bannerAdView: BannerView?) {
                        if (BuildConfig.DEBUG) Log.d(BANNER_TAG, "Banner loaded: $placementId")
                        currentActivity.runOnUiThread {
                            if (bannerViewRef === bannerAdView) {
                                bannerFailed = false
                                bannerLoaded = true
                            }
                        }
                    }

                    override fun onBannerFailedToLoad(
                        bannerAdView: BannerView?,
                        errorInfo: BannerErrorInfo?
                    ) {
                        if (BuildConfig.DEBUG) Log.w(BANNER_TAG, "Banner failed ($placementId): ${errorInfo?.errorMessage}")
                        currentActivity.runOnUiThread {
                            if (bannerViewRef === bannerAdView) {
                                bannerLoaded = false
                                bannerFailed = true
                            }
                        }
                    }

                    override fun onBannerClick(bannerAdView: BannerView?) = Unit

                    override fun onBannerShown(bannerAdView: BannerView?) {
                        currentActivity.runOnUiThread {
                            if (bannerViewRef === bannerAdView) {
                                bannerFailed = false
                                bannerLoaded = true
                            }
                        }
                    }

                    @Deprecated("Deprecated in Unity Ads SDK")
                    override fun onBannerLeftApplication(bannerAdView: BannerView?) = Unit
                }
                load()
            }
        }.onFailure { err ->
            if (BuildConfig.DEBUG) Log.w(BANNER_TAG, "BannerView init failed: ${err.message}")
            bannerFailed = true
        }.getOrNull()

        bannerViewRef = banner

        onDispose {
            runCatching { banner?.destroy() }
            if (bannerViewRef === banner) {
                bannerViewRef = null
            }
            bannerLoaded = false
        }
    }

    val currentBanner = bannerViewRef
    if (currentBanner != null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(if (bannerLoaded) 51.dp else 1.dp)
                .alpha(if (bannerLoaded) 1f else 0f)
                .clipToBounds()
                .background(MaterialTheme.colorScheme.surface)
                .testTag("unity_banner_ad"),
            contentAlignment = Alignment.Center
        ) {
            if (bannerLoaded) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { container ->
                    val bannerView = bannerViewRef ?: return@AndroidView
                    if (bannerView.parent !== container) {
                        (bannerView.parent as? ViewGroup)?.removeView(bannerView)
                        container.removeAllViews()
                        val dm = container.resources.displayMetrics
                        val widthPx = TypedValue.applyDimension(
                            TypedValue.COMPLEX_UNIT_DIP, 320f, dm
                        ).roundToInt()
                        val heightPx = TypedValue.applyDimension(
                            TypedValue.COMPLEX_UNIT_DIP, 50f, dm
                        ).roundToInt()
                        container.addView(
                            bannerView,
                            FrameLayout.LayoutParams(widthPx, heightPx, Gravity.CENTER)
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            )
        }
    }
}
