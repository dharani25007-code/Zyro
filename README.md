# ⚡ Zyro

<p align="center">
  <img src="https://raw.githubusercontent.com/dharani25007-code/GitStreak/main/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="116" height="116" alt="Zyro Orbital Logo" />
</p>

<p align="center">
  <b>A Futuristic Android Gyro-Orbital App Launcher, Persistent Notification Badge HUD, & Holographic GitHub Companion Widget</b><br>
  Zero-lag radial app launcher over your live wallpaper • Persistent unseen badge ledger • Sci-Fi Holo-Widget with 3D AI companions • 15-minute autonomous GitHub sync
</p>

<p align="center">
  <a href="https://github.com/dharani25007-code/GitStreak/actions/workflows/build.yml">
    <img src="https://github.com/dharani25007-code/GitStreak/actions/workflows/build.yml/badge.svg" alt="CI Build" />
  </a>
  <a href="https://github.com/dharani25007-code/GitStreak/releases/tag/v1.0-latest">
    <img src="https://img.shields.io/badge/Release-Zyro.apk-56D364?style=flat&logo=android" alt="Download Zyro APK" />
  </a>
  <a href="https://www.gnu.org/licenses/gpl-3.0">
    <img src="https://img.shields.io/badge/License-GPLv3-58A6FF.svg" alt="License: GPL v3" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026%E2%80%9334)-0D1117?labelColor=161B22&color=58A6FF" alt="Android API 26-34" />
  <img src="https://img.shields.io/badge/Kotlin-1.9%20%7C%20JVM%2017-0D1117?labelColor=161B22&color=D2A8FF" alt="Kotlin 1.9" />
</p>

---

## 🎯 Project Vision

**Zyro** transforms the standard Android home screen into an integrated **Sci-Fi Orbital HUD Console**. Rather than treating a commit tracker and an app launcher as separate tools, Zyro unifies both into a single **880×480 holographic desktop widget** and a **wallpaper-native Gyro-Orbital radial overlay**:

- **Left 42% of the Widget (`Companion Core`)**: Hosts a **3D holographic developer companion** stationed on a glowing cyber-pedestal with rotating AR aura rings. Tap to trigger 5 animated performance routines and immediate background commit sync.
- **Right 58% of the Widget (`Commit Telemetry Matrix`)**: Displays the **Zyro Core Emblem**, streak telemetry (`DAY STREAK // BEST`), an **18-week LED contribution matrix**, and a 1-tap launch trigger into the **Zyro Gyro-Orbital HUD** directly over your home screen wallpaper.

---

## 🏗️ System Architecture

```mermaid
flowchart LR
    W["Home Screen Widget (StreakWidget)"] -->|Tap Companion| ANIM["4-Frame Choreographed Canvas (Renderer)"]
    W -->|Tap Heatmap (0ms No-Anim PI)| QD["Gyro-Orbital Launcher (QuickDialActivity)"]
    QD --> HUD["GPU Canvas Gyroscope (OrbitalHudView)"]
    QD --> CACHE["Disk & 4-Thread Icon Cache (QuickDialHelper)"]
    NLS["Notification Listener (MediaListenerService)"] -->|Live + Banked Counts| LEDGER["UnseenBadgeLedger (qd_unseen_badges)"]
    LEDGER -->|Real-Time Badges| QD
    UI["Telemetry Console (MainActivity)"] -->|GraphQL / Public Sync| API["GitHubApi + Streak Engine"]
    WORK["WorkManager + AlarmManager (RefreshWorker)"] --> API
    API --> ANIM
```

---

## ✨ Core Capabilities

### 1. 🎡 Gyro-Orbital Radial HUD Launcher (`QuickDialActivity` + `OrbitalHudView`)
A custom sci-fi radial launcher engineered for **instantaneous open & `0ms` app switching**:
- **Wallpaper-Native Translucent Overlay**: Uses `PixelFormat.TRANSLUCENT` + `FLAG_SHOW_WALLPAPER` inside an isolated `taskAffinity=""` overlay so your real static or live home screen wallpaper renders cleanly beneath the dial.
- **Custom Dual-Rotating Gyroscope HUD (`OrbitalHudView`)**:
  - Radial cyan-emerald energy tether spokes linking **Zyro Core** to every node.
  - Dashed concentric orbital rings & 360° compass degree reticles.
  - Counter-rotating neon scanner arcs driven by a lightweight `ValueAnimator`.
- **1 to 24 Customizable Nodes**:
  - **1–10 Nodes**: Balanced single-ring orbit.
  - **11–24 Nodes**: Automatic **two staggered concentric rings** with adaptive node sizing and zero label collision.
  - Tap **Zyro Core** in the center to open the Telemetry Console, tap any outer node to launch immediately (`finish()` + `overridePendingTransition(0, 0)`), or tap outside to dismiss.

### 2. 🔔 Persistent Unseen Notification Badge Ledger (`UnseenBadgeLedger`)
Unlike standard Android launcher listeners that lose notification badges the moment you clear the shade, **Zyro** preserves your true unseen message counts across **all apps** (Snapchat, WhatsApp, Instagram, Gmail, Play Store, etc.):
- **Active + Banked Accounting (`displayed = banked + active`)**:
  - Live alerts in the shade are tracked purely from `activeNotifications` (zero double-counting across process restarts or service rebinds).
  - Swiping or pressing **Clear All (`✕`)** in the notification shade (`REASON_CANCEL` / `REASON_CANCEL_ALL`) automatically transfers cleared deltas into `SharedPreferences` (`banked_counts_v2`).
  - Background app refreshes/pruning (`REASON_APP_CANCEL_ALL`) or `0` broadcasts never erase unseen totals past `199` (`200+`, `500`, `999+` render cleanly on 1 line).
  - Unseen badges clear cleanly **only** when you tap the notification (`REASON_CLICK`), launch the app from the Orbital Dial, or **long-press** a node bubble on the dial to reset manually.
- **Deep Count Extraction**: Reads `notification.number`, `Notification.EXTRA_MESSAGES`, `EXTRA_TEXT_LINES`, OEM badge extras, and explicit summary counts (e.g., `"113 new snaps"`).

### 3. 🤖 Futuristic Widget & Holographic 3D Companions (`Renderer`)
- **Cyber-HUD Desktop Canvas**:
  - Subtle background telemetry grid, corner reticle brackets (`┌ ┐ └ ┘`), glowing divider, **Zyro Orbital-Z Emblem**, LED-socket heatmap cells with bloom highlights, and bottom telemetry strip (`● 14D STREAK // 3 COMMITS TODAY`).
- **Holographic Companions**:
  - **13 Futuristic Companions + Minimal HUD Mode**: *Cyber Pikachu, Neon Coding Fox, Holo Cyber Panda, Neon Cyber Raccoon, Cyber Shiba Dev, Matrix Tech Mouse, Holo Garfield Dev, Cyber Baby Dragon, Holo Cyber Otter, Android Unit-Z, Future Doraemon, Quantum Dexter, Cyber Cat Tom*.
  - Each unit features a rotating **AR orbital data-halo**, a pulsing **levitating cyber holo-pedestal**, laptop keystroke glow, and **Cyber-Glass HUD status pills**.
  - **5 Interactive Tap Routines**: `💃 Dance Break ➜ 🎤 Singing Rockstar ➜ ⚡ Turbo Coding ➜ 🚀 Super Leap ➜ ☕ Coffee Recharge`.

### 4. ⚡ Zero-Lag Engineering & Reliability
- **Application Pre-Warming (`GitStreakApp`)**: Warms resolved dial slots and rebinds `NotificationListenerService` on process creation.
- **Persistent Disk Slot Cache + 4-Thread Parallel Icon Loader**: First-frame dial layout draws in `< 5ms` without blocking on PackageManager icon decoding; missing cold icons populate across 4 worker threads.
- **ANR-Free Broadcast Animation**: `StreakWidget` tracks and cleanly finishes prior `PendingResult` handles on rapid repeated character taps to prevent `BroadcastReceiver` ANRs.
- **15-Minute Dual-Scheduler & Cutoff Alarms**: `WorkManager` (`ExistingPeriodicWorkPolicy.KEEP`) paired with `AlarmManager` fallback, `BootReceiver`, `ScreenReceiver`, and exact cutoff notifications (`ReminderManager`).

---

## 📲 Installation & Setup

### Download Ready-to-Install APK
👉 **[Download Zyro.apk (`v1.0-latest`)](https://github.com/dharani25007-code/GitStreak/releases/download/v1.0-latest/Zyro.apk)**

### Quick Setup on Phone
1. **Open Zyro** and tap **⚡ DEPLOY WIDGET TO HOME SCREEN** (or add via Home Screen → Widgets → **Zyro**).
2. Under **// 04. NEURAL GITHUB LINK**, enter your GitHub username (or generate a read-only token via **🔑 Generate Read-Only Token** to track private repos) and tap **CONNECT & SYNC TELEMETRY**.
3. Under **// 02. ORBITAL DIAL MATRIX**, pick `1–24` orbital nodes and tap **SET** to assign any installed app.
4. *(For live persistent app badges on Android 13–15 sideloaded APKs)*:
   - Tap **🔔 ENABLE LIVE APP BADGES (2-STEP SETUP)** → **1. Open App Info** → tap **⋮ (top-right)** → **Allow restricted settings**.
   - Return and tap **2. Notification Access** → enable **Zyro Media Controller**.
5. Set Zyro to **Unrestricted** under **// 06. SYSTEM POWER** for uninterrupted 15-minute syncing.

---

## 🧪 Building & Testing From Source

```bash
# Clone the repository
git clone https://github.com/dharani25007-code/GitStreak.git
cd GitStreak

# Run all JVM unit tests (Streak logic, deadline window, orbital ring distribution, unseen badge ledger)
./gradlew testDebugUnitTest --stacktrace

# Build debug APK
./gradlew assembleDebug --stacktrace
# Output: app/build/outputs/apk/debug/app-debug.apk
```

### Automated CI/CD Pipeline
Every push to `main` triggers [`.github/workflows/build.yml`](.github/workflows/build.yml):
1. Checks out repository on `ubuntu-latest` with Temurin JDK 17 & Gradle 8.7.
2. Executes full unit test suite (`gradle testDebugUnitTest`).
3. Assembles APK (`gradle assembleDebug`), archives build artifacts, and publishes **`Zyro.apk`** directly to release tag `v1.0-latest`.

---

## 📁 Source Module Directory

| Module | Path | Responsibility |
| :--- | :--- | :--- |
| **Application Core** | [`GitStreakApp.kt`](app/src/main/java/com/dharani/gitstreak/GitStreakApp.kt) | Pre-warms orbital dial cache and binds notification listener on process start. |
| **HUD Console UI** | [`MainActivity.kt`](app/src/main/java/com/dharani/gitstreak/MainActivity.kt) | Futuristic Telemetry Console (`01`–`06` modules), live preview, date query, dial customizer. |
| **Orbital Dial Activity** | [`QuickDialActivity.kt`](app/src/main/java/com/dharani/gitstreak/QuickDialActivity.kt) | Zero-delay translucent radial launcher over wallpaper with 1–24 nodes & live red badges. |
| **Gyroscope HUD View** | [`OrbitalHudView.kt`](app/src/main/java/com/dharani/gitstreak/OrbitalHudView.kt) | Hardware-accelerated radial spokes, dashed orbital tracks, compass ticks, & dual scanner arcs. |
| **Dial Resolver & Cache** | [`QuickDialHelper.kt`](app/src/main/java/com/dharani/gitstreak/QuickDialHelper.kt) | Single-pass package resolution, `qd_meta_cache` persistence, & 4-thread async icon loading. |
| **Unseen Badge Engine** | [`MediaListenerService.kt`](app/src/main/java/com/dharani/gitstreak/MediaListenerService.kt) | `UnseenBadgeLedger` preserving cleared-shade unread counts & badge intent listener. |
| **Holo Widget Renderer** | [`Renderer.kt`](app/src/main/java/com/dharani/gitstreak/Renderer.kt) | 880×480 HUD canvas: grid/brackets, Zyro emblem, LED heatmap, AR companion aura & holo-pedestal. |
| **Widget Provider** | [`StreakWidget.kt`](app/src/main/java/com/dharani/gitstreak/StreakWidget.kt) | Separate touch zones (companion choreography vs `0ms` orbital dial launch) & ANR-safe `goAsync`. |
| **GitHub Telemetry API** | [`GitHubApi.kt`](app/src/main/java/com/dharani/gitstreak/GitHubApi.kt) | GraphQL & public calendar contribution scraper with exact commit counts. |
| **Streak & Prefs** | [`Streak.kt`](app/src/main/java/com/dharani/gitstreak/Streak.kt) / [`Prefs.kt`](app/src/main/java/com/dharani/gitstreak/Prefs.kt) | Streak/cutoff computation & local persistence for slots, themes, and telemetry cache. |
| **Background Sync & Alerts** | [`Scheduler.kt`](app/src/main/java/com/dharani/gitstreak/Scheduler.kt) / [`ReminderManager.kt`](app/src/main/java/com/dharani/gitstreak/ReminderManager.kt) | `WorkManager` + `AlarmManager` 15-min refresh & exact daily deadline reminders. |
| **Unit Test Suite** | [`StreakTest.kt`](app/src/test/java/com/dharani/gitstreak/StreakTest.kt) | Verifies streak math, cutoff window, ring splitting, summary parsing, & unseen badge persistence. |

---

## 📄 License

**Zyro** is free and open-source software licensed under the **GNU General Public License v3.0**. See the [LICENSE](LICENSE) file for the full license text.

© 2026 Dharani Dharan M.
