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
            listOf("com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger")
        ),
        "youtube" to SlotPreset(
            "YouTube",
            listOf("com.google.android.youtube", "app.revanced.android.youtube", "com.google.android.apps.youtube.music")
        ),
        "chatgpt" to SlotPreset(
            "ChatGPT",
            listOf("com.openai.chatgpt", "com.google.android.apps.bard", "com.microsoft.copilot")
        ),
        "claude" to SlotPreset(
            "Claude",
            listOf("com.anthropic.claude", "ai.perplexity.app.android")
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
            listOf("com.github.android", "com.termux")
        ),
        "instagram" to SlotPreset(
            "Instagram",
            listOf("com.instagram.android", "com.snapchat.android", "com.twitter.android")
        ),
        "gmail" to SlotPreset(
            "Gmail",
            listOf("com.google.android.gm", "com.microsoft.office.outlook")
        ),
        "maps" to SlotPreset(
            "Maps",
            listOf("com.google.android.apps.maps")
        ),
        "phone" to SlotPreset(
            "Phone",
            listOf("com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer", "com.android.contacts")
        ),
        "messages" to SlotPreset(
            "Messages",
            listOf("com.google.android.apps.messaging", "com.android.mms", "com.samsung.android.messaging")
        ),
        "calendar" to SlotPreset(
            "Calendar",
            listOf("com.google.android.calendar", "com.samsung.android.calendar", "com.android.calendar")
        ),
        "clock" to SlotPreset(
            "Clock",
            listOf("com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage", "com.oneplus.deskclock", "com.coloros.alarmclock")
        ),
        "playstore" to SlotPreset(
            "Play Store",
            listOf("com.android.vending")
        ),
        "calculator" to SlotPreset(
            "Calculator",
            listOf("com.google.android.calculator", "com.android.calculator2", "com.sec.android.app.popupcalculator", "com.oneplus.calculator", "com.coloros.calculator")
        ),
        "drive" to SlotPreset(
            "Drive",
            listOf("com.google.android.apps.docs")
        ),
        "notes" to SlotPreset(
            "Notes",
            listOf("com.google.android.keep", "com.oneplus.note", "com.coloros.note", "com.samsung.android.app.notes")
        ),
        "telegram" to SlotPreset(
            "Telegram",
            listOf("org.telegram.messenger", "com.discord")
        ),
        "reddit" to SlotPreset(
            "Reddit",
            listOf("com.reddit.frontpage", "com.twitter.android")
        ),
        "netflix" to SlotPreset(
            "Netflix",
            listOf("com.netflix.mediaclient", "com.amazon.avod.thirdpartyclient", "in.startv.hotstar")
        ),
        "files" to SlotPreset(
            "Files",
            listOf("com.google.android.apps.nbu.files", "com.android.documentsui", "com.coloros.filemanager", "com.oneplus.filemanager")
        )
    )

    /** Splits [totalCount] apps across 1 ring (<= 10) or 2 concentric rings (11..24). */
    fun computeRingDistribution(totalCount: Int): List<Int> {
        val n = totalCount.coerceAtLeast(1)
        if (n <= 10) return listOf(n)
        val inner = when {
            n <= 15 -> 5
            n <= 18 -> 6
            n <= 21 -> 7
            else -> 8
        }
        return listOf(inner, n - inner)
    }

    fun getDialItems(c: Context): List<DialItem> {
        val p = Prefs(c)
        val pm = c.packageManager
        val count = p.quickDialCount
        val items = mutableListOf<DialItem>()
        val usedPackages = mutableSetOf<String>()
        var installedCache: List<InstalledAppItem>? = null

        for (i in 0 until count) {
            val key = p.getQuickDialSlot(i)
            val resolved = resolveDialItem(c, pm, i, key)
            if (resolved != null) {
                usedPackages.add(resolved.packageName)
                items.add(resolved)
            } else {
                // Smart auto-fill with next unused installed app on the device
                if (installedCache == null) {
                    installedCache = getInstalledAppList(c)
                }
                val fallbackApp = installedCache.firstOrNull { !usedPackages.contains(it.packageName) }
                if (fallbackApp != null) {
                    usedPackages.add(fallbackApp.packageName)
                    items.add(DialItem(i, fallbackApp.packageName, fallbackApp.name, fallbackApp.packageName, fallbackApp.icon))
                } else {
                    val title = PRESETS[key]?.fallbackTitle ?: key.substringAfterLast('.')
                    items.add(DialItem(i, key, title, key, null))
                }
            }
        }
        return items
    }

    private fun resolveDialItem(c: Context, pm: PackageManager, slotIndex: Int, key: String): DialItem? {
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
            val pkg = resolveInfo?.activityInfo?.packageName ?: return null
            val name = resolveInfo.loadLabel(pm).toString()
            val icon = resolveInfo.loadIcon(pm)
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
            return null
        }

        // User-selected custom package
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
