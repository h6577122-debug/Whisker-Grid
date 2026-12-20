package com.example

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.common.CampaignCatalog
import com.example.core.model.AvatarFrame
import com.example.core.model.CatSkin
import com.example.core.model.CatSticker
import com.example.core.model.DailyState
import com.example.core.model.PlayerProfile
import com.example.core.model.SettingsState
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

    val avgWinDurationMs: StateFlow<Long> = container.statsRepository.averageWinDurationMs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val recentStats: StateFlow<List<LevelStatEntity>> = container.statsRepository.recentStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _hasSavedGame = MutableStateFlow(false)
    val hasSavedGame: StateFlow<Boolean> = _hasSavedGame.asStateFlow()

    val privacyOptionsRequired: StateFlow<Boolean> = container.consentManager.privacyOptionsRequired

    private val _toastMessage = MutableSharedFlow<ToastMessage>(extraBufferCapacity = 4)
    val toastMessage = _toastMessage.asSharedFlow()

    init {
        viewModelScope.launch {
            container.preferences.ensureInstallId()
            val firstOpen = container.preferences.consumeFirstOpenFlag()
            refreshSavedGameFlag()
            val s = container.preferences.settingsFlow.first()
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
        // Initialize with default non-personalized consent immediately so banner/rewarded/interstitial load promptly
        viewModelScope.launch {
            container.adController.updatePrivacyConsent(false)
            if (container.adController.awaitInitialized()) {
                container.adController.preload(AdPlacement.HINT_REWARDED)
                container.adController.preload(AdPlacement.LEVEL_COMPLETE_INTERSTITIAL)
            }
        }
        container.consentManager.gatherConsent(activity) { allowed, _ ->
            val personalized = allowed && settings.value.consentAds
            container.adController.updatePrivacyConsent(personalized)
            viewModelScope.launch {
                container.adController.preload(AdPlacement.HINT_REWARDED)
                container.adController.preload(AdPlacement.LEVEL_COMPLETE_INTERSTITIAL)
            }
        }
    }

    fun showPrivacyOptions(activity: Activity) {
        container.consentManager.showPrivacyOptionsForm(activity) { allowed, errorMessage ->
            if (errorMessage != null && !privacyOptionsRequired.value) {
                _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_privacy_unavailable))
            } else {
                _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_privacy_updated))
            }
            val effectiveConsent = allowed && settings.value.consentAds
            container.adController.updatePrivacyConsent(effectiveConsent)
            if (!allowed) {
                viewModelScope.launch {
                    container.preferences.updateSettings { it.copy(consentAds = false) }
                }
            }
        }
    }

    fun refreshSavedGameFlag() {
        viewModelScope.launch {
            _hasSavedGame.value = container.preferences.loadGameSnapshot() != null
        }
    }

    fun updateSettings(transform: (SettingsState) -> SettingsState) {
        viewModelScope.launch {
            container.preferences.updateSettings(transform)
            val updated = container.preferences.settingsFlow.first()
            container.adController.updatePrivacyConsent(
                updated.consentAds && container.consentManager.canRequestAds.value
            )
            container.analytics.track(AnalyticsEvent.SettingChanged("preferences", "updated"))
        }
    }

    fun resetInstallId() {
        viewModelScope.launch {
            container.preferences.resetInstallId()
            _toastMessage.tryEmit(ToastMessage.Res(R.string.toast_install_id_reset))
        }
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
