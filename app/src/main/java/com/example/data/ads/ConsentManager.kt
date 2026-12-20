package com.example.data.ads

import android.app.Activity
import android.content.Context
import android.os.Bundle
import com.google.ads.mediation.admob.AdMobAdapter
import com.google.android.gms.ads.AdRequest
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

    /**
     * Requests updated consent info from UMP and displays the consent form if required.
     * Fails closed safely when offline or when running in tests.
     */
    fun gatherConsent(
        activity: Activity,
        onComplete: (canRequestAds: Boolean, errorMessage: String?) -> Unit
    ) {
        val info = consentInformation
        if (info == null) {
            _canRequestAds.value = false
            onComplete(false, "Consent service unavailable")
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
        runCatching {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
                val allowed = info?.canRequestAds() ?: false
                _canRequestAds.value = allowed
                _privacyOptionsRequired.value =
                    info?.privacyOptionsRequirementStatus ==
                        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                onDismissed(allowed, formError?.message)
            }
        }.onFailure { err ->
            onDismissed(_canRequestAds.value, err.message)
        }
    }

    /**
     * Builds an [AdRequest] that enforces non-personalized ads unless [personalizedAllowed] is true.
     */
    fun buildAdRequest(personalizedAllowed: Boolean): AdRequest {
        val builder = AdRequest.Builder()
        if (!personalizedAllowed) {
            val extras = Bundle().apply {
                putString("npa", "1")
            }
            builder.addNetworkExtrasBundle(AdMobAdapter::class.java, extras)
        }
        return builder.build()
    }
}
