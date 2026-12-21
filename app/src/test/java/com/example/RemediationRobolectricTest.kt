package com.example

import android.database.sqlite.SQLiteDatabase
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.LocaleHelper
import com.example.core.game.GameEngine
import com.example.core.game.LevelGenerator
import com.example.core.model.GameAction
import com.example.core.model.GameMode
import com.example.core.model.SettingsState
import com.example.data.ads.AdPlacement
import com.example.data.ads.AdResult
import com.example.data.ads.ConsentManager
import com.example.data.ads.FrequencyCapper
import com.example.data.ads.UnityAdsController
import com.example.data.settings.AppPreferencesRepository
import com.example.data.stats.StatsDatabase
import com.example.data.stats.StatsRepository
import com.example.di.AppContainer
import com.example.feature.game.GameViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.robolectric.Shadows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RemediationRobolectricTest {

    @Before
    fun resetSharedDataStore() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        AppPreferencesRepository(app).clearForTesting()
    }

    @Test
    fun `consent defaults strictly to off in model and DataStore`() = runTest {
        val modelDefaults = SettingsState()
        assertFalse("consentAds must default to false", modelDefaults.consentAds)
        assertFalse("consentAnalytics must default to false", modelDefaults.consentAnalytics)

        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = AppPreferencesRepository(app)
        val loaded = repo.settingsFlow.first()
        assertFalse("Persisted default consentAds must be false", loaded.consentAds)
        assertFalse("Persisted default consentAnalytics must be false", loaded.consentAnalytics)
    }

    @Test
    fun `snapshot v3 restores board and undo history deterministically without persisting hasCat`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = AppPreferencesRepository(app)
        val level = LevelGenerator.generateCampaignLevel(4)
        var state = GameEngine.createState(level, GameMode.CAMPAIGN)
        state = GameEngine.reduce(state, GameAction.Reveal(level.openingCell)).state
        val firstCat = level.cats.first()
        state = GameEngine.reduce(state, GameAction.ToggleFlag(firstCat)).state

        repo.saveGameSnapshot(state, elapsedMs = 42_000L)
        val restored = repo.loadGameSnapshot()
        assertNotNull("Snapshot v3 must restore cleanly", restored)
        assertEquals(level.levelId, restored!!.levelId)
        assertEquals(level.size, restored.size)
        assertEquals(42_000L, restored.elapsedMs)
        assertEquals(state.revealedSafeCount, restored.revealedSafeCount)
        assertTrue(restored.cells[firstCat].flagged)
        assertTrue(restored.cells[firstCat].hasCat)
        assertEquals(state.cells.map { it.hasCat }, restored.cells.map { it.hasCat })
        assertEquals(state.cells.map { it.adjacentCats }, restored.cells.map { it.adjacentCats })
        assertEquals(2, restored.undoHistory.size)
        assertTrue(restored.canUndo)

        // Undoing after snapshot restore cleanly reverts the last move
        val undone = GameEngine.reduce(restored, GameAction.Undo).state
        assertFalse(undone.cells[firstCat].flagged)
        assertEquals(1, undone.undoHistory.size)

        // Clear snapshot cleanly when null passed
        repo.saveGameSnapshot(null)
        assertNull(repo.loadGameSnapshot())
    }

    @Test
    fun `settings persistence stores notifications and language preference with LocaleHelper`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = AppPreferencesRepository(app)

        assertEquals("id", LocaleHelper.normalizeTag("in"))
        assertEquals("es", LocaleHelper.normalizeTag("ES"))
        assertEquals("", LocaleHelper.normalizeTag("unknown"))

        LocaleHelper.applyLanguage(app, "es")
        assertEquals("es", LocaleHelper.getStoredLanguageTag(app))

        repo.updateSettings { it.copy(notificationsEnabled = true, preferredLanguage = "es") }
        val loaded = repo.settingsFlow.first()
        assertTrue(loaded.notificationsEnabled)
        assertEquals("es", loaded.preferredLanguage)
    }

    @Test
    fun `claimDailyBonusYarn credits yarn once per utc day`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = AppPreferencesRepository(app)
        val initialYarn = repo.profileFlow.first().yarn

        assertTrue(repo.claimDailyBonusYarn(20))
        assertFalse(repo.claimDailyBonusYarn(20))
        assertEquals(initialYarn + 20, repo.profileFlow.first().yarn)
    }

    @Test
    fun `ensureInstallId is atomic and resetInstallId rotates identifier`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = AppPreferencesRepository(app)
        val id1 = repo.ensureInstallId()
        val id2 = repo.ensureInstallId()
        assertTrue(id1.isNotBlank())
        assertEquals(id1, id2)

        val rotated = repo.resetInstallId()
        assertTrue(rotated.isNotBlank())
        assertNotEquals(id1, rotated)
    }

    @Test
    fun `repairDailyStreak enforces weekly cap atomically and updates bestStreak`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = AppPreferencesRepository(app)
        val firstAttempt = repo.repairDailyStreak()
        val daily = repo.dailyFlow.first()
        assertTrue(daily.bestStreak >= daily.currentStreak)
        assertTrue(daily.bestStreak >= 1)
        val secondAttempt = repo.repairDailyStreak()
        assertTrue("First streak repair within 7 days should succeed", firstAttempt)
        assertFalse("Second streak repair within 7 days must be rejected", secondAttempt)
    }

    @Test
    fun `stats repository prunes entries older than retention window`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val db = StatsDatabase.getInstance(app)
        val repo = StatsRepository(db.levelStatDao())
        repo.clearAll()

        val now = 2_000_000_000_000L
        val oldMs = now - 400L * 86_400_000L
        repo.recordResult(
            levelId = 1L, campaignNumber = 1, mode = "CAMPAIGN", tier = 1,
            won = true, mistakes = 0, hints = 0, paws = 3, durationMs = 15_000L, nowMs = oldMs
        )
        repo.recordResult(
            levelId = 2L, campaignNumber = 2, mode = "CAMPAIGN", tier = 1,
            won = true, mistakes = 0, hints = 0, paws = 3, durationMs = 12_000L, nowMs = now
        )
        val pruned = repo.pruneOldEntries(retentionDays = 365, nowMs = now)
        assertEquals(1, pruned)
        val remaining = repo.allStats.first()
        assertEquals(1, remaining.size)
        assertEquals(2, remaining.first().campaignNumber)
    }

    @Test
    fun `stats database migrates cleanly from v1 without index to v2 preserving rows`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val dbName = "migration_test_v1_to_v2.db"
        app.deleteDatabase(dbName)
        val dbFile = app.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Seed a legacy v1 SQLite database without index_level_stats_completedAtMs
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { rawDb ->
            rawDb.execSQL(
                "CREATE TABLE IF NOT EXISTS `level_stats` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `levelId` INTEGER NOT NULL, `campaignNumber` INTEGER NOT NULL, `mode` TEXT NOT NULL, `tier` INTEGER NOT NULL, `won` INTEGER NOT NULL, `mistakes` INTEGER NOT NULL, `hints` INTEGER NOT NULL, `paws` INTEGER NOT NULL, `durationMs` INTEGER NOT NULL, `completedAtMs` INTEGER NOT NULL)"
            )
            rawDb.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)"
            )
            rawDb.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '44ff8bd9f35419caf1fa70c75b1c6b08')"
            )
            rawDb.execSQL(
                "INSERT INTO `level_stats` (`levelId`, `campaignNumber`, `mode`, `tier`, `won`, `mistakes`, `hints`, `paws`, `durationMs`, `completedAtMs`) VALUES (101, 5, 'CAMPAIGN', 2, 1, 0, 1, 3, 24000, 1700000000000)"
            )
            rawDb.version = 1
        }

        val migratedDb = Room.databaseBuilder(app, StatsDatabase::class.java, dbName)
            .addMigrations(StatsDatabase.MIGRATION_1_2)
            .build()
        try {
            val rows = migratedDb.levelStatDao().observeAll().first()
            assertEquals(1, rows.size)
            assertEquals(101L, rows.first().levelId)
            assertEquals(5, rows.first().campaignNumber)
            assertEquals(24_000L, rows.first().durationMs)

            val indexExists = migratedDb.openHelper.readableDatabase
                .query("PRAGMA index_list(`level_stats`)")
                .use { cursor ->
                    val nameIdx = cursor.getColumnIndexOrThrow("name")
                    generateSequence { if (cursor.moveToNext()) cursor.getString(nameIdx) else null }
                        .any { it == "index_level_stats_completedAtMs" }
                }
            assertTrue("MIGRATION_1_2 must create index_level_stats_completedAtMs", indexExists)
        } finally {
            migratedDb.close()
            app.deleteDatabase(dbName)
        }
    }

    @Test
    fun `unity ads config uses Whisker Grid game id and placements with debug test mode`() = runTest {
        assertEquals("800545367", BuildConfig.UNITY_GAME_ID)
        assertEquals("BP_Banner_Android", BuildConfig.UNITY_BANNER_PLACEMENT_ID)
        assertEquals("BP_Interstitial_Android", BuildConfig.UNITY_INTERSTITIAL_PLACEMENT_ID)
        assertEquals("BP_Rewarded_Android", BuildConfig.UNITY_REWARDED_PLACEMENT_ID)
        assertTrue("Debug builds must enable Unity Ads testMode", BuildConfig.UNITY_TEST_MODE)

        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val controller = UnityAdsController(
            context = app,
            capper = FrequencyCapper(),
            isPersonalizedAdsAllowed = { false }
        )
        controller.updatePrivacyConsent(false)
        controller.updatePrivacyConsent(true)
        assertFalse(controller.isReady(AdPlacement.HINT_REWARDED))
        assertEquals(AdResult.NoFill, controller.show(AdPlacement.HINT_REWARDED, null))
    }

    @Test
    fun `daily replay after completion does not double award yarn or increment win count`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = AppPreferencesRepository(app)
        val before = repo.profileFlow.first()

        val firstWin = repo.recordLevelWin(
            mode = GameMode.DAILY,
            campaignNumber = 0,
            paws = 3,
            catsFound = 8,
            hintsUsed = 0,
            yarnReward = 40
        )
        assertTrue("First daily win today must be rewarded", firstWin)
        val afterFirst = repo.profileFlow.first()
        assertEquals(before.yarn + 40, afterFirst.yarn)
        assertEquals(before.totalLevelsWon + 1, afterFirst.totalLevelsWon)

        val replayWin = repo.recordLevelWin(
            mode = GameMode.DAILY,
            campaignNumber = 0,
            paws = 3,
            catsFound = 8,
            hintsUsed = 0,
            yarnReward = 40
        )
        assertFalse("Replaying already-completed daily must NOT grant duplicate rewards", replayWin)
        val afterReplay = repo.profileFlow.first()
        assertEquals(afterFirst.yarn, afterReplay.yarn)
        assertEquals(afterFirst.totalLevelsWon, afterReplay.totalLevelsWon)
    }

    @Test
    fun `hasSavedGameFlow reacts to save and clear and rejects stale daily snapshot`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = AppPreferencesRepository(app)
        repo.saveGameSnapshot(null, 0L)
        assertFalse(repo.hasSavedGameFlow.first())

        val level = LevelGenerator.generateCampaignLevel(2)
        val inProgress = GameEngine.reduce(
            GameEngine.createState(level, GameMode.CAMPAIGN),
            GameAction.Reveal(level.openingCell)
        ).state
        repo.saveGameSnapshot(inProgress, 5_000L)
        assertTrue(repo.hasSavedGameFlow.first())

        repo.saveGameSnapshot(null, 0L)
        assertFalse(repo.hasSavedGameFlow.first())

        // Yesterday's daily seed must NOT be offered as resumable today
        val yesterdayLevel = LevelGenerator.generate(seed = 1234567L, tier = 3, campaignNumber = 0)
        val staleDaily = GameEngine.createState(yesterdayLevel, GameMode.DAILY)
        repo.saveGameSnapshot(staleDaily, 3_000L)
        assertFalse(repo.hasSavedGameFlow.first())
        assertNull(repo.loadGameSnapshot())
    }

    @Test
    fun `consentManager honors consentAds toggle when UMP is not configured`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val consent = ConsentManager(app)
        assertFalse(consent.isUmpConfigured)
        assertFalse(consent.isPersonalizedAdsAllowed(false))
        assertTrue(consent.isPersonalizedAdsAllowed(true))
    }

    @Test
    fun `gameViewModel restores saved board after process death and enforces exhausted daily attempts`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val container = AppContainer(app)
        val level = LevelGenerator.generateCampaignLevel(3)
        val inProgress = GameEngine.reduce(
            GameEngine.createState(level, GameMode.CAMPAIGN),
            GameAction.Reveal(level.openingCell)
        ).state
        container.preferences.saveGameSnapshot(inProgress, 11_000L)

        val vmAfterDeath = GameViewModel(container)
        vmAfterDeath.restoreIfNeededAfterProcessDeath()
        var attempts = 0
        while (vmAfterDeath.uiState.value.loading && attempts++ < 80) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25L)
        }
        assertFalse(vmAfterDeath.uiState.value.loading)
        assertNotNull(vmAfterDeath.uiState.value.game)
        assertEquals(level.levelId, vmAfterDeath.uiState.value.game!!.levelId)
        container.preferences.saveGameSnapshot(null, 0L)

        // Exhaust 3 daily attempts and verify startDaily blocks launching a new daily board
        repeat(3) { container.preferences.recordLevelLoss(GameMode.DAILY) }
        val dailyVm = GameViewModel(container)
        dailyVm.startDaily()
        var dailyWait = 0
        while (dailyVm.uiState.value.loading && dailyWait++ < 80) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(dailyVm.uiState.value.dailyAttemptsExhausted)
        assertNull(dailyVm.uiState.value.game)
    }
}
