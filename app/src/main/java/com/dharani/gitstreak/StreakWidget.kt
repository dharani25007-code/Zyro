package com.dharani.gitstreak

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import android.widget.Toast

class StreakWidget : AppWidgetProvider() {

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            m.updateAppWidget(id, views(c))
        }
        Scheduler.start(c)
        Scheduler.refreshNow(c)
        ReminderManager.scheduleAlarms(c)
    }

    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, newOptions: Bundle) {
        m.updateAppWidget(id, views(c))
    }

    override fun onReceive(c: Context, intent: Intent) {
        super.onReceive(c, intent)
        val p = Prefs(c)
        when (intent.action) {
            ACTION_AUTO_REFRESH -> {
                Scheduler.refreshNow(c)
                Scheduler.scheduleAlarm(c)
                ReminderManager.checkAndRemind(c)
            }
            ACTION_WIDGET_TAP -> {
                val now = System.currentTimeMillis()
                val lastTap = p.lastWidgetTapTime

                // Tactile haptic feedback on character touch
                try {
                    val vibrator = c.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                    if (vibrator != null && vibrator.hasVibrator()) {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                            vibrator.vibrate(android.os.VibrationEffect.createOneShot(50, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                        } else {
                            @Suppress("DEPRECATION")
                            vibrator.vibrate(50)
                        }
                    }
                } catch (e: Exception) {
                    // ignore
                }

                if (now - lastTap in 1..2500L) {
                    // Double-tap: open app!
                    p.lastWidgetTapTime = 0L
                    val appIntent = Intent(c, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    c.startActivity(appIntent)
                } else {
                    // First tap: trigger lively bounce reaction & instant background refresh!
                    p.lastWidgetTapTime = now
                    refresh(c)

                    // Post multi-frame jump sequence so home-screen widget animates dynamically!
                    android.os.Handler(android.os.Looper.getMainLooper()).let { h ->
                        h.postDelayed({ refresh(c) }, 220L)
                        h.postDelayed({ refresh(c) }, 500L)
                        h.postDelayed({ refresh(c) }, 800L)
                    }

                    Toast.makeText(c, "🔄 Syncing latest commits from GitHub...", Toast.LENGTH_SHORT).show()
                    Scheduler.refreshNow(c) { todayCount, streak ->
                        val word = if (todayCount == 1) "commit" else "commits"
                        val msg = if (todayCount > 0) {
                            "🔥 Sync complete: $todayCount $word today! (Streak: ${streak}d)"
                        } else {
                            "⚡ Synced: No commits yet today. Cutoff is ${Renderer.fmt(p.hour, p.minute)}."
                        }
                        Toast.makeText(c, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_TAP = "com.dharani.gitstreak.ACTION_WIDGET_TAP"
        const val ACTION_AUTO_REFRESH = "com.dharani.gitstreak.ACTION_AUTO_REFRESH"

        fun views(c: Context): RemoteViews {
            val p = Prefs(c)
            val v = RemoteViews(c.packageName, R.layout.widget)
            v.setImageViewBitmap(R.id.img, Renderer.render(c, p))

            // 1st tap: shows commit stats toast & triggers background refresh. 2nd tap: opens app!
            val tapPi = PendingIntent.getBroadcast(
                c, 0,
                Intent(c, StreakWidget::class.java).apply { action = ACTION_WIDGET_TAP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.img, tapPi)

            return v
        }

        fun refresh(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, StreakWidget::class.java))
            for (id in ids) {
                m.updateAppWidget(id, views(c))
            }
        }
    }
}
