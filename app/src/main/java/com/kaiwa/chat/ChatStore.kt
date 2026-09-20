package com.kaiwa.chat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One conversation's identity, as shown in the chat list. */
data class ChatMeta(val id: String, val title: String, val updated: Long)

/**
 * Conversations on disk: an index plus one file per chat.
 *
 * One file per chat rather than a single document, so sending a message rewrites only
 * the conversation it belongs to. On a Snapdragon 210 that keeps every save small and
 * bounded, and a chat that gets corrupted cannot take the others down with it.
 */
object ChatStore {

    /**
     * Upper bound on how much history we keep. This bounds both the files and the size
     * of every request, which matters on a 1 GB device.
     */
    const val MAX_MESSAGES = 40

    /** Placeholder title until the first message gives the chat a better name. */
    const val UNTITLED = "New chat"

    private const val DIR = "chats"
    private const val INDEX_FILE = "index.json"
    private const val LEGACY_FILE = "conversation.json"
    private const val TITLE_MAX = 38

    private fun dir(context: Context): File {
        val d = File(context.filesDir, DIR)
        if (!d.exists()) d.mkdirs()
        return d
    }

    private fun chatFile(context: Context, id: String) = File(dir(context), "$id.json")

    private fun indexFile(context: Context) = File(dir(context), INDEX_FILE)

    // ---- the index ----

    /** Newest activity first. */
    fun listChats(context: Context): List<ChatMeta> {
        val f = indexFile(context)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id")
                if (id.isBlank()) null
                else ChatMeta(id, o.optString("title", UNTITLED), o.optLong("updated", 0L))
            }.sortedByDescending { it.updated }
        } catch (e: Exception) {
            // A corrupt index should not stop the app from starting.
            emptyList()
        }
    }

    private fun writeIndex(context: Context, chats: List<ChatMeta>) {
        try {
            val arr = JSONArray()
            chats.sortedByDescending { it.updated }.forEach { c ->
                arr.put(JSONObject().put("id", c.id).put("title", c.title).put("updated", c.updated))
            }
            indexFile(context).writeText(arr.toString())
        } catch (e: Exception) {
            // Losing the index is not worth crashing over.
        }
    }

    // ---- lifecycle ----

    fun createChat(context: Context): ChatMeta {
        val id = uniqueId(context)
        val chat = ChatMeta(id, UNTITLED, System.currentTimeMillis())
        writeIndex(context, listChats(context) + chat)
        saveMessages(context, id, emptyList())
        return chat
    }

    fun deleteChat(context: Context, id: String) {
        chatFile(context, id).delete()
        writeIndex(context, listChats(context).filterNot { it.id == id })
    }

    /** Guarantees there is always somewhere to type, and upgrades the old single chat. */
    fun ensureChatExists(context: Context): List<ChatMeta> {
        migrateLegacy(context)
        val chats = listChats(context)
        return if (chats.isEmpty()) listOf(createChat(context)) else chats
    }

    /** Names an untitled chat after its first user message. No-op once it has a name. */
    fun nameFromFirstMessage(context: Context, id: String, text: String) {
        val chats = listChats(context)
        val chat = chats.firstOrNull { it.id == id } ?: return
        if (chat.title != UNTITLED) return

        val title = titleFrom(text)
        if (title == UNTITLED) return

        writeIndex(context, chats.map { if (it.id == id) it.copy(title = title) else it })
    }

    /** A chat's list label: the first line of a message, trimmed to fit. */
    fun titleFrom(text: String): String {
        val line = text.trim().lineSequence().firstOrNull().orEmpty().trim()
        return when {
            line.isEmpty() -> UNTITLED
            line.length <= TITLE_MAX -> line
            else -> line.take(TITLE_MAX - 1).trimEnd() + "\u2026"
        }
    }

    // ---- messages ----

    fun loadMessages(context: Context, id: String): MutableList<Message> {
        val f = chatFile(context, id)
        if (!f.exists()) return mutableListOf()
        return try {
            parse(f.readText())
        } catch (e: Exception) {
            // A corrupt conversation should not stop the app from starting.
            mutableListOf()
        }
    }

    fun saveMessages(context: Context, id: String, messages: List<Message>) {
        try {
            val arr = JSONArray()
            messages.asSequence()
                .filter { !it.pending && !it.isError && it.content.isNotBlank() }
                .toList()
                .takeLast(MAX_MESSAGES)
                .forEach { m ->
                    val o = JSONObject().put("role", m.role).put("content", m.content)
                    // Written only when there is something to write, so a file saved by a
                    // build that knew nothing of these differs by nothing but the keys.
                    if (m.time > 0) o.put("time", m.time)
                    if (m.tokensIn > 0 || m.tokensOut > 0) {
                        o.put("tokensIn", m.tokensIn).put("tokensOut", m.tokensOut)
                    }
                    arr.put(o)
                }
            chatFile(context, id).writeText(arr.toString())
            touch(context, id)
        } catch (e: Exception) {
            // Losing a save is not worth crashing over.
        }
    }

    /** Marks a chat as just used, which is what orders the list. */
    private fun touch(context: Context, id: String) {
        val chats = listChats(context)
        if (chats.none { it.id == id }) return
        writeIndex(
            context,
            chats.map { if (it.id == id) it.copy(updated = System.currentTimeMillis()) else it }
        )
    }

    private fun parse(json: String): MutableList<Message> {
        val arr = JSONArray(json)
        val out = mutableListOf<Message>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val role = o.optString("role")
            val content = o.optString("content")
            if (role.isNotBlank() && content.isNotBlank()) {
                out.add(
                    Message(
                        role = role,
                        content = content,
                        time = o.optLong("time", 0L),
                        tokensIn = o.optInt("tokensIn", 0),
                        tokensOut = o.optInt("tokensOut", 0)
                    )
                )
            }
        }
        return out
    }

    /**
     * Before this version there was a single conversation.json. Fold it into the first
     * chat so an upgrade does not lose anything, then rename it out of the way rather
     * than deleting it.
     */
    private fun migrateLegacy(context: Context) {
        val legacy = File(context.filesDir, LEGACY_FILE)
        if (!legacy.exists()) return
        try {
            val messages = parse(legacy.readText())
            if (messages.isNotEmpty() && listChats(context).isEmpty()) {
                val chat = createChat(context)
                saveMessages(context, chat.id, messages)
                val firstUser = messages.firstOrNull { it.isUser }?.content
                    ?: messages.first().content
                nameFromFirstMessage(context, chat.id, firstUser)
            }
        } catch (e: Exception) {
            // A broken legacy file must not stop the app from starting.
        } finally {
            legacy.renameTo(File(context.filesDir, "$LEGACY_FILE.migrated"))
        }
    }

    private fun uniqueId(context: Context): String {
        val base = System.currentTimeMillis().toString()
        var id = base
        var n = 1
        while (chatFile(context, id).exists()) {
            id = "$base-$n"
            n++
        }
        return id
    }
}
