package com.example.core.model

enum class GameMode {
    CAMPAIGN,
    DAILY,
    ZEN
}

enum class GameStatus {
    IN_PROGRESS,
    WON,
    LOST
}

enum class SolveTechnique(val rank: Int, val label: String) {
    NAKED_ZERO(0, "Empty Meadow"),
    ALL_HIDDEN_ARE_CATS(1, "Full Corners"),
    ALL_HIDDEN_ARE_SAFE(2, "All Accounted"),
    SUBSET(3, "Subset Logic"),
    OVERLAP(4, "Region Overlap"),
    CONTRADICTION(5, "Proof by Conflict"),
    GUESS(6, "Leap of Faith")
}

enum class CatSkin(
    val id: String,
    val title: String,
    val costYarn: Int,
    val earLabel: String
) {
    GINGER("ginger", "Marmalade", 0, "Warm Tabby"),
    CALICO("calico", "Patches", 80, "Tri-Color"),
    TUXEDO("tuxedo", "Biscuit", 120, "Classic Suit"),
    SIAMESE("siamese", "Mochi", 180, "Cream Point"),
    MATCHA("matcha", "Yuzu", 240, "Garden Sage"),
    MIDNIGHT("midnight", "Nori", 320, "Velvet Dusk")
}

enum class ThemePreference(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class HintAction {
    REVEAL_SAFE,
    FLAG_CAT,
    REMOVE_WRONG_FLAG
}

enum class HintStage {
    REGION_CONSTRAINT,
    EXACT_MOVE
}

enum class HintReason {
    OPENING_SAFE,
    REMOVE_WRONG_FLAG,
    DIRECT_ALL_SAFE,
    DIRECT_ALL_CATS,
    SUBSET_SAFE,
    SUBSET_CAT,
    OVERLAP_SAFE,
    OVERLAP_CAT,
    GLOBAL_SAFE,
    GLOBAL_CAT,
    CONTRADICTION_SAFE,
    CONTRADICTION_CAT,
    REVEAL_SAFE_TIEBREAK,
    FLAG_CAT_TIEBREAK
}

data class HintSuggestion(
    val cellIndex: Int,
    val action: HintAction,
    val technique: SolveTechnique,
    val reason: String = "",
    val sourceClueIndex: Int? = null,
    val secondaryClueIndex: Int? = null,
    val reasonKey: HintReason = HintReason.OPENING_SAFE,
    val reasonClueValue: Int = 0,
    val reasonSecondaryValue: Int = 0,
    val isLogicalDeduction: Boolean = true,
    val stage: HintStage = HintStage.EXACT_MOVE
)

data class CellDiff(
    val index: Int,
    val prevRevealed: Boolean,
    val prevFlagged: Boolean
)

data class UndoEntry(
    val diffs: List<CellDiff>,
    val prevMistakes: Int,
    val prevMoves: Int
)

data class CellState(
    val index: Int,
    val hasCat: Boolean,
    val revealed: Boolean,
    val flagged: Boolean,
    val adjacentCats: Int
)

data class LevelDefinition(
    val levelId: Long,
    val campaignNumber: Int,
    val chapter: Int,
    val tier: Int,
    val size: Int,
    val catCount: Int,
    val cats: Set<Int>,
    val openingCell: Int,
    val maxTechnique: SolveTechnique,
    val guessCount: Int,
    val solutionDepth: Int,
    val isBoss: Boolean = false,
    val uniqueSolution: Boolean = true,
    val requiresGuess: Boolean = false
) {
    val totalCells: Int get() = size * size
    val safeCount: Int get() = totalCells - catCount
}

data class GameState(
    val levelId: Long,
    val campaignNumber: Int,
    val mode: GameMode,
    val tier: Int,
    val size: Int,
    val catCount: Int,
    val openingCell: Int,
    val maxTechnique: SolveTechnique,
    val cells: List<CellState>,
    val mistakes: Int = 0,
    val maxMistakes: Int = 3,
    val hintsUsed: Int = 0,
    val moves: Int = 0,
    val elapsedMs: Long = 0L,
    val flagMode: Boolean = false,
    val revived: Boolean = false,
    val activeHint: HintSuggestion? = null,
    val status: GameStatus = GameStatus.IN_PROGRESS,
    val lastMistakeCell: Int? = null,
    val lastRevealedCells: Set<Int> = emptySet(),
    val undoHistory: List<UndoEntry> = emptyList()
) {
    val revealedSafeCount: Int get() = cells.count { it.revealed && !it.hasCat }
    val totalSafeCount: Int get() = cells.size - catCount
    val flaggedCount: Int get() = cells.count { it.flagged }
    val remainingCatsEstimate: Int get() = (catCount - flaggedCount).coerceAtLeast(0)
    val canUndo: Boolean get() = undoHistory.isNotEmpty() && status == GameStatus.IN_PROGRESS

    fun computePaws(): Int {
        if (status != GameStatus.WON) return 0
        return when {
            mistakes == 0 && hintsUsed == 0 -> 3
            mistakes <= 1 && hintsUsed <= 1 -> 2
            else -> 1
        }
    }
}

sealed interface GameAction {
    data class Reveal(val index: Int) : GameAction
    data class ToggleFlag(val index: Int) : GameAction
    data class Chord(val index: Int) : GameAction
    data object ToggleFlagMode : GameAction
    data class ShowHint(val hint: HintSuggestion) : GameAction
    data object AdvanceHintStage : GameAction
    data object DismissHint : GameAction
    data object Undo : GameAction
    data object Revive : GameAction
    data object Restart : GameAction
    data class TickElapsed(val deltaMs: Long) : GameAction
}

sealed interface GameEvent {
    data class CellsRevealed(val indices: List<Int>, val floodFill: Boolean) : GameEvent
    data class FlagToggled(val index: Int, val flagged: Boolean) : GameEvent
    data class MistakeMade(val index: Int, val totalMistakes: Int) : GameEvent
    data class ChordRejected(val index: Int) : GameEvent
    data class HintShown(val hint: HintSuggestion) : GameEvent
    data object Undone : GameEvent
    data object Revived : GameEvent
    data class LevelWon(val paws: Int, val yarnReward: Int) : GameEvent
    data object LevelLost : GameEvent
}

data class GameStepResult(
    val state: GameState,
    val events: List<GameEvent>
)

data class ChapterInfo(
    val number: Int,
    val title: String,
    val subtitle: String,
    val tier: Int,
    val size: Int,
    val firstLevel: Int,
    val lastLevel: Int
)

data class AchievementInfo(
    val id: String,
    val title: String,
    val description: String,
    val unlocked: Boolean,
    val progress: Float
)

data class LevelProgressSummary(
    val campaignNumber: Int,
    val bestPaws: Int,
    val bestTimeMs: Long,
    val clearedCount: Int
)

data class DailyState(
    val utcDateKey: String,
    val levelSeed: Long,
    val attemptsUsed: Int,
    val maxAttempts: Int = 3,
    val completedToday: Boolean,
    val bonusClaimedToday: Boolean,
    val currentStreak: Int,
    val bestStreak: Int,
    val streakRepairUsedThisWeek: Boolean,
    val recentCompletedDays: Set<String>
)

data class SettingsState(
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val colorBlindMode: Boolean = false,
    val reduceMotion: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val preferredLanguage: String = "",
    val themePreference: ThemePreference = ThemePreference.LIGHT,
    val consentAds: Boolean = false,
    val consentAnalytics: Boolean = false,
    val installId: String = ""
)

enum class CatSticker(
    val id: String,
    val title: String,
    val costYarn: Int,
    val tagline: String
) {
    SUNBEAM_NAP("sunbeam_nap", "Sunbeam Nap", 0, "Starter · Sleepy warmth"),
    COFFEE_MUG("coffee_mug", "Espresso Whisker", 0, "Starter · Morning brew"),
    YARN_PLAY("yarn_play", "Yarn Pouncer", 40, "Cozy tangled joy"),
    PAPER_BOX("paper_box", "Cardboard King", 60, "If it fits, I sits"),
    GLASSES_SLEUTH("glasses_sleuth", "Tiny Detective", 80, "Master of clues"),
    FLOWER_CROWN("flower_crown", "Daisy Purr", 110, "Garden daydreams"),
    KNIT_SCARF("knit_scarf", "Autumn Scarf", 140, "Crisp porch breeze"),
    CROWN_ROYALE("crown_royale", "Royal Loaf", 180, "Golden nap royalty"),
    STAR_WIZARD("star_wizard", "Cosmic Cat", 220, "Stargazer magic"),
    MATCHA_TEACUP("matcha_teacup", "Matcha Teacup", 260, "Steaming zen sip")
}

enum class AvatarFrame(
    val id: String,
    val title: String,
    val costYarn: Int
) {
    TERRACOTTA("terracotta", "Clay", 0),
    LINEN("linen", "Cream", 0),
    MATCHA("matcha", "Sage", 30),
    HONEY("honey", "Amber", 50),
    TWILIGHT("twilight", "Dusk", 75)
}

data class PlayerProfile(
    val yarn: Int = 40,
    val freeHintsRemaining: Int = 3,
    val equippedSkin: CatSkin = CatSkin.GINGER,
    val ownedSkins: Set<String> = setOf(CatSkin.GINGER.id),
    val displayName: String = "Cozy Sleuth",
    val playerTitle: String = "Puzzle Purrer",
    val equippedSticker: CatSticker = CatSticker.SUNBEAM_NAP,
    val ownedStickers: Set<String> = setOf(CatSticker.SUNBEAM_NAP.id, CatSticker.COFFEE_MUG.id),
    val equippedFrame: AvatarFrame = AvatarFrame.TERRACOTTA,
    val ownedFrames: Set<String> = setOf(AvatarFrame.TERRACOTTA.id, AvatarFrame.LINEN.id),
    val completedLevels: Map<Int, Int> = emptyMap(), // levelNumber -> best paws (1..3)
    val totalLevelsWon: Int = 0,
    val totalCatsFound: Int = 0,
    val totalNoHintClears: Int = 0,
    val totalPerfectClears: Int = 0,
    val currentWinStreak: Int = 0,
    val bestWinStreak: Int = 0,
    val tutorialCompleted: Boolean = false,
    val unlockedAchievements: Set<String> = emptySet(),
    val levelsSinceLastInterstitial: Int = 0
) {
    val totalPaws: Int get() = completedLevels.values.sum()
    val nextUnlockedLevel: Int
        get() {
            var level = 1
            while (level <= 300 && completedLevels.containsKey(level)) {
                level++
            }
            return level.coerceAtMost(300)
        }
}
