# SihalaKeys (සිංහල Rust Android Keyboard)

A **Helakuru-inspired** Android keyboard (IME) whose entire composition, transliteration, layout, emoji, and word-prediction engine is written in **Rust** (`rust_core`) and connected to a lightweight **Kotlin `InputMethodService`** (`android`) over JNI.

## Features

- **Singlish (Phonetic Sinhala)** — Helakuru-style real-time transliteration (`kohomada` → `කොහොමද`, `ayubowan` → `ආයුබෝවන්`, `sinhala` → `සිංහල`, `sri` → `ශ්‍රී`, `krama` → `ක්‍රම`, `vyaakaraNa` → `ව්‍යාකරණ`, `ganga` → `ගඟ`) with inline composing preview and spoken-Sinhala variants in the candidate strip.
- **Wijesekera (විජේසේකර)** — Standard Sri Lankan Sinhala layout with **stateful Kombuwa (`ෙ`) reordering** (type `ෙ` then `ක` → `කෙ`, plus `ෙ + ා → ො`, `ෙ + ් → ේ`, `ො + ් → ෝ`, `ෙ + ෙ → ෛ`, and Shift layer).
- **English (QWERTY)** — One-tap switch (`සිං` / `විජේ` / `EN`) with offline word suggestions.
- **Numbers & Symbols** — Two symbol layers (`?123` and `=\<`).
- **Emoji Picker** — Categorized emoji drawer served from Rust (Smileys, Gestures, Hearts, Sri Lanka, Objects).
- **FlorisBoard-Style UI** — Flat Material 3 keycap geometry, subtle hairline borders & `1dp` elevation, Smartbar with inline divider-separated suggestions & one-tap **clipboard paste**, **spacebar swipe cursor movement**, elevated surface key-preview popups, Shift/Caps indicator bar, active-tab-underlined emoji drawer, and **5 themes** (`Floris Dark`, `Floris Light`, `Floris AMOLED`, `Material Blue`, `Emerald Lanka`).
- **Setup & Settings Activity** — Guided enable/select buttons, default mode, theme picker, toggles, and a live test input box.

## Project Structure

```
.
├── Cargo.toml                  # Rust workspace root
├── rust_core/                  # Core Rust keyboard engine (rlib + Android cdylib)
│   └── src/
│       ├── lib.rs              # KeyboardEngine state machine & EngineOutput
│       ├── phonetic.rs         # Singlish -> Sinhala phonetic transliterator
│       ├── wijesekera.rs       # Wijesekera layout + Kombuwa reordering
│       ├── dictionary.rs       # Offline Singlish/Sinhala/English dictionary
│       ├── layouts.rs          # Declarative JSON layouts for all modes/layers
│       ├── emoji.rs            # Categorized emoji dataset
│       ├── json.rs             # Zero-dependency JSON serializer
│       └── jni_bridge.rs       # Android JNI bindings (compiled on android targets)
├── android/                    # Kotlin InputMethodService & custom Canvas UI
│   └── app/src/main/java/com/sihalakeys/ime/
│       ├── RustEngine.kt       # JNI wrapper
│       ├── SihalaImeService.kt # InputMethodService + suggestions + emoji panel
│       ├── KeyboardView.kt     # Custom Canvas keyboard renderer
│       ├── ThemePalette.kt     # 4 color themes
│       └── SettingsActivity.kt # Onboarding, preferences & live test box
└── scripts/
    └── build-android.ps1       # Builds .so files via cargo-ndk & optional APK
```

## Run Rust Unit Tests (Host)

```powershell
cargo test
```

## Build for Android (Option 1 — Cloud Build via GitHub Actions, No Android Studio Needed)

1. Push this repository to GitHub (branch `main` or `master`).
2. Go to the **Actions** tab → open the **Build Android APK** workflow run (it starts automatically on push, or click **Run workflow**).
3. When it finishes, download the **`SihalaKeys-debug-apk`** artifact and extract `app-debug.apk` on your Android phone.
4. Install `app-debug.apk` (allow **Install unknown apps** if prompted), open **SihalaKeys**, tap **Enable SihalaKeys**, then **Switch Active Keyboard to SihalaKeys**.

## Build for Android (Option 2 — Local with Android Studio)

1. Install **Android Studio** (with **Android SDK** + **NDK** + **Build-Tools**).
2. Add the Rust Android targets and `cargo-ndk`:
   ```powershell
   rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
   cargo install cargo-ndk
   ```
3. Set `ANDROID_NDK_HOME` to your NDK path and build the native libraries:
   ```powershell
   .\scripts\build-android.ps1 -SkipApk
   ```
4. Open the `android/` directory in Android Studio, sync Gradle, and run on your device or emulator (using JDK 17 — Android Studio's bundled JBR works out of the box).
5. Launch **SihalaKeys** on your phone, tap **Enable SihalaKeys**, then **Switch Active Keyboard to SihalaKeys**, and try typing `ayubowan`, `kohomada`, `sinhala`, or `sri lanka` in the test box!
