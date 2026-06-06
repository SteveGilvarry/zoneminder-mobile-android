# P0 Streaming Spike

## Android HLS acceptance

- Start a live session with `POST /api/v3/live/{monitor_id}/start` and `{ "enable_hls": true }`.
- Play `http://zoneminder.local:8080/api/v3/live/{monitor_id}/hls/master.m3u8`.
- Confirm Media3 sends `Authorization: Bearer <access token>` on master playlist, media playlist, init segment, and `.m4s` segments.
- Benchmark 1, 4, 6, and 9 simultaneous tiles on the Android tablet.

## Fallback rules

- 2x2 is the default wall cap until device metrics pass.
- Offscreen or lower-priority tiles should stop playback and render snapshots.
- Stagger player starts to avoid a burst against `zm_api`.
- Never stop a live backend session globally unless the mobile app started it and no local consumers remain.

## WebRTC spike

- Connect to `/api/v3/live/{monitor_id}/webrtc/ws`.
- Prefer WebSocket Bearer headers; fall back to `?token=`.
- Validate server-offer/client-answer signaling, ICE, ping/pong, and `ready`.
- Treat H.264 profile handling (`42e01f`, `640c1f`) as a real-device decoder test.
