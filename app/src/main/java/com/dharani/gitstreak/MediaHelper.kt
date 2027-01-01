package com.dharani.gitstreak

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.service.notification.NotificationListenerService

/**
 * Manages Notification Access permissions and listener binding so MediaListenerService
 * can mirror live notification-tab badge counts on QuickDial app icons.
 */
object MediaHelper {

    fun isNotificationAccessGranted(c: Context): Boolean {
        val flat = Settings.Secure.getString(c.contentResolver, "enabled_notification_listeners") ?: ""
        return flat.contains(c.packageName)
    }

    fun ensureNotificationListenerBound(c: Context) {
        if (!isNotificationAccessGranted(c) || MediaListenerService.isConnected()) return
        try {
            val cn = ComponentName(c, MediaListenerService::class.java)
            NotificationListenerService.requestRebind(cn)
        } catch (e: Exception) {}
    }

    fun openAppInfoSettings(c: Context) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${c.packageName}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            c.startActivity(intent)
        } catch (e: Exception) {}
    }

    fun openNotificationSettings(c: Context) {
        try {
            c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
        } catch (e: Exception) {}
    }

    fun showNotificationPermissionGuide(c: Context) {
        val msg = "Android 13+ locks Notification Access for APKs installed outside Play Store.\n\n" +
            "Step 1: Tap '1. Open App Info' below → tap the ⋮ menu (top-right) → 'Allow restricted settings'.\n\n" +
            "Step 2: Tap '2. Notification Access' → turn ON 'Zyro Notification Badges'."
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
}
