<p align="center">
  <img src="assets/icon.png" width="96" alt="Lumo" />
</p>

<h1 align="center">Lumo</h1>

<p align="center">A tiny, fast, 100% offline <b>Nokia Lumia</b> launcher for Android.</p>

<p align="center">
  <img src="screenshots/start.png" width="19%" alt="Start" />
  <img src="screenshots/applist.png" width="19%" alt="App list" />
  <img src="screenshots/jumplist.png" width="19%" alt="Jump list" />
  <img src="screenshots/widgets.png" width="19%" alt="Widgets" />
  <img src="screenshots/settings.png" width="19%" alt="Settings" />
</p>

## Features
- **Lumia Start screen:** small, medium and wide live tiles with drag-to-reorder, resize, unpin and 4- or 6-column layouts.
- **Built-in live tiles:** analog clock, calendar, screen time, notes (swipe the tile to write), now playing (wave visualizer, prev / play-pause / next), alarm and torch.
- **App list and A–Z jump grid:** alphabetical app list with fuzzy search and quick letter jumps.
- **start+theme:** dark and light modes, 20 Metro accent colours, optional brand-coloured app tiles and the Selawik font.
- **Tiny and offline:** about 25 MB RAM in the foreground and 13 MB in the background, a ~220 KB release APK, pure Android Views and Canvas, and no `INTERNET` permission.

## Build
```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease
```
