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
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {

    private val previewHandler = Handler(Looper.getMainLooper())

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(UiScaling.wrapContext(newBase))
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContentView(R.layout.activity_main)

        val p = Prefs(this)

        // Auto-request notifications permission on Android 13+ (API 33+)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }

        ReminderManager.createChannel(this)
        ReminderManager.scheduleAlarms(this)

        val tvHeaderBadge = findViewById<TextView>(R.id.tv_header_badge)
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
            if (isFinishing || isDestroyed) return
            imgPreview.setImageBitmap(Renderer.render(this, p, animStage))
            tvPreviewStatus.text = "● ONLINE"
            if (animStage == 0) {
                updateCommitActivityUI()
            }
        }

        fun updateAuthUI() {
            if (p.token.isNotBlank()) {
                val name = if (p.user.isNotBlank()) "@${p.user}" else "LINKED"
                tvAccountStatus.text = "🟢 Neural Link Active: $name (Public + Private)"
                tvAccountStatus.setBackgroundResource(R.drawable.bg_hud_chip)
                tvAccountStatus.setTextColor(0xFF56D364.toInt())
                tvHeaderBadge.text = "● $name"
                tvHeaderBadge.setTextColor(0xFF56D364.toInt())
                btnDisconnect.visibility = View.VISIBLE
                etUsername.setText(p.user)
                etToken.setText(p.token)
            } else if (p.user.isNotBlank()) {
                tvAccountStatus.text = "🟢 Connected: @${p.user} (Public Telemetry)"
                tvAccountStatus.setBackgroundResource(R.drawable.bg_hud_chip)
                tvAccountStatus.setTextColor(0xFF56D364.toInt())
                tvHeaderBadge.text = "● @${p.user}"
                tvHeaderBadge.setTextColor(0xFF56D364.toInt())
                btnDisconnect.visibility = View.VISIBLE
                etUsername.setText(p.user)
                etToken.setText("")
            } else {
                tvAccountStatus.text = "⚪ Standby — Enter GitHub username or token"
                tvAccountStatus.setBackgroundResource(R.drawable.bg_hud_chip)
                tvAccountStatus.setTextColor(0xFF8B9BB4.toInt())
                tvHeaderBadge.text = "● STANDBY"
                tvHeaderBadge.setTextColor(0xFF58A6FF.toInt())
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
                    Toast.makeText(this, "Deploying Zyro widget to Home Screen...", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Long-press your Home Screen > Widgets > Zyro to add.", Toast.LENGTH_LONG).show()
                }
            } else {
                Toast.makeText(this, "Long-press your Home Screen > Widgets > Zyro to add.", Toast.LENGTH_LONG).show()
            }
        }

        updateAuthUI()
        updatePreview()

        // Interactive character preview tap animation (leak-safe & cancels prior queued frames)
        imgPreview.setOnClickListener {
            p.lastWidgetTapTime = System.currentTimeMillis()
            p.actionIndex = (p.actionIndex + 1) % 5

            try {
                val v = getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                if (v != null && v.hasVibrator()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        v.vibrate(android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_CLICK))
                    } else {
                        v.vibrate(android.os.VibrationEffect.createOneShot(20, 80))
                    }
                }
            } catch (e: Exception) {}

            previewHandler.removeCallbacksAndMessages(null)
            updatePreview(1)
            previewHandler.postDelayed({ updatePreview(2) }, 180L)
            previewHandler.postDelayed({ updatePreview(3) }, 380L)
            previewHandler.postDelayed({ updatePreview(4) }, 580L)
            previewHandler.postDelayed({ updatePreview(0) }, 2400L)
        }

        btnPinWidget.setOnClickListener { pinWidget() }

        // Date Lookup & Commit Telemetry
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
                val dt = java.time.LocalDate.of(yStr.toInt(), mStr.toInt(), dStr.toInt())
                displayDateCommitResult(dt)
            } catch (e: Exception) {
                Toast.makeText(this, "Enter valid DD, MM, YYYY", Toast.LENGTH_SHORT).show()
            }
        }

        btnPickDate?.setOnClickListener {
            val nowDt = java.time.LocalDate.now()
            DatePickerDialog(this, { _, year, monthZeroBased, dayOfMonth ->
                setDateFieldsAndLookup(java.time.LocalDate.of(year, monthZeroBased + 1, dayOfMonth))
            }, nowDt.year, nowDt.monthValue - 1, nowDt.dayOfMonth).show()
        }

        cardToday?.setOnClickListener { setDateFieldsAndLookup(java.time.LocalDate.now()) }
        cardYesterday?.setOnClickListener { setDateFieldsAndLookup(java.time.LocalDate.now().minusDays(1)) }
        cardDayBefore?.setOnClickListener { setDateFieldsAndLookup(java.time.LocalDate.now().minusDays(2)) }

        // Read-only profile scope token generator (read:user never grants repo write access)
        btnGenToken.setOnClickListener {
            val url = "https://github.com/settings/tokens/new?description=Zyro+Read-Only+Telemetry&scopes=read:user"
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

            Toast.makeText(this, "Syncing GitHub telemetry...", Toast.LENGTH_SHORT).show()
            tvPreviewStatus.text = "● SYNCING..."

            Thread {
                val verifiedPair = if (token.isNotBlank()) GitHubApi.verifyToken(token) else null
                if (token.isNotBlank() && verifiedPair == null) {
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        tvPreviewStatus.text = "● ERROR"
                        Toast.makeText(this, "Token verification failed — check token or network.", Toast.LENGTH_LONG).show()
                    }
                    return@Thread
                }
                val effectiveUser = verifiedPair?.first ?: user
                val effectiveToken = if (verifiedPair != null) token else ""

                val res = if (effectiveToken.isNotBlank()) {
                    GitHubApi.fetchWithToken(effectiveToken, effectiveUser.ifBlank { null })
                        ?: if (effectiveUser.isNotBlank()) GitHubApi.fetchPublic(effectiveUser) else null
                } else {
                    GitHubApi.fetchPublic(effectiveUser)
                }

                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (res != null) {
                        val finalUser = res.username?.takeIf { it.isNotBlank() } ?: effectiveUser
                        try {
                            p.token = effectiveToken
                        } catch (e: Exception) {
                            tvPreviewStatus.text = "● ERROR"
                            Toast.makeText(this, "Secure Keystore encryption unavailable on device.", Toast.LENGTH_LONG).show()
                            return@runOnUiThread
                        }
                        p.user = finalUser
                        Scheduler.persistCalendarResult(p, finalUser, res)

                        updateAuthUI()
                        updatePreview()
                        StreakWidget.refresh(this)
                        Scheduler.start(this)

                        Toast.makeText(this, "Telemetry synced for @$finalUser", Toast.LENGTH_LONG).show()
                    } else {
                        tvPreviewStatus.text = "● ERROR"
                        Toast.makeText(this, "Sync failed — verify username or connection.", Toast.LENGTH_LONG).show()
                    }
                }
            }.start()
        }

        btnDisconnect.setOnClickListener {
            p.token = ""
            p.user = ""
            p.cache = ""
            p.cacheUser = ""
            p.lastSync = 0L
            p.lastRenderDate = ""
            p.totalContributions = 0
            updateAuthUI()
            updatePreview()
            StreakWidget.refresh(this)
            Toast.makeText(this, "Disconnected GitHub account.", Toast.LENGTH_SHORT).show()
        }

        // Companion Setup
        val spinnerCharacter = findViewById<Spinner>(R.id.spinner_character)
        val charKeys = Renderer.CHARACTERS.map { it.id }
        val charNames = Renderer.CHARACTERS.map { it.name }
        spinnerCharacter.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, charNames)
        val resolvedMascot = Renderer.resolveMascotId(p.mascot)
        spinnerCharacter.setSelection(charKeys.indexOf(resolvedMascot).coerceAtLeast(0))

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
        spinnerTheme.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, themeNames)
        spinnerTheme.setSelection(themeKeys.indexOf(p.theme).coerceAtLeast(0))

        etCustomHex.setText(p.custom)
        etCustomHex.visibility = if (p.theme == "custom") View.VISIBLE else View.GONE
        etCustomHex.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val hex = s?.toString()?.trim() ?: return
                if (hex.startsWith("#") && (hex.length == 7 || hex.length == 9)) {
                    p.custom = hex
                    if (p.theme == "custom") {
                        updatePreview()
                        StreakWidget.refresh(this@MainActivity)
                    }
                }
            }
        })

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
        var hh = p.hour
        var mm = p.minute
        fun updateDeadlineDisplay() {
            tvDeadlineDisplay.text = Renderer.fmt(hh, mm)
        }
        updateDeadlineDisplay()

        btnChangeTime.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                hh = h
                mm = m
                p.hour = hh
                p.minute = mm
                updateDeadlineDisplay()
                updatePreview()
                StreakWidget.refresh(this)
                ReminderManager.scheduleAlarms(this)
            }, hh, mm, false).show()
        }

        val btnTestNotification = findViewById<Button>(R.id.btn_test_notification)
        btnTestNotification.setOnClickListener {
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
                Toast.makeText(this, "Tap ALLOW on the notification prompt.", Toast.LENGTH_LONG).show()
            } else {
                ReminderManager.checkAndRemind(this, isTest = true)
                Toast.makeText(this, "🔔 Test cutoff alert dispatched!", Toast.LENGTH_SHORT).show()
            }
        }

        // Notification Badges Setup (inside Orbital Dial Console)
        val btnMediaAccess = findViewById<Button?>(R.id.btn_media_access)
        updateMediaAccessButton(btnMediaAccess)
        btnMediaAccess?.setOnClickListener {
            if (MediaHelper.isNotificationAccessGranted(this)) {
                MediaHelper.openNotificationSettings(this)
            } else {
                MediaHelper.showNotificationPermissionGuide(this)
            }
        }

        // Orbital Dial Matrix Setup (1 to 24 Customizable Nodes around Zyro center)
        val containerQuickDial = findViewById<LinearLayout?>(R.id.container_quick_dial_slots)
        val tvQuickDialBadge = findViewById<TextView?>(R.id.tv_quick_dial_count_badge)
        val tvDialCountValue = findViewById<TextView?>(R.id.tv_dial_count_value)
        val btnDialMinus = findViewById<Button?>(R.id.btn_dial_count_minus)
        val btnDialPlus = findViewById<Button?>(R.id.btn_dial_count_plus)

        fun refreshQuickDialSlotsUI() {
            val count = p.quickDialCount
            val countLabel = if (count == 1) "1 Node" else "$count Nodes"
            tvQuickDialBadge?.text = "$countLabel + Core"
            tvDialCountValue?.text = countLabel
            btnDialMinus?.isEnabled = count > Prefs.MIN_QUICK_DIAL_COUNT
            btnDialMinus?.alpha = if (count > Prefs.MIN_QUICK_DIAL_COUNT) 1f else 0.4f
            btnDialPlus?.isEnabled = count < Prefs.MAX_QUICK_DIAL_COUNT
            btnDialPlus?.alpha = if (count < Prefs.MAX_QUICK_DIAL_COUNT) 1f else 0.4f

            containerQuickDial?.removeAllViews()
            val dialItems = QuickDialHelper.getDialItemsFastForUI(this)
            val density = resources.displayMetrics.density
            val slotIconViews = HashMap<Int, ImageView>(dialItems.size)

            for (item in dialItems) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    val pad = (6 * density).toInt()
                    setPadding(0, pad, 0, pad)
                }

                val imgIcon = ImageView(this).apply {
                    val size = (32 * density).toInt()
                    layoutParams = LinearLayout.LayoutParams(size, size).apply {
                        marginEnd = (12 * density).toInt()
                    }
                    if (item.icon != null) {
                        setImageDrawable(item.icon)
                    } else {
                        setImageResource(R.mipmap.ic_launcher)
                    }
                }
                slotIconViews[item.slotIndex] = imgIcon

                val tvInfo = TextView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = (8 * density).toInt()
                    }
                    val nodeNum = String.format("%02d", item.slotIndex + 1)
                    text = "NODE $nodeNum: ${item.title}\n(${item.packageName})"
                    setTextColor(Color.WHITE)
                    textSize = 12f
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }

                val btnChange = Button(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        (36 * density).toInt()
                    )
                    minHeight = (36 * density).toInt()
                    val hPad = (12 * density).toInt()
                    setPadding(hPad, 0, hPad, 0)
                    text = "SET"
                    textSize = 11.5f
                    maxLines = 1
                    setAutoSizeTextTypeUniformWithConfiguration(
                        8, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP
                    )
                    setTextColor(0xFF58A6FF.toInt())
                    setBackgroundResource(R.drawable.bg_hud_btn_ghost)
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
            QuickDialHelper.loadMissingIconsAsync(this, dialItems) { slotIdx, drawable ->
                if (!isFinishing && !isDestroyed) {
                    slotIconViews[slotIdx]?.setImageDrawable(drawable)
                }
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
            val noAnimOpts = android.app.ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()
            startActivity(dialIntent, noAnimOpts)
        }

        if (intent.getBooleanExtra("open_quick_dial_settings", false)) {
            val cardQD = findViewById<View?>(R.id.card_quick_dial_setup)
            cardQD?.post { cardQD.requestFocus() }
        }

        btnBatterySettings.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (e: Exception) {
                Toast.makeText(this, "Please allow Zyro background activity in Phone Settings.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showAppPickerDialog(slotIndex: Int, onUpdated: () -> Unit) {
        val p = Prefs(this)
        val installedApps = QuickDialHelper.getInstalledAppList(this)
        if (installedApps.isEmpty()) {
            Toast.makeText(this, "No launchable apps found", Toast.LENGTH_SHORT).show()
            return
        }
        val labels = installedApps.map { it.name }.toTypedArray()

        android.app.AlertDialog.Builder(this)
            .setTitle("Assign App to Node ${String.format("%02d", slotIndex + 1)}")
            .setItems(labels) { _, which ->
                val chosen = installedApps[which]
                p.setQuickDialSlot(slotIndex, chosen.packageName)
                QuickDialHelper.invalidateCache()
                Toast.makeText(this, "Node ${slotIndex + 1} set to ${chosen.name}!", Toast.LENGTH_SHORT).show()
                onUpdated()
            }
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Reset Default") { _, _ ->
                val def = Prefs.defaultSlotKey(slotIndex)
                p.setQuickDialSlot(slotIndex, def)
                QuickDialHelper.invalidateCache()
                Toast.makeText(this, "Node ${slotIndex + 1} reset to default!", Toast.LENGTH_SHORT).show()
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
        tvDateLabel.text = "Telemetry for ${date.format(fullFmt)}"
        tvCount.text = "$cnt ${if (cnt == 1) "commit" else "commits"}"
        if (cnt > 0) {
            tvCount.setTextColor(0xFF56D364.toInt())
            tvStatus.text = "● Active Contribution Day"
            tvStatus.setTextColor(0xFF58A6FF.toInt())
        } else {
            tvCount.setTextColor(0xFF8B9BB4.toInt())
            tvStatus.text = "○ No commits recorded on this date"
            tvStatus.setTextColor(0xFF8B9BB4.toInt())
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
        } else {
            val dVal = etDay?.text?.toString()?.trim()?.toIntOrNull()
            val mVal = etMonth?.text?.toString()?.trim()?.toIntOrNull()
            val yVal = etYear?.text?.toString()?.trim()?.toIntOrNull()
            if (dVal != null && mVal != null && yVal != null) {
                try {
                    displayDateCommitResult(java.time.LocalDate.of(yVal, mVal, dVal))
                } catch (e: Exception) {}
            }
        }
    }

    private fun updateMediaAccessButton(btnMediaAccess: Button?) {
        if (MediaHelper.isNotificationAccessGranted(this)) {
            val counts = MediaListenerService.getCachedNotificationCounts()
            val activeApps = counts.size
            val totalNotifs = counts.values.sum()
            btnMediaAccess?.text = if (activeApps > 0) {
                "🟢 LIVE BADGES ACTIVE ($totalNotifs UNREAD / $activeApps APPS)"
            } else if (MediaListenerService.isConnected()) {
                "🟢 LIVE NOTIFICATION BADGES: ONLINE"
            } else {
                "🟡 PERMISSION GRANTED — CONNECTING..."
            }
            btnMediaAccess?.setTextColor(0xFF56D364.toInt())
            MediaListenerService.refreshActiveSnapshotAsync(this)
        } else {
            btnMediaAccess?.text = "🔔 ENABLE LIVE APP BADGES (2-STEP SETUP)"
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
                if (!isFinishing && !isDestroyed) {
                    val imgPreview = findViewById<ImageView>(R.id.img_preview)
                    imgPreview?.setImageBitmap(Renderer.render(this, p))
                    updateCommitActivityUI()
                }
            }
        }
    }

    override fun onDestroy() {
        previewHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
