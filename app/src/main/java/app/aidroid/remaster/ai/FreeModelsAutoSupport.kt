package app.aidroid.remaster.ai

/**
 * Curated entry points for discovering or configuring model services that currently
 * publish a free access path. Availability, quotas, model IDs and terms can change.
 */
internal object FreeModelsAutoSupport {
    const val OPENROUTER_BASE_URL = "https://openrouter.ai/api/v1"
    const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com"

    fun openRouterFreePreset(id: String): ProviderConfig = ProviderConfig(
        id = id,
        name = "OpenRouter Free Auto",
        type = ProviderType.OPENAI_COMPATIBLE,
        baseUrl = OPENROUTER_BASE_URL,
        model = "openrouter/free"
    )

    fun geminiFreePreset(id: String): ProviderConfig = ProviderConfig(
        id = id,
        name = "Gemini Free",
        type = ProviderType.GEMINI,
        baseUrl = GEMINI_BASE_URL,
        model = "gemini-3.8-flash"
    )
}
