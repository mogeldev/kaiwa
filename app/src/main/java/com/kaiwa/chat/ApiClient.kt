package com.kaiwa.chat

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Minimal client for any OpenAI-compatible API (DeepSeek by default).
 *
 * Built on HttpURLConnection + org.json deliberately: both ship with Android, so the
 * app carries no networking or JSON dependency at all. On a Snapdragon 210 with 1 GB
 * of RAM that is worth more than the convenience of Retrofit/OkHttp.
 *
 * Everything that varies between providers comes from [Prefs]: the auth header and
 * scheme, the request paths, extra headers/query/body fields, and the read timeout.
 *
 * All calls block; callers must run them off the main thread.
 */
object ApiClient {

    sealed class Result {
        data class Success(val content: String) : Result()
        data class Failure(val message: String) : Result()
    }

    private const val CONNECT_TIMEOUT_MS = 15_000

    /** POST to the configured chat path. */
    fun send(prefs: Prefs, history: List<Message>): Result {
        val endpoint = buildEndpoint(prefs, prefs.chatPath)
        return request(prefs, "POST", endpoint, buildBody(prefs, history)) { raw ->
            Result.Success(extractContent(raw))
        }
    }

    /** GET the configured models path - doubles as a connectivity and credential check. */
    fun listModels(prefs: Prefs): Result {
        val endpoint = buildEndpoint(prefs, prefs.modelsPath)
        return request(prefs, "GET", endpoint, null) { raw ->
            Result.Success(summariseModels(raw))
        }
    }

    /**
     * Joins the base URL and a path, then appends any configured query parameters.
     * A path may be absolute, which is how an endpoint that happens to live somewhere
     * else entirely can be reached.
     */
    private fun buildEndpoint(prefs: Prefs, path: String): String {
        val absolute = path.startsWith("http://") || path.startsWith("https://")
        val target =
            if (absolute) path else prefs.baseUrl.trimEnd('/') + "/" + path.trimStart('/')

        val query = parseObject(prefs.extraQuery)
        if (query.length() == 0) return target

        val encoded = query.keys().asSequence()
            .map { name -> name + "=" + URLEncoder.encode(query.optString(name), "UTF-8") }
            .joinToString("&")

        return target + (if (target.contains('?')) "&" else "?") + encoded
    }

    private inline fun request(
        prefs: Prefs,
        method: String,
        endpoint: String,
        body: String?,
        onSuccess: (String) -> Result
    ): Result {
        // Cleartext policy is compiled into the APK and cannot be changed at runtime, so
        // the manifest permits http:// and this is the gate that actually enforces it.
        if (endpoint.startsWith("http://") && !prefs.allowCleartext) {
            return Result.Failure(
                "Plain http:// is disabled.\n\nSet \"allowCleartext\": true in the config " +
                    "if this endpoint is yours, or use https://."
            )
        }

        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = prefs.timeoutSeconds.coerceIn(5, 600) * 1000

                // A blank key is normal for a local server; send no auth header at all.
                val key = prefs.apiKey
                if (key.isNotBlank() && prefs.authHeader.isNotBlank()) {
                    val scheme = prefs.authScheme
                    setRequestProperty(
                        prefs.authHeader,
                        if (scheme.isBlank()) key else "$scheme $key"
                    )
                }

                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Kaiwa/1.0 (Android)")

                val headers = parseObject(prefs.extraHeaders)
                headers.keys().forEach { name -> setRequestProperty(name, headers.optString(name)) }

                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
            }

            if (body != null) {
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }

            val code = conn.responseCode
            val raw = readAll(if (code in 200..299) conn.inputStream else conn.errorStream)

            if (code in 200..299) onSuccess(raw) else Result.Failure(describeHttpError(code, raw))
        } catch (e: Exception) {
            Result.Failure(describeThrowable(e))
        } finally {
            conn?.disconnect()
        }
    }

    private fun buildBody(prefs: Prefs, history: List<Message>): String {
        val messages = JSONArray()

        if (prefs.systemPrompt.isNotBlank()) {
            messages.put(
                JSONObject()
                    .put("role", Message.ROLE_SYSTEM)
                    .put("content", prefs.systemPrompt)
            )
        }

        history.asSequence()
            .filter { !it.pending && !it.isError && it.content.isNotBlank() }
            .toList()
            .takeLast(ChatStore.MAX_MESSAGES)
            .forEach { messages.put(JSONObject().put("role", it.role).put("content", it.content)) }

        val root = JSONObject()
            .put("model", prefs.model)
            .put("messages", messages)
            .put("stream", false)

        // Only sent when set, so a provider that rejects unknown parameters is unaffected.
        prefs.temperature.toDoubleOrNull()?.let { root.put("temperature", it) }
        prefs.maxTokens.toIntOrNull()?.let { root.put("max_tokens", it) }

        // Provider-specific fields last, so they can override the standard ones.
        val extra = parseObject(prefs.extraBody)
        extra.keys().forEach { root.put(it, extra.get(it)) }

        return root.toString()
    }

    /** Extra headers/query/body come from config files, so never trust the parse. */
    private fun parseObject(json: String): JSONObject = try {
        JSONObject(json)
    } catch (e: Exception) {
        JSONObject()
    }

    private fun readAll(stream: InputStream?): String {
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }

    private fun extractContent(raw: String): String {
        val choices = JSONObject(raw).optJSONArray("choices")
            ?: return "The server returned an unexpected response."
        if (choices.length() == 0) return "The server returned an empty reply."
        val content = choices.getJSONObject(0)
            .optJSONObject("message")
            ?.optString("content")
            .orEmpty()
        return content.ifBlank { "(the model returned an empty message)" }
    }

    private fun summariseModels(raw: String): String {
        val data = JSONObject(raw).optJSONArray("data") ?: return "Connected, but no model list was returned."
        val names = (0 until data.length())
            .mapNotNull { data.getJSONObject(it).optString("id").takeIf { s -> s.isNotBlank() } }
        if (names.isEmpty()) return "Connected, but the model list is empty."
        return "Connected. ${names.size} models available:\n" + names.joinToString(", ")
    }

    private fun describeHttpError(code: Int, raw: String): String {
        val detail = try {
            JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
        } catch (e: Exception) {
            ""
        }

        val hint = when (code) {
            401 -> "Check your API key."
            402 -> "This account has insufficient balance."
            403 -> "This key is not allowed to do that."
            404 -> "Endpoint not found - check the Base URL and paths."
            429 -> "Rate limited or out of quota. Try again shortly."
            in 500..599 -> "The server had a problem. Try again."
            else -> ""
        }

        return buildString {
            append("HTTP ").append(code)
            if (detail.isNotBlank()) append(": ").append(detail)
            if (hint.isNotBlank()) append('\n').append(hint)
        }
    }

    private fun describeThrowable(e: Exception): String = when (e) {
        is UnknownHostException ->
            "Can't resolve that server address. Check the Base URL and your connection."
        is SocketTimeoutException ->
            "The request timed out. Raise timeoutSeconds if the model is slow to start."
        is ConnectException ->
            "Couldn't connect. If a permission prompt appeared, allow network access and retry."
        is SSLException ->
            "Secure connection failed: ${e.message}"
        else ->
            "${e.javaClass.simpleName}: ${e.message}"
    }
}
