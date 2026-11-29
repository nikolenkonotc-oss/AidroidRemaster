package app.aidroid.remaster.ui.modern

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.aidroid.remaster.data.local.ChatEntity

@Composable
fun ModernChatListScreen(
    isRussian: Boolean,
    activeChats: List<ChatEntity>,
    archivedChats: List<ChatEntity>,
    loading: Boolean,
    archived: Boolean,
    creatingChat: Boolean,
    creationError: String?,
    onToggleArchived: (Boolean) -> Unit,
    onCreate: () -> Unit,
    onOpen: (Long) -> Unit,
    onRename: (ChatEntity, String) -> Unit,
    onPin: (ChatEntity) -> Unit,
    onArchive: (ChatEntity) -> Unit,
    onDelete: (ChatEntity) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<ChatEntity?>(null) }
    var renameValue by rememberSaveable { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ChatEntity?>(null) }
    val source = if (archived) archivedChats else activeChats
    val filtered = source.filter { it.title.contains(query, ignoreCase = true) }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (archived) { if (isRussian) "Архив" else "Archive" } else { if (isRussian) "Твои диалоги" else "Your conversations" },
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (isRussian) "${filtered.size} диалогов" else "${filtered.size} conversations",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)))
                    .clickable(enabled = !creatingChat, onClick = onCreate),
                contentAlignment = Alignment.Center
            ) {
                if (creatingChat) {
                    CircularProgressIndicator(Modifier.size(21.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Add, contentDescription = if (isRussian) "Новый чат" else "New chat", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(25.dp))
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            placeholder = { Text(if (isRussian) "Найти диалог" else "Search conversations") },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.38f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.24f),
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                cursorColor = MaterialTheme.colorScheme.primary
            )
        )

        Row(
            Modifier.fillMaxWidth().height(42.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            ChatFilterTab(
                text = if (isRussian) "Все чаты" else "All chats",
                icon = Icons.Filled.Forum,
                selected = !archived,
                onClick = { onToggleArchived(false) }
            )
            ChatFilterTab(
                text = if (isRussian) "Архив" else "Archive",
                icon = Icons.Filled.Archive,
                selected = archived,
                onClick = { onToggleArchived(true) }
            )
            Spacer(Modifier.weight(1f))
        }

        if (!creationError.isNullOrBlank()) {
            Text(creationError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        if (loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else if (filtered.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.size(70.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.ChatBubbleOutline, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                    }
                    Text(
                        if (query.isNotBlank()) {
                            if (isRussian) "Ничего не найдено" else "No results"
                        } else if (archived) {
                            if (isRussian) "Архив пока пуст" else "Archive is empty"
                        } else {
                            if (isRussian) "Здесь пока пусто" else "Nothing here yet"
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (isRussian) "Создай новый диалог — история сохранится на устройстве." else "Start a conversation. Its history will stay on your device.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 20.dp)
            ) {
                items(filtered, key = { it.id }) { chat ->
                    ModernChatRow(
                        chat = chat,
                        isRussian = isRussian,
                        onOpen = { onOpen(chat.id) },
                        onRename = {
                            renameTarget = chat
                            renameValue = chat.title
                        },
                        onPin = { onPin(chat) },
                        onArchive = { onArchive(chat) },
                        onDelete = { deleteTarget = chat }
                    )
                }
            }
        }
    }

    renameTarget?.let { chat ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(if (isRussian) "Переименовать диалог" else "Rename conversation") },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it.take(80) },
                    singleLine = true,
                    label = { Text(if (isRussian) "Название" else "Title") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    val clean = renameValue.trim()
                    if (clean.isNotEmpty()) onRename(chat, clean)
                    renameTarget = null
                }, enabled = renameValue.isNotBlank()) {
                    Text(if (isRussian) "Сохранить" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(if (isRussian) "Отмена" else "Cancel")
                }
            },
            shape = RoundedCornerShape(25.dp)
        )
    }

    deleteTarget?.let { chat ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(if (isRussian) "Удалить диалог?" else "Delete conversation?") },
            text = { Text(if (isRussian) "«${chat.title}» будет удалён из локальной истории." else "“${chat.title}” will be removed from local history.") },
            confirmButton = {
                Button(onClick = { onDelete(chat); deleteTarget = null }) {
                    Text(if (isRussian) "Удалить" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(if (isRussian) "Отмена" else "Cancel")
                }
            },
            shape = RoundedCornerShape(25.dp)
        )
    }
}

@Composable
private fun ChatFilterTab(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tint by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(170),
        label = "chat-filter-color"
    )
    Column(
        Modifier.clickable(onClick = onClick).padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
            Text(text, color = tint, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
        }
        Box(
            Modifier.width(if (selected) 26.dp else 5.dp).height(2.dp)
                .clip(CircleShape).background(if (selected) tint else androidx.compose.ui.graphics.Color.Transparent)
        )
    }
}

@Composable
private fun ModernChatRow(
    chat: ChatEntity,
    isRussian: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onPin: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    ModernSurface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        cornerRadius = 21,
        shadowElevation = 4.dp
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 5.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(43.dp).clip(RoundedCornerShape(15.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.ChatBubbleOutline, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(chat.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (chat.isPinned) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Filled.PushPin, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(13.dp))
                    }
                }
                Text(
                    if (isRussian) {
                        (if (chat.isArchived) "В архиве" else "На устройстве") + " · " + android.text.format.DateFormat.format("dd.MM · HH:mm", chat.updatedAt)
                    } else {
                        (if (chat.isArchived) "Archived" else "On device") + " · " + android.text.format.DateFormat.format("dd.MM · HH:mm", chat.updatedAt)
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = if (isRussian) "Меню чата" else "Conversation menu", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(if (isRussian) "Переименовать" else "Rename") },
                        leadingIcon = { Icon(Icons.Filled.Edit, null) },
                        onClick = { menuExpanded = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text(if (chat.isPinned) { if (isRussian) "Открепить" else "Unpin" } else { if (isRussian) "Закрепить" else "Pin" }) },
                        leadingIcon = { Icon(Icons.Filled.PushPin, null) },
                        onClick = { menuExpanded = false; onPin() }
                    )
                    DropdownMenuItem(
                        text = { Text(if (chat.isArchived) { if (isRussian) "Вернуть из архива" else "Restore" } else { if (isRussian) "Архивировать" else "Archive" }) },
                        leadingIcon = { Icon(Icons.Filled.Archive, null) },
                        onClick = { menuExpanded = false; onArchive() }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isRussian) "Удалить" else "Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}
