package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.common.LocaleHelper
import com.example.core.model.GameMode
import com.example.core.model.GameStatus
import com.example.feature.chapters.ChaptersScreen
import com.example.feature.daily.DailyScreen
import com.example.feature.game.GameViewModel
import com.example.feature.game.GameplayScreen
import com.example.feature.home.HomeScreen
import com.example.feature.profile.ProfileScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.shop.ShopScreen
import com.example.ui.components.UnityBannerAd
import com.example.ui.theme.WhiskerGridTheme

enum class AppDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector?,
    val unselectedIcon: ImageVector?,
    val showBottomBar: Boolean
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, true),
    CHAPTERS(R.string.nav_chapters, Icons.Rounded.Map, Icons.Outlined.Map, true),
    DAILY(R.string.nav_daily, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, true),
    SHOP(R.string.nav_shop, Icons.Rounded.Storefront, Icons.Outlined.Storefront, true),
    PROFILE(R.string.profile_title, null, null, false),
    SETTINGS(R.string.nav_settings, null, null, false),
    GAMEPLAY(R.string.app_name, null, null, false)
}

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as WhiskerGridApp).container

        setContent {
            val factory = remember { MainViewModel.Factory(container) }
            val mainVm: MainViewModel = viewModel(factory = factory)
            val gameVm: GameViewModel = viewModel(factory = factory)

            val settings by mainVm.settings.collectAsStateWithLifecycle()
            val settingsLoaded by mainVm.settingsLoaded.collectAsStateWithLifecycle()
            val profile by mainVm.profile.collectAsStateWithLifecycle()
            val daily by mainVm.daily.collectAsStateWithLifecycle()
            val adEntitlement by mainVm.adEntitlementState.collectAsStateWithLifecycle()
            val dailyAdLoading by mainVm.dailyAdLoading.collectAsStateWithLifecycle()
            val avgWinMs by mainVm.avgWinDurationMs.collectAsStateWithLifecycle()
            val recentStats by mainVm.recentStats.collectAsStateWithLifecycle()
            val hasSavedGame by mainVm.hasSavedGame.collectAsStateWithLifecycle()
            val gameUiState by gameVm.uiState.collectAsStateWithLifecycle()

            var destination by rememberSaveable { mutableStateOf(AppDestination.HOME) }
            var previousTab by rememberSaveable { mutableStateOf(AppDestination.HOME) }
            val snackbarHostState = remember { SnackbarHostState() }

            // Restore in-progress puzzle cleanly if Android killed and recreated MainActivity in GAMEPLAY
            LaunchedEffect(destination) {
                if (destination == AppDestination.GAMEPLAY) {
                    gameVm.restoreIfNeededAfterProcessDeath()
                }
            }

            // W5: Gather UMP consent cleanly after first composition without blocking gameplay
            LaunchedEffect(Unit) {
                mainVm.gatherInitialConsent(this@MainActivity)
            }

            // Sync ambient audio playback with foreground lifecycle and settings toggle once loaded from disk
            LaunchedEffect(settingsLoaded, settings.musicEnabled) {
                if (settingsLoaded) {
                    container.feedback.syncMusicPlayback()
                }
            }

            // W6: Pause/resume timer ticker & ambient audio cleanly when app backgrounds/foregrounds
            LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
                gameVm.onHostLifecycleChanged(inForeground = false)
                container.feedback.syncMusicPlayback(inForeground = false)
            }
            LifecycleEventEffect(Lifecycle.Event.ON_START) {
                gameVm.onHostLifecycleChanged(inForeground = true)
                container.feedback.syncMusicPlayback(inForeground = true)
            }

            // W10: Resolve localized ToastMessage resource strings
            LaunchedEffect(Unit) {
                mainVm.toastMessage.collect { msg ->
                    val text = when (msg) {
                        is ToastMessage.Res -> when {
                            msg.intArg != null -> getString(msg.resId, msg.intArg)
                            msg.arg != null -> getString(msg.resId, msg.arg)
                            else -> getString(msg.resId)
                        }
                    }
                    snackbarHostState.showSnackbar(text)
                }
            }

            WhiskerGridTheme(
                themePreference = settings.themePreference,
                colorBlindMode = settings.colorBlindMode
            ) {
                val showBanner = !adEntitlement.adsRemoved && (
                    destination in setOf(
                        AppDestination.HOME,
                        AppDestination.CHAPTERS,
                        AppDestination.DAILY,
                        AppDestination.SHOP
                    ) || (destination == AppDestination.GAMEPLAY && gameUiState.game?.mode != GameMode.ZEN)
                )

                WhiskerGridRoot(
                    destination = destination,
                    showBanner = showBanner,
                    awaitAdsInitialized = mainVm::awaitAdsInitialized,
                    onSelectTab = { tab ->
                        destination = tab
                        previousTab = tab
                    },
                    snackbarHostState = snackbarHostState
                ) { contentModifier ->
                    AnimatedContent(
                        targetState = destination,
                        transitionSpec = {
                            if (settings.reduceMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (fadeIn(tween(210)) + scaleIn(initialScale = 0.985f, animationSpec = tween(210))) togetherWith
                                    fadeOut(tween(160))
                            }
                        },
                        label = "screen_transition"
                    ) { currentDest ->
                        when (currentDest) {
                            AppDestination.HOME -> {
                                HomeScreen(
                                    profile = profile,
                                    daily = daily,
                                    hasSavedGame = hasSavedGame,
                                    onPlayContinue = {
                                        gameVm.startCampaignLevel(profile.nextUnlockedLevel)
                                        destination = AppDestination.GAMEPLAY
                                    },
                                    onResumeSaved = {
                                        gameVm.resumeSavedGame()
                                        destination = AppDestination.GAMEPLAY
                                    },
                                    onOpenChapters = {
                                        destination = AppDestination.CHAPTERS
                                        previousTab = AppDestination.CHAPTERS
                                    },
                                    onOpenDaily = {
                                        destination = AppDestination.DAILY
                                        previousTab = AppDestination.DAILY
                                    },
                                    onPlayZen = { tier ->
                                        gameVm.startZen(tier)
                                        destination = AppDestination.GAMEPLAY
                                    },
                                    onOpenSettings = {
                                        destination = AppDestination.SETTINGS
                                    },
                                    onOpenProfile = {
                                        destination = AppDestination.PROFILE
                                    },
                                    reduceMotion = settings.reduceMotion,
                                    modifier = contentModifier
                                )
                            }

                            AppDestination.PROFILE -> {
                                BackHandler { destination = previousTab }
                                ProfileScreen(
                                    profile = profile,
                                    reduceMotion = settings.reduceMotion,
                                    onSelectOrBuySticker = mainVm::selectOrBuySticker,
                                    onSelectOrBuyFrame = mainVm::selectOrBuyFrame,
                                    onUpdateIdentity = mainVm::updateProfileIdentity,
                                    onBack = { destination = previousTab },
                                    modifier = contentModifier
                                )
                            }

                            AppDestination.CHAPTERS -> {
                                BackHandler {
                                    destination = AppDestination.HOME
                                    previousTab = AppDestination.HOME
                                }
                                ChaptersScreen(
                                    profile = profile,
                                    onSelectLevel = { levelNum ->
                                        gameVm.startCampaignLevel(levelNum)
                                        destination = AppDestination.GAMEPLAY
                                    },
                                    modifier = contentModifier
                                )
                            }

                            AppDestination.DAILY -> {
                                BackHandler {
                                    destination = AppDestination.HOME
                                    previousTab = AppDestination.HOME
                                }
                                DailyScreen(
                                    daily = daily,
                                    profile = profile,
                                    onPlayDaily = {
                                        if (daily.completedToday || daily.attemptsUsed < daily.maxAttempts) {
                                            gameVm.startDaily()
                                            destination = AppDestination.GAMEPLAY
                                        }
                                    },
                                    onClaimDoubleYarn = { mainVm.claimDoubleDailyYarn(this@MainActivity) },
                                    onRepairStreak = { mainVm.repairDailyStreakWithAd(this@MainActivity) },
                                    onShareResult = {
                                        val shareText = mainVm.buildDailyShareText(this@MainActivity, daily)
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        runCatching {
                                            startActivity(
                                                Intent.createChooser(
                                                    sendIntent,
                                                    getString(R.string.daily_share_chooser)
                                                )
                                            )
                                        }
                                    },
                                    adLoading = dailyAdLoading,
                                    reduceMotion = settings.reduceMotion,
                                    modifier = contentModifier
                                )
                            }

                            AppDestination.SHOP -> {
                                BackHandler {
                                    destination = AppDestination.HOME
                                    previousTab = AppDestination.HOME
                                }
                                ShopScreen(
                                    profile = profile,
                                    daily = daily,
                                    onBuyOrEquipSkin = mainVm::buyOrEquipSkin,
                                    onBuyHintPack = mainVm::buyHintPack,
                                    reduceMotion = settings.reduceMotion,
                                    modifier = contentModifier
                                )
                            }

                            AppDestination.SETTINGS -> {
                                BackHandler { destination = previousTab }
                                SettingsScreen(
                                    settings = settings,
                                    profile = profile,
                                    avgWinMs = avgWinMs,
                                    recentStats = recentStats,
                                    onUpdateSettings = mainVm::updateSettings,
                                    onResetInstallId = mainVm::resetInstallId,
                                    onOpenPrivacyOptions = { mainVm.showPrivacyOptions(this@MainActivity) },
                                    onBack = { destination = previousTab },
                                    adEntitlement = adEntitlement,
                                    onToggleNotifications = mainVm::setNotificationsEnabled,
                                    onSelectLanguage = { tag ->
                                        mainVm.setPreferredLanguage(this@MainActivity, tag)
                                    },
                                    onNotificationPermissionDenied = {
                                        mainVm.setNotificationsEnabled(false)
                                    },
                                    modifier = contentModifier
                                )
                            }

                            AppDestination.GAMEPLAY -> {
                                GameplayScreen(
                                    uiState = gameUiState,
                                    elapsedMsFlow = gameVm.elapsedMs,
                                    profile = profile,
                                    settings = settings,
                                    onCellTap = gameVm::onCellTap,
                                    onCellLongPress = gameVm::onCellLongPress,
                                    onCellDoubleTap = gameVm::onCellDoubleTap,
                                    onToggleFlagMode = gameVm::toggleFlagMode,
                                    onUndo = gameVm::undo,
                                    onRequestHint = { gameVm.requestHint(this@MainActivity) },
                                    onAdvanceHintStage = gameVm::advanceHintStage,
                                    onDismissHint = gameVm::dismissHint,
                                    onDismissStatusBanner = gameVm::dismissStatusBanner,
                                    onRequestSecondChance = { gameVm.requestSecondChance(this@MainActivity) },
                                    onPauseToggle = gameVm::setPaused,
                                    onRestart = { gameVm.restartLevel(this@MainActivity) },
                                    onNextLevel = { gameVm.nextLevel(this@MainActivity) },
                                    onExitHome = {
                                        if (gameUiState.game?.status == GameStatus.IN_PROGRESS) {
                                            gameVm.setPaused(true)
                                        }
                                        destination = previousTab
                                    },
                                    onAdvanceTutorial = gameVm::advanceFtueStep,
                                    onDismissTutorial = gameVm::markTutorialCompleted,
                                    onToggleSound = { v -> mainVm.updateSettings { it.copy(soundEnabled = v) } },
                                    onToggleHaptics = { v -> mainVm.updateSettings { it.copy(hapticsEnabled = v) } },
                                    modifier = contentModifier
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WhiskerGridRoot(
    destination: AppDestination,
    showBanner: Boolean,
    awaitAdsInitialized: suspend () -> Boolean,
    onSelectTab: (AppDestination) -> Unit,
    snackbarHostState: SnackbarHostState,
    content: @Composable (Modifier) -> Unit
) {
    val navTabs = listOf(
        AppDestination.HOME,
        AppDestination.CHAPTERS,
        AppDestination.DAILY,
        AppDestination.SHOP
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                Column {
                    if (showBanner) {
                        UnityBannerAd(
                            awaitSdkInitialized = awaitAdsInitialized,
                            modifier = if (!destination.showBottomBar || useNavRail) Modifier.navigationBarsPadding() else Modifier
                        )
                    }
                    if (destination.showBottomBar && !useNavRail) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            navTabs.forEach { tab ->
                                val selected = destination == tab
                                val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { onSelectTab(tab) },
                                    icon = {
                                        if (icon != null) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (destination.showBottomBar && useNavRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        navTabs.forEach { tab ->
                            val selected = destination == tab
                            val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                icon = {
                                    if (icon != null) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        content(Modifier.fillMaxSize())
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    content(Modifier.padding(innerPadding))
                }
            }
        }
    }
}
