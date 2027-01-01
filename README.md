<p align="center">
  <img src="docs/zyro_banner.png" width="100%" alt="Zyro — Gyro-Orbital Launcher, Live Badges & Holo Widget" />
</p>

<p align="center">
  <img src="docs/zyro_logo.png" width="92" height="92" alt="Zyro Orbital Logo" />
</p>

<p align="center">
  <b>A Futuristic Android Gyro-Orbital App Launcher, Live Notification-Tab Badge HUD, & Holographic GitHub Companion Widget</b><br>
  Zero-lag radial app launcher over your live wallpaper • 1:1 live notification-tab sync • Sci-Fi Holo-Widget with 11 standing 3D companions • 15-minute autonomous GitHub sync
</p>

<p align="center">
  <a href="https://github.com/dharani25007-code/Zyro/actions/workflows/build.yml"><img src="https://github.com/dharani25007-code/Zyro/actions/workflows/build.yml/badge.svg" alt="CI Build" /></a>
  <a href="https://github.com/dharani25007-code/Zyro/releases/tag/latest"><img src="https://img.shields.io/badge/Release-Zyro_v2.0-56D364?style=flat&logo=android" alt="Download Zyro v2.0 APK" /></a>
  <a href="https://www.gnu.org/licenses/gpl-3.0"><img src="https://img.shields.io/badge/License-GPLv3-58A6FF.svg" alt="License: GPL v3" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20API%2026--34-0D1117?labelColor=161B22&color=58A6FF" alt="Android API 26-34" />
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
    W["Home Screen Widget - StreakWidget"] -->|"Tap Companion"| ANIM["4-Frame Canvas Animator - Renderer"]
    W -->|"Tap Heatmap 0ms Launch"| QD["Gyro-Orbital Launcher - QuickDialActivity"]
    QD -->|"Draws HUD Overlay"| HUD["GPU Gyroscope Canvas - OrbitalHudView"]
    QD -->|"Loads Cached Icons"| CACHE["Disk Cache and 4-Thread Loader - QuickDialHelper"]
    NLS["Notification Listener - MediaListenerService"] -->|"Live Notification Tab Sync"| LEDGER["Live Badge Mirror - UnseenBadgeLedger"]
    LEDGER -->|"Real-Time Node Badges"| QD
    UI["Telemetry Console - MainActivity"] -->|"GraphQL or Public Fetch"| API["GitHubApi and Streak Engine"]
    WORK["WorkManager and AlarmManager - RefreshWorker"] -->|"15-Min Auto Sync"| API
    API -->|"Commit and Streak State"| ANIM
```

---

## 🔄 Runtime & Telemetry Pipelines

### Live Notification-Tab Badge Pipeline

```mermaid
sequenceDiagram
    participant Shade as Android Notification Tab
    participant NLS as MediaListenerService
    participant Ledger as UnseenBadgeLedger
    participant Dial as QuickDialActivity

    Shade->>NLS: Notification arrives in shade
    NLS->>Ledger: syncActiveSnapshot computes exact unread count
    Ledger-->>Dial: Displays live red indicator badge
    alt User swipes or taps Clear All
        Shade->>NLS: Notification removed via cancel
        NLS->>Ledger: Recomputes remaining active alerts
        Ledger-->>Dial: Clears indicator back to 0
    else User opens or views message
        Shade->>NLS: App dismisses read notification
        NLS->>Ledger: Syncs empty shade state
        Ledger-->>Dial: Clears indicator back to 0
    end
```

### GitHub Commit & Widget Render Pipeline

```mermaid
flowchart LR
    TRIG["Trigger - 15m Worker, Midnight Alarm, Boot, or Companion Tap"] --> FETCH["GitHubApi Fetch - GraphQL or Calendar HTML"]
    FETCH --> COMP["Streak.compute - Streak, Best, Today, Cutoff Remaining"]
    COMP --> DRAW["Renderer - 880x480 Canvas, Holo Companion, LED Heatmap"]
    DRAW --> PUSH["StreakWidget Updates Desktop Bitmaps"]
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
  - Tap **Zyro Core** in the center to open the Telemetry Console, drag anywhere with **one finger** to smoothly spin the orbital wheel with momentum (keeping all icons & badges upright), tap any node to launch immediately (`finish()` + `overridePendingTransition(0, 0)`), or tap outside to dismiss.

### 2. 🔔 Live 1:1 Notification-Tab Badges (`UnseenBadgeLedger`)
**Zyro** mirrors the Android notification tab accurately across **all apps** (Snapchat, WhatsApp, Instagram, Gmail, Play Store, etc.):
- **Live Notification-Tab Mirroring**:
  - Live alerts in the Android notification tab are mirrored 1:1 directly from `activeNotifications` (zero double-counting across process restarts or service rebinds).
  - Swiping away or pressing **Clear All (`✕`)** in the notification tab (`REASON_CANCEL` / `REASON_CANCEL_ALL`), tapping a notification (`REASON_CLICK`), or viewing the message so the app dismisses its notification (`REASON_APP_CANCEL` / `REASON_APP_CANCEL_ALL`) immediately clears the indicator back to `0`.
  - Accurate multi-hundred counts (`111`, `200+`, `999+`) render cleanly on 1 line, and new notifications arriving later automatically re-indicate right away.
- **Deep Count Extraction**: Sums per-notification unread counts across chats (handling group summaries separately) using `notification.number`, `Notification.EXTRA_MESSAGES`, `EXTRA_TEXT_LINES`, OEM badge extras, and explicit summary counts (e.g., `"113 new snaps"`).

### 3. 🤖 Futuristic Widget & Holographic 3D Companions (`Renderer`)
- **Cyber-HUD Desktop Canvas**:
  - Subtle background telemetry grid, curved HUD corner arcs, glowing divider, **Zyro Orbital-Z Emblem**, LED-socket heatmap cells with bloom highlights, and bottom telemetry strip (`● 14D STREAK // 3 COMMITS TODAY`).
- **Holographic Companions**:
  - **11 Futuristic Companions + Minimal HUD Mode**: *Cyber Volt Lynx, Neon Coding Fox, Holo Cyber Panda, Neon Cyber Raccoon, Cyber Shiba Dev, Matrix Tech Mouse, Cyber Baby Dragon, Android Unit-Z, Astro Cyber Owl, Neon Coding Penguin, Cyber Coding Cat*.
  - Each unit features a standing 3D holographic-tablet pose, a rotating **AR orbital data-halo**, a pulsing **levitating cyber holo-pedestal**, cyan HUD screen glow, and **Cyber-Glass HUD status pills**.
  - **5 Interactive Tap Routines**: `💃 Dance Break ➜ 🎤 Singing Rockstar ➜ ⚡ Turbo Coding ➜ 🚀 Super Leap ➜ ☕ Coffee Recharge`.

### 4. ⚡ Zero-Lag Engineering & Battery-Friendly Scheduling
- **Application Pre-Warming (`GitStreakApp`)**: Warms resolved dial slots and rebinds `NotificationListenerService` on process creation.
- **Persistent Disk Slot Cache + 4-Thread Parallel Icon Loader**: First-frame dial layout draws cleanly without blocking on PackageManager icon decoding; missing cold icons populate across 4 worker threads.
- **ANR-Free Broadcast Animation**: `StreakWidget` tracks and cleanly finishes prior `PendingResult` handles on rapid repeated character taps to prevent `BroadcastReceiver` ANRs.
- **15-Minute WorkManager + Midnight & Cutoff Alarms**: Battery-efficient 15-minute `WorkManager` sync paired with midnight rollover and exact daily deadline alarms (`ReminderManager`), plus `BootReceiver`.
- **Security Hardening**: `android:allowBackup="false"`, read-only `read:user` GitHub token scope, AES-256-GCM token encryption via Android Keystore (`TokenCrypto`), and release signing via GitHub Actions Secrets.

---

## 📲 Installation & Setup

### Download Ready-to-Install APK
👉 **[Download Zyro.apk (`v2.0 • Latest`)](https://github.com/dharani25007-code/Zyro/releases/download/latest/Zyro.apk)**

> **Upgrade & Security Notice for Existing Users:**  
> - Releases are now built and signed with a dedicated private release key. Uninstall any older debug-signed build once before installing the signed release `Zyro.apk`.  
> - If you created a Personal Access Token on an older version requesting `repo,read:user`, **revoke that old token in GitHub Settings → Developer settings → Personal access tokens** and generate a fresh read-only `read:user` token.

### Quick Setup on Phone
1. **Open Zyro** and tap **⚡ DEPLOY WIDGET TO HOME SCREEN** (or add via Home Screen → Widgets → **Zyro**).
2. Under **// 04. NEURAL GITHUB LINK**, enter your GitHub username (or generate a read-only `read:user` token via **🔑 Generate Read-Only Token** — enable *"Include private contributions on my profile"* in GitHub settings to count private commits) and tap **CONNECT & SYNC TELEMETRY**.
3. Under **// 02. ORBITAL DIAL MATRIX**, pick `1–24` orbital nodes and tap **SET** to assign any installed app.
4. *(For live app badges on Android 13–15 sideloaded APKs)*:
   - Tap **🔔 ENABLE LIVE APP BADGES (2-STEP SETUP)** → **1. Open App Info** → tap **⋮ (top-right)** → **Allow restricted settings**.
   - Return and tap **2. Notification Access** → enable **Zyro Notification Badges**.
5. Set Zyro to **Unrestricted** under **// 06. SYSTEM POWER** for uninterrupted 15-minute syncing.

---

## 🧪 Building & Testing From Source

```bash
# Clone the repository
git clone https://github.com/dharani25007-code/Zyro.git
cd Zyro

# Run all JVM unit tests (Streak logic, deadline window, orbital ring distribution, live notification badges)
./gradlew testDebugUnitTest --stacktrace

# Build signed release APK (requires RELEASE_STORE_FILE / RELEASE_* env vars)
./gradlew assembleRelease --stacktrace
# Output: app/build/outputs/apk/release/app-release.apk
```

### Automated CI/CD Pipeline

```mermaid
flowchart LR
    PUSH["Push to main Branch"] --> RUNNER["Ubuntu Runner - Temurin JDK 17 and Gradle 8.7"]
    RUNNER --> UNIT["Unit Tests - testDebugUnitTest"]
    UNIT --> APK["Assemble Signed Release APK - assembleRelease"]
    APK --> ART["Archive Release Artifact"]
    ART --> REL["Publish Zyro.apk to Rolling latest Tag"]
```

Every push to `main` triggers [`.github/workflows/build.yml`](.github/workflows/build.yml):
1. Checks out repository on `ubuntu-latest` with Temurin JDK 17 & Gradle 8.7.
2. Executes full unit test suite (`gradle testDebugUnitTest`).
3. Decodes the release keystore from GitHub Secrets and builds the signed release APK (`gradle assembleRelease`), publishing **`Zyro.apk`** (`v2.0.<build>`) directly to rolling release tag `latest`.

---

## 📁 Source Module Directory

| Module | Path | Responsibility |
| :--- | :--- | :--- |
| **Application Core** | [`GitStreakApp.kt`](app/src/main/java/com/dharani/gitstreak/GitStreakApp.kt) | Pre-warms orbital dial cache and binds notification listener on process start. |
| **HUD Console UI** | [`MainActivity.kt`](app/src/main/java/com/dharani/gitstreak/MainActivity.kt) | Futuristic Telemetry Console (`01`–`06` modules), live preview, date query, dial customizer. |
| **Token Crypto** | [`TokenCrypto.kt`](app/src/main/java/com/dharani/gitstreak/TokenCrypto.kt) | Encrypts GitHub tokens at rest using AES-256-GCM keys backed by Android Keystore. |
| **Orbital Dial Activity** | [`QuickDialActivity.kt`](app/src/main/java/com/dharani/gitstreak/QuickDialActivity.kt) | Zero-delay translucent radial launcher over wallpaper with 1–24 rotatable nodes & live red badges. |
| **Rotatable Wheel Container** | [`RotatableWheelLayout.kt`](app/src/main/java/com/dharani/gitstreak/RotatableWheelLayout.kt) | 1-finger circular touch tracking, momentum fling physics, & detent haptics around Zyro Core. |
| **Gyroscope HUD View** | [`OrbitalHudView.kt`](app/src/main/java/com/dharani/gitstreak/OrbitalHudView.kt) | Hardware-accelerated pre-baked radial spokes, dashed orbital tracks, compass ticks, & dual scanner arcs. |
| **Dial Resolver & Cache** | [`QuickDialHelper.kt`](app/src/main/java/com/dharani/gitstreak/QuickDialHelper.kt) | Single-pass package resolution, `qd_meta_cache` persistence, & 4-thread async icon loading. |
| **Live Badge Mirror** | [`MediaListenerService.kt`](app/src/main/java/com/dharani/gitstreak/MediaListenerService.kt) | `UnseenBadgeLedger` summing per-notification unread counts cleanly & clearing on dismiss or read. |
| **Holo Widget Renderer** | [`Renderer.kt`](app/src/main/java/com/dharani/gitstreak/Renderer.kt) | 880×480 HUD canvas: grid/curved corner arcs, Zyro emblem, LED heatmap, AR companion aura & holo-pedestal. |
| **Widget Provider** | [`StreakWidget.kt`](app/src/main/java/com/dharani/gitstreak/StreakWidget.kt) | Separate touch zones (companion choreography vs `0ms` orbital dial launch) & ANR-safe `goAsync`. |
| **GitHub Telemetry API** | [`GitHubApi.kt`](app/src/main/java/com/dharani/gitstreak/GitHubApi.kt) | GraphQL & cross-year rolling calendar contribution scraper with exact commit counts. |
| **Streak & Prefs** | [`Streak.kt`](app/src/main/java/com/dharani/gitstreak/Streak.kt) / [`Prefs.kt`](app/src/main/java/com/dharani/gitstreak/Prefs.kt) | Streak computation, partial-sync preservation, & encrypted token/preferences persistence. |
| **Background Sync & Alerts** | [`RefreshWorker.kt`](app/src/main/java/com/dharani/gitstreak/RefreshWorker.kt) / [`ReminderManager.kt`](app/src/main/java/com/dharani/gitstreak/ReminderManager.kt) | 15-min `WorkManager` refresh, midnight rollover alarm, & daily commit cutoff alerts. |
| **Unit Test Suite** | [`StreakTest.kt`](app/src/test/java/com/dharani/gitstreak/StreakTest.kt) | Verifies streak math, cross-year parsing, AES-GCM crypto, ring splitting, & multi-chat badge summing. |

---

## 📄 License

**Zyro** is free and open-source software licensed under the **GNU General Public License v3.0**. See the [LICENSE](LICENSE) file for the full license text.

© 2026 Dharani Dharan M.
