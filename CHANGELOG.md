# Changelog

## v1.0.0 (2026-12-29)
- Initial public release.
- Linux server (Rust + eframe GUI) capturing PulseAudio/PipeWire monitor.
- Android client (Kotlin + Jetpack Compose + Material 3) with auto-discovery.
- Raw PCM streaming, 5 quality presets (Low/Medium/High/Ultra/Insane).
- Foreground service + notification for background playback.
- Low-latency TCP framing with jitter handling.
- GitHub Actions builds for Linux and Android.