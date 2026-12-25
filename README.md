# Qalam Keyboard — Offline Arabic & English Android Keyboard

Qalam Keyboard is a production-quality, open-source Android keyboard built in Kotlin with `InputMethodService`, Room Database, Material 3, Kotlin Coroutines, and Android Keystore encryption.

Designed for speed, privacy, offline reliability, Arabic & English productivity, and terminal-friendly extra keys.

## Features

- **Complete Arabic & English Keyboard Engine**
  - Arabic, English QWERTY, Numbers, and Symbols layouts
  - Fast language switching (`ع/EN`) and full RTL/LTR support
  - Shift (off / one-shot / caps lock), Backspace repeat, smart Enter actions (`Search`, `Send`, `Next`, `Go`, `Done`)
  - Long-press alternates (Arabic diacritics, hamza/alef variants, Arabic digits, punctuation)
  - Customizable keyboard height, key text size, vibration strength, and optional click sounds
  - Light, Dark, OLED Black, and Follow System themes
- **Persistent Clipboard History (Encrypted)**
  - Real Room-backed clipboard history database encrypted with Android Keystore (`AES-256-GCM`)
  - Separate Pinned and Recent sections with direct paste from the keyboard panel
  - Search, add, edit, copy, pin/unpin, manual pinned reordering, single delete, multi-select delete, clear unpinned, clear all with confirmation
  - Supports long text, multiline text, URLs, code/commands, and image/file URIs where Android permits
  - **Exact Retention Policy:**
    1. Pinned items are **never** automatically deleted.
    2. If there are **30 or fewer** unpinned items, all are retained.
    3. If there are **more than 30** unpinned items, items **at least 48 hours old** are eligible.
    4. Eligible items are deleted oldest-first until count reaches 30 or no eligible items remain.
    5. Both thresholds (count and hours) are configurable in Privacy Settings.
- **Offline Arabic & English Word Prediction**
  - **50,045 real bundled offline words** (25,019 Arabic + 25,026 English) — zero internet or downloads required
  - Normalized Arabic prefix matching (diacritic, tatweel, alef/hamza, taa marbuta, and alef maqsura tolerant) while preserving original spelling
  - Personalized local learning (frequency, recency, pinned words, bigrams for next-word prediction)
  - Independent toggles for suggestions, next-word prediction, autocorrection, and learning
  - Undo autocorrect chip + technical string protection (never replaces Linux commands, URLs, file paths, flags, or code)
- **Persistent Extra Keys Row**
  - Default layout: `Esc | Alt | Home | ^ | ← | → | ↓ | End | Ctrl | Tab`
  - Dedicated toggle button right beside the clipboard button in the keyboard toolbar
  - Remains enabled across keyboard dismissal, app switching, app restart, and device reboot until explicitly disabled
  - Single tap activates Ctrl/Alt for one keypress; long press locks; tapping locked modifier unlocks
  - Sends real Android `KeyEvent` messages with meta state flags
  - Customizable caret (`^`) key, reorder keys, add custom keys, remove keys, restore defaults, horizontal scrolling
- **Complete Bilingual Settings UI (Arabic & English)**
  - 10 functional Material 3 screens: Home Dashboard, Keyboard Settings, Clipboard Manager, Dictionary Manager, Personal Vocabulary, Prediction Settings, Extra Keys Settings, Theme Settings, Privacy Settings, About

## Technical Architecture

- **Language:** Kotlin 2.0.21
- **JDK:** 21 (Temurin in CI)
- **Android SDK:** `minSdk 26`, `compileSdk 35`, `targetSdk 34`
- **Build System:** Gradle 8.9 (Kotlin DSL + Version Catalog)
- **Database:** Room 2.6.1 (KSP)
- **Security:** Android Keystore `AES-256-GCM`
- **Permissions:** Only `android.permission.VIBRATE` (no `INTERNET` permission!)
- **CI/CD:** GitHub Actions (`.github/workflows/android.yml`) using `android-actions/setup-android@v4`, `actions/setup-java@v4` (JDK 21), Android SDK 35, Gradle wrapper validation, unit tests, lint, debug APK build, and artifact upload.

## Downloading & Installing the APK (From Your Android Phone)

1. Open the repository's **Actions** tab on GitHub.
2. Tap the latest successful **Android CI Build** workflow run.
3. Scroll to **Artifacts** and download **`QalamKeyboard-debug-apk`**.
4. Extract the `.zip` and install `app-debug.apk`.
5. Open **Qalam Keyboard** → tap **Enable Keyboard** → enable Qalam Keyboard in Android Settings.
6. Return to the app → tap **Select Keyboard** → choose **Qalam Keyboard**.

## Build Commands

```bash
./gradlew --version
./gradlew testDebugUnitTest --no-daemon
./gradlew lintDebug --no-daemon
./gradlew assembleDebug --no-daemon
```

Debug APK output path: `app/build/outputs/apk/debug/app-debug.apk`

## Dictionary Sources & Licenses

See [DICTIONARIES.md](DICTIONARIES.md) for full details, verified word counts, source attribution, and MIT License text.

## Privacy & Android Compatibility Limitations

- **Zero network access:** The app does not request `INTERNET` permission and never uploads typed text, clipboard history, or analytics.
- **Sensitive fields:** Password fields, `EXTRA_IS_SENSITIVE` clips, and `IME_FLAG_NO_PERSONALIZED_LEARNING` fields are never saved to clipboard history or learned.
- **Android clipboard restrictions:** Starting with Android 10+, background clipboard monitoring is restricted by the OS. Qalam Keyboard only reads accessible clipboard content when permitted by Android.
- **Synthetic KeyEvent support:** Ctrl, Alt, Esc, Home, End, Tab, and arrow keys send standard Android `KeyEvent` objects. How those shortcuts behave depends on the receiving editor or terminal app (e.g., Termux).
