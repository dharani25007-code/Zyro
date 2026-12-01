package com.dharani.gitstreak

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.provider.MediaStore
import android.widget.Toast

data class DialItem(
    val slotIndex: Int,
    val id: String,
    val title: String,
    val packageName: String,
    val icon: Drawable?,
    val isMusic: Boolean = false
)

data class InstalledAppItem(
    val name: String,
    val packageName: String,
    val icon: Drawable?
)

object QuickDialHelper {

    private data class SlotPreset(
        val fallbackTitle: String,
        val candidates: List<String>
    )

    private val PRESETS = mapOf(
        "whatsapp" to SlotPreset(
            "WhatsApp",
            listOf("com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "com.google.android.apps.messaging")
        ),
        "youtube" to SlotPreset(
            "YouTube",
            listOf("com.google.android.youtube", "app.revanced.android.youtube", "com.google.android.apps.youtube.music")
        ),
        "chatgpt" to SlotPreset(
            "ChatGPT",
            listOf("com.openai.chatgpt", "com.google.android.apps.bard", "com.microsoft.copilot", "ai.perplexity.app.android")
        ),
        "claude" to SlotPreset(
            "Claude",
            listOf("com.anthropic.claude", "ai.perplexity.app.android", "com.openai.chatgpt", "com.google.android.apps.bard")
        ),
        "chrome" to SlotPreset(
            "Chrome",
            listOf("com.android.chrome", "org.mozilla.firefox", "com.brave.browser", "com.microsoft.emmx", "com.opera.browser")
        ),
        "gallery" to SlotPreset(
            "Photos",
            listOf("com.google.android.apps.photos", "com.sec.android.gallery3d", "com.miui.gallery", "com.oneplus.gallery", "com.coloros.gallery3d")
        ),
        "github" to SlotPreset(
            "GitHub",
            listOf("com.github.android", "com.termux", "com.google.android.gm", "com.android.chrome")
        ),
        "instagram" to SlotPreset(
            "Instagram",
            listOf("com.instagram.android", "com.snapchat.android", "com.twitter.android", "com.reddit.frontpage", "com.facebook.katana")
        )
    )

    fun getDialItems(c: Context): List<DialItem> {
        val p = Prefs(c)
        val pm = c.packageManager
        val count = p.quickDialCount
        val items = mutableListOf<DialItem>()

        for (i in 0 until count) {
            val key = p.getQuickDialSlot(i)
            items.add(resolveDialItem(c, pm, i, key))
        }
        return items
    }

    private fun resolveDialItem(c: Context, pm: PackageManager, slotIndex: Int, key: String): DialItem {
        if (key == "music") {
            val realPlayers = MediaHelper.getInstalledRealPlayers(c)
            val preferred = Prefs(c).musicApp
            val targetPkg = realPlayers.find { it.packageName == preferred }?.packageName
                ?: realPlayers.find { it.packageName == "com.spotify.music" }?.packageName
                ?: realPlayers.firstOrNull()?.packageName
                ?: "com.spotify.music"
            val appName = try {
                val ai = pm.getApplicationInfo(targetPkg, 0)
                pm.getApplicationLabel(ai).toString()
            } catch (e: Exception) {
                "Music"
            }
            val icon = try {
                pm.getApplicationIcon(targetPkg)
            } catch (e: Exception) {
                null
            }
            return DialItem(slotIndex, "music", appName, targetPkg, icon, isMusic = true)
        }

        if (key == "camera") {
            val camIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            val resolveInfo = pm.resolveActivity(camIntent, PackageManager.MATCH_DEFAULT_ONLY)
            val pkg = resolveInfo?.activityInfo?.packageName ?: "camera"
            val name = resolveInfo?.loadLabel(pm)?.toString() ?: "Camera"
            val icon = resolveInfo?.loadIcon(pm)
            return DialItem(slotIndex, "camera", name, pkg, icon)
        }

        val preset = PRESETS[key]
        if (preset != null) {
            for (pkg in preset.candidates) {
                try {
                    val ai = pm.getApplicationInfo(pkg, 0)
                    return DialItem(slotIndex, key, pm.getApplicationLabel(ai).toString(), pkg, pm.getApplicationIcon(ai))
                } catch (e: Exception) {}
            }
            return DialItem(slotIndex, key, preset.fallbackTitle, preset.candidates.first(), null)
        }

        // User custom app package
        return try {
            val ai = pm.getApplicationInfo(key, 0)
            val label = pm.getApplicationLabel(ai).toString()
            val icon = pm.getApplicationIcon(ai)
            DialItem(slotIndex, key, label, key, icon)
        } catch (e: Exception) {
            DialItem(slotIndex, key, key.substringAfterLast('.'), key, null)
        }
    }

    fun launchDialItem(c: Context, item: DialItem) {
        val pm = c.packageManager
        if (item.isMusic) {
            val statusMsg = MediaHelper.resumePlayback(c)
            Toast.makeText(c, statusMsg, Toast.LENGTH_SHORT).show()
            try {
                if (item.packageName.isNotBlank()) {
                    val launchIntent = pm.getLaunchIntentForPackage(item.packageName)
                    if (launchIntent != null) {
                        launchIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        c.startActivity(launchIntent)
                    }
                }
            } catch (e: Exception) {}
            return
        }

        if (item.id == "camera") {
            try {
                val camIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                c.startActivity(camIntent)
                return
            } catch (e: Exception) {}
        }

        if (item.id == "gallery" && item.icon == null) {
            try {
                val gallIntent = Intent(Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                c.startActivity(gallIntent)
                return
            } catch (e: Exception) {}
        }

        try {
            val launchIntent = pm.getLaunchIntentForPackage(item.packageName)
            if (launchIntent != null) {
                launchIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                c.startActivity(launchIntent)
            } else {
                Toast.makeText(c, "${item.title} not installed — customize slot in GitStreak", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(c, "App not available", Toast.LENGTH_SHORT).show()
        }
    }

    fun getInstalledAppList(c: Context): List<InstalledAppItem> {
        val pm = c.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = pm.queryIntentActivities(mainIntent, 0)
        val result = mutableListOf<InstalledAppItem>()
        val seen = mutableSetOf<String>()

        for (ri in resolveList) {
            val pkg = ri.activityInfo.packageName
            if (pkg != c.packageName && !seen.contains(pkg)) {
                seen.add(pkg)
                val name = ri.loadLabel(pm).toString()
                val icon = ri.loadIcon(pm)
                result.add(InstalledAppItem(name, pkg, icon))
            }
        }
        return result.sortedBy { it.name.lowercase() }
    }
}
