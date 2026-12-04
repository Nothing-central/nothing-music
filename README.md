# nothing-music

![Music logo](./logo.png)

A Kotlin (Jetpack Compose) music player for Android with a VLC-style interface, gold-on-black theme, Huawei Mobile Services (HMS) integration and libVLC playback.

## Screenshots

<p align="center">
  <img src="docs/screenshots/01-library.png" width="240" alt="Track library">
  <img src="docs/screenshots/02-now-playing.png" width="240" alt="Now playing">
  <img src="docs/screenshots/03-equalizer.png" width="240" alt="Equalizer">
</p>
<p align="center">
  <img src="docs/screenshots/04-track-menu.png" width="240" alt="Track actions">
  <img src="docs/screenshots/05-settings.png" width="240" alt="Settings">
</p>

## Features

- VLC-style audio browser: letter-spaced tab row, 40dp cover rows, group headers and a letter jump rail
- Mini player with hairline progress, full player with blurred artwork, −10/+10 seek
- Queue screen, sleep timer, 10-band equalizer, playlists, artists/albums/genres browsing
- Album art decoded off the UI thread, cached in an LRU cache and pre-warmed after each library scan
- Launcher icon and brand mark: gold `#E5B800` music note on black

## Package

- Application id / namespace: `com.nothingmusic`
- App name: `Music`

## Build

```bash
./gradlew :app:assembleDebug     # debug
./gradlew :app:assembleRelease   # minified (R8) release, signed
```

Release builds need signing material. Locally it is read from `keystore.properties` in the project root (git-ignored):

```properties
storeFile=keystore/release.jks
storePassword=<store password>
keyAlias=nothing-music
keyPassword=<key password>
```

CI (and any machine without that file) uses environment variables instead:

| Variable | Meaning |
| --- | --- |
| `RELEASE_KEYSTORE_PATH` | path to the `.jks` file |
| `RELEASE_KEYSTORE_PASSWORD` | keystore password |
| `RELEASE_KEY_ALIAS` | key alias (`nothing-music`) |
| `RELEASE_KEY_PASSWORD` | key password |

`.github/workflows/release.yml` decodes a base64 keystore from the `RELEASE_KEYSTORE_BASE64` secret, builds a signed APK, and publishes it as a GitHub Release when a `v*` tag is pushed. For example, run `git tag v1.0.0 && git push origin v1.0.0`. The APK is also uploaded as a workflow artifact.

## HMS Setup

Huawei maven repository and the AGConnect plugin are configured per the integration spec. `agconnect-services.json` is a placeholder; fill in real credentials after Huawei identity verification.

HMS initialization is guarded by `HmsUtils.isHmsAvailable(...)` and try/catch so the app builds and runs without HMS.

## libVLC

Media playback uses `VlcMusicPlayer` (libvlc-all 3.6.0). Playback URLs are passed to `VlcMusicPlayer.play(context, url)`.
