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

object Renderer {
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

    fun render(c: Context, p: Prefs, targetW: Int = 880, targetH: Int = 400): Bitmap {
        val isCompact = targetW < 520
        val w = if (isCompact) 440 else targetW.coerceAtLeast(600)
        val h = targetH.coerceAtLeast(360)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val st = Streak.compute(p)
        val theme = themeConfig(c, p)
        val th = theme.primary
        val pt = Paint(Paint.ANTI_ALIAS_FLAG)

        // Card background gradient
        pt.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), theme.bgStart, theme.bgEnd, Shader.TileMode.CLAMP)
        cv.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 56f, 56f, pt)
        pt.shader = null

        // Glassmorphic subtle border
        pt.style = Paint.Style.STROKE
        pt.strokeWidth = 2.5f
        pt.color = Color.argb(45, 255, 255, 255)
        cv.drawRoundRect(RectF(1.25f, 1.25f, w - 1.25f, h - 1.25f), 56f, 56f, pt)
        pt.style = Paint.Style.FILL

        val today = LocalDate.now()
        val inspectedDate = if (p.inspectedDayOffset != 0) today.plusDays(p.inspectedDayOffset.toLong()) else null

        if (isCompact) {
            // --- COMPACT 2x2 DUOLINGO-STYLE LAYOUT ---
            flame(cv, 30f, 30f, theme)

            pt.color = Color.WHITE; pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 100f
            cv.drawText(st.streak.toString(), 135f, 115f, pt)

            pt.typeface = Typeface.DEFAULT; pt.textSize = 26f; pt.color = Color.argb(200, 255, 255, 255)
            val sub = if (st.longestStreak > 0) "day streak • best ${st.longestStreak}d" else "day streak"
            cv.drawText(sub, 36f, 160f, pt)

            val mascotX = 100f; val mascotY = 275f; val mascotR = 64f
            when (p.mascot) {
                "owl" -> mascotOwl(cv, mascotX, mascotY, mascotR, st.mood, th)
                "flame" -> mascotFlame(cv, mascotX, mascotY, mascotR, st.mood, th)
                else -> mascotOcto(cv, mascotX, mascotY, mascotR, st.mood, th)
            }

            pt.color = Color.WHITE; pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 28f
            val commitCount = if (st.todayCommits > 0) st.todayCommits else (st.counts[today.minusDays(1).toString()] ?: 0)
            val commitText = if (commitCount > 0) "$commitCount ${if (commitCount == 1) "commit" else "commits"}" else "0 commits"
            cv.drawText(commitText, 195f, 260f, pt)

            pt.typeface = Typeface.DEFAULT; pt.textSize = 24f; pt.color = Color.argb(210, 255, 255, 255)
            val status = if (st.done) "Done today! 🎉" else "${st.minsLeft}m left"
            cv.drawText(status, 195f, 295f, pt)

            pt.textSize = 20f; pt.color = Color.argb(160, 255, 255, 255)
            cv.drawText("Tap: stats • 2x: app", 36f, 365f, pt)

            return bmp
        }

        // --- FULL WIDE 4x2 / 4x3 LAYOUT ---
        flame(cv, 36f, 34f, theme)

        pt.color = Color.WHITE; pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 120f
        cv.drawText(st.streak.toString(), 150f, 130f, pt)

        pt.typeface = Typeface.DEFAULT; pt.textSize = 28f; pt.color = Color.argb(200, 255, 255, 255)
        val bestText = if (st.longestStreak > 0) "day streak • best ${st.longestStreak}d" else "day streak"
        cv.drawText(bestText, 40f, 180f, pt)

        val mascotX = 95f; val mascotY = 285f; val mascotR = 56f
        when (p.mascot) {
            "owl" -> mascotOwl(cv, mascotX, mascotY, mascotR, st.mood, th)
            "flame" -> mascotFlame(cv, mascotX, mascotY, mascotR, st.mood, th)
            else -> mascotOcto(cv, mascotX, mascotY, mascotR, st.mood, th)
        }

        val left = if (st.minsLeft >= 60) "${st.minsLeft / 60}h ${st.minsLeft % 60}m left" else "${st.minsLeft} min left"
        val activeCommits = if (st.todayCommits > 0) st.todayCommits else (st.counts[today.minusDays(1).toString()] ?: 0)
        val commitsTodayNote = if (activeCommits > 0) " ($activeCommits ${if (activeCommits == 1) "commit" else "commits"})" else ""
        val (l1, l2) = when (st.mood) {
            Mood.HAPPY -> "Done for" to "today! 🎉$commitsTodayNote"
            Mood.OK -> "Commit by" to fmt(p.hour, p.minute)
            Mood.WORRIED -> "Hurry up!" to left
            Mood.SLEEPY -> "Streak lost" to "Reset today"
        }.let { if (p.user.isBlank() && p.token.isBlank()) ("Open app" to "to set up") else it }

        pt.color = Color.WHITE; pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 30f
        cv.drawText(l1, 175f, 272f, pt)
        pt.textSize = 28f; pt.color = if (st.mood == Mood.WORRIED) 0xFFFFB703.toInt() else Color.argb(220, 255, 255, 255)
        cv.drawText(l2, 175f, 312f, pt)

        // Contribution graph
        val x0 = 380f; val y0 = 98f; val cols = 18; val cell = 20f; val gap = 6f
        pt.typeface = Typeface.DEFAULT; pt.textSize = 24f; pt.color = Color.argb(180, 255, 255, 255)

        if (inspectedDate != null) {
            val inspectedCount = st.counts[inspectedDate.toString()] ?: 0
            val monthName = inspectedDate.month.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)
            val dayStr = "$monthName ${inspectedDate.dayOfMonth}"
            val commitWord = if (inspectedCount == 1) "commit" else "commits"
            pt.color = 0xFF00F0FF.toInt()
            pt.typeface = Typeface.DEFAULT_BOLD
            cv.drawText("📅 $dayStr: $inspectedCount $commitWord (inspecting)", x0, 68f, pt)
        } else {
            pt.color = Color.argb(200, 255, 255, 255)
            pt.typeface = Typeface.DEFAULT_BOLD
            val countText = if (st.todayCommits > 0) "Today: ${st.todayCommits} commits  •  Week: ${st.thisWeekCommits}" else "Week: ${st.thisWeekCommits} commits  •  Total: ${p.totalContributions.coerceAtLeast(st.totalContributions)}"
            cv.drawText(countText, x0, 68f, pt)
        }

        pt.typeface = Typeface.DEFAULT; pt.textSize = 21f; pt.color = Color.argb(160, 255, 255, 255)
        val authBadge = if (p.token.isNotBlank()) "🔒 Auth • " else ""
        cv.drawText("${authBadge}Deadline ${fmt(p.hour, p.minute)} • 1-tap: stats, 2-tap: app", x0, 335f, pt)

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

            if (inspectedDate != null && date == inspectedDate) {
                pt.style = Paint.Style.STROKE; pt.strokeWidth = 4f; pt.color = 0xFF00F0FF.toInt()
                cv.drawRoundRect(RectF(r.left - 2, r.top - 2, r.right + 2, r.bottom + 2), 7f, 7f, pt)
            } else if (date == today) {
                pt.style = Paint.Style.STROKE; pt.strokeWidth = 3f; pt.color = Color.WHITE
                cv.drawRoundRect(r, 5f, 5f, pt)
            }
        }
        return bmp
    }

    private fun flame(cv: Canvas, x: Float, y: Float, theme: ThemeDef) {
        val outer = Path().apply {
            moveTo(50f, 0f); cubicTo(62f, 26f, 96f, 44f, 90f, 72f); cubicTo(86f, 94f, 68f, 100f, 50f, 100f)
            cubicTo(30f, 100f, 10f, 92f, 10f, 68f); cubicTo(10f, 50f, 26f, 40f, 34f, 20f)
            cubicTo(40f, 30f, 44f, 38f, 46f, 48f); cubicTo(54f, 34f, 56f, 16f, 50f, 0f); close()
        }
        val inner = Path().apply {
            moveTo(50f, 46f); cubicTo(58f, 60f, 74f, 66f, 70f, 82f); cubicTo(67f, 94f, 58f, 98f, 50f, 98f)
            cubicTo(40f, 98f, 28f, 94f, 28f, 82f); cubicTo(28f, 70f, 44f, 64f, 50f, 46f); close()
        }
        cv.save(); cv.translate(x, y)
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

    private fun mascotOcto(cv: Canvas, cx: Float, cy: Float, r: Float, mood: Mood, th: Int) {
        val bodyColor = if (mood == Mood.SLEEPY) mix(th, 0xFF8D99AE.toInt(), 0.4f) else mix(th, Color.WHITE, 0.22f)
        val innerEarColor = 0xFFFFCAD4.toInt()
        val darkInk = 0xFF1D2D44.toInt()
        val blushColor = Color.argb(90, 255, 90, 130)

        val pt = Paint(Paint.ANTI_ALIAS_FLAG)

        val leftEar = Path().apply {
            moveTo(cx - r * 0.78f, cy - r * 0.35f)
            lineTo(cx - r * 0.72f, cy - r * 1.12f)
            lineTo(cx - r * 0.22f, cy - r * 0.75f)
            close()
        }
        val rightEar = Path().apply {
            moveTo(cx + r * 0.78f, cy - r * 0.35f)
            lineTo(cx + r * 0.72f, cy - r * 1.12f)
            lineTo(cx + r * 0.22f, cy - r * 0.75f)
            close()
        }
        pt.color = bodyColor; pt.style = Paint.Style.FILL
        cv.drawPath(leftEar, pt)
        cv.drawPath(rightEar, pt)

        pt.color = innerEarColor
        val leftInner = Path().apply {
            moveTo(cx - r * 0.70f, cy - r * 0.40f)
            lineTo(cx - r * 0.66f, cy - r * 0.98f)
            lineTo(cx - r * 0.30f, cy - r * 0.72f)
            close()
        }
        val rightInner = Path().apply {
            moveTo(cx + r * 0.70f, cy - r * 0.40f)
            lineTo(cx + r * 0.66f, cy - r * 0.98f)
            lineTo(cx + r * 0.30f, cy - r * 0.72f)
            close()
        }
        cv.drawPath(leftInner, pt)
        cv.drawPath(rightInner, pt)

        pt.color = bodyColor
        cv.drawRoundRect(RectF(cx - r * 0.95f, cy - r * 0.82f, cx + r * 0.95f, cy + r * 0.92f), r * 0.85f, r * 0.85f, pt)

        pt.color = mix(bodyColor, Color.WHITE, 0.38f)
        cv.drawRoundRect(RectF(cx - r * 0.58f, cy - r * 0.15f, cx + r * 0.58f, cy + r * 0.82f), r * 0.5f, r * 0.5f, pt)

        pt.color = bodyColor
        cv.drawCircle(cx - r * 0.42f, cy + r * 0.88f, r * 0.18f, pt)
        cv.drawCircle(cx + r * 0.42f, cy + r * 0.88f, r * 0.18f, pt)

        if (mood == Mood.HAPPY || mood == Mood.OK) {
            pt.color = blushColor
            cv.drawCircle(cx - r * 0.52f, cy + r * 0.15f, r * 0.16f, pt)
            cv.drawCircle(cx + r * 0.52f, cy + r * 0.15f, r * 0.16f, pt)
        }

        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk; style = Paint.Style.STROKE; strokeWidth = 5f; strokeCap = Paint.Cap.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkInk; style = Paint.Style.FILL }

        val ex = r * 0.36f; val ey = cy - r * 0.12f

        when (mood) {
            Mood.HAPPY -> {
                for (s in listOf(-1f, 1f)) {
                    val x = cx + s * ex
                    cv.drawArc(RectF(x - 14f, ey - 10f, x + 14f, ey + 14f), 180f, 180f, false, line)
                }
                val mouthPath = Path().apply {
                    moveTo(cx - 16f, cy + 10f)
                    quadTo(cx, cy + 34f, cx + 16f, cy + 10f)
                    close()
                }
                cv.drawPath(mouthPath, fill)
                val tongue = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF6B6B.toInt() }
                cv.drawCircle(cx, cy + 24f, 8f, tongue)

                line.strokeWidth = 6f
                cv.drawLine(cx - r * 0.8f, cy + 10f, cx - r * 1.05f, cy - 20f, line)
                cv.drawLine(cx + r * 0.8f, cy + 10f, cx + r * 1.05f, cy - 20f, line)
            }
            Mood.OK -> {
                for (s in listOf(-1f, 1f)) {
                    val x = cx + s * ex
                    cv.drawCircle(x, ey, 10f, fill)
                    pt.color = Color.WHITE
                    cv.drawCircle(x - 3f, ey - 3f, 3.5f, pt)
                    cv.drawCircle(x + 3f, ey + 3f, 1.5f, pt)
                }
                cv.drawArc(RectF(cx - 14f, cy + 10f, cx, cy + 24f), 0f, 160f, false, line)
                cv.drawArc(RectF(cx, cy + 10f, cx + 14f, cy + 24f), 20f, 160f, false, line)
            }
            Mood.WORRIED -> {
                for (s in listOf(-1f, 1f)) {
                    val x = cx + s * ex
                    cv.drawCircle(x, ey, 8f, fill)
                    cv.drawCircle(x - 2f, ey - 2f, 2.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                    cv.drawLine(x - s * 14f, ey - 20f, x + s * 10f, ey - 12f, line)
                }
                val wave = Path().apply {
                    moveTo(cx - 14f, cy + 22f)
                    quadTo(cx - 7f, cy + 16f, cx, cy + 22f)
                    quadTo(cx + 7f, cy + 28f, cx + 14f, cy + 22f)
                }
                cv.drawPath(wave, line)

                val drop = Path().apply {
                    moveTo(cx + r * 0.72f, cy - r * 0.55f)
                    cubicTo(cx + r * 0.85f, cy - r * 0.35f, cx + r * 0.82f, cy - r * 0.15f, cx + r * 0.70f, cy - r * 0.15f)
                    cubicTo(cx + r * 0.58f, cy - r * 0.15f, cx + r * 0.55f, cy - r * 0.35f, cx + r * 0.72f, cy - r * 0.55f)
                    close()
                }
                cv.drawPath(drop, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF48CAE4.toInt() })
                cv.drawCircle(cx + r * 0.68f, cy - r * 0.25f, 2.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            }
            Mood.SLEEPY -> {
                for (s in listOf(-1f, 1f)) {
                    val x = cx + s * ex
                    cv.drawArc(RectF(x - 12f, ey - 14f, x + 12f, ey + 4f), 0f, 180f, false, line)
                }
                cv.drawCircle(cx, cy + 20f, 5f, fill)

                val cap = Path().apply {
                    moveTo(cx - r * 0.8f, cy - r * 0.45f)
                    lineTo(cx - r * 0.15f, cy - r * 0.95f)
                    lineTo(cx - r * 1.15f, cy - r * 1.1f)
                    close()
                }
                cv.drawPath(cap, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF7209B7.toInt() })
                cv.drawCircle(cx - r * 1.15f, cy - r * 1.1f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

                val zPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD
                }
                zPaint.textSize = 28f; cv.drawText("Z", cx + r * 0.65f, cy - r * 0.65f, zPaint)
                zPaint.textSize = 20f; cv.drawText("z", cx + r * 0.88f, cy - r * 0.95f, zPaint)
            }
        }
    }

    private fun mascotOwl(cv: Canvas, cx: Float, cy: Float, r: Float, mood: Mood, th: Int) {
        val owlGreen = if (mood == Mood.SLEEPY) mix(th, 0xFF6B705C.toInt(), 0.4f) else mix(0xFF58CC02.toInt(), th, 0.25f)
        val darkInk = 0xFF1B263B.toInt()
        val pt = Paint(Paint.ANTI_ALIAS_FLAG)

        val leftTuft = Path().apply {
            moveTo(cx - r * 0.8f, cy - r * 0.4f); lineTo(cx - r * 0.85f, cy - r * 1.05f); lineTo(cx - r * 0.35f, cy - r * 0.85f); close()
        }
        val rightTuft = Path().apply {
            moveTo(cx + r * 0.8f, cy - r * 0.4f); lineTo(cx + r * 0.85f, cy - r * 1.05f); lineTo(cx + r * 0.35f, cy - r * 0.85f); close()
        }
        pt.color = owlGreen
        cv.drawPath(leftTuft, pt); cv.drawPath(rightTuft, pt)

        cv.drawOval(RectF(cx - r * 0.92f, cy - r * 0.82f, cx + r * 0.92f, cy + r * 0.92f), pt)

        pt.color = mix(owlGreen, Color.WHITE, 0.4f)
        cv.drawOval(RectF(cx - r * 0.62f, cy - r * 0.1f, cx + r * 0.62f, cy + r * 0.82f), pt)

        pt.color = 0xFFFF9F1C.toInt()
        cv.drawCircle(cx - r * 0.35f, cy + r * 0.9f, r * 0.15f, pt)
        cv.drawCircle(cx + r * 0.35f, cy + r * 0.9f, r * 0.15f, pt)

        val ex = r * 0.38f; val ey = cy - r * 0.2f
        pt.color = Color.WHITE
        cv.drawCircle(cx - ex, ey, r * 0.32f, pt)
        cv.drawCircle(cx + ex, ey, r * 0.32f, pt)

        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk; style = Paint.Style.STROKE; strokeWidth = 5f; strokeCap = Paint.Cap.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkInk; style = Paint.Style.FILL }

        when (mood) {
            Mood.HAPPY -> {
                for (s in listOf(-1f, 1f)) {
                    val x = cx + s * ex
                    cv.drawCircle(x, ey, 11f, fill)
                    cv.drawCircle(x - 3f, ey - 3f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                }
                val beak = Path().apply {
                    moveTo(cx - 14f, ey + 10f); lineTo(cx + 14f, ey + 10f); lineTo(cx, ey + 30f); close()
                }
                cv.drawPath(beak, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF9F1C.toInt() })
                pt.color = owlGreen
                cv.drawOval(RectF(cx - r * 1.25f, cy - r * 0.6f, cx - r * 0.7f, cy + r * 0.2f), pt)
                cv.drawOval(RectF(cx + r * 0.7f, cy - r * 0.6f, cx + r * 1.25f, cy + r * 0.2f), pt)
            }
            Mood.OK -> {
                for (s in listOf(-1f, 1f)) {
                    val x = cx + s * ex
                    cv.drawCircle(x, ey, 9f, fill)
                    cv.drawCircle(x - 2f, ey - 2f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                }
                val beak = Path().apply {
                    moveTo(cx - 10f, ey + 10f); lineTo(cx + 10f, ey + 10f); lineTo(cx, ey + 24f); close()
                }
                cv.drawPath(beak, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF9F1C.toInt() })
            }
            Mood.WORRIED -> {
                for (s in listOf(-1f, 1f)) {
                    val x = cx + s * ex
                    cv.drawCircle(x, ey, 6f, fill)
                }
                val beak = Path().apply {
                    moveTo(cx - 12f, ey + 12f); lineTo(cx + 12f, ey + 12f); lineTo(cx, ey + 26f); close()
                }
                cv.drawPath(beak, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF9F1C.toInt() })
                cv.drawCircle(cx + r * 0.75f, cy - r * 0.35f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF48CAE4.toInt() })
            }
            Mood.SLEEPY -> {
                for (s in listOf(-1f, 1f)) {
                    val x = cx + s * ex
                    cv.drawArc(RectF(x - 12f, ey - 8f, x + 12f, ey + 12f), 0f, 180f, false, line)
                }
                val beak = Path().apply {
                    moveTo(cx - 8f, ey + 12f); lineTo(cx + 8f, ey + 12f); lineTo(cx, ey + 22f); close()
                }
                cv.drawPath(beak, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF9F1C.toInt() })
                val zPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 26f; typeface = Typeface.DEFAULT_BOLD }
                cv.drawText("Z", cx + r * 0.65f, cy - r * 0.7f, zPaint)
            }
        }
    }

    private fun mascotFlame(cv: Canvas, cx: Float, cy: Float, r: Float, mood: Mood, th: Int) {
        val pt = Paint(Paint.ANTI_ALIAS_FLAG)
        val outerFlame = Path().apply {
            moveTo(cx, cy - r * 1.25f)
            cubicTo(cx + r * 0.5f, cy - r * 0.7f, cx + r * 1.05f, cy - r * 0.2f, cx + r * 0.95f, cy + r * 0.55f)
            cubicTo(cx + r * 0.85f, cy + r * 0.95f, cx + r * 0.4f, cy + r * 1.05f, cx, cy + r * 1.05f)
            cubicTo(cx - r * 0.4f, cy + r * 1.05f, cx - r * 0.85f, cy + r * 0.95f, cx - r * 0.95f, cy + r * 0.55f)
            cubicTo(cx - r * 1.05f, cy - r * 0.2f, cx - r * 0.5f, cy - r * 0.7f, cx, cy - r * 1.25f)
            close()
        }
        pt.shader = LinearGradient(cx, cy - r, cx, cy + r, 0xFFFF7A00.toInt(), 0xFFFF0055.toInt(), Shader.TileMode.CLAMP)
        cv.drawPath(outerFlame, pt)
        pt.shader = null

        val innerFlame = Path().apply {
            moveTo(cx, cy - r * 0.65f)
            cubicTo(cx + r * 0.35f, cy - r * 0.3f, cx + r * 0.55f, cy + r * 0.1f, cx + r * 0.5f, cy + r * 0.65f)
            cubicTo(cx + r * 0.4f, cy + r * 0.85f, cx, cy + r * 0.85f, cx, cy + r * 0.85f)
            cubicTo(cx, cy + r * 0.85f, cx - r * 0.4f, cy + r * 0.85f, cx - r * 0.5f, cy + r * 0.65f)
            cubicTo(cx - r * 0.55f, cy + r * 0.1f, cx - r * 0.35f, cy - r * 0.3f, cx, cy - r * 0.65f)
            close()
        }
        pt.shader = LinearGradient(cx, cy - r * 0.5f, cx, cy + r * 0.8f, 0xFFFFE066.toInt(), 0xFFFF9F1C.toInt(), Shader.TileMode.CLAMP)
        cv.drawPath(innerFlame, pt)
        pt.shader = null

        val darkInk = 0xFF2B0938.toInt()
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkInk; style = Paint.Style.FILL }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk; style = Paint.Style.STROKE; strokeWidth = 5f; strokeCap = Paint.Cap.ROUND
        }

        val ex = r * 0.32f; val ey = cy + r * 0.15f
        when (mood) {
            Mood.HAPPY -> {
                for (s in listOf(-1f, 1f)) cv.drawArc(RectF(cx + s * ex - 10f, ey - 10f, cx + s * ex + 10f, ey + 10f), 180f, 180f, false, line)
                cv.drawArc(RectF(cx - 14f, ey + 8f, cx + 14f, ey + 24f), 0f, 180f, false, line)
            }
            Mood.OK -> {
                for (s in listOf(-1f, 1f)) {
                    cv.drawCircle(cx + s * ex, ey, 8f, fill)
                    cv.drawCircle(cx + s * ex - 2f, ey - 2f, 2.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                }
                cv.drawArc(RectF(cx - 10f, ey + 8f, cx + 10f, ey + 20f), 0f, 180f, false, line)
            }
            Mood.WORRIED -> {
                for (s in listOf(-1f, 1f)) cv.drawCircle(cx + s * ex, ey, 6f, fill)
                cv.drawArc(RectF(cx - 12f, ey + 14f, cx + 12f, ey + 26f), 180f, 180f, false, line)
                cv.drawCircle(cx + r * 0.65f, ey - 14f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF48CAE4.toInt() })
            }
            Mood.SLEEPY -> {
                for (s in listOf(-1f, 1f)) cv.drawArc(RectF(cx + s * ex - 10f, ey - 8f, cx + s * ex + 10f, ey + 8f), 0f, 180f, false, line)
                cv.drawCircle(cx, ey + 14f, 4f, fill)
                val z = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 24f; typeface = Typeface.DEFAULT_BOLD }
                cv.drawText("Z", cx + r * 0.6f, cy - r * 0.6f, z)
            }
        }
    }
}
