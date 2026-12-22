package com.myra.assistant.ui

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.myra.assistant.data.AiProvider
import com.myra.assistant.data.MyraPreferences

class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: MyraPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = MyraPreferences(this)

        val providers = AiProvider.entries
        val currentIdx = providers.indexOfFirst { it.name == prefs.providerName }.coerceAtLeast(0)

        val providerSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@SettingsActivity,
                android.R.layout.simple_spinner_dropdown_item,
                providers.map { it.displayName }
            )
            setSelection(currentIdx)
        }

        val modelInput = EditText(this).apply {
            hint = "Model"
            setText(prefs.modelName)
        }

        val apiKeyInput = EditText(this).apply {
            hint = "API Key"
            setText(prefs.apiKey)
        }

        val wakeInput = EditText(this).apply {
            hint = "Wake Word (e.g. myra)"
            setText(prefs.wakeWord)
        }

        val accentInput = EditText(this).apply {
            hint = "Accent Hex Color (e.g. #00F5D4)"
            setText(prefs.accentColorHex)
        }

        val scaleInput = EditText(this).apply {
            hint = "3D Scale (0.6 - 1.8)"
            setText(prefs.overlayScale.toString())
        }

        val opacityInput = EditText(this).apply {
            hint = "Panel Opacity (0.35 - 1.0)"
            setText(prefs.panelOpacity.toString())
        }

        val rateInput = EditText(this).apply {
            hint = "Voice Rate (0.6 - 1.6)"
            setText(prefs.speechRate.toString())
        }

        val pitchInput = EditText(this).apply {
            hint = "Voice Pitch (0.6 - 1.5)"
            setText(prefs.speechPitch.toString())
        }

        val saveBtn = Button(this).apply {
            text = "Save Myra Settings"
            setOnClickListener {
                val chosen = providers[providerSpinner.selectedItemPosition]
                prefs.providerName = chosen.name
                prefs.modelName = modelInput.text.toString().ifBlank { chosen.defaultModel }
                prefs.apiKey = apiKeyInput.text.toString()
                prefs.wakeWord = wakeInput.text.toString().ifBlank { "myra" }
                prefs.accentColorHex = accentInput.text.toString().ifBlank { "#00F5D4" }
                prefs.overlayScale = scaleInput.text.toString().toFloatOrNull() ?: 1.0f
                prefs.panelOpacity = opacityInput.text.toString().toFloatOrNull() ?: 0.85f
                prefs.speechRate = rateInput.text.toString().toFloatOrNull() ?: 1.0f
                prefs.speechPitch = pitchInput.text.toString().toFloatOrNull() ?: 1.05f
                finish()
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 64, 40, 40)
            addView(TextView(this@SettingsActivity).apply { text = "Myra AI & UI Customization" })
            addView(providerSpinner)
            addView(modelInput)
            addView(apiKeyInput)
            addView(wakeInput)
            addView(accentInput)
            addView(scaleInput)
            addView(opacityInput)
            addView(rateInput)
            addView(pitchInput)
            addView(saveBtn)
        }
        setContentView(layout)
    }
}
