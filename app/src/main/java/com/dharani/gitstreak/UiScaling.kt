package com.dharani.gitstreak

import android.content.Context
import android.content.res.Configuration

/**
 * Normalizes extreme system fontScale and narrower OEM display widths so HUD headers,
 * buttons, badges, and cards maintain balanced proportions across all Android phone models.
 */
object UiScaling {

    fun computeNormalizedFontScale(systemFontScale: Float, screenWidthDp: Int): Float {
        val safeWidth = if (screenWidthDp > 0) screenWidthDp else 390
        val widthFactor = (safeWidth / 390f).coerceIn(0.82f, 1.00f)
        val rawFont = if (systemFontScale > 0f && systemFontScale.isFinite()) systemFontScale else 1.0f
        val dampedFont = if (rawFont > 1.0f) {
            1.0f + (rawFont - 1.0f) * 0.16f
        } else {
            rawFont
        }.coerceIn(0.85f, 1.06f)
        return (dampedFont * widthFactor).coerceIn(0.80f, 1.06f)
    }

    fun wrapContext(base: Context): Context {
        val res = base.resources ?: return base
        val cfg = Configuration(res.configuration)
        val dm = res.displayMetrics
        val widthDp = if (cfg.screenWidthDp > 0) {
            cfg.screenWidthDp
        } else if (dm.density > 0f) {
            (dm.widthPixels / dm.density).toInt()
        } else {
            390
        }
        val target = computeNormalizedFontScale(cfg.fontScale, widthDp)
        return if (kotlin.math.abs(cfg.fontScale - target) > 0.01f) {
            cfg.fontScale = target
            base.createConfigurationContext(cfg)
        } else {
            base
        }
    }
}
