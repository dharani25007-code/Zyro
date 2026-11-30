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
    val isMusic: Boolean = false,
    val isSettings: Boolean = false
)

data class InstalledAppItem(
    val name: String,
    val packageName: String,
    val icon: Drawable?
)

object QuickDialHelper {

    fun getDialItems(c: Context): List<DialItem> {
        val p = Prefs(c)
        val pm = c.packageManager
        val items = mutableListOf<DialItem>()

        for (i in 0 until 6) {
            val key = p.getQuickDialSlot(i)
            val item = resolveDialItem(c, pm, i, key)
            items.add(item)
        }
        return items
    }

    private fun resolveDialItem(c: Context, pm: PackageManager, slotIndex: Int, key: String): DialItem {
        when (key) {
            "music" -> {
                val realPlayers = MediaHelper.getInstalledRealPlayers(c)
                val targetPkg = realPlayers.find { it.packageName == "com.spotify.music" }?.packageName
                    ?: realPlayers.firstOrNull()?.packageName
                    ?: "com.spotify.music"
                val appName = if (!targetPkg.isNullOrBlank()) {
                    try {
                        val ai = pm.getApplicationInfo(targetPkg, 0)
                        pm.getApplicationLabel(ai).toString()
                    } catch (e: Exception) {
                        "Music"
                    }
                } else "Music"
                val icon = try {
                    if (!targetPkg.isNullOrBlank()) pm.getApplicationIcon(targetPkg) else null
                } catch (e: Exception) { null }
                return DialItem(slotIndex, "music", appName, targetPkg, icon, isMusic = true)
            }
            "whatsapp" -> {
                val chatPkgs = listOf("com.whatsapp", "org.telegram.messenger", "com.google.android.apps.messaging")
                for (pkg in chatPkgs) {
                    try {
                        val ai = pm.getApplicationInfo(pkg, 0)
                        return DialItem(slotIndex, "whatsapp", pm.getApplicationLabel(ai).toString(), pkg, pm.getApplicationIcon(ai))
                    } catch (e: Exception) {}
                }
                return DialItem(slotIndex, "whatsapp", "Chat", "com.whatsapp", null)
            }
            "github" -> {
                val devPkgs = listOf("com.github.android", "com.android.chrome", "org.mozilla.firefox")
                for (pkg in devPkgs) {
                    try {
                        val ai = pm.getApplicationInfo(pkg, 0)
                        return DialItem(slotIndex, "github", pm.getApplicationLabel(ai).toString(), pkg, pm.getApplicationIcon(ai))
                    } catch (e: Exception) {}
                }
                return DialItem(slotIndex, "github", "GitHub", "com.github.android", null)
            }
            "camera" -> {
                val camIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                val resolveInfo = pm.resolveActivity(camIntent, PackageManager.MATCH_DEFAULT_ONLY)
                val pkg = resolveInfo?.activityInfo?.packageName ?: "camera"
                val name = resolveInfo?.loadLabel(pm)?.toString() ?: "Camera"
                val icon = resolveInfo?.loadIcon(pm)
                return DialItem(slotIndex, "camera", name, pkg, icon)
            }
            "gallery" -> {
                val galleryPkgs = listOf("com.google.android.apps.photos", "com.sec.android.gallery3d", "com.miui.gallery")
                for (pkg in galleryPkgs) {
                    try {
                        val ai = pm.getApplicationInfo(pkg, 0)
                        return DialItem(slotIndex, "gallery", pm.getApplicationLabel(ai).toString(), pkg, pm.getApplicationIcon(ai))
                    } catch (e: Exception) {}
                }
                return DialItem(slotIndex, "gallery", "Photos", "gallery", null)
            }
            "settings" -> {
                return DialItem(slotIndex, "settings", "Customize", c.packageName, null, isSettings = true)
            }
            else -> {
                // User custom app package
                try {
                    val ai = pm.getApplicationInfo(key, 0)
                    val label = pm.getApplicationLabel(ai).toString()
                    val icon = pm.getApplicationIcon(ai)
                    return DialItem(slotIndex, key, label, key, icon)
                } catch (e: Exception) {
                    return DialItem(slotIndex, key, key, key, null)
                }
            }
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

        if (item.isSettings) {
            val intent = Intent(c, MainActivity::class.java).apply {
                putExtra("open_quick_dial_settings", true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            c.startActivity(intent)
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

        if (item.id == "gallery") {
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
                Toast.makeText(c, "Couldn't launch ${item.title}", Toast.LENGTH_SHORT).show()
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
