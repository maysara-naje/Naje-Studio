package com.qelva.naje

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.tasks.await
import androidx.compose.foundation.shape.CircleShape
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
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

val Ink @Composable get() = MaterialTheme.colorScheme.onSurface
val Muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val Line @Composable get() = MaterialTheme.colorScheme.outlineVariant
val Raised @Composable get() = MaterialTheme.colorScheme.surfaceContainerHigh
val Bar @Composable get() = MaterialTheme.colorScheme.surface
val Accent @Composable get() = MaterialTheme.colorScheme.primary
/* Tonal elevation (v1.3.7): calm steps instead of one flat white.
   Paper (screen) < Tile (cards, composer, sheets) ; Field = filled inputs / unselected options ; Raised = icon wells, hover/selected fills.
   Light keeps a near-white base; dark uses charcoal steps (never #000). */
val Paper @Composable get() = MaterialTheme.colorScheme.background
val Tile @Composable get() = MaterialTheme.colorScheme.surface
val Field @Composable get() = MaterialTheme.colorScheme.surfaceVariant
val Pop @Composable get() = MaterialTheme.colorScheme.surfaceContainer
/** §A group card tone (F0F0EE / 1F1F22): grouped rows sit on this, no dividers. */
val Group @Composable get() = MaterialTheme.colorScheme.surfaceContainerLow
// DESIGN_BRIEF §A: page / raised / group / field / hair, near-black ink, accents stay tiny.
val LightC = lightColorScheme(primary = Color(0xFF111111), onPrimary = Color.White, primaryContainer = Color(0xFFEAEAE8), onPrimaryContainer = Color(0xFF111111),
    background = Color(0xFFFFFFFF), onBackground = Color(0xFF111111), surface = Color(0xFFFFFFFF), onSurface = Color(0xFF111111), onSurfaceVariant = Color(0xFF6B6B6B), outlineVariant = Color(0xFFE3E3E0),
    outline = Color(0xFFA3A3A0), surfaceContainerHigh = Color(0xFFF6F6F5), surfaceContainer = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF0F0EE), surfaceContainerLowest = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFEAEAE8), surfaceDim = Color(0xFFF0F0EE), surfaceBright = Color(0xFFFFFFFF), surfaceContainerHighest = Color(0xFFE3E3E0), surfaceTint = Color.Transparent,
    secondaryContainer = Color(0xFFEAEAE8), onSecondaryContainer = Color(0xFF111111), error = Color(0xFFB3261E))
val DarkC = darkColorScheme(primary = Color(0xFFF3F3F1), onPrimary = Color(0xFF0F0F10), primaryContainer = Color(0xFF27272A), onPrimaryContainer = Color(0xFFF3F3F1),
    background = Color(0xFF0F0F10), onBackground = Color(0xFFF3F3F1), surface = Color(0xFF0F0F10), onSurface = Color(0xFFF3F3F1), onSurfaceVariant = Color(0xFFA1A1A6), outlineVariant = Color(0xFF2E2E32),
    outline = Color(0xFF5A5A60), surfaceContainerHigh = Color(0xFF18181A), surfaceContainer = Color(0xFF1F1F22), surfaceContainerLow = Color(0xFF1F1F22), surfaceContainerLowest = Color(0xFF0F0F10), surfaceVariant = Color(0xFF27272A), surfaceDim = Color(0xFF0F0F10), surfaceBright = Color(0xFF27272A), surfaceContainerHighest = Color(0xFF2E2E32), surfaceTint = Color.Transparent,
    secondaryContainer = Color(0xFF27272A), onSecondaryContainer = Color(0xFFE4E4E2), error = Color(0xFFF2B8B5))
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun cairo(w: Int) = androidx.compose.ui.text.font.Font(R.font.cairo, FontWeight(w), variationSettings = androidx.compose.ui.text.font.FontVariation.Settings(androidx.compose.ui.text.font.FontVariation.weight(w)))
val Cairo = androidx.compose.ui.text.font.FontFamily(cairo(400), cairo(500), cairo(600), cairo(700))
val NajeType = Typography().let { t -> fun androidx.compose.ui.text.TextStyle.c() = copy(fontFamily = Cairo)
    t.copy(displaySmall = t.displaySmall.c(), headlineLarge = t.headlineLarge.c(), headlineMedium = t.headlineMedium.c(),
    headlineSmall = t.headlineSmall.c().copy(fontSize = 28.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = t.titleLarge.c().copy(fontWeight = FontWeight.Bold), titleMedium = t.titleMedium.c().copy(fontSize = 17.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = t.titleSmall.c(), bodyLarge = t.bodyLarge.c().copy(fontSize = 16.sp, lineHeight = 28.sp), bodyMedium = t.bodyMedium.c().copy(fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = t.bodySmall.c(), labelLarge = t.labelLarge.c().copy(fontWeight = FontWeight.SemiBold), labelMedium = t.labelMedium.c(), labelSmall = t.labelSmall.c()) }

enum class Tab(private val k: Int) { Chat(R.string.s_4447dd0d), Studios(R.string.s_70f1b78c), Files(R.string.s_340ba91b), Account(R.string.s_c0f5269a); val label: String get() = tr(k) }

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(base: android.content.Context) { super.attachBaseContext(L10n.wrap(base)) }

    override fun onCreate(s: Bundle?) {
        installSplashScreen(); super.onCreate(s); enableEdgeToEdge(); Billing.init(this)
        Backend.init(this)
        // Debug-only preview mode: renders auth-gated screens with clearly-marked sample data (for screenshots).
        val preview = BuildConfig.DEBUG && intent.getBooleanExtra("preview", false)
        val args = StartArgs(intent.getStringExtra("screen"), intent.getStringExtra("studio"), intent.getStringExtra("draft").orEmpty(),
            if (intent.hasExtra("dark")) intent.getBooleanExtra("dark", false) else null, intent.getStringExtra("type"))
        takeLink(intent)
        setContent { NajeRoot(preview, args) }
    }
    override fun onNewIntent(i: android.content.Intent) { super.onNewIntent(i); takeLink(i) }
    private fun takeLink(i: android.content.Intent?) { (i?.getStringExtra("naje_link") ?: i?.getStringExtra("url"))?.let { DeepLink.pending.value = it } }
}

/** Push tap → chat. Links look like /naje-build?mission=ID (server; /naje-agent still accepted) or carry chat=ID. */
val DeepLinkTarget = mutableStateOf<Pair<String, String>?>(null)
object DeepLink {
    val pending = mutableStateOf<String?>(null)
    suspend fun resolveChat(link: String): Pair<String, String>? { val u = android.net.Uri.parse(if (link.startsWith("/")) "https://x$link" else link)
        u.getQueryParameter("chat")?.let { return it to "agent" }
        val mid = u.getQueryParameter("mission") ?: return null
        val chat = runCatching { Backend.fsGet("autonoma_missions", mid).optString("chatId") }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
        return chat to "agent" }
}
data class StartArgs(val screen: String? = null, val studio: String? = null, val draft: String = "", val dark: Boolean? = null, val chatType: String? = null)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun NajeRoot(preview: Boolean, args: StartArgs) {
    val ctx = LocalContext.current
    remember { Prefs.hydrate(ctx) }
    var theme by remember { mutableStateOf(Local.theme(ctx)) }
    val dark = args.dark ?: when (theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    // DETAILS #211 — pause ink motion when the activity leaves the foreground
    val life = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(life) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            when (e) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> MotionClock.foreground = true
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> MotionClock.foreground = false
                else -> {}
            }
        }
        life.addObserver(obs)
        onDispose { life.removeObserver(obs) }
    }
    CompositionLocalProvider(LocalLayoutDirection provides (if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl), LocalStill provides preview) {
        val scheme = if (dark) DarkC else LightC
        MaterialTheme(colorScheme = scheme, typography = NajeType) {
            CompositionLocalProvider(androidx.compose.material3.LocalRippleConfiguration provides androidx.compose.material3.RippleConfiguration(color = scheme.onSurface.copy(alpha = .08f))) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                if (PayGate.show) PaywallSheet { PayGate.show = false }
                when {
                    preview && args.screen == "terms" -> ConsentGate(true, force = true) {}
                    preview && args.screen == "onboarding" -> Onboarding(true) {}
                    preview && args.screen == "motion" -> MotionFrames()
                    preview && args.screen == "blocks" -> BlocksPreview()
                    preview -> App(preview, args, theme) { theme = it; Local.setTheme(ctx, it) }
                    else -> OnboardingGate { App(preview, args, theme) { theme = it; Local.setTheme(ctx, it) } } } }
            }
        }
    }
}

@Composable
fun App(preview: Boolean, a: StartArgs, theme: String, setTheme: (String) -> Unit) {
    PreviewFlags.screen = a.screen; PreviewFlags.sub = a.draft
    var signedIn by remember { mutableStateOf(preview || Backend.auth?.currentUser != null) }
    if (!signedIn || a.screen == "login" || a.screen == "login-email") { LoginScreen(still = preview, startEmail = a.screen == "login-email", stillT = a.draft.toFloatOrNull() ?: 3.4f) { signedIn = true }; return }
    val link by DeepLink.pending
    LaunchedEffect(link) { val l = link ?: return@LaunchedEffect; DeepLink.pending.value = null; DeepLink.resolveChat(l)?.let { DeepLinkTarget.value = it } }
    // DETAILS #224/#167 — ask notifications only when a long task starts (see NotifAsk), not on launch
    LaunchedEffect(Unit) { if (!preview) Push.register() }
    ConsentGate(preview) { AppMain(preview, a, theme, setTheme) { signedIn = false }; TempLeaveDialog() }
}

@Composable fun AppMain(preview: Boolean, a: StartArgs, theme: String, setTheme: (String) -> Unit, onSignedOut: () -> Unit) {
    var signedIn by remember { mutableStateOf(true) }; LaunchedEffect(signedIn) { if (!signedIn) onSignedOut() }
    remember { if (preview && a.screen == "temp") TempChat.on = true }
    var tab by remember { mutableStateOf(when (a.screen) { "studios" -> Tab.Studios; "files" -> Tab.Files; "settings", "credits", "store" -> Tab.Account; else -> Tab.Chat }) }
    val ctxApp = LocalContext.current
    fun resolveStudio(id: String?) = when (id) {
        null -> null
        "dev", "naje-developer", "najeDeveloper", "developer" -> STUDIOS.firstOrNull { it.id == "agent" }
        "naje-build", "naje-agent", "build" -> STUDIOS.firstOrNull { it.id == "agent" }
        "learn", "naje-learn", "najeLearn" -> STUDIOS.firstOrNull { it.id == "learn" }
        else -> STUDIOS.firstOrNull { it.id == id }
    }
    var studio by remember {
        val id = a.studio
        if (id in listOf("dev", "naje-developer", "najeDeveloper", "developer")) Prefs.setBuildMode(ctxApp, "dev")
        mutableStateOf(resolveStudio(id))
    }
    var openChat by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showTempCoach by remember { mutableStateOf(!preview && !Prefs.tempCoachSeen(ctxApp)) }
    var chatType by remember { mutableStateOf(a.chatType ?: Prefs.lastChatType(ctxApp)) }
    var chatKey by remember { mutableIntStateOf(0) }
    val drawer = rememberDrawerState(if (a.screen == "history" || a.screen == "chatactions") DrawerValue.Open else DrawerValue.Closed); val scope = rememberCoroutineScope()
    BackHandler(studio != null) { studio = null }
    LaunchedEffect(OpenStudio.id) { OpenStudio.id?.let { id ->
        if (id in listOf("dev", "naje-developer", "najeDeveloper", "developer")) Prefs.setBuildMode(ctxApp, "dev")
        resolveStudio(id)?.let { studio = it }; OpenStudio.id = null
    } }
    val st = remember(chatKey) { GenSettings() }; var showModels by remember { mutableStateOf(false) }
    fun go(t: Tab) { scope.launch { if (drawer.isOpen) drawer.close(); tab = t; studio = null } }
    var carry by remember { mutableStateOf(a.draft) }
    val dl by DeepLinkTarget; LaunchedEffect(dl) { dl?.let { openChat = it; chatType = it.second; DeepLinkTarget.value = null; go(Tab.Chat) } }
    var botOpen by remember { mutableStateOf<Pair<Bot?, String>?>(when (a.screen) { "bot" -> Bots.samples[0] to (a.draft.ifBlank { "chat" }); "bot-new" -> null to "new"; else -> null }) }
    var notif by remember { mutableStateOf(preview && a.screen == "notifications") }
    LaunchedEffect(tab, openChat, studio) {
        if (!TempChat.on) return@LaunchedEffect
        if (tab != Tab.Chat || openChat != null || studio != null) {
            TempLeave.ask(ChatBusy.msgCount) { TempChat.on = false }
        }
    }
    fun newChat(type: String = Prefs.lastChatType(ctxApp), draft: String = "", temp: Boolean = false) {
        TempLeave.ask(ChatBusy.msgCount) {
            TempChat.on = temp; openChat = null; chatType = type; Prefs.setLastChatType(ctxApp, type); carry = draft; chatKey++; ComposerFocus.request(); go(Tab.Chat)
        }
    }
    ModalNavigationDrawer(drawerState = drawer, gesturesEnabled = studio == null, drawerContent = {
        ModalDrawerSheet(drawerContainerColor = Bar, modifier = Modifier.width(304.dp)) {
            Column(Modifier.fillMaxHeight().padding(horizontal = 12.dp)) {
                Spacer(Modifier.height(16.dp))
                DrawerRow(Icons.Outlined.EditNote, tr(R.string.s_592932e2), strong = true) { newChat() }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 8.dp, top = 4.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CHAT_TYPES.drop(1).forEach { c -> Row(Modifier.tile(16.dp).clickable { newChat(c.id) }.heightIn(min = 36.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(typeIcon(c.id), null, Modifier.size(16.dp), tint = Muted); Spacer(Modifier.width(6.dp)); Text(c.label, color = Ink, fontSize = 13.sp) } } }
                DrawerRow(Icons.Outlined.GridView, tr(R.string.s_70f1b78c), tab == Tab.Studios && studio == null, filled = Filled.GridView) { go(Tab.Studios) }
                val pinnedStudios = remember { mutableStateOf(Prefs.drawerStudios(ctxApp)) }
                // Refresh when drawer opens
                LaunchedEffect(drawer.isOpen) { if (drawer.isOpen) pinnedStudios.value = Prefs.drawerStudios(ctxApp) }
                (listOf("agent", "imagine", "creative") + pinnedStudios.value).distinct().mapNotNull { id -> STUDIOS.firstOrNull { it.id == id } }.forEach { s0 ->
                    val accent = when (s0.id) { "creative" -> Vermilion; "imagine" -> Tungsten; "ad" -> Tungsten; else -> Ink }
                    DrawerRow(Icons.Outlined.ChevronLeft, s0.name, studio?.id == s0.id, indent = true, accent = accent) { studio = s0; Prefs.setRecentStudio(ctxApp, s0.id); scope.launch { drawer.close() } } }
                DrawerRow(Icons.Outlined.Folder, tr(R.string.s_340ba91b), tab == Tab.Files, filled = Filled.Folder) { go(Tab.Files) }
                DrawerRow(Icons.Outlined.Toll, tr(R.string.s_aa28150a), false, filled = Filled.Toll) { go(Tab.Account) }
                DrawerRow(Icons.Outlined.NotificationsNone, tr(R.string.s_27fa7a60), notif, filled = Filled.Notifications) { notif = true; scope.launch { drawer.close() } }
                NajeDivider(Modifier.padding(vertical = 8.dp))
                BotsSection(preview, onOpen = { botOpen = it to "chat"; scope.launch { drawer.close() } }, onNew = { botOpen = null to "new"; scope.launch { drawer.close() } })
                BackgroundRuns(preview) { id -> openChat = id to "agent"; go(Tab.Chat) }
                Text(tr(R.string.s_4875299b), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 12.dp, bottom = 4.dp))
                Box(Modifier.weight(1f)) { HistoryScreen(preview) { id, t -> openChat = id to t; chatType = t; go(Tab.Chat) } }
                NajeDivider()
                ProfileRow(preview, tab == Tab.Account) { go(Tab.Account) }
            }
        } }) {
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        if (preview) Text(tr(R.string.s_33e4b00f), Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 24.dp, vertical = 6.dp),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
        VerifyBanner(preview && a.screen == "verify")
        OfflineStrip(preview, forced = if (preview && a.screen == "offline") true else null)
        val chatMode = tab == Tab.Chat && (openChat == null || CHAT_TYPES.any { it.id == openChat!!.second })
        botOpen?.let { (bt, v) -> key(bt?.id, v) { BotScreen(preview, bt, if (v.startsWith("live")) "live" else if (v == "profile" || v == "computer") "profile" else "chat") { botOpen = null } }; return@Column }
        if (studio == null) TopBar(tab, if (chatMode) st.modelLabel(chatType) else null, onMenu = { scope.launch { drawer.open() } }, onModel = { showModels = true }, onNew = { newChat() }, temp = TempChat.on, onTemp = { newChat(chatType, temp = !TempChat.on) }, preview = preview, onOpenChat = { id, t -> openChat = id to t; chatType = t; go(Tab.Chat) }, currentType = chatType, onSettings = { go(Tab.Account) }, scrolled = ChatScroll.under)

        if (showTempCoach && chatMode && studio == null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(14.dp)).background(Ink).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (Lang.en) "Temporary chat: off the record. Tap the dashed clock to turn it on." else "محادثة مؤقتة: خارج السجل. اضغط ساعة الخطوط المتقطعة لتفعيلها.", Modifier.weight(1f), color = Paper, fontSize = 13.sp)
                TextButton({ showTempCoach = false; Prefs.setTempCoachSeen(ctxApp) }) { Text(if (Lang.en) "Got it" else "حسناً", color = Paper) }
            }
        }
        Box(Modifier.weight(1f)) {
            AnimatedContent(Triple(tab, studio, openChat), transitionSpec = {
                val intoStudio = targetState.second != null && initialState.second == null
                val outStudio = initialState.second != null && targetState.second == null
                when {
                    intoStudio -> (fadeIn(tween(240)) + slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 12 }) togetherWith (fadeOut(tween(160)) + slideOutHorizontally(tween(240)) { -it / 18 })
                    outStudio -> (fadeIn(tween(220)) + slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { -it / 18 }) togetherWith (fadeOut(tween(160)) + slideOutHorizontally(tween(240)) { it / 12 })
                    else -> (fadeIn(tween(240, 60)) + scaleIn(tween(320, easing = FastOutSlowInEasing), initialScale = .985f) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 40 }) togetherWith fadeOut(tween(140))
                }
            }, label = "nav") { (t, st0, oc) ->
                when {
                    st0 != null -> CompositionLocalProvider(LocalOpenChat provides { id, ty -> studio = null; openChat = id to ty; chatType = ty; go(Tab.Chat) }) { StudioScreen(st0, preview) { studio = null } }
                    t == Tab.Chat -> key(chatKey, oc, if (oc == null) chatType else "") { val ty = oc?.second?.takeIf { x -> CHAT_TYPES.any { it.id == x } } ?: chatType
                        if (oc != null && CHAT_TYPES.none { it.id == oc.second }) ChatScreen(preview, chatIdIn = oc.first, studio = run {
                            val sid = oc.second
                            if (sid == "najeDeveloper" || sid == "dev") Prefs.setBuildMode(ctxApp, "dev")
                            resolveStudio(when (sid) { "najeDeveloper", "dev" -> "agent"; "najeSource" -> "source"; else -> sid })
                        })
                        else WebChatScreen(preview, ty, carry, if (preview) webSample(a.screen, ty) else emptyList(), oc?.first, onType = { chatType = it }, onNewChat = { t2, d -> newChat(t2, d) }, openSettingsInitially = preview && a.screen == "chatsettings", st = st) }
                    t == Tab.Studios -> StudiosHub { studio = it }
                    t == Tab.Files -> GalleryScreen(preview)
                    else -> AccountScreen(preview, a.screen == "credits", a.screen == "store", theme, setTheme, focusSettings = a.screen == "settings") { Backend.auth?.signOut(); signedIn = false }
                }
            }
        }
    } }
    if (showModels) ModelSheet(chatType, st) { showModels = false }
    if (notif) NotificationsSheet(preview) { notif = false }
    LaunchedEffect(Unit) { if (preview) { Caps.live = a.screen == "live" || a.screen == "live-door"; LiveCall.open = a.screen == "live" } else Caps.load() }
    if (LiveCall.open) LiveCallScreen(preview) { LiveCall.open = false }
}

@Composable fun DrawerRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean = false, strong: Boolean = false, indent: Boolean = false, filled: androidx.compose.ui.graphics.vector.ImageVector? = null, accent: androidx.compose.ui.graphics.Color? = null, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (selected) Raised else androidx.compose.ui.graphics.Color.Transparent).clickable(onClick = onClick)
        .heightIn(min = if (indent) 40.dp else 48.dp).padding(start = if (indent) 40.dp else 12.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!indent) { Box(Modifier.selectPulse(selected, Accent)) { FillIcon(icon, filled, selected) }; Spacer(Modifier.width(12.dp)) }
        if (indent && accent != null) { Box(Modifier.padding(end = 10.dp).size(6.dp).clip(CircleShape).background(accent)); }
        Text(label, color = if (indent) Muted else Ink, style = if (strong) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyLarge, fontSize = if (indent) 14.sp else 15.sp) }

@Composable fun ProfileRow(preview: Boolean, selected: Boolean, onClick: () -> Unit) {
    val u = Backend.auth?.currentUser
    val name = if (preview) tr(R.string.s_6ff29903) else (u?.displayName?.takeIf { it.isNotBlank() } ?: u?.email?.substringBefore("@") ?: tr(R.string.s_c0f5269a))
    var bal by remember { mutableStateOf(if (preview) "240" else null) }
    LaunchedEffect(Unit) { if (!preview) bal = runCatching { Backend.balance().toInt().toString() }.getOrNull() }
    val planCap = 600f // top plan allowance for thin progress; not a hard gate
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(12.dp)).background(if (selected) Raised else androidx.compose.ui.graphics.Color.Transparent).clickable(onClick = onClick).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) { Text(name.take(1).uppercase(), color = Bar, style = MaterialTheme.typography.titleSmall) }
        Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(name, color = Ink, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            if (bal != null) {
                AnimatedPoints(bal!!.toDouble(), androidx.compose.ui.text.TextStyle(fontSize = 12.sp), Muted) { tr(R.string.s_b2b7a3a0, it) }
                val frac = ((bal!!.toFloatOrNull() ?: 0f) / planCap).coerceIn(0f, 1f)
                Box(Modifier.padding(top = 6.dp).fillMaxWidth(.72f).height(2.dp).clip(RoundedCornerShape(1.dp)).background(Line)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(Ink.copy(alpha = .55f)))
                }
            } else Text(tr(R.string.s_67046956), color = Muted, fontSize = 12.sp) }
        Icon(Icons.Outlined.Settings, tr(R.string.s_1f600209), tint = Muted, modifier = Modifier.size(20.dp)) }
}

fun webSample(screen: String?, type: String): List<Msg> = when {
    screen == "quote" || screen == "reply" || screen == "react" -> sampleChat()
    screen == "steer" -> sampleChat().let { it.mapIndexed { i, m -> if (i == 2 && m.role == "user") m.copy(quote = it[1].text.take(140), quoteId = it[1].id) else m } }
    screen == "deck" -> listOf(Msg("user", if (Lang.en) "Four product shots of the perfume bottle, different moods" else "أربع لقطات لزجاجة العطر بأجواء مختلفة"), Msg("assistant", if (Lang.en) "Here are four takes. Swipe the stack to flip through them." else "هاي أربع لقطات. اسحب الكومة لتقلّب بينهم.", media = listOf("file:///android_asset/templates/botanical_illustration.webp", "file:///android_asset/templates/cyberpunk_avatar.webp", "file:///android_asset/templates/monstera_l_2x.webp", "file:///android_asset/templates/desert_western.webp")))
    screen == "deck-user" -> listOf(Msg("user", if (Lang.en) "Merge these three into one cohesive campaign look" else "ادمج هالتلات صور بهوية حملة وحدة", media = listOf("file:///android_asset/templates/80s_music_video.webp", "file:///android_asset/templates/8bit_adventure_2.webp", "file:///android_asset/templates/360_photo_booth.webp")), Msg("assistant", if (Lang.en) "On it. I'll keep the lighting of the second shot." else "تمام، رح أعتمد إضاءة الصورة التانية."))
    screen == "inpaint" || screen == "imageedit" -> listOf(Msg("user", tr(R.string.s_7b958545)), Msg("assistant", tr(R.string.s_a45eaff2), media = listOf("https://example.com/sample.png")))
    screen == "uipreview" -> listOf(Msg("user", tr(R.string.s_c1b854af)), Msg("assistant", if (Lang.en) "Sample: here is the page.\n```html\n<html><body style=\"font-family:sans-serif;padding:24px;background:#fafafa\"><h1>Hara Coffee</h1><p>Specialty roastery in Nablus</p><button style=\"padding:12px 20px;border-radius:12px;background:#09090b;color:#fff;border:0\">Order now</button></body></html>\n```" else "عيّنة: هاي الواجهة.\n```html\n<html dir=rtl><body style=\"font-family:sans-serif;padding:24px;background:#fafafa\"><h1>قهوة الحارة</h1><p>محمصة مختصة بنابلس</p><button style=\"padding:12px 20px;border-radius:12px;background:#09090b;color:#fff;border:0\">اطلب الآن</button></body></html>\n```", thought = tr(R.string.s_6c828226)))
    // Real model output (captured from Vertex with the server's own system prompt; debug assets only) to judge reply rendering.
    screen == "rich" -> { val l = if (Lang.en) "en" else "ar"; val md = runCatching { L10n.res.assets.open("preview/rich_$l.md").bufferedReader().readText() }.getOrDefault("")
        listOf(Msg("user", if (Lang.en) "Briefly compare React Native and Flutter for a small shop app in a 4-row table, then give a short Kotlin snippet for an add-to-cart button" else "قارن باختصار بين React Native و Flutter لمتجر صغير في جدول من 4 صفوف، ثم أعطني مثال كود Kotlin قصير لزر إضافة للسلة"), Msg("assistant", md.lines().filterNot { it.startsWith("The user provided project") }.joinToString("\n").trim())) }
    screen == "trace" -> listOf(Msg("user", tr(R.string.tr_q)), Msg("assistant", "", steps = listOf(Step(tr(R.string.tr_s1), listOf("decide · text.max"), "done"),
        Step(tr(R.string.tr_s2), listOf("generate · stream"), "done", tr(R.string.tr_s2o)), Step(tr(R.string.ct_continue, 2), emptyList(), "done"), Step(tr(R.string.ct_sandbox), listOf("ui/sandbox-validate"), "running"), Step(tr(R.string.tr_s5), emptyList(), "pending"))))
    screen == "thinking" -> listOf(Msg("user", tr(R.string.s_6c849365)))
    screen == "routed" -> listOf(Msg("user", tr(R.string.s_1d3d4e69)), Msg("assistant", tr(R.string.s_81eea76a), steps = listOf(Step("ناجي اختار: صورة · ${IMAGE_MODELS.first { it.id == "spectra" }.label} · HD · 4:5", emptyList(), "done"))))
    screen == "videoredirect" -> listOf(Msg("user", tr(R.string.s_d5d38cce)), Msg("assistant", tr(R.string.s_5e5a6b25), videoPrompt = tr(R.string.s_d5d38cce)))
    screen == "chatreply" && type == "text" -> listOf(Msg("user", tr(R.string.s_6c849365)),
        Msg("assistant", tr(R.string.s_da73a703), steps = listOf(Step(tr(R.string.s_f56daecb), emptyList(), "done"))))
    screen == "chatreply" -> listOf(Msg("user", TYPE_STARTERS[type]?.first()?.prompt ?: ""), Msg("assistant", tr(R.string.s_a45eaff2), steps = listOf(Step(tr(R.string.s_e54198b0), emptyList(), "done"))))
    else -> emptyList()
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TopBar(tab: Tab, model: String?, onMenu: () -> Unit, onModel: () -> Unit, onNew: () -> Unit, temp: Boolean = false, onTemp: (() -> Unit)? = null, preview: Boolean, onOpenChat: (String, String) -> Unit = { _, _ -> }, currentType: String = "text", onSettings: () -> Unit = {}, scrolled: Boolean = false) = Box(Modifier.fillMaxWidth().height(60.dp).scrollEdgeHairline(scrolled)) {
    Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onMenu, Modifier.size(48.dp)) { Icon(Icons.Outlined.Menu, tr(R.string.s_426510a4), tint = Ink) }
        if (model == null) Text(tab.label, style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.padding(start = 8.dp))
        Spacer(Modifier.weight(1f))
        // Temporary chat toggle (chat only). Filled well when on so the state reads at a glance.
        if (model != null && onTemp != null) IconButton(onTemp, Modifier.pressScale(.9f).selectPulse(temp, Ink)) {
            Box(Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (temp) Ink else androidx.compose.ui.graphics.Color.Transparent), contentAlignment = Alignment.Center) {
                val rot = androidx.compose.animation.core.animateFloatAsState(if (temp) 30f else 0f, androidx.compose.animation.core.tween(280), label = "tempRot").value
                Icon(TempChat.icon, if (temp) (if (Lang.en) "Temporary chat on. Tap to end" else "المحادثة المؤقتة مفعّلة، اضغط لإنهائها") else (if (Lang.en) "Start a temporary chat" else "ابدأ محادثة مؤقتة"), Modifier.size(21.dp).graphicsLayer { rotationZ = rot }, tint = if (temp) Paper else Ink) } }
        var chats by remember { mutableStateOf(preview && PreviewFlags.screen == "chats") }
        IconButton({ chats = true; RunsDot.has = false }, Modifier.size(48.dp)) {
            Box { Icon(NajeChatsIcon, if (Lang.en) "Chats" else "المحادثات", Modifier.size(22.dp), tint = Ink)
                if (RunsDot.has) Box(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp).size(7.dp).clip(CircleShape).background(Ink)) } }
        if (chats) ChatsSheet(preview, currentType, onNew, { id, t -> onOpenChat(id, t) }, onSettings) { chats = false }
    }
    // Chat header: Naje's mark centred with a presence dot, and the model as a quiet pill under it (tap → model sheet).
    var about by remember { mutableStateOf(false) }
    if (about) AlertDialog(onDismissRequest = { about = false }, title = { Text("Naje Studio") }, text = { Text("Build " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")") }, confirmButton = { TextButton({ about = false }) { Text("OK") } })
    if (model != null) Column(Modifier.align(Alignment.Center).clip(RoundedCornerShape(14.dp)).combinedClickable(onClick = onModel, onLongClick = { about = true }).padding(horizontal = 10.dp, vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val blink = System.currentTimeMillis() < ReplyBlink.until
        // force recomposition while blink window is open
        if (blink) LaunchedEffect(ReplyBlink.until) { kotlinx.coroutines.delay(50); while (System.currentTimeMillis() < ReplyBlink.until) { kotlinx.coroutines.delay(50) } }
        val pulse = androidx.compose.animation.core.animateFloatAsState(if (blink) 1f else 0f, androidx.compose.animation.core.tween(180), label = "logoBlink").value
        Box { Box(Modifier.size(28.dp).clip(androidx.compose.foundation.shape.CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_logo), null, Modifier.size(17.dp).graphicsLayer { alpha = 1f - pulse * .35f; scaleX = 1f + pulse * .08f; scaleY = 1f + pulse * .08f }, tint = Ink) }
            Box(Modifier.align(Alignment.BottomEnd).size(9.dp).clip(androidx.compose.foundation.shape.CircleShape).background(MaterialTheme.colorScheme.background).padding(1.5.dp).clip(androidx.compose.foundation.shape.CircleShape).background(androidx.compose.ui.graphics.Color(0xFF2E9E6B))) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val paper = Paper
            Text(model.take(18), fontSize = 12.sp, color = Muted, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, maxLines = 1,
                modifier = if (model.length > 18) Modifier.widthIn(max = 108.dp).drawWithContent {
                    drawContent()
                    drawRect(brush = androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(paper.copy(alpha = 0f), paper), startX = size.width * .55f, endX = size.width), size = size)
                } else Modifier)
            Icon(Icons.Outlined.ExpandMore, tr(R.string.s_09ab4889), Modifier.size(14.dp), tint = Muted) }
    }
}

@Composable
fun Field(v: String, onV: (String) -> Unit, label: String, secret: Boolean = false, kb: KeyboardType = KeyboardType.Text, modifier: Modifier = Modifier.fillMaxWidth()) =
    OutlinedTextField(v, onV, modifier, label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = kb),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None)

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
        IconButton(onBack, Modifier.offset(x = (-12).dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, tr(R.string.s_11e83767)) }
        Spacer(Modifier.height(32.dp))
        Text(tr(R.string.s_d760b429), fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(if (signup) tr(R.string.s_c26b7ac2) else tr(R.string.s_43c054de), color = Muted, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp, bottom = 32.dp))
        Field(email, { email = it }, tr(R.string.s_2436aacc), kb = KeyboardType.Email); Spacer(Modifier.height(12.dp))
        OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth(), label = { Text(tr(R.string.s_bcb75ee3)) }, singleLine = true, shape = RoundedCornerShape(12.dp),
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = { IconButton({ show = !show }) { Icon(if (show) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (show) tr(R.string.s_cdd3df9b) else tr(R.string.s_fc2df498)) } },
            supportingText = { if (signup) Text(tr(R.string.s_5c83deec)) })
        msg?.let { (ok, t) -> Text(t, color = if (ok) Accent else MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
        Spacer(Modifier.height(20.dp))
        Button({ busy = true; msg = null; scope.launch {
            runCatching { if (signup) Backend.signUp(email.trim(), pass) else Backend.signIn(email.trim(), pass) }
                .onSuccess { onDone() }.onFailure { msg = false to authError(it) }; busy = false } },
            Modifier.fillMaxWidth().height(52.dp), enabled = !busy && email.contains('@') && pass.length >= 6, shape = RoundedCornerShape(12.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary) else Text(if (signup) tr(R.string.s_0bdf2a9d) else tr(R.string.s_269168cf)) }
        val gctx = LocalContext.current
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { HorizontalDivider(Modifier.weight(1f), color = Line.copy(alpha = .6f), thickness = 0.5.dp); Text(tr(R.string.s_bfcc44bb), color = Muted, fontSize = 12.sp); HorizontalDivider(Modifier.weight(1f), color = Line.copy(alpha = .6f), thickness = 0.5.dp) }
        OutlinedButton({ busy = true; msg = null; scope.launch { runCatching { Backend.googleSignIn(gctx) }.onSuccess { onDone() }
            .onFailure { msg = if (it is androidx.credentials.exceptions.GetCredentialCancellationException) null else false to (if (it is androidx.credentials.exceptions.NoCredentialException) tr(R.string.s_0f953e57) else authError(it)) }; busy = false } },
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
        proposal = org.json.JSONObject("""{"missionTitle":"تقرير مبيعات الربع الثالث","totalEstimatedPoints":12,"steps":[{"title":"تحليل البيانات","description":"تنظيف الأعمدة وحساب المجاميع الشهرية"},{"title":"الرسوم البيانية","description":"رسم أعمدة للمبيعات وخط للنمو"},{"title":"إخراج PDF","description":"صفحتين بخط عربي واضح"}]}""")))

fun fmtTime(ms: Long): String = keepLatn(SimpleDateFormat(tr(R.string.s_ac20e283), Locale.getDefault()).format(Date(ms)))

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun HistoryScreen(preview: Boolean, open: (String, String) -> Unit) {
    val ctx = LocalContext.current
    var types by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var list by remember { mutableStateOf<List<Triple<String, String, Long>>?>(if (preview) listOf(Triple("s1", tr(R.string.s_288b042f), System.currentTimeMillis() - 3_600_000),
        Triple("s2", tr(R.string.s_770f88f0), System.currentTimeMillis() - 86_400_000), Triple("s3", tr(R.string.s_9a311734), System.currentTimeMillis() - 3 * 86_400_000)) else null) }
    var offline by remember { mutableStateOf(false) }; var refresh by remember { mutableIntStateOf(0) }
    var pinned by remember { mutableStateOf(if (preview) setOf("s1") else emptySet<String>()) }; var menu by remember { mutableStateOf<Pair<String, String>?>(if (preview && PreviewFlags.screen == "chatactions") "s1" to tr(R.string.s_288b042f) else null) }
    menu?.let { (id, t) -> ChatActions(id, t, id in pinned, preview, { menu = null }) { refresh++ } }
    LaunchedEffect(refresh) { if (preview) return@LaunchedEffect
        val local = Local.chats(ctx).filter { it.first.startsWith("android-") }
        runCatching { Backend.remoteChats() }.onSuccess { r -> offline = false; types = r.associate { it.getString("_id") to it.optString("type", "text") }; pinned = r.filter { it.optBoolean("isPinned") }.map { it.getString("_id") }.toSet()
            list = (r.map { Triple(it.getString("_id"), it.optString("title").ifBlank { tr(R.string.s_b9dae952) } + (if (it.optString("platform") == "android") "" else tr(R.string.s_013bc80a)), it.optLong("updatedAt", it.optLong("createdAt"))) } + local).sortedByDescending { it.third } }
            .onFailure { offline = true; list = Local.chats(ctx) } }
    when {
        list == null -> Column(Modifier.fillMaxSize().padding(top = 8.dp)) { repeat(8) { SkeletonRow() } }
        list!!.isEmpty() -> StateMsg(Icons.Outlined.History, tr(R.string.s_71d8c626), tr(R.string.s_fb7229fa))
        else -> Column { if (offline) Text(tr(R.string.s_993f22e5), Modifier.fillMaxWidth().clickable { refresh++ }.padding(20.dp, 10.dp), color = Muted, fontSize = 12.sp)
            var pr by remember { mutableStateOf(false) }; LaunchedEffect(list) { pr = false }
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(pr, { pr = true; refresh++ }) {
            LazyColumn(Modifier.fillMaxSize()) { items(list!!.sortedByDescending { it.first in pinned }, key = { it.first }) { (id, t, at) -> ChatRow(t, if (at > 0) fmtTime(at) else "", typeIcon(types[id] ?: "text"), id in pinned, { if (!preview) open(id, types[id] ?: "text") }) { if (!id.startsWith("android-")) menu = id to t }; NajeDivider(Modifier.padding(start = 58.dp)) } } } }
    }
}

@Composable fun FilesScreen(preview: Boolean) {
    val ctx = LocalContext.current
    val list = remember { if (preview) listOf(Triple("https://example.com/sales-report.pdf", tr(R.string.s_c8566399), 0L), Triple("https://example.com/chart.png", tr(R.string.s_c8566399), 0L), Triple("https://example.com/logo-intro.mp4", tr(R.string.s_2d7eed4f), 0L)) else Local.files(ctx) }
    if (list.isEmpty()) { StateMsg(Icons.Outlined.Folder, tr(R.string.s_17c64383), tr(R.string.s_2992bcda)); return }
    LazyColumn { items(list) { (u, from, _) -> ListRow(u.substringAfterLast('/').substringBefore('?').take(40), from, fileIcon(u)) {
        IconButton({ if (!preview) download(ctx, u) }) { Icon(Icons.Outlined.Download, tr(R.string.s_99dae68e), tint = Accent) } }
        NajeDivider(Modifier.padding(start = 58.dp)) } }
}

@Composable fun RedeemBox(preview: Boolean) {
    var code by remember { mutableStateOf("") }; var msg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }; var busy by remember { mutableStateOf(false) }
    var gained by remember { mutableStateOf<Double?>(null) }
    val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    Text(tr(R.string.s_a7164d8e), color = Ink, style = MaterialTheme.typography.bodyLarge)
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Field(code, { raw ->
            val cleaned = raw.uppercase().filter { it.isLetterOrDigit() }.take(8)
            code = cleaned.chunked(4).joinToString("-")
            // DETAILS #279 sensitive clipboard for redeem codes when user pastes — we mark on copy elsewhere
        }, tr(R.string.s_1f41be38), modifier = Modifier.weight(1f)); Spacer(Modifier.width(10.dp))
        OutlinedButton({ busy = true; scope.launch {
            msg = if (preview) {
                gained = 50.0; true to (if (Lang.en) "Redeemed" else "تم الاستبدال")
            } else runCatching { Backend.redeem(code.trim()) }.fold({
                val pts = it.optDouble("points", it.optDouble("amount", it.optDouble("credited", 0.0)))
                gained = pts.takeIf { p -> p > 0 }
                ChargeFlash.pulse()
                true to (if (Lang.en) "Redeemed" else "تم الاستبدال")
            }, { false to humanError(it, tr(R.string.s_bdab407c), tr(R.string.s_bdab407c)) })
            busy = false
        } }, Modifier.height(56.dp), enabled = code.isNotBlank() && !busy, shape = RoundedCornerShape(12.dp)) { Text(tr(R.string.s_42df41a8)) }
    }
    // DETAILS #303 — drawn check + points rolling up
    msg?.let { (ok, t) ->
        if (ok) Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            DrawnCheck(true, Ink, 22.dp); Spacer(Modifier.width(10.dp))
            Column { Text(t, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                gained?.let { g -> AnimatedPoints(g, androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold), Ink) { n -> if (Lang.en) "+$n pts" else "+$n نقطة" } } }
        } else Text(t, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable fun AccountScreen(preview: Boolean, focusCredits: Boolean, focusStore: Boolean, theme: String, setTheme: (String) -> Unit, focusSettings: Boolean = false, onOut: () -> Unit) {
    val ctx = LocalContext.current
    var bal by remember { mutableStateOf<String?>(if (preview) "240" else null) }; var err by remember { mutableStateOf(false) }
    var lowBal by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!preview) runCatching { Backend.balance() }.onSuccess {
        bal = if (it % 1.0 == 0.0) it.toInt().toString() else "%.1f".format(it)
        if (it < 10.0) {
            val day = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
            if (Prefs.lowBalWarnedDay(ctx) != day) { Prefs.setLowBalWarnedDay(ctx, day); lowBal = true }
        }
    }.onFailure { err = true } }
    var legalDoc by remember { mutableStateOf<String?>(null) }; legalDoc?.let { LegalReader(it) { legalDoc = null } }
    val sc = rememberScrollState(); if (focusSettings) LaunchedEffect(sc.maxValue) { sc.scrollTo(if (PreviewFlags.sub == "pricing") (sc.maxValue - 1500).coerceAtLeast(0) else if (PreviewFlags.sub.startsWith("spend:")) (sc.maxValue - (PreviewFlags.sub.removePrefix("spend:").toIntOrNull() ?: 0)).coerceAtLeast(0) else sc.maxValue) }
    Column(Modifier.fillMaxSize().verticalScroll(sc)) {
        Column(Modifier.padding(20.dp)) {
            Text(tr(R.string.s_3a5dee6a), color = Muted, style = MaterialTheme.typography.bodyMedium)
            if (bal != null) AnimatedPoints(bal!!.toDouble(), androidx.compose.ui.text.TextStyle(fontFamily = Cairo, fontSize = 40.sp, fontWeight = FontWeight.Bold), Ink) { tr(R.string.s_b2b7a3a0, it) } else Text(if (err) tr(R.string.s_7a60c078) else "…", fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            if (lowBal) Text(if (Lang.en) "Under 10 points — top up when you're ready." else "نقاطك تحت ١٠ — اشحن متى ما بدك.",
                color = Vermilion, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(Vermilion.copy(alpha = .08f)).padding(12.dp).fillMaxWidth())
            Text(tr(R.string.s_fd82889c), color = Muted, fontSize = 13.sp)
            Prefs.lastPurchase(ctx)?.let { (prod, pts, at) ->
                val whenStr = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(at))
                Text(if (Lang.en) "Last purchase · $pts pts · $whenStr" else "آخر شراء · $pts نقطة · $whenStr",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(24.dp)); Text(tr(R.string.s_c8f02387), style = MaterialTheme.typography.titleMedium, color = Ink)
            PACKAGES.forEach { PackageCard(it) }
            Spacer(Modifier.height(20.dp)); Column(Modifier.fillMaxWidth().tile(18.dp).padding(16.dp)) { SpendSettings(preview) }
            Spacer(Modifier.height(12.dp)); Column(Modifier.fillMaxWidth().tile(18.dp).padding(16.dp)) { RedeemBox(preview) }
            ProfileEdit(preview)
        }
        if (focusCredits || focusStore) return@Column
        Spacer(Modifier.height(8.dp))
        Text(tr(R.string.s_1f600209), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 8.dp))
        Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().tile(18.dp)) {
        ListRow(tr(R.string.s_0869f7a3), if (preview) tr(R.string.s_34f85f68) else Backend.auth?.currentUser?.email ?: "—", Icons.Outlined.PersonOutline)
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.DarkMode, null, tint = Muted, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(16.dp)); Text(tr(R.string.s_98b5984f), color = Ink, style = MaterialTheme.typography.bodyLarge) }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 38.dp, top = 8.dp)) {
                listOf("system" to tr(R.string.s_f3d8cfb6), "light" to tr(R.string.s_f9d987e7), "dark" to tr(R.string.s_31546428)).forEachIndexed { i, (k, l) ->
                    SegmentedButton(theme == k, { setTheme(k) }, SegmentedButtonDefaults.itemShape(i, 3), colors = najeSegColors()) { Text(l) } } }
            Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.Language, null, tint = Muted, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(16.dp)); Text(tr(R.string.lang_title), color = Ink, style = MaterialTheme.typography.bodyLarge) }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 38.dp, top = 8.dp)) {
                listOf("ar" to tr(R.string.lang_ar), "en" to tr(R.string.lang_en)).forEachIndexed { i, (k, l) ->
                    SegmentedButton((if (Lang.en) "en" else "ar") == k, { if ((k == "en") != Lang.en) { L10n.set(ctx, k); /* DETAILS #310 live switch */ } }, SegmentedButtonDefaults.itemShape(i, 2), colors = najeSegColors()) { Text(l) } } }
        }
        Spacer(Modifier.height(8.dp)) }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth().tile(18.dp)) {
        ListRow(tr(R.string.s_c7a00bae), tr(R.string.s_e43dd217), Icons.Outlined.Policy, onClick = { legalDoc = "privacy" })
        NajeDivider(startInset = 58.dp)
        ListRow(tr(R.string.s_0abee586), "", Icons.Outlined.Description, onClick = { legalDoc = "terms" }) }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth().tile(18.dp)) { ProfileExtras(preview, onOut) }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth().tile(18.dp).pointerInput(Unit) { detectTapGestures(onLongPress = {
            // Long-press copies the exact build for support messages.
            (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("Naje", "Naje ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"))
            android.widget.Toast.makeText(ctx, if (Lang.en) "Version copied" else "انتسخ رقم الإصدار", android.widget.Toast.LENGTH_SHORT).show() }) }) { ListRow(tr(R.string.s_8c0c0631), "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · " + (if (Lang.en) "Up to date" else "محدَّث"), Icons.Outlined.Info) }
        // §G2 floating settings search + §G3 report-a-problem
        var settingsQ by remember { mutableStateOf("") }; var report by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp).clip(RoundedCornerShape(22.dp)).background(Group).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Search, null, Modifier.size(18.dp), tint = Muted); Spacer(Modifier.width(8.dp))
            androidx.compose.foundation.text.BasicTextField(settingsQ, { settingsQ = it }, Modifier.weight(1f), singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 14.sp),
                decorationBox = { inner -> Box { if (settingsQ.isEmpty()) Text(if (Lang.en) "Search settings" else "ابحث بالإعدادات", color = Muted, fontSize = 14.sp); inner() } }) }
        TextButton({ report = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { Text(if (Lang.en) "Report a problem" else "بلّغ عن مشكلة", color = Muted) }
        if (report) ReportProblemSheet { report = false }
        // §G1: red sign-out in its own card; delete account stays centred red text inside ProfileExtras.
        var confirmOut by remember { mutableStateOf(false) }
        // DETAILS §149–150: reduce motion + haptics toggles
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth().tile(18.dp)) {
            var rm by remember { mutableStateOf(Prefs.reduceMotion(ctx)) }
            var hap by remember { mutableStateOf(Prefs.haptics(ctx)) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (Lang.en) "Reduce motion" else "تقليل الحركة", Modifier.weight(1f), color = Ink)
                Switch(rm, { rm = it; Prefs.setReduceMotion(ctx, it); Prefs.reduceMotionOn = it }, colors = SwitchDefaults.colors(checkedTrackColor = Ink, checkedThumbColor = Paper)) }
            NajeDivider(startInset = 16.dp)
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (Lang.en) "Haptics" else "الاهتزاز", Modifier.weight(1f), color = Ink)
                Switch(hap, { hap = it; Prefs.setHaptics(ctx, it); Prefs.hapticsOn = it }, colors = SwitchDefaults.colors(checkedTrackColor = Ink, checkedThumbColor = Paper)) }
            Text(if (Lang.en) "This is how replies will look" else "هيك رح تبين الردود", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
        }
        Surface(onClick = { confirmOut = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.errorContainer.copy(alpha = .35f)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Icon(Icons.Outlined.Logout, null, tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(8.dp)); Text(tr(R.string.s_5c4e4796), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold) } }
        if (confirmOut) {
            val email = if (preview) "demo@example.com" else (Backend.auth?.currentUser?.email ?: "")
            AlertDialog({ confirmOut = false },
                title = { Text(if (Lang.en) "Sign out?" else "تسجيل الخروج؟") },
                text = { Text(if (Lang.en) "Sign out of $email" else "الخروج من $email") },
                confirmButton = { TextButton({ confirmOut = false; onOut() }) { Text(tr(R.string.s_5c4e4796), color = MaterialTheme.colorScheme.error) } },
                dismissButton = { TextButton({ confirmOut = false }) { Text(if (Lang.en) "Cancel" else "إلغاء") } })
        }
    }
}

@Composable fun PackageCard(p: Pkg) { val ctx = LocalContext.current; var open by remember { mutableStateOf(p.id == "pro") }
    Surface(shape = RoundedCornerShape(20.dp), color = Tile, shadowElevation = if (IsDark) 0.dp else 1.dp, border = BorderStroke(if (p.id == "pro") 1.5.dp else 0.75.dp, if (p.id == "pro") Ink else Line.copy(alpha = .7f)), modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Column(Modifier.clickable { open = !open }.padding(20.dp).animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(p.name, style = MaterialTheme.typography.titleMedium, color = Ink)
                    p.badge?.let { Spacer(Modifier.width(8.dp)); Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.background(Ink, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) } }
                Text(p.tagline, color = Muted, fontSize = 13.sp) }
                Column(horizontalAlignment = Alignment.End) {
                Text(Billing.prices[p.id]?.takeIf { it.isNotBlank() } ?: "$${p.usd}", style = MaterialTheme.typography.titleLarge, color = Ink)
                Text(tr(R.string.s_b2b7a3a0, p.points), color = Muted, fontSize = 12.sp)
                val imgs = (p.points * 0.8).toInt()
                Text(if (Lang.en) "≈ $imgs images" else "≈ $imgs صورة", color = Muted, fontSize = 11.sp)
            } }
            if (open) { Spacer(Modifier.height(12.dp)); p.features.forEach { f -> Row(Modifier.padding(vertical = 3.dp)) { Icon(Icons.Outlined.Check, null, Modifier.size(16.dp).padding(top = 2.dp), tint = Ink); Spacer(Modifier.width(8.dp)); Text(f, color = Ink, fontSize = 14.sp, lineHeight = 22.sp) } }
                Button({ (ctx as? android.app.Activity)?.let { Billing.buy(it, p.id) } }, Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp), shape = RoundedCornerShape(12.dp), enabled = Billing.busy.value == null) {
                    if (Billing.busy.value == p.id) Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(10.dp)); Text(if (Lang.en) "Waiting for Google Play" else "بانتظار Google Play", color = MaterialTheme.colorScheme.onPrimary, fontSize = 13.sp)
                    } else Text(tr(R.string.s_ac6714f6)) }
                Billing.status.value?.let { Text(it, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) } }
        } } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun NotificationsSheet(preview: Boolean, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<org.json.JSONObject>?>(if (preview) listOf(org.json.JSONObject().put("title", tr(R.string.s_356f55c0)).put("message", tr(R.string.s_e5c7c893)).put("read", false)) else null) }
    var err by remember { mutableStateOf<String?>(null) }
    fun markRead(n: org.json.JSONObject) {
        if (n.optBoolean("read")) return
        n.put("read", true)
        val id = n.optString("_id").ifBlank { n.optString("id") }
        if (!preview && id.isNotBlank()) scope.launch { runCatching { Backend.fsPatch("notifications", id, org.json.JSONObject().put("read", true)) } }
        items = items?.toList()
    }
    fun markAll() {
        items?.forEach { markRead(it) }
        items = items?.toList()
    }
    // DETAILS #168 — mark items read on open
    LaunchedEffect(Unit) { if (!preview) runCatching { Backend.fsQuery("notifications", mapOf("ownerId" to (Backend.uid ?: ""))) }
        .onSuccess { list -> items = list.sortedByDescending { n -> n.optLong("time", n.optLong("createdAt")) }; list.take(20).forEach { markRead(it) } }
        .onFailure { err = it.message } }
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).heightIn(min = 200.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(tr(R.string.s_27fa7a60), style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.weight(1f))
            if (items?.any { !it.optBoolean("read") } == true) TextButton(onClick = { markAll() }) { Text(if (Lang.en) "Mark all" else "تعليم الكل") }
        }
        when { err != null -> Text(tr(R.string.s_7bd1de9d), color = Muted, modifier = Modifier.padding(top = 16.dp))
            items == null -> CircularProgressIndicator(Modifier.padding(top = 24.dp).size(24.dp), strokeWidth = 2.dp)
            items!!.isEmpty() -> Text(tr(R.string.s_a6b8e967), color = Muted, modifier = Modifier.padding(top = 16.dp))
            else -> items!!.take(30).forEach { n -> Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).clickable { markRead(n) }) {
                Text(n.optString("title"), color = if (n.optBoolean("read")) Muted else Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = if (n.optBoolean("read")) null else FontWeight.SemiBold)
                Text(n.optString("message"), color = Muted, fontSize = 13.sp) }
                NajeDivider() } }
    }
}

val LocalOpenChat = staticCompositionLocalOf<(String, String) -> Unit> { { _, _ -> } }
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
    val cvTab get() = when (sub) { "coach" -> 1; "paper" -> 2; else -> 0 }
}

@Composable fun OnboardingGate(content: @Composable () -> Unit) {
    val ctx = LocalContext.current; val p = remember { ctx.getSharedPreferences("naje", 0) }
    var done by remember { mutableStateOf(p.getBoolean("onboarded", false) || Backend.auth?.currentUser == null) }
    var showTry by remember { mutableStateOf(false) }
    var showGift by remember { mutableStateOf(false) }
    when {
        !done -> Onboarding(false) {
            p.edit().putBoolean("onboarded", true).apply(); done = true
            if (!Prefs.firstTrySeen(ctx)) showTry = true
            else if (!Prefs.welcomeGiftSeen(ctx)) showGift = true
        }
        showTry -> FirstTrySheet {
            Prefs.setFirstTrySeen(ctx); showTry = false
            if (!Prefs.welcomeGiftSeen(ctx)) showGift = true
        }
        showGift -> WelcomeGiftSheet { Prefs.setWelcomeGiftSeen(ctx); showGift = false }
        else -> content()
    }
}

/** DETAILS #223 — three real one-tap tries, not a carousel. */
@Composable fun FirstTrySheet(done: () -> Unit) {
    val tries = listOf(
        Triple(Icons.Outlined.ChatBubbleOutline, if (Lang.en) "Ask Naje anything" else "اسأل ناجي أي شي", "chat"),
        Triple(Icons.Outlined.Image, if (Lang.en) "Make an image" else "اعمل صورة", "image"),
        Triple(Icons.Outlined.SmartToy, if (Lang.en) "Open Naje Build" else "افتح ناجي بيلد", "agent"),
    )
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp)) {
        Text(if (Lang.en) "Try one" else "جرّب واحد", style = MaterialTheme.typography.headlineSmall, color = Ink)
        Text(if (Lang.en) "One tap. No tour." else "ضغطة وحدة. بلا جولة.", color = Muted, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))
        tries.forEach { (ic, label, id) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).tile(16.dp).clickable {
                when (id) {
                    "agent" -> OpenStudio.id = "agent"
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
        TextButton(done, Modifier.align(Alignment.CenterHorizontally)) { Text(if (Lang.en) "Skip for now" else "تخطّى الآن", color = Muted) }
    }
}

/** DETAILS #228 — welcome points gift once with drawn check. */
@Composable fun WelcomeGiftSheet(done: () -> Unit) {
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        DrawnCheck(true, Ink, 48.dp)
        Text(if (Lang.en) "Welcome points are in" else "نقاط الترحيب وصلت", color = Ink, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.padding(top = 20.dp))
        Text(if (Lang.en) "A small gift so you can try Naje right away." else "هدية صغيرة عشان تجرب ناجي فوراً.", color = Muted, modifier = Modifier.padding(top = 8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Button(done, Modifier.padding(top = 28.dp).fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(Ink, Paper)) {
            Text(if (Lang.en) "Start" else "يلا") }
    }
}

/** web OnboardingWizard: 3 steps, then users/{uid}.hasCompletedOnboarding = true */
@Composable fun Onboarding(preview: Boolean, finish: () -> Unit) {
    val steps = listOf(
        Triple(Icons.Outlined.ChatBubbleOutline, tr(R.string.s_36b33f23), tr(R.string.s_2e428b62)),
        Triple(Icons.Outlined.GridView, tr(R.string.s_aa80d9c7), tr(R.string.s_2264c219)),
        Triple(Icons.Outlined.Toll, tr(R.string.s_00fdc3f0), tr(R.string.s_265b6958)))
    var i by remember { mutableIntStateOf(0) }; val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            steps.indices.forEach { k -> Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (k <= i) Ink else Line)) } }
        Spacer(Modifier.weight(1f))
        AnimatedContent(i, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "ob") { k -> Column {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Raised), contentAlignment = Alignment.Center) { Icon(steps[k].first, null, tint = Ink) }
            Text(steps[k].second, style = MaterialTheme.typography.headlineSmall, color = Ink, modifier = Modifier.padding(top = 24.dp))
            Text(steps[k].third, style = MaterialTheme.typography.bodyLarge, color = Muted, modifier = Modifier.padding(top = 12.dp)) } }
        Spacer(Modifier.weight(1.4f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (i > 0) TextButton({ i-- }, Modifier.heightIn(min = 48.dp)) { Text(tr(R.string.s_11e83767)) }
            Spacer(Modifier.weight(1f))
            Button({ if (i < steps.lastIndex) i++ else { if (!preview) scope.launch { Backend.uid?.let { u -> runCatching { Backend.fsPatch("users", u, org.json.JSONObject().put("hasCompletedOnboarding", true)) } } }; finish() } },
                Modifier.heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) { Text(if (i < steps.lastIndex) tr(R.string.s_8435afd9) else tr(R.string.s_aa924464)) }
        }
    }
}

/** web Profile.tsx: updateProfile(displayName) + users/{uid}.displayName */
@Composable fun ProfileEdit(preview: Boolean) {
    val u = Backend.auth?.currentUser; val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    var name by remember { mutableStateOf(if (preview) tr(R.string.s_6ff29903) else u?.displayName.orEmpty()) }; var saving by remember { mutableStateOf(false) }
    Text(tr(R.string.s_e9c893dd), style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.padding(top = 24.dp))
    Text(if (preview) "demo@example.com" else u?.email.orEmpty(), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Field(name, { name = it }, tr(R.string.s_2e8b171b), modifier = Modifier.weight(1f)); Spacer(Modifier.width(8.dp))
        Button({ if (preview || u == null) return@Button; saving = true; scope.launch {
            runCatching { u.updateProfile(com.google.firebase.auth.UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()).await()
                Backend.fsPatch("users", u.uid, org.json.JSONObject().put("displayName", name.trim())) }
                .onSuccess { android.widget.Toast.makeText(ctx, tr(R.string.s_2a8a5b54), android.widget.Toast.LENGTH_SHORT).show() }
                .onFailure { android.widget.Toast.makeText(ctx, tr(R.string.s_2d3adfe6, it.message), android.widget.Toast.LENGTH_SHORT).show() }; saving = false } },
            Modifier.heightIn(min = 56.dp), enabled = name.isNotBlank() && !saving, shape = RoundedCornerShape(12.dp)) { Text(tr(R.string.s_871a087a)) } }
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


/** §G3 report-a-problem sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ReportProblemSheet(dismiss: () -> Unit) {
    var cat by remember { mutableStateOf(if (Lang.en) "General feedback" else "ملاحظة عامة") }
    var body by remember { mutableStateOf("") }; var contact by remember { mutableStateOf(true) }; var openCat by remember { mutableStateOf(false) }
    val cats = if (Lang.en) listOf("General feedback", "Bug", "Rate a reply", "Harmful content", "Scam", "Privacy", "Copyright")
        else listOf("ملاحظة عامة", "خلل", "تقييم رد", "محتوى مؤذي", "احتيال", "خصوصية", "حقوق نشر")
    ModalBottomSheet(dismiss, containerColor = Bar) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp).verticalScroll(rememberScrollState())) {
            Text(if (Lang.en) "Report a problem" else "بلّغ عن مشكلة", style = MaterialTheme.typography.titleMedium, color = Ink)
            Text(if (Lang.en) "Category" else "التصنيف", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 16.dp))
            Box { Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Group).clickable { openCat = true }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(cat, Modifier.weight(1f), color = Ink); Icon(Icons.Outlined.ExpandMore, null, tint = Muted) }
                DropdownMenu(openCat, { openCat = false }) { cats.forEach { c -> DropdownMenuItem(text = { Text(c) }, onClick = { cat = c; openCat = false }) } } }
            OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 120.dp),
                placeholder = { Text(if (Lang.en) "What happened?" else "شو صار؟") }, shape = RoundedCornerShape(14.dp))
            Row(Modifier.padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(Field).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Image, null, Modifier.size(18.dp), tint = Muted); Spacer(Modifier.width(8.dp))
                Text(if (Lang.en) "Attach screenshot" else "أرفق لقطة شاشة", color = Ink, fontSize = 14.sp) }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (Lang.en) "Contact me back" else "تواصل معي", Modifier.weight(1f), color = Ink)
                Switch(contact, { contact = it }, colors = SwitchDefaults.colors(checkedTrackColor = Ink, checkedThumbColor = Paper)) }
            Button({ /* local only until a support endpoint exists */ dismiss() }, Modifier.fillMaxWidth().padding(top = 16.dp).height(48.dp),
                enabled = body.isNotBlank(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper)) {
                Text(if (Lang.en) "Send" else "إرسال") }
        }
    }
}
