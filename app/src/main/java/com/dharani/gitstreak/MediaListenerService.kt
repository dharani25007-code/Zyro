package com.dharani.gitstreak

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Bundle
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
    val isGroupSummary: Boolean,
    val extraHintCount: Int = 0
)

class MediaListenerService : NotificationListenerService() {

    companion object {
        var instance: MediaListenerService? = null
        private val cachedBadges = ConcurrentHashMap<String, Int>()
        @Volatile
        var onBadgesUpdated: (() -> Unit)? = null
        private val mainHandler = Handler(Looper.getMainLooper())

        private val COUNT_REGEX = Regex(
            """\b(\d{1,4})\s+(?:new\s+)?(?:messages?|msgs?|snaps?|notifications?|notifs?|unread|chats?|emails?|mails?|alerts?|updates?)\b""",
            RegexOption.IGNORE_CASE
        )

        fun isConnected(): Boolean = instance != null

        fun parseExplicitCountFromTexts(vararg texts: String?): Int {
            var best = 0
            for (text in texts) {
                if (text.isNullOrBlank()) continue
                for (match in COUNT_REGEX.findAll(text)) {
                    val value = match.groupValues.getOrNull(1)?.toIntOrNull() ?: 0
                    if (value in 1..9999 && value > best) {
                        best = value
                    }
                }
            }
            return best
        }

        private fun extractExtraHintCount(extras: Bundle?): Int {
            if (extras == null) return 0
            var best = 0

            val intKeys = listOf("android.badgeCount", "badge_count", "message_count", "unread_count")
            for (k in intKeys) {
                val v = try { extras.getInt(k, 0) } catch (e: Exception) { 0 }
                if (v in 1..9999 && v > best) best = v
            }

            try {
                @Suppress("DEPRECATION")
                val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
                if (messages != null && messages.size > best) {
                    best = messages.size
                }
            } catch (e: Exception) {}

            try {
                val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
                if (lines != null && lines.size > best) {
                    best = lines.size
                }
            } catch (e: Exception) {}

            val parsed = parseExplicitCountFromTexts(
                extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
                extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
                extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
                extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
                extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()
            )
            if (parsed > best) best = parsed

            return best
        }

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
                val entryBest = maxOf(entry.number, entry.extraHintCount)
                if (entryBest > 0) {
                    val prev = maxNumbers[entry.packageName] ?: 0
                    if (entryBest > prev) {
                        maxNumbers[entry.packageName] = entryBest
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
                            val notif = sbn.notification
                            val flags = notif.flags
                            val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                                (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
                            val isSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0
                            NotifSummaryEntry(
                                packageName = sbn.packageName ?: "",
                                number = notif.number,
                                isOngoing = isOngoing,
                                isGroupSummary = isSummary,
                                extraHintCount = if (isOngoing) 0 else extractExtraHintCount(notif.extras)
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
