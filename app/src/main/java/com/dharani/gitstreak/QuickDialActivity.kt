package com.dharani.gitstreak

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class QuickDialActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Ensure home screen wallpaper renders directly behind this overlay
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        }

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quick_dial)

        // Haptic feedback tick on dial open
        try {
            val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(20)
                }
            }
        } catch (e: Exception) {}

        val root = findViewById<FrameLayout>(R.id.dial_root)
        val wheelContainer = findViewById<FrameLayout>(R.id.dial_wheel_container)
        val btnCenter = findViewById<LinearLayout>(R.id.btn_center_core)

        // Spring entrance animation
        wheelContainer.scaleX = 0.45f
        wheelContainer.scaleY = 0.45f
        wheelContainer.alpha = 0f
        wheelContainer.animate()
            .scaleX(1.0f)
            .scaleY(1.0f)
            .alpha(1.0f)
            .setDuration(260L)
            .setInterpolator(OvershootInterpolator(1.2f))
            .start()

        // Center Button: Always launches GitStreak (our app)
        btnCenter.setOnClickListener {
            val appIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            startActivity(appIntent)
            dismissDial()
        }

        // Tap outside to dismiss
        root.setOnClickListener {
            dismissDial()
        }

        // Populate Dynamic Radial App Slots (1..10 apps around GitStreak center)
        setupRadialSlots(wheelContainer)
    }

    private fun setupRadialSlots(container: FrameLayout) {
        val dm = resources.displayMetrics
        val density = dm.density
        val minScreenDp = minOf(dm.widthPixels, dm.heightPixels) / density

        val dialItems = QuickDialHelper.getDialItems(this)
        val count = dialItems.size.coerceAtLeast(1)

        val bubbleDp = when {
            count <= 6 -> 54f
            count <= 8 -> 50f
            else -> 46f
        }
        val maxSafeRadiusDp = (minScreenDp / 2f) - (bubbleDp / 2f + 16f)
        val desiredRadiusDp = when {
            count <= 6 -> 120f
            count <= 8 -> 130f
            else -> 138f
        }
        val radiusPx = minOf(desiredRadiusDp, maxSafeRadiusDp) * density

        // Match the orbit ring circle and container height cleanly to the chosen radius
        val ringDiameterPx = (radiusPx * 2f).toInt()
        findViewById<View?>(R.id.view_orbit_ring)?.let { ring ->
            ring.layoutParams = FrameLayout.LayoutParams(ringDiameterPx, ringDiameterPx, Gravity.CENTER)
        }
        val containerHeightPx = ((radiusPx + (bubbleDp * 0.85f + 28f) * density) * 2f).toInt()
        container.layoutParams = (container.layoutParams as FrameLayout.LayoutParams).apply {
            height = containerHeightPx
        }

        val bubbleSize = (bubbleDp * density).toInt()
        val iconPad = ((bubbleDp * 0.18f) * density).toInt()
        val labelMaxWidth = ((bubbleDp + 20f) * density).toInt()

        for ((index, item) in dialItems.withIndex()) {
            val angleRad = -Math.PI / 2.0 + (index * (2 * Math.PI / count))
            val transX = (Math.cos(angleRad) * radiusPx).toFloat()
            val transY = (Math.sin(angleRad) * radiusPx).toFloat()

            val slotLayout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER
                )
                translationX = transX
                translationY = transY
                isClickable = true
                isFocusable = true
            }

            // Circular App Icon Bubble
            val iconBubble = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(bubbleSize, bubbleSize)
                setBackgroundResource(R.drawable.bg_radial_slot)
            }

            if (item.icon != null) {
                val imgIcon = ImageView(this).apply {
                    setImageDrawable(item.icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setPadding(iconPad, iconPad, iconPad, iconPad)
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                iconBubble.addView(imgIcon)
            } else {
                val tvFallback = TextView(this).apply {
                    text = when {
                        item.isMusic -> "🎵"
                        item.id == "whatsapp" -> "💬"
                        item.id == "youtube" -> "▶️"
                        item.id == "chatgpt" -> "🤖"
                        item.id == "claude" -> "✨"
                        item.id == "chrome" -> "🌐"
                        item.id == "camera" -> "📸"
                        item.id == "gallery" -> "🖼️"
                        item.id == "github" -> "🐙"
                        item.id == "instagram" -> "📷"
                        else -> "📱"
                    }
                    textSize = if (count >= 9) 19f else 22f
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                iconBubble.addView(tvFallback)
            }

            // Compact App Title label below bubble
            val tvLabel = TextView(this).apply {
                text = item.title
                textSize = if (count >= 9) 9.5f else 10.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                maxWidth = labelMaxWidth
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.END
                setShadowLayer(4f, 0f, 1.5f, Color.argb(230, 0, 0, 0))
                val topPad = (3 * density).toInt()
                setPadding(0, topPad, 0, 0)
            }

            slotLayout.addView(iconBubble)
            slotLayout.addView(tvLabel)

            slotLayout.setOnClickListener {
                QuickDialHelper.launchDialItem(this, item)
                dismissDial()
            }

            container.addView(slotLayout)
        }
    }

    private fun dismissDial() {
        val wheelContainer = findViewById<FrameLayout?>(R.id.dial_wheel_container)
        val root = findViewById<FrameLayout?>(R.id.dial_root)

        wheelContainer?.animate()
            ?.scaleX(0.7f)
            ?.scaleY(0.7f)
            ?.alpha(0f)
            ?.setDuration(150L)
            ?.start()

        root?.animate()
            ?.alpha(0f)
            ?.setDuration(160L)
            ?.withEndAction {
                finish()
                overridePendingTransition(0, 0)
            }
            ?.start() ?: finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        dismissDial()
    }
}
