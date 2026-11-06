package com.dharani.gitstreak

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.*
import java.time.LocalDate

class MainActivity : Activity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val p = Prefs(this)
        val pad = (18 * resources.displayMetrics.density).toInt()
        val spacing = (10 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        setContentView(ScrollView(this).apply { addView(root) })

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        fun sectionTitle(t: String) = TextView(this).apply {
            text = t
            textSize = 17f
            setTextColor(Color.DKGRAY)
            paint.isFakeBoldText = true
            setPadding(0, spacing * 2, 0, spacing / 2)
        }

        fun subText(t: String) = TextView(this).apply {
            text = t
            textSize = 13f
            setTextColor(Color.GRAY)
            setPadding(0, 0, 0, spacing / 2)
        }

        // Live preview at top
        val preview = ImageView(this).apply {
            adjustViewBounds = true
            setImageBitmap(Renderer.render(this@MainActivity, p))
        }
        root.addView(preview)

        fun updatePreview() {
            preview.setImageBitmap(Renderer.render(this@MainActivity, p))
        }

        fun pinWidget() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val appWidgetManager = getSystemService(AppWidgetManager::class.java)
                val myProvider = ComponentName(this, StreakWidget::class.java)
                if (appWidgetManager != null && appWidgetManager.isRequestPinAppWidgetSupported) {
                    val successCallback = PendingIntent.getBroadcast(
                        this, 0,
                        Intent(this, StreakWidget::class.java).apply {
                            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    appWidgetManager.requestPinAppWidget(myProvider, null, successCallback)
                } else {
                    Toast.makeText(this, "Long-press Home Screen > Widgets > GitStreak to place it.", Toast.LENGTH_LONG).show()
                }
            } else {
                Toast.makeText(this, "Long-press Home Screen > Widgets > GitStreak to place it.", Toast.LENGTH_LONG).show()
            }
        }

        // --- SECTION: GITHUB ACCOUNT & AUTH ---
        root.addView(sectionTitle("GitHub Account & Login"))

        val statusView = TextView(this).apply {
            textSize = 14f
            paint.isFakeBoldText = true
            setPadding(0, 0, 0, spacing / 2)
        }
        val subStatusView = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.GRAY)
        }
        val disconnectBtn = Button(this).apply {
            text = "Disconnect / Log out"
            visibility = View.GONE
        }

        val authContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val tokenInput = EditText(this).apply {
            hint = "Personal Access Token (ghp_...)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(p.token)
        }

        val genTokenBtn = Button(this).apply {
            text = "🔑 Generate GitHub Token (1-tap)"
            setOnClickListener {
                val url = "https://github.com/settings/tokens/new?description=GitStreak+Android+Widget&scopes=repo,read:user"
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }

        val connectTokenBtn = Button(this).apply {
            text = "Connect with Token"
        }

        val userInput = EditText(this).apply {
            hint = "Or GitHub username (e.g. torvalds)"
            setText(p.user)
            setSingleLine()
        }

        fun refreshAuthUI() {
            if (p.token.isNotBlank()) {
                val name = if (p.user.isNotBlank()) "@${p.user}" else "Account"
                statusView.text = "🟢 Logged in as $name"
                statusView.setTextColor(0xFF2EA043.toInt())
                subStatusView.text = "Official GitHub GraphQL API active. Includes private & public contributions."
                disconnectBtn.visibility = View.VISIBLE
                authContainer.visibility = View.GONE
            } else {
                statusView.text = if (p.user.isNotBlank()) "Public mode (@${p.user})" else "Not connected"
                statusView.setTextColor(Color.DKGRAY)
                subStatusView.text = "Connect a Personal Access Token for private commits & official API, or enter a username."
                disconnectBtn.visibility = View.GONE
                authContainer.visibility = View.VISIBLE
            }
        }

        disconnectBtn.setOnClickListener {
            p.token = ""
            refreshAuthUI()
            updatePreview()
            StreakWidget.refresh(this)
            Toast.makeText(this, "Logged out. Switched to public mode.", Toast.LENGTH_SHORT).show()
        }

        connectTokenBtn.setOnClickListener {
            val tok = tokenInput.text.toString().trim()
            if (tok.isBlank()) {
                Toast.makeText(this, "Please enter a token", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            Toast.makeText(this, "Verifying token...", Toast.LENGTH_SHORT).show()
            Thread {
                val userPair = GitHubApi.verifyToken(tok)
                if (userPair != null) {
                    p.token = tok
                    p.user = userPair.first
                    val res = GitHubApi.fetchWithToken(tok, userPair.first)
                    runOnUiThread {
                        if (res != null) {
                            p.cache = Streak.encode(res.data, res.counts)
                            if (res.totalContributions != null) p.totalContributions = res.totalContributions
                        }
                        refreshAuthUI()
                        updatePreview()
                        StreakWidget.refresh(this)
                        Toast.makeText(this, "Connected as @${userPair.first}! Commits loaded.", Toast.LENGTH_LONG).show()
                        pinWidget()
                    }
                } else {
                    runOnUiThread {
                        Toast.makeText(this, "Token invalid or expired. Check scopes.", Toast.LENGTH_LONG).show()
                    }
                }
            }.start()
        }

        authContainer.addView(subText("Personal Access Token (enables private commits & avoids rate limits):"))
        authContainer.addView(tokenInput)
        authContainer.addView(genTokenBtn)
        authContainer.addView(connectTokenBtn)
        authContainer.addView(subText("Or use public contributions only (no token):"))
        authContainer.addView(userInput)

        root.addView(statusView)
        root.addView(subStatusView)
        root.addView(disconnectBtn)
        root.addView(authContainer)
        refreshAuthUI()

        // --- SECTION: MASCOT COMPANION ---
        root.addView(sectionTitle("Mascot Companion"))
        root.addView(subText("Duolingo-style streak buddy that reacts to your daily deadline:"))
        val mascotKeys = listOf("octo", "owl", "flame")
        val mascotNames = listOf("🐱 GitCat / Octo (Default)", "🦉 Streak Owl (Duolingo Style)", "🔥 Fire Sprite (Ignis)")
        val mascotSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, mascotNames)
            setSelection(mascotKeys.indexOf(p.mascot).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p0: AdapterView<*>?, p1: View?, pos: Int, id: Long) {
                    p.mascot = mascotKeys[pos]
                    updatePreview()
                }
                override fun onNothingSelected(p0: AdapterView<*>?) {}
            }
        }
        root.addView(mascotSpinner)

        // --- SECTION: THEMES ---
        root.addView(sectionTitle("Premium Themes"))
        val themeKeys = Renderer.THEMES.map { it.id }.toMutableList()
        val themeNames = Renderer.THEMES.map { it.name }.toMutableList()
        val hexInput = EditText(this).apply {
            hint = "#2ea043"
            setText(p.custom)
            setSingleLine()
            visibility = if (p.theme == "custom") View.VISIBLE else View.GONE
        }

        val themeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, themeNames)
            setSelection(themeKeys.indexOf(p.theme).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p0: AdapterView<*>?, p1: View?, pos: Int, id: Long) {
                    val key = themeKeys[pos]
                    p.theme = key
                    hexInput.visibility = if (key == "custom") View.VISIBLE else View.GONE
                    updatePreview()
                }
                override fun onNothingSelected(p0: AdapterView<*>?) {}
            }
        }
        root.addView(themeSpinner)
        root.addView(hexInput)

        // --- SECTION: DAY INSPECTION ---
        root.addView(sectionTitle("Explore Daily Commits"))
        root.addView(subText("Inspect any day's commit count (you can also tap ◄ and ► on the widget!):"))
        val dayInspectLabel = TextView(this).apply {
            textSize = 15f
            paint.isFakeBoldText = true
            setPadding(0, spacing / 2, 0, spacing / 2)
        }
        fun updateDayInspect() {
            val target = LocalDate.now().plusDays(p.inspectedDayOffset.toLong())
            val st = Streak.compute(p)
            val cnt = st.counts[target.toString()] ?: 0
            val label = if (p.inspectedDayOffset == 0) "Today (${target})" else if (p.inspectedDayOffset == -1) "Yesterday (${target})" else "$target"
            dayInspectLabel.text = "📅 $label: $cnt commits"
        }
        updateDayInspect()
        root.addView(dayInspectLabel)

        val navLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        val prevBtn = Button(this).apply {
            text = "◄ Previous Day"
            setOnClickListener {
                p.inspectedDayOffset = (p.inspectedDayOffset - 1).coerceAtLeast(-125)
                updateDayInspect()
                updatePreview()
                StreakWidget.refresh(this@MainActivity)
            }
        }
        val todayBtn = Button(this).apply {
            text = "Today"
            setOnClickListener {
                p.inspectedDayOffset = 0
                updateDayInspect()
                updatePreview()
                StreakWidget.refresh(this@MainActivity)
            }
        }
        val nextBtn = Button(this).apply {
            text = "Next Day ►"
            setOnClickListener {
                p.inspectedDayOffset = (p.inspectedDayOffset + 1).coerceAtMost(0)
                updateDayInspect()
                updatePreview()
                StreakWidget.refresh(this@MainActivity)
            }
        }
        navLayout.addView(prevBtn)
        navLayout.addView(todayBtn)
        navLayout.addView(nextBtn)
        root.addView(navLayout)

        // --- SECTION: COMMIT DEADLINE ---
        root.addView(sectionTitle("Commit Deadline"))
        var hh = p.hour; var mm = p.minute
        val timeBtn = Button(this)
        fun showTime() { timeBtn.text = "Deadline: ${Renderer.fmt(hh, mm)}" }
        showTime()
        timeBtn.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                hh = h; mm = m; showTime()
                p.hour = hh; p.minute = mm
                updatePreview()
            }, hh, mm, false).show()
        }
        root.addView(timeBtn)

        // --- SECTION: ACTIONS ---
        root.addView(sectionTitle("Home Screen Widget"))

        val pinBtn = Button(this).apply {
            text = "📲 Add Widget to Home Screen"
            setOnClickListener { pinWidget() }
        }
        root.addView(pinBtn)

        val save = Button(this).apply { text = "Save & Sync Widget" }
        save.setOnClickListener {
            if (p.token.isBlank()) {
                p.user = userInput.text.toString().trim()
            }
            p.hour = hh; p.minute = mm
            if (p.theme == "custom") {
                p.custom = hexInput.text.toString().trim()
            }
            Scheduler.start(this)
            Toast.makeText(this, "Syncing commits...", Toast.LENGTH_SHORT).show()
            Thread {
                val res = if (p.token.isNotBlank()) {
                    GitHubApi.fetchWithToken(p.token, p.user.ifBlank { null }) ?: GitHubApi.fetchPublic(p.user)
                } else {
                    GitHubApi.fetchPublic(p.user)
                }
                runOnUiThread {
                    if (res != null) {
                        p.cache = Streak.encode(res.data, res.counts)
                        if (res.totalContributions != null) p.totalContributions = res.totalContributions
                        Toast.makeText(this, "Streak updated!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "Couldn't fetch. Check connection or token.", Toast.LENGTH_LONG).show()
                    }
                    updateDayInspect()
                    updatePreview()
                    StreakWidget.refresh(this)

                    val wm = getSystemService(AppWidgetManager::class.java)
                    val ids = wm?.getAppWidgetIds(ComponentName(this, StreakWidget::class.java))
                    if (ids == null || ids.isEmpty()) {
                        pinWidget()
                    }
                }
            }.start()
        }
        root.addView(save)

        val profileBtn = Button(this).apply {
            text = "View Profile on GitHub"
            setOnClickListener {
                val user = p.user.ifBlank { "github" }
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$user")))
            }
        }
        root.addView(profileBtn)

        root.addView(sectionTitle("Battery Optimization"))
        root.addView(subText("Set Battery to Unrestricted so reminder notifications fire reliably."))
        root.addView(Button(this).apply {
            text = "Open Battery Settings"
            setOnClickListener { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        })

        root.addView(TextView(this).apply {
            text = "Tip: You can also long-press your home screen > Widgets > GitStreak"
            textSize = 13f
            setTextColor(Color.GRAY)
            setPadding(0, spacing, 0, spacing * 2)
        })
    }
}
