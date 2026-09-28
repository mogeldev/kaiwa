package com.kaiwa.chat

import android.content.Context

/**
 * Everything the user can change, in one place, so no other class touches raw
 * SharedPreferences.
 *
 * The first four fields are what the Settings screen edits. Everything below them
 * exists so the app can talk to APIs that are OpenAI-shaped but not DeepSeek (Azure,
 * OpenRouter, a local Ollama), and is normally set through the config import.
 *
 * The `transcribe*` group is separate again, because voice input is a different
 * service from the chat API: a self-hosted whisper box rather than the chat provider,
 * with its own URL, its own key and its own auth header.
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
     * gate: [ApiClient] refuses any http:// URL unless it is set. It covers the
     * transcription endpoint too, which is often the one that actually needs it.
     */
    var allowCleartext: Boolean
        get() = sp.getBoolean(KEY_ALLOW_CLEARTEXT, false)
        set(value) = sp.edit().putBoolean(KEY_ALLOW_CLEARTEXT, value).apply()

    /**
     * Which of the app's tools the chat request advertises, as a JSON array of names -
     * `["weather", "wikipedia"]` - taken from [Tools.names]. Empty by default: a provider
     * that does not do tool calling may reject a request carrying `tools` rather than
     * ignore it, and this app promises to work with any OpenAI-compatible API.
     */
    var tools: String
        get() = sp.getString(KEY_TOOLS, EMPTY_ARRAY).orEmpty()
        set(value) = sp.edit().putString(KEY_TOOLS, value.trim()).apply()

    // ---- Voice input: the speech-to-text endpoint. ----

    /**
     * Where recordings are transcribed. Blank switches voice input off, and the mic
     * says so rather than failing at the point of use.
     */
    var transcribeBaseUrl: String
        get() = sp.getString(KEY_TRANSCRIBE_BASE_URL, "").orEmpty()
        set(value) = sp.edit()
            .putString(KEY_TRANSCRIBE_BASE_URL, value.trim().trimEnd('/'))
            .apply()

    var transcribeApiKey: String
        get() = sp.getString(KEY_TRANSCRIBE_API_KEY, "").orEmpty()
        set(value) = sp.edit().putString(KEY_TRANSCRIBE_API_KEY, value.trim()).apply()

    var transcribePath: String
        get() = sp.getString(KEY_TRANSCRIBE_PATH, DEFAULT_TRANSCRIBE_PATH)
            ?: DEFAULT_TRANSCRIBE_PATH
        set(value) = sp.edit().putString(KEY_TRANSCRIBE_PATH, value.trim()).apply()

    /**
     * The header the transcribe key travels in. faster-whisper-fastapi uses
     * `X-API-Key`, and a bare key with no scheme - not OpenAI's
     * `Authorization: Bearer`.
     */
    var transcribeHeader: String
        get() = sp.getString(KEY_TRANSCRIBE_HEADER, DEFAULT_TRANSCRIBE_HEADER)
            ?: DEFAULT_TRANSCRIBE_HEADER
        set(value) = sp.edit().putString(KEY_TRANSCRIBE_HEADER, value.trim()).apply()

    /** Prefix in front of the transcribe key. Blank by default, as this API wants. */
    var transcribeScheme: String
        get() = sp.getString(KEY_TRANSCRIBE_SCHEME, "").orEmpty()
        set(value) = sp.edit().putString(KEY_TRANSCRIBE_SCHEME, value.trim()).apply()

    /** The multipart form field the audio file is uploaded as. */
    var transcribeField: String
        get() = sp.getString(KEY_TRANSCRIBE_FIELD, DEFAULT_TRANSCRIBE_FIELD)
            ?: DEFAULT_TRANSCRIBE_FIELD
        set(value) = sp.edit().putString(KEY_TRANSCRIBE_FIELD, value.trim()).apply()

    /**
     * Seconds to wait for a transcript.
     *
     * Deliberately not [timeoutSeconds]: transcription on a CPU box costs about 23
     * seconds before it has looked at the audio, then roughly 0.4 seconds per second
     * of speech. The chat timeout would cut off every recording.
     */
    var transcribeTimeoutSeconds: Int
        get() = sp.getInt(KEY_TRANSCRIBE_TIMEOUT_SECONDS, DEFAULT_TRANSCRIBE_TIMEOUT_SECONDS)
        set(value) = sp.edit().putInt(KEY_TRANSCRIBE_TIMEOUT_SECONDS, value).apply()

    /**
     * Whether the mic has anywhere to send to. The key is optional, because a box on
     * the LAN usually has none.
     */
    val isVoiceConfigured: Boolean
        get() = transcribeBaseUrl.isNotBlank() ||
            transcribePath.startsWith("http://") ||
            transcribePath.startsWith("https://")

    /**
     * Which conversation the chat screen is showing. The chat list writes this and
     * finishes; the chat screen notices the change in onResume.
     */
    var activeChatId: String
        get() = sp.getString(KEY_ACTIVE_CHAT_ID, "").orEmpty()
        set(value) = sp.edit().putString(KEY_ACTIVE_CHAT_ID, value).apply()

    /**
     * A blank key is tolerated only for cleartext (local) endpoints, which normally
     * do not use one. Everything else still has to be given a key.
     */
    val isConfigured: Boolean get() = apiKey.isNotBlank() || allowCleartext

    companion object {
        /** DeepSeek is OpenAI-compatible, so this default works with their API. */
        const val DEFAULT_BASE_URL = "https://api.deepseek.com"
        /**
         * DeepSeek's current model. The name it replaced, deepseek-chat, was retired on
         * 2026-07-24. This default only reaches an install that never stored a model: one
         * stored by an import or by the API form stays as it was, so a config file still
         * naming deepseek-chat has to be changed and imported again.
         */
        const val DEFAULT_MODEL = "deepseek-flash"
        const val DEFAULT_AUTH_HEADER = "Authorization"
        const val DEFAULT_AUTH_SCHEME = "Bearer"
        const val DEFAULT_CHAT_PATH = "/chat/completions"
        const val DEFAULT_MODELS_PATH = "/models"
        const val DEFAULT_TIMEOUT_SECONDS = 90

        /** The shape of the self-hosted faster-whisper setup this was built against. */
        const val DEFAULT_TRANSCRIBE_PATH = "/v2/transcribe"
        const val DEFAULT_TRANSCRIBE_HEADER = "X-API-Key"
        const val DEFAULT_TRANSCRIBE_FIELD = "audio"
        const val DEFAULT_TRANSCRIBE_TIMEOUT_SECONDS = 300

        /** Short replies are a feature on a 320dp screen. */
        const val DEFAULT_SYSTEM_PROMPT =
            "You are Kaiwa, a helpful assistant on a very small phone screen. " +
                "Reply in plain text, keep answers short and direct."

        private const val EMPTY_OBJECT = "{}"
        private const val EMPTY_ARRAY = "[]"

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
        private const val KEY_TOOLS = "tools"
        private const val KEY_TRANSCRIBE_BASE_URL = "transcribe_base_url"
        private const val KEY_TRANSCRIBE_API_KEY = "transcribe_api_key"
        private const val KEY_TRANSCRIBE_PATH = "transcribe_path"
        private const val KEY_TRANSCRIBE_HEADER = "transcribe_header"
        private const val KEY_TRANSCRIBE_SCHEME = "transcribe_scheme"
        private const val KEY_TRANSCRIBE_FIELD = "transcribe_field"
        private const val KEY_TRANSCRIBE_TIMEOUT_SECONDS = "transcribe_timeout_seconds"
        private const val KEY_ACTIVE_CHAT_ID = "active_chat_id"
    }
}
