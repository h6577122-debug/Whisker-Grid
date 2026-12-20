# ADR 001: Tier Cat Density and Opening Flood-Fill Cap

- **Status:** Accepted
- **Date:** 2026-12-20
- **Context:** W1 Engine Correctness (Remediation Prompt §3)

## Problem

In initial playtesting on Tier 1 (5×5 boards with 3–4 cats and a center `0` clue opening), players reported:

> *"Why in game when I click 2 to 3 tiles then almost all blocks get gone and some remaining?"*

With only 3–4 cats on a 25-cell grid (12–16% density), a single opening tap on a `0` cell routinely flood-filled 14–19 of the 21–22 safe cells (70–90% of the board), leaving almost no deduction decisions for the player and making early levels feel broken or auto-completed.

## Decision

1. Keep **Tier 1 at 5–6 cats on 5×5** (20–24% density), **Tier 2 at 7–9 on 6×6**, **Tier 3 at 10–12 on 7×7**, **Tier 4 at 14–16 on 8×8**, and **Tier 5 at 16–19 on 9×9** (capped at `totalCells / 3` and strictly bounded so every board solves with zero guessing).
2. Keep `measureOpeningRevealSize()` rejecting candidate boards whose opening tap reveals more than **42%** of safe cells (clamped to `3..12`), so the player always has meaningful deductions left after the first reveal.
3. Render a subtle center dot inside revealed `0` tiles so cleared empty meadow cells remain visibly accounted for rather than looking "missing."
4. Enforce strict **zero-guess, unique-solution solvability** across all tiers (Tier 5 capped at `SolveTechnique.CONTRADICTION`, verified by `LogicSolver.countSolutions(..., maxSolutions = 2) == 1`).

## Consequences

- Opening taps on Tier 1 reveal a cozy 3–6 tile pocket instead of collapsing the board.
- Players immediately practice direct single-clue deductions on their first board.
- Every generated board across Tiers 1–5 remains 100% logically solvable with a provably unique cat layout.
