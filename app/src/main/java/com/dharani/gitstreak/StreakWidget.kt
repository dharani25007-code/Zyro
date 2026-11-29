package com.dharani.gitstreak

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.RemoteViews
import android.widget.Toast
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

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
            ACTION_WIDGET_TAP, ACTION_CHARACTER_TAP -> {
                val now = System.currentTimeMillis()
                val lastTap = p.lastWidgetTapTime
                val isCharTap = (intent.action == ACTION_CHARACTER_TAP)

                // 1. Tactile haptic feedback tick
                try {
                    val vibrator = c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    if (vibrator != null && vibrator.hasVibrator()) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            vibrator.vibrate(VibrationEffect.createOneShot(20, 80))
                        } else {
                            @Suppress("DEPRECATION")
                            vibrator.vibrate(20)
                        }
                    }
                } catch (e: Exception) {}

                // Cancel any previous in-flight animation executor to prevent collisions
                try {
                    activeExecutor?.shutdownNow()
                    activeExecutor = null
                } catch (e: Exception) {}

                // Track rapid multi-taps within 650ms window
                val tapCount = if (now - lastTap in 1..650L) {
                    p.widgetTapCount + 1
                } else {
                    1
                }
                p.lastWidgetTapTime = now
                p.widgetTapCount = tapCount

                // =====================================================================
                // DOUBLE TAP (2+ rapid taps):
                // IMMEDIATELY OPEN GITSTREAK APP (MainActivity)
                // (User requirement: "if i doubble tap na gitstrick sapp want to open not which app is playing music")
                // =====================================================================
                if (tapCount >= 2) {
                    p.widgetTapCount = 0
                    p.lastWidgetTapTime = 0L
                    try {
                        val appIntent = Intent(c, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }
                        c.startActivity(appIntent)
                    } catch (e: Exception) {}
                    return
                }

                // =====================================================================
                // SINGLE TAP:
                // 1. Play / resume the stopped track in Spotify or preferred music app (Background only)
                // (User requirement: "if single tap na music want to play")
                // =====================================================================
                val statusMsg = MediaHelper.resumePlayback(c)

                // 2. If Character was tapped: Advance action and execute animated reaction!
                // (User requirement: "and if tap in the charactor na i want do somethings")
                if (isCharTap) {
                    // Cycle companion action: 0 -> 1 -> 2 -> 3 -> 4 -> 0
                    p.actionIndex = (p.actionIndex + 1) % 5
                    val actionName = when (p.actionIndex) {
                        0 -> "💃 Dance Party Break!"
                        1 -> "🎤 Rockstar Melody!"
                        2 -> "⚡ Turbo Coding 140 WPM!"
                        3 -> "🚀 Super Spring Leap!"
                        4 -> "☕ Coffee Energy Boost!"
                        else -> "✨ Action!"
                    }
                    val mascotId = Renderer.resolveMascotId(p.mascot)
                    val mascotName = Renderer.CHARACTERS.find { it.id == mascotId }?.name ?: "Companion"
                    Toast.makeText(c, "$mascotName: $actionName\n$statusMsg", Toast.LENGTH_SHORT).show()
                } else {
                    // Tapped on card / streak / graph area:
                    Toast.makeText(c, "$statusMsg\n(Double-tap to open GitStreak)", Toast.LENGTH_SHORT).show()
                }

                // 3. Execute 4-frame animated sequence on the home screen
                val pendingResult = goAsync()
                val executor = Executors.newSingleThreadScheduledExecutor()
                activeExecutor = executor

                // Frame 1: Immediate action start
                refresh(c, 1)

                // Frame 2: Apex rhythm / high note / leap height
                executor.schedule({
                    refresh(c, 2)
                }, 180, TimeUnit.MILLISECONDS)

                // Frame 3: Landing flourish / beat dip
                executor.schedule({
                    refresh(c, 3)
                }, 380, TimeUnit.MILLISECONDS)

                // Frame 4: Grand finish pose
                executor.schedule({
                    refresh(c, 4)
                }, 580, TimeUnit.MILLISECONDS)

                // Frame 0: Back to Idle Resting
                executor.schedule({
                    refresh(c, 0)
                    try { pendingResult.finish() } catch (e: Exception) {}
                    executor.shutdown()
                }, 2400, TimeUnit.MILLISECONDS)

                // 4. Background commit sync & streak confirmation
                Scheduler.refreshNow(c) { todayCount, streak ->
                    if (p.widgetTapCount <= 1 && !isCharTap) {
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
        const val ACTION_CHARACTER_TAP = "com.dharani.gitstreak.ACTION_CHARACTER_TAP"
        const val ACTION_AUTO_REFRESH = "com.dharani.gitstreak.ACTION_AUTO_REFRESH"

        private var activeExecutor: ScheduledExecutorService? = null

        fun views(c: Context, animStage: Int = 0): RemoteViews {
            val p = Prefs(c)
            val v = RemoteViews(c.packageName, R.layout.widget)
            v.setImageViewBitmap(R.id.img, Renderer.render(c, p, animStage))

            // Dedicated Character Tap Target (Left 42%): Triggers character reactions, action cycling & animation!
            val charTapPi = PendingIntent.getBroadcast(
                c, 1,
                Intent(c, StreakWidget::class.java).apply { action = ACTION_CHARACTER_TAP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.area_character, charTapPi)

            // Content & Card Tap Target (Right 58% + Full root fallback): Single tap plays music, Double tap opens GitStreak!
            val widgetTapPi = PendingIntent.getBroadcast(
                c, 2,
                Intent(c, StreakWidget::class.java).apply { action = ACTION_WIDGET_TAP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.area_content, widgetTapPi)
            v.setOnClickPendingIntent(R.id.img, widgetTapPi)
            v.setOnClickPendingIntent(R.id.widget_root, widgetTapPi)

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
