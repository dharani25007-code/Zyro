package com.dharani.gitstreak

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Build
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
    val extraHintCount: Int = 0,
    val key: String = ""
)

/**
 * Tracks live AND persistent unseen notification counts per app package.
 * Swiping/clearing notifications from the shade preserves the unseen badge count
 * until the user opens the app (via QuickDial, notification click, or app clear-all).
 */
class UnseenBadgeLedger {
    private val counts = HashMap<String, Int>()
    private val seenKeys = HashMap<String, MutableSet<String>>()

    @Synchronized
    fun loadFromMap(savedCounts: Map<String, Int>, savedKeys: Map<String, Set<String>>) {
        counts.clear()
        counts.putAll(savedCounts.filterValues { it > 0 })
        seenKeys.clear()
        for ((pkg, keys) in savedKeys) {
            seenKeys[pkg] = keys.toMutableSet()
        }
    }

    @Synchronized
    fun snapshotCounts(): Map<String, Int> = HashMap(counts)

    @Synchronized
    fun snapshotKeys(): Map<String, Set<String>> = seenKeys.mapValues { it.value.toSet() }

    @Synchronized
    fun recordActiveEntries(entries: List<NotifSummaryEntry>) {
        // Compute per-package live snapshot totals first
        val liveNonSummary = HashMap<String, Int>()
        val liveBestHint = HashMap<String, Int>()

        for (entry in entries) {
            if (entry.isOngoing || entry.packageName.isBlank()) continue
            val pkg = entry.packageName
            val key = entry.key.ifBlank { "${pkg}#${entry.number}#${entry.isGroupSummary}" }
            val pkgKeys = seenKeys.getOrPut(pkg) { mutableSetOf() }
            val isNewKey = pkgKeys.add(key)

            if (isNewKey && !entry.isGroupSummary) {
                counts[pkg] = (counts[pkg] ?: 0) + 1
            }

            if (!entry.isGroupSummary) {
                liveNonSummary[pkg] = (liveNonSummary[pkg] ?: 0) + 1
            }
            val hint = maxOf(entry.number, entry.extraHintCount)
            if (hint > (liveBestHint[pkg] ?: 0)) {
                liveBestHint[pkg] = hint
            }
        }

        // Raise stored unseen count if active snapshot or explicit count is higher
        val allLivePkgs = liveNonSummary.keys + liveBestHint.keys
        for (pkg in allLivePkgs) {
            val activeBest = maxOf(liveNonSummary[pkg] ?: 0, liveBestHint[pkg] ?: 0, 1)
            val current = counts[pkg] ?: 0
            if (activeBest > current) {
                counts[pkg] = activeBest
            }
        }
    }

    @Synchronized
    fun onRemoved(pkg: String, key: String, reason: Int) {
        if (pkg.isBlank()) return
        // Always release the key so future alerts with the same notification id/tag increment again
        seenKeys[pkg]?.remove(key)

        // Clear the badge ONLY if user clicked the notification or app cleared all its own alerts
        val shouldClear = (reason == NotificationListenerService.REASON_CLICK) ||
            (reason == NotificationListenerService.REASON_APP_CANCEL_ALL)
        if (shouldClear) {
            counts.remove(pkg)
            seenKeys.remove(pkg)
        }
        // NOTE: REASON_CANCEL (2) and REASON_CANCEL_ALL (3) happen when user swipes or clears shade;
        // intentionally keep `counts[pkg]` intact so unseen badge remains visible on QuickDial!
    }

    @Synchronized
    fun setExternalBadgeCount(pkg: String, count: Int) {
        if (pkg.isBlank()) return
        if (count <= 0) {
            counts.remove(pkg)
            seenKeys.remove(pkg)
        } else if (count > (counts[pkg] ?: 0)) {
            counts[pkg] = count
        }
    }

    @Synchronized
    fun clearPackage(pkg: String) {
        counts.remove(pkg)
        seenKeys.remove(pkg)
    }

    @Synchronized
    fun clearAll() {
        counts.clear()
        seenKeys.clear()
    }
}

class MediaListenerService : NotificationListenerService() {

    private var badgeReceiver: BroadcastReceiver? = null

    companion object {
        private const val PREF_BADGES = "qd_unseen_badges"
        private const val KEY_COUNTS = "counts_serialized"

        var instance: MediaListenerService? = null
        val ledger = UnseenBadgeLedger()
        @Volatile
        private var loadedFromDisk = false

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
            val temp = UnseenBadgeLedger()
            temp.recordActiveEntries(entries)
            return temp.snapshotCounts()
        }

        @Synchronized
        private fun ensureLoaded(c: Context) {
            if (loadedFromDisk) return
            loadedFromDisk = true
            try {
                val sp = c.applicationContext.getSharedPreferences(PREF_BADGES, Context.MODE_PRIVATE)
                val raw = sp.getString(KEY_COUNTS, null) ?: return
                val map = HashMap<String, Int>()
                for (line in raw.split('\n')) {
                    val parts = line.split('\t')
                    if (parts.size == 2) {
                        val pkg = parts[0]
                        val cnt = parts[1].toIntOrNull() ?: 0
                        if (pkg.isNotBlank() && cnt > 0) map[pkg] = cnt
                    }
                }
                ledger.loadFromMap(map, emptyMap())
            } catch (e: Exception) {}
        }

        private fun persistCounts(c: Context) {
            try {
                val sp = c.applicationContext.getSharedPreferences(PREF_BADGES, Context.MODE_PRIVATE)
                val snap = ledger.snapshotCounts()
                val raw = snap.entries.joinToString("\n") { "${it.key}\t${it.value}" }
                sp.edit().putString(KEY_COUNTS, raw).apply()
            } catch (e: Exception) {}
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

        fun getNotificationCounts(c: Context? = null): Map<String, Int> {
            val ctx = c ?: instance
            if (ctx != null) {
                ensureLoaded(ctx)
            }
            val inst = instance
            if (inst != null) {
                try {
                    val active = inst.activeNotifications
                    if (active != null) {
                        ledger.recordActiveEntries(active.map { sbnToEntry(it) })
                        persistCounts(inst)
                    }
                } catch (e: Exception) {}
            }
            return ledger.snapshotCounts()
        }

        fun clearBadgeForPackage(c: Context, pkg: String) {
            ensureLoaded(c)
            ledger.clearPackage(pkg)
            persistCounts(c)
            onBadgesUpdated?.let { cb -> mainHandler.post { cb() } }
        }

        fun clearAllBadges(c: Context) {
            ensureLoaded(c)
            ledger.clearAll()
            persistCounts(c)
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

    private fun syncActiveAndNotify() {
        ensureLoaded(this)
        try {
            val active = activeNotifications
            if (active != null) {
                ledger.recordActiveEntries(active.map { sbnToEntry(it) })
                persistCounts(this)
            }
        } catch (e: Exception) {}
        onBadgesUpdated?.let { cb ->
            mainHandler.post { cb() }
        }
    }

    private fun registerBadgeBroadcastReceiver() {
        if (badgeReceiver != null) return
        val filter = IntentFilter().apply {
            addAction("android.intent.action.BADGE_COUNT_UPDATE")
            addAction("com.sonyericsson.home.action.UPDATE_BADGE")
            addAction("com.htc.launcher.action.UPDATE_SHORTCUT")
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val pkg = intent.getStringExtra("badge_count_package_name")
                    ?: intent.getStringExtra("com.sonyericsson.home.intent.extra.badge.PACKAGE_NAME")
                    ?: return
                val count = when {
                    intent.hasExtra("badge_count") -> intent.getIntExtra("badge_count", -1)
                    intent.hasExtra("com.sonyericsson.home.intent.extra.badge.MESSAGE") -> {
                        intent.getStringExtra("com.sonyericsson.home.intent.extra.badge.MESSAGE")?.toIntOrNull() ?: -1
                    }
                    intent.hasExtra("count") -> intent.getIntExtra("count", -1)
                    else -> -1
                }
                if (count >= 0) {
                    ensureLoaded(context)
                    ledger.setExternalBadgeCount(pkg, count)
                    persistCounts(context)
                    onBadgesUpdated?.let { cb -> mainHandler.post { cb() } }
                }
            }
        }
        badgeReceiver = receiver
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(receiver, filter)
            }
        } catch (e: Exception) {}
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        ensureLoaded(this)
        registerBadgeBroadcastReceiver()
        syncActiveAndNotify()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn != null) {
            ensureLoaded(this)
            ledger.recordActiveEntries(listOf(sbnToEntry(sbn)))
            persistCounts(this)
        }
        syncActiveAndNotify()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        if (sbn != null) {
            ensureLoaded(this)
            val entry = sbnToEntry(sbn)
            ledger.onRemoved(entry.packageName, entry.key, reason)
            persistCounts(this)
            onBadgesUpdated?.let { cb -> mainHandler.post { cb() } }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (instance == this) instance = null
    }

    override fun onDestroy() {
        super.onDestroy()
        badgeReceiver?.let {
            try { unregisterReceiver(it) } catch (e: Exception) {}
        }
        badgeReceiver = null
        if (instance == this) instance = null
    }
}
