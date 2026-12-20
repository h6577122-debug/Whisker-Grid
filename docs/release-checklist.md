# Whisker Grid — Release Checklist

## 1. Monetization & Policy Lock
- [x] Zero IAP, zero Play Billing, zero "remove ads" product, zero restore-purchases UI.
- [x] All cosmetics and hint refills purchasable strictly with earned yarn.
- [x] Ads never shown in Zen mode.
- [x] First ad ever after level 8; interstitial cadence every 3rd win, ≥90 s gap, ≤6/session.
- [x] Rewarded caps enforced (3 hints/level, 1 revive/level, 1 daily double/day, 1 streak repair/week).
- [x] AdMob `RequestConfiguration.MAX_AD_CONTENT_RATING_G` set before initialization.
- [ ] Configure production AdMob IDs via Gradle properties or CI secrets:
  - `ADMOB_APP_ID`
  - `ADMOB_INTERSTITIAL_ID`
  - `ADMOB_REWARDED_ID`
- [ ] Host `app-ads.txt` at the root of the developer website linked in Google Play Console:
  ```text
  google.com, pub-XXXXXXXXXXXXXXXX, DIRECT, f08c47fec0942fa0
  ```

## 2. Privacy & Consent (GDPR / CCPA / UMP)
- [x] `consentAds` and `consentAnalytics` default to `false`.
- [x] UMP consent form wired via `ConsentManager`; `DELAY_APP_MEASUREMENT_INIT=true` in manifest.
- [x] Non-personalized ads (`npa=1`) enforced when consent is not granted.
- [x] **Privacy Options** reachable in **Settings → Privacy & Data → Privacy Options**.
- [x] Local DataStore excluded from cloud backup (`backup_rules.xml` & `data_extraction_rules.xml`).
- [ ] Host public HTTPS Privacy Policy URL and paste into Play Console App Content + AdMob Privacy Message.
- [ ] Submit Play Console Data Safety form matching `docs/privacy/DATA_SAFETY.md`.

## 3. Build, Signing & Verification
- [x] Java 17 `sourceCompatibility` / `targetCompatibility`.
- [x] Release `isMinifyEnabled = true`, `isShrinkResources = true`, `isCrunchPngs = true`.
- [x] ProGuard/R8 rules configured for Room, AdMob, and UMP.
- [x] Room `exportSchema = true` with schema output to `app/schemas/`.
- [ ] Supply upload keystore via environment variables in CI (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`).
- [ ] Run `./gradlew :app:bundleRelease` and test the shrunk release build on a real device across Android 7.0–15.
- [ ] Upload ProGuard mapping file (`app/build/outputs/mapping/release/mapping.txt`) to Play Console.

## 4. Quality & Accessibility
- [x] Zero-guess unique-solution generator contract proven by tests (incl. golden 50 seeds).
- [x] Timer decoupled from board recomposition; pauses on `ON_STOP` / resumes on `ON_START`.
- [x] Adaptive vector launcher icon (`ic_launcher_foreground.xml`), zero heavy JPG drawables.
- [x] `en`, `es`, `pt`, `id`, `tr` string resources + `localeConfig`.
- [ ] Verify TalkBack announcements, large font scaling (200%), color-blind palette, and tablet/foldable layouts on device.
