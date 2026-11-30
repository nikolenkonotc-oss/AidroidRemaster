package app.aidroid.remaster.ai

/**
 * FreeLLMAPI exposes an OpenAI-compatible /v1 surface and virtual auto-routing
 * model IDs in addition to the currently available upstream model catalog.
 */
internal object FreeLlmApiSupport {
    const val DEFAULT_BASE_URL = "http://127.0.0.1:3001/v1"

    private val routerModels = listOf(
        AvailableModel("auto", "auto · автоматический подбор"),
        AvailableModel("auto:smart", "auto:smart · приоритет качества"),
        AvailableModel("auto:fast", "auto:fast · приоритет скорости"),
        AvailableModel("auto:reliable", "auto:reliable · приоритет надёжности"),
        AvailableModel("auto:balanced", "auto:balanced · баланс качества и скорости"),
        AvailableModel("auto:cheap", "auto:cheap · экономный маршрут")
    )

    fun addRouterModels(models: List<AvailableModel>): List<AvailableModel> {
        val routerIds = routerModels.mapTo(mutableSetOf()) { it.id }
        val existing = models.associateBy { it.id }
        val routes = routerModels.map { route ->
            existing[route.id]?.copy(displayName = route.displayName) ?: route
        }
        return routes + models.filterNot { it.id in routerIds }
    }
}
