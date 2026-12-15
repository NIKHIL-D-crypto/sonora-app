# Sonora

A fully offline local music player for Android. No internet permission, no accounts, no tracking.

## Features
- Scans music on the phone (hides short clips, voice recordings and WhatsApp audio)
- Search and sort, favorites, playlists
- Background playback with notification and lock-screen controls

## Build
Everything is built by GitHub Actions (`.github/workflows/android.yml`):
unit tests, then debug and release APKs. After a merge to `main`, both APKs
appear on the Releases page as "Latest build". `sonora-release.apk` is the fast
optimized one.

## Stack
Kotlin, Jetpack Compose (Material 3), Media3 (ExoPlayer + MediaSession), Room.

## Privacy
Sonora never connects to the internet and never sends anything off the device.
