package app.aidroid.remaster.ai

import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentContextWindowTest {
    @Test
    fun keepsSystemMessageAndCompleteRecentTurns() {
        val messages = listOf(
            LlmMessage("system", "rules"),
            LlmMessage("user", "old request"),
            LlmMessage("assistant", "old answer"),
            LlmMessage("user", "latest request"),
            LlmMessage(
                role = "assistant",
                content = "calling tool",
                toolCalls = listOf(LlmToolCall("call-1", "calculator", buildJsonObject { }))
            ),
            LlmMessage("tool", "2", toolCallId = "call-1", name = "calculator"),
            LlmMessage("assistant", "latest answer")
        )

        val result = AgentContextWindow.select(messages, maxMessages = 5, maxCharacters = 1_000)

        assertEquals("system", result.messages.first().role)
        assertEquals("latest request", result.messages[1].content)
        assertEquals("latest answer", result.messages.last().content)
        assertTrue(result.messages.none { it.content == "old request" })
        assertEquals(2, result.omittedMessages)
    }

    @Test
    fun truncatesOversizedSingleTurnInsteadOfDroppingIt() {
        val result = AgentContextWindow.select(
            messages = listOf(
                LlmMessage("system", "rules"),
                LlmMessage("user", "x".repeat(2_000)),
                LlmMessage("assistant", "answer")
            ),
            maxMessages = 8,
            maxCharacters = 500
        )

        assertEquals(3, result.messages.size)
        assertTrue(result.messages[1].content.contains("Контекст сообщения сокращён"))
        assertTrue(result.estimatedTokens > 0)
    }
}
