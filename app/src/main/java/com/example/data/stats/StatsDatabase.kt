package com.example.data.stats

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "level_stats",
    indices = [Index(value = ["completedAtMs"])]
)
data class LevelStatEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val levelId: Long,
    val campaignNumber: Int,
    val mode: String,
    val tier: Int,
    val won: Boolean,
    val mistakes: Int,
    val hints: Int,
    val paws: Int,
    val durationMs: Long,
    val completedAtMs: Long
)

@Dao
interface LevelStatDao {
    @Query("SELECT * FROM level_stats ORDER BY completedAtMs DESC")
    fun observeAll(): Flow<List<LevelStatEntity>>

    @Query("SELECT * FROM level_stats ORDER BY completedAtMs DESC LIMIT 50")
    fun observeRecent(): Flow<List<LevelStatEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(stat: LevelStatEntity)

    @Query("SELECT COUNT(*) FROM level_stats WHERE won = 1")
    fun observeTotalWins(): Flow<Int>

    @Query("SELECT COALESCE(AVG(durationMs), 0) FROM level_stats WHERE won = 1")
    fun observeAverageWinDurationMs(): Flow<Long>

    @Query("DELETE FROM level_stats WHERE completedAtMs < :cutoffEpochMs")
    suspend fun deleteOlderThan(cutoffEpochMs: Long): Int

    @Query("DELETE FROM level_stats")
    suspend fun clearAll()
}

@Database(entities = [LevelStatEntity::class], version = 2, exportSchema = true)
abstract class StatsDatabase : RoomDatabase() {
    abstract fun levelStatDao(): LevelStatDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_level_stats_completedAtMs` ON `level_stats` (`completedAtMs`)"
                )
            }
        }

        @Volatile
        private var INSTANCE: StatsDatabase? = null

        fun getInstance(context: Context): StatsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StatsDatabase::class.java,
                    "whisker_grid_stats.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

class StatsRepository(private val dao: LevelStatDao) {
    val allStats: Flow<List<LevelStatEntity>> = dao.observeAll()
    val recentStats: Flow<List<LevelStatEntity>> = dao.observeRecent()
    val totalWins: Flow<Int> = dao.observeTotalWins()
    val averageWinDurationMs: Flow<Long> = dao.observeAverageWinDurationMs()

    suspend fun recordResult(
        levelId: Long,
        campaignNumber: Int,
        mode: String,
        tier: Int,
        won: Boolean,
        mistakes: Int,
        hints: Int,
        paws: Int,
        durationMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ) {
        dao.insert(
            LevelStatEntity(
                levelId = levelId,
                campaignNumber = campaignNumber,
                mode = mode,
                tier = tier,
                won = won,
                mistakes = mistakes,
                hints = hints,
                paws = paws,
                durationMs = durationMs,
                completedAtMs = nowMs
            )
        )
    }

    /**
     * Retains the last [retentionDays] days of stat history to prevent unbounded local DB growth.
     */
    suspend fun pruneOldEntries(
        retentionDays: Int = 365,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        val cutoff = nowMs - retentionDays * 86_400_000L
        return dao.deleteOlderThan(cutoff)
    }

    suspend fun clearAll() = dao.clearAll()
}
