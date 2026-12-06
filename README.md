# Lumo

A lightweight, 100% offline **Nokia Lumia–like launcher** for Android, built with pure Android Views and Canvas (zero Compose, zero AndroidX runtime dependencies, ~222 KB signed release APK).

<p align="center">
  <img src="screenshots/start.png" width="23%" alt="Start screen" />
  <img src="screenshots/applist.png" width="23%" alt="App list" />
  <img src="screenshots/jumplist.png" width="23%" alt="A–Z jump list" />
  <img src="screenshots/settings.png" width="23%" alt="start+theme settings" />
</p>

## Highlights
- **Authentic Start grid:** Small, Medium, and Wide tiles with drag-to-reorder, resize, unpin, and 4- or 6-column layouts.
- **Live tiles & widgets:** Analog Clock, Calendar, Screen Time, Notes (swipe tile to write), Now Playing (live background audio waves, prev/play-pause/next controls, tap to open active player), Alarm, and Torch.
- **App list & A–Z Jump Grid:** Fast virtualized alphabetical list with fuzzy search and full-screen letter jump overlay.
- **start+theme:** Dark & light modes, 20 Metro accent colours, optional per-app tile colours, Selawik typography.
- **Fast & minimal:** Zero `INTERNET` permission, ~222 KB release APK, ~25 MB foreground PSS, ~13 MB background PSS, ~110 ms cold start.

## Build & Test
```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease
```
