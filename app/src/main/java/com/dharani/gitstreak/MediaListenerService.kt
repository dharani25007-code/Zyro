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

data class NotifSummaryEntry(
    val packageName: String,
    val number: Int,
    val isOngoing: Boolean,
    val isGroupSummary: Boolean,
    val extraHintCount: Int = 0,
    val key: String = ""
)

/**
 * Combines live active shade counts with banked (swiped/cleared) unseen counts:
 *   displayed[pkg] = bankedCounts[pkg] + activeSnapshotCounts[pkg]
 *
 * Because activeSnapshotCounts is recomputed purely from activeNotifications on each sync,
 * process restarts and service rebinds never double-count active notifications.
 * Swiping/clearing the shade transfers the cleared delta into bankedCounts so the unseen
 * badge never disappears or resets until the user opens the app or clicks the notification.
 */
class UnseenBadgeLedger {
    private val bankedCounts = HashMap<String, Int>()
    private val activeSnapshotCounts = HashMap<String, Int>()
    private val activeKeysByPkg = HashMap<String, MutableSet<String>>()
    private val ignoredActiveKeys = HashMap<String, MutableSet<String>>()

    @Synchronized
    fun loadBankedMap(savedBanked: Map<String, Int>) {
        bankedCounts.clear()
        for ((pkg, cnt) in savedBanked) {
            if (pkg.isNotBlank() && cnt > 0) {
                bankedCounts[pkg] = cnt
            }
        }
    }

    @Synchronized
    fun snapshotBanked(): Map<String, Int> = HashMap(bankedCounts)

    @Synchronized
    fun snapshotCounts(): Map<String, Int> {
        val result = HashMap<String, Int>()
        val allPkgs = bankedCounts.keys + activeSnapshotCounts.keys
        for (pkg in allPkgs) {
            val total = (bankedCounts[pkg] ?: 0) + (activeSnapshotCounts[pkg] ?: 0)
            if (total > 0) {
                result[pkg] = total
            }
        }
        return result
    }

    private fun computeActiveMap(entries: List<NotifSummaryEntry>): Pair<HashMap<String, Int>, HashMap<String, MutableSet<String>>> {
        val nonSummaryCounts = HashMap<String, Int>()
        val maxNumbers = HashMap<String, Int>()
        val keysMap = HashMap<String, MutableSet<String>>()

        for (entry in entries) {
            if (entry.isOngoing || entry.packageName.isBlank()) continue
            val pkg = entry.packageName
            val key = entry.key.ifBlank { "${pkg}#${entry.number}#${entry.isGroupSummary}" }

            // Skip keys the user explicitly cleared via QuickDial until they leave the shade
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
        // Prune ignoredActiveKeys for keys no longer in the shade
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
        ignoredActiveKeys[pkg]?.remove(key)

        val prevBanked = bankedCounts[pkg] ?: 0
        val prevActive = activeSnapshotCounts[pkg] ?: 0
        val prevTotal = prevBanked + prevActive

        if (remainingActiveEntries != null) {
            val (newActiveMap, newKeysMap) = computeActiveMap(remainingActiveEntries)
            activeSnapshotCounts.clear()
            activeSnapshotCounts.putAll(newActiveMap)
            activeKeysByPkg.clear()
            activeKeysByPkg.putAll(newKeysMap)
        } else {
            activeKeysByPkg[pkg]?.remove(key)
            if (activeKeysByPkg[pkg].isNullOrEmpty()) {
                activeSnapshotCounts.remove(pkg)
            } else if (prevActive > 0) {
                activeSnapshotCounts[pkg] = (prevActive - 1).coerceAtLeast(0)
            }
        }

        val newActive = activeSnapshotCounts[pkg] ?: 0

        when (reason) {
            NotificationListenerService.REASON_CLICK -> {
                // User tapped the notification directly to open the app -> clear unseen badge
                bankedCounts.remove(pkg)
                activeKeysByPkg[pkg]?.let { keys ->
                    ignoredActiveKeys[pkg] = keys.toMutableSet()
                }
                activeSnapshotCounts.remove(pkg)
            }
            NotificationListenerService.REASON_CANCEL,
            NotificationListenerService.REASON_CANCEL_ALL -> {
                // User swiped/cleared from notification shade -> bank cleared count so it stays visible
                val newBanked = (prevTotal - newActive).coerceAtLeast(prevBanked)
                if (newBanked > 0) {
                    bankedCounts[pkg] = newBanked
                }
            }
            // Note: REASON_APP_CANCEL / REASON_APP_CANCEL_ALL do NOT clear bankedCounts,
            // preventing apps from wiping counts to 0 during background refreshes or >199 pruning.
        }
    }

    @Synchronized
    fun setExternalBadgeCount(pkg: String, count: Int) {
        if (pkg.isBlank() || count <= 0) return
        val active = activeSnapshotCounts[pkg] ?: 0
        val neededBanked = count - active
        if (neededBanked > (bankedCounts[pkg] ?: 0)) {
            bankedCounts[pkg] = neededBanked
        }
    }

    @Synchronized
    fun clearPackage(pkg: String) {
        bankedCounts.remove(pkg)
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
        bankedCounts.clear()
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

    private var badgeReceiver: BroadcastReceiver? = null

    companion object {
        private const val PREF_BADGES = "qd_unseen_badges"
        private const val KEY_BANKED_V2 = "banked_counts_v2"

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
            temp.syncActiveSnapshot(entries)
            return temp.snapshotCounts()
        }

        @Synchronized
        private fun ensureLoaded(c: Context) {
            if (loadedFromDisk) return
            loadedFromDisk = true
            try {
                val sp = c.applicationContext.getSharedPreferences(PREF_BADGES, Context.MODE_PRIVATE)
                val raw = sp.getString(KEY_BANKED_V2, null) ?: return
                val map = HashMap<String, Int>()
                for (line in raw.split('\n')) {
                    val parts = line.split('\t')
                    if (parts.size == 2) {
                        val pkg = parts[0]
                        val cnt = parts[1].toIntOrNull() ?: 0
                        if (pkg.isNotBlank() && cnt > 0) map[pkg] = cnt
                    }
                }
                ledger.loadBankedMap(map)
            } catch (e: Exception) {}
        }

        private fun persistBanked(c: Context) {
            try {
                val sp = c.applicationContext.getSharedPreferences(PREF_BADGES, Context.MODE_PRIVATE)
                val snap = ledger.snapshotBanked()
                val raw = snap.entries.joinToString("\n") { "${it.key}\t${it.value}" }
                sp.edit().putString(KEY_BANKED_V2, raw).apply()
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
                        ledger.syncActiveSnapshot(active.map { sbnToEntry(it) })
                    }
                } catch (e: Exception) {}
            }
            return ledger.snapshotCounts()
        }

        fun clearBadgeForPackage(c: Context, pkg: String) {
            ensureLoaded(c)
            ledger.clearPackage(pkg)
            persistBanked(c)
            onBadgesUpdated?.let { cb -> mainHandler.post { cb() } }
        }

        fun clearAllBadges(c: Context) {
            ensureLoaded(c)
            ledger.clearAll()
            persistBanked(c)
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
        ensureLoaded(this)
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
                if (count > 0) {
                    ensureLoaded(context)
                    ledger.setExternalBadgeCount(pkg, count)
                    persistBanked(context)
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
        syncActiveAndNotify()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        if (sbn != null) {
            ensureLoaded(this)
            val entry = sbnToEntry(sbn)
            val remaining = try {
                activeNotifications?.map { sbnToEntry(it) }
            } catch (e: Exception) {
                null
            }
            ledger.onRemoved(entry.packageName, entry.key, reason, remaining)
            persistBanked(this)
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
