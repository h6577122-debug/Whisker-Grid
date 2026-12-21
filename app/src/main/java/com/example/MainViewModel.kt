package com.example

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.common.CampaignCatalog
import com.example.core.common.LocaleHelper
import com.example.core.model.AvatarFrame
import com.example.core.model.CatSkin
import com.example.core.model.CatSticker
import com.example.core.model.DailyState
import com.example.core.model.PlayerProfile
import com.example.core.model.SettingsState
import com.example.data.ads.AdEntitlementState
import com.example.data.ads.AdPlacement
import com.example.data.ads.AdResult
import com.example.data.analytics.AnalyticsEvent
import com.example.data.stats.LevelStatEntity
import com.example.di.AppContainer
import com.example.feature.game.GameViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ToastMessage {
    data class Res(val resId: Int, val arg: String? = null, val intArg: Int? = null) : ToastMessage
}

class MainViewModel(
    private val container: AppContainer
) : ViewModel() {

    val settings: StateFlow<SettingsState> = container.preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsState())

    val profile: StateFlow<PlayerProfile> = container.preferences.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerProfile())

    val daily: StateFlow<DailyState> = container.preferences.dailyFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            DailyState(
                utcDateKey = CampaignCatalog.utcDateKey(),
                levelSeed = CampaignCatalog.seedForDaily(CampaignCatalog.utcDateKey()),
                attemptsUsed = 0,
                completedToday = false,
                bonusClaimedToday = false,
                currentStreak = 0,
                bestStreak = 0,
                streakRepairUsedThisWeek = false,
                recentCompletedDays = emptySet()
            )
        )

    val adEntitlementState: StateFlow<AdEntitlementState> = container.adEntitlementManager.state

    val avgWinDurationMs: StateFlow<Long> = container.statsRepository.averageWinDurationMs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val recentStats: StateFlow<List<LevelStatEntity>> = container.statsRepository.recentStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hasSavedGame: StateFlow<Boolean> = container.preferences.hasSavedGameFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val settingsLoaded: StateFlow<Boolean> = container.settingsLoaded

    private val _dailyAdLoading = MutableStateFlow(false)
    val dailyAdLoading: StateFlow<Boolean> = _dailyAdLoading.asStateFlow()

    val privacyOptionsRequired: StateFlow<Boolean> = container.consentManager.privacyOptionsRequired

    private val _toastMessage = MutableSharedFlow<ToastMessage>(extraBufferCapacity = 4)
    val toastMessage = _toastMessage.asSharedFlow()

    init {
        viewModelScope.launch {
            container.preferences.ensureInstallId()
            val firstOpen = container.preferences.consumeFirstOpenFlag()
            val s = container.preferences.settingsFlow.first()
            container.reminderScheduler.sync(s.notificationsEnabled)
            container.analytics.track(
                AnalyticsEvent.AppOpen(
                    firstOpen = firstOpen,
                    consentAds = s.consentAds,
                    consentAnalytics = s.consentAnalytics
                )
            )
            // Pre-warm first 3 upcoming levels off main thread
            val next = container.preferences.profileFlow.first().nextUnlockedLevel
            container.levelRepository.prewarmCampaign(next, count = 3)
        }
    }

    suspend fun awaitAdsInitialized(): Boolean = container.adController.awaitInitialized()

    fun gatherInitialConsent(activity: Activity) {
        // Initialize with saved non-personalized/personalized preference immediately so banner/rewarded/interstitial load promptly
        viewModelScope.launch {
            val savedSettings = container.preferences.settingsFlow.first()
            container.adController.updatePrivacyConsent(
                container.consentManager.isPersonalizedAdsAllowed(savedSettings.consentAds)
            )
            if (container.adController.awaitInitialized()) {
                container.adController.preload(AdPlacement.HINT_REWARDED)
                container.adController.preload(AdPlacement.LEVEL_COMPLETE_INTERSTITIAL)
            }
        }
        container.consentManager.gatherConsent(activity) { _, _ ->
            val personalized = container.consentManager.isPersonalizedAdsAllowed(settings.value.consentAds)
            container.adController.updatePrivacyConsent(personalized)
            viewModelScope.launch {
                container.adController.preload(AdPlacement.HINT_REWARDED)
                container.adController.preload(AdPlacement.LEVEL_COMPLETE_INTERSTITIAL)
            }
        }
    }

    fun showPrivacyOptions(activity: Activity) {
        if (!container.consentManager.isUmpConfigured) {
            _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_privacy_unavailable))
            return
        }
        container.consentManager.showPrivacyOptionsForm(activity) { allowed, errorMessage ->
            if (errorMessage != null && !privacyOptionsRequired.value) {
                _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_privacy_unavailable))
            } else {
                _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_privacy_updated))
            }
            val effectiveConsent = container.consentManager.isPersonalizedAdsAllowed(settings.value.consentAds)
            container.adController.updatePrivacyConsent(effectiveConsent)
            if (!allowed) {
                viewModelScope.launch {
                    container.preferences.updateSettings { it.copy(consentAds = false) }
                }
            }
        }
    }

    fun updateSettings(transform: (SettingsState) -> SettingsState) {
        viewModelScope.launch {
            container.preferences.updateSettings(transform)
            val updated = container.preferences.settingsFlow.first()
            container.adController.updatePrivacyConsent(
                container.consentManager.isPersonalizedAdsAllowed(updated.consentAds)
            )
            container.reminderScheduler.sync(updated.notificationsEnabled)
            container.feedback.syncMusicPlayback()
            container.analytics.track(AnalyticsEvent.SettingChanged("preferences", "updated"))
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        updateSettings { it.copy(notificationsEnabled = enabled) }
        if (enabled) {
            _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_notifications_enabled))
        }
    }

    fun setPreferredLanguage(activity: Activity?, tag: String) {
        val normalized = LocaleHelper.normalizeTag(tag)
        viewModelScope.launch {
            container.preferences.updateSettings { it.copy(preferredLanguage = normalized) }
            if (activity != null) {
                val changed = LocaleHelper.applyLanguage(activity, normalized)
                if (changed && android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
                    activity.recreate()
                }
            }
        }
    }

    fun resetInstallId() {
        viewModelScope.launch {
            container.preferences.resetInstallId()
            _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_install_id_reset))
        }
    }

    fun claimDoubleDailyYarn(activity: Activity, bonusAmount: Int = 20) {
        if (_dailyAdLoading.value) return
        viewModelScope.launch {
            _dailyAdLoading.value = true
            container.analytics.track(AnalyticsEvent.RewardedAdStarted(AdPlacement.DAILY_BONUS_REWARDED.name))
            val result = try {
                container.adController.show(AdPlacement.DAILY_BONUS_REWARDED, activity)
            } finally {
                _dailyAdLoading.value = false
            }
            val rewarded = result == AdResult.Rewarded
            container.analytics.track(
                AnalyticsEvent.RewardedAdCompleted(AdPlacement.DAILY_BONUS_REWARDED.name, rewarded)
            )
            if (rewarded) {
                val claimed = container.preferences.claimDailyBonusYarn(bonusAmount)
                if (claimed) {
                    container.feedback.onWin()
                    val currentDaily = container.preferences.dailyFlow.first()
                    container.analytics.track(AnalyticsEvent.DailyClaim(currentDaily.currentStreak, bonusAmount, doubled = true))
                    _toastMessage.tryEmit(ToastMessage.Res(R.string.daily_bonus_toast, intArg = bonusAmount))
                }
            } else {
                _toastMessage.tryEmit(ToastMessage.Res(R.string.daily_ad_unavailable_toast))
            }
        }
    }

    fun repairDailyStreakWithAd(activity: Activity) {
        if (_dailyAdLoading.value) return
        viewModelScope.launch {
            _dailyAdLoading.value = true
            container.analytics.track(AnalyticsEvent.RewardedAdStarted(AdPlacement.DAILY_BONUS_REWARDED.name))
            val result = try {
                container.adController.show(AdPlacement.DAILY_BONUS_REWARDED, activity)
            } finally {
                _dailyAdLoading.value = false
            }
            val rewarded = result == AdResult.Rewarded
            container.analytics.track(
                AnalyticsEvent.RewardedAdCompleted(AdPlacement.DAILY_BONUS_REWARDED.name, rewarded)
            )
            if (rewarded) {
                val repaired = container.preferences.repairDailyStreak()
                if (repaired) {
                    container.feedback.onRevive()
                    _toastMessage.tryEmit(ToastMessage.Res(R.string.daily_streak_repaired_toast))
                }
            } else {
                _toastMessage.tryEmit(ToastMessage.Res(R.string.daily_ad_unavailable_toast))
            }
        }
    }

    fun buildDailyShareText(context: Context, dailyState: DailyState): String {
        val puzzleNumber = CampaignCatalog.dailyPuzzleNumber(dailyState.utcDateKey)
        val statusIcon = if (dailyState.completedToday) "✅" else "🐾"
        return context.getString(
            R.string.daily_share_text,
            puzzleNumber,
            statusIcon,
            dailyState.currentStreak,
            dailyState.utcDateKey
        )
    }

    fun buyOrEquipSkin(skin: CatSkin) {
        viewModelScope.launch {
            val ok = container.preferences.buyOrEquipSkin(skin)
            if (ok) {
                container.feedback.onFlag(true)
                _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_equipped, arg = skin.title))
            } else {
                _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_need_more_yarn, arg = skin.title))
            }
        }
    }

    fun selectOrBuySticker(sticker: CatSticker) {
        viewModelScope.launch {
            val (ok, newlyUnlocked) = container.preferences.buyOrEquipSticker(sticker)
            if (ok) {
                if (newlyUnlocked) {
                    container.feedback.onWin()
                    _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_unlocked_sticker, arg = sticker.title))
                } else {
                    container.feedback.onFlag(true)
                    _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_equipped, arg = sticker.title))
                }
            } else {
                _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_need_more_yarn, arg = sticker.title))
            }
        }
    }

    fun selectOrBuyFrame(frame: AvatarFrame) {
        viewModelScope.launch {
            val (ok, newlyUnlocked) = container.preferences.buyOrEquipFrame(frame)
            if (ok) {
                if (newlyUnlocked) {
                    container.feedback.onHint()
                    _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_unlocked_frame, arg = frame.title))
                } else {
                    container.feedback.onFlag(true)
                    _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_equipped, arg = frame.title))
                }
            } else {
                _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_need_more_yarn, arg = frame.title))
            }
        }
    }

    fun updateProfileIdentity(displayName: String, playerTitle: String) {
        viewModelScope.launch {
            container.preferences.updateProfileIdentity(displayName, playerTitle)
            container.feedback.onFlag(true)
        }
    }

    fun buyHintPack() {
        viewModelScope.launch {
            val ok = container.preferences.buyHintPack(costYarn = 35, hintsGranted = 3)
            if (ok) container.feedback.onHint()
            _toastMessage.tryEmit(
                ToastMessage.Res(if (ok) R.string.toast_hints_added else R.string.toast_not_enough_yarn)
            )
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return when {
                modelClass.isAssignableFrom(MainViewModel::class.java) -> MainViewModel(container) as T
                modelClass.isAssignableFrom(GameViewModel::class.java) -> GameViewModel(container) as T
                else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
