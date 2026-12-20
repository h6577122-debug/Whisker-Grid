# Whisker Grid — Enterprise Remediation Plan

> Locked product decisions: **ads-only monetization (interstitial + rewarded)**, **zero IAP / billing / remove-ads / restore UI**, cosmetics & hints bought with **earned yarn only**, never show ads in Zen mode, first ad after level 8, interstitial cadence every 3rd win / ≥90s gap / ≤6 per session, rewarded caps (3 hints/level, 1 revive/level, 1 daily double/day, 1 streak repair/week), consent defaults to **off**, family-safe content (`G`).

## Environment & Platform Notes

- **AI Studio Build Constraints Preserved:**
  - `signingConfigs` (`release` and `debugConfig`) and `buildTypes.*.signingConfig` assignments in `app/build.gradle.kts` are preserved because the AI Studio runner requires them to install and update APKs. We document local CI/cross-platform signing overrides via environment variables and `docs/release-checklist.md`.
  - `namespace = "com.example"` and `com/example/` directories are preserved to avoid breaking the AI Studio project layout (`applicationId` is already unique: `com.aistudio.whiskergrid.kpmtzq`).
  - `majorCapabilities` in `metadata.json` preserves `"MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API"` per platform requirement; unused Firebase/Retrofit/OkHttp/Moshi runtime dependencies are commented out in `app/build.gradle.kts`.
  - Local bundled fonts (`res/font/fredoka.ttf`, `res/font/nunito.ttf`) are retained (no downloadable fonts).
  - Robolectric tests stay pinned to `@Config(sdk = [36])` with `robolectric:4.16.1`.
- **Single-Module Architecture:** `:app` retains clean package boundaries (`core/*`, `data/*`, `feature/*`, `di`, `ui/theme`) for fast incremental builds.

## Workstream Mapping (W1–W12)

| ID | Priority | Workstream | Primary Files | Verification Tests / Checks |
|---|---|---|---|---|
| **W1** | P0 | Engine correctness (generator contract, uniqueness verifier, no solution-peeking `GUESS`, structured deductions, daily seed hash fix, Tier density ADR) | `core/model/Models.kt`, `core/common/CampaignCatalog.kt`, `core/game/LogicSolver.kt`, `core/game/LevelGenerator.kt`, `core/game/SeedPack.kt` (new), `docs/adr/001-tier-density-and-opening-cap.md` | `WhiskerGridEngineTest.kt`: uniqueness counter proof, 1,000+ seed property check across tiers (incl. golden 50 seeds), no `cats` peeking, daily seed non-negativity, determinism |
| **W2** | P0 | Build integrity (Java 17, release minify/shrink/crunch, ProGuard rules, cross-platform notes, `gradlew.bat`) | `app/build.gradle.kts`, `app/proguard-rules.pro` | `./gradlew :app:testDebugUnitTest :app:lintDebug`; R8/ProGuard config validated |
| **W3** | P0 | Real ads integration behind `AdController` (AdMob + UMP SDKs, test IDs in debug, permissions, `AdMobAdController`, `FakeAdController` for tests, `app-ads.txt` docs) | `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `data/ads/AdController.kt`, `data/ads/AdMobAdController.kt` (new), `di/AppContainer.kt`, `docs/release-checklist.md` | Compile + unit tests with `FakeAdController`; manifest permissions & test App ID check |
| **W4** | P0 | Remove IAP completely (no billing, SKUs, remove-ads, restore purchases) | `Models.kt`, `AppPreferencesRepository.kt`, `MainViewModel.kt`, `MainActivity.kt`, `ShopScreen.kt`, `SettingsScreen.kt`, `AdController.kt`, `GameViewModel.kt`, `Analytics.kt`, `strings.xml`, `README.md` | `grep -riE "billing|in.app.purchase|iap|remove.?ads|restore.?purchase|4\.99|sku" app/src/main` returns zero hits |
| **W5** | P0 | Consent & privacy defaults (consent defaults `false`, UMP `ConsentManager`, Settings Privacy Options & Privacy Summary dialog, backup exclusions, `DATA_SAFETY.md`) | `Models.kt`, `AppPreferencesRepository.kt`, `data/ads/ConsentManager.kt` (new), `SettingsScreen.kt`, `res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`, `docs/privacy/DATA_SAFETY.md` | Robolectric consent default test (`consentAds == false`, `consentAnalytics == false`); backup XML rules verified |
| **W6** | P1 | Lifecycle & performance (decouple `elapsedMs` StateFlow, `LifecycleEventEffect` ON_STOP/ON_START pause/resume, `@Immutable` cell/board models, `key()` rows/cells) | `GameViewModel.kt`, `GameplayScreen.kt`, `Models.kt` | Timer tick does not mutate `GameState`; board cell stability & lifecycle hooks verified |
| **W7** | P1 | Hint economy & single source of truth (compute before consume, `Mutex` double-tap guard, reuse `LogicSolver.findNextDeduction()`, honest fallback label) | `HintEngine.kt`, `LogicSolver.kt`, `GameViewModel.kt` | Unit tests verifying deduction parity, no consume when no hint available, no duplicate logic |
| **W8** | P1 | Persistence hardening (`schemaVersion` in snapshot, stop persisting `hasCat`, rebuild from deterministic level, flush in `onCleared()`, atomic `ensureInstallId()`, weekly cap in `repairDailyStreak()`, Room `exportSchema = true` + `completedAtMs` index + 365-day pruning) | `AppPreferencesRepository.kt`, `GameViewModel.kt`, `StatsDatabase.kt`, `app/build.gradle.kts` (KSP schema arg) | Robolectric snapshot round-trip test without `hasCat`, corrupt snapshot handling, Room schema export + migration/retention tests |
| **W9** | P1 | Frequency capper purity & injected `Clock` (`recordFail()` separated from pure `canShowRetryInterstitial()`) | `AdController.kt`, `GameViewModel.kt`, `di/AppContainer.kt` | Deterministic `Clock` unit tests covering every cap (first ad level 8, 3rd win, 90s gap, 6/session, Zen never, 3 fails retry) |
| **W10** | P1 | Localization & string hygiene (zero hardcoded user-facing strings in Kotlin, structured `HintReason` / `StatusMessage` resources, `values-es/strings.xml`, `values-pt/strings.xml`, `values-id/strings.xml`, `values-tr/strings.xml`, `localeConfig`) | `res/values/strings.xml`, `res/values-{es,pt,id,tr}/strings.xml`, `res/xml/locales_config.xml`, `HintEngine.kt`, `GameViewModel.kt`, `GameplayScreen.kt`, `MainViewModel.kt`, `ShopScreen.kt`, `SettingsScreen.kt` | Grep audit + `lintDebug` |
| **W11** | P1 | Test suite & CI (engine uniqueness, golden 50 seeds, solver parity, caps, consent defaults, snapshot restore, `CatSynth`, GitHub Actions workflow) | `app/src/test/java/com/example/*`, `.github/workflows/ci.yml` | `./gradlew :app:testDebugUnitTest :app:lintDebug` |
| **W12** | P2 | Identity, adaptive layout, dependencies, assets, FTUE & docs (`enableOnBackInvokedCallback`, tablet-friendly adaptive sizing, comment out unused deps, replace 389 KB JPG launcher drawable with crisp vector adaptive icon, 5-step FTUE, `LICENSE`, `third-party-notices.md`, `store-listing.md`, `release-checklist.md`, `remediation-report.md`) | `AndroidManifest.xml`, `app/build.gradle.kts`, `res/drawable/*`, `GameplayScreen.kt`, `LICENSE`, `docs/*` | Build, test, lint, final A1–A15 audit matrix |

## Execution Order

1. **W4 (Zero IAP)** + **W1 (Engine correctness + uniqueness + ADR)**
2. **W2 (Build integrity)** + **W3 (AdMob + UMP behind `AdController`)**
3. **W5 (Consent & privacy)** + **W9 (Frequency capper purity + Clock)**
4. **W6 (Lifecycle & performance)** + **W7 (Hint economy & SSOT)** + **W8 (Persistence hardening)**
5. **W10 (Localization)** + **W12 (Assets, deps, FTUE, manifest)**
6. **W11 (Comprehensive tests + CI)** + **Final docs (`DATA_SAFETY.md`, `release-checklist.md`, `third-party-notices.md`, `store-listing.md`, `LICENSE`, `remediation-report.md`)**
