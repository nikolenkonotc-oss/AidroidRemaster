package app.aidroid.remaster.ai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import java.util.concurrent.TimeUnit

internal data class FreeLlmApiConnectResult(
    val modelCount: Int,
    val keylessProviderCount: Int
)

/**
 * Installs and provisions the upstream FreeLLMAPI project inside Termux.
 *
 * It intentionally keeps the upstream router in its own directory and binds
 * its API to loopback only. Provider credentials are never fabricated: the
 * only credentials created here are a random local dashboard account and a
 * client-profile token used by Aidroid itself.
 */
internal class FreeLlmApiInstaller(
    private val context: Context,
    private val manager: ProviderManager,
    private val onProgress: (String) -> Unit = {}
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    private val apiRoot = FreeLlmApiSupport.DEFAULT_BASE_URL.removeSuffix("/v1")

    suspend fun installAndConnect(): FreeLlmApiConnectResult {
        onProgress("Проверяю локальный FreeLLMAPI…")
        if (!isServerReady()) {
            installRuntime()
            installRouter()
            configureRouter()
            startRouter()
        }
        writeBootHook()

        onProgress("Настраиваю локальный доступ Aidroid…")
        val session = createOrLoginDashboardSession()
        val storedProxyKey = manager.toolCredential(PROXY_KEY_CREDENTIAL)
        val proxyKey = if (!storedProxyKey.isNullOrBlank()) {
            storedProxyKey
        } else {
            val dashboardSession = requireNotNull(session) {
                "FreeLLMAPI уже настроен отдельно от Aidroid. Введи существующий клиентский ключ в ручном подключении."
            }
            createClientProfileKey(dashboardSession).also {
                manager.setToolCredential(PROXY_KEY_CREDENTIAL, it)
            }
        }

        var keylessCount = 0
        if (session != null) {
            onProgress("Включаю доступные бесплатные источники без ключей…")
            keylessCount = runCatching {
                val response = api(
                    path = "/api/keys/keyless-available/enable",
                    method = "POST",
                    bearer = session
                )
                response.jsonObject["enabled"]?.jsonArray?.size ?: 0
            }.getOrDefault(0)
        }

        onProgress("Загружаю каталог моделей и подключаю основной маршрут…")
        val result = connectProvider(proxyKey)
        onProgress(
            if (result.modelCount > 0) {
                "Готово: подключено моделей — ${result.modelCount}."
            } else {
                "Шлюз подключён. Бесплатные маршруты включены; для расширения пула добавь свои ключи провайдеров."
            }
        )
        return result.copy(keylessProviderCount = keylessCount)
    }

    /**
     * Called when the user returns to Models. It only starts an already
     * installed server; it never downloads packages or source code silently.
     * The provider is revalidated and repaired too, so an interrupted first
     * run can finish after the next app launch.
     */
    suspend fun ensureRunningIfInstalled(): Boolean {
        val proxyKey = manager.toolCredential(PROXY_KEY_CREDENTIAL) ?: return false
        if (!isServerReady()) {
            onProgress("Восстанавливаю локальный FreeLLMAPI…")
            managedCommand(
                """test -d "${'/aidroid/freellmapi" && test -f "$HOME/aidroid/freellmapi/package.json" && command -v node >/dev/null 2>&1""",
                timeoutMs = 30_000L
            )
            startRouter()
        }
        connectProvider(proxyKey)
        return true
    }

    private suspend fun connectProvider(proxyKey: String): FreeLlmApiConnectResult {
        val modelConfig = existingProvider()
        val available = ProviderHttpClient().listModels(modelConfig, proxyKey)
        val actualModels = available.count { !it.id.startsWith("auto", ignoreCase = true) }
        manager.saveProvider(modelConfig, proxyKey)
        manager.setActiveProvider(modelConfig.id)
        return FreeLlmApiConnectResult(actualModels, 0)
    }

    private suspend fun installRuntime() {
        onProgress("Устанавливаю Node.js и Git в Termux…")
        managedCommand(
            """pkg update -y && pkg install -y nodejs-lts git && node -e 'const [major,minor]=process.versions.node.split(".").map(Number); if (major < 22 || (major === 22 && minor < 13) || major >= 25) { console.error("FreeLLMAPI требует Node.js 22.13–24.x"); process.exit(22); } console.log("Node.js " + process.version)'""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun installRouter() {
        onProgress("Загружаю FreeLLMAPI и устанавливаю зависимости…")
        managedCommand(
            """mkdir -p "$HOME/aidroid" && if [ -d "$HOME/aidroid/freellmapi/.git" ]; then git -C "$HOME/aidroid/freellmapi" remote get-url origin | grep -qx 'https://github.com/tashfeenahmed/freellmapi.git' || { echo 'Папка Aidroid уже занята другим Git-репозиторием.'; exit 31; }; git -C "$HOME/aidroid/freellmapi" diff --quiet && git -C "$HOME/aidroid/freellmapi" diff --cached --quiet || { echo 'В папке FreeLLMAPI есть локальные изменения. Они сохранены; автоматическое обновление остановлено.'; exit 32; }; git -C "$HOME/aidroid/freellmapi" pull --ff-only origin main; else [ ! -e "$HOME/aidroid/freellmapi" ] || { echo 'Папка $HOME/aidroid/freellmapi уже существует, но это не управляемая установка Aidroid.'; exit 33; }; git clone --depth=1 https://github.com/tashfeenahmed/freellmapi.git "$HOME/aidroid/freellmapi"; fi""",
            timeoutMs = 10 * 60 * 1000L
        )
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && npm install --no-audit --no-fund""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun configureRouter() {
        onProgress("Создаю защищённую конфигурацию локального сервера…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if [ ! -f .env ]; then umask 077; node -e 'const fs=require("node:fs"); const crypto=require("node:crypto"); fs.writeFileSync(".env", ["ENCRYPTION_KEY="+crypto.randomBytes(32).toString("hex"), "PORT=3001", "HOST=127.0.0.1", ""].join(String.fromCharCode(10)), {flag:"wx",mode:0o600}); fi && chmod 600 .env""",
            timeoutMs = 30_000L
        )
    }

    private suspend fun startRouter() {
        onProgress("Запускаю FreeLLMAPI на телефоне…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi" && test -f "${'/aidroid/freellmapi/package.json" && command -v node >/dev/null 2>&1""",
                timeoutMs = 30_000L
            )
            startRouter()
        }
        connectProvider(proxyKey)
        return true
    }

    private suspend fun connectProvider(proxyKey: String): FreeLlmApiConnectResult {
        val modelConfig = existingProvider()
        val available = ProviderHttpClient().listModels(modelConfig, proxyKey)
        val actualModels = available.count { !it.id.startsWith("auto", ignoreCase = true) }
        manager.saveProvider(modelConfig, proxyKey)
        manager.setActiveProvider(modelConfig.id)
        return FreeLlmApiConnectResult(actualModels, 0)
    }

    private suspend fun installRuntime() {
        onProgress("Устанавливаю Node.js и Git в Termux…")
        managedCommand(
            """pkg update -y && pkg install -y nodejs-lts git && node -e 'const [major,minor]=process.versions.node.split(".").map(Number); if (major < 22 || (major === 22 && minor < 13) || major >= 25) { console.error("FreeLLMAPI требует Node.js 22.13–24.x"); process.exit(22); } console.log("Node.js " + process.version)'""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun installRouter() {
        onProgress("Загружаю FreeLLMAPI и устанавливаю зависимости…")
        managedCommand(
            """mkdir -p "$HOME/aidroid" && if [ -d "$HOME/aidroid/freellmapi/.git" ]; then git -C "$HOME/aidroid/freellmapi" remote get-url origin | grep -qx 'https://github.com/tashfeenahmed/freellmapi.git' || { echo 'Папка Aidroid уже занята другим Git-репозиторием.'; exit 31; }; git -C "$HOME/aidroid/freellmapi" diff --quiet && git -C "$HOME/aidroid/freellmapi" diff --cached --quiet || { echo 'В папке FreeLLMAPI есть локальные изменения. Они сохранены; автоматическое обновление остановлено.'; exit 32; }; git -C "$HOME/aidroid/freellmapi" pull --ff-only origin main; else [ ! -e "$HOME/aidroid/freellmapi" ] || { echo 'Папка $HOME/aidroid/freellmapi уже существует, но это не управляемая установка Aidroid.'; exit 33; }; git clone --depth=1 https://github.com/tashfeenahmed/freellmapi.git "$HOME/aidroid/freellmapi"; fi""",
            timeoutMs = 10 * 60 * 1000L
        )
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && npm install --no-audit --no-fund""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun configureRouter() {
        onProgress("Создаю защищённую конфигурацию локального сервера…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if [ ! -f .env ]; then umask 077; node -e 'const fs=require("node:fs"); const crypto=require("node:crypto"); fs.writeFileSync(".env", ["ENCRYPTION_KEY="+crypto.randomBytes(32).toString("hex"), "PORT=3001", "HOST=127.0.0.1", ""].join(String.fromCharCode(10)), {flag:"wx",mode:0o600}); fi && chmod 600 .env""",
            timeoutMs = 30_000L
        )
    }

    private suspend fun startRouter() {
        onProgress("Запускаю FreeLLMAPI на телефоне…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi/package.json" && command -v node >/dev/null 2>&1""",
                timeoutMs = 30_000L
            )
            startRouter()
        }
        connectProvider(proxyKey)
        return true
    }

    private suspend fun connectProvider(proxyKey: String): FreeLlmApiConnectResult {
        val modelConfig = existingProvider()
        val available = ProviderHttpClient().listModels(modelConfig, proxyKey)
        val actualModels = available.count { !it.id.startsWith("auto", ignoreCase = true) }
        manager.saveProvider(modelConfig, proxyKey)
        manager.setActiveProvider(modelConfig.id)
        return FreeLlmApiConnectResult(actualModels, 0)
    }

    private suspend fun installRuntime() {
        onProgress("Устанавливаю Node.js и Git в Termux…")
        managedCommand(
            """pkg update -y && pkg install -y nodejs-lts git && node -e 'const [major,minor]=process.versions.node.split(".").map(Number); if (major < 22 || (major === 22 && minor < 13) || major >= 25) { console.error("FreeLLMAPI требует Node.js 22.13–24.x"); process.exit(22); } console.log("Node.js " + process.version)'""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun installRouter() {
        onProgress("Загружаю FreeLLMAPI и устанавливаю зависимости…")
        managedCommand(
            """mkdir -p "${'/aidroid" && if [ -d "$HOME/aidroid/freellmapi/.git" ]; then git -C "$HOME/aidroid/freellmapi" remote get-url origin | grep -qx 'https://github.com/tashfeenahmed/freellmapi.git' || { echo 'Папка Aidroid уже занята другим Git-репозиторием.'; exit 31; }; git -C "$HOME/aidroid/freellmapi" diff --quiet && git -C "$HOME/aidroid/freellmapi" diff --cached --quiet || { echo 'В папке FreeLLMAPI есть локальные изменения. Они сохранены; автоматическое обновление остановлено.'; exit 32; }; git -C "$HOME/aidroid/freellmapi" pull --ff-only origin main; else [ ! -e "$HOME/aidroid/freellmapi" ] || { echo 'Папка $HOME/aidroid/freellmapi уже существует, но это не управляемая установка Aidroid.'; exit 33; }; git clone --depth=1 https://github.com/tashfeenahmed/freellmapi.git "$HOME/aidroid/freellmapi"; fi""",
            timeoutMs = 10 * 60 * 1000L
        )
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && npm install --no-audit --no-fund""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun configureRouter() {
        onProgress("Создаю защищённую конфигурацию локального сервера…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if [ ! -f .env ]; then umask 077; node -e 'const fs=require("node:fs"); const crypto=require("node:crypto"); fs.writeFileSync(".env", ["ENCRYPTION_KEY="+crypto.randomBytes(32).toString("hex"), "PORT=3001", "HOST=127.0.0.1", ""].join(String.fromCharCode(10)), {flag:"wx",mode:0o600}); fi && chmod 600 .env""",
            timeoutMs = 30_000L
        )
    }

    private suspend fun startRouter() {
        onProgress("Запускаю FreeLLMAPI на телефоне…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid" && if [ -d "${'/aidroid/freellmapi/.git" ]; then git -C "$HOME/aidroid/freellmapi" remote get-url origin | grep -qx 'https://github.com/tashfeenahmed/freellmapi.git' || { echo 'Папка Aidroid уже занята другим Git-репозиторием.'; exit 31; }; git -C "$HOME/aidroid/freellmapi" diff --quiet && git -C "$HOME/aidroid/freellmapi" diff --cached --quiet || { echo 'В папке FreeLLMAPI есть локальные изменения. Они сохранены; автоматическое обновление остановлено.'; exit 32; }; git -C "$HOME/aidroid/freellmapi" pull --ff-only origin main; else [ ! -e "$HOME/aidroid/freellmapi" ] || { echo 'Папка $HOME/aidroid/freellmapi уже существует, но это не управляемая установка Aidroid.'; exit 33; }; git clone --depth=1 https://github.com/tashfeenahmed/freellmapi.git "$HOME/aidroid/freellmapi"; fi""",
            timeoutMs = 10 * 60 * 1000L
        )
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && npm install --no-audit --no-fund""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun configureRouter() {
        onProgress("Создаю защищённую конфигурацию локального сервера…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if [ ! -f .env ]; then umask 077; node -e 'const fs=require("node:fs"); const crypto=require("node:crypto"); fs.writeFileSync(".env", ["ENCRYPTION_KEY="+crypto.randomBytes(32).toString("hex"), "PORT=3001", "HOST=127.0.0.1", ""].join(String.fromCharCode(10)), {flag:"wx",mode:0o600}); fi && chmod 600 .env""",
            timeoutMs = 30_000L
        )
    }

    private suspend fun startRouter() {
        onProgress("Запускаю FreeLLMAPI на телефоне…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi/.git" ]; then git -C "${'/aidroid/freellmapi" remote get-url origin | grep -qx 'https://github.com/tashfeenahmed/freellmapi.git' || { echo 'Папка Aidroid уже занята другим Git-репозиторием.'; exit 31; }; git -C "$HOME/aidroid/freellmapi" diff --quiet && git -C "$HOME/aidroid/freellmapi" diff --cached --quiet || { echo 'В папке FreeLLMAPI есть локальные изменения. Они сохранены; автоматическое обновление остановлено.'; exit 32; }; git -C "$HOME/aidroid/freellmapi" pull --ff-only origin main; else [ ! -e "$HOME/aidroid/freellmapi" ] || { echo 'Папка $HOME/aidroid/freellmapi уже существует, но это не управляемая установка Aidroid.'; exit 33; }; git clone --depth=1 https://github.com/tashfeenahmed/freellmapi.git "$HOME/aidroid/freellmapi"; fi""",
            timeoutMs = 10 * 60 * 1000L
        )
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && npm install --no-audit --no-fund""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun configureRouter() {
        onProgress("Создаю защищённую конфигурацию локального сервера…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if [ ! -f .env ]; then umask 077; node -e 'const fs=require("node:fs"); const crypto=require("node:crypto"); fs.writeFileSync(".env", ["ENCRYPTION_KEY="+crypto.randomBytes(32).toString("hex"), "PORT=3001", "HOST=127.0.0.1", ""].join(String.fromCharCode(10)), {flag:"wx",mode:0o600}); fi && chmod 600 .env""",
            timeoutMs = 30_000L
        )
    }

    private suspend fun startRouter() {
        onProgress("Запускаю FreeLLMAPI на телефоне…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi" remote get-url origin | grep -qx 'https://github.com/tashfeenahmed/freellmapi.git' || { echo 'Папка Aidroid уже занята другим Git-репозиторием.'; exit 31; }; git -C "${'/aidroid/freellmapi" diff --quiet && git -C "$HOME/aidroid/freellmapi" diff --cached --quiet || { echo 'В папке FreeLLMAPI есть локальные изменения. Они сохранены; автоматическое обновление остановлено.'; exit 32; }; git -C "$HOME/aidroid/freellmapi" pull --ff-only origin main; else [ ! -e "$HOME/aidroid/freellmapi" ] || { echo 'Папка $HOME/aidroid/freellmapi уже существует, но это не управляемая установка Aidroid.'; exit 33; }; git clone --depth=1 https://github.com/tashfeenahmed/freellmapi.git "$HOME/aidroid/freellmapi"; fi""",
            timeoutMs = 10 * 60 * 1000L
        )
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && npm install --no-audit --no-fund""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun configureRouter() {
        onProgress("Создаю защищённую конфигурацию локального сервера…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if [ ! -f .env ]; then umask 077; node -e 'const fs=require("node:fs"); const crypto=require("node:crypto"); fs.writeFileSync(".env", ["ENCRYPTION_KEY="+crypto.randomBytes(32).toString("hex"), "PORT=3001", "HOST=127.0.0.1", ""].join(String.fromCharCode(10)), {flag:"wx",mode:0o600}); fi && chmod 600 .env""",
            timeoutMs = 30_000L
        )
    }

    private suspend fun startRouter() {
        onProgress("Запускаю FreeLLMAPI на телефоне…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi" diff --quiet && git -C "${'/aidroid/freellmapi" diff --cached --quiet || { echo 'В папке FreeLLMAPI есть локальные изменения. Они сохранены; автоматическое обновление остановлено.'; exit 32; }; git -C "$HOME/aidroid/freellmapi" pull --ff-only origin main; else [ ! -e "$HOME/aidroid/freellmapi" ] || { echo 'Папка $HOME/aidroid/freellmapi уже существует, но это не управляемая установка Aidroid.'; exit 33; }; git clone --depth=1 https://github.com/tashfeenahmed/freellmapi.git "$HOME/aidroid/freellmapi"; fi""",
            timeoutMs = 10 * 60 * 1000L
        )
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && npm install --no-audit --no-fund""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun configureRouter() {
        onProgress("Создаю защищённую конфигурацию локального сервера…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if [ ! -f .env ]; then umask 077; node -e 'const fs=require("node:fs"); const crypto=require("node:crypto"); fs.writeFileSync(".env", ["ENCRYPTION_KEY="+crypto.randomBytes(32).toString("hex"), "PORT=3001", "HOST=127.0.0.1", ""].join(String.fromCharCode(10)), {flag:"wx",mode:0o600}); fi && chmod 600 .env""",
            timeoutMs = 30_000L
        )
    }

    private suspend fun startRouter() {
        onProgress("Запускаю FreeLLMAPI на телефоне…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi" diff --cached --quiet || { echo 'В папке FreeLLMAPI есть локальные изменения. Они сохранены; автоматическое обновление остановлено.'; exit 32; }; git -C "${'/aidroid/freellmapi" pull --ff-only origin main; else [ ! -e "$HOME/aidroid/freellmapi" ] || { echo 'Папка $HOME/aidroid/freellmapi уже существует, но это не управляемая установка Aidroid.'; exit 33; }; git clone --depth=1 https://github.com/tashfeenahmed/freellmapi.git "$HOME/aidroid/freellmapi"; fi""",
            timeoutMs = 10 * 60 * 1000L
        )
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && npm install --no-audit --no-fund""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun configureRouter() {
        onProgress("Создаю защищённую конфигурацию локального сервера…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if [ ! -f .env ]; then umask 077; node -e 'const fs=require("node:fs"); const crypto=require("node:crypto"); fs.writeFileSync(".env", ["ENCRYPTION_KEY="+crypto.randomBytes(32).toString("hex"), "PORT=3001", "HOST=127.0.0.1", ""].join(String.fromCharCode(10)), {flag:"wx",mode:0o600}); fi && chmod 600 .env""",
            timeoutMs = 30_000L
        )
    }

    private suspend fun startRouter() {
        onProgress("Запускаю FreeLLMAPI на телефоне…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi" pull --ff-only origin main; else [ ! -e "${'/aidroid/freellmapi" ] || { echo 'Папка $HOME/aidroid/freellmapi уже существует, но это не управляемая установка Aidroid.'; exit 33; }; git clone --depth=1 https://github.com/tashfeenahmed/freellmapi.git "$HOME/aidroid/freellmapi"; fi""",
            timeoutMs = 10 * 60 * 1000L
        )
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && npm install --no-audit --no-fund""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun configureRouter() {
        onProgress("Создаю защищённую конфигурацию локального сервера…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if [ ! -f .env ]; then umask 077; node -e 'const fs=require("node:fs"); const crypto=require("node:crypto"); fs.writeFileSync(".env", ["ENCRYPTION_KEY="+crypto.randomBytes(32).toString("hex"), "PORT=3001", "HOST=127.0.0.1", ""].join(String.fromCharCode(10)), {flag:"wx",mode:0o600}); fi && chmod 600 .env""",
            timeoutMs = 30_000L
        )
    }

    private suspend fun startRouter() {
        onProgress("Запускаю FreeLLMAPI на телефоне…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi" ] || { echo 'Папка ${'/aidroid/freellmapi уже существует, но это не управляемая установка Aidroid.'; exit 33; }; git clone --depth=1 https://github.com/tashfeenahmed/freellmapi.git "$HOME/aidroid/freellmapi"; fi""",
            timeoutMs = 10 * 60 * 1000L
        )
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && npm install --no-audit --no-fund""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun configureRouter() {
        onProgress("Создаю защищённую конфигурацию локального сервера…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if [ ! -f .env ]; then umask 077; node -e 'const fs=require("node:fs"); const crypto=require("node:crypto"); fs.writeFileSync(".env", ["ENCRYPTION_KEY="+crypto.randomBytes(32).toString("hex"), "PORT=3001", "HOST=127.0.0.1", ""].join(String.fromCharCode(10)), {flag:"wx",mode:0o600}); fi && chmod 600 .env""",
            timeoutMs = 30_000L
        )
    }

    private suspend fun startRouter() {
        onProgress("Запускаю FreeLLMAPI на телефоне…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi уже существует, но это не управляемая установка Aidroid.'; exit 33; }; git clone --depth=1 https://github.com/tashfeenahmed/freellmapi.git "${'/aidroid/freellmapi"; fi""",
            timeoutMs = 10 * 60 * 1000L
        )
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && npm install --no-audit --no-fund""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun configureRouter() {
        onProgress("Создаю защищённую конфигурацию локального сервера…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if [ ! -f .env ]; then umask 077; node -e 'const fs=require("node:fs"); const crypto=require("node:crypto"); fs.writeFileSync(".env", ["ENCRYPTION_KEY="+crypto.randomBytes(32).toString("hex"), "PORT=3001", "HOST=127.0.0.1", ""].join(String.fromCharCode(10)), {flag:"wx",mode:0o600}); fi && chmod 600 .env""",
            timeoutMs = 30_000L
        )
    }

    private suspend fun startRouter() {
        onProgress("Запускаю FreeLLMAPI на телефоне…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi"; fi""",
            timeoutMs = 10 * 60 * 1000L
        )
        managedCommand(
            """cd "${'/aidroid/freellmapi" && npm install --no-audit --no-fund""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun configureRouter() {
        onProgress("Создаю защищённую конфигурацию локального сервера…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if [ ! -f .env ]; then umask 077; node -e 'const fs=require("node:fs"); const crypto=require("node:crypto"); fs.writeFileSync(".env", ["ENCRYPTION_KEY="+crypto.randomBytes(32).toString("hex"), "PORT=3001", "HOST=127.0.0.1", ""].join(String.fromCharCode(10)), {flag:"wx",mode:0o600}); fi && chmod 600 .env""",
            timeoutMs = 30_000L
        )
    }

    private suspend fun startRouter() {
        onProgress("Запускаю FreeLLMAPI на телефоне…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi" && npm install --no-audit --no-fund""",
            timeoutMs = 15 * 60 * 1000L
        )
    }

    private suspend fun configureRouter() {
        onProgress("Создаю защищённую конфигурацию локального сервера…")
        managedCommand(
            """cd "${'/aidroid/freellmapi" && if [ ! -f .env ]; then umask 077; node -e 'const fs=require("node:fs"); const crypto=require("node:crypto"); fs.writeFileSync(".env", ["ENCRYPTION_KEY="+crypto.randomBytes(32).toString("hex"), "PORT=3001", "HOST=127.0.0.1", ""].join(String.fromCharCode(10)), {flag:"wx",mode:0o600}); fi && chmod 600 .env""",
            timeoutMs = 30_000L
        )
    }

    private suspend fun startRouter() {
        onProgress("Запускаю FreeLLMAPI на телефоне…")
        managedCommand(
            """cd "$HOME/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi" && if [ ! -f .env ]; then umask 077; node -e 'const fs=require("node:fs"); const crypto=require("node:crypto"); fs.writeFileSync(".env", ["ENCRYPTION_KEY="+crypto.randomBytes(32).toString("hex"), "PORT=3001", "HOST=127.0.0.1", ""].join(String.fromCharCode(10)), {flag:"wx",mode:0o600}); fi && chmod 600 .env""",
            timeoutMs = 30_000L
        )
    }

    private suspend fun startRouter() {
        onProgress("Запускаю FreeLLMAPI на телефоне…")
        managedCommand(
            """cd "${'/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi" && if node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then echo 'FreeLLMAPI уже запущен'; else nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "${'/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "$HOME/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi.log" 2>&1 < /dev/null & echo 'FreeLLMAPI запущен в фоне'; fi""",
            timeoutMs = 30_000L
        )
        if (!waitForServer()) {
            throw IllegalStateException(
                "FreeLLMAPI не ответил на 127.0.0.1:3001. Проверь журнал ~/aidroid/freellmapi.log в Termux."
            )
        }
        // Optional add-on: absence of Termux:API must not block setup.
        runCatching {
            managedCommand(
                """if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock || true; else echo 'Termux:API не установлен; запуск после сна может приостанавливаться Android'; fi""",
                timeoutMs = 30_000L
            )
        }
    }

    private suspend fun writeBootHook() {
        onProgress("Готовлю автозапуск после перезагрузки…")
        managedCommand(
            """mkdir -p "${'/.termux/boot" && cat > "$HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/.termux/boot" && cat > "${'/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "$HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/.termux/boot/aidroid-freellmapi" <<'AIDROID_BOOT'
#!/data/data/com.termux/files/usr/bin/sh
termux-wake-lock >/dev/null 2>&1 || true
cd "${'/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "$HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi" || exit 1
if ! node -e "fetch('http://127.0.0.1:3001/api/auth/status').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"; then
  nohup env HOST=127.0.0.1 PORT=3001 npm run dev >> "${'/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "$HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/aidroid/freellmapi.log" 2>&1 < /dev/null &
fi
AIDROID_BOOT
chmod 700 "${'/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
}HOME/.termux/boot/aidroid-freellmapi" """.trimEnd(),
            timeoutMs = 30_000L
        )
    }

    private suspend fun waitForServer(): Boolean =
        withTimeoutOrNull(SERVER_START_TIMEOUT_MS) {
            while (!isServerReady()) delay(1_500L)
            true
        } ?: false

    private suspend fun isServerReady(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$apiRoot/api/auth/status")
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response -> response.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun createOrLoginDashboardSession(): String? {
        val status = api("/api/auth/status")
        val needsSetup = status.jsonObject["needsSetup"]?.jsonPrimitive?.booleanOrNull ?: false
        val savedEmail = manager.toolCredential(ADMIN_EMAIL_CREDENTIAL)
        val savedPassword = manager.toolCredential(ADMIN_PASSWORD_CREDENTIAL)

        if (needsSetup) {
            val email = savedEmail ?: "aidroid-${UUID.randomUUID()}@aidroid.app"
            val password = savedPassword ?: UUID.randomUUID().toString().replace("-", "") +
                UUID.randomUUID().toString().replace("-", "")
            // Persist before the request so an interrupted first run can resume.
            manager.setToolCredential(ADMIN_EMAIL_CREDENTIAL, email)
            manager.setToolCredential(ADMIN_PASSWORD_CREDENTIAL, password)
            val created = api(
                path = "/api/auth/setup",
                method = "POST",
                body = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }
            )
            return created.jsonObject["token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("FreeLLMAPI не вернул локальную сессию после создания аккаунта.")
        }

        if (savedEmail.isNullOrBlank() || savedPassword.isNullOrBlank()) {
            return null
        }
        val login = api(
            path = "/api/auth/login",
            method = "POST",
            body = buildJsonObject {
                put("email", savedEmail)
                put("password", savedPassword)
            }
        )
        return login.jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("Не удалось открыть локальную панель FreeLLMAPI.")
    }

    private suspend fun createClientProfileKey(session: String): String {
        val profiles = api("/api/client-profiles", bearer = session).jsonArray
        val existing = profiles.firstOrNull { element ->
            element.jsonObject["name"]?.jsonPrimitive?.contentOrNull == CLIENT_PROFILE_NAME
        }
        val response = if (existing == null) {
            api(
                path = "/api/client-profiles",
                method = "POST",
                bearer = session,
                body = buildJsonObject { put("name", CLIENT_PROFILE_NAME) }
            )
        } else {
            val id = existing.jsonObject["id"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Не удалось прочитать ID существующего профиля Aidroid.")
            api(
                path = "/api/client-profiles/$id/rotate",
                method = "POST",
                bearer = session
            )
        }
        return response.jsonObject["key"]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalStateException("FreeLLMAPI не вернул клиентский API-ключ.")
    }

    private fun existingProvider(): ProviderConfig {
        val previous = manager.providers().firstOrNull {
            it.type == ProviderType.FREELLMAPI &&
                it.baseUrl.trimEnd('/') == FreeLlmApiSupport.DEFAULT_BASE_URL.trimEnd('/')
        }
        return ProviderConfig(
            id = previous?.id ?: manager.newProviderId(),
            name = "FreeLLMAPI · бесплатный маршрутизатор",
            type = ProviderType.FREELLMAPI,
            baseUrl = FreeLlmApiSupport.DEFAULT_BASE_URL,
            model = "auto",
            enabled = true,
            supportsReasoning = false,
            supportsImageApi = false
        )
    }

    private suspend fun managedCommand(command: String, timeoutMs: Long): String =
        TermuxCommandTools.executeManagedSetupCommand(context, command, timeoutMs)

    private suspend fun api(
        path: String,
        method: String = "GET",
        bearer: String? = null,
        body: JsonObject? = null
    ): JsonElement = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url("$apiRoot$path")
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(
                (body ?: buildJsonObject {}).toString().toRequestBody(JSON_MEDIA_TYPE)
            )
            else -> throw IllegalArgumentException("Unsupported FreeLLMAPI method: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    Json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject
                        ?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                throw IllegalStateException(
                    detail ?: "FreeLLMAPI API вернул HTTP ${response.code}."
                )
            }
            if (raw.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw)
        }
    }

    private companion object {
        const val SERVER_START_TIMEOUT_MS = 120_000L
        const val CLIENT_PROFILE_NAME = "Aidroid Remaster"
        const val PROXY_KEY_CREDENTIAL = "freellmapi_proxy_key"
        const val ADMIN_EMAIL_CREDENTIAL = "freellmapi_admin_email"
        const val ADMIN_PASSWORD_CREDENTIAL = "freellmapi_admin_password"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
