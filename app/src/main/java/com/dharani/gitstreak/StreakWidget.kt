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
import java.time.LocalDate

class StreakWidget : AppWidgetProvider() {

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            val options = m.getAppWidgetOptions(id)
            m.updateAppWidget(id, views(c, options))
        }
        Scheduler.start(c)
    }

    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, newOptions: Bundle) {
        m.updateAppWidget(id, views(c, newOptions))
    }

    override fun onReceive(c: Context, intent: Intent) {
        super.onReceive(c, intent)
        val p = Prefs(c)
        when (intent.action) {
            ACTION_WIDGET_TAP -> {
                val now = System.currentTimeMillis()
                val lastTap = p.lastWidgetTapTime
                if (now - lastTap in 1..2500L) {
                    // Double tap: Open the app!
                    p.lastWidgetTapTime = 0L
                    val appIntent = Intent(c, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    c.startActivity(appIntent)
                } else {
                    // First tap: Show commit count directly on home screen!
                    p.lastWidgetTapTime = now
                    val st = Streak.compute(p)
                    val today = LocalDate.now()
                    val inspectedDate = if (p.inspectedDayOffset != 0) today.plusDays(p.inspectedDayOffset.toLong()) else today
                    val cnt = st.counts[inspectedDate.toString()] ?: 0

                    val msg = if (p.inspectedDayOffset == 0) {
                        if (st.todayCommits > 0) {
                            "🔥 ${st.streak}-day streak! ${st.todayCommits} commits today.\n(Tap again to open app)"
                        } else {
                            "⚡ No commits yet today! Commit before ${Renderer.fmt(p.hour, p.minute)} to keep your streak.\n(Tap again to open app)"
                        }
                    } else {
                        val month = inspectedDate.month.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)
                        "📅 $month ${inspectedDate.dayOfMonth}: $cnt commits.\n(Tap again to open app)"
                    }
                    Toast.makeText(c, msg, Toast.LENGTH_SHORT).show()
                }
            }
            ACTION_PREV_DAY -> {
                p.inspectedDayOffset = (p.inspectedDayOffset - 1).coerceAtLeast(-125)
                refresh(c)
            }
            ACTION_NEXT_DAY -> {
                p.inspectedDayOffset = (p.inspectedDayOffset + 1).coerceAtMost(0)
                refresh(c)
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_TAP = "com.dharani.gitstreak.ACTION_WIDGET_TAP"
        const val ACTION_PREV_DAY = "com.dharani.gitstreak.ACTION_PREV_DAY"
        const val ACTION_NEXT_DAY = "com.dharani.gitstreak.ACTION_NEXT_DAY"

        fun views(c: Context, options: Bundle? = null): RemoteViews {
            val p = Prefs(c)
            val v = RemoteViews(c.packageName, R.layout.widget)

            // Convert dp to canvas target resolution
            val minW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 250
            val minH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 110
            val targetW = (minW * 2.8f).toInt()
            val targetH = (minH * 2.8f).toInt()

            v.setImageViewBitmap(R.id.img, Renderer.render(c, p, targetW, targetH))

            // 1st tap: shows commit count toast. 2nd tap: opens app!
            val tapPi = PendingIntent.getBroadcast(
                c, 0,
                Intent(c, StreakWidget::class.java).apply { action = ACTION_WIDGET_TAP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.img, tapPi)

            val prevPi = PendingIntent.getBroadcast(
                c, 1,
                Intent(c, StreakWidget::class.java).apply { action = ACTION_PREV_DAY },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.btn_prev, prevPi)

            val nextPi = PendingIntent.getBroadcast(
                c, 2,
                Intent(c, StreakWidget::class.java).apply { action = ACTION_NEXT_DAY },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.btn_next, nextPi)

            return v
        }

        fun refresh(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, StreakWidget::class.java))
            for (id in ids) {
                val options = m.getAppWidgetOptions(id)
                m.updateAppWidget(id, views(c, options))
            }
        }
    }
}
