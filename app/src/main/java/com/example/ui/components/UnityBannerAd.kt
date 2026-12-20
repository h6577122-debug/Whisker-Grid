@file:Suppress("DEPRECATION")

package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.BuildConfig
import com.unity3d.services.banners.BannerErrorInfo
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize

private const val BANNER_TAG = "WhiskerUnityBanner"

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Renders a standard 320x50 Unity Ads banner placement (`BP_Banner_Android`).
 *
 * - Waits for [awaitSdkInitialized] so privacy metadata is always committed first.
 * - Collapses cleanly when offline, unfilled, or blank placement ID.
 * - Destroys the underlying [BannerView] on dispose to avoid leaks.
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
    var bannerViewRef by remember { mutableStateOf<BannerView?>(null) }

    LaunchedEffect(placementId) {
        if (placementId.isNotBlank() && activity != null) {
            sdkReady = awaitSdkInitialized()
        }
    }

    DisposableEffect(sdkReady, placementId) {
        val currentActivity = activity
        if (!sdkReady || placementId.isBlank() || currentActivity == null) {
            return@DisposableEffect onDispose {}
        }

        val banner = runCatching {
            BannerView(currentActivity, placementId, UnityBannerSize(320, 50)).apply {
                listener = object : BannerView.IListener {
                    override fun onBannerLoaded(bannerAdView: BannerView?) {
                        Log.d(BANNER_TAG, "Banner loaded: $placementId")
                        currentActivity.runOnUiThread { bannerLoaded = true }
                    }

                    override fun onBannerFailedToLoad(
                        bannerAdView: BannerView?,
                        errorInfo: BannerErrorInfo?
                    ) {
                        Log.w(BANNER_TAG, "Banner failed ($placementId): ${errorInfo?.errorMessage}")
                        currentActivity.runOnUiThread { bannerLoaded = false }
                    }

                    override fun onBannerClick(bannerAdView: BannerView?) = Unit

                    override fun onBannerShown(bannerAdView: BannerView?) {
                        currentActivity.runOnUiThread { bannerLoaded = true }
                    }

                    @Deprecated("Deprecated in Unity Ads SDK")
                    override fun onBannerLeftApplication(bannerAdView: BannerView?) = Unit
                }
                load()
            }
        }.onFailure { err ->
            Log.w(BANNER_TAG, "BannerView init failed: ${err.message}")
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

    AnimatedVisibility(
        visible = bannerLoaded && bannerViewRef != null,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .testTag("unity_banner_ad"),
            contentAlignment = Alignment.Center
        ) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.align(Alignment.TopCenter)
            )
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                    }
                },
                update = { container ->
                    val currentBanner = bannerViewRef ?: return@AndroidView
                    if (currentBanner.parent !== container) {
                        (currentBanner.parent as? ViewGroup)?.removeView(currentBanner)
                        container.removeAllViews()
                        container.addView(
                            currentBanner,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                Gravity.CENTER
                            )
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
