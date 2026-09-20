package com.kaiwa.chat

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView

/**
 * Renders the transcript as bubbles.
 *
 * A plain BaseAdapter over a ListView rather than RecyclerView: on a 1 GB device the
 * built-in widget is lighter and has zero extra dependencies.
 *
 * Which side a bubble sits on is the only thing that says who is talking, so there is no
 * speaker label. The user's goes right and blue, Kaiwa's left and grey, and a failure goes
 * left in red - it is the reply that failed, not the question.
 */
class ChatAdapter(private val context: Context) : BaseAdapter() {

    private val items = mutableListOf<Message>()

    fun submit(messages: List<Message>) {
        items.clear()
        items.addAll(messages)
        notifyDataSetChanged()
    }

    override fun getCount(): Int = items.size
    override fun getItem(position: Int): Message = items[position]
    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView
            ?: LayoutInflater.from(context).inflate(R.layout.item_message, parent, false)

        val message = items[position]
        val bubble = view.findViewById<TextView>(R.id.textBubble)
        val spacerStart = view.findViewById<View>(R.id.spacerStart)
        val spacerEnd = view.findViewById<View>(R.id.spacerEnd)

        // The spacer before the bubble pushes it right for the user; the one after it
        // pushes it left for Kaiwa. Exactly one is ever visible.
        val mine = message.isUser
        spacerStart.visibility = if (mine) View.VISIBLE else View.GONE
        spacerEnd.visibility = if (mine) View.GONE else View.VISIBLE

        when {
            message.pending -> {
                // Either the assistant thinking or a voice note still being transcribed;
                // the role decides which, and the faded ink says it is not a real reply.
                bubble.text = context.getString(
                    if (mine) R.string.transcribing else R.string.thinking
                )
                bubble.setTextColor(
                    context.getColor(
                        if (mine) R.color.text_on_bubble_muted else R.color.text_secondary
                    )
                )
                bubble.setBackgroundResource(bubbleFor(mine))
            }

            message.isError -> {
                bubble.text = message.content
                bubble.setTextColor(context.getColor(R.color.text_error))
                bubble.setBackgroundResource(R.drawable.bg_bubble_error)
            }

            else -> {
                bubble.text = message.content
                bubble.setTextColor(
                    context.getColor(if (mine) R.color.text_on_bubble else R.color.text_primary)
                )
                bubble.setBackgroundResource(bubbleFor(mine))
            }
        }

        return view
    }

    private fun bubbleFor(mine: Boolean): Int =
        if (mine) R.drawable.bg_bubble_user else R.drawable.bg_bubble_kaiwa
}
