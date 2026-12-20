package com.example.core.game

import com.example.core.model.CellState
import com.example.core.model.GameAction
import com.example.core.model.GameEvent
import com.example.core.model.GameMode
import com.example.core.model.GameState
import com.example.core.model.GameStatus
import com.example.core.model.GameStepResult
import com.example.core.model.LevelDefinition

/**
 * Pure deterministic game state machine. No coroutines, no Android types.
 */
object GameEngine {
    const val DEFAULT_MAX_MISTAKES = 3

    fun createState(level: LevelDefinition, mode: GameMode): GameState {
        val clues = GridMath.computeClues(level.size, level.cats)
        val cells = List(level.totalCells) { idx ->
            CellState(
                index = idx,
                hasCat = idx in level.cats,
                revealed = false,
                flagged = false,
                adjacentCats = clues[idx]
            )
        }
        return GameState(
            levelId = level.levelId,
            campaignNumber = level.campaignNumber,
            mode = mode,
            tier = level.tier,
            size = level.size,
            catCount = level.catCount,
            openingCell = level.openingCell,
            maxTechnique = level.maxTechnique,
            cells = cells,
            maxMistakes = if (mode == GameMode.ZEN) Int.MAX_VALUE else DEFAULT_MAX_MISTAKES
        )
    }

    fun reduce(state: GameState, action: GameAction): GameStepResult {
        return when (action) {
            GameAction.ToggleFlagMode -> GameStepResult(
                state = state.copy(flagMode = !state.flagMode),
                events = emptyList()
            )
            GameAction.DismissHint -> GameStepResult(
                state = state.copy(activeHint = null),
                events = emptyList()
            )
            is GameAction.ShowHint -> {
                if (state.status != GameStatus.IN_PROGRESS) {
                    GameStepResult(state, emptyList())
                } else {
                    GameStepResult(
                        state = state.copy(
                            activeHint = action.hint,
                            hintsUsed = state.hintsUsed + 1
                        ),
                        events = listOf(GameEvent.HintShown(action.hint))
                    )
                }
            }
            is GameAction.TickElapsed -> {
                if (state.status != GameStatus.IN_PROGRESS) {
                    GameStepResult(state, emptyList())
                } else {
                    GameStepResult(state.copy(elapsedMs = state.elapsedMs + action.deltaMs), emptyList())
                }
            }
            GameAction.Revive -> {
                if (state.status != GameStatus.LOST || state.revived) {
                    GameStepResult(state, emptyList())
                } else {
                    val lastCat = state.lastMistakeCell
                    val updatedCells = state.cells.map { cell ->
                        if (cell.index == lastCat && cell.hasCat) {
                            cell.copy(revealed = false, flagged = true)
                        } else cell
                    }
                    GameStepResult(
                        state = state.copy(
                            cells = updatedCells,
                            mistakes = (state.mistakes - 1).coerceAtLeast(0),
                            status = GameStatus.IN_PROGRESS,
                            revived = true,
                            lastMistakeCell = null
                        ),
                        events = listOf(GameEvent.Revived)
                    )
                }
            }
            GameAction.Restart -> {
                val resetCells = state.cells.map { it.copy(revealed = false, flagged = false) }
                GameStepResult(
                    state = state.copy(
                        cells = resetCells,
                        mistakes = 0,
                        hintsUsed = 0,
                        moves = 0,
                        elapsedMs = 0L,
                        flagMode = false,
                        revived = false,
                        activeHint = null,
                        status = GameStatus.IN_PROGRESS,
                        lastMistakeCell = null,
                        lastRevealedCells = emptySet()
                    ),
                    events = emptyList()
                )
            }
            is GameAction.ToggleFlag -> handleToggleFlag(state, action.index)
            is GameAction.Reveal -> handleReveal(state, action.index)
            is GameAction.Chord -> handleChord(state, action.index)
        }
    }

    private fun handleToggleFlag(state: GameState, index: Int): GameStepResult {
        if (state.status != GameStatus.IN_PROGRESS || index !in state.cells.indices) {
            return GameStepResult(state, emptyList())
        }
        val cell = state.cells[index]
        if (cell.revealed) return GameStepResult(state, emptyList())

        val newFlagged = !cell.flagged
        val updated = state.cells.toMutableList()
        updated[index] = cell.copy(flagged = newFlagged)
        val clearHint = if (state.activeHint?.cellIndex == index) null else state.activeHint
        return GameStepResult(
            state = state.copy(
                cells = updated,
                activeHint = clearHint
            ),
            events = listOf(GameEvent.FlagToggled(index, newFlagged))
        )
    }

    private fun handleReveal(state: GameState, index: Int): GameStepResult {
        if (state.status != GameStatus.IN_PROGRESS || index !in state.cells.indices) {
            return GameStepResult(state, emptyList())
        }
        val cell = state.cells[index]
        if (cell.revealed || cell.flagged) return GameStepResult(state, emptyList())

        // Cat revealed -> mistake!
        if (cell.hasCat) {
            val updated = state.cells.toMutableList()
            updated[index] = cell.copy(revealed = true)
            val newMistakes = state.mistakes + 1
            val lost = state.mode != GameMode.ZEN && newMistakes >= state.maxMistakes
            val nextStatus = if (lost) GameStatus.LOST else GameStatus.IN_PROGRESS
            val events = mutableListOf<GameEvent>(GameEvent.MistakeMade(index, newMistakes))
            if (lost) events.add(GameEvent.LevelLost)
            return GameStepResult(
                state = state.copy(
                    cells = updated,
                    mistakes = newMistakes,
                    moves = state.moves + 1,
                    status = nextStatus,
                    lastMistakeCell = index,
                    activeHint = null
                ),
                events = events
            )
        }

        val updated = state.cells.toMutableList()
        val revealedNow = floodFillReveal(updated, state.size, index)
        val clearHint = if (state.activeHint?.cellIndex in revealedNow) null else state.activeHint
        val nextBase = state.copy(
            cells = updated,
            moves = state.moves + 1,
            activeHint = clearHint,
            lastMistakeCell = null,
            lastRevealedCells = revealedNow.toSet()
        )
        val events = mutableListOf<GameEvent>(
            GameEvent.CellsRevealed(revealedNow, floodFill = revealedNow.size > 1)
        )
        return finalizeWinIfAllSafeRevealed(nextBase, events)
    }

    private fun handleChord(state: GameState, index: Int): GameStepResult {
        if (state.status != GameStatus.IN_PROGRESS || index !in state.cells.indices) {
            return GameStepResult(state, emptyList())
        }
        val cell = state.cells[index]
        if (!cell.revealed || cell.hasCat || cell.adjacentCats == 0) {
            return GameStepResult(state, emptyList())
        }

        val neighbors = GridMath.neighbors(index, state.size)
        val flaggedNeighbors = neighbors.count { state.cells[it].flagged || (state.cells[it].revealed && state.cells[it].hasCat) }
        if (flaggedNeighbors != cell.adjacentCats) {
            return GameStepResult(state, listOf(GameEvent.ChordRejected(index)))
        }

        val targets = neighbors.filter { !state.cells[it].revealed && !state.cells[it].flagged }
        if (targets.isEmpty()) return GameStepResult(state, emptyList())

        var current = state
        val allEvents = mutableListOf<GameEvent>()
        val combinedRevealed = mutableListOf<Int>()

        for (t in targets) {
            if (current.status != GameStatus.IN_PROGRESS) break
            val step = handleReveal(current, t)
            current = step.state
            for (ev in step.events) {
                if (ev is GameEvent.CellsRevealed) {
                    combinedRevealed.addAll(ev.indices)
                } else {
                    allEvents.add(ev)
                }
            }
        }
        if (combinedRevealed.isNotEmpty()) {
            allEvents.add(0, GameEvent.CellsRevealed(combinedRevealed, floodFill = combinedRevealed.size > 1))
        }
        return GameStepResult(
            state = current.copy(lastRevealedCells = combinedRevealed.toSet()),
            events = allEvents
        )
    }

    private fun floodFillReveal(cells: MutableList<CellState>, size: Int, start: Int): List<Int> {
        val revealed = ArrayList<Int>()
        val queue = ArrayDeque<Int>()
        val seen = BooleanArray(cells.size)
        queue.addLast(start)
        seen[start] = true

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            val c = cells[idx]
            if (c.revealed || c.flagged || c.hasCat) continue
            cells[idx] = c.copy(revealed = true)
            revealed.add(idx)
            if (c.adjacentCats == 0) {
                for (n in GridMath.neighbors(idx, size)) {
                    if (!seen[n] && !cells[n].revealed && !cells[n].flagged && !cells[n].hasCat) {
                        seen[n] = true
                        queue.addLast(n)
                    }
                }
            }
        }
        return revealed
    }

    private fun finalizeWinIfAllSafeRevealed(
        state: GameState,
        events: MutableList<GameEvent>
    ): GameStepResult {
        val allSafeRevealed = state.cells.all { it.hasCat || it.revealed }
        if (!allSafeRevealed) {
            return GameStepResult(state, events)
        }
        val wonState = state.copy(
            status = GameStatus.WON,
            activeHint = null
        )
        val paws = wonState.computePaws()
        val yarnReward = calculateYarnReward(wonState.tier, paws, wonState.mode)
        events.add(GameEvent.LevelWon(paws, yarnReward))
        return GameStepResult(wonState, events)
    }

    fun calculateYarnReward(tier: Int, paws: Int, mode: GameMode): Int {
        val base = 10 + tier * 4 + paws * 5
        return when (mode) {
            GameMode.DAILY -> base * 2
            GameMode.ZEN -> 10 + tier * 2
            GameMode.CAMPAIGN -> base
        }
    }
}
