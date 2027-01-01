package com.dharani.gitstreak

import android.content.Context

class Prefs(c: Context) {
    private val p = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    var user: String
        get() = p.getString("user", "") ?: ""
        set(v) = p.edit().putString("user", v).apply()

    var token: String
        get() {
            val raw = p.getString("token", "") ?: ""
            if (raw.isBlank()) return ""
            if (TokenCrypto.isEncryptedFormat(raw)) {
                return TokenCrypto.decrypt(raw) ?: ""
            }
            // Migrate legacy unencrypted token once in place; never retain plaintext if Keystore fails
            val encrypted = TokenCrypto.encrypt(raw)
            if (encrypted != null) {
                p.edit().putString("token", encrypted).apply()
                return raw
            }
            p.edit().remove("token").apply()
            return ""
        }
        set(v) {
            if (v.isBlank()) {
                p.edit().remove("token").apply()
            } else {
                val encrypted = TokenCrypto.encrypt(v)
                    ?: throw IllegalStateException("Unable to encrypt token with AndroidKeyStore")
                p.edit().putString("token", encrypted).apply()
            }
        }

    var hour: Int
        get() = p.getInt("hour", 22)
        set(v) = p.edit().putInt("hour", v).apply()

    var minute: Int
        get() = p.getInt("minute", 0)
        set(v) = p.edit().putInt("minute", v).apply()

    var theme: String
        get() = p.getString("theme", "github") ?: "github"
        set(v) = p.edit().putString("theme", v).apply()

    var custom: String
        get() = p.getString("custom", "#2ea043") ?: "#2ea043"
        set(v) = p.edit().putString("custom", v).apply()

    var mascot: String
        get() = p.getString("mascot", "fox_coding") ?: "fox_coding"
        set(v) = p.edit().putString("mascot", v).apply()

    var cache: String
        get() = p.getString("cache", "") ?: ""
        set(v) = p.edit().putString("cache", v).apply()

    var cacheUser: String
        get() = p.getString("cacheUser", "") ?: ""
        set(v) = p.edit().putString("cacheUser", v).apply()

    var lastRenderDate: String
        get() = p.getString("lastRenderDate", "") ?: ""
        set(v) = p.edit().putString("lastRenderDate", v).apply()

    var totalContributions: Int
        get() = p.getInt("totalContribs", 0)
        set(v) = p.edit().putInt("totalContribs", v).apply()

    var longestStreak: Int
        get() = p.getInt("longestStreak", 0)
        set(v) = p.edit().putInt("longestStreak", v).apply()

    var lastSync: Long
        get() = p.getLong("lastSync", 0L)
        set(v) = p.edit().putLong("lastSync", v).apply()

    var lastNotify: Long
        get() = p.getLong("lastNotify", 0L)
        set(v) = p.edit().putLong("lastNotify", v).apply()

    var inspectedDayOffset: Int
        get() = p.getInt("inspectOffset", 0)
        set(v) = p.edit().putInt("inspectOffset", v).apply()

    var lastWidgetTapTime: Long
        get() = p.getLong("lastWidgetTap", 0L)
        set(v) = p.edit().putLong("lastWidgetTap", v).apply()

    var widgetTapCount: Int
        get() = p.getInt("widgetTapCount", 0)
        set(v) = p.edit().putInt("widgetTapCount", v).apply()

    var actionIndex: Int
        get() = p.getInt("actionIndex", 0)
        set(v) = p.edit().putInt("actionIndex", v).apply()

    var quickDialCount: Int
        get() = p.getInt("qd_count", DEFAULT_QUICK_DIAL_COUNT).coerceIn(MIN_QUICK_DIAL_COUNT, MAX_QUICK_DIAL_COUNT)
        set(v) = p.edit().putInt("qd_count", v.coerceIn(MIN_QUICK_DIAL_COUNT, MAX_QUICK_DIAL_COUNT)).apply()

    var dialRotationDeg: Float
        get() = p.getFloat("qd_rotation_deg", 0f)
        set(v) = p.edit().putFloat("qd_rotation_deg", v).apply()

    fun getQuickDialSlot(slotIndex: Int): String {
        val def = defaultSlotKey(slotIndex)
        val saved = p.getString("qd_slot_$slotIndex", null)
        if (saved.isNullOrBlank() || saved == "settings") {
            return def
        }
        return saved
    }

    fun setQuickDialSlot(slotIndex: Int, pkgOrKey: String) {
        p.edit().putString("qd_slot_$slotIndex", pkgOrKey).apply()
    }

    companion object {
        const val MIN_QUICK_DIAL_COUNT = 1
        const val MAX_QUICK_DIAL_COUNT = 24
        const val DEFAULT_QUICK_DIAL_COUNT = 16

        val DEFAULT_SLOT_KEYS = listOf(
            "music",
            "whatsapp",
            "youtube",
            "chatgpt",
            "claude",
            "chrome",
            "camera",
            "gallery",
            "github",
            "instagram",
            "gmail",
            "maps",
            "phone",
            "messages",
            "calendar",
            "clock",
            "playstore",
            "calculator",
            "drive",
            "notes",
            "telegram",
            "reddit",
            "netflix",
            "files"
        )

        fun defaultSlotKey(slotIndex: Int): String {
            return DEFAULT_SLOT_KEYS.getOrElse(slotIndex) { "chrome" }
        }
    }
}
