package com.myra.assistant.data

import android.content.Context

class MyraPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("myra_prefs", Context.MODE_PRIVATE)

    var isSetupComplete: Boolean
        get() = prefs.getBoolean("setup_complete", false)
        set(value) = prefs.edit().putBoolean("setup_complete", value).apply()

    var wakeWord: String
        get() = prefs.getString("wake_word", "myra") ?: "myra"
        set(value) = prefs.edit().putString("wake_word", value.lowercase().trim().ifBlank { "myra" }).apply()

    var providerName: String
        get() = prefs.getString("provider_name", "GROQ") ?: "GROQ"
        set(value) = prefs.edit().putString("provider_name", value).apply()

    var modelName: String
        get() = prefs.getString("model_name", "llama-3.3-70b-versatile") ?: "llama-3.3-70b-versatile"
        set(value) = prefs.edit().putString("model_name", value.trim()).apply()

    var apiKey: String
        get() = prefs.getString("api_key", "") ?: ""
        set(value) = prefs.edit().putString("api_key", value.trim()).apply()

    var accentColorHex: String
        get() = prefs.getString("accent_color", "#00F5D4") ?: "#00F5D4"
        set(value) = prefs.edit().putString("accent_color", value.trim()).apply()

    var overlayScale: Float
        get() = prefs.getFloat("overlay_scale", 1.0f)
        set(value) = prefs.edit().putFloat("overlay_scale", value.coerceIn(0.6f, 1.8f)).apply()

    var panelOpacity: Float
        get() = prefs.getFloat("panel_opacity", 0.85f)
        set(value) = prefs.edit().putFloat("panel_opacity", value.coerceIn(0.35f, 1.0f)).apply()

    var speechRate: Float
        get() = prefs.getFloat("speech_rate", 1.0f)
        set(value) = prefs.edit().putFloat("speech_rate", value.coerceIn(0.6f, 1.6f)).apply()

    var speechPitch: Float
        get() = prefs.getFloat("speech_pitch", 1.05f)
        set(value) = prefs.edit().putFloat("speech_pitch", value.coerceIn(0.6f, 1.5f)).apply()
}
