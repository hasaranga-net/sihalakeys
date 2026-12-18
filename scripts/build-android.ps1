# Builds the Rust core (.so) for Android ABIs via cargo-ndk and packages them
# into android/app/src/main/jniLibs, then optionally builds the debug APK.
#
# Prerequisites:
#   1. Android Studio / Android SDK with NDK installed
#   2. $env:ANDROID_NDK_HOME pointing to your NDK folder
#   3. rustup targets & cargo-ndk:
#        rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
#        cargo install cargo-ndk

param(
    [switch]$SkipApk
)

$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $PSScriptRoot
$JniLibs = Join-Path $Root "android\app\src\main\jniLibs"

if (-not (Get-Command cargo-ndk -ErrorAction SilentlyContinue)) {
    throw "cargo-ndk is not installed. Run: cargo install cargo-ndk"
}

if (-not $env:ANDROID_NDK_HOME -and -not $env:ANDROID_HOME) {
    throw "Set ANDROID_NDK_HOME (or ANDROID_HOME with ndk/ installed) before running this script."
}

Write-Host "==> Ensuring Rust Android targets are installed..."
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android

Write-Host "==> Compiling libsihalakeys_core.so for Android..."
Push-Location $Root
try {
    cargo ndk `
        -t arm64-v8a `
        -t armeabi-v7a `
        -t x86_64 `
        -o $JniLibs `
        build --release -p sihalakeys_core
} finally {
    Pop-Location
}

Write-Host "==> Native libraries written to: $JniLibs"

if (-not $SkipApk) {
    $GradleW = Join-Path $Root "android\gradlew.bat"
    if (Test-Path $GradleW) {
        Write-Host "==> Building Android debug APK..."
        Push-Location (Join-Path $Root "android")
        try {
            & $GradleW assembleDebug
        } finally {
            Pop-Location
        }
    } else {
        Write-Host "==> gradlew.bat not found yet. Open the 'android' folder in Android Studio to generate the Gradle wrapper and build/run the APK."
    }
}
