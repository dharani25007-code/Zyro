package com.dharani.gitstreak

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.KeyEvent
import java.util.concurrent.ConcurrentHashMap

data class NotifSummaryEntry(
    val packageName: String,
    val number: Int,
    val isOngoing: Boolean,
    val isGroupSummary: Boolean
)

class MediaListenerService : NotificationListenerService() {

    companion object {
        var instance: MediaListenerService? = null
        private val cachedBadges = ConcurrentHashMap<String, Int>()
        @Volatile
        var onBadgesUpdated: (() -> Unit)? = null
        private val mainHandler = Handler(Looper.getMainLooper())

        fun isConnected(): Boolean = instance != null

        fun computeBadgeCounts(entries: List<NotifSummaryEntry>): Map<String, Int> {
            val nonSummaryCounts = HashMap<String, Int>()
            val maxNumbers = HashMap<String, Int>()
            val seenNonOngoing = HashSet<String>()

            for (entry in entries) {
                if (entry.isOngoing || entry.packageName.isBlank()) continue
                seenNonOngoing.add(entry.packageName)
                if (!entry.isGroupSummary) {
                    nonSummaryCounts[entry.packageName] = (nonSummaryCounts[entry.packageName] ?: 0) + 1
                }
                if (entry.number > 0) {
                    val prev = maxNumbers[entry.packageName] ?: 0
                    if (entry.number > prev) {
                        maxNumbers[entry.packageName] = entry.number
                    }
                }
            }

            val result = HashMap<String, Int>()
            for (pkg in seenNonOngoing) {
                val count = maxOf(nonSummaryCounts[pkg] ?: 0, maxNumbers[pkg] ?: 0)
                result[pkg] = if (count > 0) count else 1
            }
            return result
        }

        fun getNotificationCounts(): Map<String, Int> {
            val inst = instance
            if (inst != null) {
                try {
                    val active = inst.activeNotifications
                    if (active != null) {
                        val entries = active.map { sbn ->
                            val flags = sbn.notification.flags
                            val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                                (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
                            val isSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0
                            NotifSummaryEntry(
                                packageName = sbn.packageName ?: "",
                                number = sbn.notification.number,
                                isOngoing = isOngoing,
                                isGroupSummary = isSummary
                            )
                        }
                        val computed = computeBadgeCounts(entries)
                        cachedBadges.clear()
                        cachedBadges.putAll(computed)
                        return computed
                    }
                } catch (e: Exception) {}
            }
            return HashMap(cachedBadges)
        }

        fun getActiveControllers(c: Context): List<MediaController> {
            val inst = instance ?: return emptyList()
            return try {
                val mm = inst.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
                val cn = ComponentName(inst, MediaListenerService::class.java)
                mm?.getActiveSessions(cn) ?: emptyList()
            } catch (e: Exception) {
                emptyList()
            }
        }

        fun resumeActiveMedia(c: Context, preferredPkg: String? = null): Boolean {
            val controllers = getActiveControllers(c)
            if (controllers.isEmpty()) return false

            val now = SystemClock.uptimeMillis()
            val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY, 0)
            val up = KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY, 0)

            // If a preferred package is specified, try that controller first
            if (!preferredPkg.isNullOrBlank() && preferredPkg != "auto" && preferredPkg != "ask") {
                val match = controllers.find { it.packageName == preferredPkg }
                if (match != null) {
                    try {
                        match.transportControls.play()
                    } catch (e: Exception) {}
                    try {
                        match.dispatchMediaButtonEvent(down)
                        match.dispatchMediaButtonEvent(up)
                    } catch (e: Exception) {}
                    return true
                }
            }

            // Otherwise, trigger the top active media session
            for (ctrl in controllers) {
                try {
                    ctrl.transportControls.play()
                } catch (e: Exception) {}
                try {
                    ctrl.dispatchMediaButtonEvent(down)
                    ctrl.dispatchMediaButtonEvent(up)
                } catch (e: Exception) {}
                return true
            }
            return false
        }

        fun skipNext(c: Context): Boolean {
            val controllers = getActiveControllers(c)
            for (ctrl in controllers) {
                try {
                    ctrl.transportControls.skipToNext()
                    return true
                } catch (e: Exception) {}
            }
            return false
        }

        fun skipPrevious(c: Context): Boolean {
            val controllers = getActiveControllers(c)
            for (ctrl in controllers) {
                try {
                    ctrl.transportControls.skipToPrevious()
                    return true
                } catch (e: Exception) {}
            }
            return false
        }
    }

    private fun notifyBadgesChanged() {
        getNotificationCounts()
        onBadgesUpdated?.let { cb ->
            mainHandler.post { cb() }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        notifyBadgesChanged()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        notifyBadgesChanged()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        notifyBadgesChanged()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (instance == this) instance = null
        cachedBadges.clear()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance == this) instance = null
    }
}
