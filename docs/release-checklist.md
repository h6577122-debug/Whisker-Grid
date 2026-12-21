# Whisker Grid — Release Checklist

## 1. Monetization & Policy Lock
- [x] Ads-only release (`AdEntitlementManager` prepared cleanly for future Play Billing; no fake IAP or restore-purchases buttons).
- [x] All cosmetics and hint refills purchasable strictly with earned yarn.
- [x] Ads never shown in Zen mode.
- [x] Interstitial frequency caps (`FrequencyCapper`: first ad after level 2, cadence every 2nd win, ≥45 s gap, ≤8/session) and ad-removal bypass flag enforced.
- [x] Rewarded placements restricted to voluntary actions (`HINT_REWARDED`, `SECOND_CHANCE_REWARDED`, `DAILY_BONUS_REWARDED`).
- [x] Production Unity Ads configuration (`UNITY_GAME_ID=800545367`, `BP_Banner_Android`, `BP_Interstitial_Android`, `BP_Rewarded_Android`) with `UNITY_TEST_MODE=false` in release builds and `true` only in debug.

## 2. Privacy & Consent (GDPR / CCPA / UMP)
- [x] `consentAds` and `consentAnalytics` default to `false`.
- [x] UMP consent form wired via `ConsentManager`.
- [x] Unity Ads `gdpr.consent`, `privacy.consent`, and `user.nonbehavioral` metadata applied prior to init and on consent updates.
- [x] **Privacy Options** reachable in **Settings → Privacy & Data → Privacy Options**.
- [x] Privacy Policy URL configured (`https://whiskergridprivacy.netlify.app/`).
- [x] Local DataStore excluded from cloud backup (`backup_rules.xml` & `data_extraction_rules.xml`).
- [ ] Submit Play Console Data Safety form matching `docs/privacy/DATA_SAFETY.md` and `https://whiskergridprivacy.netlify.app/`.

## 3. Build, Signing & Verification
- [x] Java 17 `sourceCompatibility` / `targetCompatibility`.
- [x] Release `isMinifyEnabled = true`, `isShrinkResources = true`, `isCrunchPngs = true`.
- [x] ProGuard/R8 rules configured for Room, Unity Ads, and UMP.
- [x] Room `exportSchema = true` with schema output to `app/schemas/`.
- [ ] Supply upload keystore via environment variables in CI (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`).
- [ ] Run `./gradlew :app:bundleRelease` and test the shrunk release build on a real device across Android 7.0–15.
- [ ] Upload ProGuard mapping file (`app/build/outputs/mapping/release/mapping.txt`) to Play Console.

## 4. Quality & Accessibility
- [x] Zero-guess unique-solution generator contract proven by tests (incl. golden 50 seeds, 2-stage hints, multi-step undo).
- [x] Timer decoupled from board recomposition; pauses on `ON_STOP` / resumes on `ON_START`.
- [x] Adaptive vector launcher icon (`ic_launcher_foreground.xml`), monochrome daily notification icon (`ic_notification_paw.xml`).
- [x] `en`, `es`, `pt`, `id`, `tr` string resources + `localeConfig` + in-app `LocaleHelper`.
- [ ] Verify TalkBack announcements, large font scaling (200%), color-blind palette, live ads, and tablet/foldable layouts on a physical device.
