package com.dharani.gitstreak

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator

/**
 * Custom GPU-friendly Sci-Fi Gyroscope & Orbital Telemetry Canvas drawn behind Zyro's radial app nodes.
 * Renders radial energy tether spokes, dashed orbital tracks, compass reticle ticks,
 * and dual counter-rotating neon scanner arcs directly over the user's wallpaper.
 */
class OrbitalHudView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var ringRadiiPx: List<Float> = emptyList()
    private var nodePositions: List<Pair<Float, Float>> = emptyList()
    private var spokeShaders: List<Shader> = emptyList()
    private var lastShaderCenter: Pair<Float, Float> = Float.NaN to Float.NaN
    private var wheelRotationDeg = 0f
    private var sweepAngle = 0f
    private var sweepAnimator: ValueAnimator? = null

    private val spokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
    }

    private val dashRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
        color = Color.argb(95, 88, 166, 255)
        pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
    }

    private val compassTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val scannerArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val coreHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f
        color = Color.argb(120, 86, 211, 100)
    }

    fun configure(radiiPx: List<Float>, nodesOffsetFromCenter: List<Pair<Float, Float>>, initialRotationDeg: Float = 0f) {
        ringRadiiPx = radiiPx
        nodePositions = nodesOffsetFromCenter
        wheelRotationDeg = initialRotationDeg
        spokeShaders = emptyList()
        lastShaderCenter = Float.NaN to Float.NaN
        invalidate()
    }

    fun setWheelRotation(deg: Float) {
        wheelRotationDeg = deg
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (sweepAnimator == null) {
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

    override fun onDetachedFromWindow() {
        sweepAnimator?.cancel()
        sweepAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (ringRadiiPx.isEmpty()) return

        val cx = width / 2f
        val cy = height / 2f
        val density = resources.displayMetrics.density

        if (lastShaderCenter.first != cx || lastShaderCenter.second != cy || spokeShaders.size != nodePositions.size) {
            spokeShaders = nodePositions.map { (dx, dy) ->
                LinearGradient(
                    cx, cy, cx + dx, cy + dy,
                    intArrayOf(Color.argb(115, 86, 211, 100), Color.argb(55, 88, 166, 255)),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            lastShaderCenter = cx to cy
        }

        // Rotate energy spokes, dashed orbital tracks, and compass ticks 1:1 with user wheel drag
        canvas.save()
        canvas.rotate(wheelRotationDeg, cx, cy)

        // 1. Radial Energy Tether Spokes connecting Zyro Core to every app node
        for (i in nodePositions.indices) {
            val (dx, dy) = nodePositions[i]
            spokePaint.shader = spokeShaders[i]
            canvas.drawLine(cx, cy, cx + dx, cy + dy, spokePaint)
        }
        spokePaint.shader = null

        // 2. Concentric Dashed Orbital Tracks
        for ((idx, r) in ringRadiiPx.withIndex()) {
            dashRingPaint.color = if (idx == 0) {
                Color.argb(110, 86, 211, 100)
            } else {
                Color.argb(95, 88, 166, 255)
            }
            canvas.drawCircle(cx, cy, r, dashRingPaint)
        }

        // 3. Outer HUD Compass Degree Ring & Ticks
        val outerR = ringRadiiPx.last() + 26f * density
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
            canvas.drawLine(
                cx + (outerR - tickLen) * cosA,
                cy + (outerR - tickLen) * sinA,
                cx + outerR * cosA,
                cy + outerR * sinA,
                compassTickPaint
            )
        }

        canvas.restore()

        // 4. Dual Counter-Rotating Neon Scanner Arcs
        val scanOuterR = outerR + 4f * density
        val outerOval = RectF(cx - scanOuterR, cy - scanOuterR, cx + scanOuterR, cy + scanOuterR)
        scannerArcPaint.strokeWidth = 2.4f * density
        scannerArcPaint.color = Color.argb(165, 86, 211, 100)
        canvas.drawArc(outerOval, sweepAngle, 58f, false, scannerArcPaint)
        canvas.drawArc(outerOval, sweepAngle + 180f, 58f, false, scannerArcPaint)

        val scanInnerR = ringRadiiPx.first() * 0.62f
        if (scanInnerR > 36f * density) {
            val innerOval = RectF(cx - scanInnerR, cy - scanInnerR, cx + scanInnerR, cy + scanInnerR)
            scannerArcPaint.strokeWidth = 2.0f * density
            scannerArcPaint.color = Color.argb(150, 88, 166, 255)
            canvas.drawArc(innerOval, -sweepAngle * 1.4f, 75f, false, scannerArcPaint)
            canvas.drawArc(innerOval, -sweepAngle * 1.4f + 180f, 75f, false, scannerArcPaint)
        }

        // 5. Center Reactor Halo
        canvas.drawCircle(cx, cy, 42f * density, coreHaloPaint)
    }
}
