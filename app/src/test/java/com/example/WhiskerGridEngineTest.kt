package com.example

import com.example.core.common.CampaignCatalog
import com.example.core.game.GameEngine
import com.example.core.game.GridMath
import com.example.core.game.HintEngine
import com.example.core.game.LevelGenerator
import com.example.core.game.LogicSolver
import com.example.core.game.SeedPack
import com.example.core.model.GameAction
import com.example.core.model.GameMode
import com.example.core.model.GameStatus
import com.example.core.model.HintAction
import com.example.core.model.HintStage
import com.example.core.model.SolveTechnique
import com.example.data.ads.AdEntitlementState
import com.example.data.ads.Clock
import com.example.data.ads.FrequencyCapper
import com.example.data.ads.LocalAdEntitlementManager
import com.example.data.feedback.CatSynth
import com.example.data.notifications.DailyReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

class WhiskerGridEngineTest {

    @Test
    fun `deterministic seed generates identical board`() {
        val a = LevelGenerator.generateCampaignLevel(12)
        val b = LevelGenerator.generateCampaignLevel(12)
        assertEquals(a.levelId, b.levelId)
        assertEquals(a.size, b.size)
        assertEquals(a.cats, b.cats)
        assertEquals(a.openingCell, b.openingCell)
        assertEquals(a.maxTechnique, b.maxTechnique)
        assertTrue(a.uniqueSolution)
        assertFalse(a.requiresGuess)
    }

    @Test
    fun `generated boards across all tiers are uniquely solvable with zero guessing`() {
        val tiers = listOf(1, 2, 3, 4, 5)
        for (tier in tiers) {
            repeat(60) { i ->
                val seed = 5000L + tier * 1000L + i
                val level = LevelGenerator.generate(seed = seed, tier = tier)
                val clues = GridMath.computeClues(level.size, level.cats)

                assertEquals("Cat count mismatch", level.catCount, level.cats.size)
                assertFalse("Opening cell must be safe", level.openingCell in level.cats)
                assertTrue("All cats in bounds", level.cats.all { it in 0 until level.totalCells })
                assertTrue("Clues within 0..8", clues.all { it in 0..8 })
                assertTrue("Board must declare uniqueSolution", level.uniqueSolution)
                assertFalse("Board must not require guessing", level.requiresGuess)
                assertTrue(
                    "Max technique must be <= CONTRADICTION on tier $tier",
                    level.maxTechnique.rank <= SolveTechnique.CONTRADICTION.rank
                )

                val report = LogicSolver.solve(
                    size = level.size,
                    clues = clues,
                    totalCats = level.catCount,
                    openingCell = level.openingCell,
                    maxAllowedTechnique = SolveTechnique.CONTRADICTION
                )
                assertTrue("Tier $tier seed $seed must solve strictly without peeking", report.solved)
                assertTrue("Tier $tier seed $seed must be unique", report.uniqueSolution)
                assertFalse("Tier $tier seed $seed must not require guessing", report.requiresGuess)

                val openingReveal = LevelGenerator.measureOpeningRevealSize(
                    size = level.size,
                    cats = level.cats,
                    clues = clues,
                    start = level.openingCell
                )
                assertTrue(
                    "Opening reveal ($openingReveal/${level.safeCount}) should not clear almost the whole board on tier $tier",
                    openingReveal <= (level.safeCount * 0.65f).toInt().coerceAtLeast(3)
                )
            }
        }
    }

    @Test
    fun `campaign golden 50 seeds solve uniquely under strict debug mode`() {
        val prevStrict = LevelGenerator.strictDebugMode
        LevelGenerator.strictDebugMode = true
        try {
            val goldenLevels = (1..10).flatMap { ch ->
                val base = (ch - 1) * 30
                listOf(base + 1, base + 7, base + 15, base + 23, base + 30)
            }
            assertEquals(50, goldenLevels.size)
            for (lvlNum in goldenLevels) {
                val level = LevelGenerator.generateCampaignLevel(lvlNum)
                assertTrue(
                    "Golden campaign level $lvlNum must be uniquely solvable by logic",
                    LogicSolver.isUniquelySolvableByLogic(level.size, level.cats, level.openingCell)
                )
            }
        } finally {
            LevelGenerator.strictDebugMode = prevStrict
        }
    }

    @Test
    fun `backtracking counter detects ambiguous non-unique clues`() {
        // 2x2 grid with 1 cat and no revealed clues -> 4 solutions (stops at maxSolutions = 2)
        val solutions = LogicSolver.countSolutions(
            size = 2,
            clues = intArrayOf(0, 1, 1, 1),
            revealed = booleanArrayOf(false, false, false, false),
            initialKnown = intArrayOf(0, 0, 0, 0),
            totalCats = 1,
            maxSolutions = 2
        )
        assertEquals(2, solutions)

        // With cell 0 revealed as clue=1, still 3 possible positions for the cat -> ambiguous
        val partial = LogicSolver.countSolutions(
            size = 2,
            clues = intArrayOf(1, 0, 1, 1),
            revealed = booleanArrayOf(true, false, false, false),
            initialKnown = intArrayOf(LogicSolver.SAFE, 0, 0, 0),
            totalCats = 1,
            maxSolutions = 2
        )
        assertEquals(2, partial)

        // With cells 0, 1, 2 revealed SAFE, only cell 3 can be the cat -> exactly 1 solution
        val unique = LogicSolver.countSolutions(
            size = 2,
            clues = intArrayOf(1, 1, 1, 0),
            revealed = booleanArrayOf(true, true, true, false),
            initialKnown = intArrayOf(LogicSolver.SAFE, LogicSolver.SAFE, LogicSolver.SAFE, 0),
            totalCats = 1,
            maxSolutions = 2
        )
        assertEquals(1, unique)
    }

    @Test
    fun `seed pack fallback boards are valid bounds-checked levels`() {
        for (tier in 1..5) {
            val fb = SeedPack.fallbackForTier(tier, seed = 999L, campaignNumber = 0, chapter = 0, isBoss = false)
            assertEquals(fb.catCount, fb.cats.size)
            assertFalse(fb.openingCell in fb.cats)
            assertTrue(fb.cats.all { it in 0 until fb.totalCells })
        }
    }

    @Test
    fun `campaign boss levels scale up board size`() {
        val normal = LevelGenerator.generateCampaignLevel(29)
        val boss = LevelGenerator.generateCampaignLevel(30)
        assertTrue(boss.isBoss)
        assertTrue(boss.size >= normal.size)
    }

    @Test
    fun `flood fill reveal and win detection work correctly`() {
        val level = LevelGenerator.generateCampaignLevel(1)
        var state = GameEngine.createState(level, GameMode.CAMPAIGN)

        state = GameEngine.reduce(state, GameAction.Reveal(level.openingCell)).state
        assertTrue(state.revealedSafeCount >= 1)
        assertEquals(0, state.mistakes)

        for (cell in state.cells) {
            if (!cell.hasCat && !cell.revealed) {
                state = GameEngine.reduce(state, GameAction.Reveal(cell.index)).state
            }
        }
        assertEquals(GameStatus.WON, state.status)
        assertEquals(3, state.computePaws())
    }

    @Test
    fun `three mistakes lose campaign level and revive restores play`() {
        val level = LevelGenerator.generateCampaignLevel(1)
        var state = GameEngine.createState(level, GameMode.CAMPAIGN)
        val cats = level.cats.take(3)
        cats.forEach { catIdx ->
            state = GameEngine.reduce(state, GameAction.Reveal(catIdx)).state
        }
        assertEquals(GameStatus.LOST, state.status)

        val revived = GameEngine.reduce(state, GameAction.Revive).state
        assertEquals(GameStatus.IN_PROGRESS, revived.status)
        assertTrue(revived.revived)
        assertEquals(2, revived.mistakes)
    }

    @Test
    fun `multi-step undo reverts reveal, flag, and chord atomically while enforcing campaign fairness and cap`() {
        val level = LevelGenerator.generateCampaignLevel(1)
        var state = GameEngine.createState(level, GameMode.CAMPAIGN)
        assertFalse(state.canUndo)

        // Step 1: safe reveal (potentially flood-fill)
        state = GameEngine.reduce(state, GameAction.Reveal(level.openingCell)).state
        assertTrue(state.canUndo)
        assertEquals(1, state.undoHistory.size)
        val revealedAfterOpen = state.revealedSafeCount

        // Step 2: flag toggle
        val firstCat = level.cats.first()
        state = GameEngine.reduce(state, GameAction.ToggleFlag(firstCat)).state
        assertEquals(2, state.undoHistory.size)
        assertTrue(state.cells[firstCat].flagged)

        // Undo flag toggle
        val undo1 = GameEngine.reduce(state, GameAction.Undo)
        state = undo1.state
        assertFalse(state.cells[firstCat].flagged)
        assertEquals(revealedAfterOpen, state.revealedSafeCount)
        assertEquals(1, state.undoHistory.size)

        // Undo opening reveal
        state = GameEngine.reduce(state, GameAction.Undo).state
        assertEquals(0, state.revealedSafeCount)
        assertFalse(state.canUndo)

        // Campaign mistake must NOT push to undoHistory (keeps 3-heart stakes fair)
        val beforeMistakeHistorySize = state.undoHistory.size
        state = GameEngine.reduce(state, GameAction.Reveal(firstCat)).state
        assertEquals(1, state.mistakes)
        assertEquals(beforeMistakeHistorySize, state.undoHistory.size)

        // Restart clears undoHistory
        state = GameEngine.reduce(state, GameAction.ToggleFlag(level.cats.last())).state
        assertTrue(state.undoHistory.isNotEmpty())
        state = GameEngine.reduce(state, GameAction.Restart).state
        assertTrue(state.undoHistory.isEmpty())

        // Enforce MAX_UNDO_STEPS cap
        var capped = GameEngine.createState(level, GameMode.CAMPAIGN)
        repeat(GameEngine.MAX_UNDO_STEPS + 10) {
            capped = GameEngine.reduce(capped, GameAction.ToggleFlag(firstCat)).state
        }
        assertEquals(GameEngine.MAX_UNDO_STEPS, capped.undoHistory.size)
    }

    @Test
    fun `zen mode permits undoing accidental cat reveal and restores mistake counter`() {
        val level = LevelGenerator.generateCampaignLevel(2)
        var zen = GameEngine.createState(level, GameMode.ZEN)
        val catIdx = level.cats.first()

        zen = GameEngine.reduce(zen, GameAction.Reveal(catIdx)).state
        assertEquals(1, zen.mistakes)
        assertTrue(zen.cells[catIdx].revealed)
        assertTrue(zen.canUndo)

        zen = GameEngine.reduce(zen, GameAction.Undo).state
        assertEquals(0, zen.mistakes)
        assertFalse(zen.cells[catIdx].revealed)
        assertFalse(zen.canUndo)
    }

    @Test
    fun `chord reveal collapses into single undo entry`() {
        val level = LevelGenerator.generateCampaignLevel(1)
        var state = GameEngine.createState(level, GameMode.CAMPAIGN)
        state = GameEngine.reduce(state, GameAction.Reveal(level.openingCell)).state

        // Find a revealed clue tile whose cat neighbors are all unflagged yet, flag them, then chord
        val clueCell = state.cells.firstOrNull { cell ->
            cell.revealed && !cell.hasCat && cell.adjacentCats > 0 &&
                GridMath.neighbors(cell.index, state.size).any { n ->
                    !state.cells[n].revealed && !state.cells[n].hasCat
                }
        }
        if (clueCell != null) {
            val neighbors = GridMath.neighbors(clueCell.index, state.size)
            for (n in neighbors) {
                if (state.cells[n].hasCat && !state.cells[n].flagged) {
                    state = GameEngine.reduce(state, GameAction.ToggleFlag(n)).state
                }
            }
            val historyBeforeChord = state.undoHistory.size
            val revealedBeforeChord = state.revealedSafeCount
            state = GameEngine.reduce(state, GameAction.Chord(clueCell.index)).state
            if (state.revealedSafeCount > revealedBeforeChord && state.status == GameStatus.IN_PROGRESS) {
                assertEquals("Chord must produce 1 atomic undo entry", historyBeforeChord + 1, state.undoHistory.size)
                state = GameEngine.reduce(state, GameAction.Undo).state
                assertEquals(revealedBeforeChord, state.revealedSafeCount)
            }
        }
    }

    @Test
    fun `hint engine reuses LogicSolver deduction and supports two-stage progression`() {
        val level = LevelGenerator.generateCampaignLevel(3)
        val initial = GameEngine.createState(level, GameMode.CAMPAIGN)
        val firstHint = HintEngine.suggest(initial)
        assertNotNull(firstHint)
        assertEquals(level.openingCell, firstHint?.cellIndex)
        assertTrue(firstHint!!.isLogicalDeduction)
        assertEquals(HintStage.EXACT_MOVE, firstHint.stage)

        val afterOpen = GameEngine.reduce(initial, GameAction.Reveal(level.openingCell)).state
        if (afterOpen.status == GameStatus.IN_PROGRESS) {
            val nextHint = HintEngine.suggest(afterOpen)
            assertNotNull(nextHint)
            assertTrue(nextHint!!.cellIndex in afterOpen.cells.indices)
            if (nextHint.sourceClueIndex != null) {
                assertEquals(HintStage.REGION_CONSTRAINT, nextHint.stage)
                val shown = GameEngine.reduce(afterOpen, GameAction.ShowHint(nextHint)).state
                assertEquals(HintStage.REGION_CONSTRAINT, shown.activeHint?.stage)
                val advanced = GameEngine.reduce(shown, GameAction.AdvanceHintStage).state
                assertEquals(HintStage.EXACT_MOVE, advanced.activeHint?.stage)
            }
        }
    }

    @Test
    fun `hint engine never gives wrong action or mismatched source clue across 30 campaign levels`() {
        for (levelNum in 1..30) {
            val level = LevelGenerator.generateCampaignLevel(levelNum)
            var state = GameEngine.createState(level, GameMode.CAMPAIGN)

            // Also verify wrong flag on opening cell is caught first
            val wrongOpening = GameEngine.reduce(state, GameAction.ToggleFlag(level.openingCell)).state
            val fixHint = HintEngine.suggest(wrongOpening)
            assertNotNull("Expected fix hint for level $levelNum", fixHint)
            assertEquals(HintAction.REMOVE_WRONG_FLAG, fixHint!!.action)
            assertEquals(level.openingCell, fixHint.cellIndex)

            var steps = 0
            while (state.status == GameStatus.IN_PROGRESS && steps++ < 200) {
                val hint = HintEngine.suggest(state)
                assertNotNull("Expected hint on level $levelNum step $steps", hint)
                val targetCell = state.cells[hint!!.cellIndex]
                when (hint.action) {
                    HintAction.REVEAL_SAFE -> {
                        assertFalse("Safe hint pointed at cat on level $levelNum", targetCell.hasCat)
                        assertFalse("Safe hint pointed at revealed tile", targetCell.revealed)
                        state = GameEngine.reduce(state, GameAction.Reveal(hint.cellIndex)).state
                    }
                    HintAction.FLAG_CAT -> {
                        assertTrue("Flag hint pointed at safe tile on level $levelNum", targetCell.hasCat)
                        assertFalse("Flag hint pointed at already flagged tile", targetCell.flagged)
                        state = GameEngine.reduce(state, GameAction.ToggleFlag(hint.cellIndex)).state
                    }
                    HintAction.REMOVE_WRONG_FLAG -> {
                        assertTrue("Unflag hint pointed at unflagged tile", targetCell.flagged)
                        assertFalse("Unflag hint pointed at actual cat", targetCell.hasCat)
                        state = GameEngine.reduce(state, GameAction.ToggleFlag(hint.cellIndex)).state
                    }
                }
                hint.sourceClueIndex?.let { src ->
                    assertEquals(
                        "Hint reasonClueValue mismatch on level $levelNum",
                        state.cells[src].adjacentCats,
                        hint.reasonClueValue
                    )
                    assertTrue(
                        "Hint target must touch sourceClueIndex on level $levelNum",
                        hint.cellIndex in GridMath.neighbors(src, state.size)
                    )
                }
            }
            assertEquals("Level $levelNum should solve cleanly via hints", GameStatus.WON, state.status)
            assertEquals("Hints should cause zero mistakes on level $levelNum", 0, state.mistakes)
        }
    }

    @Test
    fun `frequency capper is pure, enforces caps, and respects adsRemoved entitlement`() {
        var fakeTime = 1_000_000L
        var removed = false
        val clock = Clock { fakeTime }
        val capper = FrequencyCapper(
            minInterstitialGapMs = 90_000L,
            maxInterstitialsPerSession = 2,
            firstAdAfterLevel = 8,
            interstitialEveryNLevels = 3,
            retryFailsBeforeInterstitial = 3,
            clock = clock,
            isAdsRemoved = { removed }
        )

        // First ad ever after level 8
        assertFalse(capper.canShowLevelCompleteInterstitial(5, 3, isZenMode = false))
        // Never in Zen mode
        assertFalse(capper.canShowLevelCompleteInterstitial(10, 3, isZenMode = true))
        // Every 3rd win
        assertFalse(capper.canShowLevelCompleteInterstitial(10, 2, isZenMode = false))
        assertTrue(capper.canShowLevelCompleteInterstitial(10, 3, isZenMode = false))

        // Retry interstitial query must be PURE (calling repeatedly must NOT increment fail counter)
        assertFalse(capper.canShowRetryInterstitial(10))
        assertFalse(capper.canShowRetryInterstitial(10))
        capper.recordFail()
        capper.recordFail()
        assertFalse(capper.canShowRetryInterstitial(10))
        capper.recordFail()
        assertTrue(capper.canShowRetryInterstitial(10))

        // Ad-removal entitlement immediately suppresses all interstitials
        removed = true
        assertFalse(capper.canShowLevelCompleteInterstitial(10, 3, isZenMode = false))
        assertFalse(capper.canShowRetryInterstitial(10))
        removed = false

        val entitlement = LocalAdEntitlementManager(AdEntitlementState(adsRemoved = true, billingAvailable = false))
        assertTrue(entitlement.state.value.adsRemoved)
        assertFalse(entitlement.state.value.billingAvailable)

        // Record interstitial shown -> resets fail count and enforces 90s gap
        capper.recordInterstitialShown()
        assertFalse(capper.canShowRetryInterstitial(10))
        fakeTime += 45_000L
        assertFalse(capper.canShowLevelCompleteInterstitial(13, 3, isZenMode = false))
        fakeTime += 50_000L
        assertTrue(capper.canShowLevelCompleteInterstitial(13, 3, isZenMode = false))
        capper.recordInterstitialShown()

        // Hit session cap (2)
        fakeTime += 300_000L
        assertFalse(capper.canShowLevelCompleteInterstitial(16, 3, isZenMode = false))
    }

    @Test
    fun `daily seed and puzzle number are deterministic per utc date`() {
        val dates = listOf("2026-12-20", "2026-12-21", "2027-01-01", "1999-12-31", "2035-06-15", "")
        for (d in dates) {
            val s = CampaignCatalog.seedForDaily(d)
            assertTrue("Daily seed for '$d' must be positive ($s)", s > 0L)
        }
        assertEquals(CampaignCatalog.seedForDaily("2026-12-20"), CampaignCatalog.seedForDaily("2026-12-20"))
        assertTrue(CampaignCatalog.seedForDaily("2026-12-20") != CampaignCatalog.seedForDaily("2026-12-21"))

        assertEquals(1, CampaignCatalog.dailyPuzzleNumber("2026-01-01"))
        assertEquals(2, CampaignCatalog.dailyPuzzleNumber("2026-01-02"))
        assertEquals(355, CampaignCatalog.dailyPuzzleNumber("2026-12-21"))
        assertEquals(1, CampaignCatalog.dailyPuzzleNumber("invalid-date"))
    }

    @Test
    fun `cat sound synthesizer produces bounded audible waveforms and seamless ambient loop`() {
        val sounds = listOf(
            CatSynth.purrSamples(withTapClick = true),
            CatSynth.purrSamples(durationMs = 300, withShimmer = true),
            CatSynth.chirpSamples(ascending = true),
            CatSynth.chirpSamples(ascending = false),
            CatSynth.meowSamples(),
            CatSynth.hintChirpSamples(),
            CatSynth.softRejectionSamples(),
            CatSynth.undoSamples(),
            CatSynth.winMeowAndPurrSamples()
        )
        for (pcm in sounds) {
            assertTrue("Expected non-empty waveform", pcm.isNotEmpty())
            val maxAmp = pcm.maxOf { abs(it.toInt()) }
            assertTrue("Expected audible waveform (amp=$maxAmp)", maxAmp > 500)
            assertTrue("Expected no clipping (amp=$maxAmp)", maxAmp < Short.MAX_VALUE)
        }

        val ambient = CatSynth.ambientPadLoopSamples(loopSeconds = 4)
        assertEquals(CatSynth.SAMPLE_RATE * 4, ambient.size)
        val ambientPeak = ambient.maxOf { abs(it.toInt()) }
        assertTrue("Ambient loop must be audible ($ambientPeak)", ambientPeak > 300)
        assertTrue("Ambient loop must not clip ($ambientPeak)", ambientPeak < Short.MAX_VALUE)
        val seamJump = abs(ambient.first().toInt() - ambient.last().toInt())
        assertTrue("Ambient integer-cycle loop wrap must be smooth (jump=$seamJump)", seamJump < 400)
    }

    @Test
    fun `daily reminder scheduler computes 10am local trigger on same or next day`() {
        val tz = TimeZone.getTimeZone("UTC")
        val morning = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 21, 8, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val triggerSameDay = DailyReminderScheduler.nextTriggerAtMillis(morning.timeInMillis, tz)
        val resMorning = Calendar.getInstance(tz).apply { timeInMillis = triggerSameDay }
        assertEquals(21, resMorning.get(Calendar.DAY_OF_MONTH))
        assertEquals(10, resMorning.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, resMorning.get(Calendar.MINUTE))

        val afternoon = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 21, 14, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val triggerNextDay = DailyReminderScheduler.nextTriggerAtMillis(afternoon.timeInMillis, tz)
        val resNext = Calendar.getInstance(tz).apply { timeInMillis = triggerNextDay }
        assertEquals(22, resNext.get(Calendar.DAY_OF_MONTH))
        assertEquals(10, resNext.get(Calendar.HOUR_OF_DAY))
    }
}
