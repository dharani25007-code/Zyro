package com.dharani.gitstreak

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MusicChooserActivity : Activity() {

    companion object {
        const val EXTRA_AUTO_PLAY = "extra_auto_play"
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(UiScaling.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_music_chooser)

        val shouldAutoPlay = intent.getBooleanExtra(EXTRA_AUTO_PLAY, false)

        val btnClose = findViewById<Button>(R.id.btn_close_chooser)
        val cbRemember = findViewById<CheckBox>(R.id.cb_remember_preference)
        val container = findViewById<LinearLayout>(R.id.container_music_apps)
        val btnAuto = findViewById<Button>(R.id.btn_auto_player)

        btnClose.setOnClickListener { finish() }

        val pm = packageManager
        val realApps = MediaHelper.getInstalledRealPlayers(this)

        if (realApps.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "No dedicated streaming players found. Using universal Android media controls."
                setTextColor(0xFF8B949E.toInt())
                textSize = 13f
                setPadding(0, 16, 0, 16)
            }
            container.addView(emptyTv)
        } else {
            val inflater = LayoutInflater.from(this)
            for (app in realApps) {
                val itemView = inflater.inflate(R.layout.item_music_app, container, false)
                val imgIcon = itemView.findViewById<ImageView>(R.id.img_app_icon)
                val tvName = itemView.findViewById<TextView>(R.id.tv_app_name)
                val tvPkg = itemView.findViewById<TextView>(R.id.tv_app_package)

                tvName.text = app.name
                tvPkg.text = app.packageName

                try {
                    val icon = pm.getApplicationIcon(app.packageName)
                    imgIcon.setImageDrawable(icon)
                } catch (e: Exception) {
                    imgIcon.setImageResource(android.R.drawable.ic_media_play)
                }

                itemView.setOnClickListener {
                    onAppSelected(app.packageName, app.name, cbRemember.isChecked, shouldAutoPlay)
                }

                container.addView(itemView)
            }
        }

        btnAuto.setOnClickListener {
            onAppSelected("auto", "Active / Last Played Player", cbRemember.isChecked, shouldAutoPlay)
        }
    }

    private fun onAppSelected(pkg: String, name: String, remember: Boolean, autoPlay: Boolean) {
        val p = Prefs(this)
        p.musicApp = pkg
        if (remember) {
            p.musicAppChosen = true
        }

        if (autoPlay) {
            val msg = MediaHelper.resumePlayback(this, pkg)
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            p.actionIndex = 1
            StreakWidget.refresh(this, 21)
        } else {
            Toast.makeText(this, "Preferred music player set to $name", Toast.LENGTH_SHORT).show()
        }

        finish()
    }
}
