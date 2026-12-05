# KRNL // Hardware-Minimalist Android Launcher

**KRNL** is a calm, single-screen, industrial-minimalist Android home screen built natively with **Kotlin + Jetpack Compose**.

## Design Philosophy
- **No redundant status bar clutter:** No giant clock or battery repeating what Android already shows. Instead, a clean **Date** header paired with an **Omarchy-inspired live Network Speed (`↓ / ↑`)** readout via local `TrafficStats`.
- **Signature 2-Square Hardware Deck:**
  - **Left Square (Living Audio / Focus Deck):** When audio plays (Spotify, YouTube Music, etc.), a 60fps spinning disc & pulsing soundwave ring animates with `‹` `||` `›` controls. When idle, it transforms into a circular **Focus Timer Dial**.
  - **Right Square (Digital Wellbeing Instrument):** Real daily screen time (`UsageStatsManager`), proportional stacked bar, and top 3 app-wise durations. Tap to open the full app-wise breakdown, Focus Timer, quick notes, and system telemetry.
- **Cohesive Minimalist App Icons (4×2 Essentials):** Up to 8 core apps on Home rendered in unified monochrome/accent hardware squircles; everything else lives cleanly inside the slide-up App Launcher (`Search apps or =calc`).
- **10 Matte Colorways (Zero Wallpapers):** `Tokyo Night`, `Braun Stone`, `Obsidian OLED`, `Gruvbox Dark`, `Dracula`, `Catppuccin Mocha`, `Nord Slate`, `Sage Matte`, `Amber Night`, and `Paper Ink`.
- **Distraction Shield:** Guard any app with a calm breathing countdown before launch, plus automatic unpinned-app shielding during Deep Focus sessions.
- **100% Offline & Private:** Zero `INTERNET` permission, zero telemetry, zero ads.

## Build & Test
```bash
./gradlew testDebugUnitTest assembleDebug
```
