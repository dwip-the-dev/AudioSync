# Protocol

## Discovery (UDP 45454)
JSON:
```json
{"type":"announce","name":"PC","ip":"192.168.1.10","port":45455,"version":"1.0.0"}
```

## Control (TCP 45455, newline-delimited JSON)
Client → Server:
```json
{"type":"Hello","device":"Pixel 8","app_version":"1.0.0"}
{"type":"Start","quality":"High"}
{"type":"Stop"}
{"type":"Ping"}
```
Server → Client:
```json
{"type":"Welcome","name":"PC","version":"1.0.0"}
{"type":"Format","sample_rate":48000,"channels":2,"bits":16,"float":false,"frame_ms":10}
{"type":"Pong"}
```

## Audio frames (binary, after Format)
```
[magic:u32][seq:u32][timestamp_us:u64][payload_len:u32][pcm bytes...]
```
Magic = 0x4153594E. PCM is raw, no compression.