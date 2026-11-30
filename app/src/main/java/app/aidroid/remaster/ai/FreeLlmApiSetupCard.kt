package app.aidroid.remaster.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextOverflow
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
    var diagnostic by remember { mutableStateOf<String?>(null) }
    var fullError by remember { mutableStateOf<String?>(null) }
    var showDiagnostic by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    val installer = remember(context, manager) {
        FreeLlmApiInstaller(context.applicationContext, manager) { progress = it }
    }

    LaunchedEffect(Unit) {
        if (manager.toolCredential("freellmapi_proxy_key").isNullOrBlank()) return@LaunchedEffect
        working = true
        runCatching { installer.ensureRunningIfInstalled() }
            .onSuccess { ready = it }
            .onFailure { error ->
                val detail = error.message ?: "Не удалось восстановить FreeLLMAPI."
                message = detail.lineSequence().firstOrNull().orEmpty()
                fullError = detail
                diagnostic = detail.takeLast(2400)
            }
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
                        diagnostic = null
                        fullError = null
                        showDiagnostic = false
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
                            val detail = error.message ?: "Не удалось настроить FreeLLMAPI."
                            message = detail.lineSequence().firstOrNull().orEmpty()
                            fullError = detail
                diagnostic = detail.takeLast(2400)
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
                Text(
                    progress.orEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.bodySmall,
                    softWrap = true,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            message?.let {
                Text(
                    it,
                    color = if (ready) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    softWrap = true,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            diagnostic?.let { details ->
                OutlinedButton(
                    onClick = { showDiagnostic = !showDiagnostic },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) { Text(if (showDiagnostic) "Скрыть подробности" else "Показать подробности ошибки") }
                if (showDiagnostic) {
                    Text(
                        details,
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(10.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        softWrap = true,
                        maxLines = 14,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val log = fullError ?: details
                            if (clipboard != null) {
                                clipboard.setPrimaryClip(ClipData.newPlainText("Aidroid FreeLLMAPI error", log))
                                Toast.makeText(context, "Полный журнал скопирован", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Не удалось открыть буфер обмена", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Скопировать ошибку") }
                }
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
