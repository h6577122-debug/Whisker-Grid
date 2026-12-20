package com.example.core.game

import com.example.core.model.SolveTechnique
import kotlin.math.max
import kotlin.math.min

/**
 * Structured single deduction step returned by [LogicSolver.findNextDeduction].
 * Reused directly by HintEngine so solver and hints share one source of truth.
 */
data class Deduction(
    val safeCells: Set<Int> = emptySet(),
    val catCells: Set<Int> = emptySet(),
    val technique: SolveTechnique = SolveTechnique.NAKED_ZERO,
    val sourceClueIndex: Int? = null,
    val secondaryClueIndex: Int? = null,
    val clueValue: Int = 0,
    val safeSourceClueIndex: Int? = null,
    val safeSecondaryClueIndex: Int? = null,
    val safeClueValue: Int = 0,
    val catSourceClueIndex: Int? = null,
    val catSecondaryClueIndex: Int? = null,
    val catClueValue: Int = 0
) {
    val progress: Boolean get() = safeCells.isNotEmpty() || catCells.isNotEmpty()
}

data class SolveReport(
    val solved: Boolean,
    val maxTechnique: SolveTechnique,
    val guessCount: Int,
    val solutionDepth: Int,
    val branchFactor: Double,
    val requiresGuess: Boolean,
    val uniqueSolution: Boolean
)

/**
 * Pure Kotlin deterministic deduction solver and exact uniqueness verifier.
 * Zero Android dependencies. Never peeks at the ground-truth cat set.
 *
 * Technique stack:
 * NAKED_ZERO -> ALL_HIDDEN_ARE_CATS -> ALL_HIDDEN_ARE_SAFE -> SUBSET -> OVERLAP -> CONTRADICTION.
 */
object LogicSolver {
    const val UNKNOWN = 0
    const val SAFE = 1
    const val CAT = 2

    private data class Constraint(
        val cells: IntArray,
        val catsRemaining: Int,
        val sourceIndex: Int,
        val clueValue: Int
    )

    /**
     * Solves strictly from [openingCell] using only revealed clues and [totalCats].
     * Never accesses the true cat set. Tier 5 is capped at [SolveTechnique.CONTRADICTION]
     * so every accepted board is logically solvable with zero guessing.
     */
    fun solve(
        size: Int,
        clues: IntArray,
        totalCats: Int,
        openingCell: Int,
        maxAllowedTechnique: SolveTechnique
    ): SolveReport {
        val total = size * size
        val adj = GridMath.computeAdjacencyTable(size)
        val known = IntArray(total) // 0=unknown, 1=safe, 2=cat
        val revealed = BooleanArray(total)
        val effectiveMaxTech = if (maxAllowedTechnique.rank > SolveTechnique.CONTRADICTION.rank) {
            SolveTechnique.CONTRADICTION
        } else {
            maxAllowedTechnique
        }

        // Start by revealing opening cell (and flood-filling zeros)
        revealWithFloodFill(openingCell, clues, adj, known, revealed)

        var maxTech = SolveTechnique.NAKED_ZERO
        var depth = 0
        var totalBranch = 0
        var branchSteps = 0

        while (true) {
            val unknownCount = countState(known, UNKNOWN)
            val knownCats = countState(known, CAT)
            val remainingCats = totalCats - knownCats

            // Solved strictly when every single cell is classified (safe revealed or cat proven)
            // and the total deduced cats matches totalCats exactly.
            if (unknownCount == 0 && remainingCats == 0) {
                return SolveReport(
                    solved = true,
                    maxTechnique = maxTech,
                    guessCount = 0,
                    solutionDepth = depth,
                    branchFactor = if (branchSteps > 0) totalBranch.toDouble() / branchSteps else 1.0,
                    requiresGuess = false,
                    uniqueSolution = true
                )
            }

            // If deduction ever contradicts itself, report unsolved immediately
            if (remainingCats < 0 || remainingCats > unknownCount) {
                return SolveReport(
                    solved = false,
                    maxTechnique = maxTech,
                    guessCount = 0,
                    solutionDepth = depth,
                    branchFactor = if (branchSteps > 0) totalBranch.toDouble() / branchSteps else 0.0,
                    requiresGuess = true,
                    uniqueSolution = false
                )
            }

            depth++
            val constraints = buildConstraints(clues, adj, known, revealed, total)
            totalBranch += constraints.size
            branchSteps++

            val deduction = findNextDeductionInternal(
                constraints = constraints,
                known = known,
                clues = clues,
                adj = adj,
                revealed = revealed,
                total = total,
                totalCats = totalCats,
                maxAllowedTechnique = effectiveMaxTech
            )

            if (deduction != null && deduction.progress) {
                if (deduction.technique.rank > maxTech.rank) maxTech = deduction.technique
                commitDeductions(deduction.safeCells, deduction.catCells, clues, adj, known, revealed)
                continue
            }

            // Stuck without guessing: verify whether remaining board even has a unique solution
            val solutions = countSolutions(
                size = size,
                clues = clues,
                revealed = revealed,
                initialKnown = known,
                totalCats = totalCats,
                adj = adj,
                maxSolutions = 2
            )
            return SolveReport(
                solved = false,
                maxTechnique = maxTech,
                guessCount = 0,
                solutionDepth = depth,
                branchFactor = if (branchSteps > 0) totalBranch.toDouble() / branchSteps else 0.0,
                requiresGuess = solutions == 1,
                uniqueSolution = solutions == 1
            )
        }
    }

    /**
     * Public single-step deduction API used by [HintEngine] (single source of truth).
     * Operates solely on player-visible state (`known`, `revealed`, `clues` of revealed cells, `totalCats`).
     */
    fun findNextDeduction(
        size: Int,
        clues: IntArray,
        known: IntArray,
        revealed: BooleanArray,
        totalCats: Int,
        maxAllowedTechnique: SolveTechnique = SolveTechnique.CONTRADICTION,
        adj: Array<IntArray> = GridMath.computeAdjacencyTable(size)
    ): Deduction? {
        val total = size * size
        val constraints = buildConstraints(clues, adj, known, revealed, total)
        return findNextDeductionInternal(
            constraints = constraints,
            known = known,
            clues = clues,
            adj = adj,
            revealed = revealed,
            total = total,
            totalCats = totalCats,
            maxAllowedTechnique = maxAllowedTechnique
        )
    }

    /**
     * Exact DFS/backtracking solution counter with clue propagation and MRV branching.
     * Stops as soon as [maxSolutions] distinct valid cat placements are found.
     * Returns 0 (inconsistent), 1 (unique), or >= [maxSolutions] (ambiguous).
     */
    fun countSolutions(
        size: Int,
        clues: IntArray,
        revealed: BooleanArray,
        initialKnown: IntArray,
        totalCats: Int,
        adj: Array<IntArray> = GridMath.computeAdjacencyTable(size),
        maxSolutions: Int = 2,
        nodeLimit: Int = 50_000
    ): Int {
        val total = size * size
        val state = initialKnown.copyOf()
        var found = 0
        var nodesVisited = 0

        fun propagate(arr: IntArray): Boolean {
            var changed = true
            while (changed) {
                changed = false
                var catSum = 0
                var unkSum = 0
                for (i in 0 until total) {
                    when (arr[i]) {
                        CAT -> catSum++
                        UNKNOWN -> unkSum++
                    }
                }
                if (catSum > totalCats || catSum + unkSum < totalCats) return false
                if (unkSum > 0) {
                    if (catSum == totalCats) {
                        for (i in 0 until total) if (arr[i] == UNKNOWN) {
                            arr[i] = SAFE
                            changed = true
                        }
                    } else if (catSum + unkSum == totalCats) {
                        for (i in 0 until total) if (arr[i] == UNKNOWN) {
                            arr[i] = CAT
                            changed = true
                        }
                    }
                }

                for (i in 0 until total) {
                    if (!revealed[i]) continue
                    val clue = clues[i]
                    var catN = 0
                    var unkN = 0
                    for (n in adj[i]) {
                        when (arr[n]) {
                            CAT -> catN++
                            UNKNOWN -> unkN++
                        }
                    }
                    val rem = clue - catN
                    if (rem < 0 || rem > unkN) return false
                    if (unkN > 0) {
                        if (rem == 0) {
                            for (n in adj[i]) if (arr[n] == UNKNOWN) {
                                arr[n] = SAFE
                                changed = true
                            }
                        } else if (rem == unkN) {
                            for (n in adj[i]) if (arr[n] == UNKNOWN) {
                                arr[n] = CAT
                                changed = true
                            }
                        }
                    }
                }
            }
            return true
        }

        fun pickBranchCell(arr: IntArray): Int {
            // Prefer unknown cell participating in the tightest revealed constraint (MRV)
            var bestCell = -1
            var bestScore = Int.MAX_VALUE
            for (i in 0 until total) {
                if (!revealed[i]) continue
                var unkN = 0
                var firstUnk = -1
                for (n in adj[i]) {
                    if (arr[n] == UNKNOWN) {
                        if (firstUnk == -1) firstUnk = n
                        unkN++
                    }
                }
                if (unkN in 1 until bestScore) {
                    bestScore = unkN
                    bestCell = firstUnk
                }
            }
            if (bestCell != -1) return bestCell
            for (i in 0 until total) {
                if (arr[i] == UNKNOWN) return i
            }
            return -1
        }

        fun dfs(arr: IntArray) {
            if (found >= maxSolutions || ++nodesVisited > nodeLimit) return
            val work = arr.copyOf()
            if (!propagate(work)) return

            val branch = pickBranchCell(work)
            if (branch == -1) {
                // Verify all clues and cat total are satisfied
                if (countState(work, CAT) == totalCats) {
                    found++
                }
                return
            }

            // If we hit unconstrained non-frontier cells, use binomial shortcut:
            // Any choice of k remaining cats among u unconstrained cells yields C(u, k) solutions.
            var hasFrontierUnknown = false
            for (i in 0 until total) {
                if (!revealed[i]) continue
                for (n in adj[i]) {
                    if (work[n] == UNKNOWN) {
                        hasFrontierUnknown = true
                        break
                    }
                }
                if (hasFrontierUnknown) break
            }
            if (!hasFrontierUnknown) {
                val u = countState(work, UNKNOWN)
                val k = totalCats - countState(work, CAT)
                if (k < 0 || k > u) return
                found += if (k == 0 || k == u) 1 else maxSolutions
                return
            }

            work[branch] = CAT
            dfs(work)
            if (found >= maxSolutions) return

            work[branch] = SAFE
            dfs(work)
        }

        dfs(state)
        return found.coerceAtMost(maxSolutions)
    }

    /**
     * Convenience uniqueness verifier for tests and LevelDefinition invariants.
     * Proves that starting from [openingCell] with zero guessing, the solver completes
     * AND the backtracking counter confirms exactly 1 valid cat placement.
     */
    fun isUniquelySolvableByLogic(
        size: Int,
        cats: Set<Int>,
        openingCell: Int,
        maxAllowedTechnique: SolveTechnique = SolveTechnique.CONTRADICTION
    ): Boolean {
        if (openingCell in cats) return false
        val clues = GridMath.computeClues(size, cats)
        val report = solve(
            size = size,
            clues = clues,
            totalCats = cats.size,
            openingCell = openingCell,
            maxAllowedTechnique = maxAllowedTechnique
        )
        return report.solved && !report.requiresGuess && report.uniqueSolution
    }

    private fun findNextDeductionInternal(
        constraints: List<Constraint>,
        known: IntArray,
        clues: IntArray,
        adj: Array<IntArray>,
        revealed: BooleanArray,
        total: Int,
        totalCats: Int,
        maxAllowedTechnique: SolveTechnique
    ): Deduction? {
        // Step 1: Direct single-clue rules
        val direct = applyDirectRules(constraints)
        if (direct.progress) return direct

        // Step 2: Subset rule
        if (maxAllowedTechnique.rank >= SolveTechnique.SUBSET.rank) {
            val subset = applySubsetRule(constraints)
            if (subset.progress) return subset
        }

        // Step 3: Overlap rule
        if (maxAllowedTechnique.rank >= SolveTechnique.OVERLAP.rank) {
            val overlap = applyOverlapRule(constraints)
            if (overlap.progress) return overlap
        }

        // Step 4: Global cat count rule
        val knownCats = countState(known, CAT)
        val unknownCells = collectUnknown(known, total)
        val remainingCats = totalCats - knownCats
        if (unknownCells.isNotEmpty() && (remainingCats == 0 || remainingCats == unknownCells.size)) {
            return if (remainingCats == 0) {
                Deduction(
                    safeCells = unknownCells.toSet(),
                    technique = SolveTechnique.ALL_HIDDEN_ARE_SAFE,
                    clueValue = 0
                )
            } else {
                Deduction(
                    catCells = unknownCells.toSet(),
                    technique = SolveTechnique.ALL_HIDDEN_ARE_CATS,
                    clueValue = remainingCats
                )
            }
        }

        // Step 5: Contradiction (1-step proof)
        if (maxAllowedTechnique.rank >= SolveTechnique.CONTRADICTION.rank) {
            val contra = applyContradiction(constraints, known, clues, adj, revealed, total, totalCats)
            if (contra.progress) return contra
        }

        return null
    }

    private fun revealWithFloodFill(
        start: Int,
        clues: IntArray,
        adj: Array<IntArray>,
        known: IntArray,
        revealed: BooleanArray
    ) {
        if (revealed[start]) return
        val stack = ArrayDeque<Int>()
        stack.addLast(start)
        while (stack.isNotEmpty()) {
            val idx = stack.removeLast()
            if (revealed[idx]) continue
            revealed[idx] = true
            known[idx] = SAFE
            if (clues[idx] == 0) {
                for (n in adj[idx]) {
                    if (!revealed[n]) {
                        stack.addLast(n)
                    }
                }
            }
        }
    }

    private fun commitDeductions(
        safeCells: Set<Int>,
        catCells: Set<Int>,
        clues: IntArray,
        adj: Array<IntArray>,
        known: IntArray,
        revealed: BooleanArray
    ) {
        for (c in catCells) {
            known[c] = CAT
        }
        for (s in safeCells) {
            revealWithFloodFill(s, clues, adj, known, revealed)
        }
    }

    private fun buildConstraints(
        clues: IntArray,
        adj: Array<IntArray>,
        known: IntArray,
        revealed: BooleanArray,
        total: Int
    ): List<Constraint> {
        val list = ArrayList<Constraint>(total / 2)
        for (i in 0 until total) {
            if (!revealed[i]) continue
            val clue = clues[i]
            var catCount = 0
            val unk = IntArray(8)
            var uLen = 0
            for (n in adj[i]) {
                when (known[n]) {
                    CAT -> catCount++
                    UNKNOWN -> unk[uLen++] = n
                }
            }
            if (uLen > 0) {
                list.add(Constraint(unk.copyOf(uLen), clue - catCount, i, clue))
            }
        }
        return list
    }

    private fun applyDirectRules(constraints: List<Constraint>): Deduction {
        val safe = LinkedHashSet<Int>()
        val cats = LinkedHashSet<Int>()
        var tech = SolveTechnique.NAKED_ZERO
        var safeSrc: Int? = null
        var safeClueVal = 0
        var catSrc: Int? = null
        var catClueVal = 0
        for (c in constraints) {
            if (c.catsRemaining == 0) {
                for (cell in c.cells) safe.add(cell)
                if (safeSrc == null) {
                    safeSrc = c.sourceIndex
                    safeClueVal = c.clueValue
                }
                if (SolveTechnique.ALL_HIDDEN_ARE_SAFE.rank > tech.rank) {
                    tech = SolveTechnique.ALL_HIDDEN_ARE_SAFE
                }
            } else if (c.catsRemaining == c.cells.size) {
                for (cell in c.cells) cats.add(cell)
                if (catSrc == null) {
                    catSrc = c.sourceIndex
                    catClueVal = c.clueValue
                }
                if (SolveTechnique.ALL_HIDDEN_ARE_CATS.rank > tech.rank) {
                    tech = SolveTechnique.ALL_HIDDEN_ARE_CATS
                }
            }
        }
        return Deduction(
            safeCells = safe,
            catCells = cats,
            technique = tech,
            sourceClueIndex = safeSrc ?: catSrc,
            clueValue = if (safeSrc != null) safeClueVal else catClueVal,
            safeSourceClueIndex = safeSrc,
            safeClueValue = safeClueVal,
            catSourceClueIndex = catSrc,
            catClueValue = catClueVal
        )
    }

    private fun applySubsetRule(constraints: List<Constraint>): Deduction {
        val safe = LinkedHashSet<Int>()
        val cats = LinkedHashSet<Int>()
        var safeSrc: Int? = null
        var safeSec: Int? = null
        var safeClueVal = 0
        var catSrc: Int? = null
        var catSec: Int? = null
        var catClueVal = 0
        for (i in constraints.indices) {
            val a = constraints[i]
            for (j in constraints.indices) {
                if (i == j) continue
                val b = constraints[j]
                if (a.cells.size >= b.cells.size) continue
                if (isSubset(a.cells, b.cells)) {
                    val diff = difference(b.cells, a.cells)
                    val remDiff = b.catsRemaining - a.catsRemaining
                    if (remDiff == 0 && diff.isNotEmpty()) {
                        for (c in diff) safe.add(c)
                        if (safeSrc == null) {
                            safeSrc = b.sourceIndex
                            safeSec = a.sourceIndex
                            safeClueVal = b.clueValue
                        }
                    } else if (remDiff == diff.size && diff.isNotEmpty()) {
                        for (c in diff) cats.add(c)
                        if (catSrc == null) {
                            catSrc = b.sourceIndex
                            catSec = a.sourceIndex
                            catClueVal = b.clueValue
                        }
                    }
                }
            }
        }
        return Deduction(
            safeCells = safe,
            catCells = cats,
            technique = SolveTechnique.SUBSET,
            sourceClueIndex = safeSrc ?: catSrc,
            secondaryClueIndex = if (safeSrc != null) safeSec else catSec,
            clueValue = if (safeSrc != null) safeClueVal else catClueVal,
            safeSourceClueIndex = safeSrc,
            safeSecondaryClueIndex = safeSec,
            safeClueValue = safeClueVal,
            catSourceClueIndex = catSrc,
            catSecondaryClueIndex = catSec,
            catClueValue = catClueVal
        )
    }

    private fun applyOverlapRule(constraints: List<Constraint>): Deduction {
        val safe = LinkedHashSet<Int>()
        val cats = LinkedHashSet<Int>()
        var safeSrc: Int? = null
        var safeSec: Int? = null
        var safeClueVal = 0
        var catSrc: Int? = null
        var catSec: Int? = null
        var catClueVal = 0
        for (i in constraints.indices) {
            val a = constraints[i]
            for (j in i + 1 until constraints.size) {
                val b = constraints[j]
                var sharedCount = 0
                for (ca in a.cells) {
                    for (cb in b.cells) {
                        if (ca == cb) {
                            sharedCount++
                            break
                        }
                    }
                }
                if (sharedCount == 0) continue

                val onlyA = difference(a.cells, b.cells)
                val onlyB = difference(b.cells, a.cells)
                val minShared = max(0, max(a.catsRemaining - onlyA.size, b.catsRemaining - onlyB.size))
                val maxShared = min(sharedCount, min(a.catsRemaining, b.catsRemaining))

                if (onlyA.isNotEmpty()) {
                    val minOnlyA = a.catsRemaining - maxShared
                    val maxOnlyA = a.catsRemaining - minShared
                    if (maxOnlyA == 0) {
                        for (c in onlyA) safe.add(c)
                        if (safeSrc == null) { safeSrc = a.sourceIndex; safeSec = b.sourceIndex; safeClueVal = a.clueValue }
                    }
                    if (minOnlyA == onlyA.size) {
                        for (c in onlyA) cats.add(c)
                        if (catSrc == null) { catSrc = a.sourceIndex; catSec = b.sourceIndex; catClueVal = a.clueValue }
                    }
                }
                if (onlyB.isNotEmpty()) {
                    val minOnlyB = b.catsRemaining - maxShared
                    val maxOnlyB = b.catsRemaining - minShared
                    if (maxOnlyB == 0) {
                        for (c in onlyB) safe.add(c)
                        if (safeSrc == null) { safeSrc = b.sourceIndex; safeSec = a.sourceIndex; safeClueVal = b.clueValue }
                    }
                    if (minOnlyB == onlyB.size) {
                        for (c in onlyB) cats.add(c)
                        if (catSrc == null) { catSrc = b.sourceIndex; catSec = a.sourceIndex; catClueVal = b.clueValue }
                    }
                }
            }
        }
        return Deduction(
            safeCells = safe,
            catCells = cats,
            technique = SolveTechnique.OVERLAP,
            sourceClueIndex = safeSrc ?: catSrc,
            secondaryClueIndex = if (safeSrc != null) safeSec else catSec,
            clueValue = if (safeSrc != null) safeClueVal else catClueVal,
            safeSourceClueIndex = safeSrc,
            safeSecondaryClueIndex = safeSec,
            safeClueValue = safeClueVal,
            catSourceClueIndex = catSrc,
            catSecondaryClueIndex = catSec,
            catClueValue = catClueVal
        )
    }

    private fun applyContradiction(
        constraints: List<Constraint>,
        known: IntArray,
        clues: IntArray,
        adj: Array<IntArray>,
        revealed: BooleanArray,
        total: Int,
        totalCats: Int
    ): Deduction {
        val frontier = LinkedHashSet<Int>()
        for (c in constraints) {
            for (cell in c.cells) frontier.add(cell)
        }
        for (candidate in frontier) {
            if (isContradiction(candidate, CAT, known, clues, adj, revealed, total, totalCats)) {
                return Deduction(safeCells = setOf(candidate), technique = SolveTechnique.CONTRADICTION)
            } else if (isContradiction(candidate, SAFE, known, clues, adj, revealed, total, totalCats)) {
                return Deduction(catCells = setOf(candidate), technique = SolveTechnique.CONTRADICTION)
            }
        }
        return Deduction(technique = SolveTechnique.CONTRADICTION)
    }

    private fun isContradiction(
        candidate: Int,
        assumption: Int,
        baseKnown: IntArray,
        clues: IntArray,
        adj: Array<IntArray>,
        revealed: BooleanArray,
        total: Int,
        totalCats: Int
    ): Boolean {
        val known = baseKnown.copyOf()
        known[candidate] = assumption

        var changed = true
        var guard = 0
        while (changed && guard++ < 48) {
            changed = false
            var knownCatSum = 0
            var unknownSum = 0
            for (i in 0 until total) {
                when (known[i]) {
                    CAT -> knownCatSum++
                    UNKNOWN -> unknownSum++
                }
            }
            if (knownCatSum > totalCats || knownCatSum + unknownSum < totalCats) return true

            for (i in 0 until total) {
                if (!revealed[i]) continue
                val clue = clues[i]
                var catN = 0
                var unkN = 0
                for (n in adj[i]) {
                    when (known[n]) {
                        CAT -> catN++
                        UNKNOWN -> unkN++
                    }
                }
                val rem = clue - catN
                if (rem < 0 || rem > unkN) return true
                if (unkN > 0) {
                    if (rem == 0) {
                        for (n in adj[i]) if (known[n] == UNKNOWN) {
                            known[n] = SAFE
                            changed = true
                        }
                    } else if (rem == unkN) {
                        for (n in adj[i]) if (known[n] == UNKNOWN) {
                            known[n] = CAT
                            changed = true
                        }
                    }
                }
            }
        }
        return false
    }

    private fun isSubset(a: IntArray, b: IntArray): Boolean {
        for (ca in a) {
            var found = false
            for (cb in b) {
                if (ca == cb) {
                    found = true
                    break
                }
            }
            if (!found) return false
        }
        return true
    }

    private fun difference(b: IntArray, a: IntArray): IntArray {
        val out = IntArray(b.size)
        var len = 0
        for (cb in b) {
            var inA = false
            for (ca in a) {
                if (cb == ca) {
                    inA = true
                    break
                }
            }
            if (!inA) out[len++] = cb
        }
        return out.copyOf(len)
    }

    private fun countState(known: IntArray, state: Int): Int {
        var c = 0
        for (v in known) if (v == state) c++
        return c
    }

    private fun collectUnknown(known: IntArray, total: Int): IntArray {
        val out = IntArray(total)
        var len = 0
        for (i in 0 until total) if (known[i] == UNKNOWN) out[len++] = i
        return out.copyOf(len)
    }
}
