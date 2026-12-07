# Lumo

A fast, 100% offline **Nokia Lumia** launcher for Android.

<p align="center">
  <img src="screenshots/start.png" width="19%" alt="Start" />
  <img src="screenshots/applist.png" width="19%" alt="App list" />
  <img src="screenshots/jumplist.png" width="19%" alt="Jump list" />
  <img src="screenshots/widgets.png" width="19%" alt="Widgets" />
  <img src="screenshots/settings.png" width="19%" alt="Settings" />
</p>

## Features
- **Lumia Start screen:** Small, Medium, and Wide live tiles with drag-to-reorder, resize, unpin, and 4- or 6-column layouts.
- **Built-in live tiles:** Analog Clock, Calendar, Screen Time, Notes (swipe tile to write), Now Playing (background wave visualizer, prev/play-pause/next, tap to open player), Alarm, and Torch.
- **App list & A–Z Jump Grid:** Alphabetical app drawer with fuzzy search and quick letter jump.
- **start+theme:** Dark & light modes, 20 Metro accent colours, optional app tile colours, Selawik font.
- **Tiny, low RAM & offline:** Uses very little RAM (~25 MB foreground, ~13 MB background), ~222 KB release APK, pure Android Views/Canvas, zero `INTERNET` permission.

## Build
```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease
```
