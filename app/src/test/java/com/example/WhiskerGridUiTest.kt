package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.core.game.GameEngine
import com.example.core.game.LevelGenerator
import com.example.core.model.DailyState
import com.example.core.model.GameAction
import com.example.core.model.GameMode
import com.example.core.model.HintAction
import com.example.core.model.HintReason
import com.example.core.model.HintStage
import com.example.core.model.HintSuggestion
import com.example.core.model.PlayerProfile
import com.example.core.model.SettingsState
import com.example.core.model.SolveTechnique
import com.example.data.ads.AdEntitlementState
import com.example.feature.daily.DailyScreen
import com.example.feature.game.GameplayScreen
import com.example.feature.game.GameplayUiState
import com.example.feature.settings.SettingsScreen
import com.example.feature.shop.ShopScreen
import com.example.ui.theme.WhiskerGridTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class WhiskerGridUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun gameplayScreen_rendersTutorialAndUndoButton() {
        val level = LevelGenerator.generateCampaignLevel(1)
        var state = GameEngine.createState(level, GameMode.CAMPAIGN)
        state = GameEngine.reduce(state, GameAction.Reveal(level.openingCell)).state
        val firstCat = level.cats.first()
        state = GameEngine.reduce(state, GameAction.Reveal(firstCat)).state
            .copy(lastRevealedCells = emptySet())

        var undoClicked = false
        var tutorialAdvanced = false

        composeRule.setContent {
            WhiskerGridTheme {
                GameplayScreen(
                    uiState = GameplayUiState(
                        loading = false,
                        game = state,
                        ftueStep = 1
                    ),
                    elapsedMsFlow = MutableStateFlow(12_000L),
                    profile = PlayerProfile(tutorialCompleted = false, freeHintsRemaining = 2),
                    settings = SettingsState(reduceMotion = true),
                    onCellTap = {},
                    onCellLongPress = {},
                    onCellDoubleTap = {},
                    onToggleFlagMode = {},
                    onRequestHint = {},
                    onDismissHint = {},
                    onDismissStatusBanner = {},
                    onPauseToggle = {},
                    onRestart = {},
                    onNextLevel = {},
                    onExitHome = {},
                    onAdvanceTutorial = { tutorialAdvanced = true },
                    onDismissTutorial = {},
                    onToggleSound = {},
                    onToggleHaptics = {},
                    onUndo = { undoClicked = true },
                    onAdvanceHintStage = {},
                    onRequestSecondChance = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_board").assertIsDisplayed()
        composeRule.onNodeWithTag("game_mistake_callout").assertIsDisplayed()
        composeRule.onNodeWithTag("tutorial_next_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("game_undo_button").assertIsEnabled().performClick()

        composeRule.waitForIdle()
        assertTrue(tutorialAdvanced)
        assertTrue(undoClicked)
    }

    @Test
    fun gameplayScreen_twoStageHintCardAdvancesToExactMove() {
        val level = LevelGenerator.generateCampaignLevel(1)
        var state = GameEngine.createState(level, GameMode.CAMPAIGN)
        state = GameEngine.reduce(state, GameAction.Reveal(level.openingCell)).state
        val hint = HintSuggestion(
            cellIndex = level.openingCell,
            action = HintAction.REVEAL_SAFE,
            technique = SolveTechnique.ALL_HIDDEN_ARE_SAFE,
            sourceClueIndex = level.openingCell,
            reasonKey = HintReason.DIRECT_ALL_SAFE,
            reasonClueValue = 1,
            stage = HintStage.REGION_CONSTRAINT
        )
        state = state.copy(activeHint = hint)

        var hintAdvanceClicked = false

        composeRule.setContent {
            WhiskerGridTheme {
                GameplayScreen(
                    uiState = GameplayUiState(loading = false, game = state),
                    elapsedMsFlow = MutableStateFlow(12_000L),
                    profile = PlayerProfile(tutorialCompleted = true, freeHintsRemaining = 2),
                    settings = SettingsState(reduceMotion = true),
                    onCellTap = {},
                    onCellLongPress = {},
                    onCellDoubleTap = {},
                    onToggleFlagMode = {},
                    onRequestHint = {},
                    onDismissHint = {},
                    onDismissStatusBanner = {},
                    onPauseToggle = {},
                    onRestart = {},
                    onNextLevel = {},
                    onExitHome = {},
                    onAdvanceTutorial = {},
                    onDismissTutorial = {},
                    onToggleSound = {},
                    onToggleHaptics = {},
                    onUndo = {},
                    onAdvanceHintStage = { hintAdvanceClicked = true },
                    onRequestSecondChance = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_board").assertIsDisplayed()
        composeRule.onNodeWithTag("game_hint_card").assertIsDisplayed()
        composeRule.onNodeWithTag("game_hint_advance_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(hintAdvanceClicked)
    }

    @Test
    fun gameplayScreen_lostBoardShowsReviveAndPeekToggle() {
        val level = LevelGenerator.generateCampaignLevel(1)
        var state = GameEngine.createState(level, GameMode.CAMPAIGN)
        level.cats.take(3).forEach { idx ->
            state = GameEngine.reduce(state, GameAction.Reveal(idx)).state
        }
        var reviveClicked = false

        composeRule.setContent {
            WhiskerGridTheme {
                GameplayScreen(
                    uiState = GameplayUiState(loading = false, game = state),
                    elapsedMsFlow = MutableStateFlow(20_000L),
                    profile = PlayerProfile(tutorialCompleted = true),
                    settings = SettingsState(reduceMotion = true),
                    onCellTap = {},
                    onCellLongPress = {},
                    onCellDoubleTap = {},
                    onToggleFlagMode = {},
                    onRequestHint = {},
                    onDismissHint = {},
                    onDismissStatusBanner = {},
                    onPauseToggle = {},
                    onRestart = {},
                    onNextLevel = {},
                    onExitHome = {},
                    onAdvanceTutorial = {},
                    onDismissTutorial = {},
                    onToggleSound = {},
                    onToggleHaptics = {},
                    onRequestSecondChance = { reviveClicked = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("result_revive_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("result_peek_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("peek_back_to_results_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("result_home_button").performScrollTo().assertIsDisplayed()
        assertTrue(reviveClicked)
    }

    @Test
    fun dailyScreen_completedShowsPuzzleNumberShareAndDoubleYarn() {
        var playClicked = false
        var doubleClicked = false
        var shareClicked = false

        val daily = DailyState(
            utcDateKey = "2026-12-21",
            levelSeed = 12345L,
            attemptsUsed = 0,
            completedToday = true,
            bonusClaimedToday = false,
            currentStreak = 7,
            bestStreak = 7,
            streakRepairUsedThisWeek = false,
            recentCompletedDays = setOf("2026-12-20", "2026-12-21")
        )

        composeRule.setContent {
            WhiskerGridTheme {
                DailyScreen(
                    daily = daily,
                    profile = PlayerProfile(),
                    onPlayDaily = { playClicked = true },
                    onClaimDoubleYarn = { doubleClicked = true },
                    onRepairStreak = {},
                    onShareResult = { shareClicked = true },
                    reduceMotion = true
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Puzzle #355", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("daily_play_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("daily_double_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("daily_share_button").performScrollTo().performClick()

        composeRule.waitForIdle()
        assertTrue(playClicked)
        assertTrue(doubleClicked)
        assertTrue(shareClicked)
    }

    @Test
    fun dailyScreen_brokenStreakShowsRepairButton() {
        var repairClicked = false
        val daily = DailyState(
            utcDateKey = "2026-12-21",
            levelSeed = 12345L,
            attemptsUsed = 0,
            completedToday = false,
            bonusClaimedToday = false,
            currentStreak = 0,
            bestStreak = 5,
            streakRepairUsedThisWeek = false,
            recentCompletedDays = emptySet()
        )

        composeRule.setContent {
            WhiskerGridTheme {
                DailyScreen(
                    daily = daily,
                    profile = PlayerProfile(),
                    onPlayDaily = {},
                    onClaimDoubleYarn = {},
                    onRepairStreak = { repairClicked = true },
                    onShareResult = {},
                    reduceMotion = true
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_repair_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(repairClicked)
    }

    @Test
    fun shopScreen_hintPackTriggersCallback() {
        var boughtHints = false
        composeRule.setContent {
            WhiskerGridTheme {
                ShopScreen(
                    profile = PlayerProfile(yarn = 100),
                    daily = DailyState(
                        utcDateKey = "2026-12-21",
                        levelSeed = 1L,
                        attemptsUsed = 0,
                        completedToday = false,
                        bonusClaimedToday = false,
                        currentStreak = 0,
                        bestStreak = 0,
                        streakRepairUsedThisWeek = false,
                        recentCompletedDays = emptySet()
                    ),
                    onBuyOrEquipSkin = {},
                    onBuyHintPack = { boughtHints = true },
                    reduceMotion = true
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shop_buy_hints_button").performScrollTo().assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertTrue(boughtHints)
    }

    @Test
    fun settingsScreen_languageChipsAndNotificationToggleWork() {
        var selectedLanguage = ""
        composeRule.setContent {
            WhiskerGridTheme {
                SettingsScreen(
                    settings = SettingsState(notificationsEnabled = false, preferredLanguage = ""),
                    profile = PlayerProfile(),
                    avgWinMs = 18_000L,
                    recentStats = emptyList(),
                    onUpdateSettings = {},
                    onResetInstallId = {},
                    onOpenPrivacyOptions = {},
                    onBack = {},
                    adEntitlement = AdEntitlementState(adsRemoved = false, billingAvailable = false),
                    onSelectLanguage = { selectedLanguage = it }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_notifications").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("lang_chip_es").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("es", selectedLanguage)
    }

    @Test
    fun gameplayScreen_wonDailyRoutesPrimaryButtonHomeInsteadOfNextLevel() {
        val level = LevelGenerator.generate(seed = 20261221L, tier = 3, campaignNumber = 0)
        var state = GameEngine.createState(level, GameMode.DAILY)
        for (cell in state.cells) {
            if (!cell.hasCat && !cell.revealed) {
                state = GameEngine.reduce(state, GameAction.Reveal(cell.index)).state
            }
        }
        var homeClicked = false
        var nextClicked = false

        composeRule.setContent {
            WhiskerGridTheme {
                GameplayScreen(
                    uiState = GameplayUiState(loading = false, game = state, lastYarnEarned = 0),
                    elapsedMsFlow = MutableStateFlow(15_000L),
                    profile = PlayerProfile(tutorialCompleted = true),
                    settings = SettingsState(reduceMotion = true),
                    onCellTap = {},
                    onCellLongPress = {},
                    onCellDoubleTap = {},
                    onToggleFlagMode = {},
                    onRequestHint = {},
                    onDismissHint = {},
                    onDismissStatusBanner = {},
                    onPauseToggle = {},
                    onRestart = {},
                    onNextLevel = { nextClicked = true },
                    onExitHome = { homeClicked = true },
                    onAdvanceTutorial = {},
                    onDismissTutorial = {},
                    onToggleSound = {},
                    onToggleHaptics = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("result_primary_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue("Won Daily primary button must exit home", homeClicked)
        assertEquals(false, nextClicked)
    }

    @Test
    fun gameplayScreen_lostDailyExhaustedRoutesPrimaryButtonHomeInsteadOfRetry() {
        val level = LevelGenerator.generate(seed = 20261221L, tier = 3, campaignNumber = 0)
        var state = GameEngine.createState(level, GameMode.DAILY)
        level.cats.take(3).forEach { idx ->
            state = GameEngine.reduce(state, GameAction.Reveal(idx)).state
        }
        var homeClicked = false
        var restartClicked = false

        composeRule.setContent {
            WhiskerGridTheme {
                GameplayScreen(
                    uiState = GameplayUiState(
                        loading = false,
                        game = state,
                        dailyAttemptsExhausted = true
                    ),
                    elapsedMsFlow = MutableStateFlow(20_000L),
                    profile = PlayerProfile(tutorialCompleted = true),
                    settings = SettingsState(reduceMotion = true),
                    onCellTap = {},
                    onCellLongPress = {},
                    onCellDoubleTap = {},
                    onToggleFlagMode = {},
                    onRequestHint = {},
                    onDismissHint = {},
                    onDismissStatusBanner = {},
                    onPauseToggle = {},
                    onRestart = { restartClicked = true },
                    onNextLevel = {},
                    onExitHome = { homeClicked = true },
                    onAdvanceTutorial = {},
                    onDismissTutorial = {},
                    onToggleSound = {},
                    onToggleHaptics = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("result_primary_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue("Exhausted Daily loss primary button must exit home", homeClicked)
        assertEquals(false, restartClicked)
    }
}
