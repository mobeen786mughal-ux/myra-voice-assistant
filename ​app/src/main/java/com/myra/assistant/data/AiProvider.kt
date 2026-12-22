package com.myra.assistant.data

enum class AiProvider(
    val displayName: String,
    val defaultModel: String,
    val endpoint: String
) {
    GROQ(
        displayName = "Groq",
        defaultModel = "llama-3.3-70b-versatile",
        endpoint = "https://api.groq.com/openai/v1/chat/completions"
    ),
    OPENAI(
        displayName = "OpenAI",
        defaultModel = "gpt-4o",
        endpoint = "https://api.openai.com/v1/chat/completions"
    ),
    GEMINI(
        displayName = "Gemini",
        defaultModel = "gemini-2.5-flash",
        endpoint = "https://generativelanguage.googleapis.com/v1beta/models"
    ),
    CLAUDE(
        displayName = "Claude",
        defaultModel = "claude-sonnet-4-5",
        endpoint = "https://api.anthropic.com/v1/messages"
    ),
    GROK(
        displayName = "Grok",
        defaultModel = "grok-3",
        endpoint = "https://api.x.ai/v1/chat/completions"
    )
}
