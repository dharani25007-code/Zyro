package com.dharani.gitstreak

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.view.KeyEvent

class MediaListenerService : NotificationListenerService() {

    companion object {
        var instance: MediaListenerService? = null

        fun isConnected(): Boolean = instance != null

        fun getActiveControllers(c: Context): List<MediaController> {
            val inst = instance ?: return emptyList()
            return try {
                val mm = inst.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
                val cn = ComponentName(inst, MediaListenerService::class.java)
                mm?.getActiveSessions(cn) ?: emptyList()
            } catch (e: Exception) {
                emptyList()
            }
        }

        fun resumeActiveMedia(c: Context, preferredPkg: String? = null): Boolean {
            val controllers = getActiveControllers(c)
            if (controllers.isEmpty()) return false

            val now = SystemClock.uptimeMillis()
            val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY, 0)
            val up = KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY, 0)

            // If a preferred package is specified, try that controller first
            if (!preferredPkg.isNullOrBlank() && preferredPkg != "auto" && preferredPkg != "ask") {
                val match = controllers.find { it.packageName == preferredPkg }
                if (match != null) {
                    try {
                        match.transportControls.play()
                    } catch (e: Exception) {}
                    try {
                        match.dispatchMediaButtonEvent(down)
                        match.dispatchMediaButtonEvent(up)
                    } catch (e: Exception) {}
                    return true
                }
            }

            // Otherwise, trigger the top active media session
            for (ctrl in controllers) {
                try {
                    ctrl.transportControls.play()
                } catch (e: Exception) {}
                try {
                    ctrl.dispatchMediaButtonEvent(down)
                    ctrl.dispatchMediaButtonEvent(up)
                } catch (e: Exception) {}
                return true
            }
            return false
        }

        fun skipNext(c: Context): Boolean {
            val controllers = getActiveControllers(c)
            for (ctrl in controllers) {
                try {
                    ctrl.transportControls.skipToNext()
                    return true
                } catch (e: Exception) {}
            }
            return false
        }

        fun skipPrevious(c: Context): Boolean {
            val controllers = getActiveControllers(c)
            for (ctrl in controllers) {
                try {
                    ctrl.transportControls.skipToPrevious()
                    return true
                } catch (e: Exception) {}
            }
            return false
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (instance == this) instance = null
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance == this) instance = null
    }
}
