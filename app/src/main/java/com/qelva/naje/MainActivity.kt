package com.qelva.naje

import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.tasks.await
import androidx.compose.foundation.shape.CircleShape
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment

import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/** Opens the main navigation side drawer from any chat or studio header. */
val LocalOpenDrawer = staticCompositionLocalOf<(() -> Unit)?> { null }

val Ink @Composable get() = MaterialTheme.colorScheme.onSurface
val Muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val Line @Composable get() = MaterialTheme.colorScheme.outlineVariant
val Raised @Composable get() = MaterialTheme.colorScheme.surfaceContainerHigh
val Bar @Composable get() = MaterialTheme.colorScheme.surface
val Accent @Composable get() = MaterialTheme.colorScheme.primary
/* Paper (screen) < Tile (cards, composer, sheets); Field = filled inputs / unselected options. */
val Paper @Composable get() = MaterialTheme.colorScheme.background
val Tile @Composable get() = MaterialTheme.colorScheme.surface
val Field @Composable get() = MaterialTheme.colorScheme.surfaceVariant
val Pop @Composable get() = MaterialTheme.colorScheme.surfaceContainer
/** §A group card tone (F0F0EE / 1F1F22): grouped rows sit on this, no dividers. */
val Group @Composable get() = MaterialTheme.colorScheme.surfaceContainerLow
/* Room (page #F7F7F7) → slip (white cards, composer, sheets) → well (inputs, unselected). */
val LightC = lightColorScheme(primary = Room.inkL, onPrimary = Room.slipL, primaryContainer = Room.wellL, onPrimaryContainer = Room.inkL,
    background = Room.pageL, onBackground = Room.inkL, surface = Room.slipL, onSurface = Room.inkL, onSurfaceVariant = Room.muteL, outlineVariant = Room.edgeL,
    outline = Color(0xFFBDBDBD), surfaceContainerHigh = Room.wellL, surfaceContainer = Room.slipL, surfaceContainerLow = Color(0xFFEEEEEE), surfaceContainerLowest = Color(0xFFE8E8E8), surfaceVariant = Room.wellL, surfaceDim = Color(0xFFE8E8E8), surfaceBright = Room.slipL, surfaceContainerHighest = Color(0xFFE0E0E0), surfaceTint = Color.Transparent,
    secondaryContainer = Color(0xFFEEEEEE), onSecondaryContainer = Room.inkL, error = Color(0xFFB3261E))
val DarkC = darkColorScheme(primary = Room.inkD, onPrimary = Room.pageD, primaryContainer = Room.wellD, onPrimaryContainer = Room.inkD,
    background = Room.pageD, onBackground = Room.inkD, surface = Room.slipD, onSurface = Room.inkD, onSurfaceVariant = Room.muteD, outlineVariant = Room.edgeD,
    outline = Room.edgeD, surfaceContainerHigh = Room.wellD, surfaceContainer = Room.slipD, surfaceContainerLow = Room.slipD, surfaceContainerLowest = Room.pageD, surfaceVariant = Room.slipD, surfaceDim = Room.pageD, surfaceBright = Room.wellD, surfaceContainerHighest = Room.edgeD, surfaceTint = Color.Transparent,
    secondaryContainer = Room.wellD, onSecondaryContainer = Room.inkD, error = Color(0xFFF2B8B5))
val Cairo: androidx.compose.ui.text.font.FontFamily = androidx.compose.ui.text.font.FontFamily.Default
val NajeType = Typography().let { t -> fun androidx.compose.ui.text.TextStyle.c() = copy(fontFamily = Cairo, letterSpacing = 0.sp) // f9: Arabic never gets tracking (breaks joining)
    t.copy(displaySmall = t.displaySmall.c(), headlineLarge = t.headlineLarge.c(), headlineMedium = t.headlineMedium.c(),
    headlineSmall = t.headlineSmall.c().copy(fontSize = 28.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
    titleLarge = t.titleLarge.c().copy(fontWeight = FontWeight.Bold), titleMedium = t.titleMedium.c().copy(fontSize = 17.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = t.titleSmall.c().copy(lineHeight = 22.sp), bodyLarge = t.bodyLarge.c().copy(fontSize = 16.sp, lineHeight = 28.sp), bodyMedium = t.bodyMedium.c().copy(fontSize = 14.sp, lineHeight = 23.sp),
    bodySmall = t.bodySmall.c().copy(lineHeight = 20.sp), labelLarge = t.labelLarge.c().copy(fontWeight = FontWeight.SemiBold), labelMedium = t.labelMedium.c(), labelSmall = t.labelSmall.c()) }

enum class Tab(private val k: Int) { Chat(R.string.s_4447dd0d), Studios(R.string.s_70f1b78c), Files(R.string.s_340ba91b), Account(R.string.s_c0f5269a); val label: String get() = tr(k) }

class MainActivity : ComponentActivity() {
    private var skipEntry = false
    override fun attachBaseContext(base: android.content.Context) { L10n.adopt(base); super.attachBaseContext(L10n.wrap(base)) }
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig); L10n.onSystemConfigurationChanged(this)
    }

    /** Every time the app comes to the front: wake the server (and refresh the sign-in token) before the first message. */
    override fun onStart() { super.onStart(); if (!BuildConfig.DEBUG || intent?.getBooleanExtra("preview", false) != true) Backend.warm() }
    override fun onPause() { super.onPause(); NajeWidget.refresh(this) }

    override fun onCreate(s: Bundle?) {
        installSplashScreen(); super.onCreate(s); enableEdgeToEdge(); Billing.init(this)
        Backend.init(this)
        LastChat.recreated = (s != null); skipEntry = s != null
        // Debug-only preview mode: renders auth-gated screens with clearly-marked sample data (for screenshots).
        val preview = BuildConfig.DEBUG && intent.getBooleanExtra("preview", false)
        // Release builds ignore screen/studio/draft/dark/type extras: MainActivity is
        // exported, so any outside app could otherwise force sample data, the login
        // screen or a theme on a real user. SystemEntry.consume() reads its own
        // naje_link/url extras separately and is unaffected.
        val args = resolveStartArgs(preview, intent.getStringExtra("screen"), intent.getStringExtra("studio"), intent.getStringExtra("draft"),
            if (intent.hasExtra("dark")) intent.getBooleanExtra("dark", false) else null, intent.getStringExtra("type"))
        PreviewFlags.admin = preview && intent.getBooleanExtra("admin", false)
        if (preview) applyPreviewFlags()
        // Debug-only: render every agent-tool surface with sample data for screenshots.
        if (preview && args.screen == "agent-tools") AgentUiFlags.setAllForPreview()
        takeLink(intent)
        // «ضبط الواجهة الرئيسية للتطبيق»: only a plain launcher start (no deep link,
        // shortcut, share, preview extras or recreation) may open the assistant.
        AssistantStartLaunch.arm(
            s == null && !preview && intent.data == null &&
                intent.getStringExtra("naje_link") == null && intent.getStringExtra("url") == null &&
                intent.action != android.content.Intent.ACTION_SEND && intent.action != android.content.Intent.ACTION_SEND_MULTIPLE &&
                intent.action != android.content.Intent.ACTION_ASSIST &&
                DeepLink.pending.value == null && SystemEntry.route.value == null &&
                BotApprovalDeepLink.pending.value == null && BotConnectorDeepLink.pending.value == null
        )
        setContent { NajeRoot(preview, args) }
    }
    override fun onNewIntent(i: android.content.Intent) { super.onNewIntent(i); setIntent(i); takeLink(i) }
    private fun takeLink(i: android.content.Intent?) {
        BotApprovalDeepLink.parseIntent(i)?.let {
            BotApprovalDeepLink.pending.value = it
            return
        }
        BotConnectorDeepLink.parseIntent(i)?.let {
            BotConnectorDeepLink.pending.value = it
            return
        }
        (i?.getStringExtra("naje_link") ?: i?.getStringExtra("url"))?.let { DeepLink.pending.value = it }
        if (skipEntry) skipEntry = false else SystemEntry.consume(this, i)
    }
}

/** Push tap / deep link → feature or chat. Routes: naje-build/build -> build; naje-agent/agent -> agent; dev/naje-developer/developer -> developer; ui/ui-design -> uidesign. */
val DeepLinkTarget = mutableStateOf<Pair<String, String>?>(null)
object DeepLink {
    val pending = mutableStateOf<String?>(null)
    fun studioFromPath(path: String?): String? {
        val p = path.orEmpty().trim('/').lowercase()
        return when {
            p == "naje-build" || p == "build" -> "build"
            p == "naje-agent" || p == "naje-agent-core" || p == "agent" -> "agent"
            p == "dev" || p == "naje-developer" || p == "developer" -> "developer"
            p == "ui" || p == "ui-design" || p == "uidesign" -> "uidesign"
            p == "pro" || p == "naje-pro" || p == "najePro" || p == "creative-ai-pro" -> "pro"
            p == "creative" || p == "creatively" || p == "creative-studio" -> "creative"
            p == "learn" || p == "naje-learn" || p == "najeLearn" -> "learn"
            p == "brand" || p == "naje-brand" || p == "najeBrand" -> "brand"
            // Naje Motion stays server-gated downstream (resolveStudio checks UserFlags.motion).
            p == "ident" || p == "naje-ident" || p == "motion" || p == "naje-motion" -> "ident"
            else -> null
        }
    }
    /** Never throws: broken / non-hierarchical links (mailto:, garbage) resolve to null. */
    suspend fun resolveChat(link: String): Pair<String, String>? = runCatching {
        val u = android.net.Uri.parse(if (link.startsWith("/")) "https://x$link" else link)
        if (!u.isHierarchical) return null
        // naje://brand?chat=… carries the studio in the host, https links in the path.
        val pathStudio = studioFromPath(runCatching { u.path }.getOrNull())
            ?: studioFromPath(runCatching { "/" + u.host.orEmpty() }.getOrNull())
        val chatId = runCatching { u.getQueryParameter("chat") ?: u.getQueryParameter("chatId") }.getOrNull()
        if (!chatId.isNullOrBlank()) return chatId to (pathStudio ?: "text")
        val mid = runCatching { u.getQueryParameter("mission") }.getOrNull()
        if (mid != null) {
            val chat = runCatching { Backend.fsGet("autonoma_missions", mid).optString("chatId") }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
            return chat to "agent"
        }
        if (pathStudio != null) return "" to pathStudio
        return null
    }.getOrNull()
}
data class StartArgs(val screen: String? = null, val studio: String? = null, val draft: String = "", val dark: Boolean? = null, val chatType: String? = null)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun NajeRoot(preview: Boolean, args: StartArgs) {
    val ctx = LocalContext.current
    // A recreated activity can start before this composition's lifecycle observer exists, so check once here too.
    remember { Prefs.hydrate(ctx); NajeAccent.load(ctx); AppLock.onForeground(preview) }
    WorkKeeper.Watch()
    var theme by remember { mutableStateOf(Local.theme(ctx)) }
    val dark = args.dark ?: when (theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    // Edge-to-edge picks icon color from the system theme; the app theme can differ, so keep the bars legible.
    val barHost = LocalView.current
    SideEffect {
        val window = ctx.findActivity()?.window ?: return@SideEffect
        val bars = androidx.core.view.WindowCompat.getInsetsController(window, barHost)
        bars.isAppearanceLightStatusBars = !dark
        bars.isAppearanceLightNavigationBars = !dark
    }
    // DETAILS #211 — pause ink motion when the activity leaves the foreground
    val life = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(life) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            when (e) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> {
                    MotionClock.foreground = true
                    if (!preview) BgGenJobs.nudge(ctx)
                    AppLock.onForeground(preview)
                }
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> { MotionClock.foreground = false; if (!preview) LastChat.markLeft(ctx); AppLock.onBackground(ctx.findActivity(), preview) }
                else -> {}
            }
        }
        life.addObserver(obs)
        onDispose { life.removeObserver(obs) }
    }
    CompositionLocalProvider(LocalLayoutDirection provides Lang.layoutDirection, LocalStill provides preview) {
        val scheme = if (dark) DarkC else LightC
        MaterialTheme(colorScheme = scheme, typography = NajeType) {
            val sysDensity = LocalDensity.current
            CompositionLocalProvider(androidx.compose.material3.LocalRippleConfiguration provides null, androidx.compose.foundation.LocalIndication provides NajePress, LocalDensity provides Density(sysDensity.density, fontScale = AppScale.appliedFontScale(sysDensity.fontScale))) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                if (PayGate.show) PaywallSheet { PayGate.show = false; PayGate.reason = null; PayGate.focusPlan = null }
                ViewerHost()
                NajeComputerDesktopHost()
                when {
                    preview && args.screen == "terms" -> ConsentGate(true, force = true) {}
                    preview && args.screen == "onboarding" -> Onboarding(true) {}
                    preview && args.screen == "motion" -> MotionFrames()
                    preview && args.screen == "blocks" -> BlocksPreview()
                    preview && args.screen?.startsWith("reply") == true -> ReplyPreview(args.screen!!)
                    preview && args.screen == "appearance" -> AppearanceScreen(true, theme, { theme = it; Local.setTheme(ctx, it) }) {}
                    preview -> App(preview, args, theme) { theme = it; Local.setTheme(ctx, it) }
                    // Consent first: no name/age may be collected before the user accepts terms + privacy.
                    else -> ConsentGate(preview) { OnboardingGate { App(preview, args, theme) { theme = it; Local.setTheme(ctx, it) } } } }
                AppLock.Host(preview) }
            }
        }
    }
}

@Composable
fun App(preview: Boolean, a: StartArgs, theme: String, setTheme: (String) -> Unit) {
    PreviewFlags.screen = a.screen; PreviewFlags.sub = a.draft; PreviewFlags.preview = preview; if (preview) PreviewFlags.hour = 23
    if (preview && (a.screen == "plans" || a.screen == "billing-unavailable")) LaunchedEffect(Unit) { PayGate.show = true }
    var signedIn by remember { mutableStateOf(preview || Backend.auth?.currentUser != null) }
    if (!signedIn || a.screen == "login" || a.screen == "login-email") { LoginScreen(still = preview, startEmail = a.screen == "login-email", stillT = a.draft.toFloatOrNull() ?: 3.4f, previewDark = a.dark) { signedIn = true }; return }
    val link by DeepLink.pending
    LaunchedEffect(link) { val l = link ?: return@LaunchedEffect; DeepLink.pending.value = null; DeepLink.resolveChat(l)?.let { DeepLinkTarget.value = it } }
    // DETAILS #224/#167 — ask notifications only when a long task starts (see NotifAsk), not on launch
    val appCtxResume = LocalContext.current.applicationContext
    LaunchedEffect(Unit) { if (!preview) { Push.register(); BgGenJobs.resumeAll(appCtxResume) } }
    AppMain(preview, a, theme, setTheme) { signedIn = false }; TempLeaveDialog()
}

@Composable fun AppMain(preview: Boolean, a: StartArgs, theme: String, setTheme: (String) -> Unit, onSignedOut: () -> Unit) {
    var signedIn by remember { mutableStateOf(true) }; LaunchedEffect(signedIn) { if (!signedIn) onSignedOut() }
    remember { if (preview && a.screen == "temp") TempChat.on = true }
    val ctxApp = LocalContext.current
    val signOutScope = rememberCoroutineScope()
    // One sign-out path, shared by account settings and assistant settings (D6).
    fun signOut() {
        val uid = Backend.uid
        signOutScope.launch {
            if (!preview && uid != null) runCatching { Push.unregister(uid) }
            SessionCleanup.clearAll(ctxApp); BuildProjects.clear(); signedIn = false
        }
    }
    val snap = remember {
        if (!preview && a.screen == null && a.studio == null && a.chatType == null && DeepLink.pending.value == null) LastChat.restore(ctxApp)
        else null
    }
    var tabName by rememberSaveable {
        mutableStateOf(
            when (a.screen) {
                "studios" -> Tab.Studios.name
                "files" -> Tab.Files.name
                "settings", "credits", "store" -> Tab.Account.name
                else -> snap?.tab?.takeIf { n -> Tab.values().any { it.name == n } } ?: Tab.Chat.name
            }
        )
    }
    val tab = Tab.values().firstOrNull { it.name == tabName } ?: Tab.Chat
    fun resolveStudio(id: String?) = when (id) {
        null -> null
        "build", "naje-build", "najeBuild" -> STUDIOS.firstOrNull { it.id == "build" }
        "agent", "naje-agent", "najeAgent", "naje-agent-core" -> STUDIOS.firstOrNull { it.id == "agent" }
        "dev", "naje-developer", "najeDeveloper", "developer" -> STUDIOS.firstOrNull { it.id == "developer" }
        "ui", "ui-design", "uidesign", "uiDesign" -> STUDIOS.firstOrNull { it.id == "uidesign" }
        "pro", "naje-pro", "najePro", "creative-ai-pro" -> STUDIOS.firstOrNull { it.id == "pro" }
        "creative", "creatively", "creative-studio" -> STUDIOS.firstOrNull { it.id == "creative" }
        "learn", "naje-learn", "najeLearn" -> STUDIOS.firstOrNull { it.id == "learn" }
        "brand", "naje-brand", "najeBrand" -> STUDIOS.firstOrNull { it.id == "brand" }
        // Naje Motion is admin-only (server flag); a link to it from a user account lands nowhere.
        "ident", "naje-ident", "motion", "naje-motion" -> if (UserFlags.motion) STUDIOS.firstOrNull { it.id == "ident" } else null
        else -> STUDIOS.firstOrNull { it.id == id }
    }
    var studioId by rememberSaveable {
        val id = a.studio ?: snap?.studioId
        mutableStateOf(resolveStudio(id)?.id)
    }
    val studio = resolveStudio(studioId)
    var openChatId by rememberSaveable { mutableStateOf(if (a.studio == null && a.chatType == null) snap?.chatId else null) }
    var openChatType by rememberSaveable { mutableStateOf(if (a.studio == null && a.chatType == null && snap?.chatId != null) snap.type else null) }
    var liveChatId by rememberSaveable { mutableStateOf<String?>(null) }
    var chatType by rememberSaveable { mutableStateOf(UserFlags.type(a.chatType ?: snap?.type ?: "text")) }
    // If the activity was recreated after a brand-new chat got its remoteId via onChatId, promote it so WebChatScreen re-attaches.
    remember {
        if (openChatId == null && liveChatId != null) {
            openChatId = liveChatId
            openChatType = chatType
            liveChatId = null
        }
        0
    }
    val openChat: Pair<String, String>? = openChatId?.let { it to (openChatType ?: chatType) }
    var restoredChatId by remember { mutableStateOf(if (a.studio == null && a.chatType == null) snap?.chatId else null) }
    // A Naje Build / studio chat opened from history. Kept separate from openChat so it
    // lands inside the studio shell (tabs, preview) instead of the plain chat frame.
    var studioChatId by rememberSaveable { mutableStateOf(if (a.studio == null) snap?.studioChatId else null) }
    var chatKey by remember { mutableIntStateOf(0) }
    fun promoteLiveIfNeeded() {
        if (openChatId == null && liveChatId != null) {
            openChatId = liveChatId
            openChatType = chatType
            liveChatId = null
        }
    }
    LaunchedEffect(openChatId, liveChatId, openChatType, chatType, studioId, studioChatId, tabName) {
        if (!preview) {
            val effId = openChatId ?: liveChatId
            val effType = openChatType ?: chatType
            LastChat.save(ctxApp, effId, effType, studioId, studioChatId, tabName, pendingNew = (effId == null && studioId == null))
        }
    }
    LaunchedEffect(Unit) { if (preview && a.screen == "newspace") NewSpace.open = true }
    val drawer = rememberDrawerState(if (a.screen == "history" || a.screen == "chatactions" || a.screen == "drawer") DrawerValue.Open else DrawerValue.Closed); val scope = rememberCoroutineScope()
    BackHandler(studio != null) { studioId = null; studioChatId = null }
    // Owner note: leaving the app must not stop running work — back on the root screen just sends the app to the background.
    val rootCtx = LocalContext.current
    BackHandler(studio == null && (BgTasks.items.any { it.status == "running" } || ChatBusy.generating || LiveChats.anyRunning())) { (rootCtx as? android.app.Activity)?.moveTaskToBack(true) }
    // Declared before go()/openSaved()/newChat() and the OpenStudio/DeepLink
    // effects: any navigation away must leave the bot surface (finding #7).
    var botOpen by remember { mutableStateOf<Pair<Bot?, String>?>(when (a.screen) { "bot" -> Bots.samples[0] to (a.draft.ifBlank { "chat" }); "bot-new" -> null to "new"; else -> null }) }
    LaunchedEffect(OpenStudio.id) { OpenStudio.id?.let { id ->
        botOpen = null
        resolveStudio(id)?.let { promoteLiveIfNeeded(); studioChatId = null; studioId = it.id }; OpenStudio.id = null
    } }
    val st = remember(chatKey) { GenSettings() }; var showModels by remember { mutableStateOf(false) }
    // Drawer navigation must never await the close animation: drawer.close()
    // suspends until the sheet settles, so awaiting it before changing the
    // destination left every sidebar tap looking frozen for the whole slide,
    // then mounted the destination on top of the still-settling drawer.
    // Change the destination synchronously and close in parallel instead.
    fun closeDrawer() { scope.launch { drawer.close() } }
    fun go(t: Tab) { botOpen = null; if (t != Tab.Chat) promoteLiveIfNeeded(); tabName = t.name; studioId = null; studioChatId = null; closeDrawer() }
    // Studio chats (build / agent / developer / uidesign / source / ...) open inside their own studio shell.
    fun openSaved(id: String, type: String) {
        botOpen = null
        restoredChatId = null
        if (type == "brand") { BrandOpen.pending = id; resolveStudio("brand")?.let { studioChatId = null; openChatId = null; openChatType = null; liveChatId = null; studioId = it.id }; tabName = Tab.Chat.name; closeDrawer(); return }
        val mapped = when (type) {
            "najeDeveloper", "dev", "developer", "naje-developer" -> "developer"
            "najeSource", "source" -> "source"
            "build", "naje-build", "najeBuild" -> "build"
            "ui", "ui-design", "uidesign", "uiDesign" -> "uidesign"
            "agent", "naje-agent", "najeAgent", "naje-agent-core" -> {
                // Legacy Android Build chats were saved with type="agent" before the split; if this chat has a saved Build project, open it in Naje Build.
                if (BuildPub.pidOf(ctxApp, id) != null) "build" else "agent"
            }
            "pro", "naje-pro", "najePro", "creative-ai-pro" -> "pro"
            else -> type
        }
        val st = resolveStudio(mapped)
        val isPlainChat = CHAT_TYPES.any { it.id == type && it.id != "ui" }
        if (st != null && !isPlainChat) {
            BuildView.tab = "chat"
            studioChatId = id
            openChatId = null; openChatType = null; liveChatId = null
            studioId = st.id
            tabName = Tab.Chat.name; closeDrawer()
        } else {
            studioChatId = null
            liveChatId = null
            openChatId = id; openChatType = type
            if (CHAT_TYPES.any { it.id == type }) chatType = type
            go(Tab.Chat)
        }
    }
    var carry by remember { mutableStateOf(if (preview && (a.draft.startsWith("bg") || a.draft == "telegram")) "" else a.draft) }
    val dl by DeepLinkTarget; LaunchedEffect(dl) { dl?.let { (cid, ty) -> botOpen = null; if (cid.isBlank()) OpenStudio.id = ty else openSaved(cid, ty); DeepLinkTarget.value = null } }
    // D4.1: «إنشاء مساعد» card in the normal chat opens the creation screen.
    // Compact «اسأل <name>» pill on the normal chat home opens the assistant in one tap.
    val openAssistant = AssistantOpenNav.requested
    LaunchedEffect(openAssistant) {
        if (openAssistant) {
            AssistantOpenNav.requested = false
            BotListNav.back = false
            botOpen = null to "list"
        }
    }
    // «ضبط الواجهة الرئيسية للتطبيق»: on a normal launch, open the assistant chat
    // when the user chose it AND has an assistant; otherwise stay on the text chat.
    LaunchedEffect(Unit) {
        if (!AssistantStartLaunch.consume()) return@LaunchedEffect
        if (preview || a.screen != null || a.studio != null || a.chatType != null) return@LaunchedEffect
        if (snap != null) return@LaunchedEffect
        if (DeepLink.pending.value != null || SystemEntry.route.value != null || DeepLinkTarget.value != null) return@LaunchedEffect
        val choice = AssistantStartScreenPrefs.read(ctxApp)
        if (choice != StartScreenChoice.ASSISTANT) return@LaunchedEffect
        val mine = runCatching { Bots.list() }.getOrNull() ?: return@LaunchedEffect
        if (resolveStartScreen(choice, mine.isNotEmpty()) != StartScreenChoice.ASSISTANT) return@LaunchedEffect
        // The user may have navigated while the list loaded; never steal their place.
        val untouched = botOpen == null && openChatId == null && liveChatId == null && studioId == null &&
            studioChatId == null && tab == Tab.Chat && AssistantCreationNav.requested.not()
        if (untouched) {
            BotListNav.back = false
            botOpen = pickAssistant(mine) to "chat"
        }
    }
    val createAssistant = AssistantCreationNav.requested
    LaunchedEffect(createAssistant) {
        if (createAssistant) {
            AssistantCreationNav.requested = false
            BotListNav.back = false
            botOpen = null to "new"
        }
    }
    if (preview && a.draft == "bots") Caps.bots = true
    var notif by remember { mutableStateOf(preview && a.screen == "notifications") }
    var chatsSheet by remember { mutableStateOf(preview && a.screen == "chats") }
    LaunchedEffect(tab, openChat, studio) {
        if (!TempChat.on) return@LaunchedEffect
        if (tab != Tab.Chat || openChat != null || studio != null) {
            TempLeave.ask(ChatBusy.msgCount) { TempChat.on = false }
        }
    }
    fun newChat(type: String = Prefs.lastChatType(ctxApp), draft: String = "", temp: Boolean = false) {
        TempLeave.ask(ChatBusy.msgCount) {
            val type = UserFlags.type(type); TempChat.on = temp; openChatId = null; openChatType = null; liveChatId = null; restoredChatId = null; studioId = null; studioChatId = null; botOpen = null; chatType = type; Prefs.setLastChatType(ctxApp, type); carry = draft; chatKey++; ComposerFocus.request(); go(Tab.Chat)
            if (!preview) LastChat.save(ctxApp, null, type, null, null, Tab.Chat.name, pendingNew = true)
        }
    }
    SystemEntry.Bind(
        onChat = { d -> SystemEntry.afterLeave { ShareIntake.armPending(); newChat("text", d) } },
        onImagine = { SystemEntry.afterLeave { newChat("image") } },
        onVoice = { SystemEntry.afterLeave { newChat("text"); LiveCall.open = true } },
        onCamera = { SystemEntry.afterLeave { SystemEntry.requestCamera(); newChat("text") } },
        onSettings = { go(Tab.Account) },
        onMemory = { go(Tab.Account); SystemEntry.requestMemory() },
        onBot = { BotListNav.back = false; botOpen = null to "list" }, // «مساعدك»: old bot links open the unified assistant
        onFocus = { SystemEntry.afterLeave { newChat("text") } },
        onHome = { botOpen = null; studioId = null; studioChatId = null; openChatId = null; openChatType = null; liveChatId = null; restoredChatId = null; tabName = Tab.Chat.name },
        onOpenText = { id, ty -> openSaved(id, ty) },
    )
    val drawerOpen = drawer.targetValue == DrawerValue.Open
    // G1-049 / G1-071: Keep Android's own drawer sheet design with spring(damping=30, stiffness=300) feel.
    // Freeze fix: dock stays a State and is read ONLY inside graphicsLayer
    // lambdas (draw phase). The old `val dock by animateFloatAsState(...)`
    // read it in AppMain's composition, so every spring frame recomposed the
    // whole screen — drawer (40 inline history rows, bots, runs), TopBar and
    // the current destination — for the entire open/close animation.
    val dock = animateFloatAsState(if (drawerOpen) 1f else 0f, DrawerSheetSpring, label = "dock")
    val dockShape = RoundedCornerShape(22.dp)
    ModalNavigationDrawer(drawerState = drawer, gesturesEnabled = true,
        scrimColor = if (IsDark) androidx.compose.ui.graphics.Color(0xB3000000) else androidx.compose.ui.graphics.Color(0x6609090B),
        drawerContent = {
        ModalDrawerSheet(
            drawerContainerColor = androidx.compose.ui.graphics.Color.Transparent,
            drawerTonalElevation = 0.dp,
            drawerShape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .padding(8.dp)
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .graphicsLayer {
                    val s = 0.96f + 0.04f * dock.value
                    scaleX = s
                    scaleY = s
                }
                .then(
                    Modifier.clip(RoundedCornerShape(26.dp)).background(W.groupedBg).border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(26.dp)),
                ),
        ) {
            NajeDrawer(
                preview = preview,
                open = drawer.targetValue == DrawerValue.Open,
                tempOn = TempChat.on,
                scrollBottom = preview && a.screen == "drawer" && a.draft == "bottom",
                // Every item sets its destination synchronously; closing the
                // drawer runs in parallel and is never awaited (see go()).
                onClose = { closeDrawer() },
                onStudios = { go(Tab.Studios) },
                onNotif = { notif = true; closeDrawer() },
                onAccount = { go(Tab.Account) },
                onStore = { OpenStudio.id = "store"; closeDrawer() },
                onNewSpace = { NewSpace.open = true; closeDrawer() },
                onTemp = { newChat(chatType, temp = !TempChat.on) },
                onStudio = { id -> OpenStudio.id = id; closeDrawer() },
                onFiles = { go(Tab.Files) },
                onSkill = { SkillCreator.show(); closeDrawer() },
                onQuick = { type -> newChat(type) },
                onAllChats = { chatsSheet = true; RunsDot.has = false; closeDrawer() },
                // openSaved closes the drawer itself on every branch.
                onOpenChat = { id, t -> openSaved(id, t) },
                runs = { DrawerRunsSlot(preview) { id -> openSaved(id, "agent") } },
                // «مساعدك» sidebar section: free for every signed-in user (unified Assistant).
                bots = { DrawerBotsSlot(preview, onOpen = { if (it.id == "__list__") botOpen = null to "list" else botOpen = it to "chat"; closeDrawer() }, onNew = { botOpen = null to "new"; closeDrawer() }) },
                history = { DrawerHistorySlot(preview, reload = drawer.isOpen, onDeleted = { delId ->
                    if (openChatId == delId || liveChatId == delId || studioChatId == delId || CurrentChat.id == delId) {
                        newChat(chatType)
                    }
                }) { id, t -> openSaved(id, t) } },
            )
        } }) {
    CompositionLocalProvider(LocalOpenDrawer provides { scope.launch { drawer.open() } }) {
    // No full-screen RenderEffect blur while the drawer is open: a 14px blur
    // over the whole destination re-rendered offscreen every frame (light
    // theme), exactly while the tapped destination was mounting. The scrim
    // already dims the content; the subtle scale/clip stays as a draw-phase
    // layer transform (dock read here, not in composition).
    Column(Modifier.fillMaxSize().then(if (tab != Tab.Chat && studio == null && botOpen == null) Modifier.background(W.groupedBg) else Modifier.najeCanvas()).graphicsLayer {
        val d = dock.value
        val s = 1f - 0.03f * d
        scaleX = s; scaleY = s
        clip = d > 0.04f
        shape = dockShape
    }.systemBarsPadding().imePadding()) {
        if (preview) Text(tr(R.string.s_33e4b00f), Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 24.dp, vertical = 6.dp),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
        VerifyBanner(preview && a.screen == "verify")
        OfflineStrip(preview, forced = if (preview && a.screen == "offline") true else null)
        UpdateBanner(preview)
        val chatMode = tab == Tab.Chat && (openChat == null || CHAT_TYPES.any { it.id == openChat!!.second })
        botOpen?.let { (bt, v) -> if (v == "list") { AssistantEntryGate(preview, onOpen = { b2 -> BotListNav.back = false; botOpen = b2 to "chat" }, onNew = { BotListNav.back = false; botOpen = null to "new" }, onFallback = { botOpen = null to "all" }); return@Column }; if (v == "all") { BotsListScreen(preview, onClose = { botOpen = null }, onOpen = { b2 -> BotListNav.back = true; botOpen = b2 to "chat" }, onNew = { BotListNav.back = false; botOpen = null to "new" }); return@Column }; key(bt?.id, v) { BotScreen(preview, bt, if (v.startsWith("live")) "live" else if (v == "profile" || v == "computer") "profile" else "chat", theme = theme, setTheme = setTheme, onSignOut = { signOut() }) { botOpen = if (BotListNav.back) null to "list" else null } }; return@Column }
        if (studio == null) TopBar(tab, if (chatMode) st.modelLabel(chatType) else null, onMenu = { scope.launch { drawer.open() } }, onModel = { showModels = true }, onNew = { newChat() }, temp = TempChat.on, onTemp = { newChat(chatType, temp = !TempChat.on) }, preview = preview, currentType = chatType, onNotif = { notif = true }, onNewChat = { t -> newChat(t) })
        WideLayout.WideColumn(Modifier.weight(1f), enabled = tab == Tab.Chat && studio == null) {
            // Fade only: the old scale+slide kept BOTH the outgoing and the
            // incoming heavy screens composed, measured and layer-transformed
            // for ~320ms while the drawer was also closing. A short crossfade
            // mounts the destination immediately (navigation is not deferred)
            // without transform layers on either screen.
            AnimatedContent(Triple(tab, studio, openChat), transitionSpec = {
                fadeIn(tween(160)) togetherWith fadeOut(tween(100))
            }, label = "nav") { (t, st0, oc) ->
                when {
                    st0 != null -> CompositionLocalProvider(LocalOpenChat provides { id, ty -> openSaved(id, ty) }) { StudioScreen(st0, preview, studioChatId) { studioId = null; studioChatId = null } }
                    t == Tab.Chat -> key(chatKey, oc, if (oc == null) chatType else "") { val ty = oc?.second?.takeIf { x -> CHAT_TYPES.any { it.id == x } } ?: chatType
                        if (oc != null && CHAT_TYPES.none { it.id == oc.second }) ChatScreen(preview, chatIdIn = oc.first, studio = run {
                            val sid = oc.second
                            resolveStudio(when (sid) {
                                "najeDeveloper", "dev", "developer", "naje-developer" -> "developer"
                                "build", "naje-build", "najeBuild" -> "build"
                                "ui", "ui-design", "uidesign" -> "uidesign"
                                "najeSource" -> "source"
                                else -> sid
                            })
                        })
                        else WebChatScreen(preview, ty, carry, if (preview) webSample(a.screen, ty) else emptyList(), oc?.first, onType = { chatType = it }, onNewChat = { t2, d -> newChat(t2, d) }, openSettingsInitially = preview && a.screen == "chatsettings", st = st, onChatId = { id -> liveChatId = id }, wasRestored = oc?.first != null && oc.first == restoredChatId) }
                    t == Tab.Studios -> StudiosHub { promoteLiveIfNeeded(); studioId = it.id }
                    t == Tab.Files -> GalleryScreen(preview)
                    else -> AccountScreen(preview, a.screen == "credits", a.screen == "store", theme, setTheme, focusSettings = a.screen == "settings") { signOut() }
                }
            }
        }
    } } }
    if (showModels) ModelSheet(chatType, st) { showModels = false }
    if (notif) NotificationsSheet(preview) { notif = false }
    SkillCreatorHost(preview && a.screen == "skills")
    ChatExportHost(preview)
    FirstRunTips.Host(preview)
    if (NewSpace.open) NewSpaceSheet(onPick = { id -> NewSpace.open = false; closeDrawer()
        if (id == "skills") { SkillCreator.show(); return@NewSpaceSheet }
        if (id in listOf("build", "agent", "developer", "uidesign", "pro")) {
            promoteLiveIfNeeded()
            studioChatId = null
            BuildView.reset++
            BuildView.tab = "chat"
            BuildPub.chatKey = ""
            BuildPub.project = null
            BuildPub.html = null
            BuildPub.name = null
            BuildView.title = null
            BuildView.url = null
            BuildView.workspace = null
            OpenStudio.id = id
        } else {
            studioId = null; studioChatId = null; newChat(id)
        } }) { NewSpace.open = false }
    if (chatsSheet) ChatsSheet(preview, chatType, { NewSpace.open = true }, { id, t -> openSaved(id, t) }, { go(Tab.Account) }, onDeleted = { delId ->
        if (openChatId == delId || liveChatId == delId || studioChatId == delId || CurrentChat.id == delId) {
            newChat(chatType)
        }
    }) { chatsSheet = false }
    LaunchedEffect(tab) { if (preview) { applyPreviewFlags(); if (PreviewFlags.screen == "agent-tools") AgentUiFlags.setAllForPreview() } else { Caps.load(); UserFlags.load(); BotFeatureFlags.refresh(); AgentUiFlags.refresh() } }
    val ctxSpend = LocalContext.current
    LaunchedEffect(Unit) { if (preview) { if (PreviewFlags.screen == "spend-consent") SpendGuard.loaded = true } else SpendGuard.loadServer(ctxSpend) }
    LaunchedEffect(Unit) { if (preview) { Caps.live = a.screen in listOf("live", "live-door", "chat", "msgmenu", "msgcost", "convsheet", "chatreply", "thinking"); LiveCall.open = a.screen == "live" } else Caps.load() }
    if (LiveCall.open) LiveCallScreen(preview) { LiveCall.open = false }
    val pendingApprovalNav by BotApprovalDeepLink.pending
    pendingApprovalNav?.let { nav ->
        BotApprovalsScreenSheet(
            preview = preview,
            botId = nav.botId,
            highlightApprovalId = nav.approvalId.takeIf { it.isNotBlank() },
            fromPush = nav.fromPush,
            onDismiss = { BotApprovalDeepLink.pending.value = null },
        )
    }
    // OAuth return (P07-02): provider redirected back to naje://bot/connectors?... —
    // open the sheet so the result notice is visible; the sheet consumes pending itself.
    val pendingConnectorNav by BotConnectorDeepLink.pending
    var connectorReturnOpen by remember { mutableStateOf(false) }
    LaunchedEffect(pendingConnectorNav) { if (pendingConnectorNav != null) connectorReturnOpen = true }
    if (connectorReturnOpen && (BotFeatureFlags.connectorsEnabled || preview)) {
        BotConnectorsScreenSheet(preview) {
            connectorReturnOpen = false
            BotConnectorDeepLink.pending.value = null
        }
    }
}

/**
 * Stable drawer slots. AppMain recreates its callback lambdas on every
 * recomposition (tab change, bot open, sheet open…), which used to make
 * HistoryScreen/BotsSection/BackgroundRuns non-skippable: the whole drawer
 * body — up to 40 inline history rows with per-row SharedPreferences reads —
 * recomposed on every navigation frame. These wrappers hand the sections
 * remembered lambdas backed by rememberUpdatedState, so with unchanged
 * preview/reload the sections skip recomposition entirely while their taps
 * still reach the latest AppMain callbacks.
 */
@Composable private fun DrawerBotsSlot(preview: Boolean, onOpen: (Bot) -> Unit, onNew: () -> Unit) {
    val openState = rememberUpdatedState(onOpen)
    val newState = rememberUpdatedState(onNew)
    BotsSection(
        preview,
        onOpen = remember { { b: Bot -> openState.value(b) } },
        onNew = remember { { newState.value() } },
    )
}

@Composable private fun DrawerRunsSlot(preview: Boolean, onOpen: (String) -> Unit) {
    val openState = rememberUpdatedState(onOpen)
    BackgroundRuns(preview, remember { { id: String -> openState.value(id) } })
}

@Composable private fun DrawerHistorySlot(preview: Boolean, reload: Boolean, onDeleted: (String) -> Unit, open: (String, String) -> Unit) {
    val deletedState = rememberUpdatedState(onDeleted)
    val openState = rememberUpdatedState(open)
    HistoryScreen(
        preview,
        inline = true,
        reload = reload,
        onDeleted = remember { { id: String -> deletedState.value(id) } },
        open = remember { { id: String, t: String -> openState.value(id, t) } },
    )
}

@Composable fun SetRow(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, sub: String = "", danger: Boolean = false, onClick: (() -> Unit)? = null) =
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        SetIcon(icon, danger)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = if (danger) MaterialTheme.colorScheme.error else Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (sub.isNotBlank()) Text(sub, color = W.muted, fontSize = 12.sp, lineHeight = 18.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        if (onClick != null) Icon(if (!Lang.rtl) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft, null, Modifier.size(18.dp), tint = W.muted)
    }

@Composable fun DrawerLine(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean = false, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().background(if (selected) Raised else androidx.compose.ui.graphics.Color.Transparent).clickable(onClick = onClick)
        .heightIn(min = 52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = Ink)
        Spacer(Modifier.width(14.dp))
        Text(label, color = Ink, fontSize = 16.sp)
    }

@Composable fun ProfileRow(preview: Boolean, selected: Boolean, onClick: () -> Unit) {
    val u = Backend.auth?.currentUser
    val name = if (preview) tr(R.string.s_6ff29903) else (u?.displayName?.takeIf { it.isNotBlank() } ?: u?.email?.substringBefore("@") ?: tr(R.string.s_c0f5269a))
    // Kept as Double end-to-end: the old String round-trip (format then toDouble())
    // broke on any locale/grouped rendering of the balance.
    var bal by remember { mutableStateOf<Double?>(if (preview) 240.0 else null) }
    LaunchedEffect(Unit) { if (!preview) bal = runCatching { Backend.balance() }.getOrNull() }
    val email = if (preview) "you@naje.ai" else (u?.email ?: "")
    Column(Modifier.fillMaxWidth().tile(22.dp).clickable(onClick = onClick).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) { Text(name.take(1).uppercase(), color = Paper, style = MaterialTheme.typography.titleSmall) }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(name, color = Ink, fontSize = 16.sp, maxLines = 1, fontWeight = FontWeight.Medium)
                Text(email, color = Muted, fontSize = 12.sp, maxLines = 1)
            }
        }
        bal?.let { b ->
            Spacer(Modifier.height(10.dp))
            AnimatedPoints(b, androidx.compose.ui.text.TextStyle(fontSize = 12.sp), Muted) { tr(R.string.s_b2b7a3a0, it) }
        }
    }
}

fun webSample(screen: String?, type: String): List<Msg> = when {
    screen == "insufficient" -> listOf(Msg("user", Loc.pick("اعملي هوية كاملة لمخبزي", "Make me a full brand identity for my bakery")), Insufficient(14.0, 3.5, true, false, 0.0, null, "brand", "", "").toMsg())
    screen == "quote" || screen == "reply" || screen == "react" -> sampleChat()
    // Agent tool UI preview: one short exchange so the transcript section is visible with mocked flags.
    screen == "agent-tools" -> listOf(
        Msg("user", Loc.pick("أضف صفحة قائمة عربية وتأكد من البناء", "Add an Arabic menu page and check the build")),
        Msg("assistant", Loc.pick("قرأت المشروع، عدّلت ملفين، وبلّشت البناء.", "I read the project, edited two files, and started the build.")),
    )
    // Debug preview (owner-notes-1120 port E2E): v7 thinking timeline + a 3D naje-stage running on the web's stageDoc runtime.
    screen == "stage" -> listOf(Msg("user", "حوّل هذا المفهوم إلى مختبر تفاعلي حي بالمعادلات والتجربة المباشرة: البندول البسيط"),
        Msg("assistant", "هاد مختبر البندول: غيّر طول الخيط وشوف الزمن الدوري كيف بيتغيّر.\n\n```naje-stage\n<!doctype html><html><head><title>مختبر البندول ثلاثي الأبعاد</title><style>body{margin:0;font-family:sans-serif}#c{height:260px}.bar{display:flex;gap:8px;padding:10px;align-items:center}button{padding:8px 14px;border-radius:12px;border:1px solid #ddd;background:#fff}</style></head><body><div id=\"c\"></div><div class=\"bar\"><button id=\"b\">طول الخيط +</button><span id=\"o\"></span><button id=\"t\">تحقق</button></div><script type=\"module\">import * as THREE from 'three';var el=document.getElementById('c');var r=new THREE.WebGLRenderer({antialias:true,alpha:true});r.setSize(el.clientWidth,260);el.appendChild(r.domElement);var s=new THREE.Scene();var cam=new THREE.PerspectiveCamera(45,el.clientWidth/260,0.1,100);cam.position.set(0,0,9);s.add(new THREE.AmbientLight(0xffffff,0.6));var dl=new THREE.DirectionalLight(0xffffff,1);dl.position.set(3,5,5);s.add(dl);var L=3;var piv=new THREE.Group();piv.position.y=2.5;s.add(piv);var rod=new THREE.Mesh(new THREE.CylinderGeometry(0.03,0.03,1,8),new THREE.MeshStandardMaterial({color:0x52525b}));var bob=new THREE.Mesh(new THREE.SphereGeometry(0.35,32,16),new THREE.MeshStandardMaterial({color:0xd97757}));piv.add(rod);piv.add(bob);function setL(){rod.scale.y=L;rod.position.y=-L/2;bob.position.y=-L;document.getElementById('o').textContent='L = '+L.toFixed(1)+' m · T = '+(2*Math.PI*Math.sqrt(L/9.81)).toFixed(2)+' s';}setL();document.getElementById('b').onclick=function(){L=L>=4?1:L+0.5;setL();try{naje.save('L',L)}catch(e){}};document.getElementById('t').onclick=function(){naje.toast('T = 2π√(L/g) ✓')};var t0=performance.now();function loop(t){var w=Math.sqrt(9.81/L);piv.rotation.z=0.5*Math.cos(w*(t-t0)/1000);r.render(s,cam);requestAnimationFrame(loop);}requestAnimationFrame(loop);</script></body></html>\n```\n\nكل ما طوّلت الخيط، بيبطّأ التأرجح.", thought = "### فهم الطلب\nبدّه مختبر تفاعلي للبندول البسيط مع المعادلة.\n\n**بناء المشهد**\nمشهد **ثلاثي الأبعاد** بخيط وكرة، وزر يغيّر الطول.\n\n**التحقق**\nالزمن الدوري \$T = 2\\pi\\sqrt{L/g}$ يتحدّث مع كل طول.", thinkMs = 6400))
    // Campaign previews (sample data, preview banner shown): thinking timeline, cost receipt, reaction-only reply.
    screen == "thinking-open" || screen == "receipt-open" -> listOf(Msg("user", Loc.pick("قارنلي أرخص تلات رحلات لعمّان الجمعة الجاي", "Compare the three cheapest flights to Amman next Friday")),
        Msg("assistant", Loc.pick("هاي الخيارات التلاتة، من الأرخص للأغلى.", "Here are the three options, cheapest first."), thought = Loc.pick("قارنت الأسعار من مصدرين وقدّمت الرحلات المباشرة.", "Checked prices on two sources and kept the direct flights first."),
            steps = listOf(Step(Loc.pick("البحث عن الأسعار", "Search fares"), emptyList(), "done"), Step(Loc.pick("المقارنة والترتيب", "Compare and sort"), emptyList(), "done")),
            thinkMs = 8200, searches = 2, cost = 3.4, tokIn = 5120, tokOut = 860, balanceAfter = 182.6))
    screen == "clarify" -> listOf(Msg("user", Loc.pick("بدي فيديو إطلاق لمحل القهوة تبعي", "Make me a launch video for my coffee shop")),
        Msg("assistant", "", "clarify", proposal = org.json.JSONObject().put("questions", org.json.JSONArray(Loc.pick("""[{"question":"وين رح تنشره؟","options":["ريلز إنستغرام","تيك توك","يوتيوب"],"multi":true,"defaultOption":"ريلز إنستغرام"},{"question":"قديش طوله؟","options":["15 ثانية","30 ثانية"],"defaultOption":"15 ثانية"},{"question":"شو الجو العام؟","options":["هادي ودافي","سريع وحماسي"],"defaultOption":"هادي ودافي"}]""", """[{"question":"Where will it be posted?","options":["Instagram Reels","TikTok","YouTube"],"multi":true,"defaultOption":"Instagram Reels"},{"question":"How long?","options":["15 seconds","30 seconds"],"defaultOption":"15 seconds"},{"question":"What mood?","options":["Calm and warm","Fast and energetic"],"defaultOption":"Calm and warm"}]""")))))
    screen == "proposal" -> { if (Billing.wallet.value == null) Billing.wallet.value = previewWallet(); sampleChat().take(2) }
    screen == "react-only" -> sampleChat().take(2) + Msg("user", Loc.pick("تمام براحتك", "Okay, take your time"))
    screen == "steer" -> sampleChat().let { it.mapIndexed { i, m -> if (i == 2 && m.role == "user") m.copy(quote = it[1].text.take(140), quoteId = it[1].id) else m } }
    screen == "deck" -> listOf(Msg("user", Loc.pick("أربع لقطات لزجاجة العطر بأجواء مختلفة", "Four product shots of the perfume bottle, different moods")), Msg("assistant", Loc.pick("هاي أربع لقطات. اسحب الكومة لتقلّب بينهم.", "Here are four takes. Swipe the stack to flip through them."), media = listOf("file:///android_asset/templates/botanical_illustration.webp", "file:///android_asset/templates/cyberpunk_avatar.webp", "file:///android_asset/templates/monstera_l_2x.webp", "file:///android_asset/templates/desert_western.webp")))
    screen == "deck-user" -> listOf(Msg("user", Loc.pick("ادمج هالتلات صور بهوية حملة وحدة", "Merge these three into one cohesive campaign look"), media = listOf("file:///android_asset/templates/80s_music_video.webp", "file:///android_asset/templates/8bit_adventure_2.webp", "file:///android_asset/templates/360_photo_booth.webp")), Msg("assistant", Loc.pick("تمام، رح أعتمد إضاءة الصورة التانية.", "On it. I'll keep the lighting of the second shot.")))
    screen == "inpaint" || screen == "imageedit" -> listOf(Msg("user", tr(R.string.s_7b958545)), Msg("assistant", tr(R.string.s_a45eaff2), media = listOf("https://example.com/sample.png")))
    screen == "uipreview" -> listOf(Msg("user", tr(R.string.s_c1b854af)), Msg("assistant", Loc.pick("عيّنة: هاي الواجهة.\n```html\n<html dir=rtl><body style=\"font-family:sans-serif;padding:24px;background:#fafafa\"><h1>قهوة الحارة</h1><p>محمصة مختصة بنابلس</p><button style=\"padding:12px 20px;border-radius:12px;background:#09090b;color:#fff;border:0\">اطلب الآن</button></body></html>\n```", "Sample: here is the page.\n```html\n<html><body style=\"font-family:sans-serif;padding:24px;background:#fafafa\"><h1>Hara Coffee</h1><p>Specialty roastery in Nablus</p><button style=\"padding:12px 20px;border-radius:12px;background:#09090b;color:#fff;border:0\">Order now</button></body></html>\n```"), thought = tr(R.string.s_6c828226)))
    // Real model output (captured from Vertex with the server's own system prompt; debug assets only) to judge reply rendering.
    screen == "rich" -> { val l = Lang.serverCode; val md = runCatching { L10n.res.assets.open("preview/rich_$l.md").bufferedReader().readText() }.getOrDefault("")
        listOf(Msg("user", Loc.pick("قارن باختصار بين React Native و Flutter لمتجر صغير في جدول من 4 صفوف، ثم أعطني مثال كود Kotlin قصير لزر إضافة للسلة", "Briefly compare React Native and Flutter for a small shop app in a 4-row table, then give a short Kotlin snippet for an add-to-cart button")), Msg("assistant", md.lines().filterNot { it.startsWith("The user provided project") }.joinToString("\n").trim())) }
    screen == "trace" -> listOf(Msg("user", tr(R.string.tr_q)), Msg("assistant", "", steps = listOf(Step(tr(R.string.tr_s1), listOf("decide · text.max"), "done"),
        Step(tr(R.string.tr_s2), listOf("generate · stream"), "done", tr(R.string.tr_s2o)), Step(tr(R.string.ct_continue, 2), emptyList(), "done"), Step(tr(R.string.ct_sandbox), listOf("ui/sandbox-validate"), "running"), Step(tr(R.string.tr_s5), emptyList(), "pending"))))
    screen == "thinking" -> listOf(Msg("user", tr(R.string.s_6c849365)))
    screen == "routed" -> listOf(Msg("user", tr(R.string.s_1d3d4e69)), Msg("assistant", tr(R.string.s_81eea76a), steps = listOf(Step("ناجي اختار: صورة · ${IMAGE_MODELS.firstOrNull { it.id == "spectra" }?.label ?: "Naje Imagine"} · HD · 4:5", emptyList(), "done"))))
    screen == "videoredirect" -> listOf(Msg("user", tr(R.string.s_d5d38cce)), Msg("assistant", tr(R.string.s_5e5a6b25), videoPrompt = tr(R.string.s_d5d38cce)))
    (screen == "msgmenu" || screen == "msgcost" || screen == "convsheet") && type == "text" -> listOf(Msg("user", Loc.pick("هلا", "Hi")),
        Msg("assistant", Loc.pick("أهلاً بك! أنا \"ناجي\"، معك هنا لمساعدتك في أي فكرة هندسية، إبداعية، أو تقنية تخطر ببالك.\n\nكيف يمكنني أن أخدمك اليوم؟", "Hi! I'm \"Naje\", here to help with any engineering, creative or technical idea you have.\n\nHow can I help you today?"), remoteId = "preview-1"))
    screen == "chatreply" && type == "text" -> listOf(Msg("user", tr(R.string.s_6c849365)),
        Msg("assistant", tr(R.string.s_da73a703), steps = listOf(Step(tr(R.string.s_f56daecb), emptyList(), "done"))))
    screen == "chatreply" -> listOf(Msg("user", TYPE_STARTERS[type]?.first()?.prompt ?: ""), Msg("assistant", tr(R.string.s_a45eaff2), steps = listOf(Step(tr(R.string.s_e54198b0), emptyList(), "done"))))
    else -> emptyList()
}

/**
 * G1-024: 1:1 port of AI Studio `StudioHeader.tsx`.
 * h-14 (56dp), px-3 (12dp), border-b, theme variants (canvas/dark/cinema/navy/purple),
 * start: sidebar toggle (PanelRight RTL / PanelLeft LTR) + 32dp rounded-lg icon tile + title/badge/subtitle;
 * end: custom actions + optional notifications.
 * Standing rule: balance appears ONLY in the drawer — `showBalance` is intentionally kept false/ignored here.
 */
/** AI Studio 1127 "ghost header" island: zinc-100 / zinc-900 fill, hairline border, soft 2/8 shadow, no blur. */
fun Modifier.ghostIsland(shape: androidx.compose.ui.graphics.Shape, dark: Boolean): Modifier =
    this.shadow(if (dark) 0.dp else 3.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = if (dark) 0f else .06f), spotColor = Color.Black.copy(alpha = if (dark) 0f else .08f))
        .clip(shape)
        .background(if (dark) Color(0xFF2F2F2F) else Color(0xFFF4F4F5))
        .border(1.dp, if (dark) Color(0xFF3A3A3A) else Color(0xE6E4E4E7), shape)

/** Owner-approved unified floating button (every interface): small 40dp circle,
 *  light-grey fill (#F4F4F5 light / #2F2F2F dark), no border, no shadow. */
@Composable
fun Modifier.floatingCircle(): Modifier = this
    .size(40.dp)
    .clip(CircleShape)
    .background(if (IsDark) Color(0xFF2F2F2F) else Color(0xFFF4F4F5))

/** Same floating surface as a pill (title pills, compact selectors). */
@Composable
fun Modifier.floatingPill(shape: androidx.compose.ui.graphics.Shape = CircleShape): Modifier = this
    .clip(shape)
    .background(if (IsDark) Color(0xFF2F2F2F) else Color(0xFFF4F4F5))

/** One light-grey capsule grouping two floating buttons (chat header ⋮+new, drawer footer). */
@Composable
fun Modifier.floatingCapsule(): Modifier = this
    .clip(CircleShape)
    .background(if (IsDark) Color(0xFF2F2F2F) else Color(0xFFF4F4F5))
    .padding(4.dp)

@Composable
fun StudioHeader(
    title: String,
    badge: String? = null,
    subtitle: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    iconTint: Color? = null,
    iconBg: Color? = null,
    iconBorder: Color? = null,
    theme: String = "canvas",
    transparent: Boolean = false,
    showNotifications: Boolean = true,
    @Suppress("UNUSED_PARAMETER") showBalance: Boolean = false,
    showTitle: Boolean = true,
    onToggleSidebar: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    onNotifications: (() -> Unit)? = null,
    runsDot: Boolean = false,
    center: (@Composable BoxScope.() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    /** Floating-ghost header (AI Studio 1127): wrap the end actions in one capsule island. Only with transparent = true. */
    actionsCapsule: Boolean = false,
) {
    val dark = IsDark
    // Owner rule: floating circular header buttons in every interface —
    // no header bar, no divider line. `transparent`/`theme` kept for callers.
    val bg = Color.Transparent
    val borderCol = Color.Transparent
    val titleCol = if (dark) Color.White else Color(0xFF18181B)
    val subCol = if (dark) Color(0xFFAFAFAF) else Color(0xFF71717A)
    val toggleTint = if (dark) Color.White else Color(0xFF3F3F46)
    val resolvedIconBg = iconBg ?: if (dark) Color(0xFF2F2F2F) else Color(0xFFF4F4F5)
    val resolvedIconBorder = iconBorder ?: if (dark) Color(0xFF3A3A3A) else Color(0xFFE4E4E7)
    val resolvedIconTint = iconTint ?: if (dark) Color.White else Color(0xFF18181B)

    Column(Modifier.fillMaxWidth().background(bg)) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Start: toggle / back + studio icon + title/badge/subtitle
            Row(
                Modifier.then(if (center == null) Modifier.weight(1f) else Modifier),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onToggleSidebar != null) {
                    // Ghost header: the toggle is a floating round island (zinc-100 / zinc-900, hairline border, soft shadow).
                    Box(Modifier.floatingCircle(), contentAlignment = Alignment.Center) {
                        WIconBtn(
                            icon = if (!Lang.rtl) LuPanelLeft else LuPanelRight,
                            desc = tr(R.string.s_426510a4),
                            size = 40.dp,
                            glyph = 20.dp,
                            tint = toggleTint,
                            onClick = onToggleSidebar,
                        )
                        if (runsDot) {
                            Box(Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 5.dp).size(7.dp).clip(CircleShape).background(W.live))
                        }
                    }
                } else if (onBack != null) {
                    IconButton(onBack, Modifier.floatingCircle()) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, Loc.pick("رجوع", "Back"), Modifier.size(20.dp), tint = toggleTint)
                    }
                }

                if (icon != null && showTitle && title.isNotBlank()) {
                    // Floating title pill: line icon + title (+ subtitle), no bar.
                    Row(
                        Modifier.weight(1f, fill = false).floatingPill().padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(icon, null, Modifier.size(18.dp), tint = resolvedIconTint)
                        Column {
                            Text(title, color = titleCol, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            if (!subtitle.isNullOrBlank()) {
                                Text(subtitle, color = subCol, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                        }
                    }
                } else if (showTitle && title.isNotBlank()) {
                    // Floating title pill too: every header element is the same
                    // small grey island, never bare text on a bar.
                    Column(Modifier.weight(1f, fill = false).floatingPill().padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                title,
                                color = titleCol,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            if (!badge.isNullOrBlank()) {
                                Text("·", color = subCol, fontSize = 12.sp)
                                Text(
                                    badge,
                                    color = subCol,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                subtitle,
                                color = subCol,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (center != null) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center, content = center)
            }

            // End: custom actions + notifications (balance lives ONLY in the drawer per standing rule)
            Row(
                (if (transparent && actionsCapsule) Modifier else Modifier),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (transparent) 8.dp else 4.dp),
            ) {
                actions?.invoke(this)
                if (showNotifications && onNotifications != null) {
                    Box(Modifier.floatingCircle(), contentAlignment = Alignment.Center) {
                        WIconBtn(
                            icon = LuBell,
                            desc = Loc.pick("الإشعارات", "Notifications"),
                            size = 40.dp,
                            glyph = 19.dp,
                            tint = toggleTint,
                            onClick = onNotifications,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TopBar(
    tab: Tab,
    model: String?,
    onMenu: () -> Unit,
    onModel: () -> Unit,
    onNew: () -> Unit,
    temp: Boolean = false,
    onTemp: (() -> Unit)? = null,
    preview: Boolean,
    currentType: String = "text",
    onNotif: (() -> Unit)? = null,
    onNewChat: ((String) -> Unit)? = null,
) = Column(Modifier.fillMaxWidth()) {
    var sheet by remember { mutableStateOf(preview && PreviewFlags.screen == "convsheet") }
    if (model == null) {
        // Non-chat studio / hub tabs: exact StudioHeader chrome (showBalance=false per standing rule)
        val tabIcon = when (tab) {
            Tab.Studios -> LuLayoutGrid
            Tab.Files -> LuFolder
            Tab.Account -> LuUser
            else -> LuMessageSquare
        }
        val tabSub = when (tab) {
            Tab.Studios -> Loc.pick("كل استوديوهات التصميم والبناء", "All creative & build studios")
            Tab.Files -> Loc.pick("ملفاتك وصورك وفيديوهاتك", "Your generated media & files")
            Tab.Account -> Loc.pick("حسابك وإعداداتك", "Profile, plan & preferences")
            else -> null
        }
        StudioHeader(
            title = tab.label,
            subtitle = tabSub,
            icon = tabIcon,
            theme = "canvas",
            transparent = false,
            showNotifications = onNotif != null,
            showBalance = false,
            onToggleSidebar = onMenu,
            onNotifications = onNotif,
            runsDot = RunsDot.has,
            actions = { BgHeaderIcon() },
        )
    } else {
        // Transparent chat top bar (Chat.tsx header + StudioHeader alignment, showBalance=false)
        val inChat = ChatBusy.msgCount > 0
        val showMediaBadge = false  // ANDROID-UI-1206 (#11): the header never shows the chat title or a studio chip; same as the website.
        val mediaTitle = CurrentChat.title.takeIf {
            it.isNotBlank() && it !in listOf("دردشة جديدة", "New Chat", "توليد صور", "توليد فيديو")
        } ?: if (currentType == "image") (Loc.pick("توليد صور", "Image Studio"))
        else (Loc.pick("توليد فيديو", "Video Studio"))

        StudioHeader(
            title = if (showMediaBadge) mediaTitle else "",
            icon = when {
                currentType == "image" -> LuImage
                currentType == "video" -> LuFilm
                else -> null
            },
            iconBg = if (IsDark) Color(0xFF2F2F2F) else Color(0xFFF4F4F5),
            iconBorder = if (IsDark) Color(0xFF3A3A3A) else Color(0xE6E4E4E7),
            theme = "canvas",
            transparent = true,
            showNotifications = false,
            showBalance = false,
            showTitle = showMediaBadge,
            onToggleSidebar = onMenu,
            runsDot = RunsDot.has,
            center = if (temp) ({
                Text(
                    Loc.pick("دردشة مؤقتة", "Incognito chat"),
                    color = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF52525B),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.floatingPill().padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }) else null,
            actionsCapsule = currentType != "image" && currentType != "video",
            actions = {
                val isImageOrVideo = currentType == "image" || currentType == "video"
                // The model switcher: opens ModelSheet so the current mode is visible and changeable.
                // ANDROID-UI-1206 (#11): model/power picker removed from every header; it lives only inside the composer, like the website.
                // Owner formation: nothing else on this side — temporary only
                // before the first message, then the ⋮+new capsule. (Running
                // tasks stay reachable from the drawer / non-chat headers.)
                // Owner formation: start of chat = temporary-chat button only (left).
                // After the first message: one light-grey capsule, ⋮ against the wall
                // (visual left in RTL) with the new-chat button beside it.
                val webTint = if (IsDark) Color.White else Color(0xFF27272A)
                if (isImageOrVideo && !inChat) {
                    if (onTemp != null) Box(Modifier.floatingCircle(), contentAlignment = Alignment.Center) { WIconBtn(if (temp) LuX else NajeGhost, Loc.pick(if (temp) "إنهاء وضع الدردشة المؤقتة" else "دردشة مؤقتة", if (temp) "Exit incognito chat" else "Temporary chat"), size = 40.dp, glyph = 20.dp, tint = webTint) { onTemp.invoke() } }
                } else if (isImageOrVideo) {
                    if (inChat) {
                        Row(Modifier.floatingCapsule(), verticalAlignment = Alignment.CenterVertically) {
                            WIconBtn(LuNewChat, Loc.pick("دردشة جديدة", "New chat"), size = 36.dp, glyph = 20.dp, tint = webTint) { onNewChat?.invoke(currentType) ?: onNew() }
                            WIconBtn(LuEllipsisVertical, Loc.pick("خيارات المحادثة", "Chat options"), size = 36.dp, glyph = 20.dp, tint = webTint, active = sheet) { sheet = true }
                        }
                        if (sheet) ConversationSheet(
                            preview = preview,
                            onNew = onNew,
                            currentType = currentType,
                            hasMessages = inChat,
                            onNewPrimary = { onNewChat?.invoke("text") ?: onNew() },
                            onNewSameType = { onNewChat?.invoke(currentType) ?: onNew() },
                        ) { sheet = false }
                    }
                } else if (!inChat && !temp) {
                    if (onTemp != null) Box(Modifier.floatingCircle(), contentAlignment = Alignment.Center) { WIconBtn(NajeGhost, Loc.pick("دردشة مؤقتة", "Temporary chat"), size = 40.dp, glyph = 20.dp, tint = webTint) { onTemp.invoke() } }
                } else if (!inChat && temp) {
                    if (onTemp != null) Box(Modifier.floatingCircle(), contentAlignment = Alignment.Center) { WIconBtn(LuX, Loc.pick("إنهاء وضع الدردشة المؤقتة", "Exit incognito chat"), size = 40.dp, glyph = 20.dp, tint = webTint) { onTemp.invoke() } }
                } else {
                    Row(Modifier.floatingCapsule(), verticalAlignment = Alignment.CenterVertically) {
                        if (temp) {
                            if (onTemp != null) WIconBtn(LuX, Loc.pick("إنهاء وضع الدردشة المؤقتة", "Exit incognito chat"), size = 36.dp, glyph = 20.dp, tint = webTint) {
                                TempLeave.ask(ChatBusy.msgCount) { onTemp.invoke() }
                            }
                            TempOverflowMenu(hasMessages = inChat, transcript = ChatBusy.transcript, onEnd = { TempLeave.ask(ChatBusy.msgCount) { TempChat.on = false; onNew() } })
                        } else {
                            WIconBtn(LuNewChat, Loc.pick("إنشاء دردشة جديدة", "New chat"), size = 36.dp, glyph = 20.dp, tint = webTint) { NewSpace.open = true }
                            WIconBtn(LuEllipsisVertical, Loc.pick("المزيد من الخيارات", "More options"), size = 36.dp, glyph = 20.dp, tint = webTint, active = sheet) { sheet = true }
                        }
                    }
                    if (!temp && sheet) ConversationSheet(
                        preview = preview,
                        onNew = onNew,
                        currentType = currentType,
                        hasMessages = inChat,
                        onNewPrimary = { onNewChat?.invoke("text") ?: onNew() },
                        onNewSameType = { onNewChat?.invoke(currentType) ?: onNew() },
                    ) { sheet = false }
                }
            },
        )
    }
}

@Composable
fun Field(v: String, onV: (String) -> Unit, label: String, secret: Boolean = false, kb: KeyboardType = KeyboardType.Text, modifier: Modifier = Modifier.fillMaxWidth()) =
    OutlinedTextField(v, onV, modifier, label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = kb),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None)

/** Google sign-in errors are always shown (never swallowed), in Arabic; technical details stay DEBUG-only. */
fun googleAuthError(e: Throwable): String = when (e) { is Backend.GoogleSignInError -> e.arabic() +
    if (BuildConfig.DEBUG) "\n" + e.debugDetails() else ""
    else -> "صار خطأ بالدخول بجوجل." +
        if (BuildConfig.DEBUG) "\n(${e.javaClass.simpleName}: ${e.message.orEmpty().take(160)})" else "" }

fun authError(e: Throwable): String { val m = e.message.orEmpty()
    return when { "password" in m.lowercase() || "credential" in m.lowercase() -> tr(R.string.s_c9b444ab)
        "no user" in m.lowercase() -> tr(R.string.s_7f173631); "already in use" in m -> tr(R.string.s_a50c5b11)
        "network" in m.lowercase() -> tr(R.string.s_f904d2fe); "badly formatted" in m -> tr(R.string.s_9c6420d9)
        "blocked" in m.lowercase() || "unusual" in m.lowercase() -> tr(R.string.s_fad51eac); else -> tr(R.string.s_5de69270) } }

@Composable
fun EmailLogin(onBack: () -> Unit, onDone: () -> Unit) {
    var email by remember { mutableStateOf("") }; var pass by remember { mutableStateOf("") }; var show by remember { mutableStateOf(false) }
    var signup by remember { mutableStateOf(false) }; var msg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var busy by remember { mutableStateOf(false) }; val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp), verticalArrangement = Arrangement.Center) {
        Spacer(Modifier.height(16.dp))
        IconButton(onBack, Modifier.floatingCircle()) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, tr(R.string.s_11e83767), Modifier.size(20.dp), tint = Ink) }
        Spacer(Modifier.height(32.dp))
        Text(tr(R.string.s_d760b429), fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(if (signup) tr(R.string.s_c26b7ac2) else tr(R.string.s_43c054de), color = Muted, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp, bottom = 32.dp))
        Field(email, { email = it }, tr(R.string.s_2436aacc), kb = KeyboardType.Email)
        val emailOk = android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() && email.trim().substringAfterLast('.').length >= 2
        // fixed-height slot: the error appearing/disappearing must not shift the fields while typing
        Box(Modifier.fillMaxWidth().height(22.dp).padding(top = 4.dp)) { if (email.isNotBlank() && !emailOk) Text(Loc.pick("اكتب بريد صحيح، مثل name@gmail.com", "Enter a valid email, like name@gmail.com"), color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth(), label = { Text(tr(R.string.s_bcb75ee3)) }, singleLine = true, shape = RoundedCornerShape(12.dp),
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = { IconButton({ show = !show }) { Icon(if (show) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (show) tr(R.string.s_cdd3df9b) else tr(R.string.s_fc2df498)) } },
            supportingText = { if (signup) Text(tr(R.string.s_5c83deec)) })
        Box(Modifier.fillMaxWidth().height(28.dp).padding(top = 4.dp)) { msg?.let { (ok, t) -> Text(t, color = if (ok) Accent else MaterialTheme.colorScheme.error, fontSize = 13.sp) } }
        Spacer(Modifier.height(20.dp))
        Button({ busy = true; msg = null; scope.launch {
            runCatching { if (signup) Backend.signUp(email.trim(), pass) else Backend.signIn(email.trim(), pass) }
                .onSuccess { onDone() }.onFailure { msg = false to authError(it) }; busy = false } },
            Modifier.fillMaxWidth().height(52.dp), enabled = !busy && emailOk && pass.length >= 6, shape = RoundedCornerShape(12.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary) else Text(if (signup) tr(R.string.s_0bdf2a9d) else tr(R.string.s_269168cf)) }
        val gctx = LocalContext.current
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { HorizontalDivider(Modifier.weight(1f), color = Line.copy(alpha = .6f), thickness = 0.5.dp); Text(tr(R.string.s_bfcc44bb), color = Muted, fontSize = 12.sp); HorizontalDivider(Modifier.weight(1f), color = Line.copy(alpha = .6f), thickness = 0.5.dp) }
        OutlinedButton({ busy = true; msg = null; scope.launch { runCatching { Backend.googleSignIn(gctx) }.onSuccess { onDone() }
            .onFailure { android.util.Log.e("NajeAuth", "google login failed", it); msg = false to googleAuthError(it) }; busy = false } },
            Modifier.fillMaxWidth().height(52.dp), enabled = !busy, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, Line)) {
            Image(painterResource(R.drawable.ic_google), null, Modifier.size(18.dp)); Spacer(Modifier.width(10.dp)); Text(tr(R.string.s_6bce7367), color = Ink) }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ signup = !signup; msg = null }, Modifier.heightIn(min = 48.dp)) { Text(if (signup) tr(R.string.s_9656ea26) else tr(R.string.s_9f831059)) }
            if (!signup) TextButton({ if (!email.contains('@')) { msg = false to tr(R.string.s_09dff67b) } else scope.launch {
                msg = runCatching { Backend.reset(email.trim()) }.fold({ true to tr(R.string.s_431009f1) }, { false to authError(it) }) } }, Modifier.heightIn(min = 48.dp)) {
                Text(tr(R.string.s_0252afbd), color = Muted) }
        }
        Spacer(Modifier.height(32.dp))
        Text(tr(R.string.s_fb2a9ece), color = Muted, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

fun sampleChat() = listOf(
    Msg("user", tr(R.string.s_2337ba1e)),
    Msg("assistant", tr(R.string.s_65030291), "proposal",
        proposal = org.json.JSONObject("""{"missionTitle":"تقرير مبيعات الربع الثالث","totalEstimatedPoints":12,"steps":[{"title":"تحليل البيانات","description":"تنظيف الأعمدة وحساب المجاميع الشهرية","tools":[{"name":"analyze","estimatedPoints":4}]},{"title":"الرسوم البيانية","description":"رسم أعمدة للمبيعات وخط للنمو","tools":[{"name":"chart","estimatedPoints":5}]},{"title":"إخراج PDF","description":"صفحتين بخط عربي واضح","tools":[{"name":"pdf","estimatedPoints":3}]}]}""")))

fun fmtTime(ms: Long): String = keepLatn(SimpleDateFormat(tr(R.string.s_ac20e283), Lang.locale).format(Date(ms)))

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun HistoryScreen(preview: Boolean, inline: Boolean = false, reload: Any? = null, onDeleted: (String) -> Unit = {}, open: (String, String) -> Unit) {
    val ctx = LocalContext.current
    var types by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var list by remember { mutableStateOf<List<Triple<String, String, Long>>?>(if (preview) listOf(Triple("s1", tr(R.string.s_288b042f), System.currentTimeMillis() - 3_600_000),
        Triple("s2", tr(R.string.s_770f88f0), System.currentTimeMillis() - 86_400_000), Triple("s3", tr(R.string.s_9a311734), System.currentTimeMillis() - 3 * 86_400_000)) else null) }
    var offline by remember { mutableStateOf(false) }; var refresh by remember { mutableIntStateOf(0) }
    var pinned by remember { mutableStateOf(if (preview) setOf("s1") else emptySet<String>()) }; var menu by remember { mutableStateOf<Pair<String, String>?>(if (preview && PreviewFlags.screen == "chatactions") "s1" to tr(R.string.s_288b042f) else null) }
    menu?.let { (id, t) ->
        ChatOptionsMenuSheet(
            chatId = id,
            chatTitle = t,
            chatType = types[id] ?: "text",
            isPinned = id in pinned,
            hasMessages = true,
            preview = preview,
            onDeleted = {
                list = list?.filterNot { it.first == id }
                onDeleted(id)
            },
            onChanged = { refresh++ },
            extraRows = { close ->
                ChatArchiveActionRow(id, t, preview, onChanged = { refresh++ }, close = close)
                ChatExportActionRow(id, t, close)
            },
            dismiss = { menu = null },
        )
    }
    // The drawer is composed while closed: reload each time it opens and after every finished delete, not only once at launch.
    LaunchedEffect(refresh, PendingChatDelete.tick, reload) { if (preview || reload == false) return@LaunchedEffect
        // Local.chats parses the whole on-device chats JSON (full message
        // bodies) and BrandStore.list reads files: keep both off the main
        // thread so opening the drawer never blocks a frame on disk/JSON.
        val (local, fallbackLocal) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val all = Local.chats(ctx)
            all.filter { it.first.startsWith("android-") && !PendingChatDelete.isHidden(it.first) } to
                all.filterNot { PendingChatDelete.isHidden(it.first) }
        }
        runCatching { Backend.remoteChats() }.onSuccess { r ->
            // Every id access below is null-safe: a single malformed doc must not
            // kill the list, and ids must be unique for the LazyColumn keys.
            val seen = r.mapNotNull { o -> historyDocId(o)?.takeIf { !PendingChatDelete.isHidden(it) }?.let { id -> id to o } }
            offline = false
            val cachedTypes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                ChatCache.putIndex(ctx, seen.map { it.second })
                ChatArchive.mirrorRemote(ctx, seen.map { it.second })
                ChatCache.index(ctx).associate { it.id to it.type }
            }
            val remoteTypes = seen.associate { (id, o) -> id to o.optString("type", "text") }
            types = cachedTypes + remoteTypes
            pinned = seen.filter { it.second.optBoolean("isPinned") }.map { it.first }.toSet()
            val remoteRows = seen.map { (id, o) -> Triple(id, o.optString("title").ifBlank { tr(R.string.s_b9dae952) } + (if (o.optString("platform") == "android") "" else tr(R.string.s_013bc80a)), o.optLong("updatedAt", o.optLong("createdAt"))) }
            list = mergeHistoryRows(remoteRows, local) }
            .onFailure { e ->
                val net = e is java.net.UnknownHostException || e is java.net.ConnectException || e is java.net.SocketTimeoutException ||
                    e.cause is java.net.UnknownHostException || e.cause is java.net.ConnectException ||
                    (e.message?.contains("Unable to resolve", true) == true) || (e.message?.contains("Failed to connect", true) == true) ||
                    (e.message?.contains("timeout", true) == true && e !is ApiError)
                offline = net
                list = fallbackLocal
                android.util.Log.w("NajeHistory", "remoteChats failed net=$net: ${e.javaClass.simpleName} ${e.message}")
            }
        // Owner note: Naje Brand chats (kept on the phone) show in the same history.
        val brand = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            BrandStore.list(ctx).filterNot { PendingChatDelete.isHidden(it.id) }
        }
        if (brand.isNotEmpty()) { types = types + brand.associate { it.id to "brand" }
            list = mergeHistoryRows(list ?: emptyList(), brand.map { Triple(it.id, it.title, it.at) }) }
        }
    when {
        list == null -> SkeletonList(if (inline) 4 else 6, (if (inline) Modifier.fillMaxWidth() else Modifier.fillMaxSize()).padding(top = 8.dp))
        list!!.isEmpty() -> Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.History, null, Modifier.size(28.dp), tint = W.zinc300)
            Text(Loc.pick("لا توجد محادثات مسبقة.", "No previous chats."), Modifier.padding(top = 6.dp), color = androidx.compose.ui.graphics.Color(0xFFA1A1AA), fontSize = 11.sp) }
        else -> Column { if (offline) ErrorRetry(tr(R.string.s_993f22e5), onRetry = { refresh++ })
            var pr by remember { mutableStateOf(false) }; LaunchedEffect(list) { pr = false }
            // recents() hits SharedPreferences once per row; compute rows only
            // when the inputs change, not on every recomposition of the drawer.
            val rows = remember(list, pinned, PendingChatDelete.id, PendingChatDelete.tick) {
                ChatArchive.recents(ctx, list!!).filterNot { PendingChatDelete.isHidden(it.first) }.distinctBy { it.first }.sortedByDescending { it.first in pinned }
            }
            PendingDeleteLine()
            // inline = inside the drawer's single scroll (no nested lazy list, so the whole sidebar scrolls as one page).
            if (inline) Column { rows.take(40).forEach { (id, t, _) -> key(id) { WChatRow(t, types[id] ?: "text", id in pinned, { if (!preview) open(id, types[id] ?: "text") }) { menu = id to t } } } }
            else androidx.compose.material3.pulltorefresh.PullToRefreshBox(pr, { pr = true; refresh++ }) {
            LazyColumn(Modifier.fillMaxSize()) { items(rows, key = { it.first }) { (id, t, at) -> WChatRow(t, types[id] ?: "text", id in pinned, { if (!preview) open(id, types[id] ?: "text") }) { menu = id to t } } } } }
    }
}

@Composable fun FilesScreen(preview: Boolean) {
    val ctx = LocalContext.current
    val list = remember { if (preview) listOf(Triple("https://example.com/sales-report.pdf", tr(R.string.s_c8566399), 0L), Triple("https://example.com/chart.png", tr(R.string.s_c8566399), 0L), Triple("https://example.com/logo-intro.mp4", tr(R.string.s_2d7eed4f), 0L)) else Local.files(ctx) }
    if (list.isEmpty()) { StateMsg(Icons.Outlined.Folder, tr(R.string.s_17c64383), tr(R.string.s_2992bcda)); return }
    LazyColumn { items(list) { (u, from, _) -> ListRow(mediaNameOf(u).take(40), from, fileIcon(u)) {
        IconButton({ if (!preview) download(ctx, u) }) { Icon(Icons.Outlined.Download, tr(R.string.s_99dae68e), tint = Accent) } }
        NajeDivider(Modifier.padding(start = 58.dp)) } }
}

@Composable fun RedeemBox(preview: Boolean, onRedeemed: () -> Unit = {}) {
    var code by remember { mutableStateOf("") }; var msg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }; var busy by remember { mutableStateOf(false) }
    var gained by remember { mutableStateOf<Double?>(null) }
    val scope = rememberCoroutineScope()
    Text(tr(R.string.s_a7164d8e), color = Ink, style = MaterialTheme.typography.bodyLarge)
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        // No forced XXXX-XXXX shaping: longer/prefixed server codes must pass through intact.
        Field(code, { raw -> code = normalizeRedeemCode(raw) }, tr(R.string.s_1f41be38), modifier = Modifier.weight(1f)); Spacer(Modifier.width(10.dp))
        Button({ busy = true; scope.launch {
            msg = if (preview) {
                gained = 50.0; true to (Loc.pick("تم الاستبدال", "Redeemed"))
            } else runCatching { Backend.redeem(code.trim()) }.fold({
                val pts = it.optDouble("points", it.optDouble("amount", it.optDouble("credited", 0.0)))
                gained = pts.takeIf { p -> p > 0 }
                ChargeFlash.pulse()
                code = ""
                onRedeemed()
                true to (Loc.pick("تم الاستبدال", "Redeemed"))
            }, { false to humanError(it, tr(R.string.s_bdab407c), tr(R.string.s_bdab407c)) })
            busy = false
        } }, Modifier.heightIn(min = 44.dp), enabled = code.isNotBlank() && !busy, shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = NajeAccent.color, contentColor = NajeAccent.onColor)) {
            if (busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = NajeAccent.onColor) else Text(tr(R.string.s_42df41a8), fontWeight = FontWeight.SemiBold) }
    }
    // DETAILS #303 — drawn check + points rolling up
    msg?.let { (ok, t) ->
        if (ok) Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            DrawnCheck(true, Ink, 22.dp); Spacer(Modifier.width(10.dp))
            Column { Text(t, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                gained?.let { g -> AnimatedPoints(g, androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold), Ink) { n -> Loc.pick("+$n نقطة", "+$n pts") } } }
        } else Text(t, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable fun AccountScreen(preview: Boolean, focusCredits: Boolean, focusStore: Boolean, theme: String, setTheme: (String) -> Unit, focusSettings: Boolean = false, onOut: () -> Unit) {
    val ctx = LocalContext.current
    if (preview && Billing.wallet.value == null) Billing.wallet.value = previewWallet()
    var bal by remember { mutableStateOf<Double?>(if (preview) previewWallet().optDouble("balance", 0.0) else null) }; var err by remember { mutableStateOf(false) }
    var lowBal by remember { mutableStateOf(false) }
    val balScope = rememberCoroutineScope()
    suspend fun refreshBal() { runCatching { Backend.balance() }.onSuccess {
        bal = it
        if (it < 10.0) {
            val day = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
            if (Prefs.lowBalWarnedDay(ctx) != day) { Prefs.setLowBalWarnedDay(ctx, day); lowBal = true }
        }
    }.onFailure { err = true } }
    LaunchedEffect(Unit) { if (!preview) refreshBal() }
    // Freeze fix (root cause): ProfileExtras below the fold reads its labels
    // through WebData.t(), whose first call reads + parses the ~438KB
    // assets/web/i18n_ar.json. That used to happen synchronously on the main
    // thread inside the first composition, because the whole screen was one
    // Column+verticalScroll that composed/measured every section (identity,
    // balance, usage, spend, redeem, assistant rows, profile, appearance,
    // feel, about, delete — ~40 rows, 6 switches, 2 text fields, ~35 icon
    // vectors, first-touch class loading for all of them) in a single frame
    // while AnimatedContent still held the outgoing chat. Now: (1) sections
    // are LazyColumn items, so only the visible ones compose/measure on the
    // first frame; (2) the WebData pack is warmed on IO before the user can
    // scroll to ProfileExtras, so its first composition is a map lookup.
    LaunchedEffect(Unit) { if (!preview) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { WebData.preload(ctx) } } }
    var legalDoc by remember { mutableStateOf<String?>(null) }; legalDoc?.let { LegalReader(it) { legalDoc = null } }
    // Round 2 Settings: web card language (rounded-2xl, zinc-200 hairline, white card), grouped sections with quiet labels.
    var report by remember { mutableStateOf(false) }
    var adminGrant by remember { mutableStateOf(false) }
    var botBetaOpen by remember { mutableStateOf(false) }
    var botMemoryOpen by remember { mutableStateOf(false) }
    var botTasksOpen by remember { mutableStateOf(false) }
    var botSkillsOpen by remember { mutableStateOf(false) }
    var botRoutinesOpen by remember { mutableStateOf(false) }
    var botConnectorsOpen by remember { mutableStateOf(false) }
    var botVaultOpen by remember { mutableStateOf(false) }
    var botApprovalsOpen by remember { mutableStateOf(false) }
    var botChannelsOpen by remember { mutableStateOf(false) }
    var botPagesOpen by remember { mutableStateOf(false) }
    var botUsageOpen by remember { mutableStateOf(false) }
    var usageOpen by remember { mutableStateOf(false) }
    var assistantSettingsOpen by remember { mutableStateOf(false) }
    var languagesOpen by remember { mutableStateOf(false) }
    var confirmOut by remember { mutableStateOf(false) }
    var identityTick by remember { mutableIntStateOf(0) }
    var rm by remember { mutableStateOf(Prefs.reduceMotion(ctx)) }
    var hap by remember { mutableStateOf(Prefs.haptics(ctx)) }
    val lastPurchase = remember { Prefs.lastPurchase(ctx) }
    val focusOnly = focusCredits || focusStore
    val sections = buildList {
        if (!focusOnly) add("identity")
        add("balance"); add("plans")
        // nov30-30a: Settings → الاستخدام only when the server reports meteredBilling=true.
        if (UserFlags.metered || preview) add("usage")
        add("spend"); add("redeem")
        if (UserFlags.admin && !focusOnly) add("admin")
        // «مساعدك» settings entry rows: hidden unless the server enables at least one NAJE_BOT_* flag.
        if ((BotFeatureFlags.anyBotFlagEnabled || preview) && !focusOnly) add("assistant")
        if (!focusOnly) {
            add("profile"); add("appearance"); add("feel"); add("about")
            add("version"); add("signout"); add("delete")
        }
    }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    if (focusSettings) LaunchedEffect(Unit) { listState.scrollToItem(sections.lastIndex) }
    LazyColumn(
        Modifier.fillMaxSize().background(W.groupedBg),
        state = listState,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        items(sections, key = { it }) { section ->
            Column(Modifier.fillMaxWidth()) {
                when (section) {
                    "identity" -> SettingsIdentity(preview, identityTick)
                    // No Telegram card here (owner): channels live in assistant settings.
                    "balance" -> {
                        SetLabel(tr(R.string.s_3a5dee6a))
                        SetCard(Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                bal?.let { b ->
                                    AnimatedPoints(b, androidx.compose.ui.text.TextStyle(fontFamily = Cairo, fontSize = 36.sp, fontWeight = FontWeight.Bold), Ink) { tr(R.string.s_b2b7a3a0, it) }
                                } ?: Text(if (err) tr(R.string.s_7a60c078) else "…", color = Muted, fontSize = 15.sp) }
                            Text(tr(R.string.s_fd82889c), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                            if (lowBal) Text(Loc.pick("نقاطك تحت 10. اشحن وقت ما بدك.", "Under 10 points. Top up when you want."),
                                color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 10.dp).clip(CircleShape).background(W.zinc100)
                                    .clickable { PayGate.show = true }.padding(10.dp, 4.dp))
                            lastPurchase?.let { (_, pts, at) ->
                                val whenStr = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(at))
                                Text(Loc.pick("آخر شراء · $pts نقطة · $whenStr", "Last purchase · $pts pts · $whenStr"), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
                        }
                    }
                    "plans" -> { Spacer(Modifier.height(10.dp)); PlansSettingsRow() }
                    "usage" -> {
                        SetLabel(Loc.pick("الاستخدام", "Usage"))
                        SetCard { UsageSettingsSection(preview) { usageOpen = true } }
                    }
                    "spend" -> {
                        SetLabel(Loc.pick("الصرف", "Spending"))
                        SetCard(Modifier.padding(16.dp)) { SpendSettings(preview) }
                    }
                    "redeem" -> {
                        SetLabel(Loc.pick("كود هدية", "Gift code"))
                        SetCard(Modifier.padding(16.dp)) { RedeemBox(preview) { balScope.launch { refreshBal() } } }
                    }
                    // Admin only (server /api/me/flags; the endpoint re-checks): charge a plan or points to a user by their in-app email.
                    "admin" -> {
                        SetLabel(Loc.pick("الإدارة", "Admin"))
                        SetCard { SetRow(Loc.pick("شحن باقة لمستخدم", "Charge a plan to a user"), Icons.Outlined.CardGiftcard, Loc.pick("بإيميل حسابه بالتطبيق", "By their Naje account email")) { adminGrant = true } }
                    }
                    "assistant" -> {
                        SetLabel(Loc.pick("مساعدك", "Your Assistant"))
                        SetCard {
                            SetRow(Loc.pick("إعدادات المساعد", "Assistant settings"), Icons.Outlined.Tune, Loc.pick("قنواته وموصّلاته وخزنته وذاكرته", "Its channels, connectors, vault and memory")) { assistantSettingsOpen = true }
                            SetDivider()
                            SetRow(Loc.pick("المهام المباشرة (تجريبي)", "Live tasks (Beta)"), Icons.Outlined.Bolt, Loc.pick("المهام المباشرة وبث الأحداث", "Live tasks and event stream")) { botBetaOpen = true }
                            if (BotFeatureFlags.memoryEnabled) {
                                SetDivider()
                                SetRow(Loc.pick("ذاكرة المساعد", "Assistant memory"), Icons.Outlined.Psychology, Loc.pick("الذاكرة المصنّفة، التعديل، الحذف والتصدير", "Typed memory, edit, delete & export")) { botMemoryOpen = true }
                            }
                            if (BotFeatureFlags.tasksScreenEnabled) {
                                SetDivider()
                                SetRow(Loc.pick("المهام والطوابير", "Tasks & queues"), Icons.Outlined.PlaylistPlay, Loc.pick("الجارية والمعلقة والفاشلة مع استئناف", "Running, waiting & failed tasks with resume")) { botTasksOpen = true }
                            }
                            if (BotFeatureFlags.skillsEnabled) {
                                SetDivider()
                                SetRow(Loc.pick("كتالوج المهارات", "Skills catalog"), Icons.Outlined.Extension, Loc.pick("المهارات الرسمية ومهاراتك مع التفعيل والتعطيل", "Official & user skills with enable/disable")) { botSkillsOpen = true }
                            }
                            if (BotFeatureFlags.routinesEnabled) {
                                SetDivider()
                                SetRow(Loc.pick("الروتينات والمحفّزات", "Routines & triggers"), Icons.Outlined.Schedule, Loc.pick("الجدولة الطبيعية، سجل التشغيلات، الميزانية وWebhook", "Schedules, run history, budgets & webhooks")) { botRoutinesOpen = true }
                            }
                            if (BotFeatureFlags.connectorsEnabled) {
                                SetDivider()
                                SetRow(Loc.pick("إضافاتك", "Your add-ons"), LuPlug, if (BotConnectorHealth.attentionCount > 0) (Loc.pick("${BotConnectorHealth.attentionCount} بده إعادة ربط", "${BotConnectorHealth.attentionCount} need reconnecting")) else (Loc.pick("حساباتك كأدوات مع صلاحية لكل أداة", "Accounts as tools, per-tool permissions"))) { botConnectorsOpen = true }
                            }
                            if (BotFeatureFlags.vaultEnabled) {
                                SetDivider()
                                SetRow(Loc.pick("خزنة ناجي", "Naje Vault"), Icons.Outlined.EnhancedEncryption, Loc.pick("تسجيلات الدخول والبطاقات المشفّرة بالبصمة", "Encrypted logins & cards behind biometric lock")) { botVaultOpen = true }
                            }
                            if (BotFeatureFlags.approvalsEnabled) {
                                SetDivider()
                                SetRow(Loc.pick("الموافقات والمسودات", "Approvals & drafts"), Icons.Outlined.FactCheck, if (BotApprovalBadge.pendingCount > 0) (Loc.pick("${BotApprovalBadge.pendingCount} بانتظار موافقتك", "${BotApprovalBadge.pendingCount} pending review")) else (Loc.pick("موافقة الإجراءات الخارجية وتعديل المسودات", "Approve external actions & edit drafts"))) { botApprovalsOpen = true }
                            }
                            if (BotFeatureFlags.channelsHubEnabled) {
                                SetDivider()
                                SetRow(Loc.pick("القنوات وساعات الهدوء والصوت", "Channels, quiet hours & voice"), Icons.Outlined.Send, Loc.pick("ربط تيليجرام، فئات الإشعارات، ومذكرة صوتية للمساعد", "Link Telegram, notification categories & voice memo")) { botChannelsOpen = true }
                            }
                            if (BotFeatureFlags.pagesHubEnabled) {
                                SetDivider()
                                SetRow(Loc.pick("الصفحات والـ Artifacts", "Pages & Artifacts"), Icons.Outlined.AutoStories, Loc.pick("صفحات منظّمة مع مشاركة وإلغاء ومعاينة معزولة", "Interactive pages with share/revoke & sandboxed previews")) { botPagesOpen = true }
                            }
                            if (BotFeatureFlags.billingHubEnabled) {
                                SetDivider()
                                SetRow(
                                    Loc.pick("استخدام المساعد والحدود", "Assistant usage & plan limits"),
                                    Icons.Outlined.Analytics,
                                    if (BotUsageAlertBadge.softStopped || BotUsageAlertBadge.activeLevel != BotBudgetAlertLevel.OK) {
                                        BotUsageAlertBadge.activeLevel.label(!Lang.rtl)
                                    } else Loc.pick("حسب اليوم والمساعد والميزة + تنبيهات الميزانية", "Per day, assistant & feature + budget alerts"),
                                ) { botUsageOpen = true }
                            }
                        }
                    }
                    "profile" -> {
                        SetLabel(tr(R.string.s_e9c893dd))
                        SetCard(Modifier.padding(16.dp)) { ProfileEdit(preview) { identityTick++ } }
                        Spacer(Modifier.height(10.dp)); SetCard { ProfileExtras(preview, onOut, showDelete = false) }
                    }
                    "appearance" -> {
                        SetLabel(Loc.pick("الشكل واللغة", "Appearance"))
                        SetCard {
                            // «المظهر» once: theme + text size + app lock + data live in the
                            // appearance screen reached from its single row below.
                            SetRow(Loc.pick("اللغات", "Languages"), Icons.Outlined.Language, when (Lang.pref) {
                                "ar" -> "العربية"; "en" -> "English"; "fr" -> "Français"; "es" -> "Español"; "tr" -> "Türkçe"
                                "pt" -> "Português"; "de" -> "Deutsch"; "zh" -> "简体中文"; "ja" -> "日本語"; "hi" -> "हिन्दी"
                                else -> Loc.pick("لغة النظام", "System default")
                            }) { languagesOpen = true }
                            SetDivider()
                            AppearanceSettingsRow(theme, setTheme, preview)
                            SetDivider()
                            AccentColorsRow()
                            SetDivider()
                            FirstRunTipsSettingsRow()
                        }
                    }
                    "feel" -> {
                        SetLabel(Loc.pick("الإحساس", "Feel"))
                        SetCard {
                            SetToggle(Loc.pick("تقليل الحركة", "Reduce motion"), Icons.Outlined.Animation, rm) { rm = it; Prefs.setReduceMotion(ctx, it); Prefs.reduceMotionOn = it }
                            SetDivider()
                            SetToggle(Loc.pick("الاهتزاز عند اللمس", "Haptics"), Icons.Outlined.Vibration, hap) { hap = it; Prefs.setHaptics(ctx, it); Prefs.hapticsOn = it }
                            SystemEntry.AssistantSettingsRow()
                        }
                    }
                    "about" -> {
                        SetLabel(Loc.pick("عن ناجي", "About Naje"))
                        SetCard {
                            SetRow(tr(R.string.s_c7a00bae), Icons.Outlined.Lock) { legalDoc = "privacy" }
                            SetDivider()
                            SetRow(tr(R.string.s_0abee586), Icons.Outlined.Description) { legalDoc = "terms" }
                            SetDivider()
                            SetRow(Loc.pick("بلّغ عن مشكلة", "Report a problem"), Icons.Outlined.Campaign) { report = true }
                        }
                    }
                    "version" -> Text(Loc.ar("ناجي ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"), Modifier.fillMaxWidth().padding(top = 18.dp).pointerInput(Unit) { detectTapGestures(onLongPress = {
                        (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("Naje", "Naje ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"))
                        android.widget.Toast.makeText(ctx, Loc.pick("انتسخ رقم الإصدار", "Version copied"), android.widget.Toast.LENGTH_SHORT).show() }) },
                        color = W.muted, fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    "signout" -> {
                        Spacer(Modifier.height(22.dp)); SetCard {
                            Row(Modifier.fillMaxWidth().clickable { confirmOut = true }.heightIn(min = 52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Icon(Icons.Outlined.Logout, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                                Text(tr(R.string.s_5c4e4796), color = MaterialTheme.colorScheme.error, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) } }
                    }
                    // Delete account: once, and the very last thing on the screen.
                    "delete" -> {
                        Spacer(Modifier.height(10.dp)); SetCard {
                            SetRow(tr(R.string.pf_danger), Icons.Outlined.DeleteForever, Loc.pick("تأكيد على خطوتين، وبعدها ما في رجعة", "Two-step confirmation, then it's final"), danger = true) { PrivacyControls.requestDelete() } }
                    }
                }
            }
        }
    }
    if (report) ReportProblemSheet { report = false }
    if (adminGrant && UserFlags.admin) AdminGrantSheet { adminGrant = false }
    if (botBetaOpen && BotFeatureFlags.anyBotFlagEnabled) BotBetaSheet(preview) { botBetaOpen = false }
    if (botMemoryOpen && BotFeatureFlags.memoryEnabled) BotMemoryScreenSheet(preview) { botMemoryOpen = false }
    if (botTasksOpen && BotFeatureFlags.tasksScreenEnabled) BotTasksScreenSheet(preview) { botTasksOpen = false }
    if (botSkillsOpen && BotFeatureFlags.skillsEnabled) BotSkillsCatalogSheet(preview) { botSkillsOpen = false }
    if (botRoutinesOpen && BotFeatureFlags.routinesEnabled) BotRoutinesScreenSheet(preview) { botRoutinesOpen = false }
    if (botConnectorsOpen && BotFeatureFlags.connectorsEnabled) BotConnectorsScreenSheet(preview) { botConnectorsOpen = false }
    if (botVaultOpen && BotFeatureFlags.vaultEnabled) BotVaultScreenSheet(preview) { botVaultOpen = false }
    if (botApprovalsOpen && BotFeatureFlags.approvalsEnabled) BotApprovalsScreenSheet(preview) { botApprovalsOpen = false }
    // D10 redirect target: reachable even if the hub flag is off, so linked
    // users are never stranded; the sheet itself degrades to «قريباً».
    if (botChannelsOpen) AssistantChannelsDestination(preview, bot = null) { botChannelsOpen = false }
    if (botPagesOpen && BotFeatureFlags.pagesHubEnabled) BotPagesLibrarySheet(preview) { botPagesOpen = false }
    if (botUsageOpen && BotFeatureFlags.billingHubEnabled) BotUsageScreenSheet(preview) { botUsageOpen = false }
    if (usageOpen && (UserFlags.metered || preview)) UsageHistorySheet(preview) { usageOpen = false }
    if (assistantSettingsOpen) AssistantSettingsFromApp(preview, theme, setTheme, onOut) { assistantSettingsOpen = false }
    if (languagesOpen) LanguagesScreen { languagesOpen = false }
    if (confirmOut) {
        val email = if (preview) "demo@example.com" else (Backend.auth?.currentUser?.email ?: "")
        AlertDialog({ confirmOut = false },
            title = { Text(Loc.pick("تسجيل الخروج؟", "Sign out?")) },
            text = { Text(Loc.pick("رح تطلع من $email", "Sign out of $email")) },
            confirmButton = { TextButton({ confirmOut = false; onOut() }) { Text(tr(R.string.s_5c4e4796), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ confirmOut = false }) { Text(Loc.pick("إلغاء", "Cancel"), color = Ink) } })
    }
}

/** Settings top: avatar initial + name + email (web profile chip, larger). */
@Composable fun SettingsIdentity(preview: Boolean, refreshTick: Int = 0) {
    @Suppress("UNUSED_EXPRESSION") refreshTick // re-read displayName after ProfileEdit saves
    val u = Backend.auth?.currentUser
    val name = if (preview) tr(R.string.s_6ff29903) else (u?.displayName?.takeIf { it.isNotBlank() } ?: u?.email?.substringBefore("@") ?: tr(R.string.s_c0f5269a))
    val email = if (preview) "demo@example.com" else (u?.email ?: "")
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(W.ink), contentAlignment = Alignment.Center) {
            Text(name.take(1).uppercase(), color = W.inverse, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (email.isNotBlank()) Text(email, color = W.muted, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
    }
}

/** web: section eyebrow — 11px bold zinc-500, generous top air. */
@Composable fun SetLabel(t: String) = Text(t, color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 22.dp, bottom = 8.dp))
/** web card: rounded-2xl · 1dp zinc-200 border · white (dark: #161616) · shadow-sm. */
@Composable fun SetCard(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    // Grouped style: white rounded card on the light-grey page (dark: #212121 on black).
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(W.groupedCard).border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(22.dp)).then(modifier), content = content)
}
@Composable fun SetDivider() = Box(Modifier.fillMaxWidth().padding(start = 60.dp).height(0.5.dp).background(W.line.copy(alpha = .6f)))
/** web segmented control: zinc-100 track, ink active pill with on-accent text. */
@Composable fun WSeg(opts: List<Pair<String, String>>, sel: String, modifier: Modifier = Modifier, onSel: (String) -> Unit) =
    Row(modifier.fillMaxWidth().clip(CircleShape).background(W.zinc100).padding(3.dp)) { opts.forEach { (k, l) -> val on = k == sel
        Box(Modifier.weight(1f).height(34.dp).clip(CircleShape).background(if (on) NajeAccent.color else androidx.compose.ui.graphics.Color.Transparent).clickable { onSel(k) }
            .semantics { selected = on }, contentAlignment = Alignment.Center) {
            Text(l, color = if (on) NajeAccent.onColor else W.icon, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) } } }
@Composable fun SetToggle(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, set: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().clickable { set(!on) }.heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        SetIcon(icon); Spacer(Modifier.width(12.dp))
        Text(label, Modifier.weight(1f), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Switch(on, set, colors = SwitchDefaults.colors(checkedTrackColor = NajeAccent.color, checkedThumbColor = NajeAccent.onColor, uncheckedTrackColor = W.zinc100, uncheckedBorderColor = W.line, uncheckedThumbColor = W.muted)) }
/** web icon tile: 32dp rounded-lg zinc-100 square holding an 18dp glyph. */
@Composable fun SetIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, danger: Boolean = false) =
    Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(W.zinc100), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(18.dp), tint = if (danger) MaterialTheme.colorScheme.error else Ink) }

@Composable fun PackageCard(p: Pkg) { val ctx = LocalContext.current; var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 16.dp, vertical = 14.dp).animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleMedium, color = Ink)
                Text(listOfNotNull(p.tagline, p.badge).joinToString(" · "), color = Muted, fontSize = 13.sp) }
                Column(horizontalAlignment = Alignment.End) {
                Text((Billing.prices[p.id]?.takeIf { it.isNotBlank() } ?: "$${p.usdFallback}") + (Loc.pick(" · شهري", " / month")), style = MaterialTheme.typography.titleMedium, color = Ink)
                Text(PlanCatalog.pointsLine.t.replace("{points}", p.points.toString()), color = Muted, fontSize = 12.sp)
            } }
            val sub = activeSub(p.id)
            if (sub != null) Text(sub.optLong("renewsAt", 0L).takeIf { it > 0 }?.let { Loc.pick("مشترك · بيتجدد بتاريخ ${walletDate(it)}", "Subscribed · renews on ${walletDate(it)}") }
                ?: (Loc.pick("مشترك · التجديد موقّف", "Subscribed · renewal is off")), color = Accent, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            if (open) { Spacer(Modifier.height(10.dp)); PlanCatalog.plan(p.id)?.let { PlanProductList(it) } ?: p.features.forEach { f -> Text(f, color = Ink, fontSize = 14.sp, lineHeight = 22.sp, modifier = Modifier.padding(vertical = 3.dp)) }
                Text(subscriptionTerms(p.points), color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 8.dp))
                if (sub != null) ManageSubscriptionButton(Billing.PRODUCT_OF[p.id]) else Button({ (ctx as? android.app.Activity)?.let { Billing.buy(it, p.id) } }, Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp), shape = RoundedCornerShape(12.dp), enabled = Billing.busy.value == null) {
                    if (Billing.busy.value == p.id) Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(10.dp)); Text(Loc.pick("بانتظار Google Play", "Waiting for Google Play"), color = MaterialTheme.colorScheme.onPrimary, fontSize = 13.sp)
                    } else Text(Loc.pick("اشترك عبر Google Play", "Subscribe with Google Play")) }
                Billing.status.value?.let { Text(it, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) } }
        } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun NotificationsSheet(preview: Boolean, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = W.groupedBg) {
    val scope = rememberCoroutineScope()
    // Immutable rows: mutating a JSONObject in place keeps the same reference, so
    // Compose list-equality sees no change and never recomposes on read flips.
    var items by remember { mutableStateOf<List<NotifItem>?>(if (preview) listOf(org.json.JSONObject()
        .put("title", tr(R.string.s_356f55c0)).put("message", tr(R.string.s_e5c7c893)).put("read", false).toNotifItem()) else null) }
    var err by remember { mutableStateOf<String?>(null) }
    fun patchRead(id: String) {
        if (preview || id.isBlank()) return
        scope.launch { runCatching { Backend.fsPatch("notifications", id, org.json.JSONObject().put("read", true)) } }
    }
    fun openNotif(n: NotifItem) {
        if (!n.read) { items = items?.let { markNotifRead(it, n.id) }; patchRead(n.id) }
        if (n.approvalId.isNotBlank()) {
            BotApprovalDeepLink.pending.value = BotPendingApprovalNav(approvalId = n.approvalId, botId = n.botId, fromPush = false)
            dismiss()
        } else if (n.link.isNotBlank()) {
            // Non-approval links (chats, studios) go through the normal deep-link lane.
            DeepLink.pending.value = n.link
            dismiss()
        }
    }
    // Signed-out users have no uid to query with; never query with an empty ownerId.
    LaunchedEffect(Unit) {
        val uid = Backend.uid
        if (!preview && uid == null) { items = emptyList(); return@LaunchedEffect }
        if (!preview) runCatching { Backend.fsQuery("notifications", mapOf("ownerId" to (uid ?: ""))) }
            .onSuccess { list -> items = notifItemsOf(list) }
            .onFailure { err = it.message }
    }
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).heightIn(min = 200.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(tr(R.string.s_27fa7a60), style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.weight(1f))
            if (items?.any { !it.read } == true) TextButton(onClick = {
                val unread = items?.filter { !it.read }.orEmpty()
                items = items?.let { markAllNotifRead(it) }
                // Explicit user action only: one patch per unread row, nothing auto-marked on open.
                unread.forEach { patchRead(it.id) }
            }) { Text(Loc.pick("تعليم الكل", "Mark all")) }
        }
        when { err != null -> Text(tr(R.string.s_7bd1de9d), color = Muted, modifier = Modifier.padding(top = 16.dp))
            items == null -> CircularProgressIndicator(Modifier.padding(top = 24.dp).size(24.dp), strokeWidth = 2.dp)
            items!!.isEmpty() -> Text(tr(R.string.s_a6b8e967), color = Muted, modifier = Modifier.padding(top = 16.dp))
            else -> LazyColumn(Modifier.fillMaxWidth()) { items(items!!.take(30), key = { it.id.ifBlank { it.time.toString() + it.title } }) { n ->
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).clickable { openNotif(n) }) {
                    Text(n.title, color = if (n.read) Muted else Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = if (n.read) null else FontWeight.SemiBold)
                    Text(n.message, color = Muted, fontSize = 13.sp) }
                NajeDivider() } } }
    }
}

val LocalOpenChat = staticCompositionLocalOf<(String, String) -> Unit> { { _, _ -> } }
/** Debug preview only: with no server the settings sections gated on
 *  server flags (metered usage, NAJE_BOT_* assistant surfaces) used to
 *  vanish, so the new settings looked old/incomplete. Preview turns them
 *  on with sample data; production behaviour is untouched. */
fun applyPreviewFlags() {
    UserFlags.admin = PreviewFlags.admin
    UserFlags.motion = PreviewFlags.admin
    UserFlags.metered = true
    BotFeatureFlags.enableAllForPreview()
    Caps.bots = true
    UsageStore.seedPreview()
}

object PreviewFlags {
    // DETAILS #285 — screen/sub only stick when BuildConfig.DEBUG; release always null/empty.
    private var _screen: String? = null
    private var _sub = ""
    var screen: String?
        get() = if (BuildConfig.DEBUG) _screen else null
        set(v) { _screen = if (BuildConfig.DEBUG) v else null }
    var sub: String
        get() = if (BuildConfig.DEBUG) _sub else ""
        set(v) { _sub = if (BuildConfig.DEBUG) v else "" }
    /** Debug screenshots: pin the greeting hour (-1 = real clock). */
    var hour = -1
    var preview = false
    /** Debug screenshots: render as an admin account (Motion visible). */
    var admin = false
    val cvTab get() = when (sub) { "coach" -> 1; "paper" -> 2; else -> 0 }
}

@Composable fun OnboardingGate(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val uid = Backend.auth?.currentUser?.uid
    // Per-account marker: a new account on this device must onboard itself, and a
    // returning account on a new device must not be asked again (the server doc is the truth).
    val namedKey = remember(uid) { "najeCall_" + (uid ?: "anon") }
    var named by remember(uid) { mutableStateOf(ctx.getSharedPreferences("naje", 0).getBoolean(namedKey, false)) }
    // Follow sign-in live: onboarding used to be skipped on the session that signed in (user was null at first composition) and re-shown on the next launch.
    var signedIn by remember { mutableStateOf(Backend.auth?.currentUser != null) }
    DisposableEffect(Unit) { val l = com.google.firebase.auth.FirebaseAuth.AuthStateListener { signedIn = it.currentUser != null }; Backend.auth?.addAuthStateListener(l); onDispose { Backend.auth?.removeAuthStateListener(l) } }
    LaunchedEffect(uid, signedIn) {
        if (!signedIn || named || uid == null) return@LaunchedEffect
        val done = runCatching { Backend.fsGet("users", uid).optBoolean("hasCompletedOnboarding") }.getOrNull()
        if (done == true) {
            ctx.getSharedPreferences("naje", 0).edit().putBoolean(namedKey, true).apply()
            named = true
        } else if (done == null) {
            // Offline and never onboarded here: honour the legacy device flag so an
            // upgrade does not force a re-onboarding with no network.
            if (ctx.getSharedPreferences("naje", 0).getBoolean("najeCall", false)) {
                ctx.getSharedPreferences("naje", 0).edit().putBoolean(namedKey, true).apply()
                named = true
            }
        }
    }
    if (signedIn && !named) Onboarding(false) {
        ctx.getSharedPreferences("naje", 0).edit().putBoolean(namedKey, true).putBoolean("onboarded", true).apply()
        Prefs.setFirstTrySeen(ctx); Prefs.setWelcomeGiftSeen(ctx)
        named = true
    } else content()
}

/** DETAILS #223 — three real one-tap tries, not a carousel. */
@Composable fun FirstTrySheet(done: () -> Unit) {
    val tries = listOf(
        Triple(Icons.Outlined.ChatBubbleOutline, Loc.pick("اسأل ناجي أي شي", "Ask Naje anything"), "chat"),
        Triple(Icons.Outlined.Image, Loc.pick("اعمل صورة", "Make an image"), "image"),
        Triple(LuHammer, Loc.pick("افتح ناجي بيلد", "Open Naje Build"), "build"),
    )
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp)) {
        Text(Loc.pick("جرّب واحد", "Try one"), style = MaterialTheme.typography.headlineSmall, color = Ink)
        Text(Loc.pick("ضغطة وحدة. بلا جولة.", "One tap. No tour."), color = Muted, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))
        tries.forEach { (ic, label, id) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).tile(16.dp).clickable {
                when (id) {
                    "build" -> OpenStudio.id = "build"
                    "image" -> OpenStudio.id = null // WebChat type via deep — use OpenStudio for imagine
                    else -> {}
                }
                if (id == "image") OpenStudio.id = "imagine"
                done()
            }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Field), contentAlignment = Alignment.Center) {
                    Icon(ic, null, tint = Ink) }
                Spacer(Modifier.width(14.dp)); Text(label, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            }
        }
        Spacer(Modifier.weight(1f))
        TextButton(done, Modifier.align(Alignment.CenterHorizontally)) { Text(Loc.pick("تخطّى الآن", "Skip for now"), color = Muted) }
    }
}

/** DETAILS #228 — welcome points gift once with drawn check. */
@Composable fun WelcomeGiftSheet(done: () -> Unit) {
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        DrawnCheck(true, Ink, 48.dp)
        Text(Loc.pick("نقاط الترحيب وصلت", "Welcome points are in"), color = Ink, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.padding(top = 20.dp))
        Text(Loc.pick("هدية صغيرة عشان تجرب ناجي فوراً.", "A small gift so you can try Naje right away."), color = Muted, modifier = Modifier.padding(top = 8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Button(done, Modifier.padding(top = 28.dp).fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(Ink, Paper)) {
            Text(Loc.pick("يلا", "Start")) }
    }
}

/** After login: the name Naje should use, and the age. Then straight into the chat. */
@Composable fun Onboarding(preview: Boolean, finish: () -> Unit) {
    val u = Backend.auth?.currentUser; val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(if (preview) "" else u?.displayName.orEmpty()) }
    var age by remember { mutableStateOf("") }
    val ageN = age.toIntOrNull()
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val ageOk = isOnboardingAgeValid(ageN)
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal = 28.dp), verticalArrangement = Arrangement.Center) {
        Text(Loc.pick("الاسم الذي تحب أن يناديك ناجي به", "What should Naje call you?"), color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp)
        Spacer(Modifier.height(18.dp))
        Field(name, { name = it.take(40) }, Loc.pick("الاسم", "Name"))
        Spacer(Modifier.height(14.dp))
        Text(Loc.pick("العمر", "Age"), color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Field(age, { age = it.filter { ch -> ch.isDigit() }.take(3) }, Loc.pick("العمر", "Age"), kb = KeyboardType.Number)
        if (age.isNotBlank() && !ageOk) Text(Loc.pick("لازم يكون عمرك 13 أو أكثر", "You must be 13 or older"),
            color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
        Spacer(Modifier.height(22.dp))
        Button({
            if (preview) { finish(); return@Button }
            if (busy) return@Button
            busy = true; err = null
            scope.launch {
                // A failed save must stay on this screen with an error, never mark onboarding done.
                runCatching {
                    u?.updateProfile(com.google.firebase.auth.UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build())?.await()
                    u?.uid?.let { Backend.fsPatch("users", it, org.json.JSONObject().put("displayName", name.trim()).put("age", ageN).put("hasCompletedOnboarding", true)) }
                }.onSuccess { finish() }
                    .onFailure { err = humanError(it, "ما انحفظت معلوماتك — تأكد من النت وجرّب مرة ثانية", "Couldn't save — check your connection and try again") }
                busy = false
            }
        }, Modifier.fillMaxWidth().height(52.dp), enabled = name.isNotBlank() && ageOk && !busy, shape = RoundedCornerShape(14.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            else Text(Loc.pick("ادخل الدردشة", "Enter the chat"))
        }
    }
}

/** web Profile.tsx: updateProfile(displayName) + users/{uid}.displayName */
@Composable fun ProfileEdit(preview: Boolean, onSaved: () -> Unit = {}) {
    val u = Backend.auth?.currentUser; val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    var name by remember { mutableStateOf(if (preview) tr(R.string.s_6ff29903) else u?.displayName.orEmpty()) }; var saving by remember { mutableStateOf(false) }
    Text(Loc.pick("الاسم اللي بيظهر", "Display name"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Field(name, { name = it }, tr(R.string.s_2e8b171b), modifier = Modifier.weight(1f)); Spacer(Modifier.width(8.dp))
        Button({ if (preview || u == null) return@Button; saving = true; scope.launch {
            runCatching { u.updateProfile(com.google.firebase.auth.UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()).await()
                Backend.fsPatch("users", u.uid, org.json.JSONObject().put("displayName", name.trim())) }
                .onSuccess { onSaved(); android.widget.Toast.makeText(ctx, tr(R.string.s_2a8a5b54), android.widget.Toast.LENGTH_SHORT).show() }
                .onFailure { android.widget.Toast.makeText(ctx, tr(R.string.s_2d3adfe6, it.message), android.widget.Toast.LENGTH_SHORT).show() }; saving = false } },
            Modifier.heightIn(min = 44.dp), enabled = name.isNotBlank() && !saving, shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = NajeAccent.color, contentColor = NajeAccent.onColor)) {
            if (saving) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = NajeAccent.onColor) else Text(tr(R.string.s_871a087a), fontWeight = FontWeight.SemiBold) } }
}

/** web email-verification banner: unverified users get a resend action (Firebase sendEmailVerification). */
@Composable fun VerifyBanner(force: Boolean) {
    val u = Backend.auth?.currentUser; val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    var hide by remember { mutableStateOf(false) }
    if (hide || !(force || (u != null && !u.isEmailVerified && u.providerData.any { it.providerId == "password" }))) return
    Row(Modifier.fillMaxWidth().background(Raised).padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.MarkEmailUnread, null, Modifier.size(18.dp), tint = Ink); Spacer(Modifier.width(10.dp))
        Text(tr(R.string.s_b5b32b1a), Modifier.weight(1f), color = Ink, fontSize = 13.sp)
        TextButton({ if (u == null) return@TextButton; scope.launch { runCatching { u.sendEmailVerification().await() }
            .onSuccess { android.widget.Toast.makeText(ctx, tr(R.string.s_5ad3331a), android.widget.Toast.LENGTH_SHORT).show() }
            .onFailure { android.widget.Toast.makeText(ctx, tr(R.string.s_7cff13fa, it.message), android.widget.Toast.LENGTH_SHORT).show() } } }) { Text(tr(R.string.s_7a94a7e2)) }
        IconButton({ hide = true }) { Icon(Icons.Outlined.Close, tr(R.string.s_cdd3df9b), Modifier.size(18.dp), tint = Muted) }
    }
}


/** §G3 report-a-problem sheet. Sends to the server like the message-menu reports do. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ReportProblemSheet(dismiss: () -> Unit) {
    var cat by remember { mutableStateOf(Loc.pick("ملاحظة عامة", "General feedback")) }
    var body by remember { mutableStateOf("") }; var contact by remember { mutableStateOf(true) }; var openCat by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var shotUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val cats = listOf(Loc.pick("ملاحظة عامة", "General feedback"), Loc.pick("خلل", "Bug"), Loc.pick("تقييم رد", "Rate a reply"), Loc.pick("محتوى مؤذي", "Harmful content"), Loc.pick("احتيال", "Scam"), Loc.pick("خصوصية", "Privacy"), Loc.pick("حقوق نشر", "Copyright"))
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickShot = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) shotUri = uri
    }
    fun submit() {
        if (busy || body.isBlank()) return
        busy = true
        val text = body.trim()
        val uri = shotUri
        scope.launch {
            // Optional screenshot: upload first, then reference its URL inside the note.
            // A failed upload never blocks the text report itself.
            val shotUrl = if (uri == null) null else runCatching {
                val cr = ctx.contentResolver
                val bytes = readCapped(cr, uri, 8 * 1024 * 1024)
                val mime = cr.getType(uri) ?: "image/jpeg"
                Backend.uploadFileWithProgress("report.jpg", mime, bytes, purpose = "chat", onProgress = { _, _ -> }).url.takeIf { it.isNotBlank() }
            }.getOrNull()
            val note = if (shotUrl != null) "$text\n$shotUrl" else text
            val payload = org.json.JSONObject().put("reason", cat).put("note", note).put("contactMe", contact)
            val sent = runCatching { Backend.call("/api/chat/report", payload).optBoolean("ok", true) }.getOrDefault(false)
            if (!sent) saveLocalReport(ctx, null, null, cat, text)
            android.widget.Toast.makeText(ctx,
                if (sent) tr(R.string.cp_report_sent) else tr(R.string.cp_report_saved),
                android.widget.Toast.LENGTH_SHORT).show()
            busy = false
            dismiss()
        }
    }
    ModalBottomSheet(dismiss, containerColor = Bar) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp).verticalScroll(rememberScrollState())) {
            Text(Loc.pick("بلّغ عن مشكلة", "Report a problem"), style = MaterialTheme.typography.titleMedium, color = Ink)
            Text(Loc.pick("التصنيف", "Category"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 16.dp))
            Box { Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Group).clickable { openCat = true }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(cat, Modifier.weight(1f), color = Ink); Icon(Icons.Outlined.ExpandMore, null, tint = Muted) }
                DropdownMenu(openCat, { openCat = false }) { cats.forEach { c -> DropdownMenuItem(text = { Text(c) }, onClick = { cat = c; openCat = false }) } } }
            OutlinedTextField(body, { body = it.take(2000) }, Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 120.dp),
                placeholder = { Text(Loc.pick("شو صار؟", "What happened?")) }, shape = RoundedCornerShape(14.dp))
            if (shotUri == null) {
                Row(Modifier.padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(Field).clickable {
                    pickShot.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Image, null, Modifier.size(18.dp), tint = Muted); Spacer(Modifier.width(8.dp))
                    Text(Loc.pick("أرفق لقطة شاشة", "Attach screenshot"), color = Ink, fontSize = 14.sp) }
            } else {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(Field).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Check, null, Modifier.size(18.dp), tint = Ink); Spacer(Modifier.width(8.dp))
                    Text(Loc.pick("مرفقة لقطة شاشة", "Screenshot attached"), Modifier.weight(1f), color = Ink, fontSize = 14.sp)
                    IconButton({ shotUri = null }) { Icon(Icons.Outlined.Close, Loc.pick("إزالة", "Remove"), Modifier.size(18.dp), tint = Muted) } }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(Loc.pick("تواصل معي", "Contact me back"), Modifier.weight(1f), color = Ink)
                Switch(contact, { contact = it }, colors = SwitchDefaults.colors(checkedTrackColor = NajeAccent.color, checkedThumbColor = NajeAccent.onColor, uncheckedTrackColor = W.zinc100, uncheckedBorderColor = W.line, uncheckedThumbColor = W.muted)) }
            Button({ submit() }, Modifier.fillMaxWidth().padding(top = 16.dp).height(48.dp),
                enabled = body.isNotBlank() && !busy, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper)) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Paper)
                else Text(Loc.pick("إرسال", "Send")) }
        }
    }
}
