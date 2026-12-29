# Architecture

## Components
- **Linux server (`linux/`)**: Rust binary. Captures the default monitor source via `libpulse-simple`, runs a TCP control server, broadcasts UDP discovery packets, and streams raw PCM frames.
- **Android client (`android/`)**: Kotlin/Compose app. Listens for UDP announcements, connects over TCP, selects quality, receives PCM frames, plays via `AudioTrack` in a foreground service.

## Data flow
1. Linux broadcasts `announce` JSON on UDP 45454 every 1s.
2. Android discovers PC and user selects it.
3. Android opens TCP 45455 and sends `Start { quality }`.
4. Linux responds `Format { ... }`, then streams binary frames:
   - Header: magic(u32) + seq(u32) + timestamp_us(u64) + payload_len(u32)
   - Payload: raw PCM bytes
5. Android plays PCM with minimal buffering.

## Quality presets
Low (22050/mono/16), Medium (44100/stereo/16), High (48000/stereo/16), Ultra (96000/stereo/16), Insane (96000/stereo/32f).