# 🔥 GitStreak

<p align="center">
  <img src="https://raw.githubusercontent.com/dharani25007-code/GitStreak/main/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="96" height="96" alt="GitStreak Icon" />
</p>

<p align="center">
  <b>A sleek, developer-grade Android home-screen widget with animated 3D AI companion characters for your GitHub commit streaks.</b><br>
  Real-time contribution heatmap, interactive companion choreographies (Dancing, Singing, Turbo Coding), daily commit activity tracking, and 15-minute background auto-refresh.
</p>

<p align="center">
  <a href="https://github.com/dharani25007-code/GitStreak/actions/workflows/build.yml">
    <img src="https://github.com/dharani25007-code/GitStreak/actions/workflows/build.yml/badge.svg" alt="Build Status" />
  </a>
  <a href="https://www.gnu.org/licenses/gpl-3.0">
    <img src="https://img.shields.io/badge/License-GPLv3-4ecdc4.svg" alt="License: GPL v3" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-4ecdc4" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-1.9-4ecdc4" alt="Kotlin 1.9" />
</p>

---

## ✨ Features

### 🎭 3D AI Companion Characters (100% Solid & Clean Transparency)
Every companion is a high-detail 3D developer character seated at a centered workstation with their paws/hands typing on their laptop keyboard, rendered with 100% solid opacity and clean transparent backgrounds (no white floor discs or jagged shadows):
- 🐕 **3D Shiba Inu Dev**: Orange shiba in developer hoodie and glasses typing on laptop.
- 🐼 **3D Cyber Panda**: Fluffy panda coder with glasses at a wooden coding desk.
- 🦝 **3D Cyber Raccoon Dev**: Fluffy raccoon coder in cyan circuit hoodie with dev headphones, Dev Coffee, and syntax-glowing laptop.
- 🦊 **3D Coding Fox**: Pixar-style red fox developer actively typing at workstation.
- ⚡ **3D Coding Pikachu**: Electric yellow companion in headphones coding on laptop.
- 🐉 **3D Baby Dragon Dev**: Cute green baby dragon with glasses typing at a wooden desk.
- 🦦 **3D Cyber Otter Coder**: Fluffy river otter in developer hoodie and headphones typing on laptop.
- 🤖 **3D Cyber Android Coder**: White and teal android robot with glowing cyan LED eyes at high-tech workstation.
- 🐭 **3D Tech Mouse**: Focused tech mouse developer coding with dual screens.
- 🐱 **3D Programmer Garfield**: Chubby 3D Garfield coding with a warm mug.
- 🐱 **3D Cyber Cat (Tom)**: Sleek cyber cat developer at desk.
- 🔔 **3D Doraemon & 🔬 Dexter**: Iconic animated geniuses at their tech desks.
- 🚫 **Minimalist Mode**: Full-width developer stats, flame badge, and heatmap only.

---

### 💃🕺 Interactive Movement & Character Actions (Cycles on Every Tap!)
When you tap the home-screen widget or the companion app live preview, the character cycles through 5 dynamic routines:

```
Tap 1: 💃 Dance Break  ➜  Tap 2: 🎤 Singing Rockstar  ➜  Tap 3: ⚡ Turbo Coding  ➜  Tap 4: 🚀 Super Leap  ➜  Tap 5: ☕ Coffee Recharge
```

1. **💃 Dance Break & Two-Step Groove**:
   - Lateral footwork sway (`swayX = ±18f`), rhythmic tilt (`tilt = ±9°`), dance bounce dip.
   - Dual-layer contact shadow moves across the floor in lockstep with the character's feet.
   - Pulsing 5-bar glowing stereo soundwave equalizer visualizer (`▌ █ ▄ █ ▌`).
   - Multi-colored floating musical notes (`♪`, `♫`, `♬`) and celebration speech bubbles (*"💃 DANCE BREAK! Groove on! 🎶"*, *"🎵 TWO-STEP COMMIT! Rhythm alive! 🕺"*).
2. **🎤 Singing Rockstar**:
   - Head tilt back, vocal vibrato spring leap (`bounce = -36f`), melody bounce landing, and rockstar encore bow.
   - Floating neon musical notes (`♪`, `♫`, `♬`, `♩`) with sine-wave vertical float & drop shadows.
   - Electric ocean-blue speech bubble (*"🎤 SINGING: ♪ Let it code! ♫"*, *"🎶 HIGH NOTE: git push main! ♬"*).
3. **⚡ Turbo Coding Sprint**:
   - Low focus crouch, high-speed typing jitter, rapid compile surge, terminal victory pose.
   - Floating cyber matrix tokens (`{ }`, `</>`, `0 1`, `⚡`) radiating neon green & cyber yellow.
   - Burning orange speech bubble (*"⚡ TURBO CODING 140 WPM!"*, *"🔥 COMPILING AT LIGHT SPEED!"*).
4. **🚀 Acrobatic Super Spring Leap**:
   - Duolingo-style high spring launch, apex float with cheer wave, touchdown impact squash, settled proud stance.
   - Golden celebration 4-point sparkle stars and green safe bubble (*"🚀 SUPER LEAP! Let's code!"*, *"💥 BOOM! All synced!"*).
5. **☕ Coffee & Energy Recharge**:
   - Big coffee sip, caffeine shockwave jolt (`bounce = -28f`), energy touchdown, fully charged stance.
   - Steamy coffee mug icon `☕` with rising animated vapor wisps (*"☕ SIPPIN' COFFEE... Ahh!"*, *"⚡ CAFFEINE POWER: OVER 9000!"*).

---

### 🌟 Continuous Living Ambient Movement (Idle Mode)
Even when idle on your home screen without tapping, your companion moves naturally:
- **🏆 Streak Safe Today**: Character continuously sways, bobs, and hums to music (`idleTilt = 4.5°`, `idleSway = 5.0f`) with floating musical notes `♪ ♫` and sparkles.
- **⚠️ Urgent Cutoff Window**: Fast panicked typing jitter with flying cartoon sweat drop `💧` and cutoff alarm bubble (*"⚠️ COMMIT BEFORE CUTOFF!"*).
- **💤 Streak Paused**: Slow deep-breathing rise and fall (`idleY = ±3.0f`) with floating animated `Zzz` `💤`.
- **💻 Ready to Code**: Gentle rhythmic breathing at the workstation.

---

### 📅 In-App Daily Commit Activity & Date Lookup (Clean App Experience)
Track your contribution history directly inside the companion app without cluttering the home-screen widget:
- **Quick Status Cards**: Instant commit counts for **Today**, **Yesterday**, and **Day Before Yesterday**.
- **Day / Month / Year Date Lookup**: Enter any specific Day, Month, and Year (or use the built-in calendar picker) to instantly lookup how many commits you made on that day in GitHub history.
- **Past 7 Days History**: Full chronological breakdown with relative day labels and commit counts.

---

### 📐 Expanded Responsive Widget (3 Rows / 140dp)
- **480px Canvas**: Spacious 880×480 layout with 48px corner radius and dual-layer ground contact shadow at `floorCY = 432f`.
- **Generous Headroom**: Speech bubbles have at least 16px of top padding with crisp high-contrast pill styling and perfectly readable text, preventing any collision with top specular highlights.
- **Smart Multi-Tap Gestures**:
  - **Single Tap**: Triggers lively character performance routine, tactile haptic tick, and background commit sync.
  - **Double Tap**: 🎵 Instantly plays / resumes your paused music (Spotify, YouTube Music, Apple Music, or system player) with companion singing animation!
  - **3 or More Rapid Taps**: Instantly launches the GitStreak companion app.

---

### 🎵 Universal Music Playback Companion (Spotify, YouTube Music & All Media Apps)
- **Double-Tap to Resume**: Double-tapping the widget immediately dispatches universal playback resume commands (`KEYCODE_MEDIA_PLAY` / `KEYCODE_MEDIA_PLAY_PAUSE`) to continue your playlist from where you left off.
- **Universal Player Support**: Works seamlessly with Spotify, YouTube Music, Apple Music, Amazon Music, SoundCloud, Poweramp, Musicolet, Tidal, Deezer, and all standard Android media apps.
- **Custom Player Preference**: Select your preferred player in GitStreak settings or leave it on **Auto** to automatically control whichever music app was last playing audio.
- **Instant In-App Test Button**: Verify playback with a single tap inside the app settings.

---

### 🎨 13 Premium Developer Themes
- 🟢 **GitHub Dark (Emerald)** (`#2EA043`)
- ⚡ **Cyberpunk Neon** (`#00F0FF` / `#FFE600`)
- 🧛 **Dracula Vampire** (`#BD93F9` / `#FF79C6`)
- ❄️ **Nord Arctic** (`#88C0D0`)
- ☕ **Catppuccin Mocha** (`#F5C2E7`)
- 🌅 **Solar Sunset** (`#FF5E36`)
- 🖤 **Midnight OLED** (Pure black `#000000`, battery-saver)
- 🌊 **Teal Classic, Amethyst Purple, Tangerine Orange, Bubblegum Pink**
- 🎨 **Dynamic Wallpaper (Material You)** on Android 12+
- 🛠️ **Custom Hex** for any hex color code.

---

## 📲 Installation

### Option 1: Download the Ready-to-Install APK (Recommended)
1. Go to the [GitHub Actions page](https://github.com/dharani25007-code/GitStreak/actions/workflows/build.yml).
2. Select the latest successful workflow run.
3. Scroll down to **Artifacts** and download **GitStreak-debug-apk**.
4. Extract the ZIP file and install `app-debug.apk` on your phone (allow *"Install unknown apps"* if prompted).

### Option 2: Build From Source
```bash
# Clone the repository
git clone https://github.com/dharani25007-code/GitStreak.git
cd GitStreak

# Build debug APK and run tests
./gradlew testDebugUnitTest assembleDebug
# Generated APK: app/build/outputs/apk/debug/app-debug.apk
```

---

## 🚀 Quick Setup Guide

1. **Open GitStreak**.
2. **Connect your GitHub account**:
   - Tap **🔑 Generate Token with 1-Tap** to open GitHub with recommended read-only scopes pre-selected, create token, and tap **Connect & Sync Commits** (enables private commits!).
   - *Or* simply enter your public GitHub username.
3. Choose your preferred **Theme**, **Companion Character**, and daily **Cutoff Deadline**.
4. Tap **📲 Add Widget to Home Screen**.
5. Tap **Open Battery Settings** in the app and set GitStreak to **Unrestricted** so Android auto-syncs your streak every 15 minutes.

---

## 🏗️ Architecture & Code Overview

| Component | Responsibility |
| :--- | :--- |
| [`GitHubApi`](app/src/main/java/com/dharani/gitstreak/GitHubApi.kt) | Communicates with GitHub's GraphQL API for private/public commits and parses exact tooltip counts. |
| [`Streak`](app/src/main/java/com/dharani/gitstreak/Streak.kt) | Calculates active consecutive streaks, longest records, and deadline countdowns. |
| [`Renderer`](app/src/main/java/com/dharani/gitstreak/Renderer.kt) | High-res vector graphics canvas renderer for themes, status cards, 18-week contribution grid, character animations (Dance, Sing, Turbo, Leap, Coffee), and visual FX. |
| [`Prefs`](app/src/main/java/com/dharani/gitstreak/Prefs.kt) | Stores user preferences, tokens, cached contribution history, theme, and animation action indices. |
| [`MainActivity`](app/src/main/java/com/dharani/gitstreak/MainActivity.kt) | Companion app UI with live interactive preview, character picker, date lookup, and history breakdown. |
| [`StreakWidget`](app/src/main/java/com/dharani/gitstreak/StreakWidget.kt) | Android `AppWidgetProvider` managing widget layout, resize options, multi-tap logic, and scheduled animation frames. |
| [`RefreshWorker`](app/src/main/java/com/dharani/gitstreak/RefreshWorker.kt) | Background scheduler with `WorkManager` and `AlarmManager` repeating fallback every 15 minutes. |
| [`BootReceiver`](app/src/main/java/com/dharani/gitstreak/BootReceiver.kt) | Reschedules alarms and refreshes widget state on device reboot or package updates. |

---

## 📄 License

GitStreak is free and open source software licensed under the **GNU General Public License v3.0**. See the [LICENSE](LICENSE) file for details.

© 2026 Dharani Dharan M.
