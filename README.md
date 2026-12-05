# KRNL // Retro-Futuristic Linux-Inspired Android Launcher

**KRNL** is a fast, single-screen, distraction-free, Linux-inspired retro-futuristic Android home screen built natively with **Kotlin + Jetpack Compose**.

## Product Design
- **One Calm Main Screen (`HOME // TTY0`) — Zero Multi-Page Bloat:**
  - **Tiling-WM Status Strip:** `KRNL // TTY0`, live battery %, `[FOCUS]` quick trigger, `[CFG]` settings.
  - **Hero Monospace Clock & Date:** Instant tap-to-Clock / tap-to-Calendar.
  - **Live Digital Wellbeing Window:** Today's total screen time, unlock count, shield blocks, and top app-wise screen time bars (via Android `UsageStatsManager`, 100% offline). Tap to expand full app-wise breakdown, Deep Focus Pomodoro timer, `~/notes.md` scratchpad, and `htop` system telemetry.
  - **Auto-Appearing Now Playing Audio Deck:** Lights up cleanly on Home whenever Spotify, YouTube Music, or any player is running—with animated phosphor EQ bars and mechanical `|<`, `▶/||`, `>|` controls.
  - **Curated Essentials (Max 6):** Only your core daily apps on Home; everything else lives cleanly inside the slide-up **App Launcher (`BIN // APPS`)**.
- **Slide-Up Command Palette & App Launcher (`BIN // APPS`):**
  - Swipe up anywhere or tap `> ` to search apps with allocation-light fuzzy matching, A–Z thumb scrubber, hidden apps vault, and inline CLI commands:
    - `= 24 * 7` — Inline calculator
    - `> focus 25` — Start a 25-minute deep focus session
    - `> theme tokyo|dracula|catppuccin|gruvbox|nord|mono|phosphor|amber|cyber|paper`
    - `> wp none|tokyo_rain|rooftop_dusk|sakura_moon`
    - `> hidden` — Toggle hidden apps vault
    - `> crt` — Toggle CRT scanlines
    - `> sys` / `> settings` — Open Wellbeing Console or Configuration
- **10 Retro-Futuristic & Linux Palettes:**
  `TOKYO NIGHT`, `MONO // OLED`, `CATPPUCCIN MOCHA`, `DRACULA`, `GRUVBOX DARK`, `NORD FROST`, `PHOSPHOR`, `AMBER`, `CYBER // 2077`, `E-INK // PAPER`.
- **Native Anime Wallpaper Studio:**
  Ships with 3 original, copyright-safe vertical anime backdrops (`Tokyo Rain`, `Rooftop Dusk`, `Sakura Moon`), permission-free custom gallery / Wallhaven image picker, and a live HUD legibility dimmer slider.
- **100% Offline & Private:** Zero `INTERNET` permission, zero telemetry, zero ads.

## Build & Test
```bash
./gradlew testDebugUnitTest assembleDebug
```
