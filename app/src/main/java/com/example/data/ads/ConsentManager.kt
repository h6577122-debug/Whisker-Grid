package com.example.data.ads

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Wraps Google User Messaging Platform (UMP) for GDPR / CCPA consent (W5).
 * Defaults strictly to non-personalized / off until consent is explicitly obtained.
 */
class ConsentManager(private val context: Context) {

    private val consentInformation: ConsentInformation? =
        runCatching { UserMessagingPlatform.getConsentInformation(context) }.getOrNull()

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    val isUmpConfigured: Boolean
        get() = hasAdMobAppId()

    fun isPersonalizedAdsAllowed(consentAdsToggle: Boolean): Boolean {
        return if (isUmpConfigured) {
            consentAdsToggle && _canRequestAds.value
        } else {
            consentAdsToggle
        }
    }

    private fun hasAdMobAppId(): Boolean {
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

    /**
     * Requests updated consent info from UMP and displays the consent form if required.
     * Fails closed safely when offline, when using Unity Ads without AdMob, or in tests.
     */
    fun gatherConsent(
        activity: Activity,
        onComplete: (canRequestAds: Boolean, errorMessage: String?) -> Unit
    ) {
        val info = consentInformation
        if (info == null || !hasAdMobAppId()) {
            _canRequestAds.value = false
            onComplete(false, null)
            return
        }

        val params = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)
            .build()

        runCatching {
            info.requestConsentInfoUpdate(
                activity,
                params,
                {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { loadAndShowError ->
                        _privacyOptionsRequired.value =
                            info.privacyOptionsRequirementStatus ==
                                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                        val allowed = info.canRequestAds()
                        _canRequestAds.value = allowed
                        onComplete(allowed, loadAndShowError?.message)
                    }
                },
                { requestError ->
                    _canRequestAds.value = info.canRequestAds()
                    _privacyOptionsRequired.value =
                        info.privacyOptionsRequirementStatus ==
                            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                    onComplete(_canRequestAds.value, requestError.message)
                }
            )
        }.onFailure { err ->
            _canRequestAds.value = false
            onComplete(false, err.message)
        }
    }

    /**
     * Opens the UMP privacy options dialog from Settings so players can update or withdraw consent.
     */
    fun showPrivacyOptionsForm(
        activity: Activity,
        onDismissed: (canRequestAds: Boolean, errorMessage: String?) -> Unit
    ) {
        val info = consentInformation
        if (info == null || !hasAdMobAppId()) {
            onDismissed(false, "Privacy options unavailable")
            return
        }
        runCatching {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
                val allowed = info.canRequestAds()
                _canRequestAds.value = allowed
                _privacyOptionsRequired.value =
                    info.privacyOptionsRequirementStatus ==
                        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                onDismissed(allowed, formError?.message)
            }
        }.onFailure { err ->
            onDismissed(_canRequestAds.value, err.message)
        }
    }
}
