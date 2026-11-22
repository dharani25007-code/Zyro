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
     * Dispatches standardized Android KEYCODE_MEDIA_PLAY / KEYCODE_MEDIA_PLAY_PAUSE events.
     * Returns a status message string suitable for user notification toasts.
     */
    fun resumePlayback(c: Context, overridePackage: String? = null): String {
        val p = Prefs(c)
        val prefTarget = (overridePackage ?: p.musicApp).trim()
        val audioManager = c.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        var targetName = "Music"

        // If a specific package is selected by the user
        if (prefTarget.isNotBlank() && prefTarget != "auto" && prefTarget != "ask") {
            val match = KNOWN_PLAYERS.find { it.id == prefTarget || it.packageName == prefTarget }
            val pkgName = match?.packageName ?: prefTarget
            targetName = match?.name ?: getSelectedAppName(c, prefTarget)

            // 1. Send targeted Media Button Broadcast with KEYCODE_MEDIA_PLAY
            try {
                sendTargetedMediaButton(c, pkgName, KeyEvent.KEYCODE_MEDIA_PLAY)
                sendTargetedMediaButton(c, pkgName, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            } catch (e: Exception) {
                // fallback
            }

            // 2. If app is not currently active, launch intent or bring forward to trigger playback
            try {
                val launchIntent = c.packageManager.getLaunchIntentForPackage(pkgName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                    // If audio is not currently playing, start app intent
                    if (audioManager?.isMusicActive != true) {
                        c.startActivity(launchIntent)
                    }
                }
            } catch (e: Exception) {
                // ignore
            }
        }

        // 3. Universal dispatch: send KEYCODE_MEDIA_PLAY & KEYCODE_MEDIA_PLAY_PAUSE via AudioManager
        try {
            if (audioManager != null) {
                val eventTime = SystemClock.uptimeMillis()
                val downEvent = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY, 0)
                val upEvent = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY, 0)
                audioManager.dispatchMediaKeyEvent(downEvent)
                audioManager.dispatchMediaKeyEvent(upEvent)

                // Also send PLAY_PAUSE as fallback in case player listens to toggle
                val downToggle = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0)
                val upToggle = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0)
                audioManager.dispatchMediaKeyEvent(downToggle)
                audioManager.dispatchMediaKeyEvent(upToggle)
            }
        } catch (e: Exception) {
            // ignore
        }

        // 4. Standard broadcast ACTION_MEDIA_BUTTON to any listening media receiver
        try {
            val globalIntent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                val event = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY)
                putExtra(Intent.EXTRA_KEY_EVENT, event)
            }
            c.sendOrderedBroadcast(globalIntent, null)
        } catch (e: Exception) {
            // ignore
        }

        return if (targetName != "Music") {
            "🎵 Resuming playback in $targetName!"
        } else {
            "🎵 Resuming your paused music!"
        }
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
