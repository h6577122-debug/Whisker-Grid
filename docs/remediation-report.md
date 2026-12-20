# Whisker Grid — Remediation Report

**Status:** All workstreams **W1–W12** implemented and verified against `:app:testDebugUnitTest`, `:app:lintDebug`, and `compile_applet`.

## Verification Summary

| Check | Result |
|---|---|
| `compile_applet` | `Build succeeded - the applet is compiled` |
| `./gradlew :app:testDebugUnitTest` | `19/19` passed (`0` failed, `0` skipped, `0` errors) — `WhiskerGridEngineTest` (12, 2.11s), `RemediationRobolectricTest` (5, 3.18s), `ExampleRobolectricTest` (1), `ExampleUnitTest` (1) |
| `./gradlew :app:lintDebug` | `BUILD SUCCESSFUL` (0 errors across `en`, `es`, `pt`, `id`, `tr`) |
| Zero-IAP grep (`app/src/main`, `README.md`) | `ZERO_IAP_CLEAN` |
| Room schema export | `app/schemas/com.example.data.stats.StatsDatabase/1.json` generated (3,112 bytes) |
| Debug APK size | `24 MB` |

## Acceptance Matrix (A1–A15)

| ID | Criterion | Status | Evidence / Notes |
|---|---|---|---|
| **A1** | Project builds cleanly with documented signing | **Pass (with platform note)** | Java 17, `compile_applet` & Gradle pass. AI Studio `signingConfigs` preserved per platform requirement; external CI overrides via env vars documented in `docs/release-checklist.md`. |
| **A2** | Release minified, shrunk, crunched + ProGuard rules | **Pass** | `isMinifyEnabled = true`, `isShrinkResources = true`, `isCrunchPngs = true`, Room/AdMob/UMP rules in `app/proguard-rules.pro`. |
| **A3** | Generator never returns unsolved or non-unique board | **Pass** | `LogicSolver` never peeks at `cats`; exact MRV backtracking `countSolutions(..., maxSolutions = 2)` + Tier 5 capped at `CONTRADICTION`; `SeedPack` fallback in release / `IllegalStateException` in debug. Verified on 300 tiered boards + golden 50 campaign seeds. |
| **A4** | AdMob integrated behind `AdController` with test IDs in debug | **Pass** | `AdMobAdController` (`MAX_AD_CONTENT_RATING_G`), `play-services-ads:23.6.0`, `user-messaging-platform:3.1.0`, official Google test IDs in debug `BuildConfig`/`manifestPlaceholders`, `FakeAdController` test-only. |
| **A5** | Zero billing / IAP / remove-ads / restore anywhere | **Pass** | `grep` check returns zero hits across `app/src/main` and `README.md`. |
| **A6** | Consent defaults to **off**; reachable from Settings | **Pass** | `consentAds = false` and `consentAnalytics = false` in model & DataStore (verified by Robolectric). UMP `ConsentManager` + Settings **Privacy Options** button + Privacy Policy dialog. |
| **A7** | Non-personalized ads (`npa=1`) when consent not granted | **Pass** | Enforced in `ConsentManager.buildAdRequest(personalizedAllowed)`. |
| **A8** | All user-facing strings in `strings.xml` + localized | **Pass** | `en`, `es`, `pt`, `id`, `tr` string files with 100% key parity + `locales_config.xml`. Zero `MissingTranslation` lint errors. |
| **A9** | Board does not recompose on timer tick; timer pauses in background | **Pass** | `elapsedMs` moved out of `GameState` into separate `StateFlow<Long>` collected only inside `HudTierAndTimer`. `LifecycleEventEffect(ON_STOP/ON_START)` pauses/resumes ticker. `@Immutable` `BoardCellUiModel` + `key(...)` rows/cells. |
| **A10** | Hint computes before consuming; SSOT with solver; double-tap guard | **Pass** | `HintEngine` delegates to `LogicSolver.findNextDeduction()`; `GameViewModel.requestHint()` uses `Mutex` and calls `HintEngine.suggest()` before consuming free/rewarded hints. |
| **A11** | Snapshot v2 drops `hasCat`; `onCleared` flush; atomic prefs; Room hardened | **Pass** | `SNAPSHOT_SCHEMA_VERSION = 2` persists only `revealed`/`flagged` masks and rebuilds board deterministically. `appScope` flush in `onCleared()`. Atomic `ensureInstallId()` & weekly cap in `repairDailyStreak()`. Room `exportSchema = true`, `completedAtMs` index, 365-day pruning. |
| **A12** | Frequency capper pure with injected `Clock` | **Pass** | `recordFail()` separated from pure `canShowRetryInterstitial()`; unit-tested across first ad level 8, 3rd win, 90s gap, 6/session, Zen never, 3 fails retry. |
| **A13** | Data Safety, Release Checklist, Third-Party Notices, Store Listing, License | **Pass** | `docs/privacy/DATA_SAFETY.md`, `docs/release-checklist.md` (incl. `app-ads.txt`), `docs/third-party-notices.md`, `docs/store-listing.md`, `LICENSE`. |
| **A14** | CI workflow & expanded automated test suite | **Pass** | `.github/workflows/ci.yml` + `WhiskerGridEngineTest` (12 tests) + `RemediationRobolectricTest` (5 tests). |
| **A15** | Crisp adaptive vector icon & unused deps trimmed | **Pass** | Replaced 389 KB JPG with lightweight vector `ic_launcher_foreground.xml`; commented out unused Firebase/Retrofit/OkHttp/Moshi/Navigation deps; added `enableOnBackInvokedCallback="true"` and `resizeableActivity="true"`. |

## Platform Constraints Retained Intentionally
- **`namespace = "com.example"`** and `com/example/` source directories retained for AI Studio build runner compatibility (`applicationId` is unique: `com.aistudio.whiskergrid.kpmtzq`).
- **`signingConfigs`** in `app/build.gradle.kts` retained unchanged per AI Studio requirement.
- **`majorCapabilities`** in `metadata.json` retained unchanged per platform requirement; unused runtime Firebase dependencies are commented out in `app/build.gradle.kts`.
- **Robolectric `@Config(sdk = [36])`** and local `res/font/*.ttf` fonts retained for container compatibility.
- **Tier 1 density (5–6 cats on 5×5 + opening reveal cap ≤42%)** documented in `docs/adr/001-tier-density-and-opening-cap.md` based on playtest feedback.

## Remaining Pre-Launch Items (External Credentials / Device QA)
1. Supply production `ADMOB_APP_ID`, `ADMOB_INTERSTITIAL_ID`, and `ADMOB_REWARDED_ID` via CI/Gradle properties and host `app-ads.txt`.
2. Supply release upload keystore via `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` and verify the shrunk release bundle on physical devices.
3. Host public HTTPS Privacy Policy URL and submit the Play Console Data Safety form using `docs/privacy/DATA_SAFETY.md`.
