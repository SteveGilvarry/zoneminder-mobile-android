# ZoneMinder Native Mobile + TV Apps Plan

**Summary**
- Build fully native apps: Android first with Kotlin + Jetpack Compose + Media3, then iPhone/tvOS with SwiftUI + AVFoundation.
- Use HLS-first for v1 reliability; treat WebRTC as a P0 spike and later low-latency enhancement.
- Use separate sibling repos: `zm-mobile-android` and `zm-mobile-apple`, both referencing `zm-dashboard` as the behavior source.
- Android tablet v1 is an operator MVP: console/live wall, monitor watch + PTZ, events + playback + frame scrubber, basic filtering/groups, connection/settings only.
- OpenAPI spec was fetched successfully after network approval: OpenAPI `3.1.0`, API `3.0.0-alpha.1`, `140` paths, `224` schemas.

**Architecture**
- Android: Kotlin, Jetpack Compose, Material 3, Media3/ExoPlayer HLS, OkHttp, Kotlin coroutines/Flow, DataStore plus Android Keystore-backed encryption.
- Apple: SwiftUI, AVPlayer/AVKit, URLSession, Swift concurrency, Keychain, one Xcode workspace with iOS and tvOS targets plus shared Swift packages for API/domain code.
- Shared across platforms: OpenAPI contract, API resource model names, auth lifecycle, pagination conventions, 0/1 boolean normalization, date parsing, event/monitor domain rules, streaming state machine concepts, UX information architecture.
- Platform-specific: video playback implementation, WebRTC library integration, secure storage, navigation, adaptive layout, tvOS focus/remote behavior, device benchmarking, notification plumbing.
- Generated clients: Android uses OpenAPI Generator Kotlin/OkHttp; Apple uses Swift OpenAPI Generator + URLSession transport. Both are wrapped by hand-written `ZmApi` facades because the spec has generator-sensitive shapes such as `oneOf`, nullable unions, login response quirks, and media/WebSocket endpoints.

**Streaming Plan**
- Live HLS flow: call `POST /api/v3/live/{monitor_id}/start` with `{ enable_hls: true }`, wait for initial segments, then play `/api/v3/live/{monitor_id}/hls/master.m3u8` or direct media playlist depending on platform result.
- Android HLS auth: use Media3 `ResolvingDataSource` or custom `DefaultHttpDataSource.Factory` to attach `Authorization: Bearer <current access token>` to playlist, init segment, and `.m4s` segment requests.
- Apple HLS auth: P0 must verify AVPlayer auth. Preferred implementation is an `AVAssetResourceLoader` custom-scheme loader that fetches real HLS resources with Bearer headers. Query-token HLS is not assumed safe because backend playlists currently emit child playlist/segment URIs without token propagation.
- Event playback: use `/api/v3/events/{id}/video` with HTTP Range support for simple playback and `/api/v3/events/{id}/stream/playlist.m3u8` for HLS-style review when seeking behavior is better.
- WebRTC spike: implement one-monitor native signaling against `/api/v3/live/{monitor_id}/webrtc/ws`; server sends offer, client sets remote description, sends answer, exchanges ICE, sends keepalive ping, and waits for `ready`.
- WebRTC auth: send `Authorization` on native WebSocket where supported; fall back to `?token=` because backend auth/ACL accepts header or query.
- WebRTC platform posture: Android and iOS are spike candidates; tvOS WebRTC is deferred unless the library builds cleanly and H.264 decode is proven.
- H.264 quirk: backend advertises constrained baseline/high profiles (`42e01f`, `640c1f`) while passing through camera bytes; P0 validates native decoder behavior on real hardware.
- Montage capacity default: Android tablet v1 targets stable 2x2 live HLS. Gate 3x3 and 4x4 behind benchmark results.
- Capacity targets before benchmarks: Android tablet 4 live decodes default, 6 optional if stable; Apple TV 4-6 default, 9 optional if stable; iPhone 1 primary live decode, 2 max only for comparison/review.
- Fallback strategy: prioritize selected/large tiles, pause or stop offscreen players, downgrade secondary tiles to authenticated snapshots, stagger starts, cap active decoders, show stream-health badges, and never auto-enable layouts that fail dropped-frame/thermal thresholds.

**Feature Scope And UX**
| Platform | V1 Scope | Deferred |
| --- | --- | --- |
| Android tablet | Login/connection setup, console, live wall, monitor watch, PTZ, events list/detail, event video, frame scrubber, groups/basic filters, connection/settings, diagnostics | Full settings/admin, logs, reports, filters builder, users, monitor CRUD, zones editor |
| iPhone | Same operator data model, single-stream monitor watch, events/review-first workflow, compact console, connection/settings | Dense montage, admin surfaces, multi-stream wall beyond 2 streams |
| tvOS | Lean-back live wall, focusable monitor grid, selected monitor detail, event review timeline/list, minimal settings | Full admin, logs, reports, editor surfaces, complex filters, broad PTZ controls unless remote UX proves good |

- Android navigation: tablet uses permanent navigation rail with Console, Wall, Events, Settings; monitor/event details use adaptive two-pane where useful.
- iPhone navigation: SwiftUI `TabView` with Console, Events, Settings; per-tab `NavigationStack`; single-task screens with clear playback controls.
- tvOS navigation: focus-driven top-level Live Wall, Events, Monitors, Settings; large hit targets, remote-friendly overlays, no web-dashboard chrome.
- Visual direction: carry Mission Control as “native operations console,” not a clone. Use dark void surfaces, cyan live affordances, amber/crimson/emerald status semantics, restrained glow, dense telemetry where useful, and native Material/HIG spacing and controls.
- Core components: StreamTile, SnapshotTile, MonitorStatusBadge, EventRow/Card, EventPlaybackView, FrameScrubber, PTZPad, FilterChips, WallLayoutPicker, ConnectionBanner, StreamDiagnosticsPanel, Offline/Degraded state views.

**Repo, Codegen, And Cross-Cutting**
- Create `/Users/stevengilvarry/Code/zm-mobile-android` for Android and `/Users/stevengilvarry/Code/zm-mobile-apple` for iOS/tvOS.
- Keep `zm-dashboard` as reference only; do not merge native toolchains into the dashboard repo.
- Each native repo has `api/openapi/zoneminder.openapi.json`, `scripts/fetch-openapi`, generated-client module, and contract tests against `http://zoneminder.local:8080`.
- Auth behavior mirrors dashboard: parse JWT `exp`, refresh 60 seconds before expiry, dedupe concurrent refreshes, retry one 401 after refresh, clear streams on logout.
- Normalize backend quirks in the facade: paginated `{ items, total, per_page, current_page, last_page }`, integer booleans, snake_case dates, `RefreshTokenRequest` body `{ token }`, and `expire_in`/`expires_in` compatibility.
- Android cleartext HTTP is allowed only for configured LAN hosts via network security config. Apple uses ATS exceptions for the LAN IP during development.
- Self-signed HTTPS is a future mode with explicit trust/pinning configuration, not silent certificate bypass.
- Notifications are not v1. Foreground polling can surface alarms; real push requires APNs/FCM plus a backend alarm notification path.

**Phased Delivery**
| Phase | Goal | Acceptance |
| --- | --- | --- |
| P0 | Streaming/codegen spike | Generated clients compile; login/refresh/monitors/events work; Android HLS plays 1 and 4 streams; Apple HLS auth path is proven; WebRTC one-monitor spike is accepted or deferred with evidence |
| P1 | Android foundation | New Android repo, app shell, auth, secure token storage, API facade, connection settings, diagnostics, contract tests |
| P2 | Android streaming core | HLS live player, event playback, snapshot fallback, stream broker/ref-counting, orientation transforms, stream health, 2x2 wall benchmark |
| P3 | Android operator MVP | Console, wall, monitor detail, PTZ, events list/detail, frame scrubber, groups/basic filters, settings, real-tablet QA |
| P4 | Android hardening | Offline/degraded states, battery/thermal tuning, accessibility, crash logging strategy, release build, documented run/debug flow |
| P5 | iPhone app | Apple repo, shared Swift API package, auth, monitor watch, event review, compact console, iPhone real-device QA |
| P6 | tvOS app | tvOS target, focus-driven live wall, event review, minimal settings, Apple TV decode benchmark |
| P7 | Enhancements | WebRTC production path, notifications, admin parity slices, logs/reports/filters builder, monitor editing/zones if still desired |

**Test Plan**
- Contract tests: login, refresh, monitor list/detail, live start/stats/stop, events, event video/playlist, frames, PTZ capabilities/commands.
- Generated-client tests: decode representative OpenAPI schemas, nullable fields, `oneOf` auth responses, enum fallback, paginated responses, integer booleans.
- Streaming tests: token injection on every HLS request, token refresh during playback, 409 start behavior, idempotent stop, network drop/reconnect, stale segment handling, snapshot fallback.
- Device benchmarks: Android tablet 1/4/6/9 streams; iPhone 1/2 streams; Apple TV 1/4/6/9 streams; record startup latency, dropped frames, CPU/GPU, memory, thermal state, battery where applicable.
- UI tests: Compose UI tests for navigation and controls; XCTest/XCUITest for SwiftUI navigation/playback shells; accessibility labels for stream controls, PTZ, event actions.
- Manual QA: real Android tablet first, then iPhone and Apple TV hardware. Simulators are useful for UI only, not final streaming acceptance.

**Top Risks**
- AVPlayer authenticated HLS may require custom resource loading because current playlists do not propagate `?token=` to child resources.
- Backend live sessions are monitor-global, so one client stopping a stream can affect another client; mobile must stop conservatively and P0 should verify multi-client behavior.
- Native WebRTC may fail on codec/profile/library/tvOS constraints; HLS remains the shipping path until proven otherwise.
- Multi-stream walls can hit decoder and thermal limits quickly; layout caps are benchmark-gated, not assumed.
- OpenAPI codegen may misrepresent actual runtime shapes; generated code must sit behind tested facades.
- LAN-only HTTP/self-signed deployment can break on mobile platform security defaults unless configured explicitly.

**Assumptions And References**
- `MEMORY.md` was referenced by the dashboard but not found under `/Users/stevengilvarry/Code`; streaming quirks were verified from dashboard/backend source instead.
- Dashboard references inspected: [CLAUDE.md](/Users/stevengilvarry/Code/zm-dashboard/CLAUDE.md), [auth store](/Users/stevengilvarry/Code/zm-dashboard/src/stores/auth.ts), [HLS hook](/Users/stevengilvarry/Code/zm-dashboard/src/hooks/useHlsStream.ts), [WebRTC manager](/Users/stevengilvarry/Code/zm-dashboard/src/streaming/webrtcManager.ts), [monitor API](/Users/stevengilvarry/Code/zm-dashboard/src/api/monitors.ts), [stream cell](/Users/stevengilvarry/Code/zm-dashboard/src/components/common/StreamCell.tsx).
- Backend references inspected: [live routes](/Users/stevengilvarry/Code/RustroverProjects/zm_api/src/routes/live.rs), [live handlers](/Users/stevengilvarry/Code/RustroverProjects/zm_api/src/handlers/live.rs), [auth middleware](/Users/stevengilvarry/Code/RustroverProjects/zm_api/src/util/middleware.rs), [HLS playlist generation](/Users/stevengilvarry/Code/RustroverProjects/zm_api/src/streaming/hls/playlist.rs), [WebRTC H.264 profiles](/Users/stevengilvarry/Code/RustroverProjects/zm_api/src/streaming/live/webrtc.rs).
- External docs used: [Android Media3 custom headers](https://developer.android.com/media/media3/exoplayer/customization), [Android Media3 HLS](https://developer.android.com/guide/topics/media/exoplayer/hls), [Swift OpenAPI Generator](https://github.com/apple/swift-openapi-generator), [Android Keystore](https://developer.android.com/privacy-and-security/keystore), [Apple Keychain Services](https://developer.apple.com/documentation/security/keychain-services), [AVAssetResourceLoader](https://developer.apple.com/documentation/avfoundation/avassetresourceloader), [WebRTC native iOS](https://webrtc.github.io/webrtc-org/native-code/ios/).
