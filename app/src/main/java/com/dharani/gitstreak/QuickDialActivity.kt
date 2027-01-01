package com.dharani.gitstreak

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class QuickDialActivity : Activity() {

    private data class OrbitNode(
        val view: LinearLayout,
        val radiusPx: Float,
        val baseAngleRad: Double
    )

    private val badgeViews = HashMap<String, MutableList<TextView>>()
    private val slotIconViews = HashMap<Int, ImageView>()
    private val slotFallbackViews = HashMap<Int, TextView>()
    private val orbitNodes = ArrayList<OrbitNode>()
    private var hudView: OrbitalHudView? = null
    private var wheelRoot: RotatableWheelLayout? = null
    private lateinit var prefs: Prefs
    private var wheelRotationDeg = 0f
    private var isLaunching = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(UiScaling.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Ensure surface is truly translucent and renders the user's wallpaper directly with 0ms system animation
        window.setFormat(PixelFormat.TRANSLUCENT)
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
        setContentView(R.layout.activity_quick_dial)

        prefs = Prefs(this)
        val root = findViewById<RotatableWheelLayout>(R.id.dial_root)
        val wheelContainer = findViewById<FrameLayout>(R.id.dial_wheel_container)
        val btnCenter = findViewById<LinearLayout>(R.id.btn_center_core)
        wheelRoot = root
        hudView = findViewById(R.id.orbital_hud_view)
        wheelRotationDeg = QuickDialHelper.normalizeRotationDeg(prefs.dialRotationDeg)

        root.pivotView = wheelContainer
        root.setInitialRotation(wheelRotationDeg)
        root.onWheelRotate = { newDeg ->
            applyWheelRotation(newDeg)
        }
        root.onWheelSettled = { finalDeg ->
            prefs.dialRotationDeg = finalDeg
        }
        root.onBackgroundTap = {
            dismissDial()
        }

        // Defer haptic tick after first frame commit so Binder IPC never delays frame 1
        root.post {
            try {
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (vibrator != null && vibrator.hasVibrator()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(15)
                    }
                }
            } catch (e: Exception) {}
        }

        // Center Button: Instantly launches Zyro (0ms close delay)
        btnCenter.setOnClickListener {
            if (isLaunching) return@setOnClickListener
            isLaunching = true
            val appIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            startActivity(appIntent)
            finishImmediate()
        }

        // Populate 1 or 2 concentric rings (up to 24 apps around Zyro center) with cached icons/badges
        setupRadialSlots(wheelContainer)
        refreshNotificationBadges()

        // GPU-layered crisp scale-in started only after first layout measurement is ready
        wheelContainer.alpha = 1f
        wheelContainer.scaleX = 0.94f
        wheelContainer.scaleY = 0.94f
        val vto = wheelContainer.viewTreeObserver
        vto.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (wheelContainer.viewTreeObserver.isAlive) {
                    wheelContainer.viewTreeObserver.removeOnPreDrawListener(this)
                }
                wheelContainer.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .setDuration(60L)
                    .setInterpolator(DecelerateInterpolator(2.0f))
                    .withLayer()
                    .start()
                return true
            }
        })
    }

    override fun onResume() {
        super.onResume()
        isLaunching = false
        MediaListenerService.onBadgesUpdated = {
            if (!isFinishing && !isDestroyed) {
                refreshNotificationBadges()
            }
        }
        MediaListenerService.refreshActiveSnapshotAsync(this)
    }

    override fun onPause() {
        super.onPause()
        wheelRoot?.stopFling()
        prefs.dialRotationDeg = wheelRotationDeg
        MediaListenerService.onBadgesUpdated = null
    }

    private fun applyWheelRotation(deg: Float) {
        wheelRotationDeg = QuickDialHelper.normalizeRotationDeg(deg)
        for (node in orbitNodes) {
            val (tx, ty) = QuickDialHelper.computeRotatedOffset(node.radiusPx, node.baseAngleRad, wheelRotationDeg)
            node.view.translationX = tx
            node.view.translationY = ty
        }
        hudView?.setWheelRotation(wheelRotationDeg)
    }

    private fun refreshNotificationBadges() {
        val counts = MediaListenerService.getCachedNotificationCounts()
        for ((pkg, views) in badgeViews) {
            val unread = counts[pkg] ?: 0
            for (tv in views) {
                if (unread > 0) {
                    tv.visibility = View.VISIBLE
                    tv.text = if (unread > 999) "999+" else unread.toString()
                    tv.bringToFront()
                } else {
                    tv.visibility = View.GONE
                }
            }
        }
    }

    private fun setupRadialSlots(container: FrameLayout) {
        val dm = resources.displayMetrics
        val density = dm.density
        val minScreenDp = minOf(dm.widthPixels, dm.heightPixels) / density

        val dialItems = QuickDialHelper.getDialItemsFastForUI(this)
        val totalCount = dialItems.size.coerceAtLeast(1)
        val rings = QuickDialHelper.computeRingDistribution(totalCount)
        val twoRings = rings.size > 1

        val bubbleDp = when {
            totalCount <= 6 -> 54f
            totalCount <= 8 -> 50f
            totalCount <= 10 -> 46f
            totalCount <= 18 -> 42f
            else -> 38f
        }
        val maxOuterSafeRadiusDp = (minScreenDp / 2f) - (bubbleDp / 2f + 16f)

        val btnCenter = findViewById<LinearLayout>(R.id.btn_center_core)
        val centerDp = if (twoRings) 68f else 76f
        val centerSizePx = (centerDp * density).toInt()
        btnCenter.layoutParams = (btnCenter.layoutParams as FrameLayout.LayoutParams).apply {
            width = centerSizePx
            height = centerSizePx
        }

        val ringRadiiDp: List<Float> = if (!twoRings) {
            val desired = when {
                totalCount <= 6 -> 114f
                totalCount <= 8 -> 124f
                else -> 132f
            }
            listOf(minOf(desired, maxOuterSafeRadiusDp))
        } else {
            val outerR = minOf(142f, maxOuterSafeRadiusDp)
            val innerR = outerR * 0.56f
            listOf(innerR, outerR)
        }

        val ringRadiiPx = ringRadiiDp.map { it * density }
        val maxRadiusPx = ringRadiiPx.last()
        val containerHeightPx = ((maxRadiusPx + (bubbleDp * 0.9f + 42f) * density) * 2f).toInt()
        container.layoutParams = (container.layoutParams as FrameLayout.LayoutParams).apply {
            height = containerHeightPx
        }

        val bubbleSize = (bubbleDp * density).toInt()
        val iconPad = ((bubbleDp * 0.17f) * density).toInt()
        val labelMaxWidth = ((bubbleDp + 18f) * density).toInt()
        val labelTextSize = when {
            twoRings && totalCount > 18 -> 8.5f
            twoRings -> 9f
            totalCount >= 9 -> 9.5f
            else -> 10.5f
        }
        val badgeMinWidth = (17 * density).toInt()
        val badgeHeight = (17 * density).toInt()
        val badgeHPad = (4 * density).toInt()
        val badgeOverhangX = (6 * density).toInt()
        val badgeOverhangY = (5 * density).toInt()
        val (wrapperWidthPx, wrapperHeightPx) = QuickDialHelper.computeNodeWrapperBoundsPx(
            bubbleSize, badgeOverhangX, badgeOverhangY
        )

        badgeViews.clear()
        slotIconViews.clear()
        slotFallbackViews.clear()
        orbitNodes.clear()
        val hudNodes = ArrayList<Pair<Float, Float>>(dialItems.size)
        var itemOffset = 0
        for ((ringIndex, ringCount) in rings.withIndex()) {
            val radiusPx = ringRadiiPx[ringIndex]
            val angleOffset = if (twoRings && ringIndex == 1) Math.PI / ringCount else 0.0

            for (slotInRing in 0 until ringCount) {
                if (itemOffset >= dialItems.size) break
                val item = dialItems[itemOffset++]

                val angleRad = -Math.PI / 2.0 + angleOffset + (slotInRing * (2 * Math.PI / ringCount))
                val (baseX, baseY) = QuickDialHelper.computeRotatedOffset(radiusPx, angleRad, 0f)
                hudNodes.add(baseX to baseY)
                val (transX, transY) = QuickDialHelper.computeRotatedOffset(radiusPx, angleRad, wheelRotationDeg)

                val slotLayout = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    clipChildren = false
                    clipToPadding = false
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER
                    )
                    translationX = transX
                    translationY = transY
                    isClickable = true
                    isFocusable = true
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                }

                // Expanded bounds keep the badge inside slotLayout's hardware layer so the circle never clips
                val bubbleWrapper = FrameLayout(this).apply {
                    clipChildren = false
                    clipToPadding = false
                    layoutParams = LinearLayout.LayoutParams(wrapperWidthPx, wrapperHeightPx)
                }

                // Circular App Icon Bubble anchored cleanly below the top overhang space
                val iconBubble = FrameLayout(this).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        bubbleSize,
                        bubbleSize,
                        Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    )
                    setBackgroundResource(R.drawable.bg_radial_slot)
                }

                val imgIcon = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setPadding(iconPad, iconPad, iconPad, iconPad)
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                    if (item.icon != null) {
                        setImageDrawable(item.icon)
                        visibility = View.VISIBLE
                    } else {
                        visibility = View.INVISIBLE
                    }
                }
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
                    textSize = if (twoRings) 17f else if (totalCount >= 9) 19f else 22f
                    gravity = Gravity.CENTER
                    visibility = if (item.icon != null) View.INVISIBLE else View.VISIBLE
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                slotIconViews[item.slotIndex] = imgIcon
                slotFallbackViews[item.slotIndex] = tvFallback
                iconBubble.addView(imgIcon)
                iconBubble.addView(tvFallback)

                // Live Notification Count Badge (top-right corner, safely inside wrapper bounds)
                val tvBadge = TextView(this).apply {
                    setBackgroundResource(R.drawable.bg_notif_badge)
                    setTextColor(Color.WHITE)
                    textSize = 9.5f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    maxLines = 1
                    isSingleLine = true
                    includeFontPadding = false
                    minWidth = badgeMinWidth
                    setPadding(badgeHPad, 0, badgeHPad, 0)
                    visibility = View.GONE
                    elevation = 2f * density
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        badgeHeight,
                        Gravity.TOP or Gravity.END
                    )
                }
                badgeViews.getOrPut(item.packageName) { mutableListOf() }.add(tvBadge)

                bubbleWrapper.addView(iconBubble)
                bubbleWrapper.addView(tvBadge)

                // Compact App Title label below bubble
                val tvLabel = TextView(this).apply {
                    text = item.title
                    textSize = labelTextSize
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    maxWidth = labelMaxWidth
                    isSingleLine = true
                    ellipsize = TextUtils.TruncateAt.END
                    setShadowLayer(2.5f, 0f, 1f, 0xCC000000.toInt())
                    val topPad = (2 * density).toInt()
                    setPadding(0, topPad, 0, 0)
                }

                slotLayout.addView(bubbleWrapper)
                slotLayout.addView(tvLabel)

                // Instant 0ms launch when any app button is clicked
                slotLayout.setOnClickListener {
                    if (isLaunching) return@setOnClickListener
                    isLaunching = true
                    QuickDialHelper.launchDialItem(this, item)
                    finishImmediate()
                }

                // Long-press any app bubble to manually clear its unseen badge
                slotLayout.setOnLongClickListener {
                    MediaListenerService.clearBadgeForPackage(this, item.packageName)
                    Toast.makeText(this, "Cleared badge for ${item.title}", Toast.LENGTH_SHORT).show()
                    true
                }

                container.addView(slotLayout)
                orbitNodes.add(OrbitNode(slotLayout, radiusPx, angleRad))
            }
        }

        // Configure custom Sci-Fi Gyroscope & Radial Spoke HUD behind nodes
        hudView?.configure(ringRadiiPx, hudNodes, wheelRotationDeg)

        // Load any cold-start icons in parallel without triggering layout passes
        QuickDialHelper.loadMissingIconsAsync(this, dialItems) { slotIdx, drawable ->
            if (!isFinishing && !isDestroyed) {
                slotIconViews[slotIdx]?.apply {
                    setImageDrawable(drawable)
                    visibility = View.VISIBLE
                }
                slotFallbackViews[slotIdx]?.visibility = View.INVISIBLE
            }
        }
        if (dialItems.any { it.icon == null }) {
            QuickDialHelper.warmCacheAsync(applicationContext)
        }
    }

    private fun finishImmediate() {
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun dismissDial() {
        val wheelContainer = findViewById<FrameLayout?>(R.id.dial_wheel_container)
        val root = wheelRoot
        root?.stopFling()
        prefs.dialRotationDeg = wheelRotationDeg

        wheelContainer?.animate()
            ?.scaleX(0.9f)
            ?.scaleY(0.9f)
            ?.alpha(0f)
            ?.setDuration(70L)
            ?.withLayer()
            ?.start()

        root?.animate()
            ?.alpha(0f)
            ?.setDuration(75L)
            ?.withEndAction {
                finishImmediate()
            }
            ?.start() ?: finishImmediate()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        dismissDial()
    }
}
