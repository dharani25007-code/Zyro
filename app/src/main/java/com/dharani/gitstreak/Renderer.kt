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
        CharDef("raccoon", "🦝 3D Cyber Raccoon Dev", R.drawable.char_raccoon),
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
        "fox" -> "fox_coding"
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

            val currentAction = p.actionIndex % 5
            val effectiveStage = if (animStage in 1..4) (currentAction * 10 + animStage) else animStage

            // Multi-action expressive performance:
            // 0: Idle living movement (Dance/Sing when done, Sweating when urgent, Sleeping when missed)
            // 11..14: Action 0 - 💃 Dance Break (Sway Left, Dip, Sway Right, Disco Pose)
            // 21..24: Action 1 - 🎤 Singing Rockstar (Head Tilt, High Note Vibrato, Melody Bounce, Encore Bow)
            // 31..34: Action 2 - ⚡ Turbo Coding Sprint (Typing Jitter, Matrix Sparks, Compile Burst, Success)
            // 41..44: Action 3 - 🚀 Super Spring Leap (Launch, Apex Float, Impact Squash, Proud Stance)
            // 51..54: Action 4 - ☕ Coffee Energy Boost (Sip, Caffeine Shockwave, Energy Touchdown, Ready)
            val pose = when (effectiveStage) {
                // ==========================================
                // ACTION 0: 💃 DANCE PARTY / TWO-STEP GROOVE
                // ==========================================
                11 -> ActionPose(-14f, -9.0f, 0.94f, 1.08f, "💃 DANCE BREAK! Groove on! 🎶", -18f, "dance")
                12 -> ActionPose(8f, 0f, 1.15f, 0.86f, "🎵 TWO-STEP COMMIT! Rhythm alive! 🕺", 0f, "dance")
                13 -> ActionPose(-20f, 9.5f, 0.92f, 1.12f, "🪩 DISCO GIT! Stash & groove! ♬", 18f, "dance")
                14 -> ActionPose(0f, -3.5f, 1.0f, 1.0f, "✨ Streak safe & dancin'!", 0f, "dance")

                // ==========================================
                // ACTION 1: 🎤 SINGING ROCKSTAR / MELODY
                // ==========================================
                21 -> ActionPose(-8f, 6.0f, 0.95f, 1.08f, "🎤 SINGING: ♪ Let it code! ♫", -8f, "sing")
                22 -> ActionPose(-36f, -8.5f, 0.90f, 1.18f, "🎶 HIGH NOTE: git push main! ♬", 0f, "sing")
                23 -> ActionPose(7f, 4.0f, 1.16f, 0.84f, "🎵 ROCKSTAR DEV: No conflicts! ♪", 8f, "sing")
                24 -> ActionPose(0f, 0f, 1.0f, 1.0f, "🎸 ${st.todayCommits} commits & rockin'!", 0f, "sing")

                // ==========================================
                // ACTION 2: ⚡ TURBO CODING SPRINT
                // ==========================================
                31 -> ActionPose(4f, -3.0f, 1.08f, 0.94f, "⚡ TURBO CODING 140 WPM!", -6f, "turbo")
                32 -> ActionPose(-12f, 3.5f, 0.94f, 1.08f, "🔥 COMPILING AT LIGHT SPEED!", 6f, "turbo")
                33 -> ActionPose(-22f, 0f, 1.15f, 0.88f, "💥 BUILD SUCCESS in 0.4s!", 0f, "turbo")
                34 -> ActionPose(0f, 0f, 1.0f, 1.0f, "⚡ All tests passing! Streak on fire!", 0f, "turbo")

                // ==========================================
                // ACTION 3: 🚀 SUPER SPRING LEAP
                // ==========================================
                41 -> ActionPose(-46f, 7.5f, 0.88f, 1.20f, "🚀 SUPER LEAP! Let's code!", 0f, "leap")
                42 -> ActionPose(-38f, -6.0f, 0.96f, 1.08f, "✨ Keep the fire burning!", 0f, "leap")
                43 -> ActionPose(7f, 0f, 1.18f, 0.84f, "💥 BOOM! All synced!", 0f, "leap")
                44 -> ActionPose(0f, 0f, 1.0f, 1.0f, if (st.todayCommits > 0) "🔥 ${st.todayCommits} commits today!" else "⚡ Cutoff at ${fmt(p.hour, p.minute)}", 0f, "leap")

                // ==========================================
                // ACTION 4: ☕ COFFEE & ENERGY BOOST
                // ==========================================
                51 -> ActionPose(4f, 5.0f, 1.05f, 0.95f, "☕ SIPPIN' COFFEE... Ahh!", -6f, "coffee")
                52 -> ActionPose(-28f, -6.0f, 0.92f, 1.15f, "⚡ CAFFEINE POWER: OVER 9000!", 0f, "coffee")
                53 -> ActionPose(6f, 0f, 1.14f, 0.86f, "🔋 FULLY CHARGED! Deploying!", 0f, "coffee")
                54 -> ActionPose(0f, 0f, 1.0f, 1.0f, "💻 Recharged & ready to ship!", 0f, "coffee")

                // ==========================================
                // IDLE LIVING MOVEMENT (Continuous Ambient Life)
                // ==========================================
                else -> {
                    when {
                        isDoneToday -> {
                            // Continuously dancing & singing humming groove!
                            val idleY = (Math.sin(now / 350.0) * -7.0f).toFloat()
                            val idleTilt = (Math.sin(now / 450.0) * 4.5f).toFloat()
                            val idleSway = (Math.cos(now / 450.0) * 5.0f).toFloat()
                            val msg = when (((now / 4000L) % 3).toInt()) {
                                0 -> "💃 DANCING: Streak is safe!"
                                1 -> "♪ Groovin' with ${st.todayCommits} commits! ♫"
                                else -> "🏆 Top of the leaderboard!"
                            }
                            ActionPose(idleY, idleTilt, 1.0f, 1.0f, msg, idleSway, "dance_idle")
                        }
                        isUrgent -> {
                            // Panicked fast typing jitter & sweat
                            val idleY = (Math.sin(now / 90.0) * 2.5f).toFloat()
                            val idleSway = (Math.cos(now / 90.0) * 2.0f).toFloat()
                            val urgentMsg = if (st.minsLeft in 1..120) "⚠️ Commit before cutoff (${st.minsLeft}m)!" else "⚠️ Commit before cutoff!"
                            ActionPose(idleY, 0f, 1.0f, 1.0f, urgentMsg, idleSway, "urgent")
                        }
                        isMissed -> {
                            // Sleeping deep breathing
                            val idleY = (Math.sin(now / 900.0) * 3.0f).toFloat()
                            ActionPose(idleY, 0f, 1.0f, 1.0f, "💤 STREAK PAUSED", 0f, "sleep")
                        }
                        else -> {
                            // Ready to code rhythmic breathing
                            val idleY = (Math.sin(now / 700.0) * 2.5f).toFloat()
                            ActionPose(idleY, 0f, 1.0f, 1.0f, "💻 READY TO CODE", 0f, "ready")
                        }
                    }
                }
            }

            val bounceOffset = pose.bounce
            val tiltAngle = pose.tilt
            val stretchX = pose.stretchX
            val stretchY = pose.stretchY
            val activityBubble = pose.bubble
            val swayX = pose.swayX
            val actionType = pose.actionType

            // Big character dimensions filling left half (clean, bright, prominent)
            val maxH = 345f
            val maxW = 340f
            val baseScale = Math.min(maxW / charBmp.width.toFloat(), maxH / charBmp.height.toFloat())
            val charW = charBmp.width * baseScale * stretchX
            val charH = charBmp.height * baseScale * stretchY
            val charX = (32f + (340f - charW) / 2f + swayX).coerceAtLeast(24f)
            val charY = 55f + (365f - charH) + bounceOffset

            // 1. Subtle Clean Vignette Glow (smooth, no murky blotches)
            val glowColor = if (isDoneToday) 0xFFFFB703.toInt() else th
            val glowAlpha = if (isDoneToday) 35 else 20
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    charX + charW / 2f, charY + charH * 0.45f, charW * 0.85f,
                    Color.argb(glowAlpha, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            cv.drawCircle(charX + charW / 2f, charY + charH * 0.45f, charW * 0.85f, glowPaint)

            // 2. Realistic 3D Multi-Layer Ground Contact Shadow (Directly anchored to desk base)
            val floorCY = charY + charH - 6f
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

            // 3. Draw Character at 100% full opacity with ground-anchored interactive rotational tilt
            cv.save()
            if (tiltAngle != 0f) {
                // Ground-anchored pivot: desk stays planted on the floor plane while character bobs/leans organically
                val pivotX = charX + charW / 2f
                val pivotY = charY + charH * 0.96f
                cv.rotate(tiltAngle * 0.70f, pivotX, pivotY)
            }
            val charPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
                alpha = 255
            }
            cv.drawBitmap(charBmp, null, RectF(charX, charY, charX + charW, charY + charH), charPaint)
            cv.restore()

            // 4. Realistic Dynamic Laptop Screen Glow & Keystroke Illumination
            drawLaptopScreenGlow(cv, charX, charY, charW, charH, now, actionType, th, isUrgent, isDoneToday)

            // 5. Expressive State Overlays (Musical Notes / Dance Soundwaves / Sparks / Stars / Sweat / Zzz)
            drawSpeechBubble(cv, activityBubble, charX + charW / 2f, charY, isUrgent, isDoneToday, actionType)

            when (actionType) {
                "dance", "dance_idle" -> {
                    drawDanceSoundwaves(cv, charX + charW / 2f, charY, now)
                    drawMusicalNotes(cv, charX + charW / 2f, charY, now, isSinging = false)
                    drawCelebrationStars(cv, charX + charW / 2f, charY, now)
                }
                "sing" -> {
                    drawMusicalNotes(cv, charX + charW / 2f, charY, now, isSinging = true)
                    drawCelebrationStars(cv, charX + charW / 2f, charY, now)
                }
                "turbo" -> {
                    drawCodingSparks(cv, charX + charW / 2f, charY, now)
                }
                "coffee" -> {
                    drawCoffeeSteam(cv, charX + charW * 0.85f, charY + charH * 0.40f, now)
                    drawCelebrationStars(cv, charX + charW / 2f, charY, now)
                }
                "urgent" -> {
                    // Realistic forehead anchor on the character's temple/brow
                    drawSweatDrop(cv, charX + charW * 0.62f, charY + charH * 0.22f, now)
                }
                "sleep" -> {
                    drawSleepyZ(cv, charX + charW * 0.80f, charY + charH * 0.15f, now)
                }
                else -> {
                    if (isDoneToday) {
                        drawCelebrationStars(cv, charX + charW / 2f, charY, now)
                    }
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

        draw4PointStar(cv, cx - 130f, cy + 35f, 11f * s1, starPaint)
        draw4PointStar(cv, cx + 130f, cy + 30f, 13f * s2, starPaint)
        draw4PointStar(cv, cx + 115f, cy + 90f, 9f * s2, starPaint)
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

    private fun drawLaptopScreenGlow(
        cv: Canvas,
        charX: Float, charY: Float, charW: Float, charH: Float,
        now: Long, actionType: String, th: Int, isUrgent: Boolean, isDoneToday: Boolean
    ) {
        // Laptop screen approximate focal region across AI companions
        val screenX = charX + charW * 0.38f
        val screenY = charY + charH * 0.52f
        val glowRadius = charW * 0.28f

        // 1. Dynamic Illuminating Ambient Glow from Laptop Screen onto Character & Desk
        val glowBaseColor = when {
            isUrgent -> 0xFFE63946.toInt()                     // Pulsing alert amber/red
            actionType == "turbo" -> 0xFF00F0FF.toInt()       // Electric cyan surge
            actionType == "coffee" -> 0xFFFFB703.toInt()      // Warm amber glow
            isDoneToday -> 0xFF56D364.toInt()                 // Emerald celebration
            else -> th                                        // Active theme neon
        }

        val pulseSpeed = if (actionType == "turbo") 90.0 else 350.0
        val baseAlpha = if (actionType == "sleep") 12 else 38
        val glowAlpha = (baseAlpha + Math.sin(now / pulseSpeed) * (if (actionType == "turbo") 18 else 10)).toInt().coerceIn(10, 60)

        val screenGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                screenX, screenY, glowRadius,
                Color.argb(glowAlpha, Color.red(glowBaseColor), Color.green(glowBaseColor), Color.blue(glowBaseColor)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        cv.drawCircle(screenX, screenY, glowRadius, screenGlowPaint)

        // 2. Micro Floating Keystroke Syntax Particles (Live Typing Atmosphere)
        if (actionType != "sleep") {
            val sparkPt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = FONT_BOLD
                textSize = 13f
                setShadowLayer(3f, 0f, 1f, Color.argb(160, 0, 0, 0))
            }
            val t = now / 300.0
            val particles = listOf(
                Pair("✦", 0xCC00F0FF.toInt()),
                Pair("{ }", 0xCC56D364.toInt()),
                Pair("</>", 0xCCBD93F9.toInt()),
                Pair("⚡", 0xCCFFE600.toInt())
            )
            for ((idx, p) in particles.withIndex()) {
                val (symbol, color) = p
                val phase = (t + idx * 1.57) % (2 * Math.PI)
                val floatUp = (Math.sin(phase) * 12f).toFloat()
                val floatDrift = (Math.cos(phase * 0.7) * 8f).toFloat()
                val px = screenX - 25f + idx * 18f + floatDrift
                val py = screenY - 8f - Math.abs(floatUp)
                sparkPt.color = color
                cv.drawText(symbol, px, py, sparkPt)
            }
        }
    }

    private fun drawSweatDrop(cv: Canvas, cx: Float, cy: Float, now: Long) {
        val slideY = (Math.sin(now / 250.0) * 3f).toFloat()
        val swayX = (Math.cos(now / 250.0) * 1.5f).toFloat()
        val dropX = cx + swayX
        val dropY = cy + slideY

        // 1. Soft Ambient Cast Shadow under droplet on face/head
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(85, 0, 0, 0)
        }
        val shadowPath = Path().apply {
            moveTo(dropX + 2.5f, dropY - 14f + 3f)
            cubicTo(dropX + 13f + 2.5f, dropY - 2f + 3f, dropX + 13f + 2.5f, dropY + 14f + 3f, dropX + 2.5f, dropY + 14f + 3f)
            cubicTo(dropX - 13f + 2.5f, dropY + 14f + 3f, dropX - 13f + 2.5f, dropY - 2f + 3f, dropX + 2.5f, dropY - 14f + 3f)
            close()
        }
        cv.drawPath(shadowPath, shadowPaint)

        // 2. 3D Translucent Water Body with Dual Gradient (Specular Cyan to Deep Ocean Blue)
        val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                dropX - 6f, dropY - 14f, dropX + 6f, dropY + 14f,
                intArrayOf(0xF567E8F9.toInt(), 0xF00284C7.toInt(), 0xF50369A1.toInt()),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val dropPath = Path().apply {
            moveTo(dropX, dropY - 15f)
            cubicTo(dropX + 12f, dropY - 2f, dropX + 12f, dropY + 13f, dropX, dropY + 13f)
            cubicTo(dropX - 12f, dropY + 13f, dropX - 12f, dropY - 2f, dropX, dropY - 15f)
            close()
        }
        cv.drawPath(dropPath, dropPaint)

        // 3. Crisp Glass Specular Highlight (Upper-Left Curved Reflection)
        val specPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 255, 255, 255)
            style = Paint.Style.FILL
        }
        val highlightArc = Path().apply {
            moveTo(dropX - 3f, dropY - 11f)
            cubicTo(dropX - 8f, dropY - 5f, dropX - 8f, dropY + 4f, dropX - 4f, dropY + 7f)
            cubicTo(dropX - 6f, dropY + 3f, dropX - 6f, dropY - 4f, dropX - 2f, dropY - 9f)
            close()
        }
        cv.drawPath(highlightArc, specPaint)
        cv.drawCircle(dropX - 3f, dropY - 9f, 1.8f, specPaint)

        // 4. Secondary Caustic Refraction Rim (Bottom-Right Glow)
        val causticPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(160, 224, 242, 254)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val causticArc = Path().apply {
            moveTo(dropX + 1f, dropY + 12f)
            quadTo(dropX + 9f, dropY + 8f, dropX + 9f, dropY + 2f)
        }
        cv.drawPath(causticArc, causticPaint)

        // 5. Realistic upper sweat condensation micro-bead on brow
        val microBeadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 186, 230, 253)
            style = Paint.Style.FILL
        }
        cv.drawCircle(dropX - 1.5f, dropY - 21f, 2.5f, microBeadPaint)
        val microSpecPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(240, 255, 255, 255)
            style = Paint.Style.FILL
        }
        cv.drawCircle(dropX - 2.2f, dropY - 21.8f, 1.0f, microSpecPaint)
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

    private fun drawMusicalNotes(cv: Canvas, cx: Float, cy: Float, now: Long, isSinging: Boolean) {
        val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = FONT_BOLD
            setShadowLayer(4f, 0f, 2f, Color.argb(180, 0, 0, 0))
        }
        val t = now / 300.0
        // Positioned safely around the character sides/headphones, never overlapping the top speech bubble
        val notes = listOf(
            Triple("♪", 0xFFFFD700.toInt(), -140f to 105f),
            Triple("♫", 0xFF00F0FF.toInt(), 135f to 95f),
            Triple("♬", 0xFFFF79C6.toInt(), -125f to 155f),
            Triple("♩", 0xFF56D364.toInt(), 135f to 150f)
        )
        for ((idx, item) in notes.withIndex()) {
            val (symbol, color, offset) = item
            val floatY = (Math.sin(t + idx * 1.3) * 6f).toFloat()
            val floatX = (Math.cos(t + idx * 0.9) * 4f).toFloat()
            val size = if (isSinging && idx < 2) 24f else 18f
            pt.textSize = size
            pt.color = color
            val nx = (cx + offset.first + floatX).coerceIn(12f, 370f)
            val ny = cy + offset.second + floatY
            cv.drawText(symbol, nx, ny, pt)
        }
    }

    private fun drawDanceSoundwaves(cv: Canvas, cx: Float, cy: Float, now: Long) {
        val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xFF00F0FF.toInt()
            setShadowLayer(4f, 0f, 2f, Color.argb(160, 0, 0, 0))
        }
        val barCount = 5
        val barW = 5f
        val gap = 4f
        val totalW = barCount * barW + (barCount - 1) * gap
        // Positioned safely near table / laptop, well below speech bubble
        val startX = (cx - 145f).coerceAtLeast(16f)
        val baseY = cy + 125f
        for (i in 0 until barCount) {
            val freq = (Math.abs(Math.sin((now / 160.0) + i * 0.8)) * 16f + 5f).toFloat()
            val bx = startX + i * (barW + gap)
            val rect = RectF(bx, baseY - freq, bx + barW, baseY)
            wavePaint.color = if (i % 2 == 0) 0xFF00F0FF.toInt() else 0xFF56D364.toInt()
            cv.drawRoundRect(rect, 2.5f, 2.5f, wavePaint)
        }
    }

    private fun drawCodingSparks(cv: Canvas, cx: Float, cy: Float, now: Long) {
        val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = FONT_BOLD
            textSize = 17f
            setShadowLayer(4f, 0f, 2f, Color.argb(180, 0, 0, 0))
        }
        val t = now / 250.0
        val tokens = listOf(
            Triple("{ }", 0xFF56D364.toInt(), -140f to 105f),
            Triple("</>", 0xFF00F0FF.toInt(), 135f to 95f),
            Triple("⚡", 0xFFFFE600.toInt(), -120f to 155f),
            Triple("01", 0xFF56D364.toInt(), 130f to 150f)
        )
        for ((idx, item) in tokens.withIndex()) {
            val (token, color, offset) = item
            val fx = (Math.sin(t + idx * 1.1) * 3f).toFloat()
            val fy = (Math.cos(t + idx * 1.4) * 4f).toFloat()
            pt.color = color
            val tx = (cx + offset.first + fx).coerceIn(12f, 370f)
            val ty = cy + offset.second + fy
            cv.drawText(token, tx, ty, pt)
        }
    }

    private fun drawCoffeeSteam(cv: Canvas, x: Float, y: Float, now: Long) {
        val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = FONT_BOLD
            textSize = 22f
            setShadowLayer(4f, 0f, 2f, Color.argb(180, 0, 0, 0))
        }
        cv.drawText("☕", x - 10f, y, pt)
        val steamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(190, 255, 230, 200)
        }
        val t = now / 300.0
        for (i in 0..2) {
            val sx = x - 6f + i * 8f
            val sy = y - 18f
            val drift = (Math.sin(t + i) * 3f).toFloat()
            val path = Path().apply {
                moveTo(sx, sy)
                quadTo(sx + 4f + drift, sy - 8f, sx + drift, sy - 16f)
            }
            cv.drawPath(path, steamPaint)
        }
    }

    private fun drawSpeechBubble(cv: Canvas, text: String, anchorX: Float, anchorY: Float, isUrgent: Boolean, isDone: Boolean, actionType: String) {
        if (text.isBlank()) return
        val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = FONT_BOLD
        }
        var textSize = 23f
        pt.textSize = textSize
        var tw = pt.measureText(text)
        val padH = 22f
        while (tw + padH * 2 > 350f && textSize > 18f) {
            textSize -= 0.5f
            pt.textSize = textSize
            tw = pt.measureText(text)
        }
        val bubbleW = (tw + padH * 2).coerceIn(130f, 360f)
        val bubbleH = 48f
        val maxLeft = (365f - bubbleW).coerceAtLeast(18f)
        val left = (anchorX - bubbleW / 2f).coerceIn(18f, maxLeft)
        val right = left + bubbleW
        val top = 16f
        val bottom = top + bubbleH
        val cornerR = 24f

        // Shadow under bubble
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 0, 0, 0)
        }
        cv.drawRoundRect(RectF(left, top + 3f, right, bottom + 3f), cornerR, cornerR, shadowPaint)

        // Bubble fill with vibrant, crystal-clear gradient
        val (fillStart, fillEnd) = when {
            actionType.startsWith("dance") -> 0xFF7C3AED.toInt() to 0xFF6D28D9.toInt() // Party purple
            actionType == "sing" -> 0xFF0284C7.toInt() to 0xFF0369A1.toInt()           // Rockstar blue
            actionType == "turbo" -> 0xFFEA580C.toInt() to 0xFFC2410C.toInt()          // Burning turbo orange
            actionType == "coffee" -> 0xFFB45309.toInt() to 0xFF92400E.toInt()         // Warm amber coffee
            actionType == "leap" -> 0xFF16A34A.toInt() to 0xFF15803D.toInt()           // Vibrant green leap
            isUrgent -> 0xFFDC2626.toInt() to 0xFFB91C1C.toInt()                       // Bright alert red
            isDone -> 0xFF16A34A.toInt() to 0xFF15803D.toInt()                         // Emerald safe
            else -> 0xFF1F2937.toInt() to 0xFF111827.toInt()                           // Sleek dark pill
        }
        val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(left, top, right, bottom, fillStart, fillEnd, Shader.TileMode.CLAMP)
        }
        cv.drawRoundRect(RectF(left, top, right, bottom), cornerR, cornerR, bubblePaint)

        // Bubble crisp border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.0f
            color = Color.argb(210, 255, 255, 255)
        }
        cv.drawRoundRect(RectF(left, top, right, bottom), cornerR, cornerR, borderPaint)

        // Downward pointer tail pointing to character
        val tailPath = Path().apply {
            val tailCX = anchorX.coerceIn(left + 24f, right - 24f)
            moveTo(tailCX - 8f, bottom)
            lineTo(tailCX + 8f, bottom)
            lineTo(tailCX, bottom + 8f)
            close()
        }
        cv.drawPath(tailPath, bubblePaint)
        cv.drawPath(tailPath, borderPaint)

        // Text - perfectly readable, bold and crisp
        pt.color = Color.WHITE
        pt.setShadowLayer(4f, 0f, 2f, Color.argb(230, 0, 0, 0))
        val textX = left + (bubbleW - tw) / 2f
        val textY = top + (bubbleH / 2f) - ((pt.descent() + pt.ascent()) / 2f)
        cv.drawText(text, textX, textY, pt)
    }

    data class ActionPose(
        val bounce: Float,
        val tilt: Float,
        val stretchX: Float,
        val stretchY: Float,
        val bubble: String,
        val swayX: Float = 0f,
        val actionType: String = ""
    )

    data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
    data class Pent<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
}

