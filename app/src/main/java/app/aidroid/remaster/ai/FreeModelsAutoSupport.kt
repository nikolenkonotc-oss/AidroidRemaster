package app.aidroid.remaster.ai

/**
 * Curated entry points for discovering or configuring model services that currently
 * publish a free access path. Availability, quotas, model IDs and terms can change.
 */
internal object FreeModelsAutoSupport {
    const val OVH_ANONYMOUS_BASE_URL = "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1"
    const val OPENROUTER_BASE_URL = "https://openrouter.ai/api/v1"
    const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com"

    fun ovhDiscoveryConfig(): ProviderConfig = ProviderConfig(
        id = "free-models-auto-discovery",
        name = "OVHcloud anonymous discovery",
        type = ProviderType.OPENAI_COMPATIBLE,
        baseUrl = OVH_ANONYMOUS_BASE_URL,
        model = "discovery"
    )

    fun ovhAnonymousProvider(id: String, modelId: String): ProviderConfig {
        require(id.isNotBlank()) { "Provider id must not be blank." }
        require(modelId.isNotBlank() && modelId.length <= 180) { "Model id is invalid." }
        require(modelId.none { it.isISOControl() }) { "Model id contains unsupported characters." }
        return ProviderConfig(
            id = id,
            name = "OVHcloud Free · ${modelId}",
            type = ProviderType.OPENAI_COMPATIBLE,
            baseUrl = OVH_ANONYMOUS_BASE_URL,
            model = modelId
        )
    }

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
