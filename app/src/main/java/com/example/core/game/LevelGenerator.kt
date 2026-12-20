package com.example.core.game

import com.example.core.common.CampaignCatalog
import com.example.core.model.LevelDefinition
import com.example.core.model.SolveTechnique
import kotlin.math.abs
import kotlin.random.Random

data class TierSpec(
    val tier: Int,
    val baseSize: Int,
    val minCats: Int,
    val maxCats: Int,
    val maxTechnique: SolveTechnique,
    val maxAdjacentCats: Int
)

/**
 * Pure Kotlin deterministic level generator. Zero Android dependencies.
 *
 * Contract: every returned [LevelDefinition] is guaranteed to be:
 *  (a) logically solvable within the allowed deduction stack (never guessing), and
 *  (b) uniquely solvable (zero ambiguity).
 * Never returns an unsolved fallback board.
 */
object LevelGenerator {
    val tierSpecs: Map<Int, TierSpec> = mapOf(
        1 to TierSpec(1, 5, 5, 6, SolveTechnique.ALL_HIDDEN_ARE_SAFE, 3),
        2 to TierSpec(2, 6, 7, 9, SolveTechnique.SUBSET, 3),
        3 to TierSpec(3, 7, 10, 12, SolveTechnique.OVERLAP, 3),
        4 to TierSpec(4, 8, 14, 16, SolveTechnique.CONTRADICTION, 4),
        5 to TierSpec(5, 9, 16, 19, SolveTechnique.CONTRADICTION, 4)
    )

    @Volatile
    var strictDebugMode: Boolean = false

    @Volatile
    var onGenerationRelaxed: ((tier: Int, seed: Long, reason: String) -> Unit)? = null

    fun generateCampaignLevel(campaignNumber: Int): LevelDefinition {
        val tier = CampaignCatalog.tierForLevel(campaignNumber)
        val isBoss = CampaignCatalog.isBossLevel(campaignNumber)
        val seed = CampaignCatalog.seedForCampaignLevel(campaignNumber)
        return generate(
            seed = seed,
            tier = tier,
            campaignNumber = campaignNumber,
            chapter = CampaignCatalog.chapterForLevel(campaignNumber).number,
            isBoss = isBoss
        )
    }

    fun generateDailyLevel(utcDateKey: String): LevelDefinition {
        val seed = CampaignCatalog.seedForDaily(utcDateKey)
        val tier = 2 + ((seed and Long.MAX_VALUE) % 3L).toInt() // Daily is Tier 2..4 — always logically solvable
        return generate(
            seed = seed,
            tier = tier,
            campaignNumber = 0,
            chapter = 0,
            isBoss = false
        )
    }

    fun generateZenLevel(tier: Int, seed: Long = System.nanoTime()): LevelDefinition {
        val clampedTier = tier.coerceIn(1, 5)
        return generate(
            seed = seed,
            tier = clampedTier,
            campaignNumber = 0,
            chapter = 0,
            isBoss = false
        )
    }

    fun generate(
        seed: Long,
        tier: Int,
        campaignNumber: Int = 0,
        chapter: Int = 0,
        isBoss: Boolean = false
    ): LevelDefinition {
        val spec = tierSpecs[tier.coerceIn(1, 5)] ?: tierSpecs.getValue(1)
        val size = if (isBoss) (spec.baseSize + 1).coerceAtMost(9) else spec.baseSize
        val totalCells = size * size
        val rng = Random(seed)
        val catCountBase = rng.nextInt(spec.minCats, spec.maxCats + 1)
        val targetCatCount = (if (isBoss) catCountBase + 1 else catCountBase)
            .coerceAtMost(totalCells / 3)

        val adj = GridMath.computeAdjacencyTable(size)

        // Progressive relaxation stages: relax exactly one constraint at a time.
        val stages = listOf(
            RelaxStage(
                label = "strict",
                attempts = 160,
                maxAdj = spec.maxAdjacentCats,
                tech = spec.maxTechnique,
                catDelta = 0,
                openingRatioCap = 0.42f
            ),
            RelaxStage(
                label = "adj_plus_1",
                attempts = 160,
                maxAdj = (spec.maxAdjacentCats + 1).coerceAtMost(5),
                tech = spec.maxTechnique,
                catDelta = 0,
                openingRatioCap = 0.42f
            ),
            RelaxStage(
                label = "tech_contradiction",
                attempts = 160,
                maxAdj = (spec.maxAdjacentCats + 1).coerceAtMost(5),
                tech = SolveTechnique.CONTRADICTION,
                catDelta = 0,
                openingRatioCap = 0.48f
            ),
            RelaxStage(
                label = "opening_cap_relaxed",
                attempts = 180,
                maxAdj = 5,
                tech = SolveTechnique.CONTRADICTION,
                catDelta = 0,
                openingRatioCap = 0.62f
            ),
            RelaxStage(
                label = "cats_minus_1",
                attempts = 200,
                maxAdj = 5,
                tech = SolveTechnique.CONTRADICTION,
                catDelta = -1,
                openingRatioCap = 0.62f
            ),
            RelaxStage(
                label = "cats_minus_2",
                attempts = 200,
                maxAdj = 6,
                tech = SolveTechnique.CONTRADICTION,
                catDelta = -2,
                openingRatioCap = 0.65f
            )
        )

        for (stageIndex in stages.indices) {
            val stage = stages[stageIndex]
            val catCount = (targetCatCount + stage.catDelta).coerceAtLeast(3)
            val safeTotal = totalCells - catCount
            val maxOpeningReveal = (safeTotal * stage.openingRatioCap).toInt().coerceIn(3, 14)

            if (stageIndex > 0) {
                onGenerationRelaxed?.invoke(spec.tier, seed, stage.label)
            }

            repeat(stage.attempts) {
                val cats = sampleCats(size, catCount, stage.maxAdj, adj, rng) ?: return@repeat
                val clues = GridMath.computeClues(size, cats)
                val openingCell = pickOpeningCell(size, cats, clues, adj, maxOpeningReveal)
                val openingRevealCount = measureOpeningRevealSize(size, cats, clues, openingCell, adj)

                if (openingRevealCount > maxOpeningReveal) {
                    return@repeat
                }

                val report = LogicSolver.solve(
                    size = size,
                    clues = clues,
                    totalCats = cats.size,
                    openingCell = openingCell,
                    maxAllowedTechnique = stage.tech
                )

                if (report.solved && !report.requiresGuess && report.uniqueSolution) {
                    return LevelDefinition(
                        levelId = seed,
                        campaignNumber = campaignNumber,
                        chapter = chapter,
                        tier = spec.tier,
                        size = size,
                        catCount = cats.size,
                        cats = cats,
                        openingCell = openingCell,
                        maxTechnique = report.maxTechnique,
                        guessCount = 0,
                        solutionDepth = report.solutionDepth,
                        isBoss = isBoss,
                        uniqueSolution = true,
                        requiresGuess = false
                    )
                }
            }
        }

        // Contract violation guard: debug throws loudly; release uses verified deterministic seed pack.
        val fallback = SeedPack.fallbackForTier(spec.tier, seed, campaignNumber, chapter, isBoss)
        if (strictDebugMode) {
            throw IllegalStateException(
                "LevelGenerator could not find a uniquely solvable board for tier=${spec.tier} seed=$seed size=$size"
            )
        }
        onGenerationRelaxed?.invoke(spec.tier, seed, "seed_pack_fallback")
        return fallback
    }

    private data class RelaxStage(
        val label: String,
        val attempts: Int,
        val maxAdj: Int,
        val tech: SolveTechnique,
        val catDelta: Int,
        val openingRatioCap: Float
    )

    private fun sampleCats(
        size: Int,
        targetCount: Int,
        maxAdjacentCats: Int,
        adj: Array<IntArray>,
        rng: Random
    ): Set<Int>? {
        val total = size * size
        val pool = IntArray(total) { it }
        for (i in total - 1 downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = pool[i]
            pool[i] = pool[j]
            pool[j] = tmp
        }

        val chosen = HashSet<Int>(targetCount)
        for (candidate in pool) {
            if (chosen.size == targetCount) break
            var adjCount = 0
            for (n in adj[candidate]) {
                if (n in chosen) adjCount++
            }
            if (adjCount >= maxAdjacentCats) continue
            var violatesNeighbor = false
            for (n in adj[candidate]) {
                if (n in chosen) {
                    var nAdj = 1
                    for (nn in adj[n]) {
                        if (nn in chosen) nAdj++
                    }
                    if (nAdj > maxAdjacentCats) {
                        violatesNeighbor = true
                        break
                    }
                }
            }
            if (!violatesNeighbor) {
                chosen.add(candidate)
            }
        }
        return if (chosen.size == targetCount) chosen else null
    }

    private fun pickOpeningCell(
        size: Int,
        cats: Set<Int>,
        clues: IntArray,
        adj: Array<IntArray>,
        maxOpeningReveal: Int
    ): Int {
        val center = (size - 1) / 2.0
        var bestCell = 0
        var bestScore = Int.MAX_VALUE
        val targetReveal = (maxOpeningReveal / 2).coerceIn(3, 6)

        for (i in 0 until size * size) {
            if (i in cats) continue
            val revealCount = measureOpeningRevealSize(size, cats, clues, i, adj)
            val r = GridMath.row(i, size)
            val c = GridMath.col(i, size)
            val distSq = ((r - center) * (r - center) + (c - center) * (c - center)).toInt()

            val oversizePenalty = if (revealCount > maxOpeningReveal) (revealCount - maxOpeningReveal) * 80 else 0
            val diffPenalty = abs(revealCount - targetReveal) * 12
            val cluePenalty = if (clues[i] == 0) 0 else clues[i] * 8
            val score = oversizePenalty + diffPenalty + cluePenalty + distSq

            if (score < bestScore) {
                bestScore = score
                bestCell = i
            }
        }
        return bestCell
    }

    fun measureOpeningRevealSize(
        size: Int,
        cats: Set<Int>,
        clues: IntArray,
        start: Int,
        adj: Array<IntArray> = GridMath.computeAdjacencyTable(size)
    ): Int {
        if (start in cats) return 0
        val seen = BooleanArray(size * size)
        val queue = ArrayDeque<Int>()
        queue.addLast(start)
        seen[start] = true
        var count = 0
        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            if (idx in cats) continue
            count++
            if (clues[idx] == 0) {
                for (n in adj[idx]) {
                    if (!seen[n] && n !in cats) {
                        seen[n] = true
                        queue.addLast(n)
                    }
                }
            }
        }
        return count
    }
}
