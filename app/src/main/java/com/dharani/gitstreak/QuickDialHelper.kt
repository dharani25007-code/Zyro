package com.dharani.gitstreak

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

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
    private val iconPool = Executors.newFixedThreadPool(4)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val iconCache = ConcurrentHashMap<String, Drawable>()
    private val warmInFlight = AtomicBoolean(false)

    @Volatile private var cachedItems: List<DialItem>? = null
    @Volatile private var cachedSignature: String = ""
    @Volatile private var cacheTimestampMs: Long = 0L
    private const val CACHE_TTL_MS = 180_000L

    private fun cloneIcon(res: Resources, d: Drawable?): Drawable? =
        d?.constantState?.newDrawable(res)?.mutate() ?: d

    fun invalidateCache() {
        cachedItems = null
        cachedSignature = ""
        cacheTimestampMs = 0L
    }

    fun warmCacheAsync(c: Context) {
        if (!warmInFlight.compareAndSet(false, true)) return
        val appCtx = c.applicationContext
        bgExecutor.execute {
            try {
                getDialItems(appCtx)
            } catch (e: Exception) {
            } finally {
                warmInFlight.set(false)
            }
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

    /** Wraps an angular difference into (-PI, PI] radians so crossing +-PI never jumps 360 degrees. */
    fun normalizeAngleDeltaRad(deltaRad: Double): Double {
        var d = deltaRad
        while (d <= -Math.PI) d += 2.0 * Math.PI
        while (d > Math.PI) d -= 2.0 * Math.PI
        return d
    }

    /** Normalizes wheel rotation degrees cleanly into [0f, 360f). */
    fun normalizeRotationDeg(deg: Float): Float {
        val rem = deg % 360f
        return if (rem < 0f) rem + 360f else rem
    }

    /** Computes upright (x, y) translation offset for a radial slot rotated by [rotationDeg]. */
    fun computeRotatedOffset(radiusPx: Float, baseAngleRad: Double, rotationDeg: Float): Pair<Float, Float> {
        val a = baseAngleRad + Math.toRadians(rotationDeg.toDouble())
        return (Math.cos(a) * radiusPx).toFloat() to (Math.sin(a) * radiusPx).toFloat()
    }

    private fun buildSignature(p: Prefs, count: Int): String {
        val sb = StringBuilder()
        sb.append(count).append('|').append(p.musicApp)
        for (i in 0 until count) {
            sb.append('|').append(p.getQuickDialSlot(i))
        }
        return sb.toString()
    }

    /**
     * Ultra-fast getter for QuickDialActivity UI thread.
     * Uses memory cache -> persistent SharedPreferences slot cache -> single-pass resolver.
     */
    fun getDialItemsFastForUI(c: Context): List<DialItem> {
        val p = Prefs(c)
        val count = p.quickDialCount
        val sig = buildSignature(p, count)

        val mem = cachedItems
        if (mem != null && sig == cachedSignature) {
            val res = c.resources
            return mem.map { it.copy(icon = cloneIcon(res, it.icon ?: iconCache[it.packageName])) }
        }

        val diskItems = readMetaCache(c, sig)
        if (diskItems != null) {
            return diskItems
        }

        return getDialItems(c, decodeIconsNow = false)
    }

    fun loadMissingIconsAsync(c: Context, items: List<DialItem>, onIconLoaded: (Int, Drawable) -> Unit) {
        val appCtx = c.applicationContext
        val pm = appCtx.packageManager
        val res = c.resources
        for (item in items) {
            if (item.icon != null || item.packageName.isBlank()) continue
            val cachedIcon = iconCache[item.packageName]
            if (cachedIcon != null) {
                cloneIcon(res, cachedIcon)?.let { onIconLoaded(item.slotIndex, it) }
                continue
            }
            iconPool.execute {
                val drawable = try {
                    pm.getApplicationIcon(item.packageName)
                } catch (e: Exception) {
                    null
                }
                if (drawable != null) {
                    iconCache[item.packageName] = drawable
                    mainHandler.post {
                        cloneIcon(res, drawable)?.let { onIconLoaded(item.slotIndex, it) }
                    }
                }
            }
        }
    }

    fun getDialItems(c: Context, decodeIconsNow: Boolean = true): List<DialItem> {
        val p = Prefs(c)
        val count = p.quickDialCount
        val sig = buildSignature(p, count)
        val now = System.currentTimeMillis()
        val cached = cachedItems
        if (cached != null && sig == cachedSignature && (now - cacheTimestampMs) < CACHE_TTL_MS) {
            if (!decodeIconsNow || cached.all { it.icon != null || it.packageName.isBlank() }) {
                return cached
            }
        }

        val pm = c.packageManager
        // Single queryIntentActivities call gives all launchable packages + components at once!
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = pm.queryIntentActivities(mainIntent, 0)
        val launcherMap = LinkedHashMap<String, android.content.pm.ResolveInfo>(resolveList.size)
        for (ri in resolveList) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg != c.packageName && !launcherMap.containsKey(pkg)) {
                launcherMap[pkg] = ri
            }
        }

        val items = mutableListOf<DialItem>()
        val usedPackages = mutableSetOf<String>()
        val allLauncherPkgs = launcherMap.keys.toList()

        for (i in 0 until count) {
            val key = p.getQuickDialSlot(i)
            val resolved = resolveFromLauncherMap(c, pm, launcherMap, i, key, decodeIconsNow)
            if (resolved != null) {
                usedPackages.add(resolved.packageName)
                items.add(resolved)
            } else {
                val fallbackPkg = allLauncherPkgs.firstOrNull { !usedPackages.contains(it) }
                if (fallbackPkg != null) {
                    usedPackages.add(fallbackPkg)
                    val ri = launcherMap[fallbackPkg]
                    val item = ri?.let { buildFromResolveInfo(pm, i, fallbackPkg, it, false, decodeIconsNow) }
                    items.add(item ?: DialItem(i, fallbackPkg, fallbackPkg.substringAfterLast('.'), fallbackPkg, null))
                } else {
                    val title = PRESETS[key]?.fallbackTitle ?: key.substringAfterLast('.')
                    items.add(DialItem(i, key, title, key, null))
                }
            }
        }

        if (decodeIconsNow) {
            cachedItems = items
            cachedSignature = sig
            cacheTimestampMs = System.currentTimeMillis()
        }
        saveMetaCache(c, sig, items)
        return items
    }

    private fun buildFromResolveInfo(
        pm: PackageManager,
        slotIndex: Int,
        id: String,
        ri: android.content.pm.ResolveInfo,
        isMusic: Boolean,
        decodeIcon: Boolean
    ): DialItem {
        val pkg = ri.activityInfo.packageName
        val cls = ri.activityInfo.name
        val label = try {
            ri.loadLabel(pm).toString()
        } catch (e: Exception) {
            pkg.substringAfterLast('.')
        }
        val icon = iconCache[pkg] ?: if (decodeIcon) {
            try {
                ri.loadIcon(pm)?.also { iconCache[pkg] = it }
            } catch (e: Exception) {
                null
            }
        } else null
        val launch = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(pkg, cls)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return DialItem(slotIndex, id, label, pkg, icon, isMusic = isMusic, launchIntent = launch)
    }

    private fun resolveFromLauncherMap(
        c: Context,
        pm: PackageManager,
        launcherMap: Map<String, android.content.pm.ResolveInfo>,
        slotIndex: Int,
        key: String,
        decodeIcon: Boolean
    ): DialItem? {
        if (key == "music") {
            val preferred = Prefs(c).musicApp
            val targetPkg = if (preferred.isNotBlank() && preferred != "auto" && preferred != "ask") {
                MediaHelper.KNOWN_PLAYERS.find { it.id == preferred || it.packageName == preferred }?.packageName
                    ?: preferred
            } else {
                if (launcherMap.containsKey("com.spotify.music")) {
                    "com.spotify.music"
                } else {
                    MediaHelper.KNOWN_PLAYERS.firstOrNull { launcherMap.containsKey(it.packageName) }?.packageName
                        ?: launcherMap.keys.firstOrNull { it.contains("music", ignoreCase = true) }
                        ?: "com.spotify.music"
                }
            }
            val ri = launcherMap[targetPkg]
            if (ri != null) {
                return buildFromResolveInfo(pm, slotIndex, "music", ri, true, decodeIcon)
            }
            return DialItem(slotIndex, "music", "Music", targetPkg, iconCache[targetPkg], isMusic = true)
        }

        if (key == "camera") {
            val camIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            val ri = pm.resolveActivity(camIntent, PackageManager.MATCH_DEFAULT_ONLY) ?: return null
            val pkg = ri.activityInfo?.packageName ?: return null
            val name = ri.loadLabel(pm).toString()
            val icon = iconCache[pkg] ?: if (decodeIcon) ri.loadIcon(pm)?.also { iconCache[pkg] = it } else null
            val launch = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            return DialItem(slotIndex, "camera", name, pkg, icon, launchIntent = launch)
        }

        val preset = PRESETS[key]
        if (preset != null) {
            for (pkg in preset.candidates) {
                val ri = launcherMap[pkg]
                if (ri != null) {
                    return buildFromResolveInfo(pm, slotIndex, key, ri, false, decodeIcon)
                }
            }
            return null
        }

        val customRi = launcherMap[key]
        if (customRi != null) {
            return buildFromResolveInfo(pm, slotIndex, key, customRi, false, decodeIcon)
        }
        return try {
            val ai = pm.getApplicationInfo(key, 0)
            val label = pm.getApplicationLabel(ai).toString()
            val icon = iconCache[key] ?: if (decodeIcon) pm.getApplicationIcon(ai).also { iconCache[key] = it } else null
            val launch = pm.getLaunchIntentForPackage(key)?.apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            DialItem(slotIndex, key, label, key, icon, launchIntent = launch)
        } catch (e: Exception) {
            DialItem(slotIndex, key, key.substringAfterLast('.'), key, null)
        }
    }

    private fun saveMetaCache(c: Context, sig: String, items: List<DialItem>) {
        try {
            val sp = c.getSharedPreferences("qd_meta_cache", Context.MODE_PRIVATE)
            val serialized = items.joinToString("\n") { item ->
                val cls = item.launchIntent?.component?.className ?: ""
                val safeTitle = item.title.replace("\t", " ").replace("\n", " ")
                "${item.slotIndex}\t${item.id}\t$safeTitle\t${item.packageName}\t${item.isMusic}\t$cls"
            }
            sp.edit().putString("sig", sig).putString("items", serialized).apply()
        } catch (e: Exception) {}
    }

    private fun readMetaCache(c: Context, expectedSig: String): List<DialItem>? {
        try {
            val sp = c.getSharedPreferences("qd_meta_cache", Context.MODE_PRIVATE)
            if (sp.getString("sig", null) != expectedSig) return null
            val raw = sp.getString("items", null) ?: return null
            if (raw.isBlank()) return null
            val lines = raw.split('\n')
            val items = mutableListOf<DialItem>()
            for (line in lines) {
                val parts = line.split('\t')
                if (parts.size < 6) return null
                val idx = parts[0].toIntOrNull() ?: return null
                val id = parts[1]
                val title = parts[2]
                val pkg = parts[3]
                val isMusic = parts[4].toBoolean()
                val cls = parts[5]
                val launch = when {
                    id == "camera" -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    cls.isNotBlank() && pkg.isNotBlank() -> Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_LAUNCHER)
                        component = ComponentName(pkg, cls)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    else -> null
                }
                items.add(DialItem(idx, id, title, pkg, cloneIcon(c.resources, iconCache[pkg]), isMusic = isMusic, launchIntent = launch))
            }
            return items
        } catch (e: Exception) {
            return null
        }
    }

    fun launchDialItem(c: Context, item: DialItem) {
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
                launchIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                c.startActivity(launchIntent)
            } else {
                Toast.makeText(c, "${item.title} not installed — customize slot in Zyro", Toast.LENGTH_SHORT).show()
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
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg != c.packageName && !seen.contains(pkg)) {
                seen.add(pkg)
                val name = try { ri.loadLabel(pm).toString() } catch (e: Exception) { pkg.substringAfterLast('.') }
                result.add(InstalledAppItem(name, pkg, null))
            }
        }
        return result.sortedBy { it.name.lowercase() }
    }
}
