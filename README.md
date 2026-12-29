# AudioSync

Stream your Linux PC audio to an Android phone with near-zero setup.

## How it works
- Run the Linux app (`audiosync`). It auto-announces itself on your LAN and listens for phones.
- Open the Android app, tap your PC, choose quality, press Start.
- Audio is sent as raw PCM (no compression) over TCP with low-latency framing.

## Build
- Linux: `cd linux && cargo build --release` (needs `libpulse-dev`/`libasound2-dev`)
- Android: open `android/` in Android Studio or use GitHub Actions.

## Requirements
- Linux with PulseAudio or PipeWire (libpulse).
- Phone and PC on same network.

## Quality presets
Low / Medium / High / Ultra / Insane (sample rate, channels, bit depth).