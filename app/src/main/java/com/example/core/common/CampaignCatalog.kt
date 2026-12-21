package com.example.core.common

import com.example.core.model.ChapterInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CampaignCatalog {
    const val TOTAL_CHAPTERS = 10
    const val LEVELS_PER_CHAPTER = 30
    const val TOTAL_LEVELS = TOTAL_CHAPTERS * LEVELS_PER_CHAPTER

    val chapters: List<ChapterInfo> = listOf(
        ChapterInfo(1, "Sunbeam Porch", "Warm up on cozy 5×5 grids", 1, 5, 1, 30),
        ChapterInfo(2, "Window Sill", "Find your first hidden corners", 1, 5, 31, 60),
        ChapterInfo(3, "Tea Cup Corner", "Step into 6×6 subset puzzles", 2, 6, 61, 90),
        ChapterInfo(4, "Bookshelf Nook", "Compare pairs of gentle clues", 2, 6, 91, 120),
        ChapterInfo(5, "Garden Gate", "Explore breezy 7×7 boards", 3, 7, 121, 150),
        ChapterInfo(6, "Knit Blanket", "Read overlapping clue regions", 3, 7, 151, 180),
        ChapterInfo(7, "Attic Rafters", "Tackle clever 8×8 logic nets", 4, 8, 181, 210),
        ChapterInfo(8, "Rainy Conservatory", "Spot contradictions with ease", 4, 8, 211, 240),
        ChapterInfo(9, "Rooftop Lanterns", "Master 9×9 night grids", 5, 9, 241, 270),
        ChapterInfo(10, "Grand Cat Café", "Ultimate deduction finale", 5, 9, 271, 300)
    )

    fun chapterForLevel(levelNumber: Int): ChapterInfo {
        val index = ((levelNumber - 1) / LEVELS_PER_CHAPTER).coerceIn(0, chapters.lastIndex)
        return chapters[index]
    }

    fun isBossLevel(levelNumber: Int): Boolean = levelNumber > 0 && levelNumber % 30 == 0

    fun tierForLevel(levelNumber: Int): Int = chapterForLevel(levelNumber).tier

    fun seedForCampaignLevel(levelNumber: Int): Long = 10_000L + levelNumber.toLong() * 7919L

    fun utcDateKey(epochMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(epochMillis))
    }

    fun seedForDaily(utcDateKey: String): Long {
        var h = 2166136261L
        for (ch in utcDateKey) {
            h = (h xor ch.code.toLong()) * 16777619L
        }
        return (h and Long.MAX_VALUE) % 900_000_000L + 100_000L
    }

    fun previousUtcDateKey(epochMillis: Long = System.currentTimeMillis(), daysAgo: Int = 1): String {
        val dayMs = 86_400_000L
        return utcDateKey(epochMillis - daysAgo * dayMs)
    }

    fun dailyPuzzleNumber(utcDateKey: String): Int {
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            val targetMs = sdf.parse(utcDateKey)?.time ?: return@runCatching 1
            val epochMs = sdf.parse("2026-01-01")?.time ?: return@runCatching 1
            (((targetMs - epochMs) / 86_400_000L) + 1L).toInt().coerceAtLeast(1)
        }.getOrDefault(1)
    }

    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
