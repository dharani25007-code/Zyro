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
        CharDef("fox_coding", "🦊 3D Coding Fox (Active)", R.drawable.char_fox_coding),
        CharDef("pika_3d", "⚡ 3D Coding Pikachu (Active)", R.drawable.char_pikachu_3d),
        CharDef("garfield_3d", "🐱 3D Programmer Garfield (Active)", R.drawable.char_garfield_3d),
        CharDef("fox", "🦊 3D Raincoat Fox", R.drawable.char_fox),
        CharDef("pikachu", "⚡ Classic Pikachu", R.drawable.char_pikachu),
        CharDef("garfield", "🐱 Classic Garfield", R.drawable.char_garfield),
        CharDef("tom", "🐱🐭 Tom & Jerry", R.drawable.char_tom),
        CharDef("doraemon", "🔔 Doraemon & Friends", R.drawable.char_doraemon),
        CharDef("mickey", "🐭 Mickey & Minnie", R.drawable.char_mickey),
        CharDef("mrbean", "🧸 Mr. Bean & Teddy", R.drawable.char_mrbean),
        CharDef("princesses", "👑 Disney Princesses", R.drawable.char_princesses),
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
        val pt = Paint(Paint.ANTI_ALIAS_FLAG)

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

        // Left Section: Flame, Streak Count, Best
        flame(cv, 40f, 32f, theme)

        pt.color = Color.WHITE; pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 105f
        cv.drawText(st.streak.toString(), 148f, 120f, pt)

        pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 23f; pt.color = Color.argb(200, 255, 255, 255)
        val bestText = if (st.longestStreak > 0) "DAY STREAK • BEST ${st.longestStreak}d" else "DAY STREAK"
        cv.drawText(bestText, 42f, 160f, pt)

        // Character Companion - PROMINENT BIG SIZE
        val charDef = CHARACTERS.find { it.id == p.mascot } ?: CHARACTERS[0]
        val charBmp = if (charDef.resId != 0) {
            try { BitmapFactory.decodeResource(c.resources, charDef.resId) } catch (e: Exception) { null }
        } else null

        val cardRect: RectF
        if (charBmp != null) {
            // Interactive movement & spring bounce on tap
            val now = System.currentTimeMillis()
            val timeSinceTap = now - p.lastWidgetTapTime
            val bounceOffset = if (timeSinceTap in 0..1200L) {
                val t = timeSinceTap / 1200f
                (-22f * (1f - t) * Math.sin(t * Math.PI * 3)).toFloat()
            } else {
                (Math.sin((now / 1200.0) % (2 * Math.PI)) * 2.5f).toFloat()
            }

            // Big character dimensions
            val maxH = 215f
            val maxW = 205f
            val scale = Math.min(maxW / charBmp.width.toFloat(), maxH / charBmp.height.toFloat())
            val charW = charBmp.width * scale
            val charH = charBmp.height * scale
            val charX = 30f + (maxW - charW) / 2f
            val charY = 165f + (maxH - charH) + bounceOffset

            // 1. Realistic 3D Ground Contact Shadow (Soft Radial Gradient Ellipse)
            val shadowCX = charX + charW / 2f
            val shadowCY = 165f + maxH + 4f
            val shadowRadiusX = charW * 0.44f
            val shadowRadiusY = 13f

            cv.save()
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    shadowCX, shadowCY, shadowRadiusX,
                    intArrayOf(Color.argb(165, 0, 0, 0), Color.argb(55, 0, 0, 0), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.6f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            cv.scale(1.0f, shadowRadiusY / shadowRadiusX, shadowCX, shadowCY)
            cv.drawCircle(shadowCX, shadowCY, shadowRadiusX, shadowPaint)
            cv.restore()

            // 2. Realistic 3D Soft Ambient Glow Behind Character
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    charX + charW / 2f, charY + charH * 0.45f, charW * 0.75f,
                    Color.argb(45, Color.red(th), Color.green(th), Color.blue(th)),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            cv.drawCircle(charX + charW / 2f, charY + charH * 0.45f, charW * 0.75f, glowPaint)

            // 3. Draw Big Character
            cv.drawBitmap(charBmp, null, RectF(charX, charY, charX + charW, charY + charH), pt)

            // 4. Celebratory energy stars when goal completed
            if (st.todayCommits > 0) {
                drawActiveParticles(cv, charX, charY, charW, charH)
            }

            // Compact status pill on the right of the big character
            cardRect = RectF(244f, 195f, 355f, 375f)
        } else {
            // Minimalist mode: full width card
            cardRect = RectF(38f, 205f, 345f, 370f)
        }

        // Draw Status Pill / Card
        pt.style = Paint.Style.FILL
        pt.color = Color.argb(35, 255, 255, 255)
        cv.drawRoundRect(cardRect, 20f, 20f, pt)

        pt.style = Paint.Style.STROKE
        pt.strokeWidth = 1.8f
        pt.color = Color.argb(40, 255, 255, 255)
        cv.drawRoundRect(cardRect, 20f, 20f, pt)
        pt.style = Paint.Style.FILL

        val hasChar = (charBmp != null)
        val padX = cardRect.left + (if (hasChar) 14f else 22f)

        if (hasChar) {
            // Compact vertical status pill next to big character
            if (p.user.isBlank() && p.token.isBlank()) {
                pt.color = 0xFF58A6FF.toInt()
                cv.drawCircle(cardRect.centerX(), 232f, 7f, pt)
                pt.color = Color.WHITE; pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 20f
                cv.drawText("SETUP", cardRect.centerX() - 32f, 268f, pt)
                pt.color = Color.argb(190, 255, 255, 255); pt.typeface = Typeface.DEFAULT; pt.textSize = 17f
                cv.drawText("Connect", cardRect.centerX() - 30f, 305f, pt)
                cv.drawText("in app", cardRect.centerX() - 22f, 332f, pt)
            } else if (st.todayCommits > 0) {
                pt.color = 0xFF2EA043.toInt()
                cv.drawCircle(cardRect.left + 22f, 230f, 7f, pt)
                pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 16f
                cv.drawText("ACTIVE", cardRect.left + 36f, 236f, pt)

                pt.color = Color.WHITE; pt.textSize = 38f
                cv.drawText(st.todayCommits.toString(), padX, 285f, pt)

                pt.color = Color.argb(220, 255, 255, 255); pt.typeface = Typeface.DEFAULT; pt.textSize = 19f
                val commitWord = if (st.todayCommits == 1) "commit" else "commits"
                cv.drawText(commitWord, padX, 316f, pt)

                pt.color = 0xFF56D364.toInt(); pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 17f
                cv.drawText("✓ Done", padX, 350f, pt)
            } else {
                val isDue = st.minsLeft in 0..120
                val dotColor = if (isDue) 0xFFFFB703.toInt() else Color.argb(200, 255, 255, 255)
                pt.color = dotColor
                cv.drawCircle(cardRect.left + 22f, 230f, 7f, pt)
                pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 15f
                cv.drawText("GOAL", cardRect.left + 36f, 236f, pt)

                pt.color = Color.WHITE; pt.textSize = 38f
                cv.drawText("0", padX, 285f, pt)

                pt.color = Color.argb(220, 255, 255, 255); pt.typeface = Typeface.DEFAULT; pt.textSize = 19f
                cv.drawText("today", padX, 316f, pt)

                val leftStr = if (st.minsLeft >= 60) "${st.minsLeft / 60}h" else "${st.minsLeft}m"
                val subMsg = if (st.minsLeft >= 0) "$leftStr left" else "Missed"
                pt.color = if (isDue) 0xFFFFB703.toInt() else Color.argb(190, 255, 255, 255)
                pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 17f
                cv.drawText(subMsg, padX, 350f, pt)
            }
        } else {
            // Full width card when no character
            if (p.user.isBlank() && p.token.isBlank()) {
                pt.color = 0xFF58A6FF.toInt()
                cv.drawCircle(padX + 5f, 248f, 7f, pt)
                pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 20f
                cv.drawText("SETUP", padX + 22f, 254f, pt)
                pt.color = Color.WHITE; pt.textSize = 28f
                cv.drawText("Connect Account", padX, 298f, pt)
                pt.color = Color.argb(180, 255, 255, 255); pt.typeface = Typeface.DEFAULT; pt.textSize = 20f
                cv.drawText("Open app to sync", padX, 332f, pt)
            } else if (st.todayCommits > 0) {
                pt.color = 0xFF2EA043.toInt()
                cv.drawCircle(padX + 5f, 248f, 7f, pt)
                pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 20f
                cv.drawText("ACTIVE TODAY", padX + 22f, 254f, pt)
                pt.color = Color.WHITE; pt.textSize = 32f
                val commitWord = if (st.todayCommits == 1) "commit" else "commits"
                cv.drawText("${st.todayCommits} $commitWord", padX, 298f, pt)
                pt.color = 0xFF56D364.toInt(); pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 21f
                cv.drawText("✓ Goal completed", padX, 332f, pt)
            } else {
                val isDue = st.minsLeft in 0..120
                val dotColor = if (isDue) 0xFFFFB703.toInt() else Color.argb(200, 255, 255, 255)
                pt.color = dotColor
                cv.drawCircle(padX + 5f, 248f, 7f, pt)
                pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 20f
                cv.drawText("DAILY GOAL PENDING", padX + 22f, 254f, pt)
                pt.color = Color.WHITE; pt.textSize = 30f
                cv.drawText("0 commits today", padX, 298f, pt)
                val leftStr = if (st.minsLeft >= 60) "${st.minsLeft / 60}h ${st.minsLeft % 60}m" else "${st.minsLeft}m"
                val subMsg = if (st.minsLeft >= 0) "Due ${fmt(p.hour, p.minute)} ($leftStr left)" else "Streak missed • Commit now"
                pt.color = if (isDue) 0xFFFFB703.toInt() else Color.argb(180, 255, 255, 255)
                pt.typeface = Typeface.DEFAULT; pt.textSize = 20f
                cv.drawText(subMsg, padX, 332f, pt)
            }
        }

        // Right Section: Contribution graph
        val x0 = 380f; val y0 = 110f; val cols = 18; val cell = 20f; val gap = 6f

        // Stats Header above graph
        pt.typeface = Typeface.DEFAULT_BOLD; pt.textSize = 24f; pt.color = Color.argb(215, 255, 255, 255)
        val todayStr = if (st.todayCommits > 0) "${st.todayCommits} ${if (st.todayCommits == 1) "commit" else "commits"} today" else "0 commits today"
        val countText = "$todayStr  •  ${st.thisWeekCommits} this week  •  ${p.totalContributions.coerceAtLeast(st.totalContributions)} total"
        cv.drawText(countText, x0, 75f, pt)

        // Draw 18-week contribution tiles (Spacious & Clean, no footer clutter!)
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
}
