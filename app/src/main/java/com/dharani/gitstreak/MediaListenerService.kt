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

data class NotifSummaryEntry(
    val packageName: String,
    val number: Int,
    val isOngoing: Boolean,
    val isGroupSummary: Boolean,
    val extraHintCount: Int = 0,
    val key: String = ""
)

/**
 * Mirrors live notifications currently present in the Android notification tab:
 *   displayed[pkg] = activeSnapshotCounts[pkg]
 *
 * When notifications arrive in the notification shade, their exact unread count is shown
 * immediately. When cleared by the user (swipe / Clear All) or dismissed upon reading/opening
 * the message, the indicator clears immediately back to 0.
 */
class UnseenBadgeLedger {
    private val activeSnapshotCounts = HashMap<String, Int>()
    private val activeKeysByPkg = HashMap<String, MutableSet<String>>()
    private val ignoredActiveKeys = HashMap<String, MutableSet<String>>()

    @Synchronized
    fun snapshotCounts(): Map<String, Int> = HashMap(activeSnapshotCounts)

    @Synchronized
    fun onPostedKey(pkg: String, key: String) {
        if (pkg.isBlank() || key.isBlank()) return
        ignoredActiveKeys[pkg]?.let { ignored ->
            ignored.remove(key)
            if (ignored.isEmpty()) ignoredActiveKeys.remove(pkg)
        }
    }

    private fun computeActiveMap(entries: List<NotifSummaryEntry>): Pair<HashMap<String, Int>, HashMap<String, MutableSet<String>>> {
        val nonSummaryCounts = HashMap<String, Int>()
        val maxNumbers = HashMap<String, Int>()
        val keysMap = HashMap<String, MutableSet<String>>()

        for (entry in entries) {
            if (entry.isOngoing || entry.packageName.isBlank()) continue
            val pkg = entry.packageName
            val key = entry.key.ifBlank { "${pkg}#${entry.number}#${entry.isGroupSummary}" }

            // Skip keys the user explicitly cleared via QuickDial until they leave or update
            if (ignoredActiveKeys[pkg]?.contains(key) == true) continue

            keysMap.getOrPut(pkg) { mutableSetOf() }.add(key)

            if (!entry.isGroupSummary) {
                nonSummaryCounts[pkg] = (nonSummaryCounts[pkg] ?: 0) + 1
            }
            val hint = maxOf(entry.number, entry.extraHintCount)
            if (hint > (maxNumbers[pkg] ?: 0)) {
                maxNumbers[pkg] = hint
            }
        }

        val activeMap = HashMap<String, Int>()
        for (pkg in keysMap.keys) {
            activeMap[pkg] = maxOf(nonSummaryCounts[pkg] ?: 0, maxNumbers[pkg] ?: 0, 1)
        }
        return Pair(activeMap, keysMap)
    }

    @Synchronized
    fun syncActiveSnapshot(entries: List<NotifSummaryEntry>) {
        // Prune ignoredActiveKeys for keys no longer present in the shade
        val presentKeysByPkg = HashMap<String, HashSet<String>>()
        for (entry in entries) {
            if (!entry.isOngoing && entry.packageName.isNotBlank() && entry.key.isNotBlank()) {
                presentKeysByPkg.getOrPut(entry.packageName) { HashSet() }.add(entry.key)
            }
        }
        val iter = ignoredActiveKeys.entries.iterator()
        while (iter.hasNext()) {
            val (pkg, ignoredSet) = iter.next()
            val present = presentKeysByPkg[pkg]
            if (present == null) {
                iter.remove()
            } else {
                ignoredSet.retainAll(present)
                if (ignoredSet.isEmpty()) iter.remove()
            }
        }

        val (newActive, newKeys) = computeActiveMap(entries)
        activeSnapshotCounts.clear()
        activeSnapshotCounts.putAll(newActive)
        activeKeysByPkg.clear()
        activeKeysByPkg.putAll(newKeys)
    }

    @Synchronized
    fun onRemoved(pkg: String, key: String, reason: Int, remainingActiveEntries: List<NotifSummaryEntry>?) {
        if (pkg.isBlank()) return
        ignoredActiveKeys[pkg]?.let {
            it.remove(key)
            if (it.isEmpty()) ignoredActiveKeys.remove(pkg)
        }

        if (remainingActiveEntries != null) {
            syncActiveSnapshot(remainingActiveEntries)
        } else {
            activeKeysByPkg[pkg]?.remove(key)
            if (activeKeysByPkg[pkg].isNullOrEmpty()) {
                activeSnapshotCounts.remove(pkg)
                activeKeysByPkg.remove(pkg)
            } else {
                val cur = activeSnapshotCounts[pkg] ?: 0
                if (cur > 1) {
                    activeSnapshotCounts[pkg] = cur - 1
                } else {
                    activeSnapshotCounts.remove(pkg)
                }
            }
        }
    }

    @Synchronized
    fun clearPackage(pkg: String) {
        activeKeysByPkg[pkg]?.let { keys ->
            if (keys.isNotEmpty()) {
                ignoredActiveKeys[pkg] = keys.toMutableSet()
            }
        }
        activeSnapshotCounts.remove(pkg)
        activeKeysByPkg.remove(pkg)
    }

    @Synchronized
    fun clearAll() {
        for ((pkg, keys) in activeKeysByPkg) {
            if (keys.isNotEmpty()) {
                ignoredActiveKeys[pkg] = keys.toMutableSet()
            }
        }
        activeSnapshotCounts.clear()
        activeKeysByPkg.clear()
    }
}

class MediaListenerService : NotificationListenerService() {

    companion object {
        private const val LEGACY_PREF_BADGES = "qd_unseen_badges"

        var instance: MediaListenerService? = null
        val ledger = UnseenBadgeLedger()

        @Volatile
        var onBadgesUpdated: (() -> Unit)? = null
        private val mainHandler = Handler(Looper.getMainLooper())
        private val snapshotExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()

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
            val temp = UnseenBadgeLedger()
            temp.syncActiveSnapshot(entries)
            return temp.snapshotCounts()
        }

        private fun sbnToEntry(sbn: StatusBarNotification): NotifSummaryEntry {
            val notif = sbn.notification
            val flags = notif.flags
            val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
            val isSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0
            return NotifSummaryEntry(
                packageName = sbn.packageName ?: "",
                number = notif.number,
                isOngoing = isOngoing,
                isGroupSummary = isSummary,
                extraHintCount = if (isOngoing) 0 else extractExtraHintCount(notif.extras),
                key = sbn.key ?: "${sbn.packageName}#${sbn.id}#${sbn.tag ?: ""}"
            )
        }

        /** Returns the in-memory ledger counts immediately with zero Binder IPC. */
        fun getCachedNotificationCounts(): Map<String, Int> = ledger.snapshotCounts()

        /** Refreshes NotificationListener binding and active shade counts off the UI thread. */
        fun refreshActiveSnapshotAsync(c: Context) {
            val appCtx = c.applicationContext
            snapshotExecutor.execute {
                try {
                    MediaHelper.ensureNotificationListenerBound(appCtx)
                    val inst = instance ?: return@execute
                    val prev = ledger.snapshotCounts()
                    val active = inst.activeNotifications
                    if (active != null) {
                        ledger.syncActiveSnapshot(active.map { sbnToEntry(it) })
                        val next = ledger.snapshotCounts()
                        if (next != prev) {
                            onBadgesUpdated?.let { cb -> mainHandler.post { cb() } }
                        }
                    }
                } catch (e: Exception) {}
            }
        }

        fun getNotificationCounts(c: Context? = null): Map<String, Int> {
            val inst = instance
            if (inst != null) {
                try {
                    val active = inst.activeNotifications
                    if (active != null) {
                        ledger.syncActiveSnapshot(active.map { sbnToEntry(it) })
                    }
                } catch (e: Exception) {}
            }
            return ledger.snapshotCounts()
        }

        fun clearBadgeForPackage(c: Context, pkg: String) {
            ledger.clearPackage(pkg)
            onBadgesUpdated?.let { cb -> mainHandler.post { cb() } }
        }

        fun clearAllBadges(c: Context) {
            ledger.clearAll()
            onBadgesUpdated?.let { cb -> mainHandler.post { cb() } }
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

    private fun syncActiveAndNotify() {
        try {
            val active = activeNotifications
            if (active != null) {
                ledger.syncActiveSnapshot(active.map { sbnToEntry(it) })
            }
        } catch (e: Exception) {}
        onBadgesUpdated?.let { cb ->
            mainHandler.post { cb() }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        // Sweep any legacy banked counts from older versions so badges strictly mirror the shade
        try {
            applicationContext.getSharedPreferences(LEGACY_PREF_BADGES, Context.MODE_PRIVATE)
                .edit().clear().apply()
        } catch (e: Exception) {}
        syncActiveAndNotify()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn != null) {
            val entry = sbnToEntry(sbn)
            ledger.onPostedKey(entry.packageName, entry.key)
        }
        syncActiveAndNotify()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        if (sbn != null) {
            val entry = sbnToEntry(sbn)
            val remaining = try {
                activeNotifications?.map { sbnToEntry(it) }
            } catch (e: Exception) {
                null
            }
            ledger.onRemoved(entry.packageName, entry.key, reason, remaining)
            onBadgesUpdated?.let { cb -> mainHandler.post { cb() } }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (instance == this) instance = null
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance == this) instance = null
    }
}
