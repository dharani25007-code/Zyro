package com.dharani.gitstreak

import android.app.Application

class GitStreakApp : Application() {
    override fun onCreate() {
        super.onCreate()
        QuickDialHelper.warmCacheAsync(this)
        MediaHelper.ensureNotificationListenerBound(this)
    }
}
