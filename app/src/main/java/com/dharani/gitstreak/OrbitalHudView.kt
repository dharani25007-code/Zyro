package com.dharani.gitstreak

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator

/**
 * Custom GPU-friendly Sci-Fi Gyroscope & Orbital Telemetry Canvas drawn behind Zyro's radial app nodes.
 * Pre-bakes the static spokes, dashed orbital tracks, and compass ticks into an offscreen bitmap
 * so wheel opening, spinning, and ambient scanner arcs draw in a single hardware-blitted pass.
 */
class OrbitalHudView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var ringRadiiPx: List<Float> = emptyList()
    private var nodePositions: List<Pair<Float, Float>> = emptyList()
    private var wheelRotationDeg = 0f
    private var sweepAngle = 0f
    private var sweepAnimator: ValueAnimator? = null
    private var staticDialBitmap: Bitmap? = null
    private var staticDialDirty = true

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val outerScanRect = RectF()
    private val innerScanRect = RectF()
    private val scannerArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val coreHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f
        color = Color.argb(120, 86, 211, 100)
    }

    private val startSweepRunnable = Runnable {
        if (isAttachedToWindow && sweepAnimator == null) {
            sweepAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
                duration = 14000L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { anim ->
                    sweepAngle = anim.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }
    }

    fun configure(radiiPx: List<Float>, nodesOffsetFromCenter: List<Pair<Float, Float>>, initialRotationDeg: Float = 0f) {
        ringRadiiPx = radiiPx
        nodePositions = nodesOffsetFromCenter
        wheelRotationDeg = initialRotationDeg
        staticDialDirty = true
        invalidate()
    }

    fun setWheelRotation(deg: Float) {
        wheelRotationDeg = deg
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        staticDialDirty = true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Delay infinite scanner animation briefly so frame 1 open/scale composites with zero contention
        postOnAnimationDelayed(startSweepRunnable, 95L)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(startSweepRunnable)
        sweepAnimator?.cancel()
        sweepAnimator = null
        staticDialBitmap?.recycle()
        staticDialBitmap = null
        staticDialDirty = true
        super.onDetachedFromWindow()
    }

    private fun ensureStaticDialBitmap(w: Int, h: Int, density: Float): Bitmap? {
        if (w <= 0 || h <= 0 || ringRadiiPx.isEmpty()) return null
        val existing = staticDialBitmap
        if (!staticDialDirty && existing != null && existing.width == w && existing.height == h && !existing.isRecycled) {
            return existing
        }
        existing?.recycle()
        staticDialDirty = false

        val bmp = try {
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        } catch (e: OutOfMemoryError) {
            staticDialBitmap = null
            return null
        }
        val c = Canvas(bmp)
        val cx = w / 2f
        val cy = h / 2f

        val spokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        for ((dx, dy) in nodePositions) {
            spokePaint.shader = LinearGradient(
                cx, cy, cx + dx, cy + dy,
                intArrayOf(Color.argb(115, 86, 211, 100), Color.argb(55, 88, 166, 255)),
                null,
                Shader.TileMode.CLAMP
            )
            c.drawLine(cx, cy, cx + dx, cy + dy, spokePaint)
        }
        spokePaint.shader = null

        val dashRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
        }
        for ((idx, r) in ringRadiiPx.withIndex()) {
            dashRingPaint.color = if (idx == 0) {
                Color.argb(110, 86, 211, 100)
            } else {
                Color.argb(95, 88, 166, 255)
            }
            c.drawCircle(cx, cy, r, dashRingPaint)
        }

        val outerR = ringRadiiPx.last() + 26f * density
        val compassTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        for (deg in 0 until 360 step 10) {
            val isMajor = deg % 90 == 0
            val isMid = deg % 30 == 0
            val tickLen = when {
                isMajor -> 9f * density
                isMid -> 5.5f * density
                else -> 3f * density
            }
            compassTickPaint.strokeWidth = if (isMajor) 2.2f * density else 1.1f * density
            compassTickPaint.color = when {
                isMajor -> Color.argb(180, 86, 211, 100)
                isMid -> Color.argb(120, 88, 166, 255)
                else -> Color.argb(65, 255, 255, 255)
            }
            val rad = Math.toRadians(deg.toDouble())
            val cosA = Math.cos(rad).toFloat()
            val sinA = Math.sin(rad).toFloat()
            c.drawLine(
                cx + (outerR - tickLen) * cosA,
                cy + (outerR - tickLen) * sinA,
                cx + outerR * cosA,
                cy + outerR * sinA,
                compassTickPaint
            )
        }

        staticDialBitmap = bmp
        return bmp
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (ringRadiiPx.isEmpty()) return

        val cx = width / 2f
        val cy = height / 2f
        val density = resources.displayMetrics.density

        // 1. Draw cached static gyroscope dial in one hardware-blitted texture quad
        val dialBmp = ensureStaticDialBitmap(width, height, density)
        if (dialBmp != null) {
            canvas.save()
            canvas.rotate(wheelRotationDeg, cx, cy)
            canvas.drawBitmap(dialBmp, 0f, 0f, bitmapPaint)
            canvas.restore()
        }

        // 2. Dual Counter-Rotating Neon Scanner Arcs (zero allocations per frame)
        val outerR = ringRadiiPx.last() + 26f * density
        val scanOuterR = outerR + 4f * density
        outerScanRect.set(cx - scanOuterR, cy - scanOuterR, cx + scanOuterR, cy + scanOuterR)
        scannerArcPaint.strokeWidth = 2.4f * density
        scannerArcPaint.color = Color.argb(165, 86, 211, 100)
        canvas.drawArc(outerScanRect, sweepAngle, 58f, false, scannerArcPaint)
        canvas.drawArc(outerScanRect, sweepAngle + 180f, 58f, false, scannerArcPaint)

        val scanInnerR = ringRadiiPx.first() * 0.62f
        if (scanInnerR > 36f * density) {
            innerScanRect.set(cx - scanInnerR, cy - scanInnerR, cx + scanInnerR, cy + scanInnerR)
            scannerArcPaint.strokeWidth = 2.0f * density
            scannerArcPaint.color = Color.argb(150, 88, 166, 255)
            canvas.drawArc(innerScanRect, -sweepAngle * 1.4f, 75f, false, scannerArcPaint)
            canvas.drawArc(innerScanRect, -sweepAngle * 1.4f + 180f, 75f, false, scannerArcPaint)
        }

        // 3. Center Reactor Halo
        canvas.drawCircle(cx, cy, 42f * density, coreHaloPaint)
    }
}
