package app.aidroid.remaster.ai

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import kotlinx.serialization.json.*
import java.text.Normalizer
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

internal data class LaunchableApp(val label: String, val packageName: String)

private val appAliases = mapOf(
    "com.google.android.youtube" to setOf("youtube", "ютуб"),
    "org.telegram.messenger" to setOf("telegram", "телеграм", "телега"),
    "com.whatsapp" to setOf("whatsapp", "ватсап", "ватсапп"),
    "com.instagram.android" to setOf("instagram", "инстаграм", "инста"),
    "com.zhiliaoapp.musically" to setOf("tiktok", "тикток"),
    "com.android.chrome" to setOf("chrome", "хром"),
    "com.google.android.apps.maps" to setOf("google maps", "maps", "карты"),
    "com.google.android.gm" to setOf("gmail", "почта")
)

internal fun normalizeAppSearchText(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()

private fun appSearchTerms(app: LaunchableApp): List<String> =
    (listOf(app.label, app.packageName) + appAliases[app.packageName].orEmpty())
        .map(::normalizeAppSearchText)
        .filter(String::isNotBlank)

private fun compactAppSearchText(value: String): String =
    normalizeAppSearchText(value).filterNot(Char::isWhitespace)

internal fun filterLaunchableApps(
    apps: List<LaunchableApp>,
    query: String
): List<LaunchableApp> {
    val normalizedQuery = normalizeAppSearchText(query)
    val compactQuery = compactAppSearchText(query)
    return apps
        .distinctBy { it.packageName }
        .filter { app ->
            normalizedQuery.isBlank() ||
                appSearchTerms(app).any { term ->
                    term.contains(normalizedQuery) ||
                        compactAppSearchText(term).contains(compactQuery)
                }
        }
        .sortedWith(compareBy<LaunchableApp> { normalizeAppSearchText(it.label) }.thenBy { it.packageName })
}

internal fun resolveLaunchableApp(
    apps: List<LaunchableApp>,
    query: String
): LaunchableApp {
    val normalizedQuery = normalizeAppSearchText(query)
    require(normalizedQuery.isNotBlank()) { "Укажи название приложения, которое нужно открыть." }
    require(normalizedQuery.length <= 100) { "Название приложения слишком длинное." }

    val compactQuery = compactAppSearchText(query)
    val uniqueApps = apps.distinctBy { it.packageName }
    val ranked = uniqueApps.mapNotNull { app ->
        val terms = appSearchTerms(app)
        val compactTerms = terms.map(::compactAppSearchText)
        val rank = when {
            terms.any { it == normalizedQuery } -> 0
            compactTerms.any { it == compactQuery } -> 1
            terms.any { it.startsWith(normalizedQuery) } -> 2
            compactTerms.any { it.startsWith(compactQuery) } -> 3
            terms.any { it.contains(normalizedQuery) } -> 4
            compactTerms.any { it.contains(compactQuery) } -> 5
            else -> null
        }
        rank?.let { app to it }
    }
    if (ranked.isEmpty()) {
        throw IllegalArgumentException("Не нашёл приложение «$query» среди установленных приложений с ярлыком запуска.")
    }
    val bestRank = ranked.minOf { it.second }
    val bestMatches = ranked.filter { it.second == bestRank }.map { it.first }
    if (bestMatches.size != 1) {
        val suggestions = bestMatches.take(6).joinToString { it.label }
        throw IllegalArgumentException("Нашёл несколько подходящих приложений: $suggestions. Уточни название.")
    }
    return bestMatches.single()
}

internal fun parseExplicitAppLaunchQuery(message: String): String? {
    val normalized = normalizeAppSearchText(message)
    if (Regex("""(?<![\p{L}\p{N}])(не|don t|do not|never)\s+(открывай|открыть|запускай|запускать|open|launch|start)(?![\p{L}\p{N}])""")
            .containsMatchIn(normalized)
    ) return null

    val command = Regex(
        """(?iu)^\s*(?:(?:эй\s+)?(?:aidroid|аидроид)\s*[,:\-]?\s*)?(?:(?:можешь|can you|пожалуйста|please)[,\s]+)*(?:открой|откройте|открыть|запусти|запустите|запустить|зайди\s+в|перейди\s+в|open|launch|start)\s+(?:(?:мне|приложение|app|the app)\s+)*(.+?)(?:\s+(?:пожалуйста|please))?\s*[.!?]*\s*$"""
    )
    return command.find(message)?.groupValues?.getOrNull(1)
        ?.trim()
        ?.trimEnd('.', '!', '?', ',')
        ?.trim()
        ?.takeIf {
            it.isNotBlank() && it.length <= 100 &&
                !Regex("""(?iu)\s+(?:и|а потом|and|then)\s+""").containsMatchIn(it)
        }
}

internal fun hasExplicitAppLaunchIntent(message: String): Boolean =
    parseExplicitAppLaunchQuery(message) != null

/**
 * Allowlisted Android controls.
 *
 * The agent can only execute the explicit actions defined here. A separate persistent
 * user preference may skip Aidroid's per-action dialog for these low-risk actions;
 * Android's own special-access screens and OS restrictions are never bypassed.
 */
object AndroidControlTools {
    private val settingsSections = linkedMapOf(
        "main" to "Главные настройки",
        "network" to "Сеть и подключения",
        "wifi" to "Wi-Fi",
        "bluetooth" to "Bluetooth",
        "data_usage" to "Использование данных",
        "display" to "Экран",
        "sound" to "Звук",
        "battery" to "Батарея и энергосбережение",
        "apps" to "Приложения",
        "notifications" to "Уведомления",
        "notification_access" to "Доступ к уведомлениям",
        "location" to "Местоположение",
        "privacy" to "Конфиденциальность",
        "security" to "Безопасность",
        "accessibility" to "Специальные возможности",
        "date_time" to "Дата и время",
        "storage" to "Хранилище",
        "language" to "Язык",
        "keyboard" to "Клавиатура и ввод",
        "accounts" to "Аккаунты и синхронизация",
        "default_apps" to "Приложения по умолчанию",
        "vpn" to "VPN",
        "cast" to "Трансляция экрана",
        "nfc" to "NFC",
        "write_settings" to "Разрешение на изменение системных параметров",
        "device_info" to "Информация об устройстве"
    )

    private val volumeStreams = linkedMapOf(
        "media" to AudioManager.STREAM_MUSIC,
        "ring" to AudioManager.STREAM_RING,
        "alarm" to AudioManager.STREAM_ALARM,
        "notification" to AudioManager.STREAM_NOTIFICATION,
        "system" to AudioManager.STREAM_SYSTEM
    )

    fun definitions(enabled: Set<String>): List<LlmTool> = buildList {
        if ("android_device_status" in enabled) {
            add(
                LlmTool(
                    name = "android_device_status",
                    description = "Локально получает модель телефона, версию Android, уровень и состояние батареи, текущие уровни громкости, яркость, тайм-аут экрана и состояние автоповорота. Ничего не меняет.",
                    parameters = emptyObjectSchema()
                )
            )
        }
        if ("android_open_settings" in enabled) {
            add(
                LlmTool(
                    name = "android_open_settings",
                    description = "Открывает один из разрешённых системных разделов Android. Используй только по запросу пользователя. Wi-Fi и Bluetooth включаются в системном интерфейсе, не прямым скрытым переключением.",
                    parameters = buildJsonObject {
                        put("type", "object")
                        putJsonObject("properties") {
                            putJsonObject("section") {
                                put("type", "string")
                                put("description", "Ключ известного раздела (wifi, display и т.д.) или полный Android Settings action, например android.settings.APP_SEARCH_SETTINGS. Открытие только экрана; серьёзные системные действия не выполняются.")
                            }
                        }
                        putJsonArray("required") { add(JsonPrimitive("section")) }
                        put("additionalProperties", false)
                    }
                )
            )
        }
        if ("android_open_settings_panel" in enabled) {
            add(
                LlmTool(
                    name = "android_open_settings_panel",
                    description = "Открывает компактную системную панель Android для Wi-Fi, подключений к интернету, громкости или NFC. Включение переключателя пользователь выполняет в этой системной панели.",
                    parameters = buildJsonObject {
                        put("type", "object")
                        putJsonObject("properties") {
                            putJsonObject("panel") {
                                put("type", "string")
                                put("description", "Какую системную панель открыть.")
                                put("enum", buildJsonArray {
                                    listOf("wifi", "internet", "volume", "nfc").forEach { add(JsonPrimitive(it)) }
                                })
                            }
                        }
                        putJsonArray("required") { add(JsonPrimitive("panel")) }
                        put("additionalProperties", false)
                    }
                )
            )
        }
        if ("android_set_media_volume" in enabled) {
            add(
                LlmTool(
                    name = "android_set_media_volume",
                    description = "Устанавливает громкость выбранного аудиопотока в процентах: media (мультимедиа), ring (звонок), alarm (будильник), notification (уведомления), system (системные звуки). stream необязателен и по умолчанию media.",
                    parameters = buildJsonObject {
                        put("type", "object")
                        putJsonObject("properties") {
                            putJsonObject("stream") {
                                put("type", "string")
                                put("enum", buildJsonArray {
                                    volumeStreams.keys.forEach { add(JsonPrimitive(it)) }
                                })
                            }
                            putJsonObject("percent") {
                                put("type", "integer")
                                put("description", "Желаемая громкость от 0 до 100 процентов.")
                                put("minimum", 0)
                                put("maximum", 100)
                            }
                        }
                        putJsonArray("required") { add(JsonPrimitive("percent")) }
                        put("additionalProperties", false)
                    }
                )
            )
        }
        if ("android_set_display_parameter" in enabled) {
            add(
                LlmTool(
                    name = "android_set_display_parameter",
                    description = "Меняет базовые параметры экрана. setting=brightness: value 5..100 процентов; screen_timeout: 15..3600 секунд; auto_brightness и auto_rotate: value 1 для включения или 0 для выключения. Для записи Android может потребоваться однократно выдать Aidroid специальное разрешение «Изменение системных настроек».",
                    parameters = buildJsonObject {
                        put("type", "object")
                        putJsonObject("properties") {
                            putJsonObject("setting") {
                                put("type", "string")
                                put("enum", buildJsonArray {
                                    listOf("brightness", "screen_timeout", "auto_brightness", "auto_rotate")
                                        .forEach { add(JsonPrimitive(it)) }
                                })
                            }
                            putJsonObject("value") {
                                put("type", "integer")
                                put("minimum", 0)
                                put("maximum", 3600)
                            }
                        }
                        putJsonArray("required") {
                            add(JsonPrimitive("setting"))
                            add(JsonPrimitive("value"))
                        }
                        put("additionalProperties", false)
                    }
                )
            )
        }
        if ("android_app_launcher" in enabled) {
            add(
                LlmTool(
                    name = "android_open_app",
                    description = "БЫСТРО И СРАЗУ запускает установленное Android-приложение по названию или package name. Передай app — например «YouTube», «Telegram», «Chrome» или «com.google.android.youtube». Не вызывай android_list_apps перед запуском: он нужен только для отдельного просмотра или уточнения неоднозначного названия. Используй этот инструмент только когда пользователь прямо попросил открыть или запустить приложение. Не открывает настройки приложения.",
                    parameters = buildJsonObject {
                        put("type", "object")
                        putJsonObject("properties") {
                            putJsonObject("app") {
                                put("type", "string")
                                put("description", "Название приложения или точный package name, который попросил открыть пользователь.")
                            }
                        }
                        putJsonArray("required") { add(JsonPrimitive("app")) }
                        put("additionalProperties", false)
                    }
                )
            )
            add(
                LlmTool(
                    name = "android_list_apps",
                    description = "Показывает приложения с ярлыками запуска. Вызывай только если пользователь просит список приложений или если название неоднозначно. Для обычной команды «открой [название]» используй android_open_app сразу, без предварительного списка.",
                    parameters = buildJsonObject {
                        put("type", "object")
                        putJsonObject("properties") {
                            putJsonObject("query") {
                                put("type", "string")
                                put("description", "Необязательная часть названия или package name приложения.")
                            }
                        }
                        putJsonArray("required") { }
                        put("additionalProperties", false)
                    }
                )
            )
        }
    }

    fun prepare(
        name: String,
        arguments: JsonObject,
        chatId: Long
    ): AgentToolResult =
        when (name) {
            "android_open_settings" -> {
                val rawSection = arguments["section"]?.jsonPrimitive?.contentOrNull
                    ?: throw IllegalArgumentException("Не указан раздел настроек Android.")
                // Android intent action names are case-sensitive. Preserve their canonical
                // uppercase suffix instead of lowercasing the full action string.
                val section = if (rawSection.startsWith("android.settings.", ignoreCase = true)) {
                    "android.settings.${rawSection.substringAfterLast('.').uppercase(Locale.ROOT)}"
                } else {
                    rawSection.lowercase(Locale.ROOT)
                }
                val label = settingsSections[section] ?: customSettingsLabel(section)
                actionResult(
                    chatId = chatId,
                    title = "Открыть настройки Android: $label?",
                    subject = "open_settings",
                    body = section,
                    text = "Готовлю открытие раздела «$label»."
                )
            }
            "android_open_settings_panel" -> {
                val panel = arguments["panel"]?.jsonPrimitive?.contentOrNull?.lowercase()
                    ?: throw IllegalArgumentException("Не указана системная панель Android.")
                val label = when (panel) {
                    "wifi" -> "Wi-Fi"
                    "internet" -> "Подключения к интернету"
                    "volume" -> "Громкость"
                    "nfc" -> "NFC"
                    else -> throw IllegalArgumentException("Эта системная панель не разрешена.")
                }
                actionResult(
                    chatId = chatId,
                    title = "Открыть системную панель: $label?",
                    subject = "open_settings_panel",
                    body = panel,
                    text = "Готовлю системную панель «$label»."
                )
            }
            "android_set_media_volume" -> {
                val percent = arguments["percent"]?.jsonPrimitive?.intOrNull
                    ?: throw IllegalArgumentException("Укажи громкость целым числом от 0 до 100.")
                require(percent in 0..100) { "Громкость должна быть в диапазоне от 0 до 100 процентов." }
                val stream = arguments["stream"]?.jsonPrimitive?.contentOrNull?.lowercase() ?: "media"
                require(stream in volumeStreams) { "Неизвестный тип громкости." }
                val label = volumeLabel(stream)
                actionResult(
                    chatId = chatId,
                    title = "Изменить громкость «$label» на $percent%?",
                    subject = "set_audio_volume",
                    body = "$stream:$percent",
                    text = "Готовлю изменение громкости «$label» на $percent%."
                )
            }
            "android_set_display_parameter" -> {
                val setting = arguments["setting"]?.jsonPrimitive?.contentOrNull?.lowercase()
                    ?: throw IllegalArgumentException("Не указан параметр экрана.")
                val value = arguments["value"]?.jsonPrimitive?.intOrNull
                    ?: throw IllegalArgumentException("Значение параметра должно быть целым числом.")
                val label = validateDisplayParameter(setting, value)
                actionResult(
                    chatId = chatId,
                    title = "Изменить параметр экрана: $label?",
                    subject = "set_display_parameter",
                    body = "$setting:$value",
                    text = "Готовлю изменение параметра экрана «$label»."
                )
            }
            else -> throw IllegalArgumentException("Инструмент Android '$name' не зарегистрирован.")
        }

    fun listLaunchableApps(context: Context, arguments: JsonObject): String {
        val query = arguments["query"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
        require(query.length <= 80) { "Поисковый запрос слишком длинный." }
        val matches = filterLaunchableApps(discoverLaunchableApps(context), query)
        if (matches.isEmpty()) {
            return if (query.isBlank()) {
                "Не найдено приложений с доступными ярлыками запуска."
            } else {
                "Не найдено приложений по запросу «$query»."
            }
        }
        return buildString {
            append("Приложения с доступными ярлыками запуска")
            if (query.isNotBlank()) append(" по запросу «").append(query).append("»")
            append(" (показано ").append(minOf(matches.size, MAX_APP_RESULTS))
                .append(" из ").append(matches.size).append("):\n")
            matches.take(MAX_APP_RESULTS).forEach { app ->
                append("- ").append(app.label).append(" | package_name=").append(app.packageName).append('\n')
            }
            append("Для запуска передай название приложения или его package_name в параметр app инструмента android_open_app.")
        }
    }

    fun isEligibleForAutonomousExecution(action: AgentExternalAction): Boolean =
        action.type == AgentActionType.ANDROID_CONTROL &&
            action.subject in setOf(
                "open_settings",
                "open_settings_panel",
                "set_audio_volume",
                "set_display_parameter"
            )

    fun readDeviceStatus(context: Context): String {
        @Suppress("DEPRECATION")
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPercent = if (level >= 0 && scale > 0) {
            "${(level * 100f / scale).roundToInt()}%"
        } else {
            "недоступно"
        }
        val batteryStatus = when (
            battery?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        ) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "заряжается"
            BatteryManager.BATTERY_STATUS_FULL -> "заряжена"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "не заряжается"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "не заряжается"
            else -> "неизвестно"
        }
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val brightness = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrNull()?.let { "${(it * 100f / 255f).roundToInt()}%" } ?: "недоступна"
        val timeout = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT) / 1000
        }.getOrNull()?.let { "$it сек." } ?: "недоступен"
        val autoRotate = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 1
        }.getOrNull()?.let { if (it) "включён" else "выключен" } ?: "недоступен"

        return buildString {
            appendLine("Состояние Android-устройства")
            appendLine("Устройство: ${Build.MANUFACTURER} ${Build.MODEL}".trim())
            appendLine("Версия Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            if (Build.VERSION.SECURITY_PATCH.isNotBlank()) {
                appendLine("Патч безопасности: ${Build.VERSION.SECURITY_PATCH}")
            }
            appendLine("Батарея: $batteryPercent")
            appendLine("Состояние зарядки: $batteryStatus")
            appendLine("Яркость экрана: $brightness")
            appendLine("Тайм-аут экрана: $timeout")
            appendLine("Автоповорот: $autoRotate")
            if (audio != null) {
                volumeStreams.forEach { (key, stream) ->
                    val max = audio.getStreamMaxVolume(stream)
                    val current = audio.getStreamVolume(stream)
                    val percent = if (max > 0) (current * 100f / max).roundToInt() else 0
                    appendLine("Громкость ${volumeLabel(key)}: $percent%")
                }
            }
        }
    }

    fun execute(context: Context, action: AgentExternalAction): AgentToolResult {
        require(action.type == AgentActionType.ANDROID_CONTROL) {
            "Передано действие другого типа в обработчик Android."
        }
        return when (action.subject) {
            "open_settings" -> openSettings(context, action.body)
            "open_settings_panel" -> openSettingsPanel(context, action.body)
            "set_audio_volume" -> setAudioVolume(context, action.body)
            "set_display_parameter" -> setDisplayParameter(context, action.body)
            else -> throw IllegalArgumentException("Неизвестное действие Android.")
        }
    }

    private fun discoverLaunchableApps(context: Context): List<LaunchableApp> {
        val packageManager = context.packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(launchIntent, 0)
            .mapNotNull { resolved ->
                val packageName = resolved.activityInfo?.packageName ?: return@mapNotNull null
                if (packageName == context.packageName) return@mapNotNull null
                val label = resolved.loadLabel(packageManager)?.toString()?.trim().orEmpty()
                    .ifBlank { packageName }
                LaunchableApp(label, packageName)
            }
            .distinctBy { it.packageName }
    }

    fun openLaunchableApp(context: Context, appQuery: String): AgentToolResult {
        val query = appQuery.trim()
        val packageManager = context.packageManager
        val app = resolveLaunchableApp(discoverLaunchableApps(context), query)
        val launchIntent = packageManager.getLaunchIntentForPackage(app.packageName)
            ?: packageManager.queryIntentActivities(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setPackage(app.packageName),
                0
            ).asSequence()
                .mapNotNull { resolved ->
                    val info = resolved.activityInfo ?: return@mapNotNull null
                    Intent.makeMainActivity(android.content.ComponentName(info.packageName, info.name))
                }
                .firstOrNull()
            ?: throw IllegalStateException("Android не предоставил точку запуска приложения «${app.label}».")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        context.startActivity(launchIntent)
        return AgentToolResult("Приложение «${app.label}» запущено.")
    }

    private fun actionResult(
        chatId: Long,
        title: String,
        subject: String,
        body: String,
        text: String
    ) = AgentToolResult(
        text = text,
        action = AgentExternalAction(
            id = UUID.randomUUID().toString(),
            chatId = chatId,
            type = AgentActionType.ANDROID_CONTROL,
            title = title,
            subject = subject,
            body = body
        )
    )

    private fun settingsIntent(context: Context, section: String): Intent {
        val action = if (section.startsWith("android.settings.")) section else when (section) {
            "main" -> "android.settings.SETTINGS"
            "network" -> "android.settings.WIRELESS_SETTINGS"
            "wifi" -> "android.settings.WIFI_SETTINGS"
            "bluetooth" -> "android.settings.BLUETOOTH_SETTINGS"
            "data_usage" -> "android.settings.DATA_USAGE_SETTINGS"
            "display" -> "android.settings.DISPLAY_SETTINGS"
            "sound" -> "android.settings.SOUND_SETTINGS"
            "battery" -> "android.settings.BATTERY_SAVER_SETTINGS"
            "apps" -> "android.settings.APPLICATION_SETTINGS"
            "notifications" -> "android.settings.NOTIFICATION_SETTINGS"
            "notification_access" -> "android.settings.NOTIFICATION_LISTENER_SETTINGS"
            "location" -> "android.settings.LOCATION_SOURCE_SETTINGS"
            "privacy" -> "android.settings.PRIVACY_SETTINGS"
            "security" -> "android.settings.SECURITY_SETTINGS"
            "accessibility" -> "android.settings.ACCESSIBILITY_SETTINGS"
            "date_time" -> "android.settings.DATE_SETTINGS"
            "storage" -> "android.settings.INTERNAL_STORAGE_SETTINGS"
            "language" -> "android.settings.LOCALE_SETTINGS"
            "keyboard" -> "android.settings.INPUT_METHOD_SETTINGS"
            "accounts" -> "android.settings.SYNC_SETTINGS"
            "default_apps" -> "android.settings.MANAGE_DEFAULT_APPS_SETTINGS"
            "vpn" -> "android.settings.VPN_SETTINGS"
            "cast" -> "android.settings.CAST_SETTINGS"
            "nfc" -> "android.settings.NFC_SETTINGS"
            "write_settings" -> Settings.ACTION_MANAGE_WRITE_SETTINGS
            "device_info" -> "android.settings.DEVICE_INFO_SETTINGS"
            else -> throw IllegalArgumentException("Этот раздел системных настроек не разрешён.")
        }
        return Intent(action).apply {
            if (section == "write_settings") data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }


    private fun customSettingsLabel(action: String): String {
        require(action.matches(Regex("android\\.settings\\.[A-Z0-9_]{2,100}"))) {
            "Укажи известный раздел или полный Android Settings action."
        }
        val suffix = action.substringAfterLast('.')
        val blockedTokens = setOf(
            "FACTORY_RESET",
            "MASTER_CLEAR",
            "MANAGE_DEVICE_ADMINS",
            "DEVICE_ADMIN",
            "MANAGE_ALL_FILES_ACCESS_PERMISSION",
            "MANAGE_APP_ALL_FILES_ACCESS_PERMISSION",
            "MANAGE_UNKNOWN_APP_SOURCES",
            "REQUEST_INSTALL_PACKAGES",
            "CREDENTIAL",
            "ENCRYPTION"
        )
        require(blockedTokens.none { suffix.contains(it) }) {
            "Этот системный экран относится к защищённым или критичным действиям и пока не открывается агентом."
        }
        return suffix.lowercase().replace('_', ' ')
    }

    private fun openSettings(context: Context, section: String): AgentToolResult {
        val label = settingsSections[section] ?: customSettingsLabel(section)
        val intent = settingsIntent(context, section)
        return try {
            context.startActivity(intent)
            AgentToolResult("Открыт раздел настроек Android «$label». Дальнейшие действия выполняются в системном интерфейсе.")
        } catch (_: ActivityNotFoundException) {
            if (section == "main") throw IllegalStateException("Системные настройки недоступны на этом устройстве.")
            context.startActivity(Intent("android.settings.SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            AgentToolResult("Раздел «$label» недоступен на этой версии Android. Открыты главные настройки.")
        }
    }

    private fun openSettingsPanel(context: Context, panel: String): AgentToolResult {
        val panelAction = when (panel) {
            "wifi" -> "android.settings.panel.action.WIFI"
            "internet" -> "android.settings.panel.action.INTERNET_CONNECTIVITY"
            "volume" -> "android.settings.panel.action.VOLUME"
            "nfc" -> "android.settings.panel.action.NFC"
            else -> throw IllegalArgumentException("Эта системная панель не разрешена.")
        }
        val fallbackSection = when (panel) {
            "wifi" -> "wifi"
            "internet" -> "network"
            "volume" -> "sound"
            "nfc" -> "nfc"
            else -> "main"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                context.startActivity(Intent(panelAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return AgentToolResult("Открыта системная панель Android «$panel». Переключатель можно изменить в ней.")
            } catch (_: ActivityNotFoundException) {
                // Older OEM builds may omit an optional panel. Use its regular Settings page.
            }
        }
        return openSettings(context, fallbackSection)
    }

    private fun setAudioVolume(context: Context, rawValue: String): AgentToolResult {
        val parts = rawValue.split(":", limit = 2)
        val streamName = parts.getOrNull(0)?.lowercase().orEmpty()
        val percent = parts.getOrNull(1)?.toIntOrNull()
            ?: throw IllegalArgumentException("Не удалось прочитать уровень громкости.")
        val stream = volumeStreams[streamName]
            ?: throw IllegalArgumentException("Неизвестный тип громкости.")
        require(percent in 0..100) { "Громкость должна быть в диапазоне от 0 до 100 процентов." }
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: throw IllegalStateException("Служба управления звуком недоступна.")
        require(!audio.isVolumeFixed) { "На этом устройстве системная громкость зафиксирована." }
        val maxVolume = audio.getStreamMaxVolume(stream)
        require(maxVolume > 0) { "Системный уровень громкости недоступен." }
        val targetVolume = (percent / 100f * maxVolume).roundToInt().coerceIn(0, maxVolume)
        audio.setStreamVolume(stream, targetVolume, AudioManager.FLAG_SHOW_UI)
        val actualPercent = (targetVolume * 100f / maxVolume).roundToInt()
        return AgentToolResult(
            "Громкость «${volumeLabel(streamName)}» установлена примерно на $actualPercent% ($targetVolume из $maxVolume)."
        )
    }

    private fun setDisplayParameter(context: Context, rawValue: String): AgentToolResult {
        val parts = rawValue.split(":", limit = 2)
        val setting = parts.getOrNull(0)?.lowercase().orEmpty()
        val value = parts.getOrNull(1)?.toIntOrNull()
            ?: throw IllegalArgumentException("Не удалось прочитать значение параметра экрана.")
        val label = validateDisplayParameter(setting, value)

        if (!Settings.System.canWrite(context)) {
            val permissionIntent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(permissionIntent)
            } catch (_: ActivityNotFoundException) {
                throw IllegalStateException("Android не смог открыть экран специального доступа «Изменение системных настроек».")
            }
            return AgentToolResult(
                "Android открыл специальный доступ для Aidroid. Разреши приложению изменять системные настройки, затем повтори команду. Это системное разрешение выдаётся только пользователем."
            )
        }

        val resolver = context.contentResolver
        val success = when (setting) {
            "brightness" -> {
                val manual = Settings.System.putInt(
                    resolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                val brightness = Settings.System.putInt(
                    resolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    (value * 255f / 100f).roundToInt().coerceIn(1, 255)
                )
                manual && brightness
            }
            "screen_timeout" -> Settings.System.putInt(
                resolver,
                Settings.System.SCREEN_OFF_TIMEOUT,
                value * 1000
            )
            "auto_brightness" -> Settings.System.putInt(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                if (value == 1) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            "auto_rotate" -> Settings.System.putInt(
                resolver,
                Settings.System.ACCELEROMETER_ROTATION,
                value
            )
            else -> false
        }
        check(success) { "Android не принял изменение параметра «$label»." }
        return AgentToolResult("Параметр «$label» изменён.")
    }

    private fun validateDisplayParameter(setting: String, value: Int): String = when (setting) {
        "brightness" -> {
            require(value in 5..100) { "Яркость можно установить в диапазоне от 5 до 100 процентов." }
            "Яркость · $value%"
        }
        "screen_timeout" -> {
            require(value in 15..3600) { "Тайм-аут экрана должен быть от 15 до 3600 секунд." }
            "Тайм-аут экрана · $value сек."
        }
        "auto_brightness" -> {
            require(value in 0..1) { "Для автоподстройки яркости используй 1 (вкл.) или 0 (выкл.)." }
            "Автояркость · ${if (value == 1) "вкл." else "выкл."}"
        }
        "auto_rotate" -> {
            require(value in 0..1) { "Для автоповорота используй 1 (вкл.) или 0 (выкл.)." }
            "Автоповорот · ${if (value == 1) "вкл." else "выкл."}"
        }
        else -> throw IllegalArgumentException("Этот параметр экрана не разрешён.")
    }

    private fun volumeLabel(stream: String): String = when (stream) {
        "media" -> "мультимедиа"
        "ring" -> "звонок"
        "alarm" -> "будильник"
        "notification" -> "уведомления"
        "system" -> "системные звуки"
        else -> stream
    }

    private const val MAX_APP_RESULTS = 80

    private fun emptyObjectSchema() = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") { }
        putJsonArray("required") { }
        put("additionalProperties", false)
    }
}
