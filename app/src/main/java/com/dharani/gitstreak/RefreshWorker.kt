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
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.*
import java.util.concurrent.TimeUnit

object Scheduler {
    fun start(c: Context) {
        val wm = WorkManager.getInstance(c)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val periodicReq = PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        // KEEP ensures the 15-min background cycle is not repeatedly cancelled/reset
        wm.enqueueUniquePeriodicWork("streak", ExistingPeriodicWorkPolicy.KEEP, periodicReq)

        // Schedule repeating AlarmManager fallback for OEM battery optimization persistence
        scheduleAlarm(c)
    }

    fun scheduleAlarm(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(c, StreakWidget::class.java).apply {
            action = StreakWidget.ACTION_AUTO_REFRESH
        }
        val pi = PendingIntent.getBroadcast(
            c, 888, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + 15 * 60 * 1000L,
            15 * 60 * 1000L,
            pi
        )
    }

    /** Triggers an immediate asynchronous background sync from GitHub. */
    fun refreshNow(c: Context) {
        Thread {
            val p = Prefs(c)
            if (p.user.isBlank() && p.token.isBlank()) return@Thread
            val res = if (p.token.isNotBlank()) {
                GitHubApi.fetchWithToken(p.token, p.user.ifBlank { null }) ?: GitHubApi.fetchPublic(p.user)
            } else {
                GitHubApi.fetchPublic(p.user)
            }
            if (res != null) {
                p.cache = Streak.encode(res.data, res.counts)
                if (res.totalContributions != null) p.totalContributions = res.totalContributions
                p.lastSync = System.currentTimeMillis()
                StreakWidget.refresh(c)
            }
        }.start()
    }
}

class RefreshWorker(c: Context, w: WorkerParameters) : Worker(c, w) {
    override fun doWork(): Result {
        val ctx = applicationContext
        val p = Prefs(ctx)
        if (p.user.isBlank() && p.token.isBlank()) return Result.success()

        val res = if (p.token.isNotBlank()) {
            GitHubApi.fetchWithToken(p.token, p.user.ifBlank { null }) ?: GitHubApi.fetchPublic(p.user)
        } else {
            GitHubApi.fetchPublic(p.user)
        }

        if (res != null) {
            p.cache = Streak.encode(res.data, res.counts)
            if (res.username != null && p.user.isBlank()) p.user = res.username
            if (res.totalContributions != null) p.totalContributions = res.totalContributions
            p.lastSync = System.currentTimeMillis()
        }

        StreakWidget.refresh(ctx)
        remind(ctx, p)
        return Result.success()
    }

    @SuppressLint("MissingPermission")
    private fun remind(c: Context, p: Prefs) {
        val st = Streak.compute(p)
        val now = System.currentTimeMillis()
        if (st.done || st.minsLeft !in 0..120 || now - p.lastNotify < 40 * 60_000L) return
        if (Build.VERSION.SDK_INT >= 33 &&
            c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        if (Build.VERSION.SDK_INT >= 26) {
            c.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel("streak", "Streak reminders", NotificationManager.IMPORTANCE_HIGH))
        }
        val left = if (st.minsLeft >= 60) "${st.minsLeft / 60}h ${st.minsLeft % 60}m" else "${st.minsLeft} min"
        val text = if (st.streak > 0) "$left left to keep your ${st.streak}-day streak. Commit now!" else "$left left. Make a commit to start a streak!"
        val n = NotificationCompat.Builder(c, "streak")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Don't lose your streak")
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(android.app.PendingIntent.getActivity(c, 1, android.content.Intent(c, MainActivity::class.java), android.app.PendingIntent.FLAG_IMMUTABLE))
            .build()
        NotificationManagerCompat.from(c).notify(1, n)
        p.lastNotify = now
    }
}
