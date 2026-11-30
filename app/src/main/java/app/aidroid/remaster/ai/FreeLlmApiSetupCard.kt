package app.aidroid.remaster.ai

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import app.aidroid.remaster.GlassPanel
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun FreeLlmApiSetupCard(
    manager: ProviderManager,
    onConnected: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var ready by remember { mutableStateOf(false) }
    val installer = remember(context, manager) {
        FreeLlmApiInstaller(context.applicationContext, manager) { progress = it }
    }

    LaunchedEffect(Unit) {
        if (manager.toolCredential("freellmapi_proxy_key").isNullOrBlank()) return@LaunchedEffect
        working = true
        runCatching { installer.ensureRunningIfInstalled() }
            .onSuccess { ready = it }
            .onFailure { message = it.message ?: "Не удалось восстановить FreeLLMAPI." }
        working = false
    }

    GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 24) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "FREE LLM ROUTER",
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("FreeLLMAPI", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (ready) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Работает", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Text(
                "После установки Termux Aidroid автоматически подготовит окружение, установит Node.js и FreeLLMAPI, создаст защищённую локальную конфигурацию, выпустит ключ для чатов и включит доступные источники без API-ключей. Основная модель — auto.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            Button(
                onClick = {
                    scope.launch {
                        working = true
                        message = null
                        try {
                            val result = installer.installAndConnect()
                            ready = true
                            message = if (result.modelCount > 0) {
                                "Подключено моделей: ${result.modelCount}. Доступных без ключа источников: ${result.keylessProviderCount}."
                            } else {
                                "Маршрутизатор подключён. Для расширения бесплатного пула добавь собственные ключи провайдеров."
                            }
                            onConnected()
                        } catch (error: Exception) {
                            message = error.message ?: "Не удалось настроить FreeLLMAPI."
                        } finally {
                            working = false
                        }
                    }
                },
                enabled = !working,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (working) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (working) "Настраиваю автоматически…" else if (ready) "Проверить и восстановить" else "Установить и подключить автоматически")
            }
            if (working) {
                Text(progress.orEmpty(), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
            }
            message?.let {
                Text(
                    it,
                    color = if (ready) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
            Text(
                "Для первичной установки нужен Termux из F-Droid и системное разрешение RUN_COMMAND. Если мост заблокирован, один раз включи allow-external-apps=true в ~/.termux/termux.properties. Aidroid не может подтвердить установку другого приложения вместо Android.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall
            )
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/packages/com.termux/")))
                    }.onFailure { message = "Не удалось открыть страницу Termux." }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Открыть Termux в F-Droid")
            }
            Text(
                "Aidroid уже создаёт скрипт автозапуска. Чтобы он срабатывал после перезагрузки телефона, установи Termux:Boot из того же источника и один раз открой его. Termux:API дополнительно помогает удерживать сервер активным во время сна.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/packages/com.termux.boot/")))
                        }.onFailure { message = "Не удалось открыть Termux:Boot." }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) { Text("Termux:Boot") }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/packages/com.termux.api/")))
                        }.onFailure { message = "Не удалось открыть Termux:API." }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) { Text("Termux:API") }
            }
        }
    }
}
