package com.example.feature.game

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.core.common.CampaignCatalog
import com.example.core.game.GameEngine
import com.example.core.game.HintEngine
import com.example.core.model.GameAction
import com.example.core.model.GameEvent
import com.example.core.model.GameMode
import com.example.core.model.GameState
import com.example.core.model.GameStatus
import com.example.data.ads.AdPlacement
import com.example.data.ads.AdResult
import com.example.data.analytics.AnalyticsEvent
import com.example.di.AppContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean

data class GameplayUiState(
    val loading: Boolean = true,
    val game: GameState? = null,
    val paused: Boolean = false,
    val lastYarnEarned: Int = 0,
    val lastPawsEarned: Int = 0,
    val shakeTrigger: Int = 0,
    val rewardedHintsUsedThisLevel: Int = 0,
    val hintAdLoading: Boolean = false,
    val reviveAdLoading: Boolean = false,
    val statusBannerResId: Int? = null,
    val ftueStep: Int = 0,
    val dailyAttemptsExhausted: Boolean = false
)

class GameViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _uiState = MutableStateFlow(GameplayUiState())
    val uiState: StateFlow<GameplayUiState> = _uiState.asStateFlow()

    /**
     * Separate timer StateFlow so ticking every second NEVER mutates [GameState]
     * or triggers recomposition of the puzzle board grid (W6).
     */
    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    private val hintMutex = Mutex()
    private val reviveMutex = Mutex()
    private val transitioning = AtomicBoolean(false)
    private var loadLevelJob: Job? = null
    private var timerJob: Job? = null
    private var saveSnapshotJob: Job? = null
    private var currentZenTier: Int = 1
    private var hostForeground: Boolean = true

    fun startCampaignLevel(levelNumber: Int) {
        val clamped = levelNumber.coerceIn(1, CampaignCatalog.TOTAL_LEVELS)
        stopTimer()
        loadLevelJob?.cancel()
        loadLevelJob = viewModelScope.launch {
            _uiState.value = GameplayUiState(loading = true)
            val level = container.levelRepository.getCampaignLevel(clamped)
            val state = GameEngine.createState(level, GameMode.CAMPAIGN)
            attachNewGame(state)
            container.levelRepository.prewarmCampaign(clamped + 1, count = 3)
        }
    }

    fun startDaily() {
        val dateKey = CampaignCatalog.utcDateKey()
        stopTimer()
        loadLevelJob?.cancel()
        loadLevelJob = viewModelScope.launch {
            val daily = container.preferences.dailyFlow.first()
            if (!daily.completedToday && daily.attemptsUsed >= daily.maxAttempts) {
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    dailyAttemptsExhausted = true,
                    statusBannerResId = R.string.daily_no_attempts_left
                )
                return@launch
            }
            _uiState.value = GameplayUiState(loading = true)
            val level = container.levelRepository.getDailyLevel(dateKey)
            val state = GameEngine.createState(level, GameMode.DAILY)
            container.analytics.track(AnalyticsEvent.DailyChallengeStarted(dateKey))
            attachNewGame(state)
        }
    }

    fun startZen(tier: Int) {
        currentZenTier = tier.coerceIn(1, 5)
        stopTimer()
        loadLevelJob?.cancel()
        loadLevelJob = viewModelScope.launch {
            _uiState.value = GameplayUiState(loading = true)
            val level = container.levelRepository.generateZenLevel(currentZenTier)
            val state = GameEngine.createState(level, GameMode.ZEN)
            attachNewGame(state)
        }
    }

    fun restoreIfNeededAfterProcessDeath() {
        val state = _uiState.value
        if (state.loading && state.game == null && loadLevelJob == null) {
            resumeSavedGame()
        }
    }

    fun resumeSavedGame(): Boolean {
        val current = _uiState.value.game
        if (current != null && current.status == GameStatus.IN_PROGRESS) {
            _uiState.value = _uiState.value.copy(paused = false)
            startTimerIfActive()
            return true
        }
        loadLevelJob?.cancel()
        loadLevelJob = viewModelScope.launch {
            val saved = container.preferences.loadGameSnapshot()
            if (saved != null && saved.status == GameStatus.IN_PROGRESS) {
                _elapsedMs.value = saved.elapsedMs
                _uiState.value = GameplayUiState(loading = false, game = saved)
                startTimerIfActive()
            } else {
                val next = container.preferences.profileFlow.first().nextUnlockedLevel
                val level = container.levelRepository.getCampaignLevel(next)
                attachNewGame(GameEngine.createState(level, GameMode.CAMPAIGN))
            }
        }
        return true
    }

    private fun attachNewGame(state: GameState) {
        _elapsedMs.value = state.elapsedMs
        _uiState.value = GameplayUiState(
            loading = false,
            game = state,
            paused = false,
            lastYarnEarned = 0,
            lastPawsEarned = 0,
            shakeTrigger = 0,
            rewardedHintsUsedThisLevel = 0,
            reviveAdLoading = false,
            ftueStep = 0,
            dailyAttemptsExhausted = false
        )
        container.analytics.track(
            AnalyticsEvent.LevelStart(
                levelId = state.levelId,
                tier = state.tier,
                mode = state.mode.name,
                size = state.size,
                cats = state.catCount
            )
        )
        startTimerIfActive()
        scheduleSnapshotSave(state)
        viewModelScope.launch {
            container.adController.preload(AdPlacement.HINT_REWARDED)
            if (state.mode != GameMode.ZEN) {
                container.adController.preload(AdPlacement.LEVEL_COMPLETE_INTERSTITIAL)
            }
        }
    }

    fun onCellTap(index: Int) {
        val current = _uiState.value.game ?: return
        if (current.status != GameStatus.IN_PROGRESS || _uiState.value.paused) return
        val action = if (current.flagMode) GameAction.ToggleFlag(index) else GameAction.Reveal(index)
        dispatch(action)
    }

    fun onCellLongPress(index: Int) {
        val current = _uiState.value.game ?: return
        if (current.status != GameStatus.IN_PROGRESS || _uiState.value.paused) return
        dispatch(GameAction.ToggleFlag(index))
    }

    fun onCellDoubleTap(index: Int) {
        val current = _uiState.value.game ?: return
        if (current.status != GameStatus.IN_PROGRESS || _uiState.value.paused) return
        dispatch(GameAction.Chord(index))
    }

    fun toggleFlagMode() = dispatch(GameAction.ToggleFlagMode)

    fun undo() {
        val current = _uiState.value.game ?: return
        if (!current.canUndo || _uiState.value.paused) return
        dispatch(GameAction.Undo)
    }

    fun advanceHintStage() {
        val current = _uiState.value.game ?: return
        if (current.activeHint == null || _uiState.value.paused) return
        dispatch(GameAction.AdvanceHintStage)
    }

    fun dismissHint() = dispatch(GameAction.DismissHint)

    fun dismissStatusBanner() {
        _uiState.value = _uiState.value.copy(statusBannerResId = null)
    }

    /**
     * Uses free hint balance first when available, then falls back to voluntary
     * rewarded video ([AdPlacement.HINT_REWARDED]) within the per-level cap.
     */
    fun requestHint(activity: Activity? = null) {
        val current = _uiState.value.game ?: return
        if (current.status != GameStatus.IN_PROGRESS || _uiState.value.paused || _uiState.value.hintAdLoading) return

        viewModelScope.launch {
            hintMutex.withLock {
                val latest = _uiState.value.game ?: return@withLock
                if (latest.status != GameStatus.IN_PROGRESS || _uiState.value.paused) return@withLock

                val suggestion = HintEngine.suggest(latest)
                if (suggestion == null) {
                    _uiState.value = _uiState.value.copy(statusBannerResId = R.string.game_hint_none_left)
                    return@withLock
                }

                // Consume saved/free hints first so players are never blocked when offline
                if (container.preferences.consumeFreeHint()) {
                    val remaining = container.preferences.profileFlow.first().freeHintsRemaining
                    container.analytics.track(AnalyticsEvent.HintUsed(latest.levelId, "free", remaining))
                    container.feedback.onHint()
                    dispatch(GameAction.ShowHint(suggestion))
                    return@withLock
                }

                if (_uiState.value.rewardedHintsUsedThisLevel >= MAX_REWARDED_HINTS_PER_LEVEL) {
                    _uiState.value = _uiState.value.copy(statusBannerResId = R.string.game_hint_limit_reached)
                    return@withLock
                }

                _uiState.value = _uiState.value.copy(hintAdLoading = true, statusBannerResId = null)
                container.analytics.track(AnalyticsEvent.RewardedAdStarted(AdPlacement.HINT_REWARDED.name))
                val adResult = try {
                    container.adController.show(AdPlacement.HINT_REWARDED, activity)
                } finally {
                    _uiState.value = _uiState.value.copy(hintAdLoading = false)
                }
                container.analytics.track(
                    AnalyticsEvent.RewardedAdCompleted(
                        placement = AdPlacement.HINT_REWARDED.name,
                        rewarded = adResult == AdResult.Rewarded
                    )
                )
                viewModelScope.launch { container.adController.preload(AdPlacement.HINT_REWARDED) }

                if (adResult != AdResult.Rewarded) {
                    _uiState.value = _uiState.value.copy(statusBannerResId = R.string.game_hint_unavailable)
                    return@withLock
                }

                _uiState.value = _uiState.value.copy(
                    rewardedHintsUsedThisLevel = _uiState.value.rewardedHintsUsedThisLevel + 1
                )
                container.analytics.track(AnalyticsEvent.HintUsed(latest.levelId, "rewarded", 0))
                container.feedback.onHint()
                dispatch(GameAction.ShowHint(suggestion))
            }
        }
    }

    /**
     * Voluntary Second Chance revive via [AdPlacement.SECOND_CHANCE_REWARDED] (once per level).
     * Clears the fatal cat mistake, flags it cleanly, and resumes play.
     */
    fun requestSecondChance(activity: Activity? = null) {
        val current = _uiState.value.game ?: return
        if (current.status != GameStatus.LOST || current.revived || current.mode == GameMode.ZEN || _uiState.value.reviveAdLoading) {
            return
        }
        viewModelScope.launch {
            reviveMutex.withLock {
                val latest = _uiState.value.game ?: return@withLock
                if (latest.status != GameStatus.LOST || latest.revived) return@withLock

                _uiState.value = _uiState.value.copy(reviveAdLoading = true, statusBannerResId = null)
                container.analytics.track(AnalyticsEvent.RewardedAdStarted(AdPlacement.SECOND_CHANCE_REWARDED.name))
                val adResult = try {
                    container.adController.show(AdPlacement.SECOND_CHANCE_REWARDED, activity)
                } finally {
                    _uiState.value = _uiState.value.copy(reviveAdLoading = false)
                }
                container.analytics.track(
                    AnalyticsEvent.RewardedAdCompleted(
                        placement = AdPlacement.SECOND_CHANCE_REWARDED.name,
                        rewarded = adResult == AdResult.Rewarded
                    )
                )
                viewModelScope.launch { container.adController.preload(AdPlacement.SECOND_CHANCE_REWARDED) }

                if (adResult != AdResult.Rewarded) {
                    _uiState.value = _uiState.value.copy(statusBannerResId = R.string.game_revive_unavailable)
                    return@withLock
                }

                dispatch(GameAction.Revive)
                startTimerIfActive()
            }
        }
    }

    fun restartLevel(activity: Activity? = null) {
        val current = _uiState.value.game ?: return
        if (!transitioning.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                // Respect Daily attempt limit when retrying after a loss.
                if (current.status == GameStatus.LOST && current.mode == GameMode.DAILY) {
                    val daily = container.preferences.dailyFlow.first()
                    if (!daily.completedToday && daily.attemptsUsed >= daily.maxAttempts) {
                        _uiState.value = _uiState.value.copy(
                            dailyAttemptsExhausted = true,
                            statusBannerResId = R.string.daily_no_attempts_left
                        )
                        return@launch
                    }
                }
                if (current.status == GameStatus.LOST && current.mode != GameMode.ZEN) {
                    val profile = container.preferences.profileFlow.first()
                    if (container.frequencyCapper.canShowRetryInterstitial(
                            totalLevelsWon = profile.totalLevelsWon,
                            isZenMode = false
                        )
                    ) {
                        container.adController.show(AdPlacement.LEVEL_RETRY_INTERSTITIAL, activity)
                        viewModelScope.launch { container.adController.preload(AdPlacement.LEVEL_COMPLETE_INTERSTITIAL) }
                    }
                }
                _elapsedMs.value = 0L
                dispatch(GameAction.Restart)
                _uiState.value = _uiState.value.copy(
                    paused = false,
                    rewardedHintsUsedThisLevel = 0,
                    reviveAdLoading = false,
                    lastPawsEarned = 0,
                    lastYarnEarned = 0,
                    statusBannerResId = null
                )
                startTimerIfActive()
            } finally {
                transitioning.set(false)
            }
        }
    }

    fun nextLevel(activity: Activity? = null) {
        val current = _uiState.value.game ?: return
        if (!transitioning.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                if (current.status == GameStatus.WON) {
                    val profile = container.preferences.profileFlow.first()
                    if (container.frequencyCapper.canShowLevelCompleteInterstitial(
                            totalLevelsWon = profile.totalLevelsWon,
                            levelsSinceLastInterstitial = profile.levelsSinceLastInterstitial,
                            isZenMode = current.mode == GameMode.ZEN
                        )
                    ) {
                        val result = container.adController.show(AdPlacement.LEVEL_COMPLETE_INTERSTITIAL, activity)
                        if (result == AdResult.Shown) {
                            container.preferences.resetInterstitialCounter()
                        }
                        viewModelScope.launch { container.adController.preload(AdPlacement.LEVEL_COMPLETE_INTERSTITIAL) }
                    }
                }
                when (current.mode) {
                    GameMode.CAMPAIGN -> startCampaignLevel((current.campaignNumber + 1).coerceAtMost(CampaignCatalog.TOTAL_LEVELS))
                    GameMode.ZEN -> startZen(currentZenTier)
                    GameMode.DAILY -> startDaily()
                }
            } finally {
                transitioning.set(false)
            }
        }
    }

    fun setPaused(paused: Boolean) {
        val current = _uiState.value.game
        if (paused && (current == null || current.status != GameStatus.IN_PROGRESS)) {
            _uiState.value = _uiState.value.copy(paused = false)
            stopTimer()
            return
        }
        _uiState.value = _uiState.value.copy(paused = paused)
        if (paused) {
            stopTimer()
            container.flushSnapshot(current, _elapsedMs.value)
        } else {
            startTimerIfActive()
        }
    }

    /**
     * W6: Pauses/resumes ticker when the host lifecycle moves between background and foreground.
     */
    fun onHostLifecycleChanged(inForeground: Boolean) {
        hostForeground = inForeground
        if (inForeground) {
            startTimerIfActive()
        } else {
            stopTimer()
            val g = _uiState.value.game
            if (g != null && g.status == GameStatus.IN_PROGRESS) {
                container.flushSnapshot(g, _elapsedMs.value)
            }
        }
    }

    fun advanceFtueStep() {
        val current = _uiState.value.ftueStep
        val next = (current + 1).coerceAtMost(4)
        container.analytics.track(AnalyticsEvent.TutorialStep(step = current + 1, completed = next == 4))
        _uiState.value = _uiState.value.copy(ftueStep = next)
    }

    fun markTutorialCompleted() {
        viewModelScope.launch {
            container.preferences.markTutorialCompleted()
            container.analytics.track(AnalyticsEvent.TutorialStep(step = 5, completed = true))
        }
    }

    private fun dispatch(action: GameAction) {
        val current = _uiState.value.game ?: return
        val result = GameEngine.reduce(current, action)
        var shakeInc = 0
        for (ev in result.events) {
            when (ev) {
                is GameEvent.CellsRevealed -> container.feedback.onReveal(ev.floodFill)
                is GameEvent.FlagToggled -> container.feedback.onFlag(ev.flagged)
                is GameEvent.MistakeMade -> {
                    container.feedback.onMistake()
                    shakeInc++
                }
                is GameEvent.ChordRejected -> container.feedback.onChordRejected()
                is GameEvent.HintShown -> Unit
                GameEvent.Undone -> container.feedback.onUndo()
                GameEvent.Revived -> container.feedback.onRevive()
                is GameEvent.LevelWon -> handleWin(result.state, ev.paws, ev.yarnReward)
                GameEvent.LevelLost -> handleLoss(result.state)
            }
        }

        _uiState.value = _uiState.value.copy(
            game = result.state,
            shakeTrigger = _uiState.value.shakeTrigger + shakeInc
        )
        if (result.state.status == GameStatus.IN_PROGRESS) {
            scheduleSnapshotSave(result.state)
        }
    }

    private fun handleWin(state: GameState, paws: Int, yarnReward: Int) {
        stopTimer()
        saveSnapshotJob?.cancel()
        container.flushSnapshot(null, 0L)
        val finalElapsed = _elapsedMs.value
        container.feedback.onWin()
        _uiState.value = _uiState.value.copy(
            lastPawsEarned = paws,
            lastYarnEarned = yarnReward
        )
        container.analytics.track(
            AnalyticsEvent.LevelComplete(
                levelId = state.levelId,
                tier = state.tier,
                mode = state.mode.name,
                durationMs = finalElapsed,
                mistakes = state.mistakes,
                hints = state.hintsUsed,
                paws = paws
            )
        )
        viewModelScope.launch {
            val newlyRecorded = container.preferences.recordLevelWin(
                mode = state.mode,
                campaignNumber = state.campaignNumber,
                paws = paws,
                catsFound = state.catCount,
                hintsUsed = state.hintsUsed,
                yarnReward = yarnReward
            )
            if (!newlyRecorded) {
                _uiState.value = _uiState.value.copy(lastYarnEarned = 0)
            }
            if (state.mode == GameMode.DAILY && newlyRecorded) {
                val daily = container.preferences.dailyFlow.first()
                container.analytics.track(
                    AnalyticsEvent.DailyChallengeCompleted(
                        dateKey = daily.utcDateKey,
                        streak = daily.currentStreak,
                        durationMs = finalElapsed
                    )
                )
            }
            container.statsRepository.recordResult(
                levelId = state.levelId,
                campaignNumber = state.campaignNumber,
                mode = state.mode.name,
                tier = state.tier,
                won = true,
                mistakes = state.mistakes,
                hints = state.hintsUsed,
                paws = paws,
                durationMs = finalElapsed
            )
            if (state.mode != GameMode.ZEN) {
                container.adController.preload(AdPlacement.LEVEL_COMPLETE_INTERSTITIAL)
            }
        }
    }

    private fun handleLoss(state: GameState) {
        stopTimer()
        saveSnapshotJob?.cancel()
        container.flushSnapshot(null, 0L)
        val finalElapsed = _elapsedMs.value
        container.frequencyCapper.recordFail()
        val nearWin = state.revealedSafeCount.toFloat() / state.totalSafeCount.coerceAtLeast(1) >= 0.75f
        container.analytics.track(
            AnalyticsEvent.LevelFail(
                levelId = state.levelId,
                tier = state.tier,
                mistakes = state.mistakes,
                durationMs = finalElapsed,
                nearWin = nearWin
            )
        )
        viewModelScope.launch {
            container.preferences.recordLevelLoss(state.mode)
            if (state.mode == GameMode.DAILY) {
                val daily = container.preferences.dailyFlow.first()
                if (!daily.completedToday && daily.attemptsUsed >= daily.maxAttempts) {
                    _uiState.value = _uiState.value.copy(dailyAttemptsExhausted = true)
                }
            }
            container.statsRepository.recordResult(
                levelId = state.levelId,
                campaignNumber = state.campaignNumber,
                mode = state.mode.name,
                tier = state.tier,
                won = false,
                mistakes = state.mistakes,
                hints = state.hintsUsed,
                paws = 0,
                durationMs = finalElapsed
            )
        }
    }

    private fun startTimerIfActive() {
        val g = _uiState.value.game
        if (!hostForeground || g == null || g.status != GameStatus.IN_PROGRESS || _uiState.value.paused) {
            stopTimer()
            return
        }
        if (timerJob?.isActive == true) return
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _uiState.value.game
                if (!hostForeground || current == null || current.status != GameStatus.IN_PROGRESS || _uiState.value.paused) {
                    break
                }
                _elapsedMs.value = _elapsedMs.value + 1000L
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun scheduleSnapshotSave(state: GameState) {
        saveSnapshotJob?.cancel()
        val snapshotElapsed = _elapsedMs.value
        saveSnapshotJob = viewModelScope.launch {
            delay(250L)
            container.preferences.saveGameSnapshot(
                state = if (state.status == GameStatus.IN_PROGRESS) state else null,
                elapsedMs = snapshotElapsed
            )
        }
    }

    override fun onCleared() {
        stopTimer()
        loadLevelJob?.cancel()
        saveSnapshotJob?.cancel()
        val current = _uiState.value.game
        if (current != null && current.status == GameStatus.IN_PROGRESS) {
            container.flushSnapshot(current, _elapsedMs.value)
        }
        super.onCleared()
    }

    companion object {
        const val MAX_REWARDED_HINTS_PER_LEVEL = 3
    }
}
