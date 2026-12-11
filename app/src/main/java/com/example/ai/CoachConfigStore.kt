package com.example.ai

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CoachProviderPreset(
    val displayName: String,
    val baseUrl: String,
    val defaultModel: String,
    val fastModel: String,
    val deepModel: String,
    val hintText: String
) {
    // "-latest" aliases track Google's current Flash models, so renames don't break the coach.
    GEMINI_FREE(
        displayName = "Google Gemini (Free)",
        baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
        defaultModel = "gemini-flash-latest",
        fastModel = "gemini-flash-lite-latest",
        deepModel = "gemini-flash-latest",
        hintText = "Free key at aistudio.google.com/apikey, no card needed"
    ),
    QWEN_DASHSCOPE(
        displayName = "Qwen (Alibaba Cloud)",
        baseUrl = "https://dashscope-intl.aliyuncs.com/compatible-mode/v1/chat/completions",
        defaultModel = "qwen-plus",
        fastModel = "qwen-turbo",
        deepModel = "qwen-max",
        hintText = "Free tier via Alibaba Model Studio (DashScope Intl)"
    ),
    OPENROUTER_FREE(
        displayName = "OpenRouter (Free Qwen)",
        baseUrl = "https://openrouter.ai/api/v1/chat/completions",
        defaultModel = "qwen/qwen3-32b:free",
        fastModel = "qwen/qwen-2.5-7b-instruct:free",
        deepModel = "qwen/qwen3-235b-a22b:free",
        hintText = "Free :free models via openrouter.ai"
    ),
    // Groq retired qwen3-32b and llama-3.x for free/developer tiers in mid-2026 (checked 2026-12-10);
    // GPT-OSS are its recommended replacements.
    GROQ_FREE(
        displayName = "Groq (Fast, Free)",
        baseUrl = "https://api.groq.com/openai/v1/chat/completions",
        defaultModel = "openai/gpt-oss-120b",
        fastModel = "openai/gpt-oss-20b",
        deepModel = "openai/gpt-oss-120b",
        hintText = "Free key at console.groq.com, no card needed"
    )
}

enum class CoachConnectionMode {
    PROXY,
    BYOK,
    UNCONFIGURED
}

data class CoachConnectionConfig(
    val proxyUrl: String = BuildConfig.DEFAULT_COACH_PROXY_URL,
    val customApiKey: String = "",
    val providerPreset: CoachProviderPreset = CoachProviderPreset.GEMINI_FREE,
    val preferByokOverProxy: Boolean = false
) {
    val hasProxy: Boolean get() = proxyUrl.trim().isNotEmpty()
    val hasCustomKey: Boolean get() = customApiKey.trim().isNotEmpty()

    val activeMode: CoachConnectionMode
        get() = when {
            preferByokOverProxy && hasCustomKey -> CoachConnectionMode.BYOK
            hasProxy -> CoachConnectionMode.PROXY
            hasCustomKey -> CoachConnectionMode.BYOK
            else -> CoachConnectionMode.UNCONFIGURED
        }

    val isReady: Boolean get() = activeMode != CoachConnectionMode.UNCONFIGURED

    val activeEndpointSummary: String
        get() = when (activeMode) {
            CoachConnectionMode.PROXY -> "Free DayFlow AI server"
            CoachConnectionMode.BYOK -> "Your key · ${providerPreset.displayName}"
            CoachConnectionMode.UNCONFIGURED -> "Not connected"
        }
}

class CoachConfigStore private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(readConfig())
    val config: StateFlow<CoachConnectionConfig> = _config.asStateFlow()

    private fun readConfig(): CoachConnectionConfig {
        val savedProxy = prefs.getString(KEY_PROXY_URL, null)
        val effectiveProxy = savedProxy?.trim().takeUnless { it.isNullOrEmpty() }
            ?: BuildConfig.DEFAULT_COACH_PROXY_URL.trim()
        val apiKey = prefs.getString(KEY_CUSTOM_API_KEY, "").orEmpty().trim()
        val presetName = prefs.getString(KEY_PROVIDER_PRESET, CoachProviderPreset.GEMINI_FREE.name)
        val preset = CoachProviderPreset.entries.firstOrNull { it.name == presetName }
            ?: CoachProviderPreset.GEMINI_FREE
        val preferByok = prefs.getBoolean(KEY_PREFER_BYOK, false)

        return CoachConnectionConfig(
            proxyUrl = effectiveProxy,
            customApiKey = apiKey,
            providerPreset = preset,
            preferByokOverProxy = preferByok
        )
    }

    fun updateConfig(
        proxyUrl: String,
        customApiKey: String,
        providerPreset: CoachProviderPreset,
        preferByokOverProxy: Boolean
    ): Result<CoachConnectionConfig> {
        val cleanProxy = proxyUrl.trim()
        if (cleanProxy.isNotEmpty() && !isValidEndpointUrl(cleanProxy)) {
            return Result.failure(
                IllegalArgumentException("Proxy URL must start with https:// (or http://localhost).")
            )
        }
        val cleanKey = customApiKey.trim()
        prefs.edit()
            .putString(KEY_PROXY_URL, cleanProxy)
            .putString(KEY_CUSTOM_API_KEY, cleanKey)
            .putString(KEY_PROVIDER_PRESET, providerPreset.name)
            .putBoolean(KEY_PREFER_BYOK, preferByokOverProxy)
            .apply()

        val next = readConfig()
        _config.value = next
        return Result.success(next)
    }

    fun clearCustomKey() {
        prefs.edit()
            .remove(KEY_CUSTOM_API_KEY)
            .putBoolean(KEY_PREFER_BYOK, false)
            .apply()
        _config.value = readConfig()
    }

    companion object {
        private const val PREFS_NAME = "dayflow_coach_prefs"
        private const val KEY_PROXY_URL = "proxy_url"
        private const val KEY_CUSTOM_API_KEY = "custom_api_key"
        private const val KEY_PROVIDER_PRESET = "provider_preset"
        private const val KEY_PREFER_BYOK = "prefer_byok"

        @Volatile
        private var INSTANCE: CoachConfigStore? = null

        fun getInstance(context: Context): CoachConfigStore {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CoachConfigStore(context.applicationContext).also { INSTANCE = it }
            }
        }

        fun isValidEndpointUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (trimmed.startsWith("https://", ignoreCase = true) && trimmed.length > 10) {
                return true
            }
            return trimmed.startsWith("http://localhost", ignoreCase = true) ||
                trimmed.startsWith("http://10.0.2.2", ignoreCase = true) ||
                trimmed.startsWith("http://127.0.0.1", ignoreCase = true)
        }
    }
}
