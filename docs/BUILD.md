# Build

## Linux
Requirements: Rust toolchain, `libpulse-dev`, `libasound2-dev`, `pkg-config`.
```bash
cd linux
cargo build --release
./target/release/audiosync
```

## Android
Requirements: Android SDK (API 35), JDK 17, Gradle.
```bash
cd android
gradle assembleDebug
```
APK: `app/build/outputs/apk/debug/app-debug.apk`

## CI
GitHub Actions workflows build both on every push:
- `.github/workflows/build-linux.yml`
- `.github/workflows/build-android.yml`