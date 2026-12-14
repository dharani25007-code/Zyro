package com.dharani.gitstreak

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Full-screen overlay container that lets users smoothly spin the radial orbital wheel
 * with one finger around [pivotView]'s center (with angular fling momentum), while keeping
 * quick taps on app icons, the center Zyro core, or empty wallpaper responsive at 0ms.
 */
class RotatableWheelLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    var pivotView: View? = null
    var onWheelRotate: ((newRotationDeg: Float) -> Unit)? = null
    var onWheelSettled: ((finalRotationDeg: Float) -> Unit)? = null
    var onBackgroundTap: (() -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val minDragRadiusPx = 18f * resources.displayMetrics.density
    private val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

    private var currentRotationDeg = 0f
    private var lastHapticBucket = 0
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var downX = 0f
    private var downY = 0f
    private var isDragging = false
    private var lastPointerAngle = 0.0
    private var lastSampleTimeMs = 0L
    private var velocityDegPerSec = 0f

    private var isFlinging = false
    private var lastFlingFrameMs = 0L

    private val flingRunnable = object : Runnable {
        override fun run() {
            if (!isFlinging) return
            val now = SystemClock.uptimeMillis()
            val dtSec = ((now - lastFlingFrameMs) / 1000f).coerceIn(0.001f, 0.05f)
            lastFlingFrameMs = now

            applyRotationDelta(velocityDegPerSec * dtSec)
            velocityDegPerSec *= exp(-4.8f * dtSec)

            if (abs(velocityDegPerSec) < 14f) {
                isFlinging = false
                velocityDegPerSec = 0f
                onWheelSettled?.invoke(currentRotationDeg)
            } else {
                postOnAnimation(this)
            }
        }
    }

    fun setInitialRotation(deg: Float) {
        stopFling()
        currentRotationDeg = QuickDialHelper.normalizeRotationDeg(deg)
        lastHapticBucket = (currentRotationDeg / 30f).toInt()
    }

    fun stopFling() {
        if (isFlinging) {
            isFlinging = false
            removeCallbacks(flingRunnable)
            onWheelSettled?.invoke(currentRotationDeg)
        }
        velocityDegPerSec = 0f
    }

    private fun pivotCenter(): Pair<Float, Float> {
        val target = pivotView
        if (target != null && target.width > 0 && target.height > 0) {
            return (target.left + target.width / 2f) to (target.top + target.height / 2f)
        }
        return (width / 2f) to (height / 2f)
    }

    private fun pointerAngle(x: Float, y: Float): Pair<Double, Float> {
        val (cx, cy) = pivotCenter()
        val dx = x - cx
        val dy = y - cy
        return atan2(dy.toDouble(), dx.toDouble()) to hypot(dx, dy)
    }

    private fun applyRotationDelta(deltaDeg: Float) {
        if (deltaDeg == 0f) return
        currentRotationDeg = QuickDialHelper.normalizeRotationDeg(currentRotationDeg + deltaDeg)
        onWheelRotate?.invoke(currentRotationDeg)

        val bucket = (currentRotationDeg / 30f).toInt()
        if (bucket != lastHapticBucket) {
            lastHapticBucket = bucket
            tickSubtleDetent()
        }
    }

    private fun tickSubtleDetent() {
        try {
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                }
            }
        } catch (e: Exception) {}
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                stopFling()
                activePointerId = ev.getPointerId(0)
                downX = ev.x
                downY = ev.y
                isDragging = false
                velocityDegPerSec = 0f
                lastSampleTimeMs = ev.eventTime
                lastPointerAngle = pointerAngle(downX, downY).first
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDragging) return true
                val idx = ev.findPointerIndex(activePointerId)
                if (idx < 0) return false
                val x = ev.getX(idx)
                val y = ev.getY(idx)
                if (hypot(x - downX, y - downY) > touchSlop) {
                    isDragging = true
                    lastPointerAngle = pointerAngle(x, y).first
                    lastSampleTimeMs = ev.eventTime
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val upIndex = ev.actionIndex
                if (ev.getPointerId(upIndex) == activePointerId) {
                    val newIndex = if (upIndex == 0) 1 else 0
                    if (newIndex < ev.pointerCount) {
                        activePointerId = ev.getPointerId(newIndex)
                        downX = ev.getX(newIndex)
                        downY = ev.getY(newIndex)
                        lastPointerAngle = pointerAngle(downX, downY).first
                        lastSampleTimeMs = ev.eventTime
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                activePointerId = MotionEvent.INVALID_POINTER_ID
                isDragging = false
            }
        }
        return false
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                stopFling()
                activePointerId = ev.getPointerId(0)
                downX = ev.x
                downY = ev.y
                isDragging = false
                velocityDegPerSec = 0f
                lastSampleTimeMs = ev.eventTime
                lastPointerAngle = pointerAngle(downX, downY).first
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val idx = ev.findPointerIndex(activePointerId)
                if (idx < 0) return true
                val x = ev.getX(idx)
                val y = ev.getY(idx)

                if (!isDragging) {
                    if (hypot(x - downX, y - downY) > touchSlop) {
                        isDragging = true
                        lastPointerAngle = pointerAngle(x, y).first
                        lastSampleTimeMs = ev.eventTime
                    }
                    return true
                }

                val (newAngle, r) = pointerAngle(x, y)
                val dtMs = (ev.eventTime - lastSampleTimeMs).coerceAtLeast(4L)
                lastSampleTimeMs = ev.eventTime

                if (r >= minDragRadiusPx) {
                    val deltaRad = QuickDialHelper.normalizeAngleDeltaRad(newAngle - lastPointerAngle)
                    val deltaDeg = Math.toDegrees(deltaRad).toFloat()
                    applyRotationDelta(deltaDeg)

                    val instVel = (deltaDeg / (dtMs / 1000f)).coerceIn(-1080f, 1080f)
                    velocityDegPerSec = velocityDegPerSec * 0.45f + instVel * 0.55f
                }
                lastPointerAngle = newAngle
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val upIndex = ev.actionIndex
                if (ev.getPointerId(upIndex) == activePointerId) {
                    val newIndex = if (upIndex == 0) 1 else 0
                    if (newIndex < ev.pointerCount) {
                        activePointerId = ev.getPointerId(newIndex)
                        val nx = ev.getX(newIndex)
                        val ny = ev.getY(newIndex)
                        lastPointerAngle = pointerAngle(nx, ny).first
                        lastSampleTimeMs = ev.eventTime
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                val wasDragging = isDragging
                val pauseMs = ev.eventTime - lastSampleTimeMs
                isDragging = false
                activePointerId = MotionEvent.INVALID_POINTER_ID

                if (wasDragging) {
                    if (pauseMs <= 90L && abs(velocityDegPerSec) > 36f) {
                        isFlinging = true
                        lastFlingFrameMs = SystemClock.uptimeMillis()
                        postOnAnimation(flingRunnable)
                    } else {
                        velocityDegPerSec = 0f
                        onWheelSettled?.invoke(currentRotationDeg)
                    }
                } else {
                    onBackgroundTap?.invoke()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                activePointerId = MotionEvent.INVALID_POINTER_ID
                velocityDegPerSec = 0f
                onWheelSettled?.invoke(currentRotationDeg)
                return true
            }
        }
        return super.onTouchEvent(ev)
    }

    override fun onDetachedFromWindow() {
        stopFling()
        super.onDetachedFromWindow()
    }
}
