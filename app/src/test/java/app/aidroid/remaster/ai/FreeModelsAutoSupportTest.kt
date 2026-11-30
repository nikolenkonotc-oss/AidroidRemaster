package app.aidroid.remaster.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeModelsAutoSupportTest {
    @Test
    fun anonymousOvhPresetUsesOpenAiCompatibleEndpointWithoutCredentials() {
        val provider = FreeModelsAutoSupport.ovhAnonymousProvider("test-id", "Meta-Llama-3_3-70B-Instruct")

        assertEquals(ProviderType.OPENAI_COMPATIBLE, provider.type)
        assertEquals(FreeModelsAutoSupport.OVH_ANONYMOUS_BASE_URL, provider.baseUrl)
        assertEquals("Meta-Llama-3_3-70B-Instruct", provider.model)
        assertTrue(provider.name.startsWith("OVHcloud Free"))
    }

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

    @Test
    fun rejectsInvalidAnonymousModelIdentifiers() {
        assertThrows(IllegalArgumentException::class.java) {
            FreeModelsAutoSupport.ovhAnonymousProvider("test-id", " ")
        }
        assertThrows(IllegalArgumentException::class.java) {
            FreeModelsAutoSupport.ovhAnonymousProvider("test-id", "bad\nmodel")
        }
    }
}
