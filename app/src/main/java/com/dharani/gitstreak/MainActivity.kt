package com.dharani.gitstreak

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContentView(R.layout.activity_main)

        val p = Prefs(this)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        ReminderManager.createChannel(this)
        ReminderManager.scheduleAlarms(this)

        val imgPreview = findViewById<ImageView>(R.id.img_preview)
        val tvPreviewStatus = findViewById<TextView>(R.id.tv_preview_sync_status)
        val tvAccountStatus = findViewById<TextView>(R.id.tv_account_status)
        val etUsername = findViewById<EditText>(R.id.et_username)
        val etToken = findViewById<EditText>(R.id.et_token)
        val btnGenToken = findViewById<Button>(R.id.btn_gen_token)
        val btnSaveAccount = findViewById<Button>(R.id.btn_save_account)
        val btnDisconnect = findViewById<Button>(R.id.btn_disconnect)
        val spinnerTheme = findViewById<Spinner>(R.id.spinner_theme)
        val etCustomHex = findViewById<EditText>(R.id.et_custom_hex)
        val tvDeadlineDisplay = findViewById<TextView>(R.id.tv_deadline_display)
        val btnChangeTime = findViewById<Button>(R.id.btn_change_time)
        val btnPinWidget = findViewById<Button>(R.id.btn_pin_widget)
        val btnBatterySettings = findViewById<Button>(R.id.btn_battery_settings)

        fun updatePreview(animStage: Int = 0) {
            imgPreview.setImageBitmap(Renderer.render(this, p, animStage))
            tvPreviewStatus.text = "● Updated"
            if (animStage == 0) {
                updateCommitActivityUI()
            }
        }

        fun updateAuthUI() {
            if (p.token.isNotBlank()) {
                val name = if (p.user.isNotBlank()) "@${p.user}" else "Account"
                tvAccountStatus.text = "🟢 Connected as $name (Private + Public API)"
                tvAccountStatus.setBackgroundResource(R.drawable.bg_pill_green)
                tvAccountStatus.setTextColor(0xFF56D364.toInt())
                btnDisconnect.visibility = View.VISIBLE
                etUsername.setText(p.user)
                etToken.setText(p.token)
            } else if (p.user.isNotBlank()) {
                tvAccountStatus.text = "🟢 Connected as @${p.user} (Public Commits)"
                tvAccountStatus.setBackgroundResource(R.drawable.bg_pill_green)
                tvAccountStatus.setTextColor(0xFF56D364.toInt())
                btnDisconnect.visibility = View.VISIBLE
                etUsername.setText(p.user)
                etToken.setText("")
            } else {
                tvAccountStatus.text = "⚪ Not connected (Enter username or token below)"
                tvAccountStatus.setBackgroundResource(R.drawable.bg_pill_gray)
                tvAccountStatus.setTextColor(0xFF8B949E.toInt())
                btnDisconnect.visibility = View.GONE
                etUsername.setText("")
                etToken.setText("")
            }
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
                    Toast.makeText(this, "Placing widget on your Home Screen...", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Long-press your Home Screen > Widgets > GitStreak to add.", Toast.LENGTH_LONG).show()
                }
            } else {
                Toast.makeText(this, "Long-press your Home Screen > Widgets > GitStreak to add.", Toast.LENGTH_LONG).show()
            }
        }

        // Auto-request notifications permission on Android 13+ (API 33+)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }

        // Initialize reminder alarms & channel
        ReminderManager.createChannel(this)
        ReminderManager.scheduleAlarms(this)

        // Initialize UI values
        updateAuthUI()
        updatePreview()

        // Interactive character preview tap animation
        imgPreview.setOnClickListener {
            p.lastWidgetTapTime = System.currentTimeMillis()
            p.actionIndex = (p.actionIndex + 1) % 5

            // Crisp tactile feedback
            try {
                val v = getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                if (v != null && v.hasVibrator()) {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        v.vibrate(android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_CLICK))
                    } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        v.vibrate(android.os.VibrationEffect.createOneShot(20, 80))
                    } else {
                        @Suppress("DEPRECATION")
                        v.vibrate(20)
                    }
                }
            } catch (e: Exception) {
                // ignore
            }

            // Animate character inside canvas through multi-action performance
            updatePreview(1)
            android.os.Handler(android.os.Looper.getMainLooper()).let { h ->
                h.postDelayed({ updatePreview(2) }, 180L)
                h.postDelayed({ updatePreview(3) }, 380L)
                h.postDelayed({ updatePreview(4) }, 580L)
                h.postDelayed({ updatePreview(0) }, 2400L)
            }
        }

        // 1-Tap Home Screen Placement
        btnPinWidget.setOnClickListener { pinWidget() }

        // Date Lookup & Previous Commits
        val etLookupDay = findViewById<EditText>(R.id.et_lookup_day)
        val etLookupMonth = findViewById<EditText>(R.id.et_lookup_month)
        val etLookupYear = findViewById<EditText>(R.id.et_lookup_year)
        val btnPickDate = findViewById<Button>(R.id.btn_pick_lookup_date)
        val btnLookupCommits = findViewById<Button>(R.id.btn_lookup_commits)
        val cardToday = findViewById<LinearLayout>(R.id.card_today)
        val cardYesterday = findViewById<LinearLayout>(R.id.card_yesterday)
        val cardDayBefore = findViewById<LinearLayout>(R.id.card_day_before)

        fun setDateFieldsAndLookup(d: java.time.LocalDate) {
            etLookupDay?.setText(String.format("%02d", d.dayOfMonth))
            etLookupMonth?.setText(String.format("%02d", d.monthValue))
            etLookupYear?.setText(d.year.toString())
            displayDateCommitResult(d)
        }

        btnLookupCommits?.setOnClickListener {
            val dStr = etLookupDay?.text?.toString()?.trim() ?: ""
            val mStr = etLookupMonth?.text?.toString()?.trim() ?: ""
            val yStr = etLookupYear?.text?.toString()?.trim() ?: ""
            try {
                val y = yStr.toInt()
                val m = mStr.toInt()
                val d = dStr.toInt()
                val dt = java.time.LocalDate.of(y, m, d)
                displayDateCommitResult(dt)
            } catch (e: Exception) {
                Toast.makeText(this, "Please enter valid Day (1-31), Month (1-12), and Year (e.g. 2026)", Toast.LENGTH_SHORT).show()
            }
        }

        btnPickDate?.setOnClickListener {
            val nowDt = java.time.LocalDate.now()
            DatePickerDialog(this, { _, year, monthZeroBased, dayOfMonth ->
                val selected = java.time.LocalDate.of(year, monthZeroBased + 1, dayOfMonth)
                setDateFieldsAndLookup(selected)
            }, nowDt.year, nowDt.monthValue - 1, nowDt.dayOfMonth).show()
        }

        cardToday?.setOnClickListener {
            setDateFieldsAndLookup(java.time.LocalDate.now())
        }
        cardYesterday?.setOnClickListener {
            setDateFieldsAndLookup(java.time.LocalDate.now().minusDays(1))
        }
        cardDayBefore?.setOnClickListener {
            setDateFieldsAndLookup(java.time.LocalDate.now().minusDays(2))
        }

        // Token Generator Helper
        btnGenToken.setOnClickListener {
            val url = "https://github.com/settings/tokens/new?description=GitStreak+Android+Widget&scopes=repo,read:user"
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }

        // Connect Account
        btnSaveAccount.setOnClickListener {
            val user = etUsername.text.toString().trim()
            val token = etToken.text.toString().trim()

            if (user.isBlank() && token.isBlank()) {
                Toast.makeText(this, "Please enter a GitHub username or token", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            Toast.makeText(this, "Connecting & syncing commits...", Toast.LENGTH_SHORT).show()
            tvPreviewStatus.text = "● Syncing..."

            Thread {
                val verifiedPair = if (token.isNotBlank()) GitHubApi.verifyToken(token) else null
                val effectiveUser = verifiedPair?.first ?: user.ifBlank { "github" }
                val effectiveToken = if (verifiedPair != null) token else ""

                val res = if (effectiveToken.isNotBlank()) {
                    GitHubApi.fetchWithToken(effectiveToken, effectiveUser) ?: GitHubApi.fetchPublic(effectiveUser)
                } else {
                    GitHubApi.fetchPublic(effectiveUser)
                }

                runOnUiThread {
                    if (res != null) {
                        p.user = effectiveUser
                        p.token = effectiveToken
                        p.cache = Streak.encode(res.data, res.counts)
                        if (res.totalContributions != null) p.totalContributions = res.totalContributions
                        p.lastSync = System.currentTimeMillis()

                        updateAuthUI()
                        updatePreview()
                        StreakWidget.refresh(this)
                        Scheduler.start(this)

                        Toast.makeText(this, "Connected! Synced commits for @$effectiveUser", Toast.LENGTH_LONG).show()
                    } else {
                        tvPreviewStatus.text = "● Error"
                        Toast.makeText(this, "Couldn't fetch commits. Please check username or network.", Toast.LENGTH_LONG).show()
                    }
                }
            }.start()
        }

        // Disconnect
        btnDisconnect.setOnClickListener {
            p.token = ""
            p.user = ""
            p.cache = ""
            p.totalContributions = 0
            updateAuthUI()
            updatePreview()
            StreakWidget.refresh(this)
            Toast.makeText(this, "Disconnected GitHub account.", Toast.LENGTH_SHORT).show()
        }

        // Character Companion Setup
        val spinnerCharacter = findViewById<Spinner>(R.id.spinner_character)
        val charKeys = Renderer.CHARACTERS.map { it.id }
        val charNames = Renderer.CHARACTERS.map { it.name }
        val charAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, charNames)
        spinnerCharacter.adapter = charAdapter
        val resolvedMascot = Renderer.resolveMascotId(p.mascot)
        val initialCharIdx = charKeys.indexOf(resolvedMascot).coerceAtLeast(0)
        spinnerCharacter.setSelection(initialCharIdx)

        spinnerCharacter.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                p.mascot = charKeys[pos]
                updatePreview()
                StreakWidget.refresh(this@MainActivity)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Theme Setup
        val themeKeys = Renderer.THEMES.map { it.id }
        val themeNames = Renderer.THEMES.map { it.name }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, themeNames)
        spinnerTheme.adapter = adapter
        spinnerTheme.setSelection(themeKeys.indexOf(p.theme).coerceAtLeast(0))

        etCustomHex.setText(p.custom)
        etCustomHex.visibility = if (p.theme == "custom") View.VISIBLE else View.GONE

        spinnerTheme.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                val key = themeKeys[pos]
                p.theme = key
                etCustomHex.visibility = if (key == "custom") View.VISIBLE else View.GONE
                updatePreview()
                StreakWidget.refresh(this@MainActivity)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Deadline Setup
        var hh = p.hour; var mm = p.minute
        fun updateDeadlineDisplay() {
            tvDeadlineDisplay.text = Renderer.fmt(hh, mm)
        }
        updateDeadlineDisplay()

        btnChangeTime.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                hh = h; mm = m
                p.hour = hh; p.minute = mm
                updateDeadlineDisplay()
                updatePreview()
                StreakWidget.refresh(this)
                ReminderManager.scheduleAlarms(this)
            }, hh, mm, false).show()
        }

        // Test Reminder Notification Button
        val btnTestNotification = findViewById<Button>(R.id.btn_test_notification)
        btnTestNotification.setOnClickListener {
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
                Toast.makeText(this, "Please tap ALLOW on the notification permission prompt.", Toast.LENGTH_LONG).show()
            } else {
                ReminderManager.checkAndRemind(this, isTest = true)
                Toast.makeText(this, "🔔 Test reminder sent! Check your notification drawer.", Toast.LENGTH_SHORT).show()
            }
        }

        // Music Companion Setup
        val spinnerMusicApp = findViewById<Spinner>(R.id.spinner_music_app)
        val btnTestMusic = findViewById<Button>(R.id.btn_test_music)

        val musicApps = MediaHelper.getInstalledMusicApps(this)
        val musicNames = musicApps.map { it.name }
        val musicAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, musicNames)
        spinnerMusicApp.adapter = musicAdapter

        val currentMusicPref = p.musicApp
        val selectedMusicIdx = musicApps.indexOfFirst { it.packageName == currentMusicPref || it.id == currentMusicPref }
        if (selectedMusicIdx >= 0) {
            spinnerMusicApp.setSelection(selectedMusicIdx)
        } else {
            spinnerMusicApp.setSelection(0)
        }

        spinnerMusicApp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                val chosen = musicApps[pos]
                p.musicApp = if (chosen.id == "auto") "auto" else if (chosen.id == "ask") "ask" else chosen.packageName
                p.musicAppChosen = (chosen.id != "ask")
                QuickDialHelper.invalidateCache()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        btnTestMusic.setOnClickListener {
            val statusMsg = MediaHelper.resumePlayback(this, openAppIfInactive = true)
            Toast.makeText(this, statusMsg, Toast.LENGTH_SHORT).show()
        }

        val btnMediaAccess = findViewById<Button?>(R.id.btn_media_access)
        updateMediaAccessButton(btnMediaAccess)
        btnMediaAccess?.setOnClickListener {
            if (MediaHelper.isNotificationAccessGranted(this)) {
                MediaHelper.openNotificationSettings(this)
            } else {
                MediaHelper.showNotificationPermissionGuide(this)
            }
        }

        findViewById<Button?>(R.id.btn_choose_music_dialog)?.setOnClickListener {
            startActivity(Intent(this, MusicChooserActivity::class.java))
        }

        // Radial Quick-Dial Setup (1 to 10 Customizable Slots around GitStreak center)
        val containerQuickDial = findViewById<LinearLayout?>(R.id.container_quick_dial_slots)
        val tvQuickDialBadge = findViewById<TextView?>(R.id.tv_quick_dial_count_badge)
        val tvDialCountValue = findViewById<TextView?>(R.id.tv_dial_count_value)
        val btnDialMinus = findViewById<Button?>(R.id.btn_dial_count_minus)
        val btnDialPlus = findViewById<Button?>(R.id.btn_dial_count_plus)

        fun refreshQuickDialSlotsUI() {
            val count = p.quickDialCount
            val countLabel = if (count == 1) "1 App" else "$count Apps"
            tvQuickDialBadge?.text = "$countLabel + Center"
            tvDialCountValue?.text = countLabel
            btnDialMinus?.isEnabled = count > Prefs.MIN_QUICK_DIAL_COUNT
            btnDialMinus?.alpha = if (count > Prefs.MIN_QUICK_DIAL_COUNT) 1f else 0.4f
            btnDialPlus?.isEnabled = count < Prefs.MAX_QUICK_DIAL_COUNT
            btnDialPlus?.alpha = if (count < Prefs.MAX_QUICK_DIAL_COUNT) 1f else 0.4f

            containerQuickDial?.removeAllViews()
            val dialItems = QuickDialHelper.getDialItems(this)
            val density = resources.displayMetrics.density

            for (item in dialItems) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    val pad = (6 * density).toInt()
                    setPadding(0, pad, 0, pad)
                }

                val imgIcon = ImageView(this).apply {
                    val size = (34 * density).toInt()
                    layoutParams = LinearLayout.LayoutParams(size, size).apply {
                        marginEnd = (12 * density).toInt()
                    }
                    if (item.icon != null) {
                        setImageDrawable(item.icon)
                    } else {
                        setImageResource(R.mipmap.ic_launcher)
                    }
                }

                val tvInfo = TextView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    val slotNum = item.slotIndex + 1
                    val subLabel = if (item.isMusic) "Music Quick-Play" else item.packageName
                    text = "Slot $slotNum: ${item.title}\n($subLabel)"
                    setTextColor(Color.WHITE)
                    textSize = 12f
                }

                val btnChange = Button(this).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (36 * density).toInt())
                    text = "Change"
                    textSize = 12f
                    setTextColor(0xFF58A6FF.toInt())
                    setBackgroundResource(R.drawable.bg_btn_secondary)
                    setOnClickListener {
                        showAppPickerDialog(item.slotIndex) {
                            refreshQuickDialSlotsUI()
                        }
                    }
                }

                row.addView(imgIcon)
                row.addView(tvInfo)
                row.addView(btnChange)
                containerQuickDial?.addView(row)
            }
        }
        refreshQuickDialSlotsUI()

        btnDialMinus?.setOnClickListener {
            if (p.quickDialCount > Prefs.MIN_QUICK_DIAL_COUNT) {
                p.quickDialCount = p.quickDialCount - 1
                QuickDialHelper.invalidateCache()
                refreshQuickDialSlotsUI()
            }
        }

        btnDialPlus?.setOnClickListener {
            if (p.quickDialCount < Prefs.MAX_QUICK_DIAL_COUNT) {
                p.quickDialCount = p.quickDialCount + 1
                QuickDialHelper.invalidateCache()
                refreshQuickDialSlotsUI()
            }
        }

        QuickDialHelper.warmCacheAsync(this)

        findViewById<Button?>(R.id.btn_test_open_dial)?.setOnClickListener {
            moveTaskToBack(true)
            val dialIntent = Intent(this, QuickDialActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            }
            startActivity(dialIntent)
            overridePendingTransition(0, 0)
        }

        if (intent.getBooleanExtra("open_quick_dial_settings", false)) {
            val cardQD = findViewById<View?>(R.id.card_quick_dial_setup)
            cardQD?.post {
                cardQD.requestFocus()
            }
        }

        // Battery Settings
        btnBatterySettings.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (e: Exception) {
                Toast.makeText(this, "Please allow GitStreak background activity in Phone Settings.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showAppPickerDialog(slotIndex: Int, onUpdated: () -> Unit) {
        val p = Prefs(this)
        val installedApps = QuickDialHelper.getInstalledAppList(this)
        val labels = mutableListOf("🎵 Smart Music Quick-Play (Resume Preferred Player)")
        labels.addAll(installedApps.map { it.name })

        android.app.AlertDialog.Builder(this)
            .setTitle("Assign App to Slot ${slotIndex + 1}")
            .setItems(labels.toTypedArray()) { _, which ->
                if (which == 0) {
                    p.setQuickDialSlot(slotIndex, "music")
                    Toast.makeText(this, "Slot ${slotIndex + 1} set to Music Quick-Play!", Toast.LENGTH_SHORT).show()
                } else {
                    val chosen = installedApps[which - 1]
                    p.setQuickDialSlot(slotIndex, chosen.packageName)
                    Toast.makeText(this, "Slot ${slotIndex + 1} set to ${chosen.name}!", Toast.LENGTH_SHORT).show()
                }
                QuickDialHelper.invalidateCache()
                onUpdated()
            }
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Reset Default") { _, _ ->
                val def = Prefs.defaultSlotKey(slotIndex)
                p.setQuickDialSlot(slotIndex, def)
                QuickDialHelper.invalidateCache()
                Toast.makeText(this, "Slot ${slotIndex + 1} reset to default!", Toast.LENGTH_SHORT).show()
                onUpdated()
            }
            .show()
    }

    private fun displayDateCommitResult(date: java.time.LocalDate) {
        val p = Prefs(this)
        val st = Streak.compute(p)
        val dateStr = date.toString()
        val cnt = st.counts[dateStr] ?: st.data[dateStr] ?: 0

        val tvDateLabel = findViewById<TextView>(R.id.tv_lookup_date_label) ?: return
        val tvCount = findViewById<TextView>(R.id.tv_lookup_result_count) ?: return
        val tvStatus = findViewById<TextView>(R.id.tv_lookup_result_status) ?: return

        val fullFmt = java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy")
        tvDateLabel.text = "Commits for ${date.format(fullFmt)}"
        tvCount.text = "$cnt ${if (cnt == 1) "commit" else "commits"}"
        if (cnt > 0) {
            tvCount.setTextColor(0xFF56D364.toInt())
            tvStatus.text = "🔥 Active contribution day"
            tvStatus.setTextColor(0xFF58A6FF.toInt())
        } else {
            tvCount.setTextColor(0xFF8B949E.toInt())
            tvStatus.text = "💤 No commits recorded on this date"
            tvStatus.setTextColor(0xFF8B949E.toInt())
        }
    }

    private fun updateCommitActivityUI() {
        val p = Prefs(this)
        val st = Streak.compute(p)
        val today = java.time.LocalDate.now()
        val yesterday = today.minusDays(1)
        val dayBefore = today.minusDays(2)

        val shortFmt = java.time.format.DateTimeFormatter.ofPattern("MMM d")

        val tvCommitsToday = findViewById<TextView>(R.id.tv_commits_today) ?: return
        val tvDateToday = findViewById<TextView>(R.id.tv_date_today) ?: return
        val tvCommitsYesterday = findViewById<TextView>(R.id.tv_commits_yesterday) ?: return
        val tvDateYesterday = findViewById<TextView>(R.id.tv_date_yesterday) ?: return
        val tvCommitsDayBefore = findViewById<TextView>(R.id.tv_commits_day_before) ?: return
        val tvDateDayBefore = findViewById<TextView>(R.id.tv_date_day_before) ?: return

        tvDateToday.text = today.format(shortFmt)
        tvDateYesterday.text = yesterday.format(shortFmt)
        tvDateDayBefore.text = dayBefore.format(shortFmt)

        val countToday = st.counts[today.toString()] ?: if (st.done) 1 else 0
        val countYesterday = st.counts[yesterday.toString()] ?: 0
        val countDayBefore = st.counts[dayBefore.toString()] ?: 0

        tvCommitsToday.text = "$countToday"
        tvCommitsYesterday.text = "$countYesterday"
        tvCommitsDayBefore.text = "$countDayBefore"

        val etDay = findViewById<EditText>(R.id.et_lookup_day)
        val etMonth = findViewById<EditText>(R.id.et_lookup_month)
        val etYear = findViewById<EditText>(R.id.et_lookup_year)

        if (etDay != null && etDay.text.isNullOrBlank()) {
            etDay.setText(String.format("%02d", today.dayOfMonth))
            etMonth?.setText(String.format("%02d", today.monthValue))
            etYear?.setText(today.year.toString())
            displayDateCommitResult(today)
        }
    }

    private fun updateMediaAccessButton(btnMediaAccess: Button?) {
        if (MediaHelper.isNotificationAccessGranted(this)) {
            MediaHelper.ensureNotificationListenerBound(this)
            val counts = MediaListenerService.getNotificationCounts(this)
            val activeApps = counts.size
            val totalNotifs = counts.values.sum()
            btnMediaAccess?.text = if (activeApps > 0) {
                "🟢 Badges Active ($totalNotifs unread across $activeApps apps)"
            } else if (MediaListenerService.isConnected()) {
                "🟢 Notification Badges & Media Access: Active"
            } else {
                "🟡 Notification Access Granted — Connecting..."
            }
            btnMediaAccess?.setTextColor(0xFF56D364.toInt())
        } else {
            btnMediaAccess?.text = "🔔 Enable Notification Badges (2-Step Setup)"
            btnMediaAccess?.setTextColor(0xFF58A6FF.toInt())
        }
    }

    override fun onResume() {
        super.onResume()
        val p = Prefs(this)
        updateCommitActivityUI()
        updateMediaAccessButton(findViewById(R.id.btn_media_access))
        if (p.user.isNotBlank() || p.token.isNotBlank()) {
            Scheduler.refreshNow(this) { _, _ ->
                val imgPreview = findViewById<ImageView>(R.id.img_preview)
                imgPreview.setImageBitmap(Renderer.render(this, p))
                updateCommitActivityUI()
            }
        }
    }
}
