package com.example.data.achievements

import com.example.core.model.AchievementInfo
import com.example.core.model.DailyState
import com.example.core.model.PlayerProfile

object AchievementCatalog {
    fun evaluate(profile: PlayerProfile, daily: DailyState): List<AchievementInfo> {
        val cleared = profile.completedLevels.size
        val paws = profile.totalPaws
        val bestStreak = maxOf(profile.bestWinStreak, profile.currentWinStreak)
        val dailyBest = maxOf(daily.bestStreak, daily.currentStreak)

        return listOf(
            item("first_clear", "First Pawprint", "Clear your very first board", profile.totalLevelsWon >= 1, profile.totalLevelsWon / 1f),
            item("clear_5", "Porch Explorer", "Clear 5 campaign levels", cleared >= 5, cleared / 5f),
            item("clear_15", "Cozy Thinker", "Clear 15 campaign levels", cleared >= 15, cleared / 15f),
            item("chapter_1", "Sunbeam Master", "Finish Chapter 1 (30 levels)", cleared >= 30, cleared / 30f),
            item("chapter_3", "Tea Time Sleuth", "Finish 90 campaign levels", cleared >= 90, cleared / 90f),
            item("chapter_5", "Garden Keeper", "Finish 150 campaign levels", cleared >= 150, cleared / 150f),
            item("all_300", "Grand Cat Whisperer", "Clear all 300 campaign levels", cleared >= 300, cleared / 300f),
            item("no_hint_1", "Sharp Whiskers", "Win a board without hints", profile.totalNoHintClears >= 1, profile.totalNoHintClears / 1f),
            item("no_hint_10", "Pure Deduction", "Win 10 boards without hints", profile.totalNoHintClears >= 10, profile.totalNoHintClears / 10f),
            item("perfect_5", "Golden Paws", "Earn 3 paws on 5 boards", profile.totalPerfectClears >= 5, profile.totalPerfectClears / 5f),
            item("perfect_25", "Flawless Nap", "Earn 3 paws on 25 boards", profile.totalPerfectClears >= 25, profile.totalPerfectClears / 25f),
            item("streak_5", "Steady Purr", "Win 5 boards in a row", bestStreak >= 5, bestStreak / 5f),
            item("streak_10", "Catnip Flow", "Win 10 boards in a row", bestStreak >= 10, bestStreak / 10f),
            item("cats_50", "Cat Counter", "Safely deduce 50 cats", profile.totalCatsFound >= 50, profile.totalCatsFound / 50f),
            item("cats_100", "Neighborhood Friend", "Safely deduce 100 cats", profile.totalCatsFound >= 100, profile.totalCatsFound / 100f),
            item("cats_500", "Sanctuary Guardian", "Safely deduce 500 cats", profile.totalCatsFound >= 500, profile.totalCatsFound / 500f),
            item("paws_50", "Paw Collector", "Earn 50 total paws", paws >= 50, paws / 50f),
            item("skin_2", "Style Upgrade", "Unlock a second cat skin", profile.ownedSkins.size >= 2, (profile.ownedSkins.size - 1) / 1f),
            item("daily_7", "Weekly Ritual", "Reach a 7-day daily streak", dailyBest >= 7, dailyBest / 7f),
            item("daily_30", "Monthly Devotee", "Reach a 30-day daily streak", dailyBest >= 30, dailyBest / 30f)
        )
    }

    private fun item(
        id: String,
        title: String,
        desc: String,
        unlocked: Boolean,
        rawProgress: Float
    ): AchievementInfo = AchievementInfo(
        id = id,
        title = title,
        description = desc,
        unlocked = unlocked,
        progress = rawProgress.coerceIn(0f, 1f)
    )
}
