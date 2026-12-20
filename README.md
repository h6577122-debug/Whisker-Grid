# Whisker Grid

A cozy cat-themed logic grid puzzle built in native Kotlin and Jetpack Compose.

## Features
- **Pure Kotlin Puzzle Engine (`core/game`)**: Deterministic seeded level generation across Tiers 1–5 (5×5 up to 9×9), strict zero-guess deduction solver (`NAKED_ZERO`, `ALL_HIDDEN_ARE_CATS`, `ALL_HIDDEN_ARE_SAFE`, `SUBSET`, `OVERLAP`, `CONTRADICTION`), exact MRV backtracking uniqueness counter, safe opening cell selection with flood-fill cap, and structured hints sharing a single source of truth with the solver.
- **3 Playable Modes**:
  - **Campaign**: 300 deterministic levels across 10 chapters with boss boards every 30 levels and 1–3 paw ratings.
  - **Daily Puzzle**: Same UTC-seeded board for everyone with a 7-day calendar streak strip, 3 daily attempts, bonus yarn, and weekly streak repair.
  - **Endless Zen**: Relaxing tier-selectable boards with no mistake limit and **never any ads**.
- **Tactile Gameplay UX**: Tap to reveal, flood-fill on zeros, long-press (or Flag Cat mode toggle) to mark cats, double-tap revealed numbers to chord, gentle haptics, synthesized cat purr & meow sound effects, confetti celebration, 5-step FTUE strip, and full TalkBack cell announcements.
- **Profile & Cat Boutique**: Customize display name, titles, avatar frames, and die-cut vinyl cat avatar stickers — all earned strictly with **in-game yarn** (zero real-money purchases / zero IAP).
- **Local Persistence**: DataStore Preferences (schema v2 snapshot without `hasCat`) stores settings, player profile, daily progress, and in-progress board masks for seamless resume. Room database (schema exported, indexed on `completedAtMs`, 365-day pruning) tracks completed level statistics and history.
- **Ads-Only Monetization & Privacy**: Google AdMob interstitial and rewarded ads behind `AdController` with official test IDs in debug, max content rating `G`, UMP GDPR/CCPA consent defaulting to **off**, non-personalized ads unless opted in, and strict frequency caps (first ad after level 8, every 3rd win, ≥90s gap, ≤6/session).
- **Accessibility & Localization**: Cozy Light/Dark themes, color-blind-friendly high-contrast clue palette, Reduce Motion toggle, and localized resources (`en`, `es`, `pt`, `id`, `tr`).

## Architecture
- `core/model` — Pure domain models and state/action/event types.
- `core/common` — Campaign catalog, UTC date keys, and formatting helpers.
- `core/game` — Zero-Android-dependency `GridMath`, `LogicSolver`, `SeedPack`, `LevelGenerator`, `HintEngine`, and `GameEngine`.
- `core/designsystem` — Original Compose `Canvas` geometric cat skins, vinyl avatar stickers, paw/yarn emblems, confetti, and warm background motifs.
- `data/*` — DataStore preferences, Room stats DB, level cache/prewarmer, achievements, AdMob/UMP consent + `FrequencyCapper`, consent-aware local analytics, and synthesized feedback manager.
- `feature/*` — Home, Chapters, Daily, Shop, Profile, Settings, and Gameplay screens.

## Build & Test
- Compile debug APK: `./gradlew :app:assembleDebug`
- Run unit & Robolectric tests: `./gradlew :app:testDebugUnitTest`
- Run Android Lint: `./gradlew :app:lintDebug`

## Release Configuration
Pass real AdMob IDs via Gradle properties or environment variables for release builds:
`ADMOB_APP_ID`, `ADMOB_INTERSTITIAL_ID`, `ADMOB_REWARDED_ID`. See `docs/release-checklist.md`.
