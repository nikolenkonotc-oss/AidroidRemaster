package app.aidroid.remaster

import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.app.Activity
import android.content.ContextWrapper
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import app.aidroid.remaster.ai.AgentRunner
import app.aidroid.remaster.ai.TermuxCommandTools
import app.aidroid.remaster.ai.AgentActionType
import app.aidroid.remaster.ai.AgentExternalAction
import app.aidroid.remaster.ai.AgentWorkspaceScreen
import app.aidroid.remaster.ai.ProviderManager
import app.aidroid.remaster.ai.ProviderModelsScreen
import app.aidroid.remaster.data.ChatRepository
import app.aidroid.remaster.data.AccountProfile
import app.aidroid.remaster.data.AccountProfileStore
import app.aidroid.remaster.auth.GoogleAuthClient
import app.aidroid.remaster.sync.FirebaseCloudSync
import app.aidroid.remaster.data.attachments.AttachmentJson
import app.aidroid.remaster.data.attachments.AttachmentStorage
import app.aidroid.remaster.data.attachments.StoredAttachment
import app.aidroid.remaster.data.local.AidroidDatabase
import app.aidroid.remaster.data.local.ChatEntity
import app.aidroid.remaster.data.local.MessageEntity
import app.aidroid.remaster.ui.fixedDimensionScale
import app.aidroid.remaster.ui.MarkdownMessageBlock
import app.aidroid.remaster.ui.parseMarkdownMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.launch
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.GlassOptics
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.GlassReducedMotionPolicy
import dev.chrisbanes.haze.glass.GlassTransformPivot
import dev.chrisbanes.haze.glass.GlassTransformTarget
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

private const val MESSAGE_PRESS_SHRINK_DP = 3f

private val Violet = Color(0xFF9270F5)
private val VioletBright = Color(0xFFB69AFF)
private val Cyan = Color(0xFF77DCEB)

private val LocalAuroraMotionState = staticCompositionLocalOf<State<Float>> {
    mutableFloatStateOf(0f)
}
private val LocalAuroraHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * A layered pearl rim: a diffused halo plus a narrow moving specular highlight.
 * Reads the shared animation only during draw, not during composition.
 */
private fun Modifier.auroraEdgeStroke(
    motion: State<Float>,
    cornerRadius: androidx.compose.ui.unit.Dp,
    dark: Boolean,
    primary: Color,
    secondary: Color,
    strokeWidth: androidx.compose.ui.unit.Dp = 1.2.dp,
    intensity: Float = 1f
): Modifier = drawWithCache {
    val radiusPx = cornerRadius.toPx()
    val strokePx = strokeWidth.toPx()
    onDrawWithContent {
        drawContent()
        val phase = motion.value.coerceIn(0f, 1f)
        val travel = size.width.coerceAtLeast(size.height).coerceAtLeast(1f) * 1.55f
        val startX = -travel * 0.56f + travel * 1.12f * phase
        val pearl = if (dark) 0.78f else 0.92f
        val colors = listOf(
            Color.White.copy(alpha = pearl * 0.34f * intensity),
            primary.copy(alpha = 0.42f * intensity),
            Color.White.copy(alpha = pearl * 0.92f * intensity),
            secondary.copy(alpha = 0.38f * intensity),
            Color.White.copy(alpha = pearl * 0.58f * intensity)
        )
        val sweep = Brush.linearGradient(
            colors = colors,
            start = Offset(startX, 0f),
            end = Offset(startX + travel, size.height)
        )
        val rectSize = Size(
            (size.width - strokePx).coerceAtLeast(0f),
            (size.height - strokePx).coerceAtLeast(0f)
        )
        val rectOrigin = Offset(strokePx / 2f, strokePx / 2f)
        val radius = CornerRadius((radiusPx - strokePx / 2f).coerceAtLeast(0f))

        // Soft bloom beneath the crisp contour.
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = colors.map { it.copy(alpha = it.alpha * 0.20f) },
                start = Offset(startX, 0f),
                end = Offset(startX + travel, size.height)
            ),
            topLeft = rectOrigin,
            size = rectSize,
            cornerRadius = radius,
            style = Stroke(width = strokePx * 4.2f)
        )
        drawRoundRect(
            brush = sweep,
            topLeft = rectOrigin,
            size = rectSize,
            cornerRadius = radius,
            style = Stroke(width = strokePx)
        )
        // Stationary glass catchlight across the upper arc.
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(
                    Color.White.copy(alpha = if (dark) 0.28f else 0.44f),
                    Color.White.copy(alpha = if (dark) 0.08f else 0.16f),
                    Color.Transparent
                )
            ),
            topLeft = rectOrigin,
            size = rectSize,
            cornerRadius = radius,
            style = Stroke(width = strokePx * 0.55f)
        )
    }
}
private enum class UiLanguage {
    RU, EN;
    fun text(ru: String, en: String): String = if (this == RU) ru else en
}

enum class Screen(val label: String) {
    HOME("Главная"), CHAT("Чаты"), AGENT("Агент"), MODELS("Модели"), SETTINGS("Настройки")
}

private fun Screen.localizedLabel(language: UiLanguage): String = when (this) {
    Screen.HOME -> language.text("Главная", "Home")
    Screen.CHAT -> language.text("Чаты", "Chats")
    Screen.AGENT -> language.text("Агент", "Agent")
    Screen.MODELS -> language.text("Модели", "Models")
    Screen.SETTINGS -> language.text("Настройки", "Settings")
}

private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE messages ADD COLUMN attachmentsJson TEXT NOT NULL DEFAULT '[]'")
    }
}

private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE chats ADD COLUMN syncId TEXT NOT NULL DEFAULT ''")
        database.execSQL("ALTER TABLE chats ADD COLUMN deletedAt INTEGER")
        database.execSQL("UPDATE chats SET syncId = 'legacy-chat-' || id WHERE syncId = ''")
        database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_chats_syncId ON chats(syncId)")

        database.execSQL("ALTER TABLE messages ADD COLUMN syncId TEXT NOT NULL DEFAULT ''")
        database.execSQL("ALTER TABLE messages ADD COLUMN deletedAt INTEGER")
        database.execSQL("UPDATE messages SET syncId = 'legacy-message-' || id WHERE syncId = ''")
        database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_messages_syncId ON messages(syncId)")
    }
}

private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("CREATE INDEX IF NOT EXISTS index_chats_deletedAt_isArchived_updatedAt ON chats(deletedAt, isArchived, updatedAt)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_messages_chatId_deletedAt_createdAt ON messages(chatId, deletedAt, createdAt)")
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var database: AidroidDatabase
    private lateinit var repository: ChatRepository
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        database = Room.databaseBuilder(
            applicationContext,
            AidroidDatabase::class.java,
            "aidroid-remaster.db"
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
        val attachmentStorage = AttachmentStorage(applicationContext)
        val cloudSync = FirebaseCloudSync(applicationContext)
        repository = ChatRepository(database.chatDao(), attachmentStorage, cloudSync)
        val providerManager = ProviderManager(applicationContext)
        val agentRunner = AgentRunner(applicationContext, providerManager, database.chatDao(), repository, attachmentStorage)
        setContent { AidroidApp(repository, cloudSync, providerManager, agentRunner, lifecycleScope) }
    }

    override fun onDestroy() {
        if (::repository.isInitialized) repository.close()
        if (::database.isInitialized) database.close()
        super.onDestroy()
    }
}

@Composable
private fun AidroidApp(
    repository: ChatRepository,
    cloudSync: FirebaseCloudSync,
    providerManager: ProviderManager,
    agentRunner: AgentRunner,
    agentTaskScope: CoroutineScope
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val hazeState = rememberHazeState()
    val auroraTransition = rememberInfiniteTransition(label = "aidroid-ambient-motion")
    val auroraMotion = auroraTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 32000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aidroid-ambient-progress"
    )

    // Termux requests RUN_COMMAND from the tool coroutine. Keep the system
    // permission launcher at the app root so navigation cannot dispose it.
    var pendingTermuxPermissionRequest by remember {
        mutableStateOf<CompletableDeferred<Boolean>?>(null)
    }
    val termuxPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        pendingTermuxPermissionRequest?.complete(granted)
        pendingTermuxPermissionRequest = null
    }
    val termuxPermissionRequest by TermuxCommandTools.permissionRequest.collectAsState()
    LaunchedEffect(termuxPermissionRequest) {
        val request = termuxPermissionRequest ?: return@LaunchedEffect
        if (request.isCompleted) return@LaunchedEffect

        val alreadyGranted = ContextCompat.checkSelfPermission(
            context,
            TermuxCommandTools.RUN_COMMAND_PERMISSION
        ) == PackageManager.PERMISSION_GRANTED

        if (alreadyGranted) {
            request.complete(true)
        } else {
            pendingTermuxPermissionRequest = request
            termuxPermissionLauncher.launch(TermuxCommandTools.RUN_COMMAND_PERMISSION)
        }
    }

    val themePreferences = remember(context) {
        context.getSharedPreferences("aidroid_remaster_preferences", Context.MODE_PRIVATE)
    }
    var darkTheme by rememberSaveable {
        mutableStateOf(themePreferences.getBoolean("dark_theme", true))
    }
    var uiLanguage by rememberSaveable {
        mutableStateOf(if (themePreferences.getString("ui_language", "ru") == "en") UiLanguage.EN else UiLanguage.RU)
    }
    LaunchedEffect(darkTheme, themePreferences) {
        themePreferences.edit().putBoolean("dark_theme", darkTheme).apply()
    }
    LaunchedEffect(uiLanguage, themePreferences) {
        themePreferences.edit().putString("ui_language", if (uiLanguage == UiLanguage.EN) "en" else "ru").apply()
    }
    val accountStore = remember(context) { AccountProfileStore(context) }
    val googleAuthClient = remember(context) { GoogleAuthClient(context) }
    val coroutineScope = rememberCoroutineScope()
    var accountProfile by remember { mutableStateOf(accountStore.load()) }
    var cloudProfileReady by remember { mutableStateOf(false) }
    var cloudProfileWritesEnabled by remember { mutableStateOf(false) }
    var syncLoading by rememberSaveable { mutableStateOf(false) }
    var syncStatus by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        if (cloudSync.isSignedIn) {
            try {
                cloudSync.loadProfile()?.let { remote ->
                    accountProfile = remote.copy(
                        accountType = "google",
                        email = remote.email.ifBlank { accountProfile.email }
                    )
                }
                repository.syncNow()
                cloudProfileWritesEnabled = true
            } catch (error: Exception) {
                // Do not overwrite cloud data with a stale local snapshot while offline.
                syncStatus = "Не удалось получить облачные данные: ${error.message ?: "ошибка"}. Автосохранение в облако приостановлено."
            }
        } else {
            cloudProfileWritesEnabled = true
        }
        cloudProfileReady = true
    }
    LaunchedEffect(accountProfile, cloudProfileReady, cloudProfileWritesEnabled) {
        accountStore.save(accountProfile)
        if (cloudProfileReady && cloudProfileWritesEnabled && accountProfile.accountType == "google" && cloudSync.isSignedIn) {
            delay(700)
            try {
                val synced = cloudSync.syncProfile(accountProfile)
                if (synced != accountProfile) accountProfile = synced
            } catch (error: Exception) {
                syncStatus = "Профиль сохранён локально. Синхронизация: ${error.message ?: "ошибка"}"
            }
        }
    }
    var accountPageOpen by rememberSaveable { mutableStateOf(false) }
    var googleSignInLoading by rememberSaveable { mutableStateOf(false) }
    var accountError by rememberSaveable { mutableStateOf<String?>(null) }

    var selectedScreen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var selectedChatId by rememberSaveable { mutableStateOf<Long?>(null) }
    BackHandler(enabled = accountPageOpen || selectedChatId != null || selectedScreen != Screen.HOME) {
        if (accountPageOpen) {
            accountPageOpen = false
            accountError = null
        } else if (selectedScreen == Screen.CHAT && selectedChatId != null) {
            selectedChatId = null
        } else {
            selectedChatId = null
            selectedScreen = Screen.HOME
        }
    }
    val chatLists by produceState<Pair<List<ChatEntity>, List<ChatEntity>>?>(
        initialValue = null,
        key1 = repository
    ) {
        combine(repository.activeChats(), repository.archivedChats()) { active, archived ->
            active to archived
        }.collect { value = it }
    }

    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = Color(0xFFD4C0FF),
            onPrimary = Color(0xFF21183C),
            secondary = Color(0xFF79F0E6),
            background = Color(0xFF06050D),
            surface = Color(0xFF13111F),
            surfaceVariant = Color(0xFF211D32),
            onBackground = Color(0xFFF7F8FF),
            onSurface = Color(0xFFF7F8FF),
            onSurfaceVariant = Color(0xFFB9C1D3),
            primaryContainer = Color(0xFF393653),
            onPrimaryContainer = Color(0xFFF0EBFF)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF6554C8),
            onPrimary = Color.White,
            secondary = Color(0xFF397E91),
            background = Color(0xFF9DAAC0),
            surface = Color(0xFFE7ECF6),
            surfaceVariant = Color(0xFFD1DAEA),
            onBackground = Color(0xFF1D2434),
            onSurface = Color(0xFF202638),
            onSurfaceVariant = Color(0xFF4C566B),
            outline = Color(0xFF65718A),
            outlineVariant = Color(0xFFC6D0E2),
            primaryContainer = Color(0xFFE8E5FC),
            onPrimaryContainer = Color(0xFF2B245A),
            errorContainer = Color(0xFFFFE8EC),
            onErrorContainer = Color(0xFF5A1728)
        )
    }

    MaterialTheme(colorScheme = scheme) {
        SideEffect {
            val window = context.findActivity()?.window
            if (window != null) {
                window.statusBarColor = scheme.background.toArgb()
                window.navigationBarColor = scheme.background.toArgb()
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
        CompositionLocalProvider(
            LocalAuroraMotionState provides auroraMotion,
            LocalAuroraHazeState provides hazeState
        ) {
            Box(Modifier.fillMaxSize().background(scheme.background)) {
            AuroraBackdrop(darkTheme, hazeState)
            val pendingAction by agentRunner.pendingAction.collectAsState()
            Scaffold(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                topBar = {
                    AidroidTopBar(
                        selectedScreen = selectedScreen,
                        hazeState = hazeState,
                        language = uiLanguage,
                        onLanguageChange = { uiLanguage = it }
                    )
                },
                bottomBar = {
                    AidroidBottomBar(
                        selectedScreen = selectedScreen,
                        hazeState = hazeState,
                        language = uiLanguage,
                        onSelect = { selectedScreen = it }
                    )
                }
            ) { padding ->
                Box(
                    Modifier.fillMaxSize()
                        .padding(padding)
                        // Keep the scrolling page strictly inside Scaffold's
                        // measured content viewport. In particular, animated
                        // page transitions must never paint beneath the floating dock.
                        .clipToBounds()
                        // Register live page content as a backdrop source. The
                        // floating glass dock can now blur cards and text while
                        // the page scrolls, instead of only tinting Aurora.
                        .hazeSource(hazeState)
                ) {
                    AnimatedContent(
                        targetState = selectedScreen,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = {
                            val movingForward = targetState.ordinal >= initialState.ordinal
                            val enterOffset: (Int) -> Int = { width ->
                                if (movingForward) width / 34 else -width / 34
                            }
                            val exitOffset: (Int) -> Int = { width ->
                                if (movingForward) -width / 46 else width / 46
                            }
                            (
                                fadeIn(tween(190, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(
                                        initialOffsetX = enterOffset,
                                        animationSpec = tween(225, easing = FastOutSlowInEasing)
                                    ) +
                                    scaleIn(
                                        initialScale = 0.986f,
                                        animationSpec = tween(225, easing = FastOutSlowInEasing)
                                    )
                            ).togetherWith(
                                fadeOut(tween(145, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(
                                        targetOffsetX = exitOffset,
                                        animationSpec = tween(185, easing = FastOutSlowInEasing)
                                    ) +
                                    scaleOut(
                                        targetScale = 0.994f,
                                        animationSpec = tween(185, easing = FastOutSlowInEasing)
                                    )
                            ).using(SizeTransform(clip = true))
                        },
                        label = "main-screen-transition"
                    ) { screen ->
                        when (screen) {
                        Screen.HOME -> HomeScreen(
                            language = uiLanguage,
                            providerManager = providerManager,
                            onOpenChats = { selectedScreen = Screen.CHAT; selectedChatId = null },
                            onOpenModels = { selectedScreen = Screen.MODELS }
                        )
                        Screen.CHAT -> ChatWorkspace(
                            language = uiLanguage,
                            repository = repository,
                            agentRunner = agentRunner,
                            agentTaskScope = agentTaskScope,
                            chatLists = chatLists,
                            selectedChatId = selectedChatId,
                            onSelectChat = { selectedChatId = it },
                            onBackToChats = { selectedChatId = null }
                        )
                        Screen.AGENT -> AgentWorkspaceScreen(providerManager)
                        Screen.MODELS -> ProviderModelsScreen(providerManager)
                        Screen.SETTINGS -> {
                            AnimatedContent(
                                targetState = accountPageOpen,
                                transitionSpec = {
                                    if (targetState) {
                                        (slideInHorizontally(
                                            initialOffsetX = { fullWidth -> fullWidth / 32 },
                                            animationSpec = tween(270, easing = FastOutSlowInEasing)
                                        ) + fadeIn(tween(210, easing = FastOutSlowInEasing)))
                                            .togetherWith(
                                                slideOutHorizontally(
                                                    targetOffsetX = { fullWidth -> -fullWidth / 38 },
                                                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                                                ) + fadeOut(tween(150, easing = FastOutSlowInEasing))
                                            )
                                    } else {
                                        (slideInHorizontally(
                                            initialOffsetX = { fullWidth -> -fullWidth / 38 },
                                            animationSpec = tween(270, easing = FastOutSlowInEasing)
                                        ) + fadeIn(tween(210, easing = FastOutSlowInEasing)))
                                            .togetherWith(
                                                slideOutHorizontally(
                                                    targetOffsetX = { fullWidth -> fullWidth / 32 },
                                                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                                                ) + fadeOut(tween(150, easing = FastOutSlowInEasing))
                                            )
                                    }
                                },
                                label = "settings-account-navigation"
                            ) { showAccountPage ->
                                if (showAccountPage) {
                                    AccountScreen(
                                        profile = accountProfile,
                                        googleLoading = googleSignInLoading,
                                        googleReady = googleAuthClient.isConfigured && cloudSync.isConfigured,
                                        syncLoading = syncLoading,
                                        syncStatus = syncStatus,
                                        errorMessage = accountError,
                                        onSyncNow = {
                                            coroutineScope.launch {
                                                syncLoading = true
                                                syncStatus = null
                                                try {
                                                    accountProfile = cloudSync.syncProfile(accountProfile)
                                                    repository.syncNow()
                                                    syncStatus = "Синхронизация завершена"
                                                } catch (error: Exception) {
                                                    syncStatus = error.message ?: "Не удалось синхронизировать данные."
                                                } finally {
                                                    syncLoading = false
                                                }
                                            }
                                        },
                                        onBack = {
                                            accountPageOpen = false
                                            accountError = null
                                        },
                                        onProfileChange = { accountProfile = it },
                                        onLocalContinue = {
                                            accountProfile = accountProfile.copy(
                                                accountType = "local",
                                                displayName = accountProfile.displayName.ifBlank { "Пользователь" },
                                                username = accountProfile.username.ifBlank { "user" }
                                            )
                                            accountError = null
                                            syncStatus = null
                                        },
                                        onGoogleSignIn = {
                                            val activity = context.findActivity()
                                            if (activity == null) {
                                                accountError = "Не удалось открыть окно входа. Перезапусти приложение и попробуй снова."
                                            } else {
                                                coroutineScope.launch {
                                                    googleSignInLoading = true
                                                    accountError = null
                                                    try {
                                                        val google = googleAuthClient.signIn(activity)
                                                        val cloudAccount = cloudSync.signInWithGoogle(google.idToken)
                                                        val remoteProfile = cloudSync.loadProfile()
                                                        val signedInProfile = remoteProfile?.copy(
                                                            accountType = "google",
                                                            email = cloudAccount.email.ifBlank { google.email },
                                                            googlePhotoUrl = cloudAccount.photoUrl ?: google.photoUrl.orEmpty()
                                                        ) ?: accountProfile.copy(
                                                            accountType = "google",
                                                            displayName = accountProfile.displayName.ifBlank { google.displayName },
                                                            username = accountProfile.username.ifBlank {
                                                                google.email.substringBefore("@").replace(Regex("[^A-Za-z0-9_]"), "")
                                                            },
                                                            email = cloudAccount.email.ifBlank { google.email },
                                                            googlePhotoUrl = cloudAccount.photoUrl ?: google.photoUrl.orEmpty()
                                                        )
                                                        cloudProfileWritesEnabled = true
                                                        accountProfile = cloudSync.syncProfile(signedInProfile)
                                                        repository.syncNow()
                                                        syncStatus = "Google подключён · синхронизация завершена"
                                                    } catch (cancelled: CancellationException) {
                                                        throw cancelled
                                                    } catch (error: Exception) {
                                                        accountError = error.message ?: "Не удалось выполнить вход через Google."
                                                    } finally {
                                                        googleSignInLoading = false
                                                    }
                                                }
                                            }
                                        },
                                        onSignOut = {
                                            coroutineScope.launch {
                                                if (accountProfile.accountType == "google") {
                                                    cloudSync.signOut()
                                                    try {
                                                        googleAuthClient.signOut()
                                                    } catch (error: Exception) {
                                                        accountError = "Не удалось очистить выбор Google: ${error.message ?: "ошибка"}"
                                                    }
                                                }
                                                accountStore.clear()
                                                accountProfile = AccountProfile()
                                                syncStatus = null
                                                accountError = null
                                            }
                                        }
                                    )
                                } else {
                                    SettingsScreen(
                                        darkTheme = darkTheme,
                                        onThemeChange = { darkTheme = it },
                                        profile = accountProfile,
                                        onOpenAccount = {
                                            accountError = null
                                            accountPageOpen = true
                                        }
                                    )
                                }
                            }
                        }
                        }
                    }
                }
            }
            pendingAction?.let { action ->
                AgentActionApprovalDialog(
                    action = action,
                    onDismiss = { agentRunner.resolveAction(action.id, approved = false) },
                    onConfirm = { agentRunner.resolveAction(action.id, approved = true) }
                )
            }
            }
        }
    }
}

@Composable
private fun AgentActionApprovalDialog(
    action: AgentExternalAction,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val confirmLabel = when (action.type) {
        AgentActionType.CODE_EXECUTION -> "Запустить код"
        AgentActionType.ANDROID_CONTROL -> "Разрешить действие"
        AgentActionType.FILE_OPERATION -> "Выполнить операцию"
        AgentActionType.TERMUX_COMMAND -> "Запустить в Termux"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(action.title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                when (action.type) {
                    AgentActionType.CODE_EXECUTION -> {
                        Text("Язык: ${action.subject.uppercase(Locale.getDefault())}")
                        Text("Код будет отправлен только на настроенный сервер Piston после твоего подтверждения.")
                        SelectionContainer {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    action.body,
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                )
                            }
                        }
                    }
                    AgentActionType.ANDROID_CONTROL -> {
                        val explanation = when (action.subject) {
                            "open_settings" -> "Aidroid откроет выбранный системный раздел настроек Android. Дальнейшие изменения параметров ты выполняешь самостоятельно."
                            "set_media_volume" -> "Aidroid установит громкость мультимедиа примерно на ${action.body}%. Звонки и будильники не затрагиваются."
                            else -> "Aidroid выполнит локальное действие на устройстве."
                        }
                        Text(explanation)
                    }
                    AgentActionType.FILE_OPERATION -> {
                        Text("Операция ограничена разрешённой файловой областью. Перезапись существующих файлов, рекурсивное удаление папок и выход за корень накопителя или выбранной папки запрещены.")
                        Text(
                            action.body,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                        )
                    }
                    AgentActionType.TERMUX_COMMAND -> {
                        val rootExplanation = when (action.subject) {
                            "root" -> "Команда будет выполнена через Bash Termux с su. Это сработает только если устройство уже рутировано и настроен root-менеджер; он может показать отдельный запрос. Aidroid передаёт ровно ту команду, которую ты видишь ниже."
                            "adb" -> "Команда будет выполнена через Bash Termux с adb. Нужен android-tools и действующее ADB-подключение. Команда и результат будут показаны в этом чате."
                            else -> "Команда будет выполнена через Bash внутри Termux. Если она изменяет данные или не входит в безопасный read-only список, она запускается только после этого подтверждения."
                        }
                        Text(rootExplanation)
                        SelectionContainer {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    action.body,
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
                Text(
                    "Операция будет выполнена только после подтверждения. Отмена или закрытие окна отклоняет её.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
        shape = RoundedCornerShape(26.dp),
        containerColor = MaterialTheme.colorScheme.surface
    )
}

@Composable
private fun AuroraBackdrop(dark: Boolean, hazeState: HazeState) {
    val motion = LocalAuroraMotionState.current
    val base = if (dark) Color(0xFF06050D) else Color(0xFF9DAAC0)
    val violet = if (dark) Color(0xFF7549DA) else Color(0xFFB4A0F0)
    val aqua = if (dark) Color(0xFF167D91) else Color(0xFF89D9E0)
    val rose = if (dark) Color(0xFF74416F) else Color(0xFFE2CBEA)

    Canvas(Modifier.fillMaxSize().hazeSource(hazeState).background(base)) {
        val w = size.width
        val h = size.height
        val phase = motion.value
        val waveA = sin(phase * 2.0 * PI).toFloat()
        val waveB = cos(phase * 2.0 * PI).toFloat()
        val min = size.minDimension

        drawRect(
            brush = Brush.linearGradient(
                colors = if (dark) {
                    listOf(Color(0xFF080610), Color(0xFF101629), Color(0xFF080710))
                } else {
                    listOf(Color(0xFFB6C0D1), Color(0xFF8998B2), Color(0xFFB5BED0))
                },
                start = Offset.Zero,
                end = Offset(w, h)
            )
        )
        // Large atmospheric fields drift slowly behind the interface.
        drawCircle(
            brush = Brush.radialGradient(
                listOf(violet.copy(alpha = if (dark) 0.44f else 0.27f), violet.copy(alpha = 0.055f), Color.Transparent)
            ),
            radius = min * 0.92f,
            center = Offset(w * (0.14f + waveA * 0.10f), h * (0.17f + waveB * 0.07f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(aqua.copy(alpha = if (dark) 0.34f else 0.24f), aqua.copy(alpha = 0.045f), Color.Transparent)
            ),
            radius = min * 0.86f,
            center = Offset(w * (0.88f - waveA * 0.085f), h * (0.62f + waveB * 0.10f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(rose.copy(alpha = if (dark) 0.27f else 0.20f), rose.copy(alpha = 0.035f), Color.Transparent)
            ),
            radius = min * 0.76f,
            center = Offset(w * (0.48f + waveB * 0.09f), h * (0.98f - waveA * 0.06f))
        )
        drawOval(
            brush = Brush.radialGradient(
                listOf(
                    Color.White.copy(alpha = if (dark) 0.10f else 0.27f),
                    violet.copy(alpha = if (dark) 0.075f else 0.10f),
                    Color.Transparent
                )
            ),
            topLeft = Offset(w * (0.04f + waveB * 0.045f), h * (0.35f + waveA * 0.035f)),
            size = Size(w * 0.96f, h * 0.36f)
        )
        // Fine ambient pin-light: extremely subtle, fixed in place to avoid visual noise.
        val starAlpha = if (dark) 0.10f else 0.16f
        drawCircle(Color.White.copy(alpha = starAlpha), radius = 1.1.dp.toPx(), center = Offset(w * 0.12f, h * 0.29f))
        drawCircle(Color.White.copy(alpha = starAlpha * 0.65f), radius = 0.8.dp.toPx(), center = Offset(w * 0.84f, h * 0.22f))
        drawCircle(Color.White.copy(alpha = starAlpha * 0.55f), radius = 0.9.dp.toPx(), center = Offset(w * 0.72f, h * 0.84f))
    }
}

@Composable
internal fun GlassPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Int = 26,
    highlighted: Boolean = false,
    animateShadow: Boolean = false,
    shadowElevation: androidx.compose.ui.unit.Dp? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = MaterialTheme.colorScheme.background.red < 0.2f
    val motion = LocalAuroraMotionState.current
    val hazeState = LocalAuroraHazeState.current
    val targetShadow = shadowElevation ?: if (dark) 13.dp else 9.dp
    val animatedShadow by animateDpAsState(
        targetValue = targetShadow,
        animationSpec = spring(dampingRatio = 0.96f, stiffness = Spring.StiffnessMediumLow),
        label = "glass-surface-shadow"
    )
    val panelShadow = if (animateShadow) animatedShadow else targetShadow
    val shape = RoundedCornerShape(cornerRadius.dp)
    val accent = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    val panelColors = if (dark) {
        listOf(
            if (highlighted) Color(0xFF33234F).copy(alpha = 0.74f) else Color(0xFF202039).copy(alpha = 0.70f),
            Color(0xFF15253A).copy(alpha = 0.70f),
            Color(0xFF0D1423).copy(alpha = 0.78f)
        )
    } else {
        listOf(
            if (highlighted) Color(0xFFF0EFFF).copy(alpha = 0.78f) else Color(0xFFE5EAF5).copy(alpha = 0.74f),
            Color(0xFFD8E1F0).copy(alpha = 0.66f),
            Color(0xFFC5D1E4).copy(alpha = 0.70f)
        )
    }
    val edge = if (dark) Color.White.copy(alpha = 0.23f) else Color.White.copy(alpha = 0.68f)
    val glassStyle = remember(highlighted, shape, dark) {
        GlassStyle.regular.then {
            shape(shape)
            tint(
                if (dark) Color(0xFF9A83D1).copy(alpha = if (highlighted) 0.105f else 0.075f)
                else Color(0xFFE9F0FF).copy(alpha = if (highlighted) 0.18f else 0.14f)
            )
            optics(
                GlassOptics(
                    refractionStrength = 0f,
                    refractionHeightFraction = 0f,
                    refractionDisplacement = 0.dp,
                    blurRadius = OpticalSizeValue.Fixed(if (highlighted) 18.dp else 15.dp)
                )
            )
            specularIntensity(if (highlighted) 0.52f else 0.38f)
            ambientResponse(0.34f)
            edgeSoftness(12.dp)
        }
    }
    val hazeModifier = hazeState?.let {
        Modifier.hazeGlass(
            input = HazeInput.Sources(it),
            style = glassStyle,
            expandLayerBounds = false,
            interactionTransformTarget = GlassTransformTarget.MaterialOnly,
            interactionTransformPivot = GlassTransformPivot.Pointer,
            interactionReducedMotionPolicy = GlassReducedMotionPolicy.System
        )
    } ?: Modifier

    Box(
        modifier = modifier
            .shadow(panelShadow, shape, clip = false)
            .clip(shape)
            .background(Brush.linearGradient(panelColors))
            .then(hazeModifier)
            .clip(shape)
            .border(1.dp, edge, shape)
    ) {
        // A rounded inner sheen, clipped independently to prevent square glass patches.
        Box(
            Modifier.matchParentSize()
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (dark) 0.075f else 0.30f),
                            accent.copy(alpha = if (dark) 0.065f else 0.09f),
                            Color.Transparent,
                            secondary.copy(alpha = if (dark) 0.045f else 0.07f)
                        )
                    )
                )
        )
        content()
        Box(
            Modifier.matchParentSize().auroraEdgeStroke(
                motion = motion,
                cornerRadius = cornerRadius.dp,
                dark = dark,
                primary = accent,
                secondary = secondary,
                strokeWidth = if (highlighted) 1.55.dp else 1.25.dp,
                intensity = if (highlighted) 1.25f else 1f
            )
        )
    }
}

@Composable
private fun LiquidGlassPanel(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    cornerRadius: Int = 26,
    highlighted: Boolean = false,
    shadowElevation: androidx.compose.ui.unit.Dp = 9.dp,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val motion = LocalAuroraMotionState.current
    val dark = MaterialTheme.colorScheme.background.red < 0.2f
    val shape = RoundedCornerShape(cornerRadius.dp)
    val edgeColor = if (dark) {
        Color.White.copy(alpha = 0.22f)
    } else {
        Color(0xFF738097).copy(alpha = 0.28f)
    }
    val glassStyle = remember(highlighted, shape, dark) {
        GlassStyle.regular.then {
            shape(shape)
            // Sample the actual composables behind the navigation, including
            // scrolling content. Keep the glass clear and translucent.
            tint(
                if (dark) Color(0xFF9A83D1).copy(alpha = if (highlighted) 0.11f else 0.075f)
                else Color(0xFFE9F0FF).copy(alpha = 0.19f)
            )
            optics(
                GlassOptics(
                    // A restrained 10dp blur keeps shapes/text behind the dock
                    // recognisable while still giving a genuine frosted-glass look.
                    refractionStrength = 0f,
                    refractionHeightFraction = 0f,
                    refractionDisplacement = 0.dp,
                    blurRadius = OpticalSizeValue.Fixed(16.dp)
                )
            )
            specularIntensity(if (highlighted) 0.60f else 0.44f)
            ambientResponse(0.38f)
            edgeSoftness(11.dp)
        }
    }

    Box(
        modifier = modifier
            .shadow(shadowElevation, shape, clip = false)
            // Clip the host layer and the effect output. Haze's default
            // expandLayerBounds=true creates a rectangular render spill around
            // rounded glass surfaces; it is unnecessary with refraction disabled.
            .clip(shape)
            .hazeGlass(
                input = HazeInput.Sources(hazeState),
                style = glassStyle,
                expandLayerBounds = false,
                interactionSource = interactionSource,
                interactionTransformTarget = GlassTransformTarget.MaterialOnly,
                interactionTransformPivot = GlassTransformPivot.Pointer,
                interactionReducedMotionPolicy = GlassReducedMotionPolicy.System
            )
            .clip(shape)
            .border(1.dp, edgeColor.copy(alpha = 0.72f), shape)
    ) {
        content()
        Box(
            Modifier.matchParentSize().auroraEdgeStroke(
                motion = motion,
                cornerRadius = cornerRadius.dp,
                dark = dark,
                primary = accent,
                secondary = secondary,
                strokeWidth = 1.15.dp
            )
        )
    }
}

@Composable
private fun AidroidTopBar(
    selectedScreen: Screen,
    hazeState: HazeState,
    language: UiLanguage,
    onLanguageChange: (UiLanguage) -> Unit
) {
    val isHome = selectedScreen == Screen.HOME
    var languageMenuExpanded by remember { mutableStateOf(false) }
    val languageInteraction = remember { MutableInteractionSource() }

    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 13.dp, vertical = 6.dp)) {
        LiquidGlassPanel(
            hazeState = hazeState,
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 30,
            highlighted = isHome,
            shadowElevation = 7.dp
        ) {
            Row(
                Modifier.fillMaxWidth().height(62.dp)
                    .padding(start = 17.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedContent(
                    targetState = selectedScreen,
                    modifier = Modifier.weight(1f).height(50.dp),
                    transitionSpec = {
                        (fadeIn(tween(140, delayMillis = 8, easing = FastOutSlowInEasing)) +
                            slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(165, easing = FastOutSlowInEasing)))
                            .togetherWith(
                                fadeOut(tween(90, easing = FastOutSlowInEasing)) +
                                    slideOutVertically(targetOffsetY = { -it / 6 }, animationSpec = tween(115, easing = FastOutSlowInEasing))
                            ).using(SizeTransform(clip = false))
                    },
                    label = "floating-toolbar-heading"
                ) { screen ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                        if (screen == Screen.HOME) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(37.dp).clip(RoundedCornerShape(14.dp))
                                        .background(Brush.linearGradient(listOf(Color(0xFFDCCBFF), Violet, Color(0xFF6550B8)))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(painter = painterResource(R.mipmap.ic_launcher_foreground), contentDescription = "Aidroid", modifier = Modifier.size(30.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                    Text(
                                        "AIDROID",
                                        color = MaterialTheme.colorScheme.onBackground,
                                        fontSize = 20.sp,
                                        lineHeight = 22.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.45.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        "AI SPACE",
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontSize = 8.sp,
                                        lineHeight = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.72.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        } else {
                            Text(
                                screen.localizedLabel(language),
                                color = MaterialTheme.colorScheme.onBackground,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Box {
                    Row(
                        Modifier.clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.105f))
                            .border(0.7.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.13f), CircleShape)
                            .clickable(interactionSource = languageInteraction, indication = null) { languageMenuExpanded = true }
                            .padding(horizontal = 13.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = language.text("Язык интерфейса", "Interface language"), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                        Text(if (language == UiLanguage.RU) "RU" else "EN", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
                        Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(expanded = languageMenuExpanded, onDismissRequest = { languageMenuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Русский") },
                            leadingIcon = { Text("RU", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                            trailingIcon = { if (language == UiLanguage.RU) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = { languageMenuExpanded = false; onLanguageChange(UiLanguage.RU) }
                        )
                        DropdownMenuItem(
                            text = { Text("English · preview") },
                            leadingIcon = { Text("EN", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                            trailingIcon = { if (language == UiLanguage.EN) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = { languageMenuExpanded = false; onLanguageChange(UiLanguage.EN) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    language: UiLanguage,
    providerManager: ProviderManager,
    onOpenChats: () -> Unit,
    onOpenModels: () -> Unit
) {
    val dark = MaterialTheme.colorScheme.background.red < 0.2f
    val motion = LocalAuroraMotionState.current
    val activeProvider = remember(providerManager) { providerManager.activeProvider() }
    val providerCount = remember(providerManager) { providerManager.providers().size }
    val heroText = if (dark) Color(0xFFF9F6FF) else Color(0xFF241A38)
    val heroMuted = if (dark) Color(0xFFD8D0E8) else Color(0xFF625873)
    val heroAccent = if (dark) Color(0xFF91E5E8) else Color(0xFF7652C7)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    language.text("ЛИЧНОЕ AI-ПРОСТРАНСТВО", "PERSONAL AI WORKSPACE"),
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.labelMedium,
                    letterSpacing = 1.8.sp
                )
                Text(
                    language.text("Твой AI. Твои правила.", "Your AI. Your rules."),
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 39.sp
                )
                Text(
                    language.text("Модели, диалоги и инструменты — в одном управляемом пространстве.", "Models, chats and tools in one place you control."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        item {
            GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 32, highlighted = true) {
                Box(Modifier.fillMaxWidth().heightIn(min = 226.dp)) {
                    Box(
                        Modifier.size(250.dp).align(Alignment.CenterEnd)
                            .graphicsLayer {
                                val phase = motion.value
                                rotationZ = -7f + sin(phase * 2f * PI).toFloat() * 3f
                                translationY = cos(phase * 2f * PI).toFloat() * 6.dp.toPx()
                            }
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        if (dark) Color(0xFF9B6BFF).copy(alpha = 0.42f)
                                        else Color(0xFF8975D8).copy(alpha = 0.34f),
                                        Color.Transparent
                                    ),
                                    radius = 330f
                                ),
                                CircleShape
                            )
                    )
                    Column(
                        Modifier.fillMaxWidth().padding(21.dp),
                        verticalArrangement = Arrangement.spacedBy(15.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                Modifier.size(8.dp)
                                    .background(heroAccent, CircleShape)
                                    .shadow(8.dp, CircleShape, ambientColor = heroAccent, spotColor = heroAccent)
                            )
                            Text(
                                if (activeProvider != null) language.text("МОДЕЛЬ ВЫБРАНА", "MODEL SELECTED") else language.text("МОДЕЛЬ НЕ ВЫБРАНА", "NO MODEL SELECTED"),
                                color = heroAccent,
                                style = MaterialTheme.typography.labelMedium,
                                letterSpacing = 1.15.sp
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (language == UiLanguage.RU) "$providerCount ПОДКЛЮЧ." else "$providerCount CONNECTIONS",
                                color = heroMuted,
                                style = MaterialTheme.typography.labelSmall,
                                letterSpacing = 0.7.sp
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    if (activeProvider != null) activeProvider.name else language.text("Начни с подключения модели", "Connect a model to get started"),
                                    color = heroText,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 34.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (activeProvider != null) {
                                        language.text("Модель: ${activeProvider.model}. Можно продолжить в чате или изменить подключение.", "Model: ${activeProvider.model}. Continue in chat or change the connection.")
                                    } else {
                                        language.text("Добавь провайдера и выбери активную модель — после этого можно будет общаться с ИИ.", "Add a provider and choose a model to start chatting with AI.")
                                    },
                                    color = heroMuted,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                GlowButton(
                                    text = if (activeProvider != null) language.text("Открыть чаты", "Open chats") else language.text("Настроить модель", "Set up a model"),
                                    onClick = if (activeProvider != null) onOpenChats else onOpenModels
                                )
                            }
                            Box(
                                Modifier.size(112.dp)
                                    .graphicsLayer {
                                        val phase = motion.value
                                        rotationZ = -4f + sin(phase * 2f * PI).toFloat() * 2.2f
                                        translationY = cos(phase * 2f * PI).toFloat() * 4.dp.toPx()
                                        shadowElevation = 24.dp.toPx()
                                        shape = RoundedCornerShape(31.dp)
                                        clip = true
                                    }
                                    .background(
                                        Brush.linearGradient(
                                            if (dark) listOf(Color(0xFF59399D), Color(0xFF29204F), Color(0xFF102F42))
                                            else listOf(Color(0xFFF0E4FF), Color(0xFFD2DDF2), Color(0xFFB7E8E8))
                                        ),
                                        RoundedCornerShape(31.dp)
                                    )
                                    .border(
                                        1.5.dp,
                                        Color.White.copy(alpha = if (dark) 0.70f else 0.90f),
                                        RoundedCornerShape(31.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    Modifier.size(88.dp).clip(RoundedCornerShape(26.dp))
                                        .background(
                                            Brush.radialGradient(
                                                listOf(
                                                    if (dark) Color(0xFFC09BFF).copy(alpha = 0.64f) else Color(0xFF9B82F0).copy(alpha = 0.42f),
                                                    Color.Transparent
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = if (dark) Color(0xFFF1E8FF) else Color(0xFF6041C7),
                                        modifier = Modifier.size(58.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickCard(
                    Modifier.weight(1f).heightIn(min = 148.dp),
                    Icons.Filled.Chat,
                    language.text("Мои чаты", "My chats"),
                    language.text("История и отдельные контексты", "History and separate contexts"),
                    onOpenChats
                )
                QuickCard(
                    Modifier.weight(1f).heightIn(min = 148.dp),
                    Icons.Filled.Storage,
                    language.text("Модели", "Models"),
                    if (providerCount == 0) language.text("Подключить первого провайдера", "Connect your first provider")
                    else if (language == UiLanguage.RU) "$providerCount сохранённых подключений" else "$providerCount saved connections",
                    onOpenModels
                )
            }
        }
        item {
            InfoCard(
                Icons.Filled.Security,
                language.text("Контроль данных", "Data control"),
                language.text("Чаты и вложения хранятся на устройстве. После входа через Google текстовая история и профиль могут синхронизироваться через Firebase.", "Chats and attachments stay on your device. After Google sign-in, chat history and your profile can sync through Firebase.")
            )
        }
    }
}
@Composable
private fun GlowButton(text: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val glow by animateDpAsState(
        targetValue = when { pressed -> 27.dp; hovered -> 23.dp; else -> 9.dp },
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "glass-button-glow"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else if (hovered) 1.025f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "glass-button-scale"
    )
    val shape = RoundedCornerShape(19.dp)
    val dark = MaterialTheme.colorScheme.background.red < 0.2f
    val buttonBrush = if (dark) {
        Brush.linearGradient(listOf(Color(0xFFD1BBFF).copy(alpha = 0.94f), Violet.copy(alpha = 0.90f), Color(0xFF6650B8).copy(alpha = 0.92f)))
    } else {
        Brush.linearGradient(listOf(Color(0xFFBFA8F4).copy(alpha = 0.88f), Color(0xFF9679DF).copy(alpha = 0.84f), Color(0xFF7656C6).copy(alpha = 0.90f)))
    }
    Box(
        Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.shape = shape
            clip = true
            shadowElevation = glow.toPx()
            ambientShadowColor = Color(0xFF8060C8)
            spotShadowColor = Color(0xFF8060C8)
        }
            .background(buttonBrush, shape)
            .border(1.dp, Color.White.copy(alpha = if (pressed || hovered) 0.82f else 0.45f), shape)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp)
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.Bold)
    }
}
@Composable
private fun QuickCard(
    modifier: Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.965f else 1f,
        spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessMedium),
        label = "quick-card-scale"
    )
    GlassPanel(
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        cornerRadius = 23
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(39.dp).clip(RoundedCornerShape(13.dp))
                    .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.23f), MaterialTheme.colorScheme.secondary.copy(alpha = 0.13f))))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}
@Composable
private fun AidroidBottomBar(
    selectedScreen: Screen,
    hazeState: HazeState,
    language: UiLanguage,
    onSelect: (Screen) -> Unit
) {
    val screens = Screen.values()
    val icons = listOf(
        Icons.Filled.Home,
        Icons.Filled.Chat,
        Icons.Filled.SmartToy,
        Icons.Filled.Storage,
        Icons.Filled.Settings
    )
    val selectedIndex = screens.indexOf(selectedScreen).coerceAtLeast(0)
    val edgeMotion = LocalAuroraMotionState.current
    val edgeDark = MaterialTheme.colorScheme.background.red < 0.2f
    val haptic = LocalHapticFeedback.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    var thumbPressed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var dragLeftPx by remember { mutableFloatStateOf(0f) }
    var previewSelectedIndex by remember { mutableIntStateOf(selectedIndex) }

    LaunchedEffect(selectedIndex) {
        previewSelectedIndex = selectedIndex
    }

    Box(
        Modifier.fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        LiquidGlassPanel(
            hazeState = hazeState,
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 29,
            shadowElevation = 8.dp
        ) {
            BoxWithConstraints(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 5.dp, vertical = 4.dp)
                    .height(66.dp)
            ) {
                val tabWidth = maxWidth / screens.size
                val density = LocalDensity.current
                val tabWidthPx = with(density) { tabWidth.toPx() }
                val availableWidthPx = with(density) { maxWidth.toPx() }
                val thumbWidthPx = with(density) { (tabWidth - 6.dp).toPx() }
                val thumbHeightPx = with(density) { 58.dp.toPx() }
                val thumbTopPx = with(density) { ((66.dp - 58.dp) / 2f).toPx() }
                val edgeInsetPx = with(density) { 3.dp.toPx() }
                val maxThumbLeftPx = edgeInsetPx + tabWidthPx * screens.lastIndex
                val selectedThumbLeftPx = edgeInsetPx + tabWidthPx * selectedIndex
                val thumbTargetPx = if (thumbPressed) dragLeftPx else selectedThumbLeftPx
                val indicatorLeftPx by animateFloatAsState(
                    targetValue = thumbTargetPx,
                    animationSpec = if (thumbPressed) snap() else spring(
                        dampingRatio = 0.88f,
                        stiffness = 650f
                    ),
                    label = "bottom-tab-velocity-continuous-position"
                )
                val latestIndicatorLeftPx by rememberUpdatedState(indicatorLeftPx)

                val indicatorScaleX by animateFloatAsState(
                    targetValue = when {
                        dragging -> 1.055f
                        thumbPressed -> 1.025f
                        else -> 1f
                    },
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f),
                    label = "nav-thumb-stretch-x"
                )
                val indicatorScaleY by animateFloatAsState(
                    targetValue = when {
                        dragging -> 1.045f
                        thumbPressed -> 1.025f
                        else -> 1f
                    },
                    animationSpec = spring(dampingRatio = 0.76f, stiffness = 620f),
                    label = "nav-thumb-stretch-y"
                )

                Box(
                    Modifier.fillMaxSize()
                        .pointerInput(tabWidthPx, availableWidthPx, thumbWidthPx, edgeInsetPx) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startLeft = latestIndicatorLeftPx.coerceIn(
                                    edgeInsetPx,
                                    maxThumbLeftPx
                                )
                                val grabbedThumb =
                                    down.position.x >= startLeft &&
                                    down.position.x <= startLeft + thumbWidthPx &&
                                    down.position.y >= thumbTopPx &&
                                    down.position.y <= thumbTopPx + thumbHeightPx

                                if (grabbedThumb) {
                                    thumbPressed = true
                                    dragLeftPx = startLeft
                                    var startedDragging = false
                                    var previousX = down.position.x
                                    var previewIndex = currentSelectedIndex

                                    fun updatePreviewFromPosition() {
                                        val candidate = (
                                            (dragLeftPx - edgeInsetPx + thumbWidthPx / 2f) / tabWidthPx
                                        ).roundToInt().coerceIn(0, screens.lastIndex)
                                        if (candidate != previewIndex) {
                                            previewIndex = candidate
                                            previewSelectedIndex = candidate
                                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        }
                                    }

                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) break

                                            val totalX = change.position.x - down.position.x
                                            val totalY = change.position.y - down.position.y
                                            if (!startedDragging &&
                                                abs(totalX) > viewConfiguration.touchSlop &&
                                                abs(totalX) > abs(totalY)
                                            ) {
                                                startedDragging = true
                                                dragging = true
                                                dragLeftPx = (
                                                    startLeft + totalX -
                                                        if (totalX > 0f) viewConfiguration.touchSlop
                                                        else -viewConfiguration.touchSlop
                                                ).coerceIn(edgeInsetPx, maxThumbLeftPx)
                                                haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                                updatePreviewFromPosition()
                                                change.consume()
                                            } else if (startedDragging) {
                                                dragLeftPx = (
                                                    dragLeftPx + change.position.x - previousX
                                                ).coerceIn(edgeInsetPx, maxThumbLeftPx)
                                                updatePreviewFromPosition()
                                                change.consume()
                                            }
                                            previousX = change.position.x
                                        }

                                        // Commit once on release. The content tree does not churn
                                        // while the finger crosses several tab slots.
                                        if (startedDragging && previewIndex != currentSelectedIndex) {
                                            currentOnSelect(screens[previewIndex])
                                        }
                                    } finally {
                                        if (!startedDragging) {
                                            previewSelectedIndex = currentSelectedIndex
                                        }
                                        dragging = false
                                        thumbPressed = false
                                    }
                                }
                            }
                        }
                ) {
                    Box(
                        Modifier.offset { IntOffset(indicatorLeftPx.roundToInt(), 0) }
                            .width(tabWidth - 6.dp)
                            .height(58.dp)
                            .align(Alignment.CenterStart)
                            .graphicsLayer {
                                scaleX = indicatorScaleX
                                scaleY = indicatorScaleY
                                translationY = if (thumbPressed) -1.5.dp.toPx() else 0f
                            }
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = if (edgeDark) 0.34f else 0.28f),
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                        Color.White.copy(alpha = 0.075f)
                                    )
                                )
                            )
                            .border(
                                0.8.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.48f),
                                RoundedCornerShape(20.dp)
                            )
                            .auroraEdgeStroke(
                                motion = edgeMotion,
                                cornerRadius = 20.dp,
                                dark = edgeDark,
                                primary = MaterialTheme.colorScheme.primary,
                                secondary = MaterialTheme.colorScheme.secondary,
                                strokeWidth = 1.15.dp
                            )
                    )

                    Row(
                        Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        screens.forEachIndexed { index, screen ->
                            val selected = previewSelectedIndex == index
                            val iconTint by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = tween(125, easing = FastOutSlowInEasing),
                                label = "nav-icon-tint"
                            )
                            val labelTint by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = tween(135, easing = FastOutSlowInEasing),
                                label = "nav-label-tint"
                            )

                            Column(
                                Modifier.weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(19.dp))
                                    .clickable(interactionSource = null, indication = null) {
                                        if (selectedScreen != screen) {
                                            previewSelectedIndex = index
                                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            onSelect(screen)
                                        }
                                    }
                                    .padding(horizontal = 1.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
                            ) {
                                Icon(
                                    icons[index],
                                    contentDescription = screen.localizedLabel(language),
                                    tint = iconTint,
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    screen.localizedLabel(language),
                                    color = labelTint,
                                    fontSize = 9.5.sp,
                                    letterSpacing = (-0.15).sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatWorkspace(
    language: UiLanguage,
    repository: ChatRepository,
    agentRunner: AgentRunner,
    agentTaskScope: CoroutineScope,
    chatLists: Pair<List<ChatEntity>, List<ChatEntity>>?,
    selectedChatId: Long?,
    onSelectChat: (Long?) -> Unit,
    onBackToChats: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val activeChats = chatLists?.first.orEmpty()
    val archivedChats = chatLists?.second.orEmpty()
    val chats = if (showArchived) archivedChats else activeChats
    val allChats = if (chatLists == null) emptyList() else activeChats + archivedChats
    val loading = chatLists == null
    var creatingChat by remember { mutableStateOf(false) }
    var pendingCreatedChatId by remember { mutableStateOf<Long?>(null) }
    var creationError by remember { mutableStateOf<String?>(null) }
    // Preserve the currently selected chat when ChatWorkspace is recreated after switching sections.
    // This prevents a second entrance animation for a chat that was already open.
    var visibleChatId by remember { mutableStateOf(selectedChatId) }

    LaunchedEffect(selectedChatId, allChats) {
        if (selectedChatId == null) {
            visibleChatId = null
        } else if (allChats.any { it.id == selectedChatId }) {
            visibleChatId = selectedChatId
        }
    }

    LaunchedEffect(pendingCreatedChatId, selectedChatId, visibleChatId) {
        val pendingId = pendingCreatedChatId ?: return@LaunchedEffect
        if (selectedChatId != pendingId) {
            pendingCreatedChatId = null
            creatingChat = false
        } else if (visibleChatId == pendingId) {
            delay(420)
            if (pendingCreatedChatId == pendingId && selectedChatId == pendingId) {
                pendingCreatedChatId = null
                creatingChat = false
            }
        }
    }

    val messages by produceState<List<MessageEntity>?>(initialValue = null, key1 = selectedChatId) {
        value = null
        val chatId = selectedChatId ?: return@produceState
        repository.messages(chatId).collect { value = it }
    }

    AnimatedContent(
        modifier = Modifier.fillMaxSize(),
        targetState = visibleChatId,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally(
                    initialOffsetX = { fullWidth -> fullWidth / 8 },
                    animationSpec = tween(270, easing = FastOutSlowInEasing)
                ) + fadeIn(tween(270, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.975f, animationSpec = tween(270, easing = FastOutSlowInEasing)))
                    .togetherWith(
                        slideOutHorizontally(
                            targetOffsetX = { fullWidth -> -fullWidth / 14 },
                            animationSpec = tween(180, easing = FastOutSlowInEasing)
                        ) + fadeOut(tween(180, easing = FastOutSlowInEasing))
                    )
            } else {
                (slideInHorizontally(
                    initialOffsetX = { fullWidth -> -fullWidth / 14 },
                    animationSpec = tween(240, easing = FastOutSlowInEasing)
                ) + fadeIn(tween(240, easing = FastOutSlowInEasing)))
                    .togetherWith(
                        slideOutHorizontally(
                            targetOffsetX = { fullWidth -> fullWidth / 8 },
                            animationSpec = tween(170, easing = FastOutSlowInEasing)
                        ) + fadeOut(tween(170, easing = FastOutSlowInEasing))
                    )
            }
        },
        label = "chat-list-conversation-transition"
    ) { destinationChatId ->
        if (destinationChatId == null) {
            ChatListScreen(
                language = language,
                activeChats = activeChats,
                archivedChats = archivedChats,
                loading = loading,
                archived = showArchived,
                creatingChat = creatingChat,
                creationError = creationError,
                onToggleArchived = { showArchived = it },
                onCreate = {
                    if (!creatingChat) {
                        creatingChat = true
                        creationError = null
                        showArchived = false
                        scope.launch {
                            try {
                                val id = repository.createChat()
                                pendingCreatedChatId = id
                                onSelectChat(id)
                                scope.launch {
                                    try {
                                        repository.syncNow()
                                    } catch (_: Exception) {
                                    }
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                pendingCreatedChatId = null
                                creatingChat = false
                                creationError = "Не удалось создать чат: ${error.message ?: "ошибка"}"
                            }
                        }
                    }
                },
                onOpen = { onSelectChat(it) },
                onRename = { chat, title -> scope.launch { repository.rename(chat.id, title) } },
                onPin = { chat -> scope.launch { repository.setPinned(chat, !chat.isPinned) } },
                onArchive = { chat -> scope.launch { repository.setArchived(chat, !chat.isArchived) } },
                onDelete = { chat -> scope.launch { repository.delete(chat) } }
            )
        } else {
            val destinationChat = allChats.firstOrNull { it.id == destinationChatId }
            if (destinationChat == null) {
                ConversationLoadingState()
            } else {
                ConversationScreen(
                    agentRunner = agentRunner,
                    chat = destinationChat,
                    messages = if (destinationChatId == selectedChatId) messages else null,
                    onBack = onBackToChats,
                    onSend = { text, attachments, webSearchEnabled ->
                        // This task belongs to the Activity, not the chat screen composition.
                        // Switching to Settings/Models must not cancel an in-flight agent response.
                        agentTaskScope.async {
                            repository.sendUserMessage(destinationChat.id, text, attachments)
                            agentRunner.respondToChat(destinationChat.id, webSearchEnabled)
                            Unit
                        }
                    },
                    onDeleteMessage = { message -> repository.deleteMessage(message) },
                    onRename = { title -> scope.launch { repository.rename(destinationChat.id, title) } }
                )
            }
        }
    }
}

@Composable
private fun ConversationLoadingState() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        GlassPanel(modifier = Modifier.size(92.dp), cornerRadius = 26) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(30.dp),
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun ChatListScreen(
    language: UiLanguage,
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
    var deleteTarget by remember { mutableStateOf<ChatEntity?>(null) }
    val filtered = (if (archived) archivedChats else activeChats)
        .filter { it.title.contains(query, ignoreCase = true) }
    val count = filtered.size
    val countWord = if (language == UiLanguage.EN) {
        if (count == 1) "dialog" else "dialogs"
    } else when {
        count % 100 in 11..14 -> "диалогов"
        count % 10 == 1 -> "диалог"
        count % 10 in 2..4 -> "диалога"
        else -> "диалогов"
    }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    if (archived) language.text("Архив", "Archive") else language.text("Мои чаты", "My chats"),
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (archived) { if (language == UiLanguage.RU) "${filtered.size} сохранённых диалогов" else "${filtered.size} saved dialogs" } else "$count $countWord",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            val addShape = CircleShape
            Box(
                Modifier.size(54.dp)
                    .shadow(12.dp, addShape, clip = false)
                    .clip(addShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFFD0BCFF).copy(alpha = 0.90f),
                                Color(0xFF9272E6).copy(alpha = 0.86f),
                                Color(0xFF7251C5).copy(alpha = 0.90f)
                            )
                        ),
                        addShape
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.48f), addShape)
                    .pressScaleClickable(onClick = onCreate, enabled = !creatingChat),
                contentAlignment = Alignment.Center
            ) {
                if (creatingChat) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color.White,
                        strokeWidth = 2.4.dp
                    )
                } else {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = language.text("Создать чат", "Create chat"),
                        tint = Color.White,
                        modifier = Modifier.size(29.dp)
                    )
                }
            }
        }

        if (!creationError.isNullOrBlank()) {
            Text(
                creationError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(language.text("Поиск по чатам", "Search chats")) },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    PressAnimatedIconButton(
                        onClick = { query = "" },
                        icon = Icons.Filled.Close,
                        contentDescription = language.text("Очистить поиск", "Clear search"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(21.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
                focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.40f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.30f),
                cursorColor = MaterialTheme.colorScheme.primary
            )
        )

        BoxWithConstraints(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.24f))
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
                    RoundedCornerShape(18.dp)
                )
                .padding(4.dp)
                .height(51.dp)
        ) {
            val segmentWidth = maxWidth / 2
            val indicatorOffset by animateDpAsState(
                targetValue = if (archived) segmentWidth else 0.dp,
                animationSpec = spring(
                    dampingRatio = 0.94f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "chat-filter-glass-indicator"
            )

            Box(
                Modifier.offset(x = indicatorOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.075f)
                            )
                        )
                    )
                    .border(
                        0.8.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.11f),
                        RoundedCornerShape(14.dp)
                    )
            )

            Row(Modifier.fillMaxSize()) {
                listOf(false to language.text("Все чаты", "All chats"), true to language.text("Архив", "Archive")).forEach { (isArchive, label) ->
                    val selected = archived == isArchive
                    val tabTint by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(170, easing = FastOutSlowInEasing),
                        label = "chat-filter-tint"
                    )
                    Row(
                        Modifier.weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                                if (archived != isArchive) {
                                    onToggleArchived(isArchive)
                                    query = ""
                                }
                            }
                            .padding(horizontal = 5.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            if (isArchive) Icons.Filled.Archive else Icons.Filled.Forum,
                            contentDescription = null,
                            tint = tabTint,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            label,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else tabTint,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.5.dp
                )
            }
        } else {
            AnimatedContent(
                targetState = archived,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    (fadeIn(tween(190, easing = FastOutSlowInEasing)) +
                        slideInVertically(
                            initialOffsetY = { height -> height / 34 },
                            animationSpec = tween(230, easing = FastOutSlowInEasing)
                        )).togetherWith(
                        fadeOut(tween(130, easing = FastOutSlowInEasing)) +
                            slideOutVertically(
                                targetOffsetY = { height -> -height / 48 },
                                animationSpec = tween(180, easing = FastOutSlowInEasing)
                            )
                    )
                },
                label = "chat-list-body-transition"
            ) { showArchive ->
                val targetChats = (if (showArchive) archivedChats else activeChats)
                    .filter { it.title.contains(query, ignoreCase = true) }
                if (targetChats.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 28, highlighted = true) {
                            Column(
                                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 30.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(11.dp)
                            ) {
                                Box(
                                    Modifier.size(76.dp)
                                        .shadow(18.dp, CircleShape, clip = false)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f),
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                                                )
                                            )
                                        )
                                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (query.isBlank()) Icons.Filled.AutoAwesome else Icons.Filled.SearchOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                                Text(
                                    if (query.isBlank()) language.text("Твоё пространство диалогов", "Your chat space") else language.text("Ничего не найдено", "Nothing found"),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    if (query.isBlank()) {
                                        language.text("Создай новый чат — история и контекст будут храниться на устройстве.", "Create a chat. Its history and context will be stored on this device.")
                                    } else {
                                        "Попробуй изменить поисковый запрос."
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (query.isBlank() && !showArchive) {
                                    Spacer(Modifier.height(2.dp))
                                    GlowButton(language.text("Создать первый чат", "Create first chat"), onCreate)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 1.dp, bottom = 18.dp)
                    ) {
                        items(targetChats, key = { it.id }) { chat ->
                            Box(Modifier.fillMaxWidth()) {
                                ChatListItem(
                                    chat,
                                    onOpen = { onOpen(chat.id) },
                                    onRename = { renameTarget = chat },
                                    onPin = { onPin(chat) },
                                    onArchive = { onArchive(chat) },
                                    onDelete = { onDelete(chat) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { chat ->
        var title by remember(chat.id) { mutableStateOf(chat.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(language.text("Переименовать чат", "Rename chat"), color = MaterialTheme.colorScheme.onSurface) },
            text = { OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true, label = { Text(language.text("Название", "Name")) }, colors = auroraTextFieldColors()) },
            confirmButton = { PressAnimatedTextButton(language.text("Сохранить", "Save")) { onRename(chat, title); renameTarget = null } },
            dismissButton = { PressAnimatedTextButton(language.text("Отмена", "Cancel")) { renameTarget = null } },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
            tonalElevation = 0.dp
        )
    }
    deleteTarget?.let { chat ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(language.text("Удалить диалог?", "Delete chat?"), color = MaterialTheme.colorScheme.onSurface) },
            text = { Text(language.text("«${chat.title}» и все его сообщения будут удалены без возможности восстановления.", "“${chat.title}” and all its messages will be permanently deleted."), color = MaterialTheme.colorScheme.onSurfaceVariant) },
            confirmButton = {
                PressAnimatedTextButton(
                    text = language.text("Удалить", "Delete"),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { onDelete(chat); deleteTarget = null }
            },
            dismissButton = { PressAnimatedTextButton(language.text("Отмена", "Cancel")) { deleteTarget = null } },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
            tonalElevation = 0.dp
        )
    }
}

@Composable
private fun ChatListItem(
    chat: ChatEntity,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onPin: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.985f else 1f, tween(160), label = "chat-row-scale")
    GlassPanel(
        modifier = Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(interactionSource = interaction, indication = null, onClick = onOpen),
        cornerRadius = 21
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 13.dp, end = 5.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(45.dp).clip(RoundedCornerShape(15.dp))
                    .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), MaterialTheme.colorScheme.secondary.copy(alpha = 0.17f))))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.17f), RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.ChatBubbleOutline, null, tint = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(chat.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    if (chat.isPinned) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Filled.PushPin, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(14.dp))
                    }
                }
                Text(
                    if (chat.isArchived) "В архиве" else "Локальный диалог · ${android.text.format.DateFormat.format("dd.MM · HH:mm", chat.updatedAt)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1
                )
            }
            Box {
                PressAnimatedIconButton(
                    onClick = { menu = true },
                    icon = Icons.Filled.MoreVert,
                    contentDescription = "Меню чата",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val menuShape = RoundedCornerShape(22.dp)
                MaterialTheme(shapes = MaterialTheme.shapes.copy(extraSmall = menuShape)) {
                    DropdownMenu(
                        expanded = menu,
                        onDismissRequest = { menu = false },
                        modifier = Modifier
                            .clip(menuShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.985f), menuShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f), menuShape)
                    ) {
                    Column(
                        Modifier.padding(vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        AuroraMenuItem(
                            label = "Переименовать",
                            icon = Icons.Filled.Edit,
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = { menu = false; onRename() }
                        )
                        AuroraMenuItem(
                            label = if (chat.isPinned) "Открепить" else "Закрепить",
                            icon = Icons.Filled.PushPin,
                            tint = MaterialTheme.colorScheme.secondary,
                            onClick = { menu = false; onPin() }
                        )
                        AuroraMenuItem(
                            label = if (chat.isArchived) "Вернуть из архива" else "Архивировать",
                            icon = Icons.Filled.Archive,
                            tint = MaterialTheme.colorScheme.secondary,
                            onClick = { menu = false; onArchive() }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 3.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                        )
                        AuroraMenuItem(
                            label = "Удалить",
                            icon = Icons.Filled.Delete,
                            tint = MaterialTheme.colorScheme.error,
                            destructive = true,
                            onClick = { menu = false; onDelete() }
                        )
                    }
                    }
                }
            }
        }
    }
}
@Composable
private fun AuroraMenuItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(14.dp)
    val background by animateColorAsState(
        targetValue = if (pressed) {
            MaterialTheme.colorScheme.primary.copy(alpha = if (destructive) 0.10f else 0.13f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(110),
        label = "aurora-menu-press-background"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "aurora-menu-press-scale"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(background, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        Text(
            label,
            color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (destructive) FontWeight.SemiBold else FontWeight.Medium,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun ConversationScreen(
    agentRunner: AgentRunner,
    chat: ChatEntity,
    messages: List<MessageEntity>?,
    onBack: () -> Unit,
    onSend: (String, List<StoredAttachment>, Boolean) -> Deferred<Unit>,
    onDeleteMessage: suspend (MessageEntity) -> Unit,
    onRename: (String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val chatPreferences = remember(context) {
        context.getSharedPreferences("aidroid_chat_preferences", Context.MODE_PRIVATE)
    }
    var webSearchEnabled by remember(chat.id) {
        mutableStateOf(chatPreferences.getBoolean("web_search_enabled_" + chat.id, agentRunner.isToolEnabled("web_search")))
    }
    val messagePressShrinkPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        MESSAGE_PRESS_SHRINK_DP.dp.toPx()
    }
    val scope = rememberCoroutineScope()
    val attachmentStorage = remember(context) { AttachmentStorage(context.applicationContext) }
    var showRename by remember { mutableStateOf(false) }
    var showAttachmentMenu by remember { mutableStateOf(false) }
    val attachmentSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val messageActionSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMessage by remember(chat.id) { mutableStateOf<MessageEntity?>(null) }
    var textSelectionMessage by remember(chat.id) { mutableStateOf<MessageEntity?>(null) }
    var localText by rememberSaveable(chat.id) { mutableStateOf("") }
    var isListening by remember(chat.id) { mutableStateOf(false) }
    var speechRecognizer by remember(chat.id) { mutableStateOf<SpeechRecognizer?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    val textToSpeech = remember(context) {
        TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
    }
    var attachmentError by remember { mutableStateOf<String?>(null) }
    var uiNotice by remember { mutableStateOf<String?>(null) }
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val uriHandler = LocalUriHandler.current
    val agentToolProgress by agentRunner.toolProgress.collectAsState()

    fun showNotice(message: String) {
        scope.launch {
            uiNotice = message
            delay(2200)
            if (uiNotice == message) uiNotice = null
        }
    }

    fun startVoiceInput() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            showNotice("На устройстве нет доступной службы распознавания речи.")
            return
        }
        runCatching {
            speechRecognizer?.destroy()
            val recognizer = if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                }
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() {
                    isListening = false
                }
                override fun onError(error: Int) {
                    isListening = false
                    speechRecognizer?.destroy()
                    speechRecognizer = null
                    showNotice(
                        if (error == SpeechRecognizer.ERROR_NO_MATCH) "Не удалось распознать речь. Попробуй ещё раз."
                        else "Распознавание речи завершилось с ошибкой."
                    )
                }
                override fun onResults(results: Bundle?) {
                    isListening = false
                    val recognized = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                        .trim()
                    if (recognized.isNotBlank()) {
                        localText = listOf(localText.trim(), recognized)
                            .filter { it.isNotBlank() }
                            .joinToString(" ")
                        showNotice("Речь добавлена в поле сообщения")
                    } else {
                        showNotice("Речь не распознана. Попробуй ещё раз.")
                    }
                    speechRecognizer?.destroy()
                    speechRecognizer = null
                }
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
            isListening = true
        }.onFailure { error ->
            speechRecognizer?.destroy()
            speechRecognizer = null
            isListening = false
            showNotice(error.message ?: "Не удалось запустить распознавание речи.")
        }
    }

    val microphonePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceInput()
        else showNotice("Разрешение на микрофон не выдано.")
    }

    DisposableEffect(textToSpeech) {
        onDispose {
            textToSpeech.stop()
            textToSpeech.shutdown()
        }
    }

    val pendingAttachments = remember(chat.id) { mutableStateListOf<StoredAttachment>() }
    var pendingCameraFile by remember(chat.id) { mutableStateOf<File?>(null) }
    val messageListState = rememberLazyListState()
    var hasPositionedInitialMessages by remember(chat.id) { mutableStateOf(false) }
    var initialMessageIds by remember(chat.id) { mutableStateOf<Set<Long>>(emptySet()) }
    var animatedMessageIds by remember(chat.id) { mutableStateOf<Set<Long>>(emptySet()) }
    var lastObservedMessageCount by remember(chat.id) { mutableIntStateOf(-1) }
    LaunchedEffect(chat.id, messages?.size) {
        val current = messages ?: return@LaunchedEffect
        val wasNearBottom = if (lastObservedMessageCount < 0) {
            true
        } else {
            val lastVisibleIndex = messageListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisibleIndex >= (lastObservedMessageCount - 2).coerceAtLeast(0)
        }
        if (!hasPositionedInitialMessages) {
            if (current.isNotEmpty()) messageListState.scrollToItem(current.lastIndex)
            initialMessageIds = current.mapTo(mutableSetOf()) { it.id }
            hasPositionedInitialMessages = true
        } else if (current.size > lastObservedMessageCount && current.isNotEmpty() && wasNearBottom) {
            messageListState.animateScrollToItem(current.lastIndex)
        }
        lastObservedMessageCount = current.size
    }

    fun addPickedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val availableSlots = MAX_MESSAGE_ATTACHMENTS - pendingAttachments.size
        if (availableSlots <= 0) {
            attachmentError = "Можно прикрепить не более $MAX_MESSAGE_ATTACHMENTS файлов к одному сообщению."
            return
        }
        val acceptedUris = uris.take(availableSlots)
        scope.launch {
            var addedCount = 0
            acceptedUris.forEach { uri ->
                try {
                    val imported = attachmentStorage.importUri(uri)
                    val totalBytes = pendingAttachments.sumOf { it.sizeBytes } + imported.sizeBytes
                    if (totalBytes > MAX_MESSAGE_TOTAL_BYTES) {
                        attachmentStorage.delete(imported)
                        attachmentError = "Общий размер вложений не должен превышать 50 МБ."
                    } else {
                        pendingAttachments.add(imported)
                        addedCount++
                        attachmentError = null
                    }
                } catch (error: Exception) {
                    attachmentError = error.message ?: "Не удалось прикрепить файл."
                }
            }
            if (addedCount > 0) {
                showNotice("Добавлено файлов: $addedCount")
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(MAX_MESSAGE_ATTACHMENTS)
    ) { uris -> addPickedUris(uris) }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> addPickedUris(uris) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedFile = pendingCameraFile
        pendingCameraFile = null
        if (success && capturedFile != null && capturedFile.exists() && capturedFile.length() > 0L) {
            try {
                val attachment = attachmentStorage.fromCameraFile(capturedFile)
                val totalBytes = pendingAttachments.sumOf { it.sizeBytes } + attachment.sizeBytes
                if (attachment.sizeBytes > MAX_SINGLE_ATTACHMENT_BYTES ||
                    pendingAttachments.size >= MAX_MESSAGE_ATTACHMENTS ||
                    totalBytes > MAX_MESSAGE_TOTAL_BYTES
                ) {
                    attachmentStorage.delete(attachment)
                    attachmentError = "Фото превышает лимит 25 МБ или общий лимит вложений."
                } else {
                    pendingAttachments.add(attachment)
                    attachmentError = null
                }
            } catch (error: Exception) {
                capturedFile.delete()
                attachmentError = error.message ?: "Не удалось сохранить снимок."
            }
        } else {
            capturedFile?.delete()
        }
    }

    fun launchCamera() {
        try {
            val file = attachmentStorage.createCameraOutput()
            pendingCameraFile = file
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            cameraLauncher.launch(uri)
        } catch (error: Exception) {
            pendingCameraFile?.delete()
            pendingCameraFile = null
            attachmentError = "Не удалось открыть камеру: ${error.message ?: "ошибка приложения камеры"}"
        }
    }

    DisposableEffect(chat.id) {
        onDispose {
            pendingAttachments.forEach(attachmentStorage::delete)
            pendingCameraFile?.delete()
            speechRecognizer?.destroy()
            speechRecognizer = null
            isListening = false
        }
    }

    fun sendCurrentMessage() {
        val text = localText.trim()
        if (text.isEmpty() && pendingAttachments.isEmpty()) return
        val attachments = pendingAttachments.toList()

        // Detach this submission immediately; cloud sync is queued independently.
        localText = ""
        pendingAttachments.clear()
        attachmentError = null
        val task = try {
            // Start the send/agent task synchronously in the Activity scope before this
            // screen can be disposed by navigation.
            onSend(text, attachments, webSearchEnabled)
        } catch (error: Exception) {
            attachmentError = "Не удалось запустить запрос: ${error.message ?: "попробуй ещё раз"}"
            return
        }
        scope.launch {
            try {
                task.await()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                attachmentError = "Не удалось отправить запрос: ${error.message ?: "попробуй ещё раз"}"
            } finally {
                // Agent activity is rendered inside the conversation history.
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        GlassPanel(modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp), cornerRadius = 21) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PressAnimatedIconButton(
                    onClick = onBack,
                    icon = Icons.Filled.ArrowBack,
                    contentDescription = "К списку чатов",
                    tint = MaterialTheme.colorScheme.onSurface
                )
                FilterChip(
                    selected = webSearchEnabled,
                    onClick = {
                        webSearchEnabled = !webSearchEnabled
                        chatPreferences.edit().putBoolean("web_search_enabled_" + chat.id, webSearchEnabled).apply()
                    },
                    label = { Text("Поиск в интернете", maxLines = 1) },
                    leadingIcon = {
                        Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(17.dp))
                    },
                    modifier = Modifier.weight(1f)
                )
                PressAnimatedIconButton(
                    onClick = { showRename = true },
                    icon = Icons.Filled.Edit,
                    contentDescription = "Переименовать",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val loadedMessagesState = messages
        when {
            loadedMessagesState == null -> {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(27.dp),
                        strokeWidth = 2.4.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            else -> {
                var isMessageListTouching by remember(chat.id) { mutableStateOf(false) }
                val isAtBottom by remember(loadedMessagesState.size) {
                    derivedStateOf {
                        val layout = messageListState.layoutInfo
                        val lastVisible = layout.visibleItemsInfo.lastOrNull()
                        layout.totalItemsCount == 0 ||
                            (lastVisible?.index == layout.totalItemsCount - 1 &&
                                lastVisible.offset + lastVisible.size <= layout.viewportEndOffset)
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        state = messageListState,
                        modifier = Modifier.fillMaxSize().pointerInput(chat.id) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                isMessageListTouching = true
                                try {
                                    do {
                                        val event = awaitPointerEvent()
                                    } while (event.changes.any { it.pressed })
                                } finally {
                                    isMessageListTouching = false
                                }
                            }
                        },
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        items(loadedMessagesState, key = { it.id }) { message ->
                            val isUser = message.role == "user"
                            val attachments = AttachmentJson.decode(message.attachmentsJson)
                            val messageContent: @Composable ColumnScope.() -> Unit = {
                                if (message.content.isNotBlank()) {
                                    MessageBodyText(message.id, message.content) { url ->
                                        runCatching { uriHandler.openUri(url) }
                                            .onFailure { showNotice("Не удалось открыть ссылку") }
                                    }
                                }
                                attachments.forEach { attachment ->
                                    StoredAttachmentCard(attachment) {
                                        openStoredAttachment(context, attachment)?.let { attachmentError = it }
                                    }
                                }
                            }
                            val messageInteraction = remember(message.id) { MutableInteractionSource() }
                            var messageTouchPressed by remember(message.id) { mutableStateOf(false) }
                            val messagePressProgress by animateFloatAsState(
                                targetValue = if (messageTouchPressed) 1f else 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "message-press-progress-${message.id}"
                            )
                            val shouldAnimateEntry = hasPositionedInitialMessages &&
                                message.id !in initialMessageIds &&
                                message.id !in animatedMessageIds
                            val entryProgress = remember(message.id) {
                                Animatable(if (shouldAnimateEntry) 0f else 1f)
                            }
                            LaunchedEffect(message.id) {
                                if (shouldAnimateEntry) {
                                    entryProgress.animateTo(
                                        targetValue = 1f,
                                        animationSpec = spring(
                                            dampingRatio = 0.78f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                    animatedMessageIds = animatedMessageIds + message.id
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth().animateItem(
                                    fadeInSpec = null,
                                    placementSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    fadeOutSpec = tween(110)
                                ),
                                horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                            ) {
                                GlassPanel(
                                    modifier = Modifier.then(if (isUser) Modifier.widthIn(max = 320.dp) else Modifier.fillMaxWidth())
                                        .graphicsLayer {
                                            val progress = entryProgress.value
                                            val entryScale = 0.93f + 0.07f * progress
                                            alpha = progress
                                            // Shrink each card by a fixed physical amount, not a fixed
                                            // percentage of its full height. Expanded messages therefore
                                            // keep the same subtle press feedback as collapsed ones.
                                            scaleX = entryScale * fixedDimensionScale(
                                                size.width, messagePressShrinkPx, messagePressProgress
                                            )
                                            scaleY = entryScale * fixedDimensionScale(
                                                size.height, messagePressShrinkPx, messagePressProgress
                                            )
                                            translationY = (1f - progress) * 14.dp.toPx()
                                        }
                                        .clip(RoundedCornerShape(21.dp))
                                        // Observe the press in the Initial pass so nested text/link
                                        // controls do not steal the card's press animation.
                                        .pointerInput(message.id) {
                                            awaitEachGesture {
                                                awaitFirstDown(
                                                    requireUnconsumed = false,
                                                    pass = PointerEventPass.Initial
                                                )
                                                messageTouchPressed = true
                                                try {
                                                    do {
                                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                                    } while (event.changes.any { it.pressed })
                                                } finally {
                                                    messageTouchPressed = false
                                                }
                                            }
                                        }
                                        .combinedClickable(
                                            interactionSource = messageInteraction,
                                            indication = null,
                                            onClick = {},
                                            onLongClickLabel = "Действия с сообщением",
                                            onLongClick = { selectedMessage = message }
                                        ),
                                    cornerRadius = 21,
                                    highlighted = isUser
                                ) {
                                    Column(
                                        Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(7.dp),
                                        content = messageContent
                                    )
                                }
                            }
                        }
                        item(key = "agent-tool-progress") {
                            val progressText = agentToolProgress[chat.id]
                            Column(Modifier.fillMaxWidth()) {
                                AnimatedVisibility(
                                    visible = !progressText.isNullOrBlank(),
                                    enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                                    exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(start = 5.dp, top = 2.dp, bottom = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            Modifier.size(12.dp),
                                            strokeWidth = 1.6.dp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f)
                                        )
                                        Text(
                                            progressText.orEmpty(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                                        )
                                    }
                                }
                            }
                        }
                    }

                    androidx.compose.animation.Crossfade(
                        targetState = loadedMessagesState.isEmpty(),
                        modifier = Modifier.fillMaxSize(),
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "new-chat-welcome"
                    ) { showWelcome ->
                        if (showWelcome) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 27) {
                                    Column(
                                        Modifier.fillMaxWidth().padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(9.dp)
                                    ) {
                                        Box(
                                            Modifier.size(54.dp).clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(
                                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                                                        )
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Filled.AutoAwesome,
                                                null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(27.dp)
                                            )
                                        }
                                        Text(
                                            "С чего начнём?",
                                            color = MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "Можно написать сообщение, добавить файлы или сделать фото камерой.",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Box(Modifier.fillMaxSize()) {
                        val jumpVisible = loadedMessagesState.isNotEmpty() && !isAtBottom
                        val jumpAvailable = jumpVisible && !isMessageListTouching
                        val jumpAlpha by animateFloatAsState(
                            targetValue = if (jumpAvailable) 1f else 0f,
                            animationSpec = tween(160, easing = FastOutSlowInEasing),
                            label = "jump-to-latest-alpha"
                        )
                        val jumpScale by animateFloatAsState(
                            targetValue = if (jumpAvailable) 1f else 0.86f,
                            animationSpec = tween(180, easing = FastOutSlowInEasing),
                            label = "jump-to-latest-scale"
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            contentColor = MaterialTheme.colorScheme.primary,
                            tonalElevation = 3.dp,
                            shadowElevation = 7.dp,
                            modifier = Modifier.align(Alignment.BottomCenter)
                                .padding(bottom = 16.dp)
                                .size(46.dp)
                                .graphicsLayer {
                                    alpha = jumpAlpha
                                    scaleX = jumpScale
                                    scaleY = jumpScale
                                }
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), CircleShape)
                        ) {
                            IconButton(
                                enabled = jumpAvailable,
                                onClick = {
                                    scope.launch {
                                        if (loadedMessagesState.isNotEmpty()) {
                                            messageListState.animateScrollToItem(loadedMessagesState.lastIndex)
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(
                                    Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Перейти к последнему сообщению",
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                AnimatedVisibility(
                    visible = attachmentError != null,
                    enter = fadeIn(tween(180)) + expandVertically(animationSpec = tween(220)) + slideInVertically(tween(220)) { -it / 4 },
                    exit = fadeOut(tween(140)) + shrinkVertically(animationSpec = tween(180)),
                    label = "attachment-error"
                ) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f))
                            .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                            .padding(start = 11.dp, end = 5.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Text(attachmentError.orEmpty(), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        PressAnimatedIconButton(
                            onClick = { attachmentError = null },
                            icon = Icons.Filled.Close,
                            contentDescription = "Закрыть уведомление",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(28.dp),
                            iconModifier = Modifier.size(16.dp)
                        )
                    }
                }
                AnimatedVisibility(
                    visible = uiNotice != null,
                    enter = fadeIn(tween(180)) + expandVertically(animationSpec = tween(220)) + slideInVertically(tween(220)) { -it / 4 },
                    exit = fadeOut(tween(140)) + shrinkVertically(animationSpec = tween(180)),
                    label = "conversation-notice"
                ) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.82f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                        Text(uiNotice.orEmpty(), color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelSmall)
                    }
                }
                }
            }
                }
            }


        }

        GlassPanel(modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 9.dp), cornerRadius = 25) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (pendingAttachments.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        pendingAttachments.forEach { attachment ->
                            PendingAttachmentChip(attachment) {
                                pendingAttachments.remove(attachment)
                                attachmentStorage.delete(attachment)
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth()
                        .animateContentSize(tween(220, easing = FastOutSlowInEasing)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PressAnimatedIconButton(
                        onClick = { showAttachmentMenu = true },
                        icon = Icons.Filled.AttachFile,
                        contentDescription = "Прикрепить",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp),
                        iconModifier = Modifier.size(27.dp)
                    )
                    if (agentRunner.isToolEnabled("voice_input")) {
                        PressAnimatedIconButton(
                            onClick = {
                                if (isListening) {
                                    speechRecognizer?.stopListening()
                                } else if (ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                ) {
                                    startVoiceInput()
                                } else {
                                    microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            icon = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = if (isListening) "Остановить запись" else "Голосовой ввод",
                            tint = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                            iconModifier = Modifier.size(23.dp)
                        )
                    }
                    OutlinedTextField(
                        value = localText,
                        onValueChange = { localText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Сообщение...") },
                        shape = RoundedCornerShape(19.dp),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendCurrentMessage() }),
                        colors = auroraTextFieldColors()
                    )
                    GlowSendButton(
                        enabled = localText.isNotBlank() || pendingAttachments.isNotEmpty(),
                    ) {
                        sendCurrentMessage()
                    }
                }
            }
        }
    }
    if (showAttachmentMenu) {
        ModalBottomSheet(
            onDismissRequest = { showAttachmentMenu = false },
            sheetState = attachmentSheetState,
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
            dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)) }
        ) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text("Добавить вложение", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text("Выбери источник — можно добавить несколько файлов к одному сообщению.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AttachmentChoiceRow(Icons.Filled.PhotoLibrary, "Фото из галереи", "Выбрать одно или несколько изображений") {
                    scope.launch {
                        attachmentSheetState.hide()
                        showAttachmentMenu = false
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                }
                AttachmentChoiceRow(Icons.Filled.PhotoCamera, "Сделать фото", "Открыть камеру и приложить снимок") {
                    scope.launch {
                        attachmentSheetState.hide()
                        showAttachmentMenu = false
                        launchCamera()
                    }
                }
                AttachmentChoiceRow(Icons.Filled.InsertDriveFile, "Прикрепить файл", "Документы, архивы и другие файлы") {
                    scope.launch {
                        attachmentSheetState.hide()
                        showAttachmentMenu = false
                        documentPicker.launch(arrayOf("*/*"))
                    }
                }
            }
        }
    }
    selectedMessage?.let { messageForActions ->
        ModalBottomSheet(
            onDismissRequest = { selectedMessage = null },
            sheetState = messageActionSheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
            dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)) }
        ) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding()
                    .padding(horizontal = 18.dp).padding(bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Действия с сообщением",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    messageForActions.content.ifBlank { "Сообщение с вложением" },
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (messageForActions.content.isNotBlank()) {
                    if (agentRunner.isToolEnabled("voice_output")) {
                        MessageActionOption(
                            icon = Icons.Filled.VolumeUp,
                            title = "Озвучить текст",
                            description = "Прочитать содержимое сообщения голосом"
                        ) {
                            scope.launch {
                                messageActionSheetState.hide()
                                selectedMessage = null
                                val language = textToSpeech.setLanguage(Locale.getDefault())
                                if (!ttsReady || language == TextToSpeech.LANG_MISSING_DATA ||
                                    language == TextToSpeech.LANG_NOT_SUPPORTED
                                ) {
                                    showNotice("Синтез речи недоступен для выбранного языка.")
                                } else {
                                    textToSpeech.speak(
                                        messageForActions.content,
                                        TextToSpeech.QUEUE_FLUSH,
                                        null,
                                        "aidroid-message-${messageForActions.id}"
                                    )
                                    showNotice("Чтение сообщения запущено")
                                }
                            }
                        }
                    }
                    MessageActionOption(
                        icon = Icons.Filled.TextFields,
                        title = "Выделить текст",
                        description = "Открыть текст целиком и выбрать нужный фрагмент"
                    ) {
                        scope.launch {
                            messageActionSheetState.hide()
                            selectedMessage = null
                            textSelectionMessage = messageForActions
                        }
                    }
                    MessageActionOption(
                        icon = Icons.Filled.ContentCopy,
                        title = "Копировать текст",
                        description = "Скопировать содержимое сообщения"
                    ) {
                        scope.launch {
                            messageActionSheetState.hide()
                            selectedMessage = null
                            clipboard.setPrimaryClip(
                                ClipData.newPlainText("Aidroid message", messageForActions.content)
                            )
                            showNotice("Сообщение скопировано")
                        }
                    }
                }
                MessageActionOption(
                    icon = Icons.Filled.DeleteOutline,
                    title = "Удалить сообщение",
                    description = "Удалить сообщение и его вложения",
                    destructive = true
                ) {
                    scope.launch {
                        messageActionSheetState.hide()
                        selectedMessage = null
                        try {
                            onDeleteMessage(messageForActions)
                            showNotice("Сообщение удалено")
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            attachmentError = "Не удалось удалить сообщение: ${error.message ?: "ошибка хранилища"}"
                        }
                    }
                }
            }
        }
    }

    textSelectionMessage?.let { messageForTextSelection ->
        Dialog(
            onDismissRequest = { textSelectionMessage = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(180)) +
                    slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 12 } +
                    scaleIn(initialScale = 0.975f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.985f, animationSpec = tween(140)),
                label = "message-text-selection-screen"
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    Column(
                        Modifier.fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PressAnimatedIconButton(
                                onClick = { textSelectionMessage = null },
                                icon = Icons.Filled.ArrowBack,
                                contentDescription = "Назад",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Выделение текста",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "Зажми текст и выбери нужный фрагмент",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            PressAnimatedIconButton(
                                onClick = {
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText("Aidroid message", messageForTextSelection.content)
                                    )
                                    showNotice("Текст скопирован")
                                    textSelectionMessage = null
                                },
                                icon = Icons.Filled.ContentCopy,
                                contentDescription = "Копировать весь текст",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        GlassPanel(
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 25
                        ) {
                            Column(
                                Modifier.fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(20.dp)
                            ) {
                                SelectionContainer {
                                    Text(
                                        messageForTextSelection.content,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRename) {
        var title by remember(chat.id) { mutableStateOf(chat.title) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Название чата", color = MaterialTheme.colorScheme.onSurface) },
            text = { OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true, colors = auroraTextFieldColors()) },
            confirmButton = { PressAnimatedTextButton("Сохранить") { onRename(title); showRename = false } },
            dismissButton = { PressAnimatedTextButton("Отмена") { showRename = false } },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
            tonalElevation = 0.dp
        )
    }
}

@Composable
private fun AttachmentChoiceRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(19.dp))
            .background(if (MaterialTheme.colorScheme.background.red < 0.2f) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f) else MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f), RoundedCornerShape(19.dp))
            .pressScaleClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MessageActionOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                color = if (destructive) tint else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MessageBodyText(
    messageId: Long,
    content: String,
    onOpenLink: (String) -> Unit
) {
    val blocks = remember(messageId, content) { parseMarkdownMessage(content) }
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownMessageBlock.Heading -> {
                    val headingStyle = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    MarkdownInlineText(
                        text = block.text,
                        onOpenLink = onOpenLink,
                        style = headingStyle.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            lineHeight = headingStyle.lineHeight
                        )
                    )
                }
                is MarkdownMessageBlock.Paragraph -> {
                    MarkdownInlineText(
                        text = block.text,
                        onOpenLink = onOpenLink,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 23.sp
                        )
                    )
                }
                is MarkdownMessageBlock.Bullet -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            Modifier.padding(top = 14.dp).size(6.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        )
                        MarkdownInlineText(
                            text = block.text,
                            onOpenLink = onOpenLink,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 23.sp
                            )
                        )
                    }
                }
                is MarkdownMessageBlock.Numbered -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            "${block.number}.",
                            modifier = Modifier.widthIn(min = 22.dp),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        MarkdownInlineText(
                            text = block.text,
                            onOpenLink = onOpenLink,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 23.sp
                            )
                        )
                    }
                }
                is MarkdownMessageBlock.Quote -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            Modifier.width(3.dp).heightIn(min = 24.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.72f), RoundedCornerShape(3.dp))
                        )
                        MarkdownInlineText(
                            text = block.text,
                            onOpenLink = onOpenLink,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 22.sp
                            )
                        )
                    }
                }
                is MarkdownMessageBlock.Code -> {
                    MarkdownCodeBlock(block.language, block.text)
                }
                MarkdownMessageBlock.Divider -> {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
                }
            }
        }
    }
}

@Composable
private fun MarkdownInlineText(
    text: String,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium
) {
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBackground = MaterialTheme.colorScheme.surfaceVariant
    val codeForeground = MaterialTheme.colorScheme.onSurface
    val annotated = remember(text, linkColor, codeBackground, codeForeground) {
        buildMessageAnnotatedString(
            text = text,
            linkColor = linkColor,
            codeBackground = codeBackground,
            codeForeground = codeForeground,
            onOpenLink = onOpenLink
        )
    }
    Text(text = annotated, modifier = modifier, style = style)
}

@Composable
private fun MarkdownCodeBlock(language: String, code: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = remember(context) {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.66f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.20f)
        )
    ) {
        Column(
            Modifier.fillMaxWidth().padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    language.ifBlank { "КОД" }.uppercase(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = {
                        clipboard.setPrimaryClip(ClipData.newPlainText("code", code))
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Filled.ContentCopy,
                        contentDescription = "Копировать код",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            SelectionContainer {
                Text(
                    code.ifBlank { " " },
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp)
                )
            }
        }
    }
}

private val inlineMarkdownPattern = Regex(
    """(\*\*(.+?)\*\*|__(.+?)__|(?<!\*)\*([^*]+)\*(?!\*)|(?<!_)_([^_]+)_(?!_)|`([^`]+)`|\[([^\]]+)\]\((https?://[^)\s]+)\)|(https?://[^\s<>]+))""",
    RegexOption.IGNORE_CASE
)

private fun buildMessageAnnotatedString(
    text: String,
    linkColor: Color,
    codeBackground: Color,
    codeForeground: Color,
    onOpenLink: (String) -> Unit
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    inlineMarkdownPattern.findAll(text).forEach { match ->
        append(text.substring(cursor, match.range.first))
        val groups = match.groupValues
        when {
            groups[2].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(groups[2]) }
            groups[3].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(groups[3]) }
            groups[4].isNotEmpty() -> withStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) { append(groups[4]) }
            groups[5].isNotEmpty() -> withStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) { append(groups[5]) }
            groups[6].isNotEmpty() -> withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    background = codeBackground,
                    color = codeForeground
                )
            ) { append(groups[6]) }
            groups[7].isNotEmpty() && groups[8].isNotEmpty() -> {
                val url = groups[8].trimEnd('.', ',', '!', '?', ';', ':', ')', ']', '}')
                appendMarkdownLink(groups[7], url, linkColor, onOpenLink)
            }
            groups[9].isNotEmpty() -> {
                val raw = groups[9]
                val url = raw.trimEnd('.', ',', '!', '?', ';', ':', ')', ']', '}')
                if (url.isNotEmpty()) {
                    appendMarkdownLink(url, url, linkColor, onOpenLink)
                    append(raw.removePrefix(url))
                } else {
                    append(raw)
                }
            }
        }
        cursor = match.range.last + 1
    }
    append(text.substring(cursor))
}

private fun androidx.compose.ui.text.AnnotatedString.Builder.appendMarkdownLink(
    label: String,
    url: String,
    linkColor: Color,
    onOpenLink: (String) -> Unit
) {
    if (url.isBlank()) {
        append(label)
        return
    }
    val link = LinkAnnotation.Url(
        url,
        TextLinkStyles(
            style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)
        )
    ) { clicked ->
        onOpenLink((clicked as LinkAnnotation.Url).url)
    }
    withLink(link) { append(label) }
}

@Composable
private fun auroraTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.68f),
    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.32f),
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    cursorColor = MaterialTheme.colorScheme.primary
)

private const val MAX_MESSAGE_ATTACHMENTS = 10
private const val MAX_MESSAGE_TOTAL_BYTES = 50L * 1024L * 1024L
private const val MAX_SINGLE_ATTACHMENT_BYTES = 25L * 1024L * 1024L

@Composable
private fun PendingAttachmentChip(attachment: StoredAttachment, onRemove: () -> Unit) {
    Row(
        Modifier.widthIn(max = 210.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (MaterialTheme.colorScheme.background.red < 0.2f) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f) else MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .padding(start = 9.dp, end = 3.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            if (attachment.mimeType.startsWith("image/")) Icons.Filled.Image else Icons.Filled.InsertDriveFile,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Column(Modifier.weight(1f, fill = false)) {
            Text(attachment.displayName, maxLines = 1, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(formatAttachmentSize(attachment.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PressAnimatedIconButton(
            onClick = onRemove,
            icon = Icons.Filled.Close,
            contentDescription = "Убрать вложение",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(28.dp),
            iconModifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun StoredAttachmentCard(attachment: StoredAttachment, onClick: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val imageBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, key1 = attachment.relativePath) {
        if (attachment.mimeType.startsWith("image/")) {
            value = withContext(Dispatchers.IO) {
                val file = File(context.filesDir, attachment.relativePath)
                if (!file.isFile) null else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    val sample = maxOf(1, minOf(bounds.outWidth / 480, bounds.outHeight / 360))
                    val options = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap()
                }
            }
        }
    }
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(if (MaterialTheme.colorScheme.background.red < 0.2f) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f) else MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f), RoundedCornerShape(15.dp))
            .pressScaleClickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap!!,
                contentDescription = attachment.displayName,
                modifier = Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (attachment.mimeType.startsWith("image/")) Icons.Filled.Image else Icons.Filled.InsertDriveFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(attachment.displayName, maxLines = 1, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text("${attachment.mimeType} · ${formatAttachmentSize(attachment.sizeBytes)}", maxLines = 1, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Filled.OpenInNew, contentDescription = "Открыть файл", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
    }
}

private fun formatAttachmentSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes Б"
    bytes < 1024L * 1024L -> "${bytes / 1024L} КБ"
    else -> String.format(java.util.Locale.getDefault(), "%.1f МБ", bytes / (1024.0 * 1024.0))
}

private fun openStoredAttachment(context: android.content.Context, attachment: StoredAttachment): String? {
    return try {
        val file = File(context.filesDir, attachment.relativePath)
        if (!file.isFile) {
            "Файл не найден в хранилище приложения."
        } else {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val viewIntent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, attachment.mimeType)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(Intent.createChooser(viewIntent, "Открыть вложение"))
            null
        }
    } catch (error: ActivityNotFoundException) {
        "На устройстве нет приложения для этого типа файла."
    } catch (error: Exception) {
        "Не удалось открыть файл: ${error.message ?: "неизвестная ошибка"}"
    }
}

@Composable
private fun PressAnimatedIconButton(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = tween(165, easing = FastOutSlowInEasing),
        label = "icon-button-press-scale"
    )
    IconButton(
        onClick = onClick,
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        interactionSource = interaction
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = iconModifier)
    }
}

@Composable
private fun PressAnimatedTextButton(
    text: String,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(165, easing = FastOutSlowInEasing),
        label = "text-button-press-scale"
    )
    TextButton(
        onClick = onClick,
        colors = colors,
        modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        interactionSource = interaction
    ) {
        Text(text)
    }
}

@Composable
private fun Modifier.pressScaleClickable(
    onClick: () -> Unit,
    pressedScale: Float = 0.965f,
    enabled: Boolean = true
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "shared-press-scale"
    )
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick)
}

@Composable
private fun GlowSendButton(enabled: Boolean, loading: Boolean = false, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val elevation by animateDpAsState(if (enabled || loading) 16.dp else 2.dp, tween(260), label = "send-glow")
    val scale by animateFloatAsState(if (pressed) 0.90f else 1f, tween(150), label = "send-scale")
    Box(
        Modifier.size(51.dp).graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(elevation, CircleShape, clip = false)
            .clip(CircleShape)
            .background(
                if (enabled) Brush.linearGradient(
                    listOf(
                        Color(0xFFDCCBFF).copy(alpha = 0.90f),
                        Violet.copy(alpha = 0.88f),
                        Color(0xFF7654C8).copy(alpha = 0.90f)
                    )
                ) else Brush.linearGradient(listOf(Color(0xFFAAA3B8), Color(0xFF827B91))),
                CircleShape
            )
            .border(1.dp, Color.White.copy(alpha = if (enabled) 0.78f else 0.30f), CircleShape)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = loading,
            transitionSpec = {
                (fadeIn(tween(150)) + scaleIn(initialScale = 0.72f, animationSpec = tween(180)))
                    .togetherWith(fadeOut(tween(110)) + scaleOut(targetScale = 0.72f, animationSpec = tween(150)))
            },
            label = "send-button-content"
        ) { sending ->
            if (sending) {
                CircularProgressIndicator(modifier = Modifier.size(19.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Filled.Send, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}
@Composable
private fun PlaceholderScreen(title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Column(Modifier.fillMaxSize().padding(19.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(title, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 28) {
            Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier.size(54.dp).clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)))),
                    contentAlignment = Alignment.Center
                ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(27.dp)) }
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("РАЗДЕЛ В РАЗРАБОТКЕ", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall, letterSpacing = 1.4.sp)
            }
        }
    }
}
@Composable
private fun SettingsScreen(
    darkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    profile: AccountProfile,
    onOpenAccount: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
        Text("Настройки", color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        GlassPanel(
            modifier = Modifier.fillMaxWidth().pressScaleClickable(onClick = onOpenAccount),
            cornerRadius = 24
        ) {
            Row(
                Modifier.fillMaxWidth().padding(17.dp),
                horizontalArrangement = Arrangement.spacedBy(13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileAvatar(
                    source = if (profile.isSignedIn) {
                        profile.avatarUri.ifBlank { profile.cloudAvatarUrl.ifBlank { profile.googlePhotoUrl } }
                    } else "",
                    displayName = profile.displayName,
                    modifier = Modifier.size(51.dp),
                    onClick = onOpenAccount
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Аккаунт", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (profile.isSignedIn) profile.displayName.ifBlank { "Мой профиль" }
                        else "Вход через Google или локально",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (profile.isSignedIn) {
                        Text(
                            if (profile.accountType == "google") "GOOGLE" else "ЛОКАЛЬНЫЙ ПРОФИЛЬ",
                            color = MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.sp
                        )
                    }
                }
                Icon(Icons.Filled.ChevronRight, contentDescription = "Открыть аккаунт", tint = MaterialTheme.colorScheme.primary)
            }
        }
        GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 24) {
            Row(
                Modifier.fillMaxWidth().padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Тёмная тема", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    Text("Переключение между Aurora Dark и Aurora Light", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = darkTheme, onCheckedChange = onThemeChange)
            }
        }
        InfoCard(
            Icons.Filled.Security,
            "Локальное хранение",
            "Чаты доступны офлайн в Room. После входа через Google текстовая история и профиль синхронизируются через Firebase; файлы вложений пока остаются на устройстве."
        )
        InfoCard(Icons.Filled.Info, "О приложении", "Aidroid Remaster · ${BuildConfig.VERSION_NAME} · Aurora UI")
    }
}
@Composable
private fun AccountScreen(
    profile: AccountProfile,
    googleLoading: Boolean,
    googleReady: Boolean,
    syncLoading: Boolean,
    syncStatus: String?,
    errorMessage: String?,
    onSyncNow: () -> Unit,
    onBack: () -> Unit,
    onProfileChange: (AccountProfile) -> Unit,
    onLocalContinue: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PressAnimatedIconButton(
                onClick = onBack,
                icon = Icons.Filled.ArrowBack,
                contentDescription = "Назад к настройкам",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(42.dp),
                iconModifier = Modifier.size(21.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (profile.isSignedIn) "Мой профиль" else "Аккаунт",
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (profile.isSignedIn) "Управление профилем и данными" else "Выбери удобный способ входа",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        AnimatedContent(
            targetState = profile.isSignedIn,
            transitionSpec = {
                (fadeIn(tween(190)) + scaleIn(initialScale = 0.975f, animationSpec = tween(220)))
                    .togetherWith(fadeOut(tween(130)) + scaleOut(targetScale = 0.985f, animationSpec = tween(150)))
            },
            label = "account-content"
        ) { signedIn ->
            if (signedIn) {
                ProfileEditor(
                    profile = profile,
                    syncLoading = syncLoading,
                    syncStatus = syncStatus,
                    onSyncNow = onSyncNow,
                    onProfileChange = onProfileChange,
                    onSignOut = onSignOut
                )
            } else {
                AccountSignInOptions(
                    loading = googleLoading,
                    googleReady = googleReady,
                    errorMessage = errorMessage,
                    onGoogleSignIn = onGoogleSignIn,
                    onLocalContinue = onLocalContinue
                )
            }
        }
    }
}

@Composable
private fun AccountSignInOptions(
    loading: Boolean,
    googleReady: Boolean,
    errorMessage: String?,
    onGoogleSignIn: () -> Unit,
    onLocalContinue: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 28, highlighted = true) {
            Column(
                Modifier.fillMaxWidth().padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Box(
                    Modifier.size(76.dp).clip(RoundedCornerShape(25.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                                )
                            )
                        )
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), RoundedCornerShape(25.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(37.dp))
                }
                Text(
                    "Твой профиль в Aidroid",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Войди через Google или создай локальный профиль. Приложение продолжит работать и без регистрации.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
                AccountPrimaryButton(
                    text = when {
                        loading -> "Подключаем Google..."
                        googleReady -> "Продолжить с Google"
                        else -> "Google пока не настроен"
                    },
                    icon = Icons.Filled.AccountCircle,
                    enabled = !loading && googleReady,
                    loading = loading,
                    onClick = onGoogleSignIn
                )
                if (!googleReady) {
                    Text(
                        "Для выбора аккаунта и облачной синхронизации нужно подключить OAuth и Firebase. Настройка описана в docs/GOOGLE_AUTH_SETUP.md.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                AccountSecondaryButton(
                    text = "Продолжить локально",
                    icon = Icons.Filled.PersonOutline,
                    enabled = !loading,
                    onClick = onLocalContinue
                )
                Text(
                    "Локальный профиль хранится только на этом устройстве.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
        AnimatedVisibility(
            visible = !errorMessage.isNullOrBlank(),
            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(150))
        ) {
            GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 18) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileEditor(
    profile: AccountProfile,
    syncLoading: Boolean,
    syncStatus: String?,
    onSyncNow: () -> Unit,
    onProfileChange: (AccountProfile) -> Unit,
    onSignOut: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some photo picker providers grant a temporary permission only.
            }
            onProfileChange(
                profile.copy(
                    avatarUri = uri.toString(),
                    googlePhotoUrl = "",
                    cloudAvatarUrl = "",
                    syncedAvatarUri = ""
                )
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 27, highlighted = true) {
            Column(
                Modifier.fillMaxWidth().padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    ProfileAvatar(
                        source = profile.avatarUri.ifBlank { profile.cloudAvatarUrl.ifBlank { profile.googlePhotoUrl } },
                        displayName = profile.displayName,
                        modifier = Modifier.size(94.dp),
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    )
                    Box(
                        Modifier.size(30.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            .pressScaleClickable(onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Изменить аватар", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(15.dp))
                    }
                }
                Text(
                    profile.displayName.ifBlank { "Пользователь" },
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (profile.accountType == "google") "GOOGLE-ПРОФИЛЬ" else "ЛОКАЛЬНЫЙ ПРОФИЛЬ",
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.4.sp
                )
            }
        }

        GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 24) {
            Column(
                Modifier.fillMaxWidth().padding(17.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Основная информация", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = profile.displayName,
                    onValueChange = { onProfileChange(profile.copy(displayName = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Имя") },
                    leadingIcon = { Icon(Icons.Filled.Person, null) },
                    colors = auroraTextFieldColors()
                )
                OutlinedTextField(
                    value = profile.username,
                    onValueChange = { onProfileChange(profile.copy(username = it.filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(24))) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Имя пользователя") },
                    leadingIcon = { Text("@", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                    colors = auroraTextFieldColors()
                )
                OutlinedTextField(
                    value = profile.status,
                    onValueChange = { onProfileChange(profile.copy(status = it.take(48))) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Статус") },
                    leadingIcon = { Icon(Icons.Filled.Circle, null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.secondary) },
                    colors = auroraTextFieldColors()
                )
                OutlinedTextField(
                    value = profile.bio,
                    onValueChange = { onProfileChange(profile.copy(bio = it.take(180))) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    label = { Text("О себе") },
                    colors = auroraTextFieldColors()
                )
            }
        }

        if (profile.email.isNotBlank()) {
            GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 22) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.MailOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Google-аккаунт", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        Text(profile.email, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(Icons.Filled.AccountCircle, contentDescription = "Google account", tint = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        if (profile.accountType == "google") {
            GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 23, highlighted = true) {
                Column(
                    Modifier.fillMaxWidth().padding(17.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Icon(Icons.Filled.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Облачная синхронизация", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        "Профиль и история текстовых чатов сохраняются в твоём Firebase-аккаунте и доступны на других устройствах.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    AccountSecondaryButton(
                        text = if (syncLoading) "Синхронизируем..." else "Синхронизировать сейчас",
                        icon = Icons.Filled.Sync,
                        enabled = !syncLoading,
                        onClick = onSyncNow
                    )
                    AnimatedVisibility(
                        visible = !syncStatus.isNullOrBlank(),
                        enter = fadeIn(tween(160)) + expandVertically(tween(180)),
                        exit = fadeOut(tween(120)) + shrinkVertically(tween(140))
                    ) {
                        Text(
                            syncStatus.orEmpty(),
                            color = MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        } else {
            InfoCard(
                Icons.Filled.Security,
                "Локальный профиль",
                "Имя, статус и аватар хранятся на этом устройстве. Вход через Google включает облачную синхронизацию."
            )
        }
        AccountSecondaryButton(
            text = "Выйти из аккаунта",
            icon = Icons.Filled.Logout,
            onClick = onSignOut
        )
    }
}

@Composable
private fun ProfileAvatar(
    source: String,
    displayName: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val image by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        key1 = source
    ) {
        value = if (source.isBlank()) null else withContext(Dispatchers.IO) {
            try {
                val parsed = Uri.parse(source)
                when (parsed.scheme?.lowercase()) {
                    "content", "file" -> context.contentResolver.openInputStream(parsed)?.use {
                        BitmapFactory.decodeStream(it)?.asImageBitmap()
                    }
                    "http", "https" -> {
                        val connection = URL(source).openConnection() as HttpURLConnection
                        try {
                            connection.connectTimeout = 5000
                            connection.readTimeout = 5000
                            connection.instanceFollowRedirects = true
                            connection.inputStream.use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
                        } finally {
                            connection.disconnect()
                        }
                    }
                    else -> null
                }
            } catch (_: Exception) {
                null
            }
        }
    }
    Box(
        modifier.clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.36f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.20f)
                    )
                )
            )
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f), CircleShape)
            .pressScaleClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (image != null) {
            Image(
                bitmap = image!!,
                contentDescription = "Аватар профиля",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            val initials = displayName.trim().split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.take(1).uppercase() }
                .ifBlank { "A" }
            Text(initials, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AccountPrimaryButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean = true,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "account-primary-scale"
    )
    Box(
        Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFD4C2FF), Violet, Color(0xFF7654C8))))
            .border(1.dp, Color.White.copy(alpha = 0.46f), RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 17.dp, vertical = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (loading) CircularProgressIndicator(modifier = Modifier.size(19.dp), color = Color.White, strokeWidth = 2.dp)
            else Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Text(text, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AccountSecondaryButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = tween(160),
        label = "account-secondary-scale"
    )
    Box(
        Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.28f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 17.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(text, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        val next = current.baseContext
        if (next === current) break
        current = next
    }
    return current as? Activity
}

@Composable
private fun InfoCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, description: String) {
    GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 23) {
        Row(
            Modifier.fillMaxWidth().padding(17.dp),
            horizontalArrangement = Arrangement.spacedBy(13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(43.dp).clip(RoundedCornerShape(15.dp))
                    .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)))),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp)) }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}