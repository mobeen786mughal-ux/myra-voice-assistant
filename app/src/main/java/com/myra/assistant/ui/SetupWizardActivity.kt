package com.myra.assistant.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.myra.assistant.MainActivity
import com.myra.assistant.data.AiProvider
import com.myra.assistant.data.MyraPreferences

class SetupWizardActivity : AppCompatActivity() {

    private lateinit var prefs: MyraPreferences

    private val micLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = MyraPreferences(this)

        val providers = AiProvider.entries
        val providerSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@SetupWizardActivity,
                android.R.layout.simple_spinner_dropdown_item,
                providers.map { it.displayName }
            )
        }

        val modelInput = EditText(this).apply {
            hint = "Model name (e.g. llama-3.3-70b-versatile)"
            setText(prefs.modelName)
        }

        val apiKeyInput = EditText(this).apply {
            hint = "Enter AI API Key"
            setText(prefs.apiKey)
        }

        val wakeInput = EditText(this).apply {
            hint = "Wake word (default: myra)"
            setText(prefs.wakeWord)
        }

        val stepText = TextView(this).apply {
            text = "Myra First-Time Setup: Permissions, AI Brain & Wake Word"
            textSize = 16f
        }

        val micBtn = Button(this).apply {
            text = "1. Grant Microphone Permission"
            setOnClickListener { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
        }

        val overlayBtn = Button(this).apply {
            text = "2. Allow Display Over Other Apps"
            setOnClickListener {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }

        val accessBtn = Button(this).apply {
            text = "3. Enable Myra Accessibility Service"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val finishBtn = Button(this).apply {
            text = "4. Complete Setup & Launch Myra"
            setOnClickListener {
                val selected = providers[providerSpinner.selectedItemPosition]
                prefs.providerName = selected.name
                prefs.modelName = modelInput.text.toString().ifBlank { selected.defaultModel }
                prefs.apiKey = apiKeyInput.text.toString()
                prefs.wakeWord = wakeInput.text.toString().ifBlank { "myra" }
                prefs.isSetupComplete = true

                startActivity(Intent(this@SetupWizardActivity, MainActivity::class.java))
                finish()
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 64, 40, 40)
            addView(stepText)
            addView(micBtn)
            addView(overlayBtn)
            addView(accessBtn)
            addView(providerSpinner)
            addView(modelInput)
            addView(apiKeyInput)
            addView(wakeInput)
            addView(finishBtn)
        }
        setContentView(layout)
    }
}
