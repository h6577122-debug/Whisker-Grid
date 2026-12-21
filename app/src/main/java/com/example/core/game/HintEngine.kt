package com.example.core.game

import com.example.core.model.GameState
import com.example.core.model.HintAction
import com.example.core.model.HintReason
import com.example.core.model.HintStage
import com.example.core.model.HintSuggestion
import com.example.core.model.SolveTechnique

/**
 * Pure Kotlin hint engine that delegates directly to [LogicSolver.findNextDeduction]
 * (single source of truth for deduction rules). Zero Android dependencies.
 */
object HintEngine {
    fun suggest(state: GameState): HintSuggestion? {
        val size = state.size
        val cells = state.cells
        val total = cells.size

        // 0. Flag any incorrect player flag first (including on the opening cell) so deductions stay sound
        for (cell in cells) {
            if (cell.flagged && !cell.hasCat) {
                return HintSuggestion(
                    cellIndex = cell.index,
                    action = HintAction.REMOVE_WRONG_FLAG,
                    technique = SolveTechnique.CONTRADICTION,
                    reasonKey = HintReason.REMOVE_WRONG_FLAG,
                    isLogicalDeduction = false
                )
            }
        }

        // 1. If nothing revealed yet, point to safe opening cell
        if (state.revealedSafeCount == 0 && state.openingCell in cells.indices && !cells[state.openingCell].hasCat) {
            return HintSuggestion(
                cellIndex = state.openingCell,
                action = HintAction.REVEAL_SAFE,
                technique = SolveTechnique.NAKED_ZERO,
                sourceClueIndex = null,
                reasonKey = HintReason.OPENING_SAFE,
                isLogicalDeduction = true
            )
        }

        // Build player-visible arrays only (no peeking at hidden cells' cat state)
        val clues = IntArray(total) { cells[it].adjacentCats }
        val known = IntArray(total) { idx ->
            val c = cells[idx]
            when {
                c.revealed && c.hasCat -> LogicSolver.CAT
                c.revealed -> LogicSolver.SAFE
                c.flagged -> LogicSolver.CAT
                else -> LogicSolver.UNKNOWN
            }
        }
        val revealed = BooleanArray(total) { idx -> cells[idx].revealed && !cells[idx].hasCat }
        val adj = GridMath.computeAdjacencyTable(size)

        // 2. Ask LogicSolver for the next exact logical deduction (single source of truth)
        val deduction = LogicSolver.findNextDeduction(
            size = size,
            clues = clues,
            known = known,
            revealed = revealed,
            totalCats = state.catCount,
            maxAllowedTechnique = SolveTechnique.CONTRADICTION,
            adj = adj
        )

        if (deduction != null && deduction.progress) {
            val isSafe = deduction.safeCells.isNotEmpty()
            val target = if (isSafe) deduction.safeCells.first() else deduction.catCells.first()
            val action = if (isSafe) HintAction.REVEAL_SAFE else HintAction.FLAG_CAT
            val chosenSource = if (isSafe) {
                deduction.safeSourceClueIndex ?: deduction.sourceClueIndex
            } else {
                deduction.catSourceClueIndex ?: deduction.sourceClueIndex
            }
            val chosenSecondary = if (isSafe) {
                deduction.safeSecondaryClueIndex ?: deduction.secondaryClueIndex
            } else {
                deduction.catSecondaryClueIndex ?: deduction.secondaryClueIndex
            }
            val chosenClueValue = if (chosenSource != null) {
                clues[chosenSource]
            } else if (isSafe) {
                deduction.safeClueValue
            } else {
                deduction.catClueValue
            }
            val effectiveTechnique = when (deduction.technique) {
                SolveTechnique.ALL_HIDDEN_ARE_SAFE,
                SolveTechnique.ALL_HIDDEN_ARE_CATS ->
                    if (isSafe) SolveTechnique.ALL_HIDDEN_ARE_SAFE else SolveTechnique.ALL_HIDDEN_ARE_CATS
                else -> deduction.technique
            }
            val reasonKey = when (effectiveTechnique) {
                SolveTechnique.ALL_HIDDEN_ARE_SAFE ->
                    if (chosenSource != null) HintReason.DIRECT_ALL_SAFE else HintReason.GLOBAL_SAFE
                SolveTechnique.ALL_HIDDEN_ARE_CATS ->
                    if (chosenSource != null) HintReason.DIRECT_ALL_CATS else HintReason.GLOBAL_CAT
                SolveTechnique.SUBSET ->
                    if (isSafe) HintReason.SUBSET_SAFE else HintReason.SUBSET_CAT
                SolveTechnique.OVERLAP ->
                    if (isSafe) HintReason.OVERLAP_SAFE else HintReason.OVERLAP_CAT
                SolveTechnique.CONTRADICTION ->
                    if (isSafe) HintReason.CONTRADICTION_SAFE else HintReason.CONTRADICTION_CAT
                else ->
                    if (isSafe) HintReason.DIRECT_ALL_SAFE else HintReason.DIRECT_ALL_CATS
            }
            val secondaryCount = if (chosenSource != null && !isSafe) {
                val flagged = adj[chosenSource].count { known[it] == LogicSolver.CAT }
                (clues[chosenSource] - flagged).coerceAtLeast(1)
            } else {
                chosenClueValue
            }
            val initialStage = if (chosenSource != null) {
                HintStage.REGION_CONSTRAINT
            } else {
                HintStage.EXACT_MOVE
            }
            return HintSuggestion(
                cellIndex = target,
                action = action,
                technique = effectiveTechnique,
                sourceClueIndex = chosenSource,
                secondaryClueIndex = chosenSecondary,
                reasonKey = reasonKey,
                reasonClueValue = chosenClueValue,
                reasonSecondaryValue = secondaryCount,
                isLogicalDeduction = true,
                stage = initialStage
            )
        }

        // 3. Honest fallback if board is somehow un-deducible from current partial state
        val unrevealedSafe = cells.firstOrNull { !it.revealed && !it.flagged && !it.hasCat }
        if (unrevealedSafe != null) {
            return HintSuggestion(
                cellIndex = unrevealedSafe.index,
                action = HintAction.REVEAL_SAFE,
                technique = SolveTechnique.CONTRADICTION,
                reasonKey = HintReason.REVEAL_SAFE_TIEBREAK,
                isLogicalDeduction = false
            )
        }
        val unflaggedCat = cells.firstOrNull { !it.revealed && !it.flagged && it.hasCat }
        return unflaggedCat?.let {
            HintSuggestion(
                cellIndex = it.index,
                action = HintAction.FLAG_CAT,
                technique = SolveTechnique.ALL_HIDDEN_ARE_CATS,
                reasonKey = HintReason.FLAG_CAT_TIEBREAK,
                isLogicalDeduction = false
            )
        }
    }
}
