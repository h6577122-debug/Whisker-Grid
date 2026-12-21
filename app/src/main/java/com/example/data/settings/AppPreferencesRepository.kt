package com.example.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.common.CampaignCatalog
import com.example.core.game.GridMath
import com.example.core.game.LevelGenerator
import com.example.core.model.AvatarFrame
import com.example.core.model.CatSkin
import com.example.core.model.CatSticker
import com.example.core.model.CellState
import com.example.core.model.DailyState
import com.example.core.model.GameMode
import com.example.core.model.GameState
import com.example.core.model.GameStatus
import com.example.core.model.PlayerProfile
import com.example.core.model.SettingsState
import com.example.core.model.SolveTechnique
import com.example.core.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.whiskerDataStore: DataStore<Preferences> by preferencesDataStore(name = "whisker_grid_prefs")

class AppPreferencesRepository(private val context: Context) {

    companion object {
        const val SNAPSHOT_SCHEMA_VERSION = 3
        const val LEGACY_SNAPSHOT_SCHEMA_VERSION = 2
    }

    private object Keys {
        val SOUND = booleanPreferencesKey("sound_enabled")
        val MUSIC = booleanPreferencesKey("music_enabled")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val COLOR_BLIND = booleanPreferencesKey("color_blind_mode")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val THEME = stringPreferencesKey("theme_preference")
        val CONSENT_ADS = booleanPreferencesKey("consent_ads")
        val CONSENT_ANALYTICS = booleanPreferencesKey("consent_analytics")
        val INSTALL_ID = stringPreferencesKey("install_id")
        val FIRST_OPEN_RECORDED = booleanPreferencesKey("first_open_recorded")

        val YARN = intPreferencesKey("yarn")
        val FREE_HINTS = intPreferencesKey("free_hints")
        val EQUIPPED_SKIN = stringPreferencesKey("equipped_skin")
        val OWNED_SKINS = stringPreferencesKey("owned_skins")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val PLAYER_TITLE = stringPreferencesKey("player_title")
        val EQUIPPED_STICKER = stringPreferencesKey("equipped_sticker")
        val OWNED_STICKERS = stringPreferencesKey("owned_stickers")
        val EQUIPPED_FRAME = stringPreferencesKey("equipped_frame")
        val OWNED_FRAMES = stringPreferencesKey("owned_frames")
        val COMPLETED_LEVELS = stringPreferencesKey("completed_levels")
        val TOTAL_WINS = intPreferencesKey("total_levels_won")
        val TOTAL_CATS = intPreferencesKey("total_cats_found")
        val NO_HINT_CLEARS = intPreferencesKey("total_no_hint_clears")
        val PERFECT_CLEARS = intPreferencesKey("total_perfect_clears")
        val WIN_STREAK = intPreferencesKey("win_streak")
        val BEST_WIN_STREAK = intPreferencesKey("best_win_streak")
        val TUTORIAL_DONE = booleanPreferencesKey("tutorial_completed")
        val LEVELS_SINCE_AD = intPreferencesKey("levels_since_ad")

        val DAILY_DATE = stringPreferencesKey("daily_date")
        val DAILY_ATTEMPTS = intPreferencesKey("daily_attempts")
        val DAILY_COMPLETED = booleanPreferencesKey("daily_completed")
        val DAILY_BONUS_CLAIMED = booleanPreferencesKey("daily_bonus_claimed")
        val DAILY_STREAK = intPreferencesKey("daily_streak")
        val DAILY_BEST_STREAK = intPreferencesKey("daily_best_streak")
        val DAILY_REPAIR_DATE = stringPreferencesKey("daily_repair_date")
        val DAILY_HISTORY = stringPreferencesKey("daily_history")

        val SAVED_GAME_SNAPSHOT = stringPreferencesKey("saved_game_snapshot")
    }

    val settingsFlow: Flow<SettingsState> = context.whiskerDataStore.data.map { prefs ->
        SettingsState(
            soundEnabled = prefs[Keys.SOUND] ?: true,
            musicEnabled = prefs[Keys.MUSIC] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            colorBlindMode = prefs[Keys.COLOR_BLIND] ?: false,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: false,
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "",
            themePreference = runCatching {
                ThemePreference.valueOf(prefs[Keys.THEME] ?: ThemePreference.LIGHT.name)
            }.getOrDefault(ThemePreference.LIGHT),
            consentAds = prefs[Keys.CONSENT_ADS] ?: false,
            consentAnalytics = prefs[Keys.CONSENT_ANALYTICS] ?: false,
            installId = prefs[Keys.INSTALL_ID] ?: ""
        )
    }

    val profileFlow: Flow<PlayerProfile> = context.whiskerDataStore.data.map { prefs ->
        val skinId = prefs[Keys.EQUIPPED_SKIN] ?: CatSkin.GINGER.id
        val skin = CatSkin.entries.firstOrNull { it.id == skinId } ?: CatSkin.GINGER
        val owned = (prefs[Keys.OWNED_SKINS] ?: CatSkin.GINGER.id)
            .split(',')
            .filter { it.isNotBlank() }
            .toSet() + CatSkin.GINGER.id

        val stickerId = prefs[Keys.EQUIPPED_STICKER] ?: CatSticker.SUNBEAM_NAP.id
        val sticker = CatSticker.entries.firstOrNull { it.id == stickerId }
            ?: CatSticker.SUNBEAM_NAP
        val defaultStickers = setOf(CatSticker.SUNBEAM_NAP.id, CatSticker.COFFEE_MUG.id)
        val ownedStickers = (prefs[Keys.OWNED_STICKERS] ?: defaultStickers.joinToString(","))
            .split(',').filter { it.isNotBlank() }.toSet() + defaultStickers

        val frameId = prefs[Keys.EQUIPPED_FRAME] ?: AvatarFrame.TERRACOTTA.id
        val frame = AvatarFrame.entries.firstOrNull { it.id == frameId }
            ?: AvatarFrame.TERRACOTTA
        val defaultFrames = setOf(AvatarFrame.TERRACOTTA.id, AvatarFrame.LINEN.id)
        val ownedFrames = (prefs[Keys.OWNED_FRAMES] ?: defaultFrames.joinToString(","))
            .split(',').filter { it.isNotBlank() }.toSet() + defaultFrames

        PlayerProfile(
            yarn = (prefs[Keys.YARN] ?: 40).coerceAtLeast(0),
            freeHintsRemaining = (prefs[Keys.FREE_HINTS] ?: 3).coerceAtLeast(0),
            equippedSkin = skin,
            ownedSkins = owned,
            displayName = prefs[Keys.DISPLAY_NAME] ?: "Cozy Sleuth",
            playerTitle = prefs[Keys.PLAYER_TITLE] ?: "Puzzle Purrer",
            equippedSticker = sticker,
            ownedStickers = ownedStickers,
            equippedFrame = frame,
            ownedFrames = ownedFrames,
            completedLevels = decodeCompletedLevels(prefs[Keys.COMPLETED_LEVELS].orEmpty()),
            totalLevelsWon = (prefs[Keys.TOTAL_WINS] ?: 0).coerceAtLeast(0),
            totalCatsFound = (prefs[Keys.TOTAL_CATS] ?: 0).coerceAtLeast(0),
            totalNoHintClears = (prefs[Keys.NO_HINT_CLEARS] ?: 0).coerceAtLeast(0),
            totalPerfectClears = (prefs[Keys.PERFECT_CLEARS] ?: 0).coerceAtLeast(0),
            currentWinStreak = (prefs[Keys.WIN_STREAK] ?: 0).coerceAtLeast(0),
            bestWinStreak = (prefs[Keys.BEST_WIN_STREAK] ?: 0).coerceAtLeast(0),
            tutorialCompleted = prefs[Keys.TUTORIAL_DONE] ?: false,
            levelsSinceLastInterstitial = (prefs[Keys.LEVELS_SINCE_AD] ?: 0).coerceAtLeast(0)
        )
    }

    val dailyFlow: Flow<DailyState> = context.whiskerDataStore.data.map { prefs ->
        val today = CampaignCatalog.utcDateKey()
        val storedDate = prefs[Keys.DAILY_DATE] ?: ""
        val isSameDay = storedDate == today
        val history = (prefs[Keys.DAILY_HISTORY] ?: "")
            .split(',')
            .filter { it.isNotBlank() }
            .toSet()
        val yesterday = CampaignCatalog.previousUtcDateKey(daysAgo = 1)
        val rawStreak = prefs[Keys.DAILY_STREAK] ?: 0
        val effectiveStreak = if (isSameDay || storedDate == yesterday || history.contains(yesterday)) {
            rawStreak
        } else {
            0
        }
        val repairDate = prefs[Keys.DAILY_REPAIR_DATE] ?: ""
        val weekRepairUsed = repairDate.isNotBlank() && isWithinLastDays(repairDate, today, 7)

        DailyState(
            utcDateKey = today,
            levelSeed = CampaignCatalog.seedForDaily(today),
            attemptsUsed = if (isSameDay) prefs[Keys.DAILY_ATTEMPTS] ?: 0 else 0,
            completedToday = if (isSameDay) prefs[Keys.DAILY_COMPLETED] ?: false else false,
            bonusClaimedToday = if (isSameDay) prefs[Keys.DAILY_BONUS_CLAIMED] ?: false else false,
            currentStreak = effectiveStreak,
            bestStreak = prefs[Keys.DAILY_BEST_STREAK] ?: 0,
            streakRepairUsedThisWeek = weekRepairUsed,
            recentCompletedDays = history
        )
    }

    val hasSavedGameFlow: Flow<Boolean> = context.whiskerDataStore.data.map { prefs ->
        val raw = prefs[Keys.SAVED_GAME_SNAPSHOT].orEmpty()
        isSnapshotResumable(raw)
    }

    /**
     * Atomically creates and returns the local install ID inside a single DataStore transaction (W8).
     */
    suspend fun ensureInstallId(): String {
        var resolved = ""
        context.whiskerDataStore.edit { prefs ->
            val current = prefs[Keys.INSTALL_ID]
            if (!current.isNullOrBlank()) {
                resolved = current
            } else {
                val created = UUID.randomUUID().toString()
                prefs[Keys.INSTALL_ID] = created
                resolved = created
            }
        }
        return resolved
    }

    /**
     * Returns true exactly once on the very first app launch, persisted atomically (P2 fix).
     */
    suspend fun consumeFirstOpenFlag(): Boolean {
        var isFirst = false
        context.whiskerDataStore.edit { prefs ->
            if (prefs[Keys.FIRST_OPEN_RECORDED] != true) {
                prefs[Keys.FIRST_OPEN_RECORDED] = true
                isFirst = true
            }
        }
        return isFirst
    }

    @androidx.annotation.VisibleForTesting
    internal suspend fun clearForTesting() {
        context.whiskerDataStore.edit { it.clear() }
    }

    suspend fun resetInstallId(): String {
        val created = UUID.randomUUID().toString()
        context.whiskerDataStore.edit { it[Keys.INSTALL_ID] = created }
        return created
    }

    suspend fun updateSettings(transform: (SettingsState) -> SettingsState) {
        context.whiskerDataStore.edit { prefs ->
            val current = SettingsState(
                soundEnabled = prefs[Keys.SOUND] ?: true,
                musicEnabled = prefs[Keys.MUSIC] ?: true,
                hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
                colorBlindMode = prefs[Keys.COLOR_BLIND] ?: false,
                reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
                notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: false,
                preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "",
                themePreference = runCatching {
                    ThemePreference.valueOf(prefs[Keys.THEME] ?: ThemePreference.LIGHT.name)
                }.getOrDefault(ThemePreference.LIGHT),
                consentAds = prefs[Keys.CONSENT_ADS] ?: false,
                consentAnalytics = prefs[Keys.CONSENT_ANALYTICS] ?: false,
                installId = prefs[Keys.INSTALL_ID] ?: ""
            )
            val next = transform(current)
            prefs[Keys.SOUND] = next.soundEnabled
            prefs[Keys.MUSIC] = next.musicEnabled
            prefs[Keys.HAPTICS] = next.hapticsEnabled
            prefs[Keys.COLOR_BLIND] = next.colorBlindMode
            prefs[Keys.REDUCE_MOTION] = next.reduceMotion
            prefs[Keys.NOTIFICATIONS] = next.notificationsEnabled
            prefs[Keys.PREFERRED_LANGUAGE] = next.preferredLanguage
            prefs[Keys.THEME] = next.themePreference.name
            prefs[Keys.CONSENT_ADS] = next.consentAds
            prefs[Keys.CONSENT_ANALYTICS] = next.consentAnalytics
        }
    }

    suspend fun markTutorialCompleted() {
        context.whiskerDataStore.edit { it[Keys.TUTORIAL_DONE] = true }
    }

    suspend fun consumeFreeHint(): Boolean {
        var consumed = false
        context.whiskerDataStore.edit { prefs ->
            val cur = prefs[Keys.FREE_HINTS] ?: 3
            if (cur > 0) {
                prefs[Keys.FREE_HINTS] = cur - 1
                consumed = true
            }
        }
        return consumed
    }

    suspend fun addHints(count: Int) {
        context.whiskerDataStore.edit { prefs ->
            val cur = prefs[Keys.FREE_HINTS] ?: 3
            prefs[Keys.FREE_HINTS] = cur + count
        }
    }

    suspend fun buyHintPack(costYarn: Int, hintsGranted: Int): Boolean {
        var ok = false
        context.whiskerDataStore.edit { prefs ->
            val yarn = prefs[Keys.YARN] ?: 40
            if (yarn >= costYarn) {
                prefs[Keys.YARN] = yarn - costYarn
                prefs[Keys.FREE_HINTS] = (prefs[Keys.FREE_HINTS] ?: 3) + hintsGranted
                ok = true
            }
        }
        return ok
    }

    suspend fun buyOrEquipSkin(skin: CatSkin): Boolean {
        var success = false
        context.whiskerDataStore.edit { prefs ->
            val owned = (prefs[Keys.OWNED_SKINS] ?: CatSkin.GINGER.id)
                .split(',').filter { it.isNotBlank() }.toMutableSet()
            owned.add(CatSkin.GINGER.id)
            if (skin.id in owned) {
                prefs[Keys.EQUIPPED_SKIN] = skin.id
                success = true
            } else {
                val yarn = prefs[Keys.YARN] ?: 40
                if (yarn >= skin.costYarn) {
                    prefs[Keys.YARN] = yarn - skin.costYarn
                    owned.add(skin.id)
                    prefs[Keys.OWNED_SKINS] = owned.joinToString(",")
                    prefs[Keys.EQUIPPED_SKIN] = skin.id
                    success = true
                }
            }
        }
        return success
    }

    suspend fun buyOrEquipSticker(sticker: CatSticker): Pair<Boolean, Boolean> {
        var success = false
        var newlyUnlocked = false
        val defaults = setOf(CatSticker.SUNBEAM_NAP.id, CatSticker.COFFEE_MUG.id)
        context.whiskerDataStore.edit { prefs ->
            val owned = (prefs[Keys.OWNED_STICKERS] ?: defaults.joinToString(","))
                .split(',').filter { it.isNotBlank() }.toMutableSet()
            owned.addAll(defaults)
            if (sticker.id in owned) {
                prefs[Keys.EQUIPPED_STICKER] = sticker.id
                success = true
            } else {
                val yarn = prefs[Keys.YARN] ?: 40
                if (yarn >= sticker.costYarn) {
                    prefs[Keys.YARN] = yarn - sticker.costYarn
                    owned.add(sticker.id)
                    prefs[Keys.OWNED_STICKERS] = owned.joinToString(",")
                    prefs[Keys.EQUIPPED_STICKER] = sticker.id
                    success = true
                    newlyUnlocked = true
                }
            }
        }
        return success to newlyUnlocked
    }

    suspend fun buyOrEquipFrame(frame: AvatarFrame): Pair<Boolean, Boolean> {
        var success = false
        var newlyUnlocked = false
        val defaults = setOf(AvatarFrame.TERRACOTTA.id, AvatarFrame.LINEN.id)
        context.whiskerDataStore.edit { prefs ->
            val owned = (prefs[Keys.OWNED_FRAMES] ?: defaults.joinToString(","))
                .split(',').filter { it.isNotBlank() }.toMutableSet()
            owned.addAll(defaults)
            if (frame.id in owned) {
                prefs[Keys.EQUIPPED_FRAME] = frame.id
                success = true
            } else {
                val yarn = prefs[Keys.YARN] ?: 40
                if (yarn >= frame.costYarn) {
                    prefs[Keys.YARN] = yarn - frame.costYarn
                    owned.add(frame.id)
                    prefs[Keys.OWNED_FRAMES] = owned.joinToString(",")
                    prefs[Keys.EQUIPPED_FRAME] = frame.id
                    success = true
                    newlyUnlocked = true
                }
            }
        }
        return success to newlyUnlocked
    }

    suspend fun updateProfileIdentity(displayName: String, playerTitle: String) {
        val cleanName = displayName.trim().take(18).ifBlank { "Cozy Sleuth" }
        val cleanTitle = playerTitle.trim().take(24).ifBlank { "Puzzle Purrer" }
        context.whiskerDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = cleanName
            prefs[Keys.PLAYER_TITLE] = cleanTitle
        }
    }

    suspend fun recordLevelWin(
        mode: GameMode,
        campaignNumber: Int,
        paws: Int,
        catsFound: Int,
        hintsUsed: Int,
        yarnReward: Int
    ): Boolean {
        val today = CampaignCatalog.utcDateKey()
        val yesterday = CampaignCatalog.previousUtcDateKey(daysAgo = 1)
        var newlyRecorded = true
        context.whiskerDataStore.edit { prefs ->
            if (mode == GameMode.DAILY) {
                normalizeDailyPrefsForToday(prefs, today, yesterday)
                val prevCompleted = prefs[Keys.DAILY_DATE] == today && (prefs[Keys.DAILY_COMPLETED] ?: false)
                if (prevCompleted) {
                    newlyRecorded = false
                    return@edit
                }
            }

            prefs[Keys.YARN] = (prefs[Keys.YARN] ?: 40) + yarnReward
            prefs[Keys.TOTAL_WINS] = (prefs[Keys.TOTAL_WINS] ?: 0) + 1
            prefs[Keys.TOTAL_CATS] = (prefs[Keys.TOTAL_CATS] ?: 0) + catsFound
            if (hintsUsed == 0) prefs[Keys.NO_HINT_CLEARS] = (prefs[Keys.NO_HINT_CLEARS] ?: 0) + 1
            if (paws == 3) prefs[Keys.PERFECT_CLEARS] = (prefs[Keys.PERFECT_CLEARS] ?: 0) + 1
            val streak = (prefs[Keys.WIN_STREAK] ?: 0) + 1
            prefs[Keys.WIN_STREAK] = streak
            prefs[Keys.BEST_WIN_STREAK] = maxOf(prefs[Keys.BEST_WIN_STREAK] ?: 0, streak)
            if (mode != GameMode.ZEN) {
                prefs[Keys.LEVELS_SINCE_AD] = (prefs[Keys.LEVELS_SINCE_AD] ?: 0) + 1
            }

            if (mode == GameMode.CAMPAIGN && campaignNumber > 0) {
                val map = decodeCompletedLevels(prefs[Keys.COMPLETED_LEVELS].orEmpty()).toMutableMap()
                val prev = map[campaignNumber] ?: 0
                map[campaignNumber] = maxOf(prev, paws)
                prefs[Keys.COMPLETED_LEVELS] = encodeCompletedLevels(map)
            }

            if (mode == GameMode.DAILY) {
                val history = (prefs[Keys.DAILY_HISTORY] ?: "").split(',').filter { it.isNotBlank() }.toMutableSet()
                val prevStreak = prefs[Keys.DAILY_STREAK] ?: 0
                val newStreak = if (history.contains(yesterday) || prefs[Keys.DAILY_DATE] == yesterday) {
                    prevStreak + 1
                } else {
                    1
                }
                history.add(today)
                prefs[Keys.DAILY_DATE] = today
                prefs[Keys.DAILY_COMPLETED] = true
                prefs[Keys.DAILY_STREAK] = newStreak
                prefs[Keys.DAILY_BEST_STREAK] = maxOf(prefs[Keys.DAILY_BEST_STREAK] ?: 0, newStreak)
                prefs[Keys.DAILY_HISTORY] = history.sorted().takeLast(60).joinToString(",")
            }
        }
        return newlyRecorded
    }

    suspend fun recordLevelLoss(mode: GameMode) {
        val today = CampaignCatalog.utcDateKey()
        val yesterday = CampaignCatalog.previousUtcDateKey(daysAgo = 1)
        context.whiskerDataStore.edit { prefs ->
            prefs[Keys.WIN_STREAK] = 0
            if (mode == GameMode.DAILY) {
                normalizeDailyPrefsForToday(prefs, today, yesterday)
                val attempts = if (prefs[Keys.DAILY_DATE] == today) prefs[Keys.DAILY_ATTEMPTS] ?: 0 else 0
                prefs[Keys.DAILY_DATE] = today
                prefs[Keys.DAILY_ATTEMPTS] = (attempts + 1).coerceAtMost(3)
            }
        }
    }

    suspend fun resetInterstitialCounter() {
        context.whiskerDataStore.edit { it[Keys.LEVELS_SINCE_AD] = 0 }
    }

    suspend fun claimDailyBonusYarn(amount: Int): Boolean {
        val today = CampaignCatalog.utcDateKey()
        val yesterday = CampaignCatalog.previousUtcDateKey(daysAgo = 1)
        var claimed = false
        context.whiskerDataStore.edit { prefs ->
            normalizeDailyPrefsForToday(prefs, today, yesterday)
            val already = prefs[Keys.DAILY_DATE] == today && (prefs[Keys.DAILY_BONUS_CLAIMED] ?: false)
            if (!already) {
                prefs[Keys.DAILY_DATE] = today
                prefs[Keys.DAILY_BONUS_CLAIMED] = true
                prefs[Keys.YARN] = (prefs[Keys.YARN] ?: 40) + amount
                claimed = true
            }
        }
        return claimed
    }

    /**
     * Atomically enforces the 1/week cap inside the DataStore transaction (W8).
     * Returns true if the repair was applied, false if already used within the last 7 days.
     */
    suspend fun repairDailyStreak(): Boolean {
        val today = CampaignCatalog.utcDateKey()
        val yesterday = CampaignCatalog.previousUtcDateKey(daysAgo = 1)
        var repaired = false
        context.whiskerDataStore.edit { prefs ->
            val lastRepair = prefs[Keys.DAILY_REPAIR_DATE] ?: ""
            if (lastRepair.isNotBlank() && isWithinLastDays(lastRepair, today, 7)) {
                return@edit
            }
            val history = (prefs[Keys.DAILY_HISTORY] ?: "").split(',').filter { it.isNotBlank() }.toMutableSet()
            history.add(yesterday)
            prefs[Keys.DAILY_HISTORY] = history.sorted().takeLast(60).joinToString(",")
            prefs[Keys.DAILY_REPAIR_DATE] = today
            val cur = prefs[Keys.DAILY_STREAK] ?: 0
            val newStreak = (cur + 1).coerceAtLeast(1)
            prefs[Keys.DAILY_STREAK] = newStreak
            prefs[Keys.DAILY_BEST_STREAK] = maxOf(prefs[Keys.DAILY_BEST_STREAK] ?: 0, newStreak)
            repaired = true
        }
        return repaired
    }

    suspend fun saveGameSnapshot(state: GameState?, elapsedMs: Long = state?.elapsedMs ?: 0L) {
        context.whiskerDataStore.edit { prefs ->
            if (state == null || state.status != GameStatus.IN_PROGRESS) {
                prefs.remove(Keys.SAVED_GAME_SNAPSHOT)
            } else {
                prefs[Keys.SAVED_GAME_SNAPSHOT] = serializeGameState(state.copy(elapsedMs = elapsedMs))
            }
        }
    }

    suspend fun loadGameSnapshot(): GameState? {
        val raw = context.whiskerDataStore.data.first()[Keys.SAVED_GAME_SNAPSHOT] ?: return null
        val restored = runCatching { deserializeGameState(raw) }.getOrNull()
        if (restored == null) {
            saveGameSnapshot(null, 0L)
            return null
        }
        if (restored.mode == GameMode.DAILY) {
            val todaySeed = CampaignCatalog.seedForDaily(CampaignCatalog.utcDateKey())
            if (restored.levelId != todaySeed) {
                saveGameSnapshot(null, 0L)
                return null
            }
        }
        return restored
    }

    private fun normalizeDailyPrefsForToday(
        prefs: MutablePreferences,
        today: String,
        yesterday: String
    ) {
        val storedDate = prefs[Keys.DAILY_DATE] ?: ""
        if (storedDate == today) return
        val history = (prefs[Keys.DAILY_HISTORY] ?: "").split(',').filter { it.isNotBlank() }.toSet()
        if (storedDate != yesterday && !history.contains(yesterday)) {
            prefs[Keys.DAILY_STREAK] = 0
        }
        prefs[Keys.DAILY_ATTEMPTS] = 0
        prefs[Keys.DAILY_COMPLETED] = false
        prefs[Keys.DAILY_BONUS_CLAIMED] = false
    }

    private fun isSnapshotResumable(raw: String): Boolean {
        if (raw.isBlank()) return false
        return runCatching {
            val obj = JSONObject(raw)
            val version = obj.optInt("schemaVersion", 1)
            if (version != SNAPSHOT_SCHEMA_VERSION && version != LEGACY_SNAPSHOT_SCHEMA_VERSION) {
                return@runCatching false
            }
            val mode = GameMode.valueOf(obj.getString("mode"))
            if (mode == GameMode.DAILY) {
                val levelId = obj.getLong("levelId")
                levelId == CampaignCatalog.seedForDaily(CampaignCatalog.utcDateKey())
            } else {
                true
            }
        }.getOrDefault(false)
    }

    private fun decodeCompletedLevels(raw: String): Map<Int, Int> {
        if (raw.isBlank()) return emptyMap()
        val out = HashMap<Int, Int>()
        for (pair in raw.split(',')) {
            val parts = pair.split(':')
            if (parts.size == 2) {
                val lvl = parts[0].toIntOrNull()
                val paws = parts[1].toIntOrNull()
                if (lvl != null && paws != null && lvl in 1..CampaignCatalog.TOTAL_LEVELS && paws in 1..3) {
                    out[lvl] = paws
                }
            }
        }
        return out
    }

    private fun encodeCompletedLevels(map: Map<Int, Int>): String =
        map.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }

    private fun isWithinLastDays(dateKey: String, todayKey: String, days: Int): Boolean {
        for (d in 0 until days) {
            if (CampaignCatalog.previousUtcDateKey(daysAgo = d) == dateKey) return true
        }
        return dateKey == todayKey
    }

    /**
     * Schema v3 snapshot: persists ONLY player progress masks (`revealed`, `flagged`) and bounded undo history.
     * Never persists `hasCat` or `adjacentCats` — those are deterministically rebuilt
     * from `(levelId, tier, campaignNumber, mode)` on load.
     */
    private fun serializeGameState(state: GameState): String {
        val obj = JSONObject()
        obj.put("schemaVersion", SNAPSHOT_SCHEMA_VERSION)
        obj.put("levelId", state.levelId)
        obj.put("campaignNumber", state.campaignNumber)
        obj.put("mode", state.mode.name)
        obj.put("tier", state.tier)
        obj.put("size", state.size)
        obj.put("catCount", state.catCount)
        obj.put("openingCell", state.openingCell)
        obj.put("maxTechnique", state.maxTechnique.name)
        obj.put("mistakes", state.mistakes)
        obj.put("maxMistakes", state.maxMistakes)
        obj.put("hintsUsed", state.hintsUsed)
        obj.put("moves", state.moves)
        obj.put("elapsedMs", state.elapsedMs)
        obj.put("flagMode", state.flagMode)
        obj.put("revived", state.revived)

        val arr = JSONArray()
        for (c in state.cells) {
            val mask = (if (c.revealed) 1 else 0) or (if (c.flagged) 2 else 0)
            arr.put(mask)
        }
        obj.put("masks", arr)

        val undoArr = JSONArray()
        for (entry in state.undoHistory) {
            val uObj = JSONObject()
            uObj.put("prevMistakes", entry.prevMistakes)
            uObj.put("prevMoves", entry.prevMoves)
            val diffsArr = JSONArray()
            for (d in entry.diffs) {
                val packed = (d.index shl 2) or (if (d.prevRevealed) 1 else 0) or (if (d.prevFlagged) 2 else 0)
                diffsArr.put(packed)
            }
            uObj.put("diffs", diffsArr)
            undoArr.put(uObj)
        }
        obj.put("undo", undoArr)
        return obj.toString()
    }

    private fun deserializeGameState(raw: String): GameState? {
        val obj = JSONObject(raw)
        val version = obj.optInt("schemaVersion", 1)
        if (version != SNAPSHOT_SCHEMA_VERSION && version != LEGACY_SNAPSHOT_SCHEMA_VERSION) {
            // Gracefully discard legacy v1 snapshots that stored hasCat in prefs
            return null
        }

        val levelId = obj.getLong("levelId")
        val campaignNumber = obj.getInt("campaignNumber")
        val mode = GameMode.valueOf(obj.getString("mode"))
        val tier = obj.getInt("tier").coerceIn(1, 5)
        val size = obj.getInt("size")
        val masks = obj.getJSONArray("masks")

        val level = when (mode) {
            GameMode.CAMPAIGN -> LevelGenerator.generateCampaignLevel(campaignNumber.coerceIn(1, CampaignCatalog.TOTAL_LEVELS))
            GameMode.DAILY, GameMode.ZEN -> LevelGenerator.generate(
                seed = levelId,
                tier = tier,
                campaignNumber = campaignNumber,
                isBoss = false
            )
        }
        if (level.size != size || level.totalCells != masks.length()) {
            return null
        }

        val clues = GridMath.computeClues(level.size, level.cats)
        val cells = List(level.totalCells) { idx ->
            val mask = masks.getInt(idx)
            CellState(
                index = idx,
                hasCat = idx in level.cats,
                revealed = (mask and 1) != 0,
                flagged = (mask and 2) != 0,
                adjacentCats = clues[idx]
            )
        }

        val maxMistakes = obj.getInt("maxMistakes").coerceAtLeast(1)
        val mistakes = obj.getInt("mistakes").coerceIn(0, maxMistakes)
        val hintsUsed = obj.getInt("hintsUsed").coerceAtLeast(0)
        val moves = obj.getInt("moves").coerceAtLeast(0)
        val elapsedMs = obj.getLong("elapsedMs").coerceAtLeast(0L)

        val undoHistory = mutableListOf<com.example.core.model.UndoEntry>()
        val undoArr = obj.optJSONArray("undo")
        if (undoArr != null) {
            for (i in 0 until undoArr.length()) {
                val uObj = undoArr.optJSONObject(i) ?: continue
                val prevMistakes = uObj.optInt("prevMistakes", 0).coerceIn(0, maxMistakes)
                val prevMoves = uObj.optInt("prevMoves", 0).coerceAtLeast(0)
                val diffsArr = uObj.optJSONArray("diffs") ?: continue
                val diffs = mutableListOf<com.example.core.model.CellDiff>()
                for (j in 0 until diffsArr.length()) {
                    val packed = diffsArr.optInt(j, -1)
                    if (packed < 0) continue
                    val idx = packed ushr 2
                    if (idx !in 0 until level.totalCells) continue
                    diffs.add(
                        com.example.core.model.CellDiff(
                            index = idx,
                            prevRevealed = (packed and 1) != 0,
                            prevFlagged = (packed and 2) != 0
                        )
                    )
                }
                if (diffs.isNotEmpty()) {
                    undoHistory.add(
                        com.example.core.model.UndoEntry(
                            diffs = diffs,
                            prevMistakes = prevMistakes,
                            prevMoves = prevMoves
                        )
                    )
                }
            }
        }

        return GameState(
            levelId = level.levelId,
            campaignNumber = if (mode == GameMode.CAMPAIGN) campaignNumber.coerceIn(1, CampaignCatalog.TOTAL_LEVELS) else campaignNumber,
            mode = mode,
            tier = level.tier,
            size = level.size,
            catCount = level.catCount,
            openingCell = level.openingCell,
            maxTechnique = level.maxTechnique,
            cells = cells,
            mistakes = mistakes,
            maxMistakes = maxMistakes,
            hintsUsed = hintsUsed,
            moves = moves,
            elapsedMs = elapsedMs,
            flagMode = obj.getBoolean("flagMode"),
            revived = obj.getBoolean("revived"),
            undoHistory = undoHistory.takeLast(com.example.core.game.GameEngine.MAX_UNDO_STEPS)
        )
    }
}
