package app.aidroid.remaster.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeLlmApiSupportTest {
    @Test
    fun addsAutomaticRoutingChoicesBeforeAvailableModels() {
        val result = FreeLlmApiSupport.addRouterModels(
            listOf(AvailableModel("provider/model-a"), AvailableModel("provider/model-b"))
        )

        assertEquals("auto", result.first().id)
        assertEquals(
            listOf("auto", "auto:smart", "auto:fast", "auto:reliable", "auto:balanced", "auto:cheap"),
            result.take(6).map { it.id }
        )
        assertTrue(result.any { it.id == "provider/model-a" })
        assertTrue(result.any { it.id == "provider/model-b" })
    }

    @Test
    fun doesNotDuplicateVirtualModelsReturnedByServer() {
        val result = FreeLlmApiSupport.addRouterModels(
            listOf(AvailableModel("auto"), AvailableModel("auto:fast"), AvailableModel("provider/model-a"))
        )

        assertEquals(1, result.count { it.id == "auto" })
        assertEquals(1, result.count { it.id == "auto:fast" })
        assertEquals("auto · автоматический подбор", result.first().displayName)
    }
}
