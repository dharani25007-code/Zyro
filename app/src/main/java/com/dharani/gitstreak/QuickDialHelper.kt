package com.dharani.gitstreak

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.provider.MediaStore
import android.widget.Toast
import java.util.concurrent.Executors

data class DialItem(
    val slotIndex: Int,
    val id: String,
    val title: String,
    val packageName: String,
    val icon: Drawable?,
    val isMusic: Boolean = false,
    val launchIntent: Intent? = null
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

    private val bgExecutor = Executors.newSingleThreadExecutor()

    @Volatile private var cachedItems: List<DialItem>? = null
    @Volatile private var cachedSignature: String = ""
    @Volatile private var cacheTimestampMs: Long = 0L
    private const val CACHE_TTL_MS = 120_000L

    fun invalidateCache() {
        cachedItems = null
        cachedSignature = ""
        cacheTimestampMs = 0L
    }

    fun warmCacheAsync(c: Context) {
        val appCtx = c.applicationContext
        bgExecutor.execute {
            try {
                getDialItems(appCtx)
            } catch (e: Exception) {}
        }
    }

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

    private fun buildSignature(p: Prefs, count: Int): String {
        val sb = StringBuilder()
        sb.append(count).append('|').append(p.musicApp)
        for (i in 0 until count) {
            sb.append('|').append(p.getQuickDialSlot(i))
        }
        return sb.toString()
    }

    fun getDialItems(c: Context): List<DialItem> {
        val p = Prefs(c)
        val count = p.quickDialCount
        val sig = buildSignature(p, count)
        val now = System.currentTimeMillis()
        val cached = cachedItems
        if (cached != null && sig == cachedSignature && (now - cacheTimestampMs) < CACHE_TTL_MS) {
            return cached
        }

        val pm = c.packageManager
        val items = mutableListOf<DialItem>()
        val usedPackages = mutableSetOf<String>()
        var installedPackagesFast: List<String>? = null

        for (i in 0 until count) {
            val key = p.getQuickDialSlot(i)
            val resolved = resolveDialItem(c, pm, i, key)
            if (resolved != null) {
                usedPackages.add(resolved.packageName)
                items.add(resolved)
            } else {
                // Fast fallback without decoding icons for every app on the phone
                if (installedPackagesFast == null) {
                    installedPackagesFast = getLaunchablePackageNamesFast(c, pm)
                }
                val fallbackPkg = installedPackagesFast.firstOrNull { !usedPackages.contains(it) }
                if (fallbackPkg != null) {
                    usedPackages.add(fallbackPkg)
                    val item = buildPackageDialItem(pm, i, fallbackPkg, fallbackPkg)
                    items.add(item ?: DialItem(i, fallbackPkg, fallbackPkg.substringAfterLast('.'), fallbackPkg, null))
                } else {
                    val title = PRESETS[key]?.fallbackTitle ?: key.substringAfterLast('.')
                    items.add(DialItem(i, key, title, key, null))
                }
            }
        }

        cachedItems = items
        cachedSignature = sig
        cacheTimestampMs = System.currentTimeMillis()
        return items
    }

    private fun getLaunchablePackageNamesFast(c: Context, pm: PackageManager): List<String> {
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = pm.queryIntentActivities(mainIntent, 0)
        val seen = LinkedHashSet<String>()
        for (ri in resolveList) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg != c.packageName) {
                seen.add(pkg)
            }
        }
        return seen.toList()
    }

    private fun buildPackageDialItem(
        pm: PackageManager,
        slotIndex: Int,
        id: String,
        pkg: String,
        isMusic: Boolean = false
    ): DialItem? {
        return try {
            val ai = pm.getApplicationInfo(pkg, 0)
            val label = pm.getApplicationLabel(ai).toString()
            val icon = pm.getApplicationIcon(ai)
            val launch = pm.getLaunchIntentForPackage(pkg)?.apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
            DialItem(slotIndex, id, label, pkg, icon, isMusic = isMusic, launchIntent = launch)
        } catch (e: Exception) {
            null
        }
    }

    private fun resolveDialItem(c: Context, pm: PackageManager, slotIndex: Int, key: String): DialItem? {
        if (key == "music") {
            val preferred = Prefs(c).musicApp
            val targetPkg = if (preferred.isNotBlank() && preferred != "auto" && preferred != "ask") {
                MediaHelper.KNOWN_PLAYERS.find { it.id == preferred || it.packageName == preferred }?.packageName
                    ?: preferred
            } else {
                // Fast check for Spotify first, then installed players
                try {
                    pm.getApplicationInfo("com.spotify.music", 0)
                    "com.spotify.music"
                } catch (e: Exception) {
                    MediaHelper.getInstalledRealPlayers(c).firstOrNull()?.packageName ?: "com.spotify.music"
                }
            }
            return buildPackageDialItem(pm, slotIndex, "music", targetPkg, isMusic = true)
                ?: DialItem(slotIndex, "music", "Music", targetPkg, null, isMusic = true)
        }

        if (key == "camera") {
            val camIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            val resolveInfo = pm.resolveActivity(camIntent, PackageManager.MATCH_DEFAULT_ONLY)
            val pkg = resolveInfo?.activityInfo?.packageName ?: return null
            val name = resolveInfo.loadLabel(pm).toString()
            val icon = resolveInfo.loadIcon(pm)
            val launch = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            return DialItem(slotIndex, "camera", name, pkg, icon, launchIntent = launch)
        }

        val preset = PRESETS[key]
        if (preset != null) {
            for (pkg in preset.candidates) {
                val item = buildPackageDialItem(pm, slotIndex, key, pkg)
                if (item != null) return item
            }
            return null
        }

        // User-selected custom package
        return buildPackageDialItem(pm, slotIndex, key, key)
            ?: DialItem(slotIndex, key, key.substringAfterLast('.'), key, null)
    }

    fun launchDialItem(c: Context, item: DialItem) {
        if (item.isMusic) {
            // Launch app immediately on UI thread, trigger media play event in background so launch has 0ms lag
            try {
                val launch = item.launchIntent ?: c.packageManager.getLaunchIntentForPackage(item.packageName)?.apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                }
                if (launch != null) {
                    c.startActivity(launch)
                }
            } catch (e: Exception) {}
            val appCtx = c.applicationContext
            bgExecutor.execute {
                try {
                    MediaHelper.resumePlayback(appCtx)
                } catch (e: Exception) {}
            }
            return
        }

        val readyIntent = item.launchIntent
        if (readyIntent != null) {
            try {
                c.startActivity(readyIntent)
                return
            } catch (e: Exception) {}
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
            val launchIntent = c.packageManager.getLaunchIntentForPackage(item.packageName)
            if (launchIntent != null) {
                launchIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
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
