# Google Play Data Safety Declaration — Whisker Grid

**App Name:** Whisker Grid  
**Monetization:** Ads-only (Google AdMob interstitial & rewarded). **Zero IAP / zero real-money purchases.**  
**Accounts:** None. All puzzle progress, stats, and preferences stay local on-device.

## Data Collected / Shared Summary

| Data Category | Data Type | Collected? | Shared? | Purpose | Optional? | Encrypted in Transit? | Notes |
|---|---|---|---|---|---|---|---|
| **App Info & Performance** | Diagnostics / Crash logs | No (SDK default only if Play Services reports) | No | N/A | N/A | Yes | No custom crash SDK bundled |
| **Device or Other IDs** | Advertising ID (AAID) | Yes (via Google Mobile Ads SDK when ads enabled) | Yes (Google AdMob) | Advertising / frequency capping | Yes (UMP GDPR/CCPA consent defaults to **off**; `npa=1` sent when declined) | Yes | Never collected before UMP flow; family-safe max rating `G` |
| **Local On-Device Only** | Game progress, stats, install ID, sound/theme preferences | Local only (not transmitted off device) | No | App functionality | N/A | N/A | Excluded from cloud backup & device transfer via `backup_rules.xml` and `data_extraction_rules.xml` |

## Not Collected
- Name, email, phone number, address, or account credentials
- Payment info / purchase history (no IAP or billing SDK exists in the app)
- Precise or approximate location
- Photos, videos, microphone audio, contacts, SMS, or installed app lists

## User Controls
- **Privacy Options (UMP):** Accessible from **Settings → Privacy & Data → Privacy Options** at any time to review, update, or withdraw ad consent.
- **Personalized Ads Toggle:** Defaults to **off** (`consentAds = false`).
- **Local Analytics Toggle:** Defaults to **off** (`consentAnalytics = false`).
- **Reset Local ID:** Rotates the random on-device UUID immediately.
