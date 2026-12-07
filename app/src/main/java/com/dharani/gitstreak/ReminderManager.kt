package com.dharani.gitstreak

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object ReminderManager {
    const val CHANNEL_ID = "gitstreak_reminders_v3"
    private const val NOTIFICATION_ID = 2026

    fun createChannel(c: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Streak Deadline Alerts"
            val description = "Critical alerts & alarms before your daily commit deadline"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                this.description = description
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400)
                enableLights(true)
                lightColor = 0xFFFF7A00.toInt()
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val audioAttributes = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .build()
                setSound(soundUri, audioAttributes)
            }
            val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    /**
     * Schedules reliable alarms targeted at your daily commit cutoff.
     * Uses setExactAndAllowWhileIdle so it wakes the device even in Android Doze mode.
     */
    fun scheduleAlarms(c: Context) {
        val p = Prefs(c)
        val am = c.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        // Compute deadline for today
        val now = LocalDateTime.now()
        val today = LocalDate.now()
        var deadline = today.atTime(p.hour, p.minute)

        // If today's deadline has already passed, schedule for tomorrow
        if (now.isAfter(deadline)) {
            deadline = today.plusDays(1).atTime(p.hour, p.minute)
        }

        val deadlineEpochMs = deadline.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        // Reminder offsets: 2 hours, 1 hour, 30m, 15m, 5m, 2m, and 0m (cutoff)
        val offsetsMinutes = listOf(120L, 60L, 30L, 15L, 5L, 2L, 0L)

        for ((idx, offset) in offsetsMinutes.withIndex()) {
            val triggerTimeMs = deadlineEpochMs - (offset * 60 * 1000L)
            if (triggerTimeMs > System.currentTimeMillis()) {
                val intent = Intent(c, ReminderReceiver::class.java).apply {
                    action = ReminderReceiver.ACTION_DEADLINE_REMINDER
                    putExtra(ReminderReceiver.EXTRA_MINS_LEFT, offset.toInt())
                }
                val pi = PendingIntent.getBroadcast(
                    c, 1000 + idx, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        if (am.canScheduleExactAlarms()) {
                            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTimeMs, pi)
                        } else {
                            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTimeMs, pi)
                        }
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTimeMs, pi)
                    } else {
                        am.set(AlarmManager.RTC_WAKEUP, triggerTimeMs, pi)
                    }
                } catch (e: Exception) {
                    try {
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTimeMs, pi)
                    } catch (e2: Exception) {
                        // ignore
                    }
                }
            }
        }
    }

    /**
     * Evaluates commit state and sends a high-priority alert if cutoff is approaching.
     */
    @SuppressLint("MissingPermission")
    fun checkAndRemind(c: Context, isTest: Boolean = false) {
        val p = Prefs(c)
        createChannel(c)

        if (Build.VERSION.SDK_INT >= 33 &&
            c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        val st = Streak.compute(p)
        val now = System.currentTimeMillis()

        if (!isTest) {
            // Already committed today? No reminder needed!
            if (st.done || st.todayCommits > 0) return

            // Within urgency window: from 150 minutes down to cutoff (or 5 min past)
            if (st.minsLeft !in -5..150) return

            // Dynamic debounce: if less than 15m, notify every 4m; else every 15m
            val debounceMs = if (st.minsLeft <= 15) 4 * 60_000L else 15 * 60_000L
            if (now - p.lastNotify < debounceMs) return
        }

        val resolvedMascot = Renderer.resolveMascotId(p.mascot)
        val charDef = Renderer.CHARACTERS.find { it.id == resolvedMascot } ?: Renderer.CHARACTERS[0]
        val companionName = charDef.name.substringAfter(" ").trim()
        val leftStr = when {
            st.minsLeft <= 0 -> "0 mins"
            st.minsLeft >= 60 -> "${st.minsLeft / 60}h ${st.minsLeft % 60}m"
            else -> "${st.minsLeft} mins"
        }

        val title = if (isTest) {
            "🔔 $companionName: Test Alert Working!"
        } else if (st.minsLeft <= 0) {
            "🚨 $companionName: DEADLINE NOW!"
        } else {
            "⚠️ $companionName Alert: $leftStr Left!"
        }

        val message = if (isTest) {
            "Your companion is active! You will get heads-up alerts before your ${Renderer.fmt(p.hour, p.minute)} cutoff."
        } else if (st.minsLeft <= 0) {
            "Cutoff time ${Renderer.fmt(p.hour, p.minute)} reached! Push your commit right now to keep your streak!"
        } else if (st.streak > 0) {
            "Your ${st.streak}-day streak ends at ${Renderer.fmt(p.hour, p.minute)}! Push a commit now to save it."
        } else {
            "Daily goal cutoff is ${Renderer.fmt(p.hour, p.minute)}! Make a commit today to start your streak."
        }

        val openAppIntent = Intent(c, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            c, 0, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIconBmp = if (charDef.resId != 0) {
            try { BitmapFactory.decodeResource(c.resources, charDef.resId) } catch (e: Exception) { null }
        } else null

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val builder = NotificationCompat.Builder(c, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setSound(soundUri)
            .setVibrate(longArrayOf(0, 350, 180, 350))
            .setContentIntent(contentPi)

        if (largeIconBmp != null) {
            builder.setLargeIcon(largeIconBmp)
        }

        try {
            NotificationManagerCompat.from(c).notify(NOTIFICATION_ID, builder.build())
            p.lastNotify = now
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

