package com.kaiwa.chat

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.kaiwa.chat.databinding.ActivityChatListBinding

/**
 * The chat list: pick one, start a new one, or delete one.
 *
 * Choosing a chat writes it to [Prefs.activeChatId] and finishes; MainActivity notices
 * the change in onResume and loads it. That keeps the two screens from having to hand
 * results back and forth through an Intent.
 */
class ChatListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatListBinding
    private lateinit var prefs: Prefs
    private lateinit var adapter: ChatListAdapter

    private var chats: List<ChatMeta> = emptyList()
    private var selected = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = Prefs(this)
        chats = ChatStore.ensureChatExists(this)

        adapter = ChatListAdapter(this)
        adapter.activeId = prefs.activeChatId
        adapter.submit(chats)
        binding.listChats.adapter = adapter

        binding.listChats.setOnItemClickListener { _, _, position, _ ->
            if (position in chats.indices) open(chats[position].id)
        }

        // D-pad focus is what moves the selection here, so track it for Delete.
        binding.listChats.setOnItemSelectedListener(object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selected = position
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        })

        val activeIndex = chats.indexOfFirst { it.id == prefs.activeChatId }
        if (activeIndex >= 0) {
            selected = activeIndex
            binding.listChats.setSelection(activeIndex)
        }

        binding.buttonNewChat.setOnClickListener { open(ChatStore.createChat(this).id) }
        binding.buttonDelete.setOnClickListener { confirmDelete() }
    }

    private fun open(id: String) {
        prefs.activeChatId = id
        finish()
    }

    private fun confirmDelete() {
        // Read the position when Delete is pressed rather than trusting the cached
        // value: on this device the list's onItemSelected callback does not fire for
        // every D-pad move, so the cache can name the wrong chat.
        val position = binding.listChats.selectedItemPosition
            .takeIf { it in chats.indices } ?: selected
        val chat = chats.getOrNull(position) ?: return
        AlertDialog.Builder(this)
            .setTitle(R.string.delete_chat_title)
            .setMessage(getString(R.string.delete_chat_message, chat.title))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ -> delete(chat) }
            .show()
    }

    private fun delete(chat: ChatMeta) {
        ChatStore.deleteChat(this, chat.id)

        // ensureChatExists gives us a fresh empty chat when the last one is removed.
        chats = ChatStore.ensureChatExists(this)
        if (chats.none { it.id == prefs.activeChatId }) {
            prefs.activeChatId = chats.first().id
        }

        selected = 0
        adapter.activeId = prefs.activeChatId
        adapter.submit(chats)
        Toast.makeText(this, R.string.chat_deleted, Toast.LENGTH_SHORT).show()
    }
}
