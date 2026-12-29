# Troubleshooting

## Linux
- Ensure PulseAudio or PipeWire is running (`pactl info`).
- If no audio on phone, verify the app is capturing the monitor source (default).
- Install runtime deps: `libpulse0`, `libasound2`.

## Android
- Grant notification permission (Android 13+) for background playback.
- Keep phone and PC on the same network.
- If discovery fails, enter PC IP manually (future) or check firewall (UDP 45454 / TCP 45455).

## Latency
- Use "Insane" only on fast LANs; higher sample rates increase bandwidth.
- Close other heavy network apps.