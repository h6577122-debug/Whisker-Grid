# Whisker Grid

A cozy cat-themed logic grid puzzle built in native Kotlin and Jetpack Compose.

## Features
- **Pure Kotlin Puzzle Engine (`core/game`)**:
  - Deterministic seeded generation across Tiers 1–5 (5×5 up to 9×9).
  - Strict zero-guess deduction solver (`NAKED_ZERO`, `ALL_HIDDEN_ARE_CATS`, `ALL_HIDDEN_ARE_SAFE`, `SUBSET`, `OVERLAP`, `CONTRADICTION`) and MRV backtracking uniqueness verifier.
  - Safe opening cell selection with bounded flood-fill size.
  - **2-Stage Progressive Hint Engine**: Stage 1 highlights the deducing clue region (`REGION_CONSTRAINT`); Stage 2 reveals the exact move (`EXACT_MOVE`).
  - **Multi-Step Undo**: Up to 25 reversible moves per board (reveals, flags, atomic chords, and accidental cat reveals in Zen mode; Campaign/Daily preserve 3-heart rules).
- **3 Playable Modes**:
  - **Campaign**: 300 deterministic levels across 10 chapters with boss boards every 30 levels and 1–3 paw ratings.
  - **Daily Puzzle**: Same UTC-seeded board for everyone (`Puzzle #N`) with a 7-day calendar streak strip, 3 daily attempts, shareable emoji summary, optional bonus yarn, and weekly streak repair.
  - **Endless Zen**: Relaxing tier-selectable boards with unlimited hearts and **never any ads**.
- **Tactile Gameplay, Audio & Feedback**:
  - Tap to reveal, flood-fill on zeros, long-press (or Flag Cat toggle) to mark cats, double-tap revealed clues to chord, and accessible non-color-only mistake coordinate callouts.
  - Pure Kotlin acoustic synthesizer (`CatSynth`) providing cozy SFX (purrs, chirps, meows, undo murmurs) and a seamless integer-cycle ambient music loop (`AudioTrack` `MODE_STATIC`) with independent Sound / Music / Haptics toggles.
  - Optional local 10:00 AM daily reminder notifications (`DailyReminderScheduler`, Android 13+ runtime `POST_NOTIFICATIONS` permission).
- **Profile & Cat Boutique**:
  - Customize display name, titles, avatar frames, cat skins, and hint refills — all earned strictly with **in-game yarn**.
- **Hardened Local Persistence**:
  - DataStore Preferences (schema v3 snapshot with bounded delta undo history, clamped counters, and zero leaked `hasCat` flags) + Room database (exported schema, `completedAtMs` index, 365-day pruning, `MIGRATION_1_2`).
- **Monetization, Consent & Entitlements**:
  - Unity Ads (`4.22.0`) banner, interstitial, and rewarded placements behind `AdController` + `FrequencyCapper`, with `UNITY_TEST_MODE = true` strictly in debug builds and `false` in release builds.
  - UMP consent flow (`ConsentManager`), GDPR/CCPA privacy toggles defaulting to `false`, Privacy Policy link (`https://whiskergridprivacy.netlify.app/`), and `AdEntitlementManager` prepared for future Play Billing integration.
- **Responsive Design, Accessibility & Localization**:
  - Cozy Light/Dark themes, Okabe-Ito color-blind-friendly clue palette, Reduce Motion toggle, adaptive `NavigationRail` on wide tablets (`>= 700.dp`), scrollable dialogs for small screens/200% font scale, and in-app language switching (`System`, `en`, `es`, `pt`, `id`, `tr`).

## Architecture
- `core/model` — Immutable domain models, actions, events, and settings/profile states.
- `core/common` — Campaign catalog, UTC date & daily puzzle numbering, and `LocaleHelper`.
- `core/game` — Pure Kotlin `GridMath`, `LogicSolver`, `SeedPack`, `LevelGenerator`, `HintEngine`, and `GameEngine`.
- `core/designsystem` — Vector cat badges, avatar frames, paw/yarn emblems, confetti, and warm background motifs.
- `data/*` — DataStore v3 preferences, Room stats DB (`MIGRATION_1_2`), level cache/prewarmer, achievements, Unity Ads + UMP consent + `FrequencyCapper` + `AdEntitlementManager`, consent-gated local analytics, acoustic synth audio/music, and local daily reminder scheduling.
- `feature/*` — Home, Chapters, Daily, Shop, Profile, Settings, and Gameplay UI screens + ViewModels.

## Build & Test
- Run all unit, Robolectric & Compose UI tests: `./gradlew :app:testDebugUnitTest --console=plain --no-configuration-cache`
- Compile debug APK: `./gradlew :app:assembleDebug --console=plain --no-configuration-cache`
- Run Android Lint: `./gradlew :app:lintDebug --console=plain --no-configuration-cache`
- Build signed Release AAB/APK (requires keystore env vars): `./gradlew :app:bundleRelease :app:assembleRelease --console=plain --no-configuration-cache`

## Known Scope / Production Notes
- Google Play Billing (`Remove Ads` SKU) is not configured in this ads-only release; `LocalAdEntitlementManager` exposes `billingAvailable = false` with an honest Settings disclosure and clean interface boundary for future Play Billing integration.
- Live ad fill and physical hardware profiling (audio output, 60fps Compose frames, TalkBack, real airplane-mode toggle) must be verified on a physical Android device or Play Internal Testing track.
