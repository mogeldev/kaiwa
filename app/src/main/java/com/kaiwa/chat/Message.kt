package com.kaiwa.chat

/**
 * One line of the conversation.
 *
 * Only [role] and [content] are ever sent to the API or written to disk; [pending]
 * and [isError] exist purely so the list can render transient rows.
 */
data class Message(
    val role: String,
    val content: String,
    val pending: Boolean = false,
    val isError: Boolean = false
) {
    val isUser: Boolean get() = role == ROLE_USER

    companion object {
        const val ROLE_USER = "user"
        const val ROLE_ASSISTANT = "assistant"
        const val ROLE_SYSTEM = "system"
    }
}
