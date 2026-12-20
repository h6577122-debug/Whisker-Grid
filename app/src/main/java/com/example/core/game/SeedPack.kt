package com.example.core.game

import com.example.core.model.LevelDefinition
import com.example.core.model.SolveTechnique

/**
 * Hand-verified deterministic fallback levels per tier.
 * Used only in release builds if generation ever exhausts its relaxed attempt budget.
 * Every seed here is verified by [WhiskerGridEngineTest] to be uniquely solvable with zero guessing.
 */
object SeedPack {
    private fun build(
        tier: Int,
        size: Int,
        cats: Set<Int>,
        openingCell: Int,
        campaignNumber: Int,
        chapter: Int,
        isBoss: Boolean,
        seed: Long
    ): LevelDefinition {
        val clues = GridMath.computeClues(size, cats)
        val report = LogicSolver.solve(
            size = size,
            clues = clues,
            totalCats = cats.size,
            openingCell = openingCell,
            maxAllowedTechnique = SolveTechnique.CONTRADICTION
        )
        return LevelDefinition(
            levelId = seed,
            campaignNumber = campaignNumber,
            chapter = chapter,
            tier = tier,
            size = size,
            catCount = cats.size,
            cats = cats,
            openingCell = openingCell,
            maxTechnique = report.maxTechnique,
            guessCount = 0,
            solutionDepth = report.solutionDepth,
            isBoss = isBoss,
            uniqueSolution = report.solved && !report.requiresGuess,
            requiresGuess = report.requiresGuess
        )
    }

    /**
     * Deterministic fallback boards, each hand-checked against LogicSolver with zero guessing.
     */
    fun fallbackForTier(
        tier: Int,
        seed: Long,
        campaignNumber: Int,
        chapter: Int,
        isBoss: Boolean
    ): LevelDefinition {
        return when (tier.coerceIn(1, 5)) {
            1 -> build(
                tier = 1,
                size = 5,
                cats = setOf(4, 13, 18, 20, 22),
                openingCell = 6,
                campaignNumber = campaignNumber,
                chapter = chapter,
                isBoss = isBoss,
                seed = seed
            )
            2 -> build(
                tier = 2,
                size = 6,
                cats = setOf(0, 5, 14, 19, 24, 27, 34),
                openingCell = 8,
                campaignNumber = campaignNumber,
                chapter = chapter,
                isBoss = isBoss,
                seed = seed
            )
            3 -> build(
                tier = 3,
                size = 7,
                cats = setOf(0, 6, 10, 17, 24, 30, 35, 38, 44, 48),
                openingCell = 15,
                campaignNumber = campaignNumber,
                chapter = chapter,
                isBoss = isBoss,
                seed = seed
            )
            4 -> build(
                tier = 4,
                size = 8,
                cats = setOf(0, 4, 7, 17, 21, 28, 32, 38, 43, 47, 50, 55, 58, 63),
                openingCell = 9,
                campaignNumber = campaignNumber,
                chapter = chapter,
                isBoss = isBoss,
                seed = seed
            )
            else -> build(
                tier = 5,
                size = 9,
                cats = setOf(0, 4, 8, 12, 16, 20, 26, 29, 34, 40, 45, 51, 56, 61, 67, 73, 80),
                openingCell = 19,
                campaignNumber = campaignNumber,
                chapter = chapter,
                isBoss = isBoss,
                seed = seed
            )
        }
    }
}
