# ⚡ Zyro

<p align="center">
  <img src="https://raw.githubusercontent.com/dharani25007-code/GitStreak/main/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="112" height="112" alt="Zyro Logo" />
</p>

<p align="center">
  <b>A fast, wallpaper-native Android radial app launcher, persistent notification badge dock, and animated 3D AI coding companion widget.</b><br>
  Instant 1–24 app concentric quick-dial over your wallpaper, persistent unread notification counts, 1-tap music control, live GitHub streak heatmap, and 15-minute auto-sync.
</p>

<p align="center">
  <a href="https://github.com/dharani25007-code/GitStreak/actions/workflows/build.yml">
    <img src="https://github.com/dharani25007-code/GitStreak/actions/workflows/build.yml/badge.svg" alt="Build Status" />
  </a>
  <a href="https://www.gnu.org/licenses/gpl-3.0">
    <img src="https://img.shields.io/badge/License-GPLv3-56D364.svg" alt="License: GPL v3" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-58A6FF" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-1.9-58A6FF" alt="Kotlin 1.9" />
</p>

---

## ✨ Key Features

### 🎡 Wallpaper-Native Radial Quick-Dial Launcher
Tap the dot chart on your Zyro home-screen widget to pop open a sleek, zero-delay circular app launcher directly over your wallpaper:
- **1 to 24 Apps Around Zyro**: Customize how many apps surround the center **Zyro** emblem (1–10 apps in a clean single orbit; 11–24 apps in two staggered concentric rings).
- **Real Wallpaper Background**: Renders transparently right over your current phone wallpaper with crisp circular app bubbles and instant `0ms` launch speed.
- **Fully Customizable Slots**: Assign any installed app on your phone—or **🎵 Smart Music Quick-Play**—to any slot inside Zyro.
- **Persistent Unseen Notification Badges**: Shows real-time unread notification counts (e.g., Snapchat, Instagram, WhatsApp, Gmail) right on the dial icons, and **keeps unseen counts visible even after clearing your notification shade** until you open the app (or long-press a bubble to clear manually).

---

### 🎭 3D AI Companion Characters & Interactive Animations
Tap your companion on the left side of the widget to watch them react immediately while your commits sync in the background:
- 🐕 **3D Shiba Inu Dev**, 🐼 **3D Cyber Panda**, 🦝 **3D Cyber Raccoon**, 🦊 **3D Coding Fox**, ⚡ **3D Coding Pikachu**, 🐉 **3D Baby Dragon**, 🦦 **3D Cyber Otter**, 🤖 **3D Cyber Android**, 🐭 **3D Tech Mouse**, 🐱 **3D Garfield & Tom**, 🔔 **3D Doraemon & 🔬 Dexter**, plus **Minimalist Mode**.
- **5 Interactive Tap Routines**:
  `💃 Dance Break ➜ 🎤 Singing Rockstar ➜ ⚡ Turbo Coding ➜ 🚀 Super Leap ➜ ☕ Coffee Recharge`
- **Living Idle States**: Subtle breathing, humming with floating notes when today's streak is safe, and cutoff alerts when your commit deadline approaches.

---

### 🎵 Smart Music Playback Companion
- Assign **Music Quick-Play** to any radial dial slot (or test right inside Zyro) to resume playback (`KEYCODE_MEDIA_PLAY`) in Spotify, YouTube Music, Apple Music, JioSaavn, Amazon Music, SoundCloud, Poweramp, Musicolet, or any active media session.

---

### 📅 In-App Daily Commit Activity & 13 Themes
- **Today / Yesterday / Day Before Cards**, **Day/Month/Year Lookup**, and **7-Day History Breakdown**.
- **13 Developer Themes**: GitHub Dark, Cyberpunk Neon, Dracula Vampire, Nord Arctic, Catppuccin Mocha, Solar Sunset, Midnight OLED, Material You Dynamic Wallpaper, and Custom Hex.

---

## 📲 Installation

### Option 1: Direct APK Download (Recommended)
👉 **[Download Zyro.apk (Latest Release)](https://github.com/dharani25007-code/GitStreak/releases/download/v1.0-latest/Zyro.apk)**

### Option 2: Build From Source
```bash
# Clone the repository
git clone https://github.com/dharani25007-code/GitStreak.git
cd GitStreak

# Run unit tests and assemble debug APK
./gradlew testDebugUnitTest assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

---

## 🚀 Quick Setup Guide

1. **Open Zyro** and connect your GitHub username (or generate a read-only token with **1-Tap** to include private repositories).
2. Customize your **Theme**, **3D Companion**, daily **Cutoff Time**, and **Radial Quick-Dial Slots (1–24 apps)**.
3. Tap **📲 Add Widget to Home Screen**:
   - **Tap the companion** (left) to animate your pet & refresh commits.
   - **Tap the dot chart** (right) to launch the circular **Zyro Quick-Dial** over your wallpaper.
4. *(Optional for live unread badges & background music)* Tap **🔔 Enable Notification Badges (2-Step Setup)** inside Zyro:
   - On Android 13+, tap **1. Open App Info → ⋮ (top-right) → Allow restricted settings**, then tap **2. Notification Access** and turn ON **Zyro Media Controller**.
5. Set Zyro to **Unrestricted** battery mode for reliable 15-minute background widget refreshes.

---

## 🏗️ Architecture Overview

| Component | Responsibility |
| :--- | :--- |
| [`QuickDialActivity`](app/src/main/java/com/dharani/gitstreak/QuickDialActivity.kt) | Zero-delay translucent wallpaper radial launcher with concentric 1–24 slot layout & live unread badges. |
| [`QuickDialHelper`](app/src/main/java/com/dharani/gitstreak/QuickDialHelper.kt) | Persistent slot metadata cache, 4-thread parallel icon loader, and instant app/music launcher. |
| [`MediaListenerService`](app/src/main/java/com/dharani/gitstreak/MediaListenerService.kt) | Persistent unseen notification ledger (`UnseenBadgeLedger`) & media session controller. |
| [`MediaHelper`](app/src/main/java/com/dharani/gitstreak/MediaHelper.kt) | Cross-player media control, listener auto-rebind, and Android 13+ restricted settings guide. |
| [`GitHubApi`](app/src/main/java/com/dharani/gitstreak/GitHubApi.kt) | Fetches GraphQL/public GitHub contribution calendars and commit totals. |
| [`Streak`](app/src/main/java/com/dharani/gitstreak/Streak.kt) | Computes active streaks, longest streak records, and deadline countdowns. |
| [`Renderer`](app/src/main/java/com/dharani/gitstreak/Renderer.kt) | Canvas renderer for themes, contribution grid, and animated 3D companions. |
| [`StreakWidget`](app/src/main/java/com/dharani/gitstreak/StreakWidget.kt) | `AppWidgetProvider` wiring character animations and zero-anim Quick-Dial launches. |
| [`MainActivity`](app/src/main/java/com/dharani/gitstreak/MainActivity.kt) | Zyro control center for live widget preview, 1–24 dial customization, and commit lookup. |

---

## 📄 License

**Zyro** is free and open-source software licensed under the **GNU General Public License v3.0**. See the [LICENSE](LICENSE) file for details.

© 2026 Dharani Dharan M.
