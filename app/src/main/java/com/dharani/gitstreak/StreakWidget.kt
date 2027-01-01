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
        QuickDialHelper.warmCacheAsync(c)
        MediaHelper.ensureNotificationListenerBound(c)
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
                val todayStr = java.time.LocalDate.now().toString()
                if (p.lastRenderDate != todayStr) {
                    refresh(c)
                }
                Scheduler.refreshNow(c)
                Scheduler.scheduleMidnightRollover(c)
                ReminderManager.checkAndRemind(c)
            }
            ACTION_CHARACTER_TAP -> {
                // Tactile feedback tick
                try {
                    val vibrator = c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    if (vibrator != null && vibrator.hasVibrator()) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                        } else {
                            @Suppress("DEPRECATION")
                            vibrator.vibrate(20)
                        }
                    }
                } catch (e: Exception) {}

                // Cancel any previous in-flight animation executor & finish prior PendingResult cleanly (prevents BroadcastReceiver ANR)
                try {
                    activeExecutor?.shutdownNow()
                    activeExecutor = null
                } catch (e: Exception) {}
                try {
                    activePendingResult?.finish()
                    activePendingResult = null
                } catch (e: Exception) {}

                // 1. Advance companion action: 0 -> 1 -> 2 -> 3 -> 4 -> 0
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
                Toast.makeText(c, "$mascotName: $actionName", Toast.LENGTH_SHORT).show()

                // 2. Execute 4-frame animated sequence on the home screen
                val appCtx = c.applicationContext
                val pendingResult = goAsync()
                activePendingResult = pendingResult
                val executor = Executors.newSingleThreadScheduledExecutor()
                activeExecutor = executor

                // Frame 1: Immediate action start
                refresh(appCtx, 1)

                executor.schedule({ try { refresh(appCtx, 2) } catch (e: Exception) {} }, 180, TimeUnit.MILLISECONDS)
                executor.schedule({ try { refresh(appCtx, 3) } catch (e: Exception) {} }, 380, TimeUnit.MILLISECONDS)
                executor.schedule({ try { refresh(appCtx, 4) } catch (e: Exception) {} }, 580, TimeUnit.MILLISECONDS)
                executor.schedule({
                    try {
                        refresh(appCtx, 0)
                    } catch (e: Exception) {}
                    try {
                        if (activePendingResult === pendingResult) {
                            activePendingResult = null
                        }
                        pendingResult.finish()
                    } catch (e: Exception) {}
                    executor.shutdown()
                }, 2400, TimeUnit.MILLISECONDS)

                // 3. Background commit sync
                Scheduler.refreshNow(appCtx) { _, _ -> }
            }
        }
    }

    companion object {
        const val ACTION_CHARACTER_TAP = "com.dharani.gitstreak.ACTION_CHARACTER_TAP"
        const val ACTION_AUTO_REFRESH = "com.dharani.gitstreak.ACTION_AUTO_REFRESH"

        private var activeExecutor: ScheduledExecutorService? = null
        private var activePendingResult: PendingResult? = null

        fun views(c: Context, animStage: Int = 0): RemoteViews {
            val p = Prefs(c)
            val todayStr = java.time.LocalDate.now().toString()
            if (p.lastRenderDate != todayStr) {
                p.lastRenderDate = todayStr
            }
            val v = RemoteViews(c.packageName, R.layout.widget)
            v.setImageViewBitmap(R.id.img, Renderer.render(c, p, animStage))

            // Dedicated Character Tap Target (Left 42%): Tap -> Character moves and animates!
            val charTapPi = PendingIntent.getBroadcast(
                c, 1,
                Intent(c, StreakWidget::class.java).apply { action = ACTION_CHARACTER_TAP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.area_character, charTapPi)

            // Dot Chart / Heatmap Tap Target (Right 58% + Full widget fallback): Tap -> Opens Radial Quick-Dial!
            val dialIntent = Intent(c, QuickDialActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            }
            val noAnimOpts = android.app.ActivityOptions.makeCustomAnimation(c, 0, 0).toBundle()
            val dialPi = PendingIntent.getActivity(
                c, 2,
                dialIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                noAnimOpts
            )
            v.setOnClickPendingIntent(R.id.area_content, dialPi)
            v.setOnClickPendingIntent(R.id.img, dialPi)
            v.setOnClickPendingIntent(R.id.widget_root, dialPi)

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
