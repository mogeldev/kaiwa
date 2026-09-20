package com.kaiwa.chat

import android.content.Context

/**
 * Everything the user can change, in one place, so no other class touches raw
 * SharedPreferences.
 *
 * The first four fields are what the Settings screen edits. Everything below them
 * exists so the app can talk to APIs that are OpenAI-shaped but not DeepSeek (Azure,
 * OpenRouter, a local Ollama), and is normally set through the config import.
 */
class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("kaiwa", Context.MODE_PRIVATE)

    var apiKey: String
        get() = sp.getString(KEY_API_KEY, "").orEmpty()
        set(value) = sp.edit().putString(KEY_API_KEY, value.trim()).apply()

    var baseUrl: String
        get() = sp.getString(KEY_BASE_URL, DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL
        set(value) = sp.edit().putString(KEY_BASE_URL, value.trim().trimEnd('/')).apply()

    var model: String
        get() = sp.getString(KEY_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL
        set(value) = sp.edit().putString(KEY_MODEL, value.trim()).apply()

    var systemPrompt: String
        get() = sp.getString(KEY_SYSTEM_PROMPT, DEFAULT_SYSTEM_PROMPT) ?: DEFAULT_SYSTEM_PROMPT
        set(value) = sp.edit().putString(KEY_SYSTEM_PROMPT, value.trim()).apply()

    // ---- Endpoint compatibility, normally set by importing a config file. ----

    /** Header the key travels in. Azure-style APIs use `api-key` instead. */
    var authHeader: String
        get() = sp.getString(KEY_AUTH_HEADER, DEFAULT_AUTH_HEADER) ?: DEFAULT_AUTH_HEADER
        set(value) = sp.edit().putString(KEY_AUTH_HEADER, value.trim()).apply()

    /** Prefix in front of the key. Blank sends a bare key, again for Azure. */
    var authScheme: String
        get() = sp.getString(KEY_AUTH_SCHEME, DEFAULT_AUTH_SCHEME) ?: DEFAULT_AUTH_SCHEME
        set(value) = sp.edit().putString(KEY_AUTH_SCHEME, value.trim()).apply()

    /** Extra request headers, as a JSON object. */
    var extraHeaders: String
        get() = sp.getString(KEY_EXTRA_HEADERS, EMPTY_OBJECT).orEmpty()
        set(value) = sp.edit().putString(KEY_EXTRA_HEADERS, value.trim()).apply()

    /** Extra URL query parameters, as a JSON object. */
    var extraQuery: String
        get() = sp.getString(KEY_EXTRA_QUERY, EMPTY_OBJECT).orEmpty()
        set(value) = sp.edit().putString(KEY_EXTRA_QUERY, value.trim()).apply()

    /** Extra request-body fields, as a JSON object. Merged in last, so it wins. */
    var extraBody: String
        get() = sp.getString(KEY_EXTRA_BODY, EMPTY_OBJECT).orEmpty()
        set(value) = sp.edit().putString(KEY_EXTRA_BODY, value.trim()).apply()

    var chatPath: String
        get() = sp.getString(KEY_CHAT_PATH, DEFAULT_CHAT_PATH) ?: DEFAULT_CHAT_PATH
        set(value) = sp.edit().putString(KEY_CHAT_PATH, value.trim()).apply()

    var modelsPath: String
        get() = sp.getString(KEY_MODELS_PATH, DEFAULT_MODELS_PATH) ?: DEFAULT_MODELS_PATH
        set(value) = sp.edit().putString(KEY_MODELS_PATH, value.trim()).apply()

    /** Blank means the parameter is left out of the request entirely. */
    var temperature: String
        get() = sp.getString(KEY_TEMPERATURE, "").orEmpty()
        set(value) = sp.edit().putString(KEY_TEMPERATURE, value.trim()).apply()

    var maxTokens: String
        get() = sp.getString(KEY_MAX_TOKENS, "").orEmpty()
        set(value) = sp.edit().putString(KEY_MAX_TOKENS, value.trim()).apply()

    var timeoutSeconds: Int
        get() = sp.getInt(KEY_TIMEOUT_SECONDS, DEFAULT_TIMEOUT_SECONDS)
        set(value) = sp.edit().putInt(KEY_TIMEOUT_SECONDS, value).apply()

    /**
     * Permits plain `http://` endpoints such as a local Ollama or LM Studio.
     *
     * The manifest sets `usesCleartextTraffic="true"` because cleartext policy cannot
     * be changed at runtime (it is compiled into the APK), so this flag is the real
     * gate: [ApiClient] refuses any http:// URL unless it is set.
     */
    var allowCleartext: Boolean
        get() = sp.getBoolean(KEY_ALLOW_CLEARTEXT, false)
        set(value) = sp.edit().putBoolean(KEY_ALLOW_CLEARTEXT, value).apply()

    /**
     * Which conversation the chat screen is showing. The chat list writes this and
     * finishes; the chat screen notices the change in onResume.
     */
    var activeChatId: String
        get() = sp.getString(KEY_ACTIVE_CHAT_ID, "").orEmpty()
        set(value) = sp.edit().putString(KEY_ACTIVE_CHAT_ID, value).apply()

    /**
     * The document last imported from, so "Re-import last file" can skip the picker.
     *
     * Stored as a string: a Storage Access Framework URI stays valid across restarts as
     * long as the read grant was taken, and an unusable one is reported by the importer
     * rather than crashing here.
     */
    var lastConfigUri: String
        get() = sp.getString(KEY_LAST_CONFIG_URI, "").orEmpty()
        set(value) = sp.edit().putString(KEY_LAST_CONFIG_URI, value).apply()

    /**
     * A blank key is tolerated only for cleartext (local) endpoints, which normally
     * do not use one. Everything else still has to be given a key.
     */
    val isConfigured: Boolean get() = apiKey.isNotBlank() || allowCleartext

    companion object {
        /** DeepSeek is OpenAI-compatible, so this default works with their API. */
        const val DEFAULT_BASE_URL = "https://api.deepseek.com"
        const val DEFAULT_MODEL = "deepseek-chat"
        const val DEFAULT_AUTH_HEADER = "Authorization"
        const val DEFAULT_AUTH_SCHEME = "Bearer"
        const val DEFAULT_CHAT_PATH = "/chat/completions"
        const val DEFAULT_MODELS_PATH = "/models"
        const val DEFAULT_TIMEOUT_SECONDS = 90

        /** Short replies are a feature on a 320dp screen. */
        const val DEFAULT_SYSTEM_PROMPT =
            "You are Kaiwa, a helpful assistant on a very small phone screen. " +
                "Reply in plain text, keep answers short and direct."

        private const val EMPTY_OBJECT = "{}"

        private const val KEY_API_KEY = "api_key"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_MODEL = "model"
        private const val KEY_SYSTEM_PROMPT = "system_prompt"
        private const val KEY_AUTH_HEADER = "auth_header"
        private const val KEY_AUTH_SCHEME = "auth_scheme"
        private const val KEY_EXTRA_HEADERS = "extra_headers"
        private const val KEY_EXTRA_QUERY = "extra_query"
        private const val KEY_EXTRA_BODY = "extra_body"
        private const val KEY_CHAT_PATH = "chat_path"
        private const val KEY_MODELS_PATH = "models_path"
        private const val KEY_TEMPERATURE = "temperature"
        private const val KEY_MAX_TOKENS = "max_tokens"
        private const val KEY_TIMEOUT_SECONDS = "timeout_seconds"
        private const val KEY_ALLOW_CLEARTEXT = "allow_cleartext"
        private const val KEY_LAST_CONFIG_URI = "last_config_uri"
        private const val KEY_ACTIVE_CHAT_ID = "active_chat_id"
    }
}
