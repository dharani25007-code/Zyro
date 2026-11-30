package com.dharani.gitstreak

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class QuickDialActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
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
            .setDuration(280L)
            .setInterpolator(OvershootInterpolator(1.25f))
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

        // Populate the 6 Radial App Slots
        setupRadialSlots(wheelContainer)
    }

    private fun setupRadialSlots(container: FrameLayout) {
        val density = resources.displayMetrics.density
        val radiusPx = 120f * density
        val dialItems = QuickDialHelper.getDialItems(this)
        val count = dialItems.size.coerceAtLeast(1)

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
                val bubbleSize = (54 * density).toInt()
                layoutParams = LinearLayout.LayoutParams(bubbleSize, bubbleSize)
                setBackgroundResource(R.drawable.bg_radial_slot)
            }

            if (item.icon != null) {
                val imgIcon = ImageView(this).apply {
                    setImageDrawable(item.icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    val pad = (10 * density).toInt()
                    setPadding(pad, pad, pad, pad)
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
                        item.isSettings -> "⚙️"
                        item.id == "github" -> "🐙"
                        item.id == "whatsapp" -> "💬"
                        item.id == "camera" -> "📸"
                        item.id == "gallery" -> "🖼️"
                        else -> "📱"
                    }
                    textSize = 22f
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
                textSize = 10f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setShadowLayer(3f, 0f, 1f, Color.argb(180, 0, 0, 0))
                val maxChars = 9
                if (text.length > maxChars) {
                    text = text.substring(0, maxChars - 1) + "…"
                }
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
            ?.setDuration(160L)
            ?.start()

        root?.animate()
            ?.alpha(0f)
            ?.setDuration(180L)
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
