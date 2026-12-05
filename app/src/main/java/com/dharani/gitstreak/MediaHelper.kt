package com.dharani.gitstreak

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent

data class MusicAppDef(
    val id: String,
    val name: String,
    val packageName: String
)

object MediaHelper {

    // Well-known popular streaming & local media players on Android
    val KNOWN_PLAYERS = listOf(
        MusicAppDef("spotify", "Spotify", "com.spotify.music"),
        MusicAppDef("ytmusic", "YouTube Music", "com.google.android.apps.youtube.music"),
        MusicAppDef("jiosaavn", "JioSaavn", "com.jio.media.jiobeats"),
        MusicAppDef("wynk", "Wynk Music", "com.bsb.portal.mm"),
        MusicAppDef("gaana", "Gaana", "com.gaana"),
        MusicAppDef("applemusic", "Apple Music", "com.apple.android.music"),
        MusicAppDef("amazonmusic", "Amazon Music", "com.amazon.mp3"),
        MusicAppDef("samsungmusic", "Samsung Music", "com.sec.android.app.music"),
        MusicAppDef("mimusic", "Mi Music", "com.miui.player"),
        MusicAppDef("soundcloud", "SoundCloud", "com.soundcloud.android"),
        MusicAppDef("poweramp", "Poweramp", "com.maxmpz.audioplayer"),
        MusicAppDef("musicolet", "Musicolet", "in.krosbits.musicolet"),
        MusicAppDef("vlc", "VLC", "org.videolan.vlc"),
        MusicAppDef("tidal", "TIDAL", "com.tidal.mobile"),
        MusicAppDef("deezer", "Deezer", "deezer.android.app"),
        MusicAppDef("pandora", "Pandora", "com.pandora.android")
    )

    /**
     * Scans the user's device for all installed music and audio streaming applications.
     * Always provides "Auto (Active / Last Played Player)" as the primary smart option.
     */
    fun getInstalledMusicApps(c: Context): List<MusicAppDef> {
        val result = mutableListOf<MusicAppDef>()
        result.add(MusicAppDef("auto", "Auto (Active / Last Played Player)", ""))
        result.add(MusicAppDef("ask", "Always Ask (Chooser Dialog)", ""))
        result.addAll(getInstalledRealPlayers(c))
        return result
    }

    /**
     * Scans and returns only actual installed music apps (excluding the 'auto' entry).
     */
    fun getInstalledRealPlayers(c: Context): List<MusicAppDef> {
        val result = mutableListOf<MusicAppDef>()
        val pm = c.packageManager
        val seenPackages = mutableSetOf<String>()

        // 1. Check known popular players first
        for (player in KNOWN_PLAYERS) {
            try {
                pm.getPackageInfo(player.packageName, 0)
                result.add(player)
                seenPackages.add(player.packageName)
            } catch (e: Exception) {
                // Not installed
            }
        }

        // 2. Query any other installed apps registered under CATEGORY_APP_MUSIC
        try {
            val musicIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_MUSIC)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(musicIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(musicIntent, 0)
            }

            for (info in resolveInfos) {
                val pkg = info.activityInfo.packageName
                if (!seenPackages.contains(pkg) && pkg != c.packageName) {
                    val label = info.loadLabel(pm).toString()
                    result.add(MusicAppDef(pkg, label, pkg))
                    seenPackages.add(pkg)
                }
            }
        } catch (e: Exception) {
            // ignore
        }

        return result
    }

    /**
     * Checks if we should prompt the user to choose their preferred music app.
     * Triggered when the user has multiple music apps installed and has not yet chosen a default.
     */
    fun shouldPromptForApp(c: Context): Boolean {
        val p = Prefs(c)
        val realPlayers = getInstalledRealPlayers(c)
        return realPlayers.size > 1 && (!p.musicAppChosen || p.musicApp == "ask")
    }

    /**
     * Resolves the user-facing display name of the selected music app preference.
     */
    fun getSelectedAppName(c: Context? = null, prefValue: String): String {
        if (prefValue == "auto" || prefValue.isBlank()) {
            return "Active / Last Played Music App"
        }
        if (prefValue == "ask") {
            return "Always Ask (Chooser Dialog)"
        }
        if (c != null) {
            val apps = getInstalledMusicApps(c)
            val match = apps.find { it.packageName == prefValue || it.id == prefValue }
            if (match != null) return match.name
        }
        val known = KNOWN_PLAYERS.find { it.packageName == prefValue || it.id == prefValue }
        return known?.name ?: prefValue
    }

    /**
     * Resumes the paused/stopped song on the user's preferred music app or active media session.
     * Dispatches standardized Android KEYCODE_MEDIA_PLAY / KEYCODE_MEDIA_PLAY_PAUSE / KEYCODE_HEADSETHOOK events.
     * Returns a status message string suitable for user notification toasts.
     */
    fun resumePlayback(c: Context, overridePackage: String? = null, openAppIfInactive: Boolean = false): String {
        val p = Prefs(c)
        val prefTarget = (overridePackage ?: p.musicApp).trim()
        val audioManager = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        // Resolve target package name and display label
        val realPlayers = getInstalledRealPlayers(c)
        val targetPkg = if (prefTarget.isNotBlank() && prefTarget != "auto" && prefTarget != "ask") {
            val match = KNOWN_PLAYERS.find { it.id == prefTarget || it.packageName == prefTarget }
            match?.packageName ?: prefTarget
        } else {
            // Smart auto: prioritize Spotify if installed, else first installed real player, else universal
            realPlayers.find { it.packageName == "com.spotify.music" }?.packageName
                ?: realPlayers.firstOrNull()?.packageName
        }

        val targetName = if (!targetPkg.isNullOrBlank()) {
            getSelectedAppName(c, targetPkg)
        } else {
            "Music"
        }

        // 0. High-priority direct transport control via MediaListenerService if connected
        try {
            if (MediaListenerService.resumeActiveMedia(c, targetPkg)) {
                return if (targetName != "Music") "🎵 Playing in $targetName!" else "🎵 Playing your music!"
            }
        } catch (e: Exception) {}

        // 1. Send targeted Media Button Broadcasts (PLAY, PLAY_PAUSE, HEADSETHOOK) directly to player
        if (!targetPkg.isNullOrBlank()) {
            if (targetPkg == "com.spotify.music") {
                try {
                    val spotWidgetIntent = Intent("com.spotify.mobile.android.ui.widget.PLAY").apply {
                        setPackage("com.spotify.music")
                    }
                    c.sendBroadcast(spotWidgetIntent)
                } catch (e: Exception) {}

                try {
                    val spotButtonIntent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                        component = android.content.ComponentName("com.spotify.music", "com.spotify.music.MediaButtonReceiver")
                        val now = SystemClock.uptimeMillis()
                        val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY, 0)
                        putExtra(Intent.EXTRA_KEY_EVENT, down)
                    }
                    c.sendOrderedBroadcast(spotButtonIntent, null)
                } catch (e: Exception) {}
            }

            try {
                sendTargetedMediaButton(c, targetPkg, KeyEvent.KEYCODE_MEDIA_PLAY)
                sendTargetedMediaButton(c, targetPkg, KeyEvent.KEYCODE_HEADSETHOOK)
            } catch (e: Exception) {
                // ignore
            }

            // 2. Only launch player activity if explicitly requested (e.g. In-App Test Button), never on widget tap
            if (openAppIfInactive && audioManager?.isMusicActive != true) {
                if (targetPkg == "com.spotify.music") {
                    try {
                        val spotifyUri = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("spotify:play")).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        c.startActivity(spotifyUri)
                    } catch (e: Exception) {}
                } else {
                    try {
                        val playIntent = Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                            setPackage(targetPkg)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        c.startActivity(playIntent)
                    } catch (e: Exception) {
                        try {
                            val launchIntent = c.packageManager.getLaunchIntentForPackage(targetPkg)
                            if (launchIntent != null) {
                                launchIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                                c.startActivity(launchIntent)
                            }
                        } catch (e2: Exception) {
                            // ignore
                        }
                    }
                }
            }
        }

        // 3. Universal dispatch via AudioManager (Both PLAY and PLAY_PAUSE)
        try {
            if (audioManager != null) {
                dispatchKeyEvents(audioManager, KeyEvent.KEYCODE_MEDIA_PLAY)
                if (!audioManager.isMusicActive) {
                    dispatchKeyEvents(audioManager, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                    dispatchKeyEvents(audioManager, KeyEvent.KEYCODE_HEADSETHOOK)
                }
            }
        } catch (e: Exception) {
            // ignore
        }

        // 4. Standard broadcast ACTION_MEDIA_BUTTON to any listening media receiver
        try {
            broadcastMediaKey(c, KeyEvent.KEYCODE_MEDIA_PLAY)
            broadcastMediaKey(c, KeyEvent.KEYCODE_HEADSETHOOK)
        } catch (e: Exception) {
            // ignore
        }

        return if (targetName != "Music") {
            "🎵 Playing in $targetName!"
        } else {
            "🎵 Resuming your music!"
        }
    }

    fun skipNext(c: Context): String {
        try {
            if (MediaListenerService.skipNext(c)) return "⏭️ Next track"
        } catch (e: Exception) {}

        val audioManager = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val p = Prefs(c)
        val realPlayers = getInstalledRealPlayers(c)
        val targetPkg = if (p.musicApp.isNotBlank() && p.musicApp != "auto" && p.musicApp != "ask") {
            p.musicApp
        } else {
            realPlayers.firstOrNull()?.packageName
        }

        if (!targetPkg.isNullOrBlank()) {
            sendTargetedMediaButton(c, targetPkg, KeyEvent.KEYCODE_MEDIA_NEXT)
        }
        if (audioManager != null) {
            dispatchKeyEvents(audioManager, KeyEvent.KEYCODE_MEDIA_NEXT)
        }
        broadcastMediaKey(c, KeyEvent.KEYCODE_MEDIA_NEXT)
        return "⏭️ Next track"
    }

    fun skipPrevious(c: Context): String {
        try {
            if (MediaListenerService.skipPrevious(c)) return "⏮️ Previous track"
        } catch (e: Exception) {}

        val audioManager = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val p = Prefs(c)
        val realPlayers = getInstalledRealPlayers(c)
        val targetPkg = if (p.musicApp.isNotBlank() && p.musicApp != "auto" && p.musicApp != "ask") {
            p.musicApp
        } else {
            realPlayers.firstOrNull()?.packageName
        }

        if (!targetPkg.isNullOrBlank()) {
            sendTargetedMediaButton(c, targetPkg, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
        if (audioManager != null) {
            dispatchKeyEvents(audioManager, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
        broadcastMediaKey(c, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        return "⏮️ Previous track"
    }

    fun isNotificationAccessGranted(c: Context): Boolean {
        val flat = android.provider.Settings.Secure.getString(c.contentResolver, "enabled_notification_listeners") ?: ""
        return flat.contains(c.packageName)
    }

    fun ensureNotificationListenerBound(c: Context) {
        if (!isNotificationAccessGranted(c) || MediaListenerService.isConnected()) return
        try {
            val cn = android.content.ComponentName(c, MediaListenerService::class.java)
            android.service.notification.NotificationListenerService.requestRebind(cn)
        } catch (e: Exception) {}
    }

    fun openAppInfoSettings(c: Context) {
        try {
            val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.parse("package:${c.packageName}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            c.startActivity(intent)
        } catch (e: Exception) {}
    }

    fun openNotificationSettings(c: Context) {
        try {
            c.startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
        } catch (e: Exception) {}
    }

    fun showNotificationPermissionGuide(c: Context) {
        val msg = "Android 13+ locks Notification Access for APKs installed outside Play Store.\n\n" +
            "Step 1: Tap '1. Open App Info' below → tap the ⋮ menu (top-right) → 'Allow restricted settings'.\n\n" +
            "Step 2: Tap '2. Notification Access' → turn ON 'GitStreak Media Controller'."
        try {
            android.app.AlertDialog.Builder(c)
                .setTitle("Enable Live App Notification Badges")
                .setMessage(msg)
                .setPositiveButton("2. Notification Access") { _, _ ->
                    openNotificationSettings(c)
                }
                .setNeutralButton("1. Open App Info") { _, _ ->
                    openAppInfoSettings(c)
                }
                .setNegativeButton("Close", null)
                .show()
        } catch (e: Exception) {
            openNotificationSettings(c)
        }
    }

    private fun dispatchKeyEvents(audioManager: AudioManager, keyCode: Int) {
        val eventTime = SystemClock.uptimeMillis()
        val down = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0)
        val up = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0)
        audioManager.dispatchMediaKeyEvent(down)
        audioManager.dispatchMediaKeyEvent(up)
    }

    private fun broadcastMediaKey(c: Context, keyCode: Int) {
        val eventTime = SystemClock.uptimeMillis()
        val down = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0)
        val up = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0)
        c.sendOrderedBroadcast(Intent(Intent.ACTION_MEDIA_BUTTON).apply { putExtra(Intent.EXTRA_KEY_EVENT, down) }, null)
        c.sendOrderedBroadcast(Intent(Intent.ACTION_MEDIA_BUTTON).apply { putExtra(Intent.EXTRA_KEY_EVENT, up) }, null)
    }

    private fun sendTargetedMediaButton(c: Context, pkgName: String, keyCode: Int) {
        val eventTime = SystemClock.uptimeMillis()
        val down = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0)
        val up = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0)

        val intentDown = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
            setPackage(pkgName)
            putExtra(Intent.EXTRA_KEY_EVENT, down)
        }
        val intentUp = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
            setPackage(pkgName)
            putExtra(Intent.EXTRA_KEY_EVENT, up)
        }
        c.sendOrderedBroadcast(intentDown, null)
        c.sendOrderedBroadcast(intentUp, null)
    }
}
