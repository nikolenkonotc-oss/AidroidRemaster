package app.aidroid.remaster.ai

/**
 * Selects a bounded, provider-safe conversation window.
 *
 * A window is built from complete user turns so an assistant tool call is never
 * sent without the user message that caused it. The selector keeps the newest
 * turns, preserves the first message when it is a system message, and applies a
 * character budget before a provider request is built.
 */
data class ContextWindow(
    val messages: List<LlmMessage>,
    val omittedMessages: Int,
    val estimatedTokens: Int
)

object AgentContextWindow {
    private const val CHARS_PER_TOKEN = 4

    fun select(
        messages: List<LlmMessage>,
        maxMessages: Int,
        maxCharacters: Int
    ): ContextWindow {
        require(maxMessages > 0) { "maxMessages must be positive" }
        require(maxCharacters > 0) { "maxCharacters must be positive" }
        if (messages.isEmpty()) return ContextWindow(emptyList(), 0, 0)

        val system = messages.firstOrNull()?.takeIf { it.role == "system" }
        val conversation = if (system == null) messages else messages.drop(1)
        val turns = splitTurns(conversation)
        val selectedTurns = ArrayDeque<List<LlmMessage>>()
        var selectedMessages = 0
        var selectedCharacters = system?.content?.length ?: 0

        turns.asReversed().forEach { turn ->
            val turnCharacters = turn.sumOf { it.content.length }
            val countFits = selectedMessages + turn.size <= maxMessages - (if (system != null) 1 else 0)
            val charsFit = selectedCharacters + turnCharacters <= maxCharacters || selectedTurns.isEmpty()
            if (countFits && charsFit) {
                selectedTurns.addFirst(turn)
                selectedMessages += turn.size
                selectedCharacters += turnCharacters
            }
        }

        val selected = buildList {
            system?.let(::add)
            selectedTurns.forEach { turn ->
                turn.forEach { message -> add(message.limitContent(maxCharacters)) }
            }
        }
        val omitted = (messages.size - selected.size).coerceAtLeast(0)
        return ContextWindow(
            messages = selected,
            omittedMessages = omitted,
            estimatedTokens = selected.sumOf { message ->
                (message.content.length + CHARS_PER_TOKEN - 1) / CHARS_PER_TOKEN
            }
        )
    }

    private fun splitTurns(messages: List<LlmMessage>): List<List<LlmMessage>> {
        if (messages.isEmpty()) return emptyList()
        val turns = mutableListOf<MutableList<LlmMessage>>()
        messages.forEach { message ->
            if (message.role == "user" || turns.isEmpty()) turns.add(mutableListOf())
            turns.last() += message
        }
        return turns
    }

    private fun LlmMessage.limitContent(maxCharacters: Int): LlmMessage {
        val contentLimit = maxCharacters.coerceAtLeast(1)
        if (content.length <= contentLimit) return this
        return copy(content = content.take(contentLimit) + "\n[Контекст сообщения сокращён]")
    }
}
