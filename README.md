# zm-mobile-android

Native Android tablet app for ZoneMinder, built against the same `zm_api` REST API used by `zm-dashboard`.

## Current implementation

- Kotlin + Jetpack Compose + Material 3 application shell.
- HLS-first streaming via Media3/ExoPlayer with Bearer-token headers on playlist and segment requests.
- Manual `ZmApi` facade that normalizes the backend quirks found in `zm-dashboard`.
- Secure-token storage scaffold using AndroidX Security / Keystore-backed encrypted preferences.
- Operator MVP screens: connection/login, console, live wall, events, settings/diagnostics.
- OpenAPI spec snapshot in `api/openapi/zoneminder.openapi.json`.

## Run

1. Open this folder in Android Studio.
2. Confirm `local.properties` points at the Android SDK if Android Studio does not create it automatically.
3. Run the `app` configuration on the Android tablet.

CLI build, once dependencies are resolved:

```bash
gradle :app:assembleDebug
```

## Backend

Default API base URL is `http://zoneminder.local:8080`. The debug network security config permits cleartext HTTP for that LAN host only.

## Codegen

Generated clients are intentionally not trusted directly. Run `scripts/generate-client.sh` after installing `openapi-generator-cli`; generated code should stay behind `com.zoneminder.mobile.data.ZmApi`.
