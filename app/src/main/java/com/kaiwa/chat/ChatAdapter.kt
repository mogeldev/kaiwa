package com.kaiwa.chat

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView

/**
 * Renders the transcript.
 *
 * A plain BaseAdapter over a ListView rather than RecyclerView: on a 1 GB device the
 * built-in widget is lighter and has zero extra dependencies.
 *
 * The row tint says who is speaking - green for the user, plain white for Kaiwa, which
 * is why the assistant's replies read as text on the page rather than as blocks. The
 * speaker label is small and quiet in the layout; this class only picks the tint and
 * the text colour.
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
        val who = view.findViewById<TextView>(R.id.textWho)
        val body = view.findViewById<TextView>(R.id.textBody)

        when {
            message.pending -> {
                // A pending row is either the assistant thinking or a voice note still
                // being transcribed, so the role decides which it is.
                who.text = context.getString(
                    if (message.isUser) R.string.speaker_you else R.string.speaker_kaiwa
                )
                body.text = context.getString(
                    if (message.isUser) R.string.transcribing else R.string.thinking
                )
                body.setTextColor(context.getColor(R.color.text_muted))
            }
            message.isError -> {
                who.text = context.getString(R.string.speaker_error)
                body.text = message.content
                body.setTextColor(context.getColor(R.color.text_error))
            }
            message.isUser -> {
                who.text = context.getString(R.string.speaker_you)
                body.text = message.content
                body.setTextColor(context.getColor(R.color.text_primary))
            }
            else -> {
                who.text = context.getString(R.string.speaker_kaiwa)
                body.text = message.content
                body.setTextColor(context.getColor(R.color.text_primary))
            }
        }

        view.setBackgroundColor(context.getColor(when {
            message.isError -> R.color.error_bg
            message.isUser -> R.color.user_bg
            else -> R.color.kaiwa_bg
        }))

        return view
    }
}
