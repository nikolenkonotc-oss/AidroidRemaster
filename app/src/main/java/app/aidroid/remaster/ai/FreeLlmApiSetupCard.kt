package app.aidroid.remaster.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import app.aidroid.remaster.GlassPanel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.io.PrintWriter
import java.io.StringWriter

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
    var showRequirements by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    val installer = remember(context, manager) {
        FreeLlmApiInstaller(context.applicationContext, manager) { progress = it }
    }

    fun copyFullError() {
        val copied = runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: error("Буфер обмена недоступен")
            clipboard.setPrimaryClip(
                ClipData.newPlainText("Aidroid FreeLLMAPI error", fullError.orEmpty())
            )
        }.isSuccess
        Toast.makeText(
            context,
            if (copied) "Полный журнал скопирован" else "Не удалось скопировать журнал",
            Toast.LENGTH_SHORT
        ).show()
    }

    LaunchedEffect(Unit) {
        if (manager.toolCredential("freellmapi_proxy_key").isNullOrBlank()) return@LaunchedEffect
        working = true
        runCatching { installer.ensureRunningIfInstalled() }
            .onSuccess { ready = it }
            .onFailure { error ->
                val detail = error.stackTraceText()
                message = error.message?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
                    ?: "Не удалось восстановить FreeLLMAPI."
                fullError = detail
                diagnostic = detail.takeLast(14000)
            }
        working = false
    }

    GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 24) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Text(
                "FREE LLM ROUTER",
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "FreeLLMAPI",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (ready) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.13f),
                        contentColor = MaterialTheme.colorScheme.primary,
                        shape = CircleShape
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("Активен", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Text(
                "Локальный шлюз бесплатных моделей. Aidroid настроит его через Termux и подключит маршрут auto.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 19.sp
            )
            FreeLlmPrimaryAction(
                working = working,
                ready = ready,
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
                                "Подключено моделей: ${result.modelCount}. Источников без ключа: ${result.keylessProviderCount}."
                            } else {
                                "Маршрутизатор подключён. Остальные источники можно добавить в панели FreeLLMAPI."
                            }
                            onConnected()
                        } catch (error: Exception) {
                            val detail = error.stackTraceText()
                            message = error.message?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
                                ?: "Не удалось настроить FreeLLMAPI."
                            fullError = detail
                            diagnostic = detail.takeLast(14000)
                            showDiagnostic = false
                        } finally {
                            working = false
                        }
                    }
                }
            )
            if (working) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        working -> "Настраиваю…"
                        ready -> "Проверить подключение"
                        else -> "Подключить автоматически"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (working) {
                Text(
                    progress.orEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AnimatedVisibility(
                visible = message != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Text(
                    message.orEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    color = if (ready) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AnimatedVisibility(
                visible = diagnostic != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                TextButton(
                    onClick = { showDiagnostic = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Открыть журнал ошибки")
                }
            }
            Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
            FreeLlmRequirementsToggle(
                expanded = showRequirements,
                onClick = { showRequirements = !showRequirements }
            )
            AnimatedVisibility(
                visible = showRequirements,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(
                        "Нужны Termux из F-Droid и системное разрешение RUN_COMMAND. Если мост заблокирован, включи allow-external-apps=true в ~/.termux/termux.properties.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 18.sp
                    )
                    SetupLinkButton(
                        label = "Termux · F-Droid",
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/packages/com.termux/")))
                        }.onFailure { message = "Не удалось открыть страницу Termux." }
                    }
                    Text(
                        "Для запуска после перезагрузки нужен Termux:Boot. Termux:API необязателен.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SetupLinkButton(
                            label = "Termux:Boot",
                            modifier = Modifier.weight(1f)
                        ) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/packages/com.termux.boot/")))
                            }.onFailure { message = "Не удалось открыть Termux:Boot." }
                        }
                        SetupLinkButton(
                            label = "Termux:API",
                            modifier = Modifier.weight(1f)
                        ) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/packages/com.termux.api/")))
                            }.onFailure { message = "Не удалось открыть Termux:API." }
                        }
                    }
                }
            }
        }
    }

    if (showDiagnostic) {
        val fullLog = fullError ?: diagnostic.orEmpty()
        AlertDialog(
            onDismissRequest = { showDiagnostic = false },
            title = {
                Text("Журнал ошибки", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(
                        "Полная диагностика FreeLLMAPI. Текст можно выделить или скопировать целиком.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (fullLog.length > diagnostic.orEmpty().length) {
                        Text(
                            "В окне показан последний фрагмент; кнопка копирования сохраняет полный журнал.",
                            color = MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = 100.dp, max = 340.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f))
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        SelectionContainer {
                            Text(
                                diagnostic ?: fullLog,
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 17.sp
                                ),
                                softWrap = true
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = ::copyFullError) {
                    Text("Копировать полный лог")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiagnostic = false }) {
                    Text("Закрыть")
                }
            }
        )
    }
}


@Composable
private fun FreeLlmPrimaryAction(
    working: Boolean,
    ready: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Surface(
        onClick = onClick,
        enabled = !working,
        modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp),
        shape = RoundedCornerShape(19.dp),
        color = colors.primary,
        contentColor = colors.onPrimary,
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.72f)),
        tonalElevation = 0.dp,
        shadowElevation = if (working) 0.dp else 5.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = RoundedCornerShape(14.dp),
                color = colors.onPrimary.copy(alpha = 0.14f),
                contentColor = colors.onPrimary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (working) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = colors.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            if (ready) Icons.Filled.Refresh else Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    when {
                        working -> "Настраиваю FreeLLMAPI…"
                        ready -> "Проверить подключение"
                        else -> "Подключить автоматически"
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    when {
                        working -> "Подготовка шлюза через Termux"
                        ready -> "Проверить доступность маршрутизатора"
                        else -> "Установить шлюз и подключить модели"
                    },
                    fontSize = 11.sp,
                    color = colors.onPrimary.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!working) {
                Icon(
                    Icons.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun FreeLlmRequirementsToggle(
    expanded: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "freellmapi-requirements-arrow"
    )

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(17.dp),
        color = colors.surfaceVariant.copy(alpha = 0.28f),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.18f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Surface(
                modifier = Modifier.size(37.dp),
                shape = RoundedCornerShape(12.dp),
                color = colors.primary.copy(alpha = 0.11f),
                contentColor = colors.primary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(19.dp))
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    "Требования и автозапуск",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Termux · разрешения · запуск после перезагрузки",
                    color = colors.onSurfaceVariant,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Свернуть" else "Развернуть",
                modifier = Modifier.graphicsLayer { rotationZ = arrowRotation },
                tint = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SetupLinkButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 46.dp),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceVariant.copy(alpha = 0.34f),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.19f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                label,
                modifier = Modifier.weight(1f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                Icons.Filled.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = colors.primary
            )
        }
    }
}

private fun Throwable.stackTraceText(): String {
    val writer = StringWriter()
    PrintWriter(writer).use { output -> printStackTrace(output) }
    return writer.toString().ifBlank { message ?: javaClass.name }
}
