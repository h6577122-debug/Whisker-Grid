package com.example

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.game.GameEngine
import com.example.core.game.LevelGenerator
import com.example.core.model.GameAction
import com.example.core.model.GameMode
import com.example.core.model.SettingsState
import com.example.data.ads.AdPlacement
import com.example.data.ads.AdResult
import com.example.data.ads.FrequencyCapper
import com.example.data.ads.UnityAdsController
import com.example.data.settings.AppPreferencesRepository
import com.example.data.stats.StatsDatabase
import com.example.data.stats.StatsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RemediationRobolectricTest {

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
    fun `snapshot v2 restores board deterministically without persisting hasCat`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = AppPreferencesRepository(app)
        val level = LevelGenerator.generateCampaignLevel(4)
        var state = GameEngine.createState(level, GameMode.CAMPAIGN)
        state = GameEngine.reduce(state, GameAction.Reveal(level.openingCell)).state
        val firstCat = level.cats.first()
        state = GameEngine.reduce(state, GameAction.ToggleFlag(firstCat)).state

        repo.saveGameSnapshot(state, elapsedMs = 42_000L)
        val restored = repo.loadGameSnapshot()
        assertNotNull("Snapshot v2 must restore cleanly", restored)
        assertEquals(level.levelId, restored!!.levelId)
        assertEquals(level.size, restored.size)
        assertEquals(42_000L, restored.elapsedMs)
        assertEquals(state.revealedSafeCount, restored.revealedSafeCount)
        assertTrue(restored.cells[firstCat].flagged)
        assertTrue(restored.cells[firstCat].hasCat)
        assertEquals(state.cells.map { it.hasCat }, restored.cells.map { it.hasCat })
        assertEquals(state.cells.map { it.adjacentCats }, restored.cells.map { it.adjacentCats })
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
    fun `repairDailyStreak enforces weekly cap atomically`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = AppPreferencesRepository(app)
        val firstAttempt = repo.repairDailyStreak()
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
}
