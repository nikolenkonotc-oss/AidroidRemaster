package app.aidroid.remaster.ui.modern

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.aidroid.remaster.ai.ProviderManager

@Composable
fun ModernHomeDashboard(
    providerManager: ProviderManager,
    isRussian: Boolean,
    onOpenChats: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenAgent: () -> Unit
) {
    val providers = providerManager.providers()
    val activeProvider = providerManager.activeProvider()
    val dark = MaterialTheme.colorScheme.background.red < 0.2f

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 19.dp, end = 19.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    if (isRussian) "ТВОЁ ПРОСТРАНСТВО" else "YOUR PERSONAL SPACE",
                    color = MaterialTheme.colorScheme.secondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.0.sp
                )
                Text(
                    if (isRussian) "AI под твоим контролем." else "AI on your terms.",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 29.sp,
                    lineHeight = 35.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (isRussian) "Чаты, модели и инструменты — в одном месте." else "Chats, models and tools, all in one place.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        item {
            ModernSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 31,
                highlighted = true,
                shadowElevation = 18.dp
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(17.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(9.dp).clip(CircleShape)
                                .background(if (activeProvider != null) Color(0xFF65DCC2) else Color(0xFFE7AD6B))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (activeProvider != null) {
                                if (isRussian) "АКТИВНОЕ ПОДКЛЮЧЕНИЕ" else "ACTIVE CONNECTION"
                            } else {
                                if (isRussian) "НЕТ АКТИВНОЙ МОДЕЛИ" else "NO ACTIVE MODEL"
                            },
                            color = MaterialTheme.colorScheme.secondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.35.sp
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (isRussian) "${providers.size} подключ." else "${providers.size} connected",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                activeProvider?.name ?: if (isRussian) "Подключи свою модель" else "Connect your model",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 24.sp,
                                lineHeight = 29.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                activeProvider?.let {
                                    if (isRussian) "Модель: ${it.model}" else "Model: ${it.model}"
                                } ?: if (isRussian) {
                                    "Выбери провайдера и точный ID модели. Никакой обязательной AI-службы."
                                } else {
                                    "Choose a provider and exact model ID. No mandatory AI service."
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Box(
                            Modifier.size(76.dp).clip(RoundedCornerShape(25.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            if (dark) Color(0xFF8063CE) else Color(0xFF9276DB),
                                            if (dark) Color(0xFF254E65) else Color(0xFF75B9C2)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(40.dp))
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable { if (activeProvider == null) onOpenModels() else onOpenChats() }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (activeProvider == null) {
                                if (isRussian) "Настроить модель" else "Set up a model"
                            } else {
                                if (isRussian) "Перейти к диалогам" else "Open conversations"
                            },
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
        item {
            Text(
                if (isRussian) "БЫСТРЫЙ ДОСТУП" else "QUICK ACCESS",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                HomeShortcut(
                    icon = Icons.Filled.ChatBubbleOutline,
                    title = if (isRussian) "Мои чаты" else "My chats",
                    subtitle = if (isRussian) "История и отдельные диалоги" else "History and separate conversations",
                    onClick = onOpenChats
                )
                HomeShortcut(
                    icon = Icons.Filled.Storage,
                    title = if (isRussian) "Модели и подключения" else "Models and connections",
                    subtitle = if (isRussian) "Провайдеры, endpoints и модели" else "Providers, endpoints and models",
                    onClick = onOpenModels
                )
                HomeShortcut(
                    icon = Icons.Filled.Hub,
                    title = if (isRussian) "Рабочее пространство агента" else "Agent workspace",
                    subtitle = if (isRussian) "Инструменты и разрешения" else "Tools and permissions",
                    onClick = onOpenAgent
                )
            }
        }
        item {
            ModernSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 23, shadowElevation = 4.dp) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Filled.Security, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(24.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(if (isRussian) "Приватность прежде всего" else "Privacy by design", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (isRussian) "Локальные чаты и вложения остаются на устройстве. Сетевые действия и управление устройством подчиняются разрешениям." else "Local chats and attachments stay on-device. Network and device actions remain permission-controlled.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Icon(Icons.Filled.Devices, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun HomeShortcut(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    ModernSurface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        cornerRadius = 22,
        shadowElevation = 5.dp
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Box(
                Modifier.size(43.dp).clip(RoundedCornerShape(15.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
