# VaaLeo — Beta Distribution & Google Play Preparation Package

> **Status**: Prepared from the verified `v0.1.0-beta.2` implementation (`release/production-readiness`). Do **not** publish to Google Play until owner legal/privacy review, Play App Signing upload key configuration, and closed-pilot acceptance criteria are satisfied.

---

## 1. Store Listing Copy (Implemented Features Only)

### Application Name
**VaaLeo**

### Short Description (English — 74 chars, max 80)
Private digital wardrobe and daily outfit assistant for English & Kiswahili.

### Short Description (Kiswahili — 76 chars, max 80)
Kabati la nguo la faragha na msaidizi wa mavazi wa kila siku (EN & SW).

### Full Description (English)
VaaLeo is a private, offline-first digital wardrobe and daily outfit assistant designed for everyday dressing in English and Kiswahili.

**What VaaLeo does today:**
- **Daily Outfit Studio (`Today`)**: See outfit suggestions built strictly from clothing you actually own. Swipe tops, bottoms, and shoes independently, lock pieces you want to keep, shuffle the rest, or switch to one-piece outfits such as a kanzu or dress.
- **Honest Explanations**: Every outfit explanation clearly separates what is confirmed from your wardrobe tags (colour harmony, warmth, formality, recent wear) from what is unconfirmed (such as weather when offline).
- **Private Digital Wardrobe (`Wardrobe`)**: Add clothes with photos or manual details, search and filter by category or colour, mark items in laundry, and log what you wore.
- **Before You Buy (`Check`)**: Evaluate a new garment against what you already own to see whether it pairs well with your closet or duplicates something you already have.
- **Bilingual Assistant (`Ask VaaLeo`)**: Ask in English or Kiswahili to swap shoes, change an occasion, or explain why an outfit works—powered locally on your phone with zero fabricated items.
- **Trips, Events & Morning Reminders (`Me`)**: Plan multi-day trips with packing lists, set an optional morning outfit reminder, and export or delete your local data at any time.

**Built for privacy:**
- Works completely offline out of the box—no account, email, or phone number required.
- Wardrobe photos and history stay on your device.
- No advertising SDKs or third-party trackers.

### Supported Languages
- English (`en`)
- Kiswahili (`sw`)
- Verified resource parity: 187 paired EN/SW strings (`qa/verify.py`).

---

## 2. Permission Explanations (Actual Beta / Release Manifest)

| Permission | Declared in `beta` / `release`? | Why VaaLeo requests it |
|---|---|---|
| `POST_NOTIFICATIONS` | Yes | Optional daily morning outfit reminder configured in `Me`. App works fully without it. |
| `RECEIVE_BOOT_COMPLETED` | Yes | Restores the user's scheduled morning reminder after a phone reboot or timezone change. |
| `INTERNET` | Yes | Reserved for optional, opt-in online features when connected to a configured gateway. In `v0.1.0-beta.1`, `BuildConfig.API = ""` (offline-only build; zero network calls are made). |
| `CAMERA` | **No** | Photo capture delegates to the Android system camera / photo picker; VaaLeo does not declare direct camera permission. |
| `READ_CALENDAR` | **No** | Disabled in `beta` and `release` builds (`BuildConfig.CALENDAR = false`). |

---

## 3. Google Play Data Safety Declaration Worksheet (Draft)

> **Note**: This worksheet reflects the actual code in `v0.1.0-beta.1` and is **not** formal legal advice.

| Question | `v0.1.0-beta.1` / Default Offline Build (`BuildConfig.API = ""`) | Future Online-Enabled Build (`-PapiUrl=https://...`) |
|---|---|---|
| Does the app collect or share any required user data types? | **No** | **No** (all online features are opt-in and disabled by default) |
| Data collected off-device | **None** | Optional, user-initiated only: (1) resized garment JPEG (`<= 960px`, EXIF stripped) for `/tag`, (2) typed styling query + canonical wardrobe tags (no photos/PII) for `/assistant`, (3) manually selected city name (no GPS) for `/weather`. |
| Data encrypted in transit? | N/A (offline) | Yes (HTTPS enforced; `usesCleartextTraffic="false"`). |
| Can users request data deletion? | Yes — in-app `Me → Privacy and data → Delete all data` immediately erases all local Room records, photos, and preferences. | Same local deletion + revoking online consent clears installation identity; gateway stores no wardrobe database. |
| Cloud backup enabled? | **No** (`allowBackup="false"`, `fullBackupContent="false"`). | **No**. |

---

## 4. Simple Installation & Upgrade Instructions for Colleagues (No Developer Tools Needed)

These instructions are for colleagues testing the private `v0.1.0-beta.2` beta on an Android phone (Android 10 / API 29 or newer). You do **not** need Android Studio, a computer, or developer mode.

1. **Download the APK**: Open the private GitHub pre-release link shared by the VaaLeo team on your Android phone and tap **`vaaleo-0.1.0-beta.2-offline.apk`** to download it.
2. **Open the downloaded file**: Tap the download notification (or open your **Files** app → **Downloads** → tap `vaaleo-0.1.0-beta.2-offline.apk`).
3. **Allow installation from your browser / Files app** (first time only): Android will ask *"For your security, your phone currently isn't allowed to install unknown apps from this source."* Tap **Settings** → toggle **Allow from this source** → tap **Back**.
4. **Tap Install / Update**:
   - **New testers**: Tap **Install**, then **Open**, choose **Kiswahili** or **English**, and add 4–6 garments in **Wardrobe**.
   - **Existing `v0.1.0-beta.1` testers**: Tap **Update** — `v0.1.0-beta.2` uses the exact same package (`tz.vaaleo.studio`) and internal beta signing key (`CN=VaaLeo Internal Beta`), so all existing wardrobe items, photos, plans, and preferences are preserved automatically.

### Important Beta Notes for Testers
- **Supported Android versions**: Android 10 (API 29) through Android 17 (API 37).
- **Offline-only beta**: `v0.1.0-beta.1` is intentionally built as a self-contained offline beta (`BuildConfig.API = ""`). Weather lookups, online AI photo tagging, and cloud assistant requests are disabled in this build; all core wardrobe, outfit studio, shopping check, and local bilingual assistant features work completely offline.
- **Separate package & signing key**: This beta uses package ID `tz.vaaleo.studio` signed with a dedicated internal beta key (`vaaleo-internal-beta`). It can be installed side-by-side without overwriting a future Google Play production install (`tz.vaaleo`), and will **not** automatically upgrade into the future Google Play production app (you can export your local wardrobe JSON from `Me → Privacy and data` before switching later).
- **Privacy reminder**: Photograph garments only (avoid faces, IDs, or sensitive background items). All photos stay on your phone.
- **How to share feedback**: Use the anonymous questionnaire in [PILOT_GUIDE.md](PILOT_GUIDE.md) or send bug notes (phone model, Android version, steps to reproduce, and screenshots without personal data) directly to the VaaLeo owner.
- **How to uninstall**: Long-press the **VaaLeo** icon → **App info** → **Uninstall**. All local app data and photos are removed automatically.

---

## 5. Known Limitations (`v0.1.0-beta.2`)

1. **Offline-only beta build**: Online weather, AI photo tagging, and remote assistant gateway calls remain disabled in `v0.1.0-beta.2` (`BuildConfig.API = ""`) until the owner authorizes paid AI provider credentials, Open-Meteo commercial terms, live HTTPS hosting, and legal privacy sign-off.
2. **Calendar import disabled**: `READ_CALENDAR` is excluded from beta and release builds until physical-device validation and policy sign-off are complete.
3. **Hardware verification scope**: Automated and manual physical-device verification completed on Pixel 7 (Android 17 / API 37). Physical Android 10 (API 29) hardware, human-ear TalkBack audio walkthrough, physical camera capture/cancel supervision, and real-participant closed pilot feedback remain pending owner/tester sessions.
4. **Beta signing key**: Signed with a separate internal beta keystore (`vaaleo-internal-beta`), not the permanent Google Play upload key.

---

## 6. Play App Signing & Production Signing Checklist (`tz.vaaleo`)

- **Permanent application ID**: `tz.vaaleo` (`android/app/build.gradle`, `versionCode 3`, `versionName 0.1.0`).
- **Play App Signing enrollment**: Enroll `tz.vaaleo` in Google Play App Signing so Google manages the final app signing key and the owner retains a separate **upload key** (RSA 2048/3072 or EC, stored offline outside Git with `chmod 600`).
- **Signing command** (uses [qa/sign_release.sh](../qa/sign_release.sh), never commits keys or passwords):
  ```bash
  export VAALEO_RELEASE_KEYSTORE=/secure/path/vaaleo-play-upload.jks
  export VAALEO_RELEASE_KEY_ALIAS=vaaleo-upload
  export VAALEO_RELEASE_STORE_PASS_FILE=/secure/path/store.pass
  ./qa/sign_release.sh android/app/build/outputs/bundle/release/app-release.aab /secure/out/vaaleo-0.1.0-play-signed.aab
  ```
- **Pre-submission legal & policy gates (owner required)**: Tanzania PDPA 2022 review, published privacy policy URL, Play Data Safety form submission, and closed-testing track review.
