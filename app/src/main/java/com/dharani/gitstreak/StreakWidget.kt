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

                // Tactile light tick (clean mechanical click, no harsh shaking)
                try {
                    val vibrator = c.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                    if (vibrator != null && vibrator.hasVibrator()) {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                            vibrator.vibrate(android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_CLICK))
                        } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                            vibrator.vibrate(android.os.VibrationEffect.createOneShot(20, 80))
                        } else {
                            @Suppress("DEPRECATION")
                            vibrator.vibrate(20)
                        }
                    }
                } catch (e: Exception) {
                    // ignore
                }

                // Cancel any previous in-flight animation executor to prevent frame collisions
                try {
                    activeExecutor?.shutdownNow()
                    activeExecutor = null
                } catch (e: Exception) {}

                // Track rapid multi-taps (within 650ms between successive taps)
                val tapCount = if (now - lastTap in 1..650L) {
                    p.widgetTapCount + 1
                } else {
                    1
                }
                p.lastWidgetTapTime = now
                p.widgetTapCount = tapCount

                // Rapid 4 or more taps opens main application
                if (tapCount >= 4) {
                    p.widgetTapCount = 0
                    p.lastWidgetTapTime = 0L
                    try {
                        val appIntent = Intent(c, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        c.startActivity(appIntent)
                    } catch (e: Exception) {}
                    return
                }

                // Rapid 2 taps (Double tap): Skip to Next Track in music player
                if (tapCount == 2) {
                    val msg = MediaHelper.skipNext(c)
                    Toast.makeText(c, msg, Toast.LENGTH_SHORT).show()
                    p.actionIndex = 1
                    refresh(c, 21)
                    return
                }

                // Rapid 3 taps (Triple tap): Skip to Previous Track in music player
                if (tapCount == 3) {
                    val msg = MediaHelper.skipPrevious(c)
                    Toast.makeText(c, msg, Toast.LENGTH_SHORT).show()
                    p.actionIndex = 1
                    refresh(c, 21)
                    return
                }

                // Single tap (1st tap):
                // 1. Instantly play / resume the stopped song in Spotify or user's preferred music app
                val statusMsg = MediaHelper.resumePlayback(c)
                Toast.makeText(c, statusMsg, Toast.LENGTH_SHORT).show()

                // 2. Advance to lively rockstar / singing companion action with musical notes
                p.actionIndex = 1

                // Hold BroadcastReceiver process alive across animation with goAsync()
                val pendingResult = goAsync()
                val executor = java.util.concurrent.Executors.newSingleThreadScheduledExecutor()
                activeExecutor = executor

                // Frame 1: Immediate action start with singing notes
                refresh(c, 21)

                // Frame 2: Apex rhythm / high note
                executor.schedule({
                    refresh(c, 22)
                }, 180, java.util.concurrent.TimeUnit.MILLISECONDS)

                // Frame 3: Landing flourish / beat dip
                executor.schedule({
                    refresh(c, 23)
                }, 380, java.util.concurrent.TimeUnit.MILLISECONDS)

                // Frame 4: Grand finish pose
                executor.schedule({
                    refresh(c, 24)
                }, 580, java.util.concurrent.TimeUnit.MILLISECONDS)

                // Frame 0: Back to Idle Resting
                executor.schedule({
                    refresh(c, 0)
                    try { pendingResult.finish() } catch (e: Exception) {}
                    executor.shutdown()
                }, 2400, java.util.concurrent.TimeUnit.MILLISECONDS)

                // 3. Background commit sync & feedback toast
                Scheduler.refreshNow(c) { todayCount, streak ->
                    // Only display toast if user hasn't switched to another rapid tap flow
                    if (p.widgetTapCount <= 1) {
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

        private var activeExecutor: java.util.concurrent.ScheduledExecutorService? = null

        fun views(c: Context, animStage: Int = 0): RemoteViews {
            val p = Prefs(c)
            val v = RemoteViews(c.packageName, R.layout.widget)
            v.setImageViewBitmap(R.id.img, Renderer.render(c, p, animStage))

            // 1st tap: triggers lively animation & sync. Double/Triple tap: resumes music! 4+ taps: opens app!
            val tapPi = PendingIntent.getBroadcast(
                c, 0,
                Intent(c, StreakWidget::class.java).apply { action = ACTION_WIDGET_TAP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.img, tapPi)
            v.setOnClickPendingIntent(R.id.widget_root, tapPi)

            return v
        }

        fun refresh(c: Context, animStage: Int = 0) {
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, StreakWidget::class.java))
            for (id in ids) {
                m.updateAppWidget(id, views(c, animStage))
            }
        }
    }
}
