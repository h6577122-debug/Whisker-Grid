package com.example.data.levels

import com.example.core.game.LevelGenerator
import com.example.core.model.LevelDefinition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Generates and caches campaign, daily, and zen levels off the main thread.
 * Pre-warms the next 3 campaign levels ahead of time for instant transitions.
 */
class LevelRepository {
    private val campaignCache = ConcurrentHashMap<Int, LevelDefinition>()
    private val dailyCache = ConcurrentHashMap<String, LevelDefinition>()

    suspend fun getCampaignLevel(levelNumber: Int): LevelDefinition {
        campaignCache[levelNumber]?.let { return it }
        return withContext(Dispatchers.Default) {
            campaignCache.getOrPut(levelNumber) {
                LevelGenerator.generateCampaignLevel(levelNumber)
            }
        }
    }

    suspend fun prewarmCampaign(fromLevel: Int, count: Int = 3) {
        withContext(Dispatchers.Default) {
            for (n in fromLevel until (fromLevel + count).coerceAtMost(301)) {
                campaignCache.getOrPut(n) {
                    LevelGenerator.generateCampaignLevel(n)
                }
            }
        }
    }

    suspend fun getDailyLevel(utcDateKey: String): LevelDefinition {
        dailyCache[utcDateKey]?.let { return it }
        return withContext(Dispatchers.Default) {
            dailyCache.getOrPut(utcDateKey) {
                LevelGenerator.generateDailyLevel(utcDateKey)
            }
        }
    }

    suspend fun generateZenLevel(tier: Int): LevelDefinition {
        return withContext(Dispatchers.Default) {
            LevelGenerator.generateZenLevel(tier)
        }
    }
}
