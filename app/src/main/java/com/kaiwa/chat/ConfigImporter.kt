package com.kaiwa.chat

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Imports settings from a JSON file chosen in the system file picker.
 *
 * Going through the Storage Access Framework means the file can live anywhere the user
 * can reach - Download, Documents, an SD card - and no storage permission is needed,
 * because the picker hands back a read grant for the one document that was chosen.
 *
 * Three properties are deliberate:
 *
 *  - **Partial files are fine.** Only the fields present are applied; everything else
 *    keeps its current value. A config containing just `{"model": "..."}` is valid.
 *  - **An explicit null unsets a field**, so `"temperature": null` clears a value set
 *    by an earlier import.
 *  - **Validation happens before the first write.** A file that is malformed or has an
 *    out-of-range value changes nothing at all, rather than leaving a half-applied
 *    configuration behind.
 *
 * Voice input hangs off nested objects, because it is a different service from the chat
 * provider and needs its own URL, key and auth header: `transcribe` for the self-hosted
 * box, `transcribeCloud` for a hosted alternative, and `transcribeUse` naming the one the
 * mic sends to.
 */
object ConfigImporter {

    private const val SUPPORTED_VERSION = 1

    /** A config is a few hundred bytes; anything this size is the wrong file. */
    private const val MAX_BYTES = 256 * 1024

    data class Report(val ok: Boolean, val title: String, val message: String)

    /** A config problem worth showing the user verbatim. */
    private class Invalid(message: String) : Exception(message)

    fun importFromUri(context: Context, uri: Uri, prefs: Prefs): Report {
        val name = displayName(context, uri)

        // A missing stream and an oversized file are different failures, and the elvis
        // below used to swallow the second one: readBounded() returns null for a file over
        // the limit, which the compiler then knew could never reach the check underneath.
        val raw = try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return Report(false, "Config unreadable", "No data came back for $name.")
            stream.use { readBounded(it) }
        } catch (e: Exception) {
            return Report(false, "Config unreadable", "Could not read $name:\n${e.message}")
        }

        if (raw == null) {
            return Report(
                ok = false,
                title = "Config unreadable",
                message = "$name is larger than ${MAX_BYTES / 1024} KB, which is far too big " +
                    "for a config file."
            )
        }

        return apply(raw, name, prefs)
    }

    /** The name shown in the picker, so the report can name the file that was read. */
    fun displayName(context: Context, uri: Uri): String {
        try {
            context.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0)
                        if (!name.isNullOrBlank()) return name
                    }
                }
        } catch (e: Exception) {
            // Fall through to the URI itself.
        }
        return uri.lastPathSegment ?: "the selected file"
    }

    /** Reads at most [MAX_BYTES], returning null when the file is bigger than that. */
    private fun readBounded(stream: InputStream): String? {
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(8 * 1024)
        while (true) {
            val read = stream.read(chunk)
            if (read < 0) break
            if (out.size() + read > MAX_BYTES) return null
            out.write(chunk, 0, read)
        }
        return out.toByteArray().toString(Charsets.UTF_8)
    }

    private fun apply(raw: String, source: String, prefs: Prefs): Report {
        val root = try {
            JSONObject(raw)
        } catch (e: Exception) {
            return Report(
                ok = false,
                title = "Config rejected",
                message = "$source is not valid JSON:\n${e.message}\n\nNothing was changed."
            )
        }

        return try {
            val plan = buildPlan(root, prefs)
            if (plan.applied.isEmpty()) {
                Report(
                    ok = false,
                    title = "Nothing to import",
                    message = "No recognised settings in $source.\n\nNothing was changed."
                )
            } else {
                plan.applyTo(prefs)
                Report(ok = true, title = "Config imported", message = plan.summary(source))
            }
        } catch (e: Invalid) {
            Report(
                ok = false,
                title = "Config rejected",
                message = "$source:\n${e.message}\n\nNothing was changed."
            )
        }
    }

    /**
     * A field that is present but explicitly null means "unset this".
     *
     * Without the check, org.json's optString() would turn `"apiKey": null` into the
     * literal string "null" rather than clearing it.
     */
    private fun isUnset(root: JSONObject, name: String): Boolean =
        root.has(name) && root.opt(name) === JSONObject.NULL

    /** The stored tools array as a line a person can read back in the import report. */
    private fun readableTools(stored: String): String {
        val array = try {
            JSONArray(stored)
        } catch (e: Exception) {
            return ""
        }
        return (0 until array.length()).joinToString(", ") { array.optString(it) }
    }

    /**
     * The merged result of overlaying the file onto the current settings. Building this
     * first is what allows everything to be checked before any of it is written.
     */
    private class Plan(
        val baseUrl: String,
        val model: String,
        val apiKey: String,
        val systemPrompt: String,
        val authHeader: String,
        val authScheme: String,
        val extraHeaders: String,
        val extraQuery: String,
        val extraBody: String,
        val chatPath: String,
        val modelsPath: String,
        val temperature: String,
        val maxTokens: String,
        val timeoutSeconds: Int,
        val allowCleartext: Boolean,
        val tools: String,
        val selfHostedVoice: Prefs.Voice,
        val cloudVoice: Prefs.Voice,
        val transcribeUse: String,
        val applied: List<String>
    ) {
        fun applyTo(prefs: Prefs) {
            prefs.baseUrl = baseUrl
            prefs.model = model
            prefs.apiKey = apiKey
            prefs.systemPrompt = systemPrompt
            prefs.authHeader = authHeader
            prefs.authScheme = authScheme
            prefs.extraHeaders = extraHeaders
            prefs.extraQuery = extraQuery
            prefs.extraBody = extraBody
            prefs.chatPath = chatPath
            prefs.modelsPath = modelsPath
            prefs.temperature = temperature
            prefs.maxTokens = maxTokens
            prefs.timeoutSeconds = timeoutSeconds
            prefs.allowCleartext = allowCleartext
            prefs.tools = tools
            prefs.selfHostedVoice = selfHostedVoice
            prefs.cloudVoice = cloudVoice
            prefs.transcribeUse = transcribeUse
        }

        fun summary(source: String): String {
            fun host(url: String) = url.substringAfter("://").substringBefore('/')
            // The endpoint the mic will use, named after its block, so a switch to one that
            // was never set up shows as such before anyone tries to record.
            val voice = if (transcribeUse == Prefs.USE_CLOUD) cloudVoice else selfHostedVoice
            return buildString {
                append("File: ").append(source).append('\n')
                append("Model: ").append(model).append('\n')
                append("Server: ").append(host(baseUrl)).append('\n')
                append("API key: ").append(if (apiKey.isBlank()) "not set" else "set").append('\n')
                append("Voice: ").append(
                    if (voice.isConfigured) host(voice.baseUrl.ifBlank { voice.path })
                    else "not configured"
                ).append(" (").append(transcribeUse).append(')').append('\n')
                if (allowCleartext) append("Plain http:// allowed").append('\n')
                append("Tools: ").append(readableTools(tools).ifEmpty { "none" }).append('\n')
                append("Applied: ").append(applied.joinToString(", "))
            }
        }
    }

    private fun buildPlan(root: JSONObject, prefs: Prefs): Plan {
        val applied = mutableListOf<String>()

        val version = root.optInt("version", SUPPORTED_VERSION)
        if (version != SUPPORTED_VERSION) {
            throw Invalid(
                "Unsupported version $version.\nThis build understands version $SUPPORTED_VERSION."
            )
        }

        // A present field wins; an absent one keeps whatever is already configured.
        fun text(name: String, current: String): String =
            if (root.has(name)) {
                applied += name
                if (isUnset(root, name)) "" else root.optString(name).trim()
            } else {
                current
            }

        // Same, but the value has to be a JSON object.
        fun objectField(name: String, current: String): String {
            if (!root.has(name)) return current
            val value = root.optJSONObject(name)
                ?: throw Invalid("\"$name\" must be a JSON object, e.g. {\"key\": \"value\"}.")
            applied += name
            return value.toString()
        }

        // Numbers or numeric strings, so `0.7` and `"0.7"` both work.
        fun raw(name: String, current: String): String =
            if (root.has(name)) {
                applied += name
                if (isUnset(root, name)) "" else root.get(name).toString().trim()
            } else {
                current
            }

        val baseUrl = text("baseUrl", prefs.baseUrl).trimEnd('/')
        if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
            throw Invalid("\"baseUrl\" must start with http:// or https://.")
        }

        val allowCleartext = when {
            !root.has("allowCleartext") -> prefs.allowCleartext
            root.get("allowCleartext") is Boolean -> {
                applied += "allowCleartext"
                root.getBoolean("allowCleartext")
            }
            else -> throw Invalid("\"allowCleartext\" must be true or false.")
        }

        if (baseUrl.startsWith("http://") && !allowCleartext) {
            throw Invalid(
                "baseUrl is plain http://, but \"allowCleartext\" is not true.\n\n" +
                    "Add \"allowCleartext\": true to confirm the endpoint is yours " +
                    "(a local Ollama or LM Studio, for example)."
            )
        }

        // A list of names rather than a flag per tool: adding a tool then costs a line in
        // the registry, not another boolean in every config file. Names are checked here,
        // so a typo is reported at import time instead of surfacing later as a model that
        // mysteriously cannot do the thing.
        val tools = if (!root.has("tools")) {
            prefs.tools
        } else if (isUnset(root, "tools")) {
            applied += "tools"
            "[]"
        } else {
            val array = root.optJSONArray("tools")
                ?: throw Invalid("\"tools\" must be an array of names, e.g. [\"weather\"].")
            val names = (0 until array.length())
                .map { array.optString(it).trim() }
                .filter { it.isNotEmpty() }
            for (name in names) {
                if (name !in Tools.names) {
                    throw Invalid(
                        "\"$name\" is not a tool this build has.\n" +
                            "Known tools: ${Tools.names.joinToString(", ")}."
                    )
                }
            }
            applied += "tools"
            JSONArray(names).toString()
        }

        val model = text("model", prefs.model)
        if (model.isBlank()) throw Invalid("\"model\" cannot be blank.")

        val chatPath = text("chatPath", prefs.chatPath)
        if (chatPath.isBlank()) throw Invalid("\"chatPath\" cannot be blank.")

        val modelsPath = text("modelsPath", prefs.modelsPath)
        if (modelsPath.isBlank()) throw Invalid("\"modelsPath\" cannot be blank.")

        val auth = root.optJSONObject("auth")
        if (root.has("auth") && auth == null) {
            throw Invalid("\"auth\" must be a JSON object with optional \"header\" and \"scheme\".")
        }
        // A null here never becomes the text "null", which is what optString() makes of it. A
        // null header goes back to the default, since a key needs some header to travel in;
        // a null scheme is no scheme - a bare key, the same as "" and as transcribe.scheme.
        val authHeader = when {
            auth == null || !auth.has("header") -> prefs.authHeader
            auth.isNull("header") -> Prefs.DEFAULT_AUTH_HEADER
            else -> auth.optString("header").trim().ifEmpty { prefs.authHeader }
        }
        val authScheme = when {
            auth == null || !auth.has("scheme") -> prefs.authScheme
            auth.isNull("scheme") -> ""
            else -> auth.optString("scheme").trim()
        }
        if (auth != null) applied += "auth"

        val extraHeaders = objectField("headers", prefs.extraHeaders)
        val extraQuery = objectField("query", prefs.extraQuery)
        val extraBody = objectField("body", prefs.extraBody)

        val temperature = raw("temperature", prefs.temperature)
        if (temperature.isNotBlank()) {
            val value = temperature.toDoubleOrNull()
                ?: throw Invalid("\"temperature\" must be a number.")
            // "NaN" parses, and passes both comparisons below - then org.json refuses to put
            // it into a request, so it has to be turned away here.
            if (value.isNaN() || value < 0.0 || value > 2.0) {
                throw Invalid("\"temperature\" must be between 0 and 2.")
            }
        }

        val maxTokens = raw("maxTokens", prefs.maxTokens)
        if (maxTokens.isNotBlank()) {
            val value = maxTokens.toIntOrNull()
                ?: throw Invalid("\"maxTokens\" must be a whole number.")
            if (value < 1 || value > 200_000) {
                throw Invalid("\"maxTokens\" must be between 1 and 200000.")
            }
        }

        val timeoutSeconds = if (root.has("timeoutSeconds")) {
            applied += "timeoutSeconds"
            val value = root.optInt("timeoutSeconds", -1)
            if (value < 5 || value > 600) {
                throw Invalid("\"timeoutSeconds\" must be a whole number between 5 and 600.")
            }
            value
        } else {
            prefs.timeoutSeconds
        }

        // ---- voice input ----
        // Two blocks kept side by side - the self-hosted box and the hosted alternative -
        // and a switch between them, so trying the other one is a single line and never
        // costs the settings of the first.
        val selfHostedVoice = voiceBlock(
            root, "transcribe", prefs.selfHostedVoice, allowCleartext, applied
        )
        val cloudVoice = voiceBlock(
            root, "transcribeCloud", prefs.cloudVoice, allowCleartext, applied
        )

        val transcribeUse = when {
            !root.has("transcribeUse") -> prefs.transcribeUse
            isUnset(root, "transcribeUse") -> Prefs.USE_SELF_HOSTED
            else -> root.optString("transcribeUse").trim().also {
                if (it != Prefs.USE_SELF_HOSTED && it != Prefs.USE_CLOUD) {
                    throw Invalid(
                        "\"transcribeUse\" must be \"${Prefs.USE_SELF_HOSTED}\" or " +
                            "\"${Prefs.USE_CLOUD}\"."
                    )
                }
            }
        }
        if (root.has("transcribeUse")) applied += "transcribeUse"

        return Plan(
            baseUrl = baseUrl,
            model = model,
            apiKey = text("apiKey", prefs.apiKey),
            systemPrompt = text("systemPrompt", prefs.systemPrompt),
            authHeader = authHeader,
            authScheme = authScheme,
            extraHeaders = extraHeaders,
            extraQuery = extraQuery,
            extraBody = extraBody,
            chatPath = chatPath,
            modelsPath = modelsPath,
            temperature = temperature,
            maxTokens = maxTokens,
            timeoutSeconds = timeoutSeconds,
            allowCleartext = allowCleartext,
            tools = tools,
            selfHostedVoice = selfHostedVoice,
            cloudVoice = cloudVoice,
            transcribeUse = transcribeUse,
            applied = applied
        )
    }

    /**
     * One transcription block, `transcribe` or `transcribeCloud`, laid over what is
     * stored for it. Both take the same fields and the same rules as the rest of the
     * config: a partial block is fine, an explicit null clears a single field, and a null
     * block switches that endpoint off.
     */
    private fun voiceBlock(
        root: JSONObject,
        name: String,
        current: Prefs.Voice,
        allowCleartext: Boolean,
        applied: MutableList<String>
    ): Prefs.Voice {
        if (!root.has(name)) return current

        val block = root.optJSONObject(name)
        val voice = when {
            // Off: no endpoint and no key left behind.
            isUnset(root, name) -> current.copy(baseUrl = "", apiKey = "")
            block == null -> throw Invalid(
                "\"$name\" must be a JSON object holding the transcription endpoint's settings."
            )
            else -> {
                // Absent keeps the current value; null or "" clears the field, and for
                // "scheme" and "header" an empty string is meaningful.
                fun sub(field: String, value: String): String = when {
                    !block.has(field) -> value
                    block.opt(field) === JSONObject.NULL -> ""
                    else -> block.optString(field).trim()
                }

                val timeoutSeconds = if (block.has("timeoutSeconds")) {
                    val value = block.optInt("timeoutSeconds", -1)
                    if (value < 5 || value > 1800) {
                        throw Invalid(
                            "\"$name.timeoutSeconds\" must be a whole number between 5 and 1800."
                        )
                    }
                    value
                } else {
                    current.timeoutSeconds
                }

                Prefs.Voice(
                    baseUrl = sub("baseUrl", current.baseUrl).trimEnd('/'),
                    apiKey = sub("apiKey", current.apiKey),
                    path = sub("path", current.path),
                    header = sub("header", current.header),
                    scheme = sub("scheme", current.scheme),
                    field = sub("field", current.field),
                    form = formFields(block, name, current.form),
                    timeoutSeconds = timeoutSeconds
                )
            }
        }
        applied += name

        if (voice.baseUrl.isNotBlank() &&
            !voice.baseUrl.startsWith("http://") &&
            !voice.baseUrl.startsWith("https://")
        ) {
            throw Invalid("\"$name.baseUrl\" must start with http:// or https://.")
        }
        if (voice.baseUrl.startsWith("http://") && !allowCleartext) {
            throw Invalid(
                "$name.baseUrl is plain http://, but \"allowCleartext\" is not true.\n\n" +
                    "Add \"allowCleartext\": true to confirm the endpoint is yours."
            )
        }
        if (voice.path.isBlank()) {
            throw Invalid("\"$name.path\" cannot be blank.")
        }
        if (voice.field.isBlank()) {
            throw Invalid("\"$name.field\" cannot be blank.")
        }
        return voice
    }

    /**
     * A block's `form`: the plain fields sent up beside the audio, such as the `model`
     * that OpenAI, Groq and Mistral all require. Each value goes up as one form field, so
     * only text, numbers and true/false make sense; null leaves a field out.
     */
    private fun formFields(block: JSONObject, name: String, current: String): String {
        if (!block.has("form")) return current
        if (block.isNull("form")) return "{}"
        val form = block.optJSONObject("form") ?: throw Invalid(
            "\"$name.form\" must be a JSON object, e.g. {\"model\": \"whisper-1\"}."
        )
        for (field in form.keys()) {
            val value = form.opt(field)
            if (value is JSONObject || value is JSONArray) {
                throw Invalid("\"$name.form.$field\" must be text, a number or true/false.")
            }
        }
        return form.toString()
    }
}
