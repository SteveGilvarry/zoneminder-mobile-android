<div align="center">

# 📹 ZoneMinder Mobile · Android

### Native Android tablet client for [ZoneMinder](https://zoneminder.com) — Kotlin, Jetpack Compose, and HLS-first streaming.

<p>
  <img alt="Android" src="https://img.shields.io/badge/Android-3DDC84?style=for-the-badge&logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white">
  <img alt="Material 3" src="https://img.shields.io/badge/Material%203-6750A4?style=for-the-badge&logo=materialdesign&logoColor=white">
  <img alt="Media3" src="https://img.shields.io/badge/Media3%20ExoPlayer-FF6F00?style=for-the-badge&logo=googleplay&logoColor=white">
</p>
<p>
  <a href="#license"><img alt="License: AGPL-3.0 or Commercial" src="https://img.shields.io/badge/License-AGPL--3.0%20%7C%20Commercial-blue?style=flat-square"></a>
  <img alt="Last commit" src="https://img.shields.io/github/last-commit/SteveGilvarry/zoneminder-mobile-android?style=flat-square&logo=git&logoColor=white&color=3DDC84">
  <img alt="Top language" src="https://img.shields.io/github/languages/top/SteveGilvarry/zoneminder-mobile-android?style=flat-square&color=7F52FF">
  <img alt="Code size" src="https://img.shields.io/github/languages/code-size/SteveGilvarry/zoneminder-mobile-android?style=flat-square">
  <img alt="Stars" src="https://img.shields.io/github/stars/SteveGilvarry/zoneminder-mobile-android?style=flat-square&logo=github&color=yellow">
  <img alt="Issues" src="https://img.shields.io/github/issues/SteveGilvarry/zoneminder-mobile-android?style=flat-square">
</p>

</div>

---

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

## License

**Dual-licensed**, matching [`zm_api`](https://github.com/SteveGilvarry/zm-api):

- 🆓 **Open source — [AGPL-3.0](LICENSE).** Free to use, modify, and self-host. If you run a modified version as a network service, the AGPL requires you to publish your changes.
- 💼 **Commercial.** For embedding this client in a closed-source product, or shipping a modified version without the AGPL's source-sharing obligation, a commercial license is available. Contact the maintainer to enquire.
