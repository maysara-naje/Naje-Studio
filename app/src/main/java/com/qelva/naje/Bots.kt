package com.qelva.naje

import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.drawscope.withTransform

import android.annotation.SuppressLint
import android.graphics.BitmapFactory
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/*
 * Naje Bots: a bot is a named helper with its own Linux computer (Chrome inside), driven by Gemini computer use
 * on the server (naje-qv branch naje-bots, the /api/bots routes). Normal Naje chats keep the sandbox and terminal.
 */
private fun b(ar: String, en: String) = if (Lang.en) en else ar

val BOT_COLORS get() = BOT_PALETTE.map { it.hex }
private fun col(h: String) = botColor(h)

/** Bot face: the owner's animated mascot (12 shapes) in the bot's colour. busy → thinking. */
@Composable fun BotMark(kind: Int, color: String, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, busy: Boolean = false, state: String = if (busy) "thinking" else "idle") =
    BotAvatar(kind, col(color), size, modifier, state = if (state == "speaking") "talking" else state)

data class Bot(val id: String, val name: String, val avatar: Int, val color: String, val role: String, val machine: String = "idle", val skills: List<String> = emptyList())
private fun JSONObject.toBot() = Bot(optString("id"), optString("name"), optString("avatar", "0").filter { it.isDigit() }.toIntOrNull()?.coerceIn(0, BotAvatars.SHAPES - 1) ?: 0, optString("color", "#777777"), optString("role"), optJSONObject("machine")?.optString("state") ?: "idle", optJSONArray("skills")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList())

object Bots {
    suspend fun list(): List<Bot> = try {
        JSONObject(Backend.get("/api/bots")).optJSONArray("bots").objs().map { it.toBot() }
    } catch (e: ApiError) {
        if (e.code == 503 || e.message.orEmpty().contains("bots_offline", ignoreCase = true)) Caps.markBotsOffline()
        throw e
    }
    suspend fun create(name: String, avatar: Int, color: String, role: String) = Backend.call("/api/bots", JSONObject().put("name", name).put("avatar", avatar).put("color", color).put("role", role)).optJSONObject("bot")?.toBot()
    suspend fun update(id: String, p: JSONObject) = Backend.send("/api/bots/$id", p, "PATCH")
    suspend fun delete(id: String) = Backend.send("/api/bots/$id", JSONObject(), "DELETE")
    suspend fun acquire(id: String) = Backend.call("/api/bots/$id/machine/acquire", JSONObject())
    suspend fun tasks(id: String) = JSONObject(Backend.get("/api/bots/$id/tasks")).optJSONArray("tasks").objs()
    suspend fun run(id: String, goal: String) = Backend.call("/api/bots/$id/tasks", JSONObject().put("goal", goal))
    suspend fun decide(id: String, tid: String, d: String) = Backend.call("/api/bots/$id/tasks/$tid/permission", JSONObject().put("decision", d))
    suspend fun cancel(id: String, tid: String) = Backend.call("/api/bots/$id/tasks/$tid/cancel", JSONObject())
    val samples get() = listOf(Bot("b1", b("ورد", "Ward"), 5, "#d96548", b("تتابع طلبات المقهى وترد على الرسائل.", "Follows café orders and answers messages."), "ready"),
        Bot("b2", b("رصد", "Scout"), 2, "#0ea5e9", b("يبحث عن الأسعار ويجمعها في جدول.", "Finds prices and puts them in a sheet.")),
        Bot("b3", b("سند", "Sanad"), 8, "#8b5cf6", b("يرتّب فواتير الشهر ويذكّرك بالمواعيد.", "Sorts monthly invoices and reminds you of due dates."), "ready"),
        Bot("b4", b("نسمة", "Nasma"), 10, "#10b981", b("تكتب منشورات إنستغرام للمتجر كل صباح.", "Writes the shop's Instagram posts every morning.")))
}
private fun JSONArray?.objs(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

/** Drawer section: header with a + button, then one row per bot. */
@Composable fun BotsSection(preview: Boolean, onOpen: (Bot) -> Unit, onNew: () -> Unit) {
    var bots by remember { mutableStateOf(if (preview) Bots.samples else emptyList()) }
    LaunchedEffect(Unit) { if (!preview) bots = runCatching { Bots.list() }.onFailure { e -> if ((e as? ApiError)?.code == 503 || e.message.orEmpty().contains("bots_offline", true)) Caps.markBotsOffline() }.getOrDefault(emptyList()) }
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(b("البوتات", "Bots"), color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
        IconButton(onNew, Modifier.size(36.dp)) { Icon(Icons.Outlined.Add, b("بوت جديد", "New bot"), tint = Ink, modifier = Modifier.size(20.dp)) } }
    bots.take(4).forEach { bt -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpen(bt) }.heightIn(min = 44.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box { BotMark(bt.avatar, bt.color, 26.dp); if (bt.machine == "ready") Box(Modifier.align(Alignment.BottomEnd).size(8.dp).clip(CircleShape).background(Color(0xFF2E9E5B)).border(1.5.dp, Bar, CircleShape)) }
        Text(bt.name, Modifier.weight(1f).padding(start = 12.dp), color = Ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
}

/** Full-screen bot surface: chat (default), profile, live computer. */
@Composable fun BotScreen(preview: Boolean, start: Bot?, startView: String = "chat", onClose: () -> Unit) {
    var bot by remember { mutableStateOf(start ?: Bot("", "", (0 until BotAvatars.SHAPES).random(), BOT_COLORS.drop(1).random(), "")) }
    var view by remember { mutableStateOf(if (start == null) "profile" else startView) }
    androidx.activity.compose.BackHandler { if (view != "chat" && bot.id.isNotEmpty()) view = "chat" else onClose() }
    when (view) {
        "profile" -> BotProfile(preview, bot, isNew = bot.id.isEmpty(), onBack = { if (bot.id.isEmpty()) onClose() else view = "chat" }, onSaved = { bot = it; view = "chat" }, onLive = { view = "live" }, onDeleted = onClose)
        "live" -> BotLive(preview, bot) { view = if (start == null && bot.id.isEmpty()) "profile" else "profile" }
        else -> BotChat(preview, bot, onBack = onClose, onProfile = { view = "profile" })
    }
}

@Composable private fun BotHeader(bot: Bot, onBack: () -> Unit, title: String = bot.name, live: Boolean = false, action: (@Composable () -> Unit)? = null) =
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = Ink) }
        BotMark(bot.avatar, bot.color, 28.dp); Spacer(Modifier.width(10.dp))
        Text(title.ifBlank { b("بوت جديد", "New bot") }, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (live) LiveBadge()
        action?.invoke() }

@Composable fun LiveBadge() = Row(Modifier.padding(end = 8.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x332E9E5B)).padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF2E9E5B))); Spacer(Modifier.width(5.dp)); Text(b("مباشر", "Live"), color = Color(0xFF2E9E5B), fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }

private val SUGGEST = listOf(
    "تابع إيميلاتي ورد على المهم منها" to "Watch my inbox and answer what matters",
    "ابحث عن أرخص سعر لمنتج وقارن بين ٣ مواقع" to "Find the best price for a product across 3 sites",
    "عبّي نموذج على موقع وخليني أراجعه قبل الإرسال" to "Fill a web form and let me review before sending",
    "راقب صفحة وخبرني إذا تغيّر السعر" to "Watch a page and tell me when the price changes",
    "جهّز ملخص أخبار مجالي كل صباح" to "Prepare a morning brief of news in my field")

@Composable private fun BotChat(preview: Boolean, bot: Bot, onBack: () -> Unit, onProfile: () -> Unit) {
    val scope = rememberCoroutineScope(); var input by remember { mutableStateOf("") }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        res.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { said ->
            input = if (input.isBlank()) said else input.trimEnd() + " " + said
        }
    }
    var tasks by remember { mutableStateOf<List<JSONObject>>(if (preview) previewTasks() else emptyList()) }
    var err by remember { mutableStateOf<String?>(null) }
    if (!preview && bot.id.isNotEmpty()) LaunchedEffect(bot.id) { while (true) { runCatching { tasks = Bots.tasks(bot.id) }; delay(3000) } }
    fun send(g: String) { if (g.isBlank()) return; if (studioLocked("bot")) { PayGate.show = true; return }; input = ""
        if (preview) { tasks = listOf(JSONObject().put("id", "n").put("goal", g).put("status", "running").put("steps", JSONArray())) + tasks; return }
        scope.launch { runCatching { Bots.run(bot.id, g) }.onFailure { e -> when { (e as? ApiError)?.code == 402 -> PayGate.show = true; e.message.orEmpty().contains("bots_offline", true) || (e as? ApiError)?.code == 503 -> { Caps.markBotsOffline(); err = b("الكمبيوتر غير متاح بعد.", "Computer isn’t available yet.") }; else -> err = e.message } } } }
    Column(Modifier.fillMaxSize()) {
        BotHeader(bot, onBack, action = { IconButton(onProfile) { Icon(Icons.Outlined.Tune, b("ملف البوت", "Bot profile"), tint = Ink) } })
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), reverseLayout = false) {
            item { Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                BotMark(bot.avatar, bot.color, 64.dp)
                Text(b("أنا ${bot.name}. عندي كمبيوتر خاص فيه كروم، بشتغل عليه بالخلفية وبستأذنك قبل أي خطوة باسمك.", "I'm ${bot.name}. I have my own computer with Chrome. I work in the background and ask you before any step taken in your name."),
                    color = Ink, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 12.dp)) } }
            if (tasks.isEmpty()) item {
                Text(b("اختر شيئاً أبدأ فيه", "Pick something to start with"), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                Column(Modifier.fillMaxWidth().tile(16.dp)) {
                    SUGGEST.forEachIndexed { i, (ar, en) -> Row(Modifier.fillMaxWidth().clickable { send(b(ar, en)) }.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", color = Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(22.dp)); Text(b(ar, en), color = Ink, fontSize = 14.sp) }
                        if (i < SUGGEST.lastIndex) NajeDivider() } } }
            items(tasks, key = { it.optString("id") }) { t -> TaskCard(t, onDecide = { d -> if (preview) tasks = tasks.map { x -> if (x === t) JSONObject(x.toString()).put("status", if (d == "deny") "cancelled" else "running").put("permission", JSONObject.NULL) else x } else scope.launch { runCatching { Bots.decide(bot.id, t.optString("id"), d) } } },
                onCancel = { if (!preview) scope.launch { runCatching { Bots.cancel(bot.id, t.optString("id")) } } }) }
            item { Spacer(Modifier.height(12.dp)) } }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp)) }
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
        Row(Modifier.fillMaxWidth().padding(12.dp).tile(24.dp).padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val ready = input.isNotBlank()
            val showTalk = !ready && Caps.live
            val view = androidx.compose.ui.platform.LocalView.current
            PopSwap(if (showTalk) "talk" else if (ready) "go" else "idle") {
            Box(Modifier.size(36.dp).pressScale(.92f).clip(CircleShape).background(if (showTalk || ready) Ink else W.zinc100).clickable(enabled = showTalk || ready) {
                if (showTalk) LiveCall.open = true else { Haptic.confirm(view); send(input) }
            }, contentAlignment = Alignment.Center) {
                if (showTalk) Icon(NajeCallWave, b("مكالمة", "Call"), tint = W.inverse, modifier = Modifier.size(18.dp))
                else Icon(LuArrowUp, b("إرسال", "Send"), tint = if (ready) W.inverse else Muted, modifier = Modifier.size(18.dp))
            }
            }
            Box(Modifier.size(36.dp).clip(CircleShape).clickable {
                val i = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, if (Lang.en) "en" else "ar")
                runCatching { speech.launch(i) }
            }, contentAlignment = Alignment.Center) { Icon(LuMic, b("صوت", "Voice"), tint = W.icon, modifier = Modifier.size(18.dp)) }
            Box(Modifier.weight(1f)) {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides if (Lang.en) androidx.compose.ui.unit.LayoutDirection.Ltr else androidx.compose.ui.unit.LayoutDirection.Rtl) {
            TextField(input, { input = it }, Modifier.fillMaxWidth(), placeholder = { Text(b("اكتب عشان اشتغل عنك", "Write so I can work for you"), color = Muted) }, colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = Ink, focusedTextColor = Ink, unfocusedTextColor = Ink))
            }
            }
        }
        }
    }
}

private fun previewTasks(): List<JSONObject> { val now = System.currentTimeMillis()
    fun st(a: String, i: String) = JSONObject().put("action", a).put("intent", i).put("ok", true)
    return listOf(
        JSONObject().put("id", "t2").put("goal", b("عبّي طلب بيتزا وسط باسم أسد", "Fill a medium pizza order for Asad")).put("status", "needs_permission").put("createdAt", now - 60_000)
            .put("steps", JSONArray().put(st("navigate", b("افتح نموذج الطلب", "Open the order form"))).put(st("type", b("اكتب أسد في خانة الاسم", "Type Asad into the customer name field"))).put(st("click", b("اختر الحجم الوسط", "Select the Medium size"))))
            .put("permission", JSONObject().put("action", "click").put("intent", b("الضغط على زر إرسال الطلب", "Click the Submit order button")).put("site", "httpbin.org")),
        JSONObject().put("id", "t1").put("goal", b("كم عدد سكان نابلس حسب ويكيبيديا؟", "What population does Wikipedia give for Nablus?")).put("status", "completed").put("createdAt", now - 600_000)
            .put("steps", JSONArray().put(st("navigate", b("افتح مقالة نابلس", "Open the Nablus article"))).put(st("scroll", b("انزل لصندوق المعلومات", "Scroll to the infobox"))))
            .put("summary", b("حسب صندوق المعلومات (2023): المدينة 174,387، والمنطقة الحضرية 431,584.", "From the infobox (2023): city 174,387, metro 431,584.")))
}

@Composable private fun TaskCard(t: JSONObject, onDecide: (String) -> Unit, onCancel: () -> Unit) {
    val status = t.optString("status"); var open by remember { mutableStateOf(status != "completed") }; val steps = t.optJSONArray("steps").objs()
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(Raised).animateContentSize().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { open = !open }) {
            val (label, c) = when (status) { "completed" -> b("تمّت", "Done") to Color(0xFF2E9E5B); "needs_permission" -> b("بانتظار إذنك", "Needs your OK") to Color(0xFFC98A1B)
                "failed" -> b("تعثّرت", "Failed") to MaterialTheme.colorScheme.error; "cancelled" -> b("أُوقفت", "Stopped") to Muted; else -> b("تعمل بالخلفية", "Working in the background") to Accent }
            Box(Modifier.size(8.dp).clip(CircleShape).background(c)); Text(label, color = c, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp).weight(1f))
            Text(b("${steps.size} خطوات", "${steps.size} steps"), color = Muted, fontSize = 12.sp) }
        Text(t.optString("goal"), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
        if (open) steps.takeLast(6).forEach { s -> Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(s.optString("action"), color = Muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(70.dp)); Text(s.optString("intent"), color = Ink, fontSize = 13.sp) } }
        t.optString("summary").takeIf { it.isNotBlank() && it != "null" }?.let { Text(it, color = Ink, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 10.dp)) }
        Insufficient.parse(t.optJSONObject("insufficient"))?.let { InsufficientCard(it, Modifier.padding(top = 10.dp)) }
        t.optJSONObject("permission")?.let { p -> Column(Modifier.fillMaxWidth().padding(top = 12.dp).tile(12.dp).background(Bar).padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.Shield, null, tint = Ink, modifier = Modifier.size(18.dp)); Text(b("أكمل هذه الخطوة؟", "May I take this step?"), color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp)) }
            Text(p.optString("intent"), color = Ink, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            p.optString("site").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace) }
            Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ onDecide("once") }, shape = RoundedCornerShape(12.dp)) { Text(b("اسمح مرة", "Allow once")) }
                OutlinedButton({ onDecide("always") }, shape = RoundedCornerShape(12.dp)) { Text(b("دائماً لهذا الموقع", "Always for this site")) }
                TextButton({ onDecide("deny") }) { Text(b("لا", "Deny")) } } } }
        if (status == "running" || status == "queued") TextButton(onCancel, Modifier.align(Alignment.End)) { Text(b("أوقف", "Stop")) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun BotProfile(preview: Boolean, start: Bot, isNew: Boolean, onBack: () -> Unit, onSaved: (Bot) -> Unit, onLive: () -> Unit, onDeleted: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(start.name) }; var role by remember { mutableStateOf(start.role) }
    var av by remember { mutableIntStateOf(start.avatar) }; var color by remember { mutableStateOf(start.color) }
    var tab by remember { mutableIntStateOf(if (preview && PreviewFlags.sub == "computer") 1 else 0) }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }; var ask by remember { mutableStateOf(false) }
    val cur = Bot(start.id, name, av, color, role, start.machine)
    Column(Modifier.fillMaxSize()) {
        BotHeader(cur, onBack, title = if (isNew) b("بوت جديد", "New bot") else name, action = {
            TextButton({ if (name.isBlank()) { err = b("سمِّ البوت أولاً", "Name the bot first"); return@TextButton }; busy = true
                if (preview) { onSaved(cur.copy(id = cur.id.ifEmpty { "p" })); return@TextButton }
                scope.launch { runCatching { if (isNew) Bots.create(name.trim(), av, color, role.trim())!! else { Bots.update(start.id, JSONObject().put("name", name.trim()).put("avatar", av).put("color", color).put("role", role.trim())); cur } }
                    .onSuccess(onSaved).onFailure { if ((it as? ApiError)?.code == 402) PayGate.show = true else err = it.message }; busy = false } }, enabled = !busy) { Text(if (isNew) b("إنشاء", "Create") else b("حفظ", "Save")) } })
        Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BotMark(av, color, 84.dp)
            OutlinedTextField(name, { name = it.take(40) }, Modifier.padding(top = 12.dp, start = 24.dp, end = 24.dp).fillMaxWidth(), placeholder = { Text(b("اسم البوت", "Bot name")) }, singleLine = true, shape = RoundedCornerShape(14.dp)) }
        val tabs = listOf(b("معلومات", "Info"), b("الكمبيوتر", "Computer"), b("روابط", "Links"), b("وسائط", "Media"), b("ملفات", "Files"))
        ScrollableTabRow(tab, edgePadding = 16.dp, containerColor = Color.Transparent, modifier = Modifier.padding(top = 10.dp)) { tabs.forEachIndexed { i, l -> Tab(tab == i, { tab = i }, text = { Text(l) }) } }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            when (tab) {
                0 -> {
                    Text(b("دوره (اختياري)", "Role (optional)"), color = Muted, fontSize = 12.sp)
                    OutlinedTextField(role, { role = it.take(280) }, Modifier.fillMaxWidth().padding(top = 4.dp), placeholder = { Text(b("مثلاً: يتابع طلبات المقهى ويرد على الزبائن", "e.g. follows café orders and replies to customers")) }, minLines = 2, shape = RoundedCornerShape(14.dp))
                    Text(b("الشكل", "Look"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                    BotAvatarPicker(av, color, { av = it }, { color = it })
                    TextButton({ av = 3; color = BOT_COLORS[0] }, Modifier.padding(top = 6.dp)) { Text(b("رجوع للشكل الافتراضي", "Reset look")) }
                    if (!isNew) Row(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, W.line, RoundedCornerShape(14.dp))
                        .clickable { SkillCreator.show(botId = start.id, botSkills = start.skills) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(20.dp), tint = W.ink); Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) { Text(b("المهارات", "Skills"), color = W.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(if (start.skills.isEmpty()) b("اربط مهارات من مهاراتك، أو اعمل وحدة جديدة", "Attach your skills, or make a new one") else b("${start.skills.size} مربوطة · البوت بيقرأها لما الشغل يناسبها", "${start.skills.size} attached · read when the task fits"), color = W.muted, fontSize = 12.sp) } }
                    if (!isNew) TextButton({ ask = true }, Modifier.padding(top = 18.dp)) { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(6.dp)); Text(b("حذف البوت", "Delete bot"), color = MaterialTheme.colorScheme.error) }
                }
                1 -> ComputerTab(preview, cur, onLive)
                2 -> Empty(Icons.Outlined.Link, b("الروابط التي يفتحها البوت تظهر هنا.", "Links the bot opens show up here."))
                3 -> Empty(Icons.Outlined.PhotoLibrary, b("لقطات الشاشة والصور التي يحفظها البوت.", "Screenshots and images the bot saves."))
                else -> Empty(Icons.Outlined.Description, b("الملفات التي ينزّلها البوت أو يجهّزها لك.", "Files the bot downloads or prepares for you."))
            } } }
    if (ask) AlertDialog({ ask = false }, confirmButton = { TextButton({ ask = false; if (preview) onDeleted() else scope.launch { runCatching { Bots.delete(start.id) }.onSuccess { onDeleted() }.onFailure { err = it.message } } }) { Text(b("احذف", "Delete"), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ ask = false }) { Text(b("إلغاء", "Cancel")) } }, title = { Text(b("نحذف ${start.name}؟", "Delete ${start.name}?")) },
        text = { Text(b("يُحذف البوت ومهامه، ويُطفأ كمبيوتره ويُمسح.", "The bot and its tasks are deleted, and its computer is shut down and wiped.")) })
}

@Composable private fun Empty(icon: androidx.compose.ui.graphics.vector.ImageVector, t: String) = Column(Modifier.fillMaxWidth().padding(top = 40.dp, start = 28.dp), horizontalAlignment = Alignment.Start) {
    Vignette(icon); Text(t, color = Ink, fontSize = 15.sp, modifier = Modifier.padding(top = 14.dp)) }

@Composable private fun ComputerTab(preview: Boolean, bot: Bot, onLive: () -> Unit) {
    val ctx = LocalContext.current
    val thumb = remember { if (preview) runCatching { ctx.assets.open("preview/bot_screen.png").use { BitmapFactory.decodeStream(it) } }.getOrNull() else null }
    Box(Modifier.fillMaxWidth().aspectRatio(1280f / 800f).clip(RoundedCornerShape(14.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
        if (thumb != null) Image(thumb.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        else Icon(Icons.Outlined.DesktopWindows, null, tint = Color.White.copy(alpha = .5f), modifier = Modifier.size(40.dp)) }
    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        val on = bot.machine == "ready"; Box(Modifier.size(8.dp).clip(CircleShape).background(if (on) Color(0xFF2E9E5B) else Muted))
        Text(if (on) b("الكمبيوتر شغّال", "Computer is on") else b("الكمبيوتر نائم ويصحى عند أول مهمة", "Computer is asleep and wakes with the first task"), color = Ink, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp)) }
    Text(b("لينكس مع كروم، 2 معالج و8 جيجا. يتوقف تلقائياً بعد 10 دقائق بلا عمل، وتبقى ملفاته وجلسات الدخول.", "Linux with Chrome, 2 vCPU and 8 GB. Stops by itself after 10 idle minutes; its files and sign-ins stay."),
        color = Muted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp))
    if (Caps.botsCompute || preview) {
        Button(onLive, Modifier.fillMaxWidth().padding(top = 16.dp).height(50.dp), shape = RoundedCornerShape(14.dp), enabled = bot.id.isNotEmpty() || preview) {
            Icon(Icons.Outlined.TouchApp, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(b("استلم التحكم", "Take control"), fontWeight = FontWeight.SemiBold) }
        Text(b("تشاهد شاشته مباشرة وتقدر تتحكم بالماوس والكيبورد، مثلاً لتسجيل الدخول لموقع بنفسك.", "Watch its screen live and use mouse and keyboard yourself, for example to sign in to a site."),
            color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
    } else {
        // VMs off — calm one-liner, no acquire spinner, no connection error.
        Text(b("الكمبيوتر غير متاح بعد.", "Computer isn’t available yet."), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 16.dp))
    }
}

/** Live view: acquiring → opening its screen → live (noVNC canvas in a WebView, assets served via WebViewAssetLoader). */
@SuppressLint("SetJavaScriptEnabled")
@Composable private fun BotLive(preview: Boolean, bot: Bot, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var phase by remember { mutableStateOf(if (preview) (PreviewFlags.sub.removePrefix("live-").takeIf { it in listOf("acquiring", "opening") } ?: "live") else "acquiring") }
    var url by remember { mutableStateOf<String?>(null) }; var err by remember { mutableStateOf<String?>(null) }; var control by remember { mutableStateOf(true) }
    var web by remember { mutableStateOf<WebView?>(null) }
    var keys by remember { mutableStateOf(false) }; var typed by remember { mutableStateOf("") }
    if (!preview) LaunchedEffect(bot.id) {
        if (!Caps.botsCompute) { phase = "live"; err = b("الكمبيوتر غير متاح بعد.", "Computer isn’t available yet."); return@LaunchedEffect }
        runCatching { val r = Bots.acquire(bot.id); url = BuildConfig.API_BASE.replace("https://", "wss://").replace("http://", "ws://") + r.optString("vncPath"); phase = "opening" }
            .onFailure { e ->
                val m = e.message.orEmpty()
                if (m.contains("bots_offline", true) || (e as? ApiError)?.code == 503 || (e as? ApiError)?.code == 409) {
                    Caps.markBotsOffline(); err = b("الكمبيوتر غير متاح بعد.", "Computer isn’t available yet.")
                } else err = m
            }
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF0B0B0C))) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = Color.White) }
            BotMark(bot.avatar, bot.color, 26.dp); Text(bot.name, Modifier.weight(1f).padding(start = 10.dp), color = Color.White, fontWeight = FontWeight.SemiBold)
            if (phase == "live") LiveBadge() }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (phase == "live" && preview) runCatching { ctx.assets.open("preview/bot_screen.png").use { BitmapFactory.decodeStream(it) } }.getOrNull()?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) }
            url?.let { u -> AndroidView({ c -> WebView(c).apply {
                settings.javaScriptEnabled = true; setBackgroundColor(android.graphics.Color.BLACK)
                val loader = WebViewAssetLoader.Builder().addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(c)).build()
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest) = loader.shouldInterceptRequest(r.url)
                    override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                        (view.parent as? android.view.ViewGroup)?.removeView(view); view.destroy(); return true
                    }
                }
                addJavascriptInterface(object { @JavascriptInterface fun state(s: String) { post { phase = s } } }, "NajeLive")
                loadUrl("https://appassets.androidplatform.net/assets/novnc/live.html?control=1&url=" + java.net.URLEncoder.encode(u, "UTF-8")); web = this } }, Modifier.fillMaxSize()) }
            if (phase != "live") Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (err == null) { CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                    StepLine(b("الحصول على جهاز", "Acquiring machine"), done = phase != "acquiring", active = phase == "acquiring")
                    StepLine(b("فتح شاشته", "Opening its screen"), done = false, active = phase == "opening") }
                else Text(err!!, color = Color.White.copy(alpha = .8f), fontSize = 14.sp, modifier = Modifier.padding(24.dp)) } }
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(control, {
                val next = !control
                control = next
                web?.evaluateJavascript("najeControl($next)", null)
            }, { Text(if (control) b("أنت تتحكم", "You're in control") else b("مشاهدة فقط", "View only")) },
                leadingIcon = { Icon(if (control) Icons.Outlined.TouchApp else Icons.Outlined.Visibility, null, Modifier.size(16.dp)) })
            Spacer(Modifier.weight(1f))
            IconButton({ keys = true }) { Icon(Icons.Outlined.Keyboard, b("لوحة المفاتيح", "Keyboard"), tint = Color.White) }
            IconButton({
                web?.evaluateJavascript("najeShot()") { raw ->
                    val data = raw?.trim()?.removeSurrounding("\"")?.replace("\\/", "/") ?: return@evaluateJavascript
                    val comma = data.indexOf(',')
                    if (!data.startsWith("data:image") || comma < 0) return@evaluateJavascript
                    runCatching {
                        val bytes = android.util.Base64.decode(data.substring(comma + 1), android.util.Base64.DEFAULT)
                        val file = java.io.File(java.io.File(ctx.cacheDir, "shared").apply { mkdirs() }, "bot-screen.png")
                        file.writeBytes(bytes)
                        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
                        ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("image/png")
                            .putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), b("لقطة", "Screenshot")))
                    }
                }
            }) { Icon(Icons.Outlined.PhotoCamera, b("لقطة", "Screenshot"), tint = Color.White) } }
    }
    if (keys) AlertDialog(onDismissRequest = { keys = false },
        confirmButton = { TextButton({
            if (!control) { control = true; web?.evaluateJavascript("najeControl(true)", null) }
            web?.evaluateJavascript("najeType(${org.json.JSONObject.quote(typed)})", null)
            typed = ""; keys = false
        }, enabled = typed.isNotEmpty()) { Text(b("أرسل", "Send")) } },
        dismissButton = { TextButton({ keys = false }) { Text(b("إلغاء", "Cancel")) } },
        title = { Text(b("اكتب على جهاز البوت", "Type on the bot's computer")) },
        text = { OutlinedTextField(typed, { typed = it }, Modifier.fillMaxWidth(), minLines = 2) })
}

@Composable private fun StepLine(t: String, done: Boolean, active: Boolean) = Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, tint = if (active || done) Color.White else Color.White.copy(alpha = .35f), modifier = Modifier.size(16.dp))
    Text(t, color = if (active || done) Color.White else Color.White.copy(alpha = .4f), fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp)) }
