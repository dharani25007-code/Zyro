# 🔥 GitStreak

<p align="center">
  <img src="https://raw.githubusercontent.com/dharani25007-code/GitStreak/main/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="96" height="96" alt="GitStreak Icon" />
</p>

<p align="center">
  <b>A sleek, developer-grade Android home-screen widget for your GitHub commit streaks.</b><br>
  Real-time contribution heatmap, streak counter, daily goal tracking, and 15-minute background auto-refresh.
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

- **🔥 Live Streak & Best Record**: Real-time flame badge, current streak count, all-time record, and an 18-week contribution graph on your home screen.
- **⚡ Official GitHub Auth & GraphQL**:
  - 1-tap Personal Access Token generation (`repo`, `read:user`).
  - Tracks both **public & private contributions**.
  - High API rate limits (5,000 req/hr) via official GraphQL.
  - Public username mode available (no login required).
- **📊 Daily Status Card**:
  - Live status indicator (Active vs. Pending goal).
  - Exact contribution count for today.
  - Deadline countdown so you never break a streak by forgetting to commit.
- **🎭 3D & 4D Character Companions (Active & Interactive!)**:
  - 🦊 **3D Coding Fox (Active)**: Fluffy 3D Pixar-style fox actively coding on a laptop.
  - ⚡ **3D Coding Pikachu (Active)**: High-detail 3D Pikachu wearing headphones typing code.
  - 🐱 **3D Programmer Garfield (Active)**: Chubby 3D Garfield with laptop and steaming coffee mug.
  - 🦊 **3D Raincoat Fox**: Charming 3D fox in yellow raincoat.
  - ⚡ **Classic Pikachu**: Uncut, full-detail classic Pokémon companion.
  - 🐱 **Classic Garfield**: Traditional arms-crossed Garfield.
  - 🐱🐭 **Tom & Jerry**: Complete classic animated duo.
  - 🔔 **Doraemon & Friends**: The iconic future robotic cat and crew.
  - 🐭 **Mickey & Minnie**: Full Disney duo with unclipped ears.
  - 🧸 **Mr. Bean & Teddy**: Complete cartoon Mr. Bean with his teddy bear.
  - 👑 **Disney Princesses**: Full royal lineup.
  - 🔬 **Dexter Lab**: Boy genius in lab coat.
  - 🚫 **Minimalist Mode**: Full-width developer stats & heatmap only.
- **✨ Dynamic Activity & Tap Physics**:
  - **Realistic 3D Ground Shadow**: Soft radial contact shadow grounds characters naturally onto the card deck.
  - **Ambient Lighting Glow**: Gentle aura matching your chosen theme color.
  - **Tap Bounce Movement**: Tapping the home-screen widget triggers a lively spring bounce animation.
  - **Celebration Sparkles**: When today's commit goal is achieved, golden victory stars glow around your companion!
- **🎨 13 Premium Developer Themes**:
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
- **📐 Fully Responsive Widget**:
  - Scales cleanly to any home-screen grid size without clipping.
  - **1-Tap**: Instantly refreshes stats in the background and shows your streak toast.
  - **Double-Tap**: Opens the app.
- **⏰ Custom Deadline Reminders**: Choose your daily cutoff (e.g. 10:00 PM). Gentle notifications arrive before your deadline if you haven't committed today.
- **🔒 Private & Direct**: Direct HTTPS connection between your device and GitHub's servers. No third-party servers, no analytics, no ads.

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
3. Choose your preferred **Theme** and daily **Deadline**.
4. Tap **📲 Add Widget to Home Screen**.
5. Tap **Open Battery Settings** in the app and set GitStreak to **Unrestricted** so Android auto-syncs your streak every 15 minutes.

---

## 🏗️ Architecture & Code Overview

| Component | Responsibility |
| :--- | :--- |
| [`GitHubApi`](app/src/main/java/com/dharani/gitstreak/GitHubApi.kt) | Communicates with GitHub's GraphQL API for private/public commits and parses exact tooltip counts. |
| [`Streak`](app/src/main/java/com/dharani/gitstreak/Streak.kt) | Calculates active consecutive streaks, longest records, and deadline countdowns. |
| [`Renderer`](app/src/main/java/com/dharani/gitstreak/Renderer.kt) | High-res vector graphics canvas renderer for themes, status cards, and 18-week contribution grid. |
| [`RefreshWorker`](app/src/main/java/com/dharani/gitstreak/RefreshWorker.kt) | Background scheduler with `WorkManager` and `AlarmManager` repeating fallback every 15 minutes. |
| [`StreakWidget`](app/src/main/java/com/dharani/gitstreak/StreakWidget.kt) | Android `AppWidgetProvider` managing widget layout, resize options, and tap actions. |
| [`BootReceiver`](app/src/main/java/com/dharani/gitstreak/BootReceiver.kt) | Reschedules alarms and refreshes widget state on device reboot or package updates. |

---

## 📄 License

GitStreak is free and open source software licensed under the **GNU General Public License v3.0**. See the [LICENSE](LICENSE) file for details.

© 2026 Dharani Dharan M.
