package com.dharani.gitstreak

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews

class StreakWidget : AppWidgetProvider() {

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        for (id in ids) m.updateAppWidget(id, views(c))
        Scheduler.start(c)
    }

    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, newOptions: Bundle) {
        m.updateAppWidget(id, views(c))
    }

    override fun onReceive(c: Context, intent: Intent) {
        super.onReceive(c, intent)
        val p = Prefs(c)
        when (intent.action) {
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
        const val ACTION_PREV_DAY = "com.dharani.gitstreak.ACTION_PREV_DAY"
        const val ACTION_NEXT_DAY = "com.dharani.gitstreak.ACTION_NEXT_DAY"

        fun views(c: Context): RemoteViews {
            val p = Prefs(c)
            val v = RemoteViews(c.packageName, R.layout.widget)
            v.setImageViewBitmap(R.id.img, Renderer.render(c, p))

            val openApp = PendingIntent.getActivity(
                c, 0,
                Intent(c, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.img, openApp)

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
            for (id in ids) m.updateAppWidget(id, views(c))
        }
    }
}
