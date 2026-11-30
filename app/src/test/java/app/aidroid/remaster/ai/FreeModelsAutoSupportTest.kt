package app.aidroid.remaster.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class FreeModelsAutoSupportTest {
    @Test
    fun openRouterPresetUsesOnlyTheFreeAutoRoute() {
        val provider = FreeModelsAutoSupport.openRouterFreePreset("test-id")

        assertEquals(ProviderType.OPENAI_COMPATIBLE, provider.type)
        assertEquals(FreeModelsAutoSupport.OPENROUTER_BASE_URL, provider.baseUrl)
        assertEquals("openrouter/free", provider.model)
    }

    @Test
    fun geminiPresetPointsAtFreeTierModel() {
        val provider = FreeModelsAutoSupport.geminiFreePreset("test-id")

        assertEquals(ProviderType.GEMINI, provider.type)
        assertEquals(FreeModelsAutoSupport.GEMINI_BASE_URL, provider.baseUrl)
        assertEquals("gemini-3.8-flash", provider.model)
    }
}
