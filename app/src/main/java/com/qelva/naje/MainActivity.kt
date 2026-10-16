package com.qelva.naje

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
                if (preview) App(preview, args, theme) { theme = it; Local.setTheme(ctx, it) } else TermsGate { App(preview, args, theme) { theme = it; Local.setTheme(ctx, it) } } }
        }
    }
}

@Composable
fun App(preview: Boolean, a: StartArgs, theme: String, setTheme: (String) -> Unit) {
    var signedIn by remember { mutableStateOf(preview || Backend.auth?.currentUser != null) }
    if (!signedIn || a.screen == "login") { LoginScreen { signedIn = true }; return }
    var tab by remember { mutableStateOf(when (a.screen) { "studios" -> Tab.Studios; "files" -> Tab.Files; "settings", "credits", "store" -> Tab.Account; else -> Tab.Chat }) }
    var studio by remember { mutableStateOf(STUDIOS.firstOrNull { it.id == a.studio }) }
    var openChat by remember { mutableStateOf<Pair<String, String>?>(null) }
    var chatType by remember { mutableStateOf(a.chatType ?: "text") }
    var chatKey by remember { mutableIntStateOf(0) }
    val drawer = rememberDrawerState(if (a.screen == "history") DrawerValue.Open else DrawerValue.Closed); val scope = rememberCoroutineScope()
    BackHandler(studio != null) { studio = null }
    ModalNavigationDrawer(drawerState = drawer, gesturesEnabled = studio == null, drawerContent = {
        ModalDrawerSheet(drawerContainerColor = Bar, modifier = Modifier.width(320.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("ناجي", style = MaterialTheme.typography.titleLarge, color = Ink); Spacer(Modifier.weight(1f))
                FilledTonalButton({ openChat = null; chatKey++; tab = Tab.Chat; studio = null; scope.launch { drawer.close() } }, Modifier.heightIn(min = 40.dp)) {
                    Icon(Icons.Outlined.EditNote, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("محادثة جديدة") } }
            Text("المحادثات", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 4.dp))
            Box(Modifier.weight(1f)) { HistoryScreen(preview) { id, t -> openChat = id to t; chatType = t; tab = Tab.Chat; studio = null; scope.launch { drawer.close() } } }
        } }) {
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        if (preview) Text("وضع المعاينة: بيانات تجريبية وليست من حسابك", Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 24.dp, vertical = 6.dp),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
        if (studio == null) TopBar(tab, preview, onMenu = { scope.launch { drawer.open() } }, onNew = { openChat = null; chatKey++; tab = Tab.Chat }, onCredits = { tab = Tab.Account })
        Box(Modifier.weight(1f)) {
            AnimatedContent(Triple(tab, studio, openChat), transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "nav") { (t, st, oc) ->
                when {
                    st != null -> StudioScreen(st, preview) { studio = null }
                    t == Tab.Chat -> key(chatKey, oc, if (oc == null) chatType else "") { val ty = oc?.second?.takeIf { x -> CHAT_TYPES.any { it.id == x } } ?: chatType
                        if (oc != null && CHAT_TYPES.none { it.id == oc.second }) ChatScreen(preview, chatIdIn = oc.first, studio = STUDIOS.firstOrNull { it.id == oc.second || (oc.second == "najeDeveloper" && it.id == "dev") || (oc.second == "najeSource" && it.id == "source") })
                        else WebChatScreen(preview, ty, a.draft, if (preview) webSample(a.screen, ty) else emptyList(), oc?.first, onType = { chatType = it }, openSettingsInitially = preview && a.screen == "chatsettings") }
                    t == Tab.Studios -> StudiosHub { studio = it }
                    t == Tab.Files -> FilesScreen(preview)
                    else -> AccountScreen(preview, a.screen == "credits", a.screen == "store", theme, setTheme) { Backend.auth?.signOut(); signedIn = false }
                }
            }
        }
        if (studio == null) NavigationBar(containerColor = Bar, tonalElevation = 0.dp) {
            val icons = mapOf(Tab.Chat to Icons.Outlined.ChatBubbleOutline, Tab.Studios to Icons.Outlined.GridView, Tab.Files to Icons.Outlined.Folder, Tab.Account to Icons.Outlined.PersonOutline)
            Tab.entries.forEach { t -> NavigationBarItem(t == tab, { tab = t }, { Icon(icons[t]!!, null) }, label = { Text(t.label, fontSize = 12.sp) },
                colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer)) }
        }
    } }
}

fun webSample(screen: String?, type: String): List<Msg> = when {
    screen == "quote" -> sampleChat()
    screen == "chatreply" && type == "text" -> listOf(Msg("user", "لخّصلي أهم 3 اتجاهات بالتجارة الإلكترونية هالسنة"),
        Msg("assistant", "عيّنة:\n\n## أهم الاتجاهات\n1. **الدفع المؤجل** صار متوقع بكل متجر.\n2. **البيع عبر السوشال** مباشرة من الفيديو.\n3. **التوصيل بنفس اليوم** بالمدن الكبيرة.\n\nبدك أفصّل أي واحد؟", steps = listOf(Step("بحث مباشر", emptyList(), "done"))))
    screen == "chatreply" -> listOf(Msg("user", TYPE_STARTERS[type]?.first()?.prompt ?: ""), Msg("assistant", "عيّنة: جاهز.", steps = listOf(Step("التوليد", emptyList(), "done"))))
    else -> emptyList()
}

@Composable
fun TopBar(tab: Tab, preview: Boolean, onMenu: () -> Unit, onNew: () -> Unit, onCredits: () -> Unit) {
    var bal by remember { mutableStateOf(if (preview) "240" else null) }
    LaunchedEffect(Unit) { if (!preview) bal = runCatching { Backend.balance().toInt().toString() }.getOrNull() }
    Row(Modifier.fillMaxWidth().height(56.dp).padding(start = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onMenu) { Icon(Icons.Outlined.Menu, "المحادثات", tint = Ink) }
        Text("ناجي", style = MaterialTheme.typography.titleMedium, color = Ink)
        if (tab != Tab.Chat) { Spacer(Modifier.width(10.dp)); Text(tab.label, color = Muted, style = MaterialTheme.typography.bodyMedium) }
        Spacer(Modifier.weight(1f))
        bal?.let { TextButton(onCredits, Modifier.heightIn(min = 48.dp)) { Text("$it نقطة", color = Muted, fontSize = 13.sp) } }
        var notif by remember { mutableStateOf(false) }
        IconButton({ notif = true }) { Icon(Icons.Outlined.NotificationsNone, "الإشعارات", tint = Ink) }
        if (tab == Tab.Chat) IconButton(onNew) { Icon(Icons.Outlined.EditNote, "محادثة جديدة", tint = Ink) }
        if (notif) NotificationsSheet(preview) { notif = false }
    }
    HorizontalDivider(color = Line)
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
fun LoginScreen(onDone: () -> Unit) {
    var email by remember { mutableStateOf("") }; var pass by remember { mutableStateOf("") }; var show by remember { mutableStateOf(false) }
    var signup by remember { mutableStateOf(false) }; var msg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var busy by remember { mutableStateOf(false) }; val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp), verticalArrangement = Arrangement.Center) {
        Spacer(Modifier.height(64.dp))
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

@Composable fun TermsGate(content: @Composable () -> Unit) {
    val ctx = LocalContext.current; val p = remember { ctx.getSharedPreferences("naje", 0) }
    var ok by remember { mutableStateOf(p.getBoolean("terms_ok", false)) }
    if (ok) { content(); return }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(32.dp), verticalArrangement = Arrangement.Center) {
        Text("قبل ما نبدأ", style = MaterialTheme.typography.headlineSmall, color = Ink)
        Text("باستخدامك لناجي بتوافق على شروط الاستخدام وسياسة الخصوصية. النقاط بتنخصم بس على الشغل اللي بتوافق عليه.", color = Muted, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
        Row(Modifier.padding(top = 16.dp)) { TextButton({ ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(BuildConfig.API_BASE + "/Terms-of-Service"))) }) { Text("الشروط") }
            TextButton({ ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(BuildConfig.API_BASE + "/Privacy-Policy"))) }) { Text("الخصوصية") } }
        Button({ p.edit().putBoolean("terms_ok", true).apply(); ok = true }, Modifier.fillMaxWidth().padding(top = 24.dp).height(52.dp), shape = RoundedCornerShape(12.dp)) { Text("موافق") }
    }
}
