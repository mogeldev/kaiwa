package com.kaiwa.chat

import android.content.Context
import android.graphics.Typeface
import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView

/**
 * Renders the chat list. Same plain BaseAdapter approach as the transcript: no
 * RecyclerView dependency on a 1 GB device.
 *
 * Rows deliberately have **no background colour**. A ListView draws its selector before
 * its children, so an opaque row background paints over the highlight and keypad
 * navigation becomes invisible. The open chat is marked with bold text instead, which
 * does not fight the selector.
 */
class ChatListAdapter(private val context: Context) : BaseAdapter() {

    private val items = mutableListOf<ChatMeta>()

    /** Which chat is currently open, so it can be marked in the list. */
    var activeId: String = ""

    fun submit(chats: List<ChatMeta>) {
        items.clear()
        items.addAll(chats)
        notifyDataSetChanged()
    }

    override fun getCount(): Int = items.size
    override fun getItem(position: Int): ChatMeta = items[position]
    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView
            ?: LayoutInflater.from(context).inflate(R.layout.item_chat, parent, false)

        val chat = items[position]
        val title = view.findViewById<TextView>(R.id.textChatTitle)
        val whenText = view.findViewById<TextView>(R.id.textChatWhen)

        title.text = chat.title
        title.setTypeface(null, if (chat.id == activeId) Typeface.BOLD else Typeface.NORMAL)
        whenText.text = DateUtils.getRelativeTimeSpanString(
            chat.updated,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS
        )

        return view
    }
}
