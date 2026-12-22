package com.myra.assistant

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.myra.assistant.data.MyraPreferences
import com.myra.assistant.overlay.FloatingMyraService
import com.myra.assistant.ui.HistoryActivity
import com.myra.assistant.ui.SettingsActivity
import com.myra.assistant.ui.SetupWizardActivity

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: MyraPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = MyraPreferences(this)

        if (!prefs.isSetupComplete) {
            startActivity(Intent(this, SetupWizardActivity::class.java))
            finish()
            return
        }

        val header = TextView(this).apply {
            text = "MYRA ASSISTANT\nWake Word: \"${prefs.wakeWord}\" • Provider: ${prefs.providerName}"
            textSize = 18f
        }

        val startFloatingBtn = Button(this).apply {
            text = "Start Floating 3D Myra"
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                    return@setOnClickListener
                }
                val svc = Intent(this@MainActivity, FloatingMyraService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(svc)
                } else {
                    startService(svc)
                }
            }
        }

        val stopFloatingBtn = Button(this).apply {
            text = "Stop Floating 3D Myra"
            setOnClickListener {
                stopService(Intent(this@MainActivity, FloatingMyraService::class.java))
            }
        }

        val settingsBtn = Button(this).apply {
            text = "Customize UI, AI & Voice Settings"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            }
        }

        val historyBtn = Button(this).apply {
            text = "View Chat & Action History"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, HistoryActivity::class.java))
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(header)
            addView(startFloatingBtn)
            addView(stopFloatingBtn)
            addView(settingsBtn)
            addView(historyBtn)
        }
        setContentView(layout)
    }
}
