package com.qelva.naje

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
val LightC = lightColorScheme(primary = Color(0xFF09090B), onPrimary = Color.White, primaryContainer = Color(0xFFE4E4E7), onPrimaryContainer = Color(0xFF09090B),
    background = Color(0xFFFAFAFA), surface = Color(0xFFFFFFFF), onSurface = Color(0xFF09090B), onSurfaceVariant = Color(0xFF52525B), outlineVariant = Color(0xFFE4E4E7),
    outline = Color(0xFFA1A1AA), surfaceContainerHigh = Color(0xFFF4F4F5), surfaceContainer = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFAFAFA),
    secondaryContainer = Color(0xFFF4F4F5), onSecondaryContainer = Color(0xFF27272A), error = Color(0xFFB3261E))
val DarkC = darkColorScheme(primary = Color(0xFFF4F4F5), onPrimary = Color(0xFF09090B), primaryContainer = Color(0xFF27272A), onPrimaryContainer = Color(0xFFF4F4F5),
    background = Color(0xFF09090B), surface = Color(0xFF121215), onSurface = Color(0xFFF4F4F5), onSurfaceVariant = Color(0xFFA1A1AA), outlineVariant = Color(0xFF27272A),
    outline = Color(0xFF52525B), surfaceContainerHigh = Color(0xFF1C1C20), surfaceContainer = Color(0xFF121215), surfaceContainerLow = Color(0xFF0E0E10),
    secondaryContainer = Color(0xFF1C1C20), onSecondaryContainer = Color(0xFFE4E4E7), error = Color(0xFFF2B8B5))
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun cairo(w: Int) = androidx.compose.ui.text.font.Font(R.font.cairo, FontWeight(w), variationSettings = androidx.compose.ui.text.font.FontVariation.Settings(androidx.compose.ui.text.font.FontVariation.weight(w)))
val Cairo = androidx.compose.ui.text.font.FontFamily(cairo(400), cairo(500), cairo(600), cairo(700))
val NajeType = Typography().let { t -> fun androidx.compose.ui.text.TextStyle.c() = copy(fontFamily = Cairo)
    t.copy(displaySmall = t.displaySmall.c(), headlineLarge = t.headlineLarge.c(), headlineMedium = t.headlineMedium.c(),
    headlineSmall = t.headlineSmall.c().copy(fontSize = 24.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
    titleLarge = t.titleLarge.c().copy(fontWeight = FontWeight.Bold), titleMedium = t.titleMedium.c().copy(fontSize = 17.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = t.titleSmall.c(), bodyLarge = t.bodyLarge.c().copy(fontSize = 16.sp, lineHeight = 28.sp), bodyMedium = t.bodyMedium.c().copy(fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = t.bodySmall.c(), labelLarge = t.labelLarge.c().copy(fontWeight = FontWeight.SemiBold), labelMedium = t.labelMedium.c(), labelSmall = t.labelSmall.c()) }

enum class Tab(val label: String) { Chat("الدردشة"), Studios("الاستوديوهات"), Files("الملفات"), Account("حسابي") }

class MainActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        installSplashScreen(); super.onCreate(s); enableEdgeToEdge()
        Backend.init(this)
        // Debug-only preview mode: renders auth-gated screens with clearly-marked sample data (for screenshots).
        val preview = BuildConfig.DEBUG && intent.getBooleanExtra("preview", false)
        val args = StartArgs(intent.getStringExtra("screen"), intent.getStringExtra("studio"), intent.getStringExtra("draft").orEmpty(),
            if (intent.hasExtra("dark")) intent.getBooleanExtra("dark", false) else null, intent.getStringExtra("type"))
        setContent { NajeRoot(preview, args) }
    }
}
data class StartArgs(val screen: String? = null, val studio: String? = null, val draft: String = "", val dark: Boolean? = null, val chatType: String? = null)

@Composable
fun NajeRoot(preview: Boolean, args: StartArgs) {
    val ctx = LocalContext.current
    var theme by remember { mutableStateOf(Local.theme(ctx)) }
    val dark = args.dark ?: when (theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = if (dark) DarkC else LightC, typography = NajeType) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                when {
                    preview && args.screen == "terms" -> TermsGate(force = true) {}
                    preview && args.screen == "onboarding" -> Onboarding(true) {}
                    preview -> App(preview, args, theme) { theme = it; Local.setTheme(ctx, it) }
                    else -> TermsGate { OnboardingGate { App(preview, args, theme) { theme = it; Local.setTheme(ctx, it) } } } } }
        }
    }
}

@Composable
fun App(preview: Boolean, a: StartArgs, theme: String, setTheme: (String) -> Unit) {
    PreviewFlags.screen = a.screen
    var signedIn by remember { mutableStateOf(preview || Backend.auth?.currentUser != null) }
    if (!signedIn || a.screen == "login" || a.screen == "login-email") { LoginScreen(still = preview, startEmail = a.screen == "login-email") { signedIn = true }; return }
    var tab by remember { mutableStateOf(when (a.screen) { "studios" -> Tab.Studios; "files" -> Tab.Files; "settings", "credits", "store" -> Tab.Account; else -> Tab.Chat }) }
    var studio by remember { mutableStateOf(STUDIOS.firstOrNull { it.id == a.studio }) }
    var openChat by remember { mutableStateOf<Pair<String, String>?>(null) }
    var chatType by remember { mutableStateOf(a.chatType ?: "text") }
    var chatKey by remember { mutableIntStateOf(0) }
    val drawer = rememberDrawerState(if (a.screen == "history") DrawerValue.Open else DrawerValue.Closed); val scope = rememberCoroutineScope()
    BackHandler(studio != null) { studio = null }
    val st = remember(chatKey) { GenSettings() }; var showModels by remember { mutableStateOf(false) }
    fun go(t: Tab) { tab = t; studio = null; scope.launch { drawer.close() } }
    var carry by remember { mutableStateOf(a.draft) }
    fun newChat(type: String = "text", draft: String = "") { openChat = null; chatType = type; carry = draft; chatKey++; go(Tab.Chat) }
    ModalNavigationDrawer(drawerState = drawer, gesturesEnabled = studio == null, drawerContent = {
        ModalDrawerSheet(drawerContainerColor = Bar, modifier = Modifier.width(304.dp)) {
            Column(Modifier.fillMaxHeight().padding(horizontal = 12.dp)) {
                Spacer(Modifier.height(16.dp))
                DrawerRow(Icons.Outlined.EditNote, "محادثة جديدة", strong = true) { newChat() }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 8.dp, top = 4.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CHAT_TYPES.drop(1).forEach { c -> Row(Modifier.clip(RoundedCornerShape(16.dp)).border(1.dp, Line, RoundedCornerShape(16.dp)).clickable { newChat(c.id) }.heightIn(min = 36.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(typeIcon(c.id), null, Modifier.size(16.dp), tint = Muted); Spacer(Modifier.width(6.dp)); Text(c.label, color = Ink, fontSize = 13.sp) } } }
                DrawerRow(Icons.Outlined.GridView, "الاستوديوهات", tab == Tab.Studios && studio == null) { go(Tab.Studios) }
                listOf("agent", "imagine", "dev").mapNotNull { id -> STUDIOS.firstOrNull { it.id == id } }.forEach { s0 ->
                    DrawerRow(Icons.Outlined.ChevronLeft, s0.name, studio?.id == s0.id, indent = true) { studio = s0; scope.launch { drawer.close() } } }
                DrawerRow(Icons.Outlined.Folder, "الملفات", tab == Tab.Files) { go(Tab.Files) }
                DrawerRow(Icons.Outlined.Toll, "الرصيد والباقات", false) { go(Tab.Account) }
                HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 8.dp))
                Text("المحادثات", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 12.dp, bottom = 4.dp))
                Box(Modifier.weight(1f)) { HistoryScreen(preview) { id, t -> openChat = id to t; chatType = t; go(Tab.Chat) } }
                HorizontalDivider(color = Line)
                ProfileRow(preview, tab == Tab.Account) { go(Tab.Account) }
            }
        } }) {
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        if (preview) Text("وضع المعاينة: بيانات تجريبية وليست من حسابك", Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 24.dp, vertical = 6.dp),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
        VerifyBanner(preview && a.screen == "verify")
        val chatMode = tab == Tab.Chat && (openChat == null || CHAT_TYPES.any { it.id == openChat!!.second })
        if (studio == null) TopBar(tab, if (chatMode) st.modelLabel(chatType) else null, onMenu = { scope.launch { drawer.open() } }, onModel = { showModels = true }, onNew = { newChat() }, preview = preview)
        Box(Modifier.weight(1f)) {
            AnimatedContent(Triple(tab, studio, openChat), transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "nav") { (t, st0, oc) ->
                when {
                    st0 != null -> StudioScreen(st0, preview) { studio = null }
                    t == Tab.Chat -> key(chatKey, oc, if (oc == null) chatType else "") { val ty = oc?.second?.takeIf { x -> CHAT_TYPES.any { it.id == x } } ?: chatType
                        if (oc != null && CHAT_TYPES.none { it.id == oc.second }) ChatScreen(preview, chatIdIn = oc.first, studio = STUDIOS.firstOrNull { it.id == oc.second || (oc.second == "najeDeveloper" && it.id == "dev") || (oc.second == "najeSource" && it.id == "source") })
                        else WebChatScreen(preview, ty, carry, if (preview) webSample(a.screen, ty) else emptyList(), oc?.first, onType = { chatType = it }, onNewChat = { t2, d -> newChat(t2, d) }, openSettingsInitially = preview && a.screen == "chatsettings", st = st) }
                    t == Tab.Studios -> StudiosHub { studio = it }
                    t == Tab.Files -> FilesScreen(preview)
                    else -> AccountScreen(preview, a.screen == "credits", a.screen == "store", theme, setTheme) { Backend.auth?.signOut(); signedIn = false }
                }
            }
        }
    } }
    if (showModels) ModelSheet(chatType, st) { showModels = false }
}

@Composable fun DrawerRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean = false, strong: Boolean = false, indent: Boolean = false, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (selected) Raised else androidx.compose.ui.graphics.Color.Transparent).clickable(onClick = onClick)
        .heightIn(min = if (indent) 40.dp else 48.dp).padding(start = if (indent) 40.dp else 12.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!indent) { Icon(icon, null, Modifier.size(20.dp), tint = Ink); Spacer(Modifier.width(12.dp)) }
        Text(label, color = if (indent) Muted else Ink, style = if (strong) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyLarge, fontSize = if (indent) 14.sp else 15.sp) }

@Composable fun ProfileRow(preview: Boolean, selected: Boolean, onClick: () -> Unit) {
    val u = Backend.auth?.currentUser
    val name = if (preview) "حساب تجريبي" else (u?.displayName?.takeIf { it.isNotBlank() } ?: u?.email?.substringBefore("@") ?: "حسابي")
    var bal by remember { mutableStateOf(if (preview) "240" else null) }
    LaunchedEffect(Unit) { if (!preview) bal = runCatching { Backend.balance().toInt().toString() }.getOrNull() }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(12.dp)).background(if (selected) Raised else androidx.compose.ui.graphics.Color.Transparent).clickable(onClick = onClick).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) { Text(name.take(1).uppercase(), color = Bar, style = MaterialTheme.typography.titleSmall) }
        Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(name, color = Ink, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(bal?.let { "$it نقطة" } ?: "الرصيد والإعدادات", color = Muted, fontSize = 12.sp) }
        Icon(Icons.Outlined.Settings, "الإعدادات", tint = Muted, modifier = Modifier.size(20.dp)) }
}

fun webSample(screen: String?, type: String): List<Msg> = when {
    screen == "quote" -> sampleChat()
    screen == "inpaint" || screen == "imageedit" -> listOf(Msg("user", "بوستر لمقهى"), Msg("assistant", "عيّنة: جاهز.", media = listOf("https://example.com/sample.png")))
    screen == "uipreview" -> listOf(Msg("user", "صفحة هبوط لمقهى"), Msg("assistant", "عيّنة: هاي الواجهة.\n```html\n<html dir=rtl><body style=\"font-family:sans-serif;padding:24px;background:#fafafa\"><h1>قهوة الحارة</h1><p>محمصة مختصة بنابلس</p><button style=\"padding:12px 20px;border-radius:12px;background:#09090b;color:#fff;border:0\">اطلب الآن</button></body></html>\n```", thought = "عيّنة: بدأت بالعنوان ثم زر واضح."))
    screen == "routed" -> listOf(Msg("user", "صمملي بوستر لافتتاح مقهى بنابلس"), Msg("assistant", "عيّنة: جاهز، هذا البوستر بمقاس 4:5 مناسب لإنستغرام.", steps = listOf(Step("ناجي اختار: صورة · ${IMAGE_MODELS.first { it.id == "spectra" }.label} · HD · 4:5", emptyList(), "done"))))
    screen == "videoredirect" -> listOf(Msg("user", "اعملي فيديو قصير لافتتاح مقهى"), Msg("assistant", "عيّنة: الفيديو بينعمل بمحادثة فيديو مخصّصة، فيها اختيار النموذج والدقة والمدة. افتحها وطلبك بيكون جاهز فيها.", videoPrompt = "اعملي فيديو قصير لافتتاح مقهى"))
    screen == "chatreply" && type == "text" -> listOf(Msg("user", "لخّصلي أهم 3 اتجاهات بالتجارة الإلكترونية هالسنة"),
        Msg("assistant", "عيّنة:\n\n## أهم الاتجاهات\n1. **الدفع المؤجل** صار متوقع بكل متجر.\n2. **البيع عبر السوشال** مباشرة من الفيديو.\n3. **التوصيل بنفس اليوم** بالمدن الكبيرة.\n\nبدك أفصّل أي واحد؟", steps = listOf(Step("بحث مباشر", emptyList(), "done"))))
    screen == "chatreply" -> listOf(Msg("user", TYPE_STARTERS[type]?.first()?.prompt ?: ""), Msg("assistant", "عيّنة: جاهز.", steps = listOf(Step("التوليد", emptyList(), "done"))))
    else -> emptyList()
}

@Composable
fun TopBar(tab: Tab, model: String?, onMenu: () -> Unit, onModel: () -> Unit, onNew: () -> Unit, preview: Boolean) {
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onMenu) { Icon(Icons.Outlined.Menu, "القائمة", tint = Ink) }
        if (model != null) Row(Modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onModel).heightIn(min = 40.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(model, style = MaterialTheme.typography.titleMedium, color = Ink); Icon(Icons.Outlined.ExpandMore, "اختيار النموذج", Modifier.size(20.dp), tint = Muted) }
        else Text(tab.label, style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.padding(start = 8.dp))
        Spacer(Modifier.weight(1f))
        var notif by remember { mutableStateOf(preview && PreviewFlags.screen == "notifications") }
        IconButton({ notif = true }) { Icon(Icons.Outlined.NotificationsNone, "الإشعارات", tint = Ink) }
        IconButton(onNew) { Icon(Icons.Outlined.EditNote, "محادثة جديدة", tint = Ink) }
        if (notif) NotificationsSheet(preview) { notif = false }
    }
}

@Composable
fun Field(v: String, onV: (String) -> Unit, label: String, secret: Boolean = false, kb: KeyboardType = KeyboardType.Text, modifier: Modifier = Modifier.fillMaxWidth()) =
    OutlinedTextField(v, onV, modifier, label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = kb),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None)

fun authError(e: Throwable): String { val m = e.message.orEmpty()
    return when { "password" in m.lowercase() || "credential" in m.lowercase() -> "البريد أو كلمة المرور غير صحيحة"
        "no user" in m.lowercase() -> "ما في حساب بهاد البريد"; "already in use" in m -> "البريد مستخدم، سجّل دخول بدل إنشاء حساب"
        "network" in m.lowercase() -> "ما في اتصال بالإنترنت"; "badly formatted" in m -> "صيغة البريد مش صحيحة"
        "blocked" in m.lowercase() || "unusual" in m.lowercase() -> "محاولات كثيرة، جرّب بعد شوي"; else -> "تعذّر الدخول، جرّب كمان مرة" } }

@Composable
fun EmailLogin(onBack: () -> Unit, onDone: () -> Unit) {
    var email by remember { mutableStateOf("") }; var pass by remember { mutableStateOf("") }; var show by remember { mutableStateOf(false) }
    var signup by remember { mutableStateOf(false) }; var msg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var busy by remember { mutableStateOf(false) }; val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp), verticalArrangement = Arrangement.Center) {
        Spacer(Modifier.height(16.dp))
        IconButton(onBack, Modifier.offset(x = (-12).dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "رجوع") }
        Spacer(Modifier.height(32.dp))
        Text("ناجي", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(if (signup) "أنشئ حسابك وابدأ" else "أهلًا فيك من جديد", color = Muted, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp, bottom = 32.dp))
        Field(email, { email = it }, "البريد الإلكتروني", kb = KeyboardType.Email); Spacer(Modifier.height(12.dp))
        OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth(), label = { Text("كلمة المرور") }, singleLine = true, shape = RoundedCornerShape(12.dp),
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = { IconButton({ show = !show }) { Icon(if (show) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (show) "إخفاء" else "إظهار") } },
            supportingText = { if (signup) Text("6 أحرف على الأقل") })
        msg?.let { (ok, t) -> Text(t, color = if (ok) Accent else MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
        Spacer(Modifier.height(20.dp))
        Button({ busy = true; msg = null; scope.launch {
            runCatching { if (signup) Backend.signUp(email.trim(), pass) else Backend.signIn(email.trim(), pass) }
                .onSuccess { onDone() }.onFailure { msg = false to authError(it) }; busy = false } },
            Modifier.fillMaxWidth().height(52.dp), enabled = !busy && email.contains('@') && pass.length >= 6, shape = RoundedCornerShape(12.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary) else Text(if (signup) "إنشاء حساب" else "دخول") }
        val gctx = LocalContext.current
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { HorizontalDivider(Modifier.weight(1f), color = Line); Text("  أو  ", color = Muted, fontSize = 12.sp); HorizontalDivider(Modifier.weight(1f), color = Line) }
        OutlinedButton({ busy = true; msg = null; scope.launch { runCatching { Backend.googleSignIn(gctx) }.onSuccess { onDone() }
            .onFailure { msg = if (it is androidx.credentials.exceptions.GetCredentialCancellationException) null else false to (if (it is androidx.credentials.exceptions.NoCredentialException) "ما في حساب Google على الجهاز" else authError(it)) }; busy = false } },
            Modifier.fillMaxWidth().height(52.dp), enabled = !busy, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, Line)) {
            Image(painterResource(R.drawable.ic_google), null, Modifier.size(18.dp)); Spacer(Modifier.width(10.dp)); Text("المتابعة مع Google", color = Ink) }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ signup = !signup; msg = null }, Modifier.heightIn(min = 48.dp)) { Text(if (signup) "عندي حساب" else "حساب جديد") }
            if (!signup) TextButton({ if (!email.contains('@')) { msg = false to "اكتب بريدك أول" } else scope.launch {
                msg = runCatching { Backend.reset(email.trim()) }.fold({ true to "بعتنالك رابط الاستعادة على بريدك" }, { false to authError(it) }) } }, Modifier.heightIn(min = 48.dp)) {
                Text("نسيت كلمة المرور", color = Muted) }
        }
        Spacer(Modifier.height(32.dp))
        Text("نفس حسابك على naje-ai.qelvaai.com", color = Muted, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

fun sampleChat() = listOf(
    Msg("user", "حللي ملف المبيعات وطلّعلي تقرير PDF فيه رسم بياني"),
    Msg("assistant", "عيّنة: قرأت الملف (412 صف). بقترح تقرير من صفحتين: ملخص، رسم المبيعات الشهرية، وأفضل 5 منتجات.", "proposal",
        proposal = org.json.JSONObject("""{"missionTitle":"تقرير مبيعات الربع الثالث","totalEstimatedPoints":12,"steps":[{"title":"تحليل البيانات","description":"تنظيف الأعمدة وحساب المجاميع الشهرية"},{"title":"الرسوم البيانية","description":"رسم أعمدة للمبيعات وخط للنمو"},{"title":"إخراج PDF","description":"صفحتين بخط عربي واضح"}]}""")))

fun fmtTime(ms: Long): String = SimpleDateFormat("d MMM، h:mm a", Locale("ar")).format(Date(ms))

@Composable fun HistoryScreen(preview: Boolean, open: (String, String) -> Unit) {
    val ctx = LocalContext.current
    var types by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var list by remember { mutableStateOf<List<Triple<String, String, Long>>?>(if (preview) listOf(Triple("s1", "تقرير مبيعات الربع الثالث (عيّنة)", System.currentTimeMillis() - 3_600_000),
        Triple("s2", "ناجي المطوّر: سكربت CSV (عيّنة)", System.currentTimeMillis() - 86_400_000), Triple("s3", "هوية مقهى (عيّنة) · من الموقع", System.currentTimeMillis() - 3 * 86_400_000)) else null) }
    var offline by remember { mutableStateOf(false) }; var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(refresh) { if (preview) return@LaunchedEffect
        val local = Local.chats(ctx).filter { it.first.startsWith("android-") }
        runCatching { Backend.remoteChats() }.onSuccess { r -> offline = false; types = r.associate { it.getString("_id") to it.optString("type", "text") }
            list = (r.map { Triple(it.getString("_id"), it.optString("title").ifBlank { "محادثة" } + (if (it.optString("platform") == "android") "" else " · من الموقع"), it.optLong("updatedAt", it.optLong("createdAt"))) } + local).sortedByDescending { it.third } }
            .onFailure { offline = true; list = Local.chats(ctx) } }
    when {
        list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp) }
        list!!.isEmpty() -> StateMsg(Icons.Outlined.History, "لسا ما في محادثات", "محادثاتك من الموقع والتطبيق بتظهر هون")
        else -> Column { if (offline) Text("بدون اتصال: عم نعرض النسخة المحفوظة على الجهاز", Modifier.fillMaxWidth().clickable { refresh++ }.padding(20.dp, 10.dp), color = Muted, fontSize = 12.sp)
            LazyColumn { items(list!!) { (id, t, at) -> ListRow(t, if (at > 0) fmtTime(at) else "", typeIcon(types[id] ?: "text"), onClick = { if (!preview) open(id, types[id] ?: "text") }); HorizontalDivider(color = Line, modifier = Modifier.padding(start = 58.dp)) } } }
    }
}

@Composable fun FilesScreen(preview: Boolean) {
    val ctx = LocalContext.current
    val list = remember { if (preview) listOf(Triple("https://example.com/sales-report.pdf", "تقرير مبيعات (عيّنة)", 0L), Triple("https://example.com/chart.png", "تقرير مبيعات (عيّنة)", 0L), Triple("https://example.com/logo-intro.mp4", "Naje Ad Video (عيّنة)", 0L)) else Local.files(ctx) }
    if (list.isEmpty()) { StateMsg(Icons.Outlined.Folder, "ما في ملفات بعد", "الصور والفيديوهات والتقارير اللي بيطلعها ناجي بتتجمع هون للتنزيل"); return }
    LazyColumn { items(list) { (u, from, _) -> ListRow(u.substringAfterLast('/').substringBefore('?').take(40), from, fileIcon(u)) {
        IconButton({ if (!preview) download(ctx, u) }) { Icon(Icons.Outlined.Download, "تنزيل", tint = Accent) } }
        HorizontalDivider(color = Line, modifier = Modifier.padding(start = 58.dp)) } }
}

@Composable fun RedeemBox(preview: Boolean) {
    var code by remember { mutableStateOf("") }; var msg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }; var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Text("عندك كود شحن؟", color = Ink, style = MaterialTheme.typography.bodyLarge)
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Field(code, { code = it }, "الكود", modifier = Modifier.weight(1f)); Spacer(Modifier.width(10.dp))
        OutlinedButton({ busy = true; scope.launch { msg = if (preview) true to "معاينة: ما في شحن حقيقي" else runCatching { Backend.redeem(code.trim()) }.fold({ true to "تم الشحن" }, { false to (it.message ?: "كود غير صالح") }); busy = false } },
            Modifier.height(56.dp), enabled = code.isNotBlank() && !busy, shape = RoundedCornerShape(12.dp)) { Text("شحن") }
    }
    msg?.let { (ok, t) -> Text(t, color = if (ok) Accent else MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)) }
}

@Composable fun AccountScreen(preview: Boolean, focusCredits: Boolean, focusStore: Boolean, theme: String, setTheme: (String) -> Unit, onOut: () -> Unit) {
    val ctx = LocalContext.current
    var bal by remember { mutableStateOf<String?>(if (preview) "240" else null) }; var err by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!preview) runCatching { Backend.balance() }.onSuccess { bal = if (it % 1.0 == 0.0) it.toInt().toString() else "%.1f".format(it) }.onFailure { err = true } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(Modifier.padding(20.dp)) {
            Text("رصيدك", color = Muted, style = MaterialTheme.typography.bodyMedium)
            Text(when { bal != null -> "$bal نقطة"; err -> "تعذّر التحميل"; else -> "…" }, fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            Text("كل مهمة بتعرض سعرها قبل ما تبدأ.", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(24.dp)); Text("الباقات", style = MaterialTheme.typography.titleMedium, color = Ink)
            PACKAGES.forEach { PackageCard(it) }
            Spacer(Modifier.height(24.dp)); RedeemBox(preview)
            ProfileEdit(preview)
        }
        if (focusCredits || focusStore) return@Column
        HorizontalDivider(color = Line, thickness = 8.dp)
        Text("الإعدادات", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp))
        ListRow("الحساب", if (preview) "sample@example.com (عيّنة)" else Backend.auth?.currentUser?.email ?: "—", Icons.Outlined.PersonOutline)
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.DarkMode, null, tint = Muted, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(16.dp)); Text("المظهر", color = Ink, style = MaterialTheme.typography.bodyLarge) }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 38.dp, top = 8.dp)) {
                listOf("system" to "تلقائي", "light" to "فاتح", "dark" to "داكن").forEachIndexed { i, (k, l) ->
                    SegmentedButton(theme == k, { setTheme(k) }, SegmentedButtonDefaults.itemShape(i, 3)) { Text(l) } } }
        }
        ListRow("الخصوصية", "سياسة الخصوصية", Icons.Outlined.Policy, onClick = { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(BuildConfig.API_BASE + "/Privacy-Policy"))) })
        ListRow("شروط الاستخدام", "", Icons.Outlined.Description, onClick = { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(BuildConfig.API_BASE + "/Terms-of-Service"))) })
        ListRow("طلب حذف الحساب", "بيفتح صفحة الطلب الرسمية", Icons.Outlined.DeleteOutline, onClick = { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(BuildConfig.API_BASE + "/delete-account-request"))) })
        ListRow("الإصدار", BuildConfig.VERSION_NAME, Icons.Outlined.Info)
        TextButton(onOut, Modifier.padding(12.dp).heightIn(min = 48.dp)) { Icon(Icons.Outlined.Logout, null, tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(8.dp)); Text("تسجيل الخروج", color = MaterialTheme.colorScheme.error) }
    }
}

@Composable fun PackageCard(p: Pkg) { val ctx = LocalContext.current; var open by remember { mutableStateOf(p.badge != null) }
    Surface(shape = RoundedCornerShape(20.dp), color = Bar, border = BorderStroke(1.dp, if (p.badge != null) Ink else Line), modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Column(Modifier.clickable { open = !open }.padding(20.dp).animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(p.name, style = MaterialTheme.typography.titleMedium, color = Ink)
                    p.badge?.let { Spacer(Modifier.width(8.dp)); Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.background(Ink, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) } }
                Text(p.tagline, color = Muted, fontSize = 13.sp) }
                Column(horizontalAlignment = Alignment.End) { Text("$${p.usd}", style = MaterialTheme.typography.titleLarge, color = Ink); Text("${p.points} نقطة", color = Muted, fontSize = 12.sp) } }
            if (open) { Spacer(Modifier.height(12.dp)); p.features.forEach { f -> Row(Modifier.padding(vertical = 3.dp)) { Icon(Icons.Outlined.Check, null, Modifier.size(16.dp).padding(top = 2.dp), tint = Ink); Spacer(Modifier.width(8.dp)); Text(f, color = Ink, fontSize = 14.sp, lineHeight = 22.sp) } }
                Button({ ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(BuildConfig.API_BASE + "/store?package=" + p.id))) }, Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp), shape = RoundedCornerShape(12.dp)) { Text("اشترِ عبر PayPal") } }
        } } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun NotificationsSheet(preview: Boolean, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar) {
    var items by remember { mutableStateOf<List<org.json.JSONObject>?>(if (preview) listOf(org.json.JSONObject().put("title", "تمت إضافة 50 نقطة (عيّنة)").put("message", "شكراً لشحن رصيدك")) else null) }
    var err by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { if (!preview) runCatching { Backend.fsQuery("notifications", mapOf("ownerId" to (Backend.uid ?: ""))) }
        .onSuccess { items = it.sortedByDescending { n -> n.optLong("time", n.optLong("createdAt")) } }.onFailure { err = it.message } }
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).heightIn(min = 200.dp)) {
        Text("الإشعارات", style = MaterialTheme.typography.titleMedium, color = Ink)
        when { err != null -> Text("ما قدرنا نجيب الإشعارات", color = Muted, modifier = Modifier.padding(top = 16.dp))
            items == null -> CircularProgressIndicator(Modifier.padding(top = 24.dp).size(24.dp), strokeWidth = 2.dp)
            items!!.isEmpty() -> Text("ما في إشعارات جديدة", color = Muted, modifier = Modifier.padding(top = 16.dp))
            else -> items!!.take(30).forEach { n -> Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text(n.optString("title"), color = Ink, style = MaterialTheme.typography.bodyLarge); Text(n.optString("message"), color = Muted, fontSize = 13.sp) }
                HorizontalDivider(color = Line) } }
    }
}

@Composable fun TermsGate(force: Boolean = false, content: @Composable () -> Unit) {
    val ctx = LocalContext.current; val p = remember { ctx.getSharedPreferences("naje", 0) }
    var ok by remember { mutableStateOf(!force && p.getBoolean("terms_ok", false)) }
    if (ok) { content(); return }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(32.dp), verticalArrangement = Arrangement.Center) {
        Text("قبل ما نبدأ", style = MaterialTheme.typography.headlineSmall, color = Ink)
        Text("باستخدامك لناجي بتوافق على شروط الاستخدام وسياسة الخصوصية. النقاط بتنخصم بس على الشغل اللي بتوافق عليه.", color = Muted, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
        Row(Modifier.padding(top = 16.dp)) { TextButton({ ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(BuildConfig.API_BASE + "/Terms-of-Service"))) }) { Text("الشروط") }
            TextButton({ ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(BuildConfig.API_BASE + "/Privacy-Policy"))) }) { Text("الخصوصية") } }
        Button({ p.edit().putBoolean("terms_ok", true).apply(); ok = true }, Modifier.fillMaxWidth().padding(top = 24.dp).height(52.dp), shape = RoundedCornerShape(12.dp)) { Text("موافق") }
    }
}

object PreviewFlags { var screen: String? = null }

@Composable fun OnboardingGate(content: @Composable () -> Unit) {
    val ctx = LocalContext.current; val p = remember { ctx.getSharedPreferences("naje", 0) }
    var done by remember { mutableStateOf(p.getBoolean("onboarded", false) || Backend.auth?.currentUser == null) }
    if (done) content() else Onboarding(false) { p.edit().putBoolean("onboarded", true).apply(); done = true }
}

/** web OnboardingWizard: 3 steps, then users/{uid}.hasCompletedOnboarding = true */
@Composable fun Onboarding(preview: Boolean, finish: () -> Unit) {
    val steps = listOf(
        Triple(Icons.Outlined.ChatBubbleOutline, "أهلاً فيك بناجي", "اسأل، اكتب، حلّل. ناجي بيفهم لهجتك وبيرد بالعربي الواضح."),
        Triple(Icons.Outlined.GridView, "استوديوهات لكل شغل", "صور، فيديو، صوت، هوية، سيرة ذاتية، وكيل بينفّذ مهام كاملة. كلها من القائمة الجانبية."),
        Triple(Icons.Outlined.Toll, "بتدفع على اللي بتستخدمه", "كل مهمة بتعرض سعرها بالنقاط قبل ما تبدأ، وما بينخصم شي بدون موافقتك."))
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
            if (i > 0) TextButton({ i-- }, Modifier.heightIn(min = 48.dp)) { Text("رجوع") }
            Spacer(Modifier.weight(1f))
            Button({ if (i < steps.lastIndex) i++ else { if (!preview) scope.launch { Backend.uid?.let { u -> runCatching { Backend.fsPatch("users", u, org.json.JSONObject().put("hasCompletedOnboarding", true)) } } }; finish() } },
                Modifier.heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) { Text(if (i < steps.lastIndex) "التالي" else "يلّا نبدأ") }
        }
    }
}

/** web Profile.tsx: updateProfile(displayName) + users/{uid}.displayName */
@Composable fun ProfileEdit(preview: Boolean) {
    val u = Backend.auth?.currentUser; val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    var name by remember { mutableStateOf(if (preview) "حساب تجريبي" else u?.displayName.orEmpty()) }; var saving by remember { mutableStateOf(false) }
    Text("الملف الشخصي", style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.padding(top = 24.dp))
    Text(if (preview) "demo@example.com" else u?.email.orEmpty(), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Field(name, { name = it }, "الاسم", modifier = Modifier.weight(1f)); Spacer(Modifier.width(8.dp))
        Button({ if (preview || u == null) return@Button; saving = true; scope.launch {
            runCatching { u.updateProfile(com.google.firebase.auth.UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()).await()
                Backend.fsPatch("users", u.uid, org.json.JSONObject().put("displayName", name.trim())) }
                .onSuccess { android.widget.Toast.makeText(ctx, "انحفظ الاسم", android.widget.Toast.LENGTH_SHORT).show() }
                .onFailure { android.widget.Toast.makeText(ctx, "ما انحفظ: ${it.message}", android.widget.Toast.LENGTH_SHORT).show() }; saving = false } },
            Modifier.heightIn(min = 56.dp), enabled = name.isNotBlank() && !saving, shape = RoundedCornerShape(12.dp)) { Text("حفظ") } }
}

/** web email-verification banner: unverified users get a resend action (Firebase sendEmailVerification). */
@Composable fun VerifyBanner(force: Boolean) {
    val u = Backend.auth?.currentUser; val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    var hide by remember { mutableStateOf(false) }
    if (hide || !(force || (u != null && !u.isEmailVerified && u.providerData.any { it.providerId == "password" }))) return
    Row(Modifier.fillMaxWidth().background(Raised).padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.MarkEmailUnread, null, Modifier.size(18.dp), tint = Ink); Spacer(Modifier.width(10.dp))
        Text("أكّد بريدك الإلكتروني عشان تفتح كل الميزات", Modifier.weight(1f), color = Ink, fontSize = 13.sp)
        TextButton({ if (u == null) return@TextButton; scope.launch { runCatching { u.sendEmailVerification().await() }
            .onSuccess { android.widget.Toast.makeText(ctx, "بعتنا رابط التأكيد لبريدك", android.widget.Toast.LENGTH_SHORT).show() }
            .onFailure { android.widget.Toast.makeText(ctx, "ما قدرنا نبعت: ${it.message}", android.widget.Toast.LENGTH_SHORT).show() } } }) { Text("أعد الإرسال") }
        IconButton({ hide = true }) { Icon(Icons.Outlined.Close, "إخفاء", Modifier.size(18.dp), tint = Muted) }
    }
}
