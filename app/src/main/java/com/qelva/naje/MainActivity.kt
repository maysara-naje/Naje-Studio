package com.qelva.naje

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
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
val LightC = lightColorScheme(primary = Color(0xFF2F5D50), onPrimary = Color.White, primaryContainer = Color(0xFFDCE8E3), onPrimaryContainer = Color(0xFF12322A),
    background = Color(0xFFFAFAF8), surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1B1B1D), onSurfaceVariant = Color(0xFF66666B), outlineVariant = Color(0xFFE5E5E1),
    outline = Color(0xFFBDBDB8), surfaceContainerHigh = Color(0xFFF1F1EE), surfaceContainer = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFE3ECE8), onSecondaryContainer = Color(0xFF12322A), error = Color(0xFFB3261E))
val DarkC = darkColorScheme(primary = Color(0xFF8CC2AE), onPrimary = Color(0xFF0F2A21), primaryContainer = Color(0xFF24382F), onPrimaryContainer = Color(0xFFD5EBE2),
    background = Color(0xFF111111), surface = Color(0xFF171717), onSurface = Color(0xFFECECEA), onSurfaceVariant = Color(0xFFA2A29E), outlineVariant = Color(0xFF2B2B2B),
    outline = Color(0xFF4A4A48), surfaceContainerHigh = Color(0xFF242424), surfaceContainer = Color(0xFF171717), secondaryContainer = Color(0xFF24382F), onSecondaryContainer = Color(0xFFD5EBE2), error = Color(0xFFF2B8B5))
val NajeType = Typography().let { t -> t.copy(
    headlineSmall = t.headlineSmall.copy(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = t.titleMedium.copy(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = t.bodyLarge.copy(fontSize = 16.sp, lineHeight = 26.sp), bodyMedium = t.bodyMedium.copy(fontSize = 14.sp, lineHeight = 22.sp)) }

enum class Tab(val label: String) { Chat("الدردشة"), Studios("الاستوديوهات"), History("السجل"), Files("الملفات"), Account("حسابي") }

class MainActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        installSplashScreen(); super.onCreate(s); enableEdgeToEdge()
        Backend.init(this)
        // Debug-only preview mode: renders auth-gated screens with clearly-marked sample data (for screenshots).
        val preview = BuildConfig.DEBUG && intent.getBooleanExtra("preview", false)
        val args = StartArgs(intent.getStringExtra("screen"), intent.getStringExtra("studio"), intent.getStringExtra("draft").orEmpty(),
            if (intent.hasExtra("dark")) intent.getBooleanExtra("dark", false) else null)
        setContent { NajeRoot(preview, args) }
    }
}
data class StartArgs(val screen: String? = null, val studio: String? = null, val draft: String = "", val dark: Boolean? = null)

@Composable
fun NajeRoot(preview: Boolean, args: StartArgs) {
    val ctx = LocalContext.current
    var theme by remember { mutableStateOf(Local.theme(ctx)) }
    val dark = args.dark ?: when (theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = if (dark) DarkC else LightC, typography = NajeType) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                App(preview, args, theme) { theme = it; Local.setTheme(ctx, it) } }
        }
    }
}

@Composable
fun App(preview: Boolean, a: StartArgs, theme: String, setTheme: (String) -> Unit) {
    var signedIn by remember { mutableStateOf(preview || Backend.auth?.currentUser != null) }
    if (!signedIn || a.screen == "login") { LoginScreen { signedIn = true }; return }
    var tab by remember { mutableStateOf(when (a.screen) { "studios" -> Tab.Studios; "history" -> Tab.History; "files" -> Tab.Files; "settings", "credits" -> Tab.Account; else -> Tab.Chat }) }
    var studio by remember { mutableStateOf(STUDIOS.firstOrNull { it.id == a.studio }) }
    var openChat by remember { mutableStateOf<String?>(null) }
    var chatKey by remember { mutableIntStateOf(0) }
    BackHandler(studio != null || openChat != null) { studio = null; openChat = null }
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        if (preview) Text("وضع المعاينة: بيانات تجريبية وليست من حسابك", Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 20.dp, vertical = 6.dp),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
        if (studio == null) TopBar(tab, preview, onNew = { openChat = null; chatKey++; tab = Tab.Chat }, onCredits = { tab = Tab.Account })
        Box(Modifier.weight(1f)) {
            AnimatedContent(Triple(tab, studio, openChat), transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) }, label = "nav") { (t, st, oc) ->
                when {
                    st != null -> StudioScreen(st, preview) { studio = null }
                    t == Tab.Chat -> key(chatKey, oc) { ChatScreen(preview, a.draft, if (preview && a.screen == "quote") sampleChat() else emptyList(), chatIdIn = oc) }
                    t == Tab.Studios -> StudiosHub { studio = it }
                    t == Tab.History -> HistoryScreen(preview) { openChat = it; tab = Tab.Chat }
                    t == Tab.Files -> FilesScreen(preview)
                    else -> AccountScreen(preview, a.screen == "credits", theme, setTheme) { Backend.auth?.signOut(); signedIn = false }
                }
            }
        }
        if (studio == null) NavigationBar(containerColor = Bar, tonalElevation = 0.dp) {
            val icons = mapOf(Tab.Chat to Icons.Outlined.ChatBubbleOutline, Tab.Studios to Icons.Outlined.GridView, Tab.History to Icons.Outlined.History,
                Tab.Files to Icons.Outlined.Folder, Tab.Account to Icons.Outlined.PersonOutline)
            Tab.entries.forEach { t -> NavigationBarItem(t == tab, { tab = t; openChat = if (t == Tab.Chat) openChat else null }, { Icon(icons[t]!!, null) }, label = { Text(t.label, fontSize = 11.sp) },
                colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer)) }
        }
    }
}

@Composable
fun TopBar(tab: Tab, preview: Boolean, onNew: () -> Unit, onCredits: () -> Unit) {
    var bal by remember { mutableStateOf(if (preview) "240" else null) }
    LaunchedEffect(Unit) { if (!preview) bal = runCatching { Backend.balance().toInt().toString() }.getOrNull() }
    Row(Modifier.fillMaxWidth().height(56.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("ناجي", style = MaterialTheme.typography.titleMedium, color = Ink)
        if (tab != Tab.Chat) { Spacer(Modifier.width(10.dp)); Text(tab.label, color = Muted, style = MaterialTheme.typography.bodyMedium) }
        Spacer(Modifier.weight(1f))
        bal?.let { TextButton(onCredits, Modifier.heightIn(min = 48.dp)) { Text("$it نقطة", color = Muted, fontSize = 13.sp) } }
        if (tab == Tab.Chat) IconButton(onNew) { Icon(Icons.Outlined.EditNote, "محادثة جديدة", tint = Ink) }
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

@Composable fun HistoryScreen(preview: Boolean, open: (String) -> Unit) {
    val ctx = LocalContext.current
    var list by remember { mutableStateOf<List<Triple<String, String, Long>>?>(if (preview) listOf(Triple("s1", "تقرير مبيعات الربع الثالث (عيّنة)", System.currentTimeMillis() - 3_600_000),
        Triple("s2", "ناجي المطوّر: سكربت CSV (عيّنة)", System.currentTimeMillis() - 86_400_000), Triple("s3", "هوية مقهى (عيّنة) · من الموقع", System.currentTimeMillis() - 3 * 86_400_000)) else null) }
    var offline by remember { mutableStateOf(false) }; var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(refresh) { if (preview) return@LaunchedEffect
        val local = Local.chats(ctx).filter { it.first.startsWith("android-") }
        runCatching { Backend.remoteChats() }.onSuccess { r -> offline = false
            list = (r.map { Triple(it.getString("_id"), it.optString("title").ifBlank { "محادثة" } + (if (it.optString("platform") == "android") "" else " · من الموقع"), it.optLong("updatedAt", it.optLong("createdAt"))) } + local).sortedByDescending { it.third } }
            .onFailure { offline = true; list = Local.chats(ctx) } }
    when {
        list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp) }
        list!!.isEmpty() -> StateMsg(Icons.Outlined.History, "لسا ما في محادثات", "محادثاتك من الموقع والتطبيق بتظهر هون")
        else -> Column { if (offline) Text("بدون اتصال: عم نعرض النسخة المحفوظة على الجهاز", Modifier.fillMaxWidth().clickable { refresh++ }.padding(20.dp, 10.dp), color = Muted, fontSize = 12.sp)
            LazyColumn { items(list!!) { (id, t, at) -> ListRow(t, if (at > 0) fmtTime(at) else "", Icons.Outlined.ChatBubbleOutline, onClick = { if (!preview) open(id) }); HorizontalDivider(color = Line, modifier = Modifier.padding(start = 58.dp)) } } }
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

@Composable fun AccountScreen(preview: Boolean, focusCredits: Boolean, theme: String, setTheme: (String) -> Unit, onOut: () -> Unit) {
    val ctx = LocalContext.current
    var bal by remember { mutableStateOf<String?>(if (preview) "240" else null) }; var err by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!preview) runCatching { Backend.balance() }.onSuccess { bal = if (it % 1.0 == 0.0) it.toInt().toString() else "%.1f".format(it) }.onFailure { err = true } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(Modifier.padding(20.dp)) {
            Text("رصيدك", color = Muted, style = MaterialTheme.typography.bodyMedium)
            Text(when { bal != null -> "$bal نقطة"; err -> "تعذّر التحميل"; else -> "…" }, fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            Text("كل مهمة بتعرض سعرها قبل ما تبدأ.", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(20.dp)); RedeemBox(preview)
            Button({ ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(BuildConfig.API_BASE + "/store"))) }, Modifier.fillMaxWidth().padding(top = 16.dp).height(52.dp), shape = RoundedCornerShape(12.dp)) { Text("شراء نقاط") }
        }
        if (focusCredits) return@Column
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
