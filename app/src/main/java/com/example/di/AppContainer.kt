package com.example.di

import android.app.Application
import com.example.core.model.GameState
import com.example.core.model.SettingsState
import com.example.data.ads.AdController
import com.example.data.ads.AdEntitlementManager
import com.example.data.ads.ConsentManager
import com.example.data.ads.FrequencyCapper
import com.example.data.ads.LocalAdEntitlementManager
import com.example.data.ads.UnityAdsController
import com.example.data.analytics.Analytics
import com.example.data.analytics.LocalAnalytics
import com.example.data.feedback.FeedbackManager
import com.example.data.levels.LevelRepository
import com.example.data.notifications.DailyReminderScheduler
import com.example.data.settings.AppPreferencesRepository
import com.example.data.stats.StatsDatabase
import com.example.data.stats.StatsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Lightweight, zero-reflection dependency container using constructor injection.
 */
class AppContainer(application: Application) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val preferences = AppPreferencesRepository(application)
    val levelRepository = LevelRepository()
    val statsDatabase = StatsDatabase.getInstance(application)
    val statsRepository = StatsRepository(statsDatabase.levelStatDao())
    val reminderScheduler = DailyReminderScheduler(application)
    val adEntitlementManager: AdEntitlementManager = LocalAdEntitlementManager()

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    val currentSettings: StateFlow<SettingsState> = preferences.settingsFlow
        .onEach { _settingsLoaded.value = true }
        .stateIn(appScope, SharingStarted.Eagerly, SettingsState())

    val consentManager = ConsentManager(application)
    val frequencyCapper = FrequencyCapper(
        isAdsRemoved = { adEntitlementManager.state.value.adsRemoved }
    )
    val adController: AdController = UnityAdsController(
        context = application,
        capper = frequencyCapper,
        isPersonalizedAdsAllowed = {
            consentManager.isPersonalizedAdsAllowed(currentSettings.value.consentAds)
        },
        isAdsRemoved = { adEntitlementManager.state.value.adsRemoved }
    )
    val analytics: Analytics = LocalAnalytics(isEnabled = { currentSettings.value.consentAnalytics })
    val feedback = FeedbackManager(
        context = application,
        isSoundEnabled = { currentSettings.value.soundEnabled },
        isMusicEnabled = { _settingsLoaded.value && currentSettings.value.musicEnabled },
        isHapticsEnabled = { currentSettings.value.hapticsEnabled }
    )

    init {
        appScope.launch {
            runCatching { statsRepository.pruneOldEntries(retentionDays = 365) }
        }
    }

    /**
     * Persists the latest in-progress game snapshot on an application-scoped coroutine
     * so saving completes even when a ViewModel is being cleared (W8).
     */
    fun flushSnapshot(state: GameState?, elapsedMs: Long) {
        appScope.launch {
            runCatching { preferences.saveGameSnapshot(state, elapsedMs) }
        }
    }
}
