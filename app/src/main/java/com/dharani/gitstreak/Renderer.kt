package com.dharani.gitstreak

import android.content.Context
import android.graphics.*
import android.os.Build
import java.time.LocalDate

data class ThemeDef(
    val id: String,
    val name: String,
    val primary: Int,
    val secondary: Int,
    val bgStart: Int,
    val bgEnd: Int
)

data class CharDef(
    val id: String,
    val name: String,
    val resId: Int
)

object Renderer {
    val CHARACTERS = listOf(
        CharDef("fox_coding", "🦊 3D Coding Fox", R.drawable.char_fox_coding),
        CharDef("fox", "🦊 3D Raincoat Fox", R.drawable.char_fox),
        CharDef("garfield_3d", "🐱 3D Programmer Garfield", R.drawable.char_garfield_3d),
        CharDef("garfield", "🐱 Classic Garfield", R.drawable.char_garfield),
        CharDef("pika_3d", "⚡ 3D Coding Pikachu", R.drawable.char_pikachu_3d),
        CharDef("pikachu", "⚡ Classic Pikachu", R.drawable.char_pikachu),
        CharDef("tom", "🐱 Tom", R.drawable.char_tom),
        CharDef("doraemon", "🔔 Doraemon", R.drawable.char_doraemon),
        CharDef("mickey", "🐭 Mickey Mouse", R.drawable.char_mickey),
        CharDef("mrbean", "🧸 Mr. Bean", R.drawable.char_mrbean),
        CharDef("dexter", "🔬 Dexter Lab", R.drawable.char_dexter),
        CharDef("none", "🚫 Minimalist (No Character)", 0)
    )

    val THEMES = listOf(
        ThemeDef("github", "GitHub Dark (Emerald)", 0xFF2EA043.toInt(), 0xFF56D364.toInt(), 0xFF0D1117.toInt(), 0xFF161B22.toInt()),
        ThemeDef("cyberpunk", "Cyberpunk Neon", 0xFF00F0FF.toInt(), 0xFFFFE600.toInt(), 0xFF120E24.toInt(), 0xFF261447.toInt()),
        ThemeDef("dracula", "Dracula Vampire", 0xFFBD93F9.toInt(), 0xFFFF79C6.toInt(), 0xFF21222C.toInt(), 0xFF282A36.toInt()),
        ThemeDef("nord", "Nord Arctic", 0xFF88C0D0.toInt(), 0xFF81A1C1.toInt(), 0xFF242933.toInt(), 0xFF2E3440.toInt()),
        ThemeDef("catppuccin", "Catppuccin Mocha", 0xFFF5C2E7.toInt(), 0xFFCBA6F7.toInt(), 0xFF181825.toInt(), 0xFF1E1E2E.toInt()),
        ThemeDef("sunset", "Solar Sunset", 0xFFFF5E36.toInt(), 0xFFFFAA00.toInt(), 0xFF1F0D0A.toInt(), 0xFF35150C.toInt()),
        ThemeDef("oled", "Midnight OLED", 0xFFF8FAFC.toInt(), 0xFF94A3B8.toInt(), 0xFF000000.toInt(), 0xFF000000.toInt()),
        ThemeDef("teal", "Teal Classic", 0xFF4ECDC4.toInt(), 0xFF45B7AF.toInt(), 0xFF0E2322.toInt(), 0xFF153331.toInt()),
        ThemeDef("purple", "Amethyst Purple", 0xFF9B5DE5.toInt(), 0xFFB47EFF.toInt(), 0xFF1A102A.toInt(), 0xFF28163D.toInt()),
        ThemeDef("orange", "Tangerine Orange", 0xFFFF8A3D.toInt(), 0xFFFFA96B.toInt(), 0xFF24130A.toInt(), 0xFF381C0E.toInt()),
        ThemeDef("pink", "Bubblegum Pink", 0xFFF15BB5.toInt(), 0xFFFF85CB.toInt(), 0xFF250F1D.toInt(), 0xFF38142A.toInt()),
        ThemeDef("wallpaper", "Wallpaper (Dynamic)", 0xFF4ECDC4.toInt(), 0xFF45B7AF.toInt(), 0xFF101418.toInt(), 0xFF1A2028.toInt()),
        ThemeDef("custom", "Custom Hex", 0xFF2EA043.toInt(), 0xFF56D364.toInt(), 0xFF0D1117.toInt(), 0xFF161B22.toInt())
    )

    private val FONT_BOLD = Typeface.create("sans-serif", Typeface.BOLD)
    private val FONT_MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val FONT_REGULAR = Typeface.create("sans-serif", Typeface.NORMAL)

    fun themeConfig(c: Context, p: Prefs): ThemeDef {
        val base = THEMES.find { it.id == p.theme } ?: THEMES[0]
        return when (p.theme) {
            "wallpaper" -> {
                val acc = if (Build.VERSION.SDK_INT >= 31) c.getColor(android.R.color.system_accent1_400) else base.primary
                ThemeDef("wallpaper", "Wallpaper (Dynamic)", acc, mix(acc, Color.WHITE, 0.3f), mix(acc, Color.BLACK, 0.88f), mix(acc, Color.BLACK, 0.96f))
            }
            "custom" -> {
                val col = try { Color.parseColor(p.custom) } catch (e: Exception) { base.primary }
                ThemeDef("custom", "Custom Hex", col, mix(col, Color.WHITE, 0.3f), mix(col, Color.BLACK, 0.85f), mix(col, Color.BLACK, 0.95f))
            }
            else -> base
        }
    }

    fun themeColor(c: Context, p: Prefs): Int = themeConfig(c, p).primary

    fun mix(a: Int, b: Int, t: Float): Int = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()
    )

    fun fmt(h: Int, m: Int) = String.format("%d:%02d %s", if (h % 12 == 0) 12 else h % 12, m, if (h < 12) "AM" else "PM")

    fun render(c: Context, p: Prefs): Bitmap {
        val w = 880
        val h = 400
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val st = Streak.compute(p)
        val theme = themeConfig(c, p)
        val th = theme.primary
        val pt = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)

        // Card background gradient
        pt.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), theme.bgStart, theme.bgEnd, Shader.TileMode.CLAMP)
        cv.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 48f, 48f, pt)
        pt.shader = null

        // Glassmorphic subtle border
        pt.style = Paint.Style.STROKE
        pt.strokeWidth = 2.5f
        pt.color = Color.argb(45, 255, 255, 255)
        cv.drawRoundRect(RectF(1.25f, 1.25f, w - 1.25f, h - 1.25f), 48f, 48f, pt)
        pt.style = Paint.Style.FILL
        pt.color = Color.WHITE

        val charDef = CHARACTERS.find { it.id == p.mascot } ?: CHARACTERS[0]
        val charBmp = if (charDef.resId != 0) {
            try { BitmapFactory.decodeResource(c.resources, charDef.resId) } catch (e: Exception) { null }
        } else null

        val x0 = 385f
        val y0 = 96f
        val cols = 18
        val cell = 20f
        val gap = 6f

        if (charBmp != null) {
            // ==========================================
            // BIG PROMINENT CHARACTER (Occupy Left Half)
            // ==========================================
            val now = System.currentTimeMillis()
            val timeSinceTap = now - p.lastWidgetTapTime
            val isTappedRecently = timeSinceTap in 0..4500L
            val isUrgent = st.minsLeft in 0..120 && !st.done

            // Interactive lively bounce & tilt physics on tap or idle breathing
            val (bounceOffset, tiltAngle) = if (timeSinceTap in 0..1200L) {
                val t = timeSinceTap / 1200f
                val yOff = (-32f * (1f - t) * Math.sin(t * Math.PI * 2.5)).toFloat()
                val ang = (5f * (1f - t) * Math.sin(t * Math.PI * 3)).toFloat()
                Pair(yOff, ang)
            } else {
                val idleY = (Math.sin((now / 1200.0) % (2 * Math.PI)) * 2.5f).toFloat()
                Pair(idleY, 0f)
            }

            // Big character dimensions filling left half
            val maxH = 340f
            val maxW = 340f
            val scale = Math.min(maxW / charBmp.width.toFloat(), maxH / charBmp.height.toFloat())
            val charW = charBmp.width * scale
            val charH = charBmp.height * scale
            val charX = 20f + (350f - charW) / 2f
            val charY = 25f + (345f - charH) + bounceOffset

            // 1. Realistic 3D Ground Contact Shadow (Soft Radial Gradient Ellipse)
            val shadowCX = charX + charW / 2f
            val shadowCY = 25f + 345f + 4f
            val shadowRadiusX = charW * 0.44f * (1f - (bounceOffset / -32f) * 0.25f).coerceIn(0.6f, 1f)
            val shadowRadiusY = 15f

            cv.save()
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    shadowCX, shadowCY, shadowRadiusX,
                    intArrayOf(Color.argb(175, 0, 0, 0), Color.argb(60, 0, 0, 0), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.6f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            cv.scale(1.0f, shadowRadiusY / shadowRadiusX, shadowCX, shadowCY)
            cv.drawCircle(shadowCX, shadowCY, shadowRadiusX, shadowPaint)
            cv.restore()

            // 2. Realistic 3D Soft Ambient Glow Behind Character
            val glowColor = if (isUrgent) 0xFFD90429.toInt() else th
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    charX + charW / 2f, charY + charH * 0.45f, charW * 0.75f,
                    Color.argb(if (isUrgent) 90 else 70, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            cv.drawCircle(charX + charW / 2f, charY + charH * 0.45f, charW * 0.75f, glowPaint)

            // 3. Draw Big Character (Half the widget!) with interactive tilt
            cv.save()
            if (tiltAngle != 0f) {
                cv.rotate(tiltAngle, charX + charW / 2f, charY + charH / 2f)
            }
            val charPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
                alpha = 255
            }
            cv.drawBitmap(charBmp, null, RectF(charX, charY, charX + charW, charY + charH), charPaint)
            cv.restore()

            // 4. Celebratory energy stars when goal completed
            if (st.todayCommits > 0) {
                drawActiveParticles(cv, charX, charY, charW, charH)
            }

            // 5. Interactive Character Speech Bubble & Reminder Activity
            val leftMinStr = if (st.minsLeft >= 60) "${st.minsLeft / 60}h ${st.minsLeft % 60}m" else "${st.minsLeft}m"
            val bubbleText = when {
                isTappedRecently && st.todayCommits > 0 -> "🔥 Goal Done! (${st.todayCommits} commits)"
                isTappedRecently && st.todayCommits == 0 -> "⚡ Commit before ${fmt(p.hour, p.minute)}!"
                isUrgent -> "⚠️ Only $leftMinStr left! Commit now"
                st.minsLeft < 0 && !st.done -> "💤 Streak lost! Commit to restart"
                st.todayCommits > 0 -> "✓ Streak Safe! 🔥"
                else -> "Ready to code? 🚀"
            }
            drawSpeechBubble(cv, bubbleText, charX + charW / 2f, charY + 8f, isUrgent)

            // 6. Urgency Alert Badge on character when deadline approaches
            if (isUrgent) {
                drawAlertBadge(cv, charX + charW - 14f, charY + 28f)
            }

            // ==========================================
            // RIGHT HALF: Streak Count Above Graph
            // ==========================================
            flame(cv, x0, 20f, theme, 0.62f)

            pt.color = Color.WHITE
            pt.typeface = FONT_BOLD
            pt.textSize = 58f
            pt.setShadowLayer(5f, 0f, 2f, Color.argb(180, 0, 0, 0))
            val streakStr = st.streak.toString()
            cv.drawText(streakStr, x0 + 64f, 68f, pt)

            val streakNumWidth = pt.measureText(streakStr)
            pt.typeface = FONT_BOLD
            pt.textSize = 23f
            pt.color = Color.argb(230, 255, 255, 255)
            val bestText = if (st.longestStreak > 0) "DAY STREAK  •  BEST ${st.longestStreak}d" else "DAY STREAK"
            cv.drawText(bestText, x0 + 74f + streakNumWidth, 64f, pt)

        } else {
            // ==========================================
            // MINIMALIST MODE (No Character)
            // ==========================================
            flame(cv, 60f, 85f, theme, 1.35f)

            pt.color = Color.WHITE
            pt.typeface = FONT_BOLD
            pt.textSize = 120f
            pt.setShadowLayer(6f, 0f, 3f, Color.argb(180, 0, 0, 0))
            cv.drawText(st.streak.toString(), 200f, 205f, pt)

            pt.typeface = FONT_BOLD
            pt.textSize = 24f
            pt.color = Color.argb(230, 255, 255, 255)
            val bestText = if (st.longestStreak > 0) "DAY STREAK  •  BEST ${st.longestStreak}d" else "DAY STREAK"
            cv.drawText(bestText, 62f, 265f, pt)

            // Header above graph in minimalist mode
            pt.typeface = FONT_BOLD
            pt.textSize = 24f
            pt.color = Color.argb(230, 255, 255, 255)
            val headerText = "GitHub Contribution Activity"
            cv.drawText(headerText, x0, 68f, pt)
        }

        // ==========================================
        // 18-WEEK CONTRIBUTION HEATMAP GRAPH
        // ==========================================
        pt.clearShadowLayer()
        val today = LocalDate.now()
        val dow = today.dayOfWeek.value % 7
        val start = today.minusDays((dow + 7 * (cols - 1)).toLong())
        val alpha = intArrayOf(35, 110, 160, 210, 255)

        for (col in 0 until cols) for (row in 0..6) {
            val date = start.plusDays((col * 7 + row).toLong())
            if (date.isAfter(today)) continue
            val lv = st.data[date.toString()] ?: 0
            pt.style = Paint.Style.FILL
            pt.color = if (lv == 0) Color.argb(35, 255, 255, 255) else {
                val base = if (lv == 4) mix(th, Color.WHITE, 0.25f) else th
                Color.argb(alpha[lv], Color.red(base), Color.green(base), Color.blue(base))
            }
            val r = RectF(x0 + col * (cell + gap), y0 + row * (cell + gap), x0 + col * (cell + gap) + cell, y0 + row * (cell + gap) + cell)
            cv.drawRoundRect(r, 5f, 5f, pt)

            if (date == today) {
                pt.style = Paint.Style.STROKE; pt.strokeWidth = 3f; pt.color = Color.WHITE
                cv.drawRoundRect(r, 5f, 5f, pt)
            }
        }

        // ==========================================
        // STATS & TODAY'S COMMITS BELOW THE CHART
        // ==========================================
        pt.style = Paint.Style.FILL
        pt.setShadowLayer(4f, 0f, 2f, Color.argb(170, 0, 0, 0))

        val todayStr = if (st.todayCommits > 0) "${st.todayCommits} ${if (st.todayCommits == 1) "commit" else "commits"} today" else "0 commits today"
        val countText = "$todayStr  •  ${p.totalContributions.coerceAtLeast(st.totalContributions)} total"
        pt.typeface = FONT_BOLD
        pt.textSize = 24f
        pt.color = Color.WHITE
        cv.drawText(countText, x0, 318f, pt)

        // Goal status line below graph
        if (p.user.isBlank() && p.token.isBlank()) {
            pt.textSize = 21f
            pt.typeface = FONT_MEDIUM
            pt.color = 0xFF58A6FF.toInt()
            cv.drawText("⚡ Connect your GitHub account in the app", x0, 356f, pt)
        } else if (st.todayCommits > 0) {
            pt.textSize = 21f
            pt.typeface = FONT_BOLD
            pt.color = 0xFF4ADE80.toInt()
            cv.drawText("✓ Daily streak goal completed!", x0, 356f, pt)
        } else {
            val isDue = st.minsLeft in 0..120
            val leftStr = if (st.minsLeft >= 60) "${st.minsLeft / 60}h ${st.minsLeft % 60}m" else "${st.minsLeft}m"
            val subMsg = if (st.minsLeft >= 0) "Daily goal pending • Due ${fmt(p.hour, p.minute)} ($leftStr left)" else "Daily streak missed • Commit now to restart"
            pt.textSize = 21f
            pt.typeface = FONT_BOLD
            pt.color = if (isDue) 0xFFFFC107.toInt() else Color.argb(220, 255, 255, 255)
            cv.drawText(subMsg, x0, 356f, pt)
        }

        pt.clearShadowLayer()
        return bmp
    }

    private fun drawActiveParticles(cv: Canvas, x: Float, y: Float, w: Float, h: Float) {
        val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xFFFFD166.toInt()
        }
        drawDiamond(cv, x + w * 0.85f, y + 10f, 6.5f, pt)
        drawDiamond(cv, x + 8f, y + 25f, 4.5f, pt)
        drawDiamond(cv, x + w * 0.95f, y + h * 0.4f, 5.5f, pt)
    }

    private fun drawDiamond(cv: Canvas, cx: Float, cy: Float, r: Float, pt: Paint) {
        val path = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r * 0.6f, cy)
            lineTo(cx, cy + r)
            lineTo(cx - r * 0.6f, cy)
            close()
        }
        cv.drawPath(path, pt)
    }

    private fun flame(cv: Canvas, x: Float, y: Float, theme: ThemeDef, scale: Float = 1.0f) {
        val outer = Path().apply {
            moveTo(50f, 0f); cubicTo(62f, 26f, 96f, 44f, 90f, 72f); cubicTo(86f, 94f, 68f, 100f, 50f, 100f)
            cubicTo(30f, 100f, 10f, 92f, 10f, 68f); cubicTo(10f, 50f, 26f, 40f, 34f, 20f)
            cubicTo(40f, 30f, 44f, 38f, 46f, 48f); cubicTo(54f, 34f, 56f, 16f, 50f, 0f); close()
        }
        val inner = Path().apply {
            moveTo(50f, 46f); cubicTo(58f, 60f, 74f, 66f, 70f, 82f); cubicTo(67f, 94f, 58f, 98f, 50f, 98f)
            cubicTo(40f, 98f, 28f, 94f, 28f, 82f); cubicTo(28f, 70f, 44f, 64f, 50f, 46f); close()
        }
        cv.save(); cv.translate(x, y); cv.scale(scale, scale)
        val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(20f, 0f, 80f, 100f, 0xFFFF7A00.toInt(), 0xFFFF3D00.toInt(), Shader.TileMode.CLAMP)
        }
        val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(30f, 40f, 70f, 100f, 0xFFFFE066.toInt(), 0xFFFFB703.toInt(), Shader.TileMode.CLAMP)
        }
        cv.drawPath(outer, outerPaint)
        cv.drawPath(inner, innerPaint)
        cv.restore()
    }

    private fun drawSpeechBubble(cv: Canvas, text: String, cx: Float, targetY: Float, isUrgent: Boolean) {
        val pt = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
        pt.typeface = FONT_BOLD
        pt.textSize = 18f
        val tw = pt.measureText(text)
        val padH = 14f
        val bubbleW = (tw + padH * 2).coerceAtMost(330f)
        val bubbleH = 32f
        val maxLeft = (370f - bubbleW).coerceAtLeast(16f)
        val left = (cx - bubbleW / 2f).coerceIn(16f, maxLeft)
        val right = left + bubbleW
        val top = (targetY - bubbleH - 7f).coerceAtLeast(10f)
        val bottom = top + bubbleH

        // Drop shadow for depth
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(160, 0, 0, 0)
        }
        cv.drawRoundRect(RectF(left, top + 2f, right, bottom + 2f), 12f, 12f, shadowPaint)

        // Bubble Fill
        val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = if (isUrgent) 0xFFD90429.toInt() else 0xFF1E293B.toInt()
        }
        val bubbleRect = RectF(left, top, right, bottom)
        cv.drawRoundRect(bubbleRect, 12f, 12f, bubblePaint)

        // Border
        bubblePaint.style = Paint.Style.STROKE
        bubblePaint.strokeWidth = 2f
        bubblePaint.color = if (isUrgent) 0xFFFFB703.toInt() else Color.argb(130, 255, 255, 255)
        cv.drawRoundRect(bubbleRect, 12f, 12f, bubblePaint)

        // Pointer notch pointing towards character head
        val notchX = cx.coerceIn(left + 16f, right - 16f)
        val notchPath = Path().apply {
            moveTo(notchX - 5f, bottom)
            lineTo(notchX, bottom + 6f)
            lineTo(notchX + 5f, bottom)
            close()
        }
        bubblePaint.style = Paint.Style.FILL
        bubblePaint.color = if (isUrgent) 0xFFD90429.toInt() else 0xFF1E293B.toInt()
        cv.drawPath(notchPath, bubblePaint)

        // Text inside speech bubble
        pt.color = Color.WHITE
        pt.setShadowLayer(3f, 0f, 1f, Color.argb(180, 0, 0, 0))
        cv.drawText(text, left + padH, top + 22f, pt)
    }

    private fun drawAlertBadge(cv: Canvas, cx: Float, cy: Float) {
        val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, 24f, Color.argb(190, 230, 57, 70), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        cv.drawCircle(cx, cy, 24f, auraPaint)

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xFFD90429.toInt()
            setShadowLayer(4f, 0f, 2f, Color.argb(180, 0, 0, 0))
        }
        cv.drawCircle(cx, cy, 14f, badgePaint)

        badgePaint.style = Paint.Style.STROKE
        badgePaint.strokeWidth = 2f
        badgePaint.color = 0xFFFFB703.toInt()
        cv.drawCircle(cx, cy, 14f, badgePaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = Color.WHITE
            typeface = FONT_BOLD
            textSize = 17f
            textAlign = Paint.Align.CENTER
        }
        cv.drawText("!", cx, cy + 6f, textPaint)
    }
}
