package com.example.feature.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.common.CampaignCatalog
import com.example.core.designsystem.CozyConfettiOverlay
import com.example.core.designsystem.PawBadge
import com.example.core.designsystem.VectorCatBadge
import com.example.core.designsystem.WarmGridAtmosphere
import com.example.core.designsystem.WinSunburst
import com.example.core.designsystem.YarnBadge
import com.example.core.game.GridMath
import com.example.core.model.CatSkin
import com.example.core.model.GameMode
import com.example.core.model.GameStatus
import com.example.core.model.HintAction
import com.example.core.model.HintReason
import com.example.core.model.HintStage
import com.example.core.model.HintSuggestion
import com.example.core.model.PlayerProfile
import com.example.core.model.SettingsState
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.WhiskerTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

/**
 * Immutable primitive cell snapshot so board tiles skip recomposition cleanly (W6).
 */
@Immutable
private data class BoardCellUiModel(
    val index: Int,
    val hasCat: Boolean,
    val revealed: Boolean,
    val flagged: Boolean,
    val adjacentCats: Int
)

@Composable
fun GameplayScreen(
    uiState: GameplayUiState,
    elapsedMsFlow: StateFlow<Long>,
    profile: PlayerProfile,
    settings: SettingsState,
    onCellTap: (Int) -> Unit,
    onCellLongPress: (Int) -> Unit,
    onCellDoubleTap: (Int) -> Unit,
    onToggleFlagMode: () -> Unit,
    onRequestHint: () -> Unit,
    onDismissHint: () -> Unit,
    onDismissStatusBanner: () -> Unit,
    onPauseToggle: (Boolean) -> Unit,
    onRestart: () -> Unit,
    onNextLevel: () -> Unit,
    onExitHome: () -> Unit,
    onAdvanceTutorial: () -> Unit,
    onDismissTutorial: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onUndo: () -> Unit = {},
    onAdvanceHintStage: () -> Unit = {},
    onRequestSecondChance: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler {
        if (uiState.game?.status == GameStatus.IN_PROGRESS) {
            onPauseToggle(!uiState.paused)
        } else {
            onExitHome()
        }
    }

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(uiState.shakeTrigger) {
        if (uiState.shakeTrigger > 0 && !settings.reduceMotion) {
            shakeOffset.snapTo(0f)
            val pattern = listOf(-16f, 16f, -12f, 12f, -6f, 0f)
            for (target in pattern) {
                shakeOffset.animateTo(target, animationSpec = tween(32))
            }
        }
    }

    val game = uiState.game
    if (uiState.loading || game == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VectorCatBadge(
                    skin = profile.equippedSkin,
                    size = 64.dp,
                    animateIdle = true,
                    reduceMotion = settings.reduceMotion
                )
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = stringResource(R.string.game_setting_up),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    var peekingBoard by remember(game.levelId, game.status, game.revived) {
        mutableStateOf(false)
    }

    // Subtle celebratory callout on generous flood-fills
    var sweepCount by remember(game.levelId, game.mode) { mutableStateOf<Int?>(null) }
    LaunchedEffect(game.moves, game.lastRevealedCells.size, game.status) {
        if (game.moves == 0 || game.status != GameStatus.IN_PROGRESS) {
            sweepCount = null
        } else if (game.lastRevealedCells.size >= 5) {
            sweepCount = game.lastRevealedCells.size
            delay(1600L)
            sweepCount = null
        }
    }

    val safeProgress by animateFloatAsState(
        targetValue = (game.revealedSafeCount.toFloat() / game.totalSafeCount.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = if (settings.reduceMotion) tween(0) else tween(320, easing = FastOutSlowInEasing),
        label = "safe_progress"
    )

    val boardColors = WhiskerTheme.boardColors

    Box(modifier = modifier.fillMaxSize()) {
        // Gentle atmospheric warmth behind the play surface
        WarmGridAtmosphere(
            accentColor = MaterialTheme.colorScheme.primary,
            secondaryColor = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.65f)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top HUD
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = { onPauseToggle(true) },
                            modifier = Modifier.testTag("game_pause_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = stringResource(R.string.game_pause),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = when (game.mode) {
                                GameMode.CAMPAIGN -> stringResource(R.string.game_level_title, game.campaignNumber)
                                GameMode.DAILY -> stringResource(R.string.game_daily_title)
                                GameMode.ZEN -> stringResource(R.string.game_zen_title)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        HudTierAndTimer(
                            tier = game.tier,
                            size = game.size,
                            elapsedMsFlow = elapsedMsFlow
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = onRestart,
                            modifier = Modifier.testTag("game_restart_icon_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.game_restart),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Counters Strip + Live Progress Bar
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VectorCatBadge(skin = profile.equippedSkin, size = 28.dp)
                                Column {
                                    Text(
                                        text = stringResource(R.string.game_cats_left),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${game.remainingCatsEstimate} / ${game.catCount}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            // Mistakes / Hearts
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (game.mode == GameMode.ZEN) {
                                    Icon(
                                        imageVector = Icons.Rounded.AllInclusive,
                                        contentDescription = stringResource(R.string.cd_unlimited_tries),
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = stringResource(R.string.game_zen_badge),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                } else {
                                    repeat(game.maxMistakes) { idx ->
                                        val alive = idx >= game.mistakes
                                        val heartScale by animateFloatAsState(
                                            targetValue = if (alive) 1f else 0.78f,
                                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                            label = "heart_scale_$idx"
                                        )
                                        Icon(
                                            imageVector = if (alive) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            contentDescription = null,
                                            tint = if (alive) MaterialTheme.colorScheme.error
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f),
                                            modifier = Modifier
                                                .size(21.dp)
                                                .scale(heartScale)
                                        )
                                    }
                                }
                            }

                            // Progress & moves
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = stringResource(R.string.game_safe_progress, game.revealedSafeCount, game.totalSafeCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = stringResource(R.string.game_moves_format, game.moves),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { safeProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp),
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            strokeCap = StrokeCap.Square
                        )
                    }
                }

                // Non-color-only accessible mistake callout pill
                val mistakeIndex = game.lastMistakeCell
                AnimatedVisibility(
                    visible = mistakeIndex != null && game.status == GameStatus.IN_PROGRESS,
                    enter = fadeIn() + slideInVertically { -it / 2 },
                    exit = fadeOut()
                ) {
                    if (mistakeIndex != null) {
                        val coord = coordinateLabel(mistakeIndex, game.size)
                        val triesLeft = (game.maxMistakes - game.mistakes).coerceAtLeast(0)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("game_mistake_callout")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (game.mode == GameMode.ZEN) {
                                        stringResource(R.string.game_mistake_callout_zen, coord)
                                    } else {
                                        stringResource(R.string.game_mistake_callout, coord, triesLeft)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                // Sweep celebration pill
                AnimatedVisibility(
                    visible = sweepCount != null,
                    enter = fadeIn() + slideInVertically { -it / 2 },
                    exit = fadeOut() + slideOutVertically { -it / 2 }
                ) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondary,
                            shadowElevation = 2.dp
                        ) {
                            Text(
                                text = stringResource(R.string.game_sweep_callout, sweepCount ?: 0),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // 5-step hands-on FTUE tutorial strip (non-blocking, W12)
                AnimatedVisibility(visible = !profile.tutorialCompleted && sweepCount == null && game.activeHint == null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val tutRes = when (uiState.ftueStep) {
                                0 -> R.string.game_tutorial_tap
                                1 -> R.string.game_tutorial_read
                                2 -> R.string.game_tutorial_flag
                                3 -> R.string.game_tutorial_chord
                                else -> R.string.game_tutorial_hint
                            }
                            Text(
                                text = stringResource(tutRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    if (uiState.ftueStep < 4) onAdvanceTutorial() else onDismissTutorial()
                                },
                                modifier = Modifier.testTag("tutorial_next_button")
                            ) {
                                Text(
                                    if (uiState.ftueStep < 4) stringResource(R.string.game_ok)
                                    else stringResource(R.string.game_tutorial_got_it)
                                )
                            }
                        }
                    }
                }

                // Active 2-Stage Hint Explanation Card
                AnimatedVisibility(
                    visible = game.activeHint != null,
                    enter = fadeIn() + scaleIn(initialScale = 0.96f),
                    exit = fadeOut()
                ) {
                    game.activeHint?.let { hint ->
                        val coordLabel = coordinateLabel(hint.cellIndex, game.size)
                        val isRegionStage = hint.stage == HintStage.REGION_CONSTRAINT
                        val cardBg = when {
                            isRegionStage -> MaterialTheme.colorScheme.tertiaryContainer
                            hint.action == HintAction.REVEAL_SAFE -> MaterialTheme.colorScheme.secondaryContainer
                            hint.action == HintAction.FLAG_CAT -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.tertiaryContainer
                        }
                        val cardFg = when {
                            isRegionStage -> MaterialTheme.colorScheme.onTertiaryContainer
                            hint.action == HintAction.REVEAL_SAFE -> MaterialTheme.colorScheme.onSecondaryContainer
                            hint.action == HintAction.FLAG_CAT -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onTertiaryContainer
                        }
                        val cardBorder = when {
                            isRegionStage -> MaterialTheme.colorScheme.tertiary
                            hint.action == HintAction.REVEAL_SAFE -> MaterialTheme.colorScheme.secondary
                            hint.action == HintAction.FLAG_CAT -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.tertiary
                        }
                        val actionTitle = if (isRegionStage) {
                            val clueCoords = listOfNotNull(hint.sourceClueIndex, hint.secondaryClueIndex)
                                .joinToString(" & ") { coordinateLabel(it, game.size) }
                            if (clueCoords.isNotBlank()) {
                                "${stringResource(R.string.game_hint_stage_region)} · $clueCoords"
                            } else {
                                stringResource(R.string.game_hint_stage_region)
                            }
                        } else {
                            when (hint.action) {
                                HintAction.REVEAL_SAFE -> "${stringResource(R.string.game_mode_reveal)} · $coordLabel"
                                HintAction.FLAG_CAT -> "${stringResource(R.string.game_mode_flag)} · $coordLabel"
                                HintAction.REMOVE_WRONG_FLAG -> coordLabel
                            }
                        }
                        val actionIcon = when {
                            isRegionStage -> Icons.Rounded.Lightbulb
                            hint.action == HintAction.REVEAL_SAFE -> Icons.Rounded.CheckCircle
                            hint.action == HintAction.FLAG_CAT -> Icons.Rounded.Pets
                            else -> Icons.Rounded.Lightbulb
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cardBg,
                            border = BorderStroke(1.5.dp, cardBorder.copy(alpha = 0.7f)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("game_hint_card")
                        ) {
                            Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = actionIcon,
                                        contentDescription = null,
                                        tint = cardFg,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = actionTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = cardFg
                                        )
                                        Text(
                                            text = localizedHintReason(hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = cardFg.copy(alpha = 0.9f)
                                        )
                                    }
                                    if (isRegionStage) {
                                        TextButton(
                                            onClick = onAdvanceHintStage,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("game_hint_advance_button")
                                        ) {
                                            Text(
                                                text = stringResource(R.string.game_hint_reveal_exact),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = cardFg
                                            )
                                        }
                                    }
                                    IconButton(onClick = onDismissHint) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_dismiss_hint),
                                            tint = cardFg,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = uiState.statusBannerResId != null) {
                    uiState.statusBannerResId?.let { resId ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(resId),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onDismissStatusBanner) {
                                    Text(stringResource(R.string.game_ok))
                                }
                            }
                        }
                    }
                }
            }

            // Center Heirloom Board Container with subtle coordinate labels
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                val coordMargin = 16.dp
                val maxBoardSide = minOf(maxWidth - coordMargin, maxHeight - coordMargin)
                val gap = if (game.size >= 8) 4.dp else 6.dp
                val boardPadding = 10.dp
                val usable = maxBoardSide - boardPadding * 2
                val cellSize = ((usable - gap * (game.size - 1)) / game.size).coerceIn(22.dp, 58.dp)
                val colLabels = remember(game.size) { List(game.size) { ('A' + it).toString() } }
                val adjacency = remember(game.size) { GridMath.computeAdjacencyTable(game.size) }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Column headers (A, B, C...)
                    Row(
                        modifier = Modifier.padding(start = coordMargin + boardPadding, end = boardPadding, bottom = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(gap)
                    ) {
                        colLabels.forEach { ch ->
                            Text(
                                text = ch,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(cellSize)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Row headers (1, 2, 3...)
                        Column(
                            modifier = Modifier.padding(top = boardPadding, bottom = boardPadding, end = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(gap)
                        ) {
                            for (r in 1..game.size) {
                                Box(
                                    modifier = Modifier.size(width = coordMargin - 4.dp, height = cellSize),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = r.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                    )
                                }
                            }
                        }

                        // Elevated ceramic puzzle board tray
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = boardColors.trayBackground,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                                .testTag("game_board")
                        ) {
                            Column(
                                modifier = Modifier.padding(boardPadding),
                                verticalArrangement = Arrangement.spacedBy(gap)
                            ) {
                                for (r in 0 until game.size) {
                                    key(r) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                            for (c in 0 until game.size) {
                                                val idx = r * game.size + c
                                                key(idx) {
                                                    val cell = game.cells[idx]
                                                    val cellModel = remember(
                                                        cell.index,
                                                        cell.hasCat,
                                                        cell.revealed,
                                                        cell.flagged,
                                                        cell.adjacentCats
                                                    ) {
                                                        BoardCellUiModel(
                                                            index = cell.index,
                                                            hasCat = cell.hasCat,
                                                            revealed = cell.revealed,
                                                            flagged = cell.flagged,
                                                            adjacentCats = cell.adjacentCats
                                                        )
                                                    }
                                                    val hint = game.activeHint
                                                    val isHinted = hint != null &&
                                                        hint.stage == HintStage.EXACT_MOVE &&
                                                        hint.cellIndex == idx
                                                    val hintAction = if (isHinted) hint.action else null
                                                    val isHintSource = hint != null &&
                                                        (hint.sourceClueIndex == idx || hint.secondaryClueIndex == idx)
                                                    val isOpeningSpot = game.moves == 0 && idx == game.openingCell
                                                    val isJustMistake = game.lastMistakeCell == idx && cell.revealed && cell.hasCat
                                                    val isSatisfiedClue = cell.revealed && !cell.hasCat && cell.adjacentCats > 0 && run {
                                                        val neighbors = adjacency[idx]
                                                        var flaggedCount = 0
                                                        for (nIdx in neighbors) {
                                                            val nc = game.cells[nIdx]
                                                            if (nc.flagged || (nc.revealed && nc.hasCat)) {
                                                                flaggedCount++
                                                            }
                                                        }
                                                        flaggedCount == cell.adjacentCats
                                                    }
                                                    val autoShowCatOnWin = game.status == GameStatus.WON && cell.hasCat

                                                    BoardCell(
                                                        cell = cellModel,
                                                        size = game.size,
                                                        cellDp = cellSize,
                                                        skin = profile.equippedSkin,
                                                        colorBlindMode = settings.colorBlindMode,
                                                        reduceMotion = settings.reduceMotion,
                                                        isHinted = isHinted,
                                                        hintAction = hintAction,
                                                        isHintSource = isHintSource,
                                                        isOpeningSpot = isOpeningSpot,
                                                        isMistakeFlash = isJustMistake,
                                                        isSatisfiedClue = isSatisfiedClue,
                                                        autoShowCatOnWin = autoShowCatOnWin,
                                                        onTap = { onCellTap(idx) },
                                                        onLongPress = { onCellLongPress(idx) },
                                                        onDoubleTap = { onCellDoubleTap(idx) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom One-Handed Controls Bar (or Peek Return pill if inspecting finished board)
            if (game.status != GameStatus.IN_PROGRESS && peekingBoard) {
                Button(
                    onClick = { peekingBoard = false },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .heightIn(min = 52.dp)
                        .testTag("peek_back_to_results_button")
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.game_back_to_results))
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Undo button (>= 48dp touch target)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 2.dp
                    ) {
                        IconButton(
                            onClick = onUndo,
                            enabled = game.canUndo && !uiState.paused,
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("game_undo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = stringResource(R.string.game_undo_cd),
                                tint = if (game.canUndo && !uiState.paused) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                }
                            )
                        }
                    }

                    // Reveal / Flag Cat Switch
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 3.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ModeChip(
                                label = stringResource(R.string.game_mode_reveal),
                                selected = !game.flagMode,
                                onClick = { if (game.flagMode) onToggleFlagMode() },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.TouchApp,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                testTag = "mode_reveal_button",
                                modifier = Modifier.weight(1f)
                            )
                            ModeChip(
                                label = stringResource(R.string.game_mode_flag),
                                selected = game.flagMode,
                                onClick = { if (!game.flagMode) onToggleFlagMode() },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Pets,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                testTag = "mode_flag_button",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Tactile Hint Keycap Button (consumes free hints first, then optional rewarded ad)
                    val hasFreeHints = profile.freeHintsRemaining > 0
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
                        modifier = Modifier.height(56.dp)
                    ) {
                        Button(
                            onClick = onRequestHint,
                            enabled = !uiState.hintAdLoading,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .padding(bottom = 3.dp)
                                .height(53.dp)
                                .testTag("game_hint_button")
                        ) {
                            if (uiState.hintAdLoading) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (hasFreeHints) Icons.Rounded.Lightbulb else Icons.Rounded.PlayCircle,
                                    contentDescription = stringResource(R.string.game_hint),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(Modifier.width(5.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = stringResource(R.string.game_hint),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (hasFreeHints) {
                                        stringResource(R.string.game_hint_free_count, profile.freeHintsRemaining)
                                    } else {
                                        stringResource(R.string.game_hint_ad_badge)
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        lineHeight = 10.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Win Confetti Celebration
        CozyConfettiOverlay(
            active = game.status == GameStatus.WON,
            reduceMotion = settings.reduceMotion,
            modifier = Modifier.fillMaxSize()
        )

        // Pause Modal
        if (uiState.paused) {
            Dialog(onDismissRequest = { onPauseToggle(false) }) {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VectorCatBadge(
                            skin = profile.equippedSkin,
                            size = 58.dp,
                            animateIdle = true,
                            reduceMotion = settings.reduceMotion
                        )
                        Text(
                            text = stringResource(R.string.game_pause),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.settings_sound), style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = settings.soundEnabled, onCheckedChange = onToggleSound)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.settings_haptics), style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = settings.hapticsEnabled, onCheckedChange = onToggleHaptics)
                        }
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { onPauseToggle(false) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().testTag("pause_resume_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.game_resume))
                        }
                        OutlinedButton(
                            onClick = onRestart,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().testTag("pause_restart_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.game_restart))
                        }
                        TextButton(
                            onClick = onExitHome,
                            modifier = Modifier.fillMaxWidth().testTag("pause_home_button")
                        ) {
                            Icon(Icons.Rounded.Home, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.game_quit_home))
                        }
                    }
                }
            }
        }

        // Win / Loss Result Modal (hidden while user inspects board with Peek)
        AnimatedVisibility(
            visible = game.status != GameStatus.IN_PROGRESS && !peekingBoard,
            enter = fadeIn(tween(240)),
            exit = fadeOut()
        ) {
            val finalElapsedMs by elapsedMsFlow.collectAsStateWithLifecycle()
            val isDailyMode = game.mode == GameMode.DAILY
            val canRetryLoss = !(isDailyMode && uiState.dailyAttemptsExhausted)
            if (game.status == GameStatus.WON) {
                ResultDialog(
                    isWin = true,
                    isDailyMode = isDailyMode,
                    canRetry = true,
                    paws = uiState.lastPawsEarned.coerceAtLeast(game.computePaws()),
                    yarnEarned = uiState.lastYarnEarned,
                    moves = game.moves,
                    durationMs = finalElapsedMs,
                    skin = profile.equippedSkin,
                    reduceMotion = settings.reduceMotion,
                    canRevive = false,
                    reviveLoading = false,
                    onRevive = {},
                    onPeekBoard = { peekingBoard = true },
                    onPrimary = if (isDailyMode) onExitHome else onNextLevel,
                    onSecondary = onRestart,
                    onHome = onExitHome
                )
            } else if (game.status == GameStatus.LOST) {
                ResultDialog(
                    isWin = false,
                    isDailyMode = isDailyMode,
                    canRetry = canRetryLoss,
                    paws = 0,
                    yarnEarned = 0,
                    moves = game.moves,
                    durationMs = finalElapsedMs,
                    skin = profile.equippedSkin,
                    reduceMotion = settings.reduceMotion,
                    canRevive = !game.revived && game.mode != GameMode.ZEN,
                    reviveLoading = uiState.reviveAdLoading,
                    onRevive = onRequestSecondChance,
                    onPeekBoard = { peekingBoard = true },
                    onPrimary = if (canRetryLoss) onRestart else onExitHome,
                    onSecondary = onExitHome,
                    onHome = onExitHome
                )
            }
        }
    }
}

private fun coordinateLabel(index: Int, size: Int): String {
    val colChar = ('A' + GridMath.col(index, size))
    val rowNum = GridMath.row(index, size) + 1
    return "$colChar$rowNum"
}

@Composable
private fun HudTierAndTimer(
    tier: Int,
    size: Int,
    elapsedMsFlow: StateFlow<Long>
) {
    val elapsedMs by elapsedMsFlow.collectAsStateWithLifecycle()
    Text(
        text = "${stringResource(R.string.game_tier_format, tier, size)} · ${CampaignCatalog.formatDuration(elapsedMs)}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun localizedHintReason(hint: HintSuggestion): String {
    return when (hint.reasonKey) {
        HintReason.OPENING_SAFE -> stringResource(R.string.hint_opening_safe)
        HintReason.REMOVE_WRONG_FLAG -> stringResource(R.string.hint_remove_wrong_flag)
        HintReason.DIRECT_ALL_SAFE -> stringResource(R.string.hint_direct_all_safe, hint.reasonClueValue)
        HintReason.DIRECT_ALL_CATS -> stringResource(R.string.hint_direct_all_cats, hint.reasonClueValue, hint.reasonSecondaryValue)
        HintReason.SUBSET_SAFE -> stringResource(R.string.hint_subset_safe)
        HintReason.SUBSET_CAT -> stringResource(R.string.hint_subset_cat)
        HintReason.OVERLAP_SAFE -> stringResource(R.string.hint_overlap_safe)
        HintReason.OVERLAP_CAT -> stringResource(R.string.hint_overlap_cat)
        HintReason.GLOBAL_SAFE -> stringResource(R.string.hint_global_safe)
        HintReason.GLOBAL_CAT -> stringResource(R.string.hint_global_cat)
        HintReason.CONTRADICTION_SAFE -> stringResource(R.string.hint_contradiction_safe)
        HintReason.CONTRADICTION_CAT -> stringResource(R.string.hint_contradiction_cat)
        HintReason.REVEAL_SAFE_TIEBREAK -> stringResource(R.string.hint_tiebreak_safe)
        HintReason.FLAG_CAT_TIEBREAK -> stringResource(R.string.hint_tiebreak_cat)
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(17.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BoardCell(
    cell: BoardCellUiModel,
    size: Int,
    cellDp: Dp,
    skin: CatSkin,
    colorBlindMode: Boolean,
    reduceMotion: Boolean,
    isHinted: Boolean,
    hintAction: HintAction?,
    isHintSource: Boolean,
    isOpeningSpot: Boolean,
    isMistakeFlash: Boolean,
    isSatisfiedClue: Boolean,
    autoShowCatOnWin: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onDoubleTap: () -> Unit
) {
    val boardColors = WhiskerTheme.boardColors
    val row = GridMath.row(cell.index, size) + 1
    val col = GridMath.col(cell.index, size) + 1
    val cdText = when {
        !cell.revealed && cell.flagged -> stringResource(R.string.cd_cell_flagged, row, col)
        !cell.revealed -> stringResource(R.string.cd_cell_covered, row, col)
        cell.hasCat -> stringResource(R.string.cd_cell_cat, row, col)
        cell.adjacentCats == 0 -> stringResource(R.string.cd_cell_revealed_zero, row, col)
        else -> stringResource(R.string.cd_cell_revealed_number, row, col, cell.adjacentCats)
    }

    val revealScale by animateFloatAsState(
        targetValue = if (cell.revealed || autoShowCatOnWin) 1f else 0.985f,
        animationSpec = if (reduceMotion) tween(0) else spring(
            dampingRatio = 0.58f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "cell_reveal_scale"
    )

    val hintPulse = if (isHinted && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "hint_pulse")
        val p by transition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(tween(620), RepeatMode.Reverse),
            label = "pulse_val"
        )
        p
    } else 1f

    val bgColor = when {
        isMistakeFlash -> MaterialTheme.colorScheme.errorContainer
        cell.revealed && cell.hasCat -> MaterialTheme.colorScheme.errorContainer
        isHinted && hintAction == HintAction.FLAG_CAT -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
        isHinted && hintAction == HintAction.REVEAL_SAFE -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f)
        isHinted && hintAction == HintAction.REMOVE_WRONG_FLAG -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
        autoShowCatOnWin -> MaterialTheme.colorScheme.secondaryContainer
        cell.revealed -> boardColors.tileRevealed
        cell.flagged -> boardColors.tileFlagged
        else -> boardColors.tileCovered
    }

    val borderColor = when {
        isHinted && hintAction == HintAction.FLAG_CAT -> MaterialTheme.colorScheme.error
        isHinted && hintAction == HintAction.REVEAL_SAFE -> MaterialTheme.colorScheme.secondary
        isHinted && hintAction == HintAction.REMOVE_WRONG_FLAG -> MaterialTheme.colorScheme.tertiary
        isHinted -> boardColors.hintHighlight
        isHintSource -> boardColors.hintHighlight
        isOpeningSpot -> MaterialTheme.colorScheme.secondary
        autoShowCatOnWin -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
        cell.revealed -> boardColors.tileBorder.copy(alpha = 0.42f)
        cell.flagged -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        else -> boardColors.tileCoveredBorder
    }

    val corner = if (size >= 8) 9.dp else 13.dp
    val bevelBottom = if (!cell.revealed && !autoShowCatOnWin) 3.dp else 0.dp
    val fontSize = when {
        size >= 9 -> 15.sp
        size >= 8 -> 17.sp
        size >= 7 -> 19.sp
        else -> 22.sp
    }

    Box(
        modifier = Modifier
            .size(cellDp)
            .scale(if (isHinted) hintPulse else revealScale)
            .clip(RoundedCornerShape(corner))
            .background(
                if (!cell.revealed && !autoShowCatOnWin) {
                    if (cell.flagged) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    else boardColors.tileCoveredBevel
                } else Color.Transparent
            )
            .semantics { contentDescription = cdText }
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress,
                onDoubleClick = onDoubleTap
            )
            .testTag("cell_${cell.index}"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(corner),
            color = bgColor,
            border = BorderStroke(
                width = if (isHinted || isHintSource || isOpeningSpot) 2.5.dp else 1.dp,
                color = borderColor
            ),
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bevelBottom)
        ) {
            Box(
                modifier = if (!cell.revealed && !cell.flagged && !autoShowCatOnWin) {
                    Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (boardColors.isDark) 0.06f else 0.35f),
                                Color.Transparent
                            )
                        )
                    )
                } else Modifier,
                contentAlignment = Alignment.Center
            ) {
                when {
                    autoShowCatOnWin -> {
                        VectorCatBadge(
                            skin = skin,
                            size = cellDp * 0.74f,
                            spooked = false
                        )
                    }
                    isHinted && hintAction == HintAction.REMOVE_WRONG_FLAG && !cell.revealed && cell.flagged -> {
                        Box(contentAlignment = Alignment.Center) {
                            VectorCatBadge(
                                skin = skin,
                                size = cellDp * 0.70f,
                                spooked = false
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.hint_remove_wrong_flag),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(cellDp * 0.52f)
                            )
                        }
                    }
                    !cell.revealed && cell.flagged -> {
                        VectorCatBadge(
                            skin = skin,
                            size = cellDp * 0.74f,
                            spooked = false
                        )
                    }
                    isHinted && hintAction == HintAction.FLAG_CAT && !cell.revealed -> {
                        Icon(
                            imageVector = Icons.Rounded.Pets,
                            contentDescription = stringResource(R.string.game_mode_flag),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(cellDp * 0.46f)
                        )
                    }
                    isHinted && hintAction == HintAction.REVEAL_SAFE && !cell.revealed -> {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(R.string.game_mode_reveal),
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(cellDp * 0.44f)
                        )
                    }
                    !cell.revealed && isOpeningSpot -> {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = stringResource(R.string.cd_opening_spot),
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(cellDp * 0.44f)
                        )
                    }
                    cell.revealed && cell.hasCat -> {
                        VectorCatBadge(
                            skin = skin,
                            size = cellDp * 0.78f,
                            spooked = true
                        )
                    }
                    cell.revealed && cell.adjacentCats > 0 -> {
                        val color = boardColors.cluePalette.getOrElse(cell.adjacentCats) {
                            MaterialTheme.colorScheme.onSurface
                        }
                        val clueAlpha = if (isSatisfiedClue && !isHintSource) 0.38f else 1f
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.alpha(clueAlpha)
                        ) {
                            Text(
                                text = cell.adjacentCats.toString(),
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = fontSize,
                                color = color,
                                lineHeight = fontSize
                            )
                            if (colorBlindMode) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    repeat(minOf(cell.adjacentCats, 3)) {
                                        Box(
                                            modifier = Modifier
                                                .size(3.dp)
                                                .background(color, CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    cell.revealed && cell.adjacentCats == 0 -> {
                        // Gentle dot marks cleared empty meadow tiles so they clearly look revealed
                        Box(
                            modifier = Modifier
                                .size((cellDp * 0.14f).coerceIn(4.dp, 7.dp))
                                .background(
                                    color = boardColors.tileBorder.copy(alpha = if (boardColors.isDark) 0.45f else 0.65f),
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultDialog(
    isWin: Boolean,
    isDailyMode: Boolean,
    canRetry: Boolean,
    paws: Int,
    yarnEarned: Int,
    moves: Int,
    durationMs: Long,
    skin: CatSkin,
    reduceMotion: Boolean,
    canRevive: Boolean,
    reviveLoading: Boolean,
    onRevive: () -> Unit,
    onPeekBoard: () -> Unit,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
    onHome: () -> Unit
) {
    Dialog(onDismissRequest = {}) {
        Card(
            shape = RoundedCornerShape(30.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.shadow(16.dp, RoundedCornerShape(30.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Radiant sunburst behind victorious cat mascot
                Box(
                    modifier = Modifier.size(116.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isWin) {
                        WinSunburst(
                            color = WhiskerTheme.boardColors.goldPaw,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    VectorCatBadge(
                        skin = skin,
                        size = 84.dp,
                        spooked = !isWin,
                        animateIdle = isWin,
                        reduceMotion = reduceMotion
                    )
                }

                Text(
                    text = if (isWin) stringResource(R.string.game_won_title) else stringResource(R.string.game_lost_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isWin) stringResource(R.string.game_won_subtitle) else stringResource(R.string.game_lost_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (isWin) {
                    // Staggered spring-pop golden paw rating
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        repeat(3) { idx ->
                            val earned = idx < paws
                            val scaleAnim = remember { Animatable(if (reduceMotion) 1f else 0.4f) }
                            LaunchedEffect(paws) {
                                if (!reduceMotion) {
                                    delay(idx * 130L)
                                    scaleAnim.animateTo(
                                        targetValue = 1f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                            PawBadge(
                                filled = earned,
                                tint = WhiskerTheme.boardColors.goldPaw,
                                size = 38.dp,
                                modifier = Modifier.scale(scaleAnim.value)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            YarnBadge(tint = WhiskerTheme.boardColors.yarnAccent, size = 18.dp)
                            Text(
                                text = stringResource(R.string.game_yarn_earned, yarnEarned),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Text(
                    text = "${stringResource(R.string.game_moves_format, moves)} · ${CampaignCatalog.formatDuration(durationMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!isWin && canRevive) {
                    Button(
                        onClick = onRevive,
                        enabled = !reviveLoading,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("result_revive_button")
                    ) {
                        if (reviveLoading) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = stringResource(R.string.game_revive),
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = stringResource(R.string.game_revive_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                val primaryLabel = when {
                    isWin && isDailyMode -> stringResource(R.string.game_quit_home)
                    isWin -> stringResource(R.string.game_next_level)
                    canRetry -> stringResource(R.string.game_retry)
                    else -> stringResource(R.string.game_quit_home)
                }

                Button(
                    onClick = onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 13.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("result_primary_button")
                ) {
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isWin) {
                        OutlinedButton(
                            onClick = onSecondary,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.game_retry))
                        }
                    }
                    OutlinedButton(
                        onClick = onPeekBoard,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("result_peek_button")
                    ) {
                        Text(stringResource(R.string.game_peek_board))
                    }
                    if (!(isWin && isDailyMode) && (isWin || canRetry)) {
                        OutlinedButton(
                            onClick = onHome,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("result_home_button")
                        ) {
                            Text(stringResource(R.string.nav_home))
                        }
                    }
                }
            }
        }
    }
}
