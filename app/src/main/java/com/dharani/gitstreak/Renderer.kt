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
        CharDef("pika_3d", "⚡ 3D Coding Pikachu", R.drawable.char_pikachu_3d),
        CharDef("fox_coding", "🦊 3D Coding Fox", R.drawable.char_fox_coding),
        CharDef("panda", "🐼 3D Cyber Panda", R.drawable.char_panda),
        CharDef("shiba", "🐕 3D Shiba Inu Dev", R.drawable.char_shiba),
        CharDef("mouse", "🐭 3D Tech Mouse", R.drawable.char_mouse),
        CharDef("garfield_3d", "🐱 3D Programmer Garfield", R.drawable.char_garfield_3d),
        CharDef("dragon", "🐉 3D Baby Dragon Dev", R.drawable.char_dragon),
        CharDef("otter", "🦦 3D Cyber Otter Coder", R.drawable.char_otter),
        CharDef("robot", "🤖 3D Cyber Android Coder", R.drawable.char_robot),
        CharDef("doraemon", "🔔 3D Doraemon Coder", R.drawable.char_doraemon),
        CharDef("dexter", "🔬 3D Dexter Genius Coder", R.drawable.char_dexter),
        CharDef("tom", "🐱 3D Cyber Cat", R.drawable.char_tom),
        CharDef("fox", "🦊 3D Raincoat Fox", R.drawable.char_fox),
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

    private val FONT_BOLD by lazy { Typeface.create("sans-serif", Typeface.BOLD) }
    private val FONT_MEDIUM by lazy { Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    private val FONT_REGULAR by lazy { Typeface.create("sans-serif", Typeface.NORMAL) }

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

    fun resolveMascotId(mascot: String): String = when (mascot) {
        "mickey" -> "mouse"
        "mrbean" -> "panda"
        "pikachu" -> "pika_3d"
        "garfield" -> "garfield_3d"
        "cat" -> "tom"
        else -> mascot
    }

    fun render(c: Context, p: Prefs, animStage: Int = 0): Bitmap {
        val w = 880
        val h = 480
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

        // Glassmorphic top specular highlight
        pt.shader = LinearGradient(0f, 0f, 0f, 70f, Color.argb(28, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        cv.drawRoundRect(RectF(0f, 0f, w.toFloat(), 70f), 48f, 48f, pt)
        pt.shader = null

        // Glassmorphic subtle border
        pt.style = Paint.Style.STROKE
        pt.strokeWidth = 2.5f
        pt.color = Color.argb(45, 255, 255, 255)
        cv.drawRoundRect(RectF(1.25f, 1.25f, w - 1.25f, h - 1.25f), 48f, 48f, pt)
        pt.style = Paint.Style.FILL
        pt.color = Color.WHITE

        val mascotId = resolveMascotId(p.mascot)
        val charDef = CHARACTERS.find { it.id == mascotId } ?: CHARACTERS[0]
        val charBmp = if (charDef.resId != 0) {
            try { BitmapFactory.decodeResource(c.resources, charDef.resId) } catch (e: Exception) { null }
        } else null

        val x0 = 385f
        val y0 = 120f
        val cols = 18
        val cell = 20f
        val gap = 6f

        if (charBmp != null) {
            // ========================================================
            // BIG PROMINENT 3D CHARACTER (Occupy Left Half)
            // Duolingo-style Squash & Stretch + Emotional Performance
            // ========================================================
            val now = System.currentTimeMillis()
            val timeSinceTap = now - p.lastWidgetTapTime
            val isUrgent = st.minsLeft in -5..120 && !st.done
            val isDoneToday = st.done || st.todayCommits > 0
            val isMissed = st.minsLeft < -5 && !st.done

            // Multi-phase Duolingo-style Squash-and-Stretch calculation
            val (bounceOffset, tiltAngle, stretchX, stretchY, activityBubble) = when {
                animStage == 1 -> {
                    // Frame 1: High Spring Launch / Leap into the air!
                    Pent(-45f, 7.5f, 0.88f, 1.20f, "🚀 LEAP! Let's code!")
                }
                animStage == 2 -> {
                    // Frame 2: Apex Float & Cheer wave!
                    Pent(-38f, -6.0f, 0.96f, 1.08f, "✨ Keep the fire burning!")
                }
                animStage == 3 -> {
                    // Frame 3: Touchdown landing impact squash!
                    Pent(7f, 0f, 1.18f, 0.84f, "💥 BOOM! Syncing...")
                }
                animStage == 4 -> {
                    // Frame 4: Settled proud stance with live stats reaction!
                    val msg = if (st.todayCommits > 0) "🔥 ${st.todayCommits} commits today!" else "⚡ Cutoff at ${fmt(p.hour, p.minute)}"
                    Pent(0f, 0f, 1.0f, 1.0f, msg)
                }
                timeSinceTap in 0..250L -> {
                    Pent(-42f, 6.0f, 0.90f, 1.18f, "🚀 LEAP! Coding streak!")
                }
                timeSinceTap in 251..600L -> {
                    Pent(-35f, -5.0f, 0.95f, 1.08f, "✨ Streak safe!")
                }
                timeSinceTap in 601..1000L -> {
                    Pent(6f, 0f, 1.15f, 0.86f, "💥 All synced!")
                }
                else -> {
                    // Idle state: Contextual speech bubble based on streak status
                    val defaultMsg = when {
                        isDoneToday -> "🏆 STREAK SAFE!"
                        isUrgent -> "⚠️ COMMIT BEFORE CUTOFF!"
                        isMissed -> "💤 STREAK PAUSED"
                        else -> "💻 READY TO CODE"
                    }
                    val idleY = if (isDoneToday) {
                        (Math.abs(Math.sin((now / 550.0) % Math.PI)) * -6.0f).toFloat()
                    } else if (isUrgent) {
                        (Math.sin((now / 120.0) % (2 * Math.PI)) * 2.0f).toFloat()
                    } else {
                        (Math.sin((now / 1100.0) % (2 * Math.PI)) * 2.5f).toFloat()
                    }
                    val idleTilt = if (isDoneToday) (Math.sin((now / 800.0) % (2 * Math.PI)) * 2.5f).toFloat() else 0f
                    Pent(idleY, idleTilt, 1.0f, 1.0f, defaultMsg)
                }
            }

            // Big character dimensions filling left half (clean, bright, prominent)
            val maxH = 345f
            val maxW = 350f
            val baseScale = Math.min(maxW / charBmp.width.toFloat(), maxH / charBmp.height.toFloat())
            val charW = charBmp.width * baseScale * stretchX
            val charH = charBmp.height * baseScale * stretchY
            val charX = 20f + (360f - charW) / 2f
            val charY = 55f + (365f - charH) + bounceOffset

            // 1. Realistic 3D Soft Ambient Backlight Glow (rendered behind character & shadows)
            val glowColor = if (isUrgent) 0xFFD90429.toInt() else if (isDoneToday) 0xFFFFB703.toInt() else th
            val glowAlpha = if (isUrgent) 75 else if (isDoneToday) 65 else 45
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    charX + charW / 2f, charY + charH * 0.45f, charW * 0.78f,
                    Color.argb(glowAlpha, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            cv.drawCircle(charX + charW / 2f, charY + charH * 0.45f, charW * 0.78f, glowPaint)

            // 2. Realistic 3D Multi-Layer Ground Contact Shadow (Floor Ground Plane at y = 432f)
            val floorCY = 432f
            val shadowCX = charX + charW / 2f
            val jumpFactor = (1f - (bounceOffset / -36f) * 0.45f).coerceIn(0.40f, 1.20f)
            val shadowRadiusX = charW * 0.44f * jumpFactor
            val shadowRadiusY = 16f * jumpFactor

            // Layer A: Wide Soft Diffused Ambient Floor Shadow
            cv.save()
            val softShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    shadowCX, floorCY, shadowRadiusX,
                    intArrayOf(Color.argb((150 * jumpFactor).toInt(), 0, 0, 0), Color.argb((50 * jumpFactor).toInt(), 0, 0, 0), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            cv.scale(1.0f, shadowRadiusY / shadowRadiusX, shadowCX, floorCY)
            cv.drawCircle(shadowCX, floorCY, shadowRadiusX, softShadowPaint)
            cv.restore()

            // Layer B: Deep Tight Occlusion Contact Shadow (Directly grounding the furniture base)
            val contactRadiusX = charW * 0.32f * jumpFactor
            val contactRadiusY = 7.5f * jumpFactor
            cv.save()
            val contactShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    shadowCX, floorCY, contactRadiusX,
                    intArrayOf(Color.argb((225 * jumpFactor).toInt(), 0, 0, 0), Color.argb((90 * jumpFactor).toInt(), 0, 0, 0), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            cv.scale(1.0f, contactRadiusY / contactRadiusX, shadowCX, floorCY)
            cv.drawCircle(shadowCX, floorCY, contactRadiusX, contactShadowPaint)
            cv.restore()

            // 3. Draw Character at 100% full opacity with interactive rotational tilt
            cv.save()
            if (tiltAngle != 0f) {
                cv.rotate(tiltAngle, charX + charW / 2f, charY + charH / 2f)
            }
            val charPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
                alpha = 255
            }
            cv.drawBitmap(charBmp, null, RectF(charX, charY, charX + charW, charY + charH), charPaint)
            cv.restore()

            // 4. Expressive State Overlays (Speech Bubble / Stars / Sweat Drop / Sleepy Z)
            drawSpeechBubble(cv, activityBubble, charX + charW / 2f, charY, isUrgent, isDoneToday, animStage)

            when {
                animStage in 1..2 || isDoneToday -> {
                    // Golden celebration sparkles
                    drawCelebrationStars(cv, charX + charW / 2f, charY, now)
                }
                isUrgent -> {
                    // Cartoon urgent sweat drop flying off
                    drawSweatDrop(cv, charX + charW * 0.85f, charY + charH * 0.20f, now)
                }
                isMissed -> {
                    // Sleepy floating z Z
                    drawSleepyZ(cv, charX + charW * 0.80f, charY + charH * 0.15f, now)
                }
            }

            // ==========================================
            // RIGHT HALF: Streak Count Above Graph
            // ==========================================
            flame(cv, x0, 28f, theme, 0.66f)

            pt.color = Color.WHITE
            pt.typeface = FONT_BOLD
            pt.textSize = 58f
            pt.setShadowLayer(5f, 0f, 2f, Color.argb(180, 0, 0, 0))
            val streakStr = st.streak.toString()
            cv.drawText(streakStr, x0 + 68f, 78f, pt)

            val streakNumWidth = pt.measureText(streakStr)
            pt.typeface = FONT_BOLD
            pt.textSize = 23f
            pt.color = Color.argb(230, 255, 255, 255)
            val bestText = if (st.longestStreak > 0) "DAY STREAK  •  BEST ${st.longestStreak}d" else "DAY STREAK"
            cv.drawText(bestText, x0 + 78f + streakNumWidth, 74f, pt)

        } else {
            // ==========================================
            // MINIMALIST MODE (No Character)
            // ==========================================
            flame(cv, 60f, 115f, theme, 1.4f)

            pt.color = Color.WHITE
            pt.typeface = FONT_BOLD
            pt.textSize = 120f
            pt.setShadowLayer(6f, 0f, 3f, Color.argb(180, 0, 0, 0))
            cv.drawText(st.streak.toString(), 200f, 240f, pt)

            pt.typeface = FONT_BOLD
            pt.textSize = 24f
            pt.color = Color.argb(230, 255, 255, 255)
            val bestText = if (st.longestStreak > 0) "DAY STREAK  •  BEST ${st.longestStreak}d" else "DAY STREAK"
            cv.drawText(bestText, 62f, 305f, pt)

            // Header above graph in minimalist mode
            pt.typeface = FONT_BOLD
            pt.textSize = 24f
            pt.color = Color.argb(230, 255, 255, 255)
            val headerText = "GitHub Contribution Activity"
            cv.drawText(headerText, x0, 78f, pt)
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
        // Clean sans-serif, no "this week", dynamic scaling
        // ==========================================
        pt.style = Paint.Style.FILL
        pt.setShadowLayer(4f, 0f, 2f, Color.argb(170, 0, 0, 0))

        val todayStr = if (st.todayCommits > 0) "${st.todayCommits} ${if (st.todayCommits == 1) "commit" else "commits"} today" else "0 commits today"
        val streakLabel = "${st.streak} day streak"
        val statsLine = "🔥 $streakLabel  •  $todayStr"

        pt.typeface = FONT_BOLD
        var fontSize = 24f
        pt.textSize = fontSize
        val maxAvailableWidth = (w - x0 - 36f).coerceAtLeast(200f)
        while (pt.measureText(statsLine) > maxAvailableWidth && fontSize > 16f) {
            fontSize -= 1f
            pt.textSize = fontSize
        }
        pt.color = Color.WHITE
        cv.drawText(statsLine, x0, 380f, pt)

        pt.clearShadowLayer()
        return bmp
    }

    private fun drawCelebrationStars(cv: Canvas, cx: Float, cy: Float, now: Long) {
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xFFFFD700.toInt()
        }
        val t = (now / 400.0)
        val s1 = (Math.sin(t) * 0.3 + 0.8).toFloat()
        val s2 = (Math.cos(t) * 0.3 + 0.8).toFloat()

        draw4PointStar(cv, cx - 110f, cy + 25f, 11f * s1, starPaint)
        draw4PointStar(cv, cx + 115f, cy + 40f, 13f * s2, starPaint)
        draw4PointStar(cv, cx - 70f, cy - 10f, 9f * s2, starPaint)
    }

    private fun draw4PointStar(cv: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        val path = Path().apply {
            val inner = radius * 0.28f
            moveTo(cx, cy - radius)
            quadTo(cx, cy, cx + radius, cy)
            quadTo(cx, cy, cx, cy + radius)
            quadTo(cx, cy, cx - radius, cy)
            quadTo(cx, cy, cx, cy - radius)
            close()
        }
        cv.drawPath(path, paint)
    }

    private fun drawSweatDrop(cv: Canvas, x: Float, y: Float, now: Long) {
        val pulse = (Math.sin((now / 200.0) % (2 * Math.PI)) * 3f).toFloat()
        val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xFF38BDF8.toInt()
        }
        val dropPath = Path().apply {
            moveTo(x + pulse, y - 14f)
            cubicTo(x + 10f + pulse, y - 2f, x + 10f + pulse, y + 10f, x + pulse, y + 10f)
            cubicTo(x - 10f + pulse, y + 10f, x - 10f + pulse, y - 2f, x + pulse, y - 14f)
            close()
        }
        cv.drawPath(dropPath, dropPaint)

        // Drop highlight shine
        dropPaint.color = Color.WHITE
        cv.drawCircle(x - 2f + pulse, y + 4f, 2.5f, dropPaint)
    }

    private fun drawSleepyZ(cv: Canvas, x: Float, y: Float, now: Long) {
        val zPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 165, 180, 252)
            typeface = FONT_BOLD
            textSize = 22f
            setShadowLayer(4f, 0f, 2f, Color.argb(160, 0, 0, 0))
        }
        val floatY = (Math.sin((now / 800.0) % (2 * Math.PI)) * 4f).toFloat()
        cv.drawText("Z", x, y + floatY, zPaint)
        zPaint.textSize = 15f
        cv.drawText("z", x + 18f, y - 14f + floatY, zPaint)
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

    private fun drawSpeechBubble(cv: Canvas, text: String, anchorX: Float, anchorY: Float, isUrgent: Boolean, isDone: Boolean, animStage: Int) {
        if (text.isBlank()) return
        val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = FONT_BOLD
            textSize = 15f
        }
        val tw = pt.measureText(text)
        val padH = 14f
        val bubbleW = (tw + padH * 2).coerceAtMost(340f)
        val bubbleH = 32f
        val maxLeft = (365f - bubbleW).coerceAtLeast(16f)
        val left = (anchorX - bubbleW / 2f).coerceIn(16f, maxLeft)
        val right = left + bubbleW
        val top = (anchorY - bubbleH - 8f).coerceAtLeast(16f)
        val bottom = top + bubbleH

        // Shadow under bubble
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 0, 0, 0)
        }
        cv.drawRoundRect(RectF(left, top + 2f, right, bottom + 2f), 16f, 16f, shadowPaint)

        // Bubble fill
        val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                animStage in 1..3 -> 0xFF2EA043.toInt() // Vibrant celebratory green on leap
                isUrgent -> 0xFFD90429.toInt()          // Alert red
                isDone -> 0xFF238636.toInt()            // Emerald safe
                else -> 0xFF1F242C.toInt()              // Sleek dark pill
            }
        }
        cv.drawRoundRect(RectF(left, top, right, bottom), 16f, 16f, bubblePaint)

        // Bubble border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = Color.argb(120, 255, 255, 255)
        }
        cv.drawRoundRect(RectF(left, top, right, bottom), 16f, 16f, borderPaint)

        // Downward pointer tail pointing to character
        val tailPath = Path().apply {
            val tailCX = anchorX.coerceIn(left + 16f, right - 16f)
            moveTo(tailCX - 6f, bottom)
            lineTo(tailCX + 6f, bottom)
            lineTo(tailCX, bottom + 6f)
            close()
        }
        cv.drawPath(tailPath, bubblePaint)

        // Text
        pt.color = Color.WHITE
        pt.setShadowLayer(3f, 0f, 1f, Color.argb(180, 0, 0, 0))
        val textX = left + (bubbleW - tw) / 2f
        val textY = top + (bubbleH / 2f) - ((pt.descent() + pt.ascent()) / 2f)
        cv.drawText(text, textX, textY, pt)
    }

    data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
    data class Pent<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
}

