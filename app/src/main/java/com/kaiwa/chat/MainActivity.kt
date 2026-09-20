package com.kaiwa.chat

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.kaiwa.chat.databinding.ActivityMainBinding

/**
 * The chat screen: the transcript with the input box beneath it on the left, and the
 * transcript controls down the right-hand edge.
 *
 * The header is the stock action bar. It shows the app name, a "+" for a new chat and a
 * chat-list symbol; the open chat's name lives in the chat list rather than up there.
 *
 * A new install never sees this screen until it is configured - onCreate hands over to
 * [WelcomeActivity] first.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: Prefs
    private lateinit var adapter: ChatAdapter

    private val messages = mutableListOf<Message>()
    private val main = Handler(Looper.getMainLooper())
    private var sending = false
    private var chatId: String = ""

    /**
     * The system file picker. Every MIME type is accepted rather than only
     * "application/json", because a config named .txt - or saved without an extension -
     * would otherwise be greyed out and impossible to choose, which is a dead end on a
     * device with no touchscreen.
     *
     * Must be registered during construction, before the activity starts.
     */
    private val pickConfig =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) {
                Toast.makeText(this, R.string.import_cancelled, Toast.LENGTH_SHORT).show()
            } else {
                ConfigImporter.rememberDocument(this, uri, prefs)
                showReport(ConfigImporter.importFromUri(this, uri, prefs))
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = Prefs(this)
        adapter = ChatAdapter(this)
        binding.listMessages.adapter = adapter

        // First run: hand over to the welcome screen instead of opening Settings on the
        // user. Nothing here is ever drawn, because the activity finishes immediately -
        // but the view is inflated first on purpose: onResume() below can still run before
        // this activity is finally destroyed, and it expects binding and adapter to exist.
        if (!prefs.isConfigured) {
            startActivity(Intent(this, WelcomeActivity::class.java))
            finish()
            return
        }

        // Belt and braces alongside the layout attributes: the transcript must never take
        // focus, so the keypad cannot select or highlight a message.
        binding.listMessages.isFocusable = false
        binding.listMessages.isFocusableInTouchMode = false

        binding.buttonSend.setOnClickListener { send() }
        binding.buttonScrollUp.setOnClickListener { scrollTranscript(-1) }
        binding.buttonScrollDown.setOnClickListener { scrollTranscript(1) }
        binding.buttonMic.setOnClickListener {
            Toast.makeText(this, R.string.mic_unavailable, Toast.LENGTH_SHORT).show()
        }

        // Send straight from the keyboard/IME without reaching for the button.
        binding.editInput.setOnEditorActionListener { _, actionId, event ->
            val fromIme = actionId == EditorInfo.IME_ACTION_SEND
            val fromKey = event != null &&
                event.keyCode == KeyEvent.KEYCODE_ENTER &&
                event.action == KeyEvent.ACTION_DOWN
            if (fromIme || fromKey) {
                send()
                true
            } else {
                false
            }
        }

        openChat(resolveActiveChat())
    }

    override fun onResume() {
        super.onResume()
        // The chat list may have switched chats, or deleted the one on screen, while we
        // were paused. It communicates by writing activeChatId rather than by result.
        val wanted = prefs.activeChatId
        if (wanted.isNotBlank() && wanted != chatId) openChat(wanted) else updateEmptyState()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main, menu)
        return true
    }

    /** "Re-import last file" only makes sense once a file has been chosen. */
    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        menu.findItem(R.id.action_reimport)?.isVisible = prefs.lastConfigUri.isNotBlank()
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_new_chat -> {
            // Straight into a fresh chat, with no detour through the chat list.
            openChat(ChatStore.createChat(this).id)
            true
        }
        R.id.action_chats -> {
            startActivity(Intent(this, ChatListActivity::class.java))
            true
        }
        R.id.action_settings -> {
            startActivity(Intent(this, SettingsActivity::class.java))
            true
        }
        R.id.action_import -> {
            pickConfig.launch(arrayOf("*/*"))
            true
        }
        R.id.action_reimport -> {
            reimportLast()
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    /**
     * The green SEND key is the one key that always reaches the app, so it stays the
     * fastest way to send while typing. ENTER also sends, but only while the input holds
     * focus, so a focused button still handles its own click.
     *
     * Up and down are handled here rather than left to focus search: an EditText consumes
     * the arrow keys for caret movement, so from a focused input the D-pad would never
     * reach the buttons on the right. Left and right are deliberately not intercepted -
     * those still move the caret, which is what you want while editing a message.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.keyCode == KeyEvent.KEYCODE_CALL) {
                send()
                return true
            }

            if (currentFocus === binding.editInput) {
                when (event.keyCode) {
                    // The transcript is deliberately not a focus target - it is read,
                    // not navigated - so up goes straight to the header rather than into
                    // the messages. Focus search would otherwise land on the overflow
                    // button at the far right instead of on Chats.
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        val header = findViewById<View>(R.id.action_chats)
                        (header ?: binding.buttonScrollUp).requestFocus()
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        binding.buttonSend.requestFocus()
                        return true
                    }
                }
            }

            val isEnter = event.keyCode == KeyEvent.KEYCODE_ENTER ||
                event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER
            if (isEnter && currentFocus === binding.editInput) {
                send()
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    // ---- chats ----

    /** Falls back to the newest chat whenever the remembered one has gone away. */
    private fun resolveActiveChat(): String {
        val chats = ChatStore.ensureChatExists(this)
        val stored = prefs.activeChatId
        return if (chats.any { it.id == stored }) stored else chats.first().id
    }

    private fun openChat(id: String) {
        chatId = id
        prefs.activeChatId = id
        messages.clear()
        messages.addAll(ChatStore.loadMessages(this, id))
        // Half-typed text belongs to the chat it was typed in, not to whichever one is
        // opened next. Without this, "+" would carry the draft into the new chat and
        // send it there.
        binding.editInput.setText("")
        refresh()
        scrollToBottom()
    }

    /**
     * Scrolls the transcript without moving focus, which is the point of these buttons:
     * the input keeps focus, so typing can carry straight on afterwards.
     */
    private fun scrollTranscript(direction: Int) {
        if (adapter.count == 0) return
        val step = (binding.listMessages.height * 2 / 3).coerceAtLeast(48)
        binding.listMessages.smoothScrollBy(step * direction, 120)
    }

    // ---- config import ----

    private fun reimportLast() {
        val stored = prefs.lastConfigUri
        if (stored.isBlank()) {
            pickConfig.launch(arrayOf("*/*"))
            return
        }
        showReport(ConfigImporter.importFromUri(this, Uri.parse(stored), prefs))
    }

    private fun showReport(report: ConfigImporter.Report) {
        AlertDialog.Builder(this)
            .setTitle(report.title)
            .setMessage(report.message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    // ---- sending ----

    private fun send() {
        if (sending) return

        val text = binding.editInput.text.toString().trim()
        if (text.isEmpty()) return

        if (!prefs.isConfigured) {
            Toast.makeText(this, R.string.need_api_key, Toast.LENGTH_LONG).show()
            startActivity(Intent(this, SettingsActivity::class.java))
            return
        }

        binding.editInput.setText("")
        messages.add(Message(Message.ROLE_USER, text))

        // The first message names an untitled chat, so no title ever has to be typed.
        // That name shows in the chat list; the header keeps the app name.
        ChatStore.nameFromFirstMessage(this, chatId, text)

        // Show a placeholder while the request is in flight, then replace it.
        val placeholder = Message(Message.ROLE_ASSISTANT, "", pending = true)
        messages.add(placeholder)

        sending = true
        setBusy(true)
        refresh()
        scrollToBottom()

        // File the question now rather than when the reply lands: the user may have moved
        // to another chat by then, and this one would otherwise lose what was asked.
        ChatStore.saveMessages(this, chatId, messages)

        // Snapshot the history and prefs: the worker thread must not read the live list.
        val history = messages.filter { !it.pending && !it.isError }
        val currentPrefs = prefs
        val askedIn = chatId

        Thread {
            val result = ApiClient.send(currentPrefs, history)
            main.post {
                val reply = when (result) {
                    is ApiClient.Result.Success ->
                        Message(Message.ROLE_ASSISTANT, result.content)
                    is ApiClient.Result.Failure ->
                        Message(Message.ROLE_ASSISTANT, result.message, isError = true)
                }
                sending = false
                setBusy(false)

                if (chatId == askedIn) {
                    messages.remove(placeholder)
                    messages.add(reply)
                    ChatStore.saveMessages(this, askedIn, messages)
                    refresh()
                    scrollToBottom()
                } else {
                    // The user switched chats mid-request. File the reply under the chat
                    // that asked, instead of showing it in the wrong transcript.
                    val waiting = ChatStore.loadMessages(this, askedIn)
                    waiting.add(reply)
                    ChatStore.saveMessages(this, askedIn, waiting)
                }
            }
        }.start()
    }

    private fun setBusy(busy: Boolean) {
        binding.buttonSend.isEnabled = !busy
        binding.buttonSend.text =
            getString(if (busy) R.string.sending else R.string.action_send)
    }

    private fun refresh() {
        adapter.submit(messages.toList())
        updateEmptyState()
    }

    private fun updateEmptyState() {
        binding.textEmpty.visibility =
            if (adapter.count == 0) View.VISIBLE else View.GONE
    }

    /**
     * Jumps to the newest message.
     *
     * The second attempt after layout is deliberate: setSelection() can resolve to nothing
     * when the selection already points at the last row, which is exactly the situation
     * after the user has scrolled away with the buttons.
     */
    private fun scrollToBottom() {
        if (adapter.count == 0) return
        val list = binding.listMessages
        list.setSelection(adapter.count - 1)
        list.post {
            if (adapter.count > 0) list.setSelection(adapter.count - 1)
        }
    }
}
