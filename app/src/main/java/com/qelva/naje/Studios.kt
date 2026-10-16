package com.qelva.naje

import androidx.compose.ui.draw.clip
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/** kind: chat = conversational (agent loop with studio context), gen = /api/creatively/generate, list = Firestore, store */
data class Studio(val id: String, val name: String, val route: String, val desc: String, val icon: ImageVector, val kind: String,
                  val modes: List<String>, val inputLabel: String, val brief: String = "", val starters: List<String> = emptyList(),
                  val genMode: (String) -> String = { "identity" }, val formats: List<Pair<String, String>> = emptyList(), val group: String = "")

val STUDIOS = listOf(
    Studio("agent", "وكيل ناجي", "/naje-agent", "مهام متعددة الخطوات: خطة واضحة، سعر قبل البدء، وتنفيذ أداة أداة.", Icons.Outlined.SmartToy, "chat",
        listOf("خطة", "محادثة", "تنفيذ"), "اوصف المهمة كاملة", "Autonomous mission agent. Prefer proposing a priced multi-step mission when the request needs tools.",
        listOf("ابنيلي صفحة هبوط لمتجر عطور مع نصوص وصور", "جهّز حملة إطلاق منتج على إنستغرام لأسبوع"), group = "وكلاء"),
    Studio("dev", "ناجي المطوّر", "/naje-developer", "اكتب، راجع، وصلّح كود. بيشغّل الكود بساندبوكس معزول لما يلزم.", Icons.Outlined.Code, "chat",
        listOf("محادثة", "مراجعة", "تنفيذ"), "اطلب ميزة أو الصق كود", "Senior software engineer. Give working code, explain briefly, run it in the sandbox when useful.",
        listOf("اكتبلي سكربت Python بيحوّل CSV لرسم بياني", "راجع هالكود ودلّني على الأخطاء"), group = "وكلاء"),
    Studio("source", "ناجي المصدر", "/naje-source", "أسئلة وبحث معتمد على مصادر، مع ذكر المرجع.", Icons.Outlined.MenuBook, "chat",
        listOf("بحث", "تلخيص", "مقارنة"), "سؤالك", "Research assistant. Cite sources, separate facts from assumptions.",
        listOf("لخّصلي أهم اتجاهات التجارة الإلكترونية بالخليج", "قارن بين Firebase وSupabase لتطبيق صغير"), group = "وكلاء"),
    Studio("cv", "سيرة ذاتية", "/naje-cv", "بيكتب سيرتك من خبراتك وبيطلعها PDF مرتب.", Icons.Outlined.Badge, "chat",
        CV_PERSONAS.map { it.label }, "احكيلي عن خبراتك", "CV writer. Ask only for missing essentials, then produce an ATS-friendly CV and offer PDF export.",
        listOf("مهندس برمجيات 4 سنين خبرة React وNode", "خريجة تسويق جديدة بدها أول وظيفة"), group = "كتابة"),
    Studio("prompt", "ناجي برومبت", "/naje-prompt", "بيحوّل فكرتك لأمر دقيق لأي نموذج ذكاء اصطناعي.", Icons.Outlined.EditNote, "chat",
        listOf("صورة", "نص", "كود", "فيديو"), "الفكرة أو البرومبت الحالي", "Prompt engineer. Return an improved prompt plus one-line rationale; adapt to target modality.",
        listOf("صورة منتج لعلبة قهوة على خلفية بسيطة", "برومبت لكتابة مقال SEO"), group = "كتابة"),
    Studio("voice", "التعليق الصوتي", "/naje-ad · الأصوات", "نصوص تعليق صوتي وإعلانات راديو جاهزة للتسجيل.", Icons.Outlined.RecordVoiceOver, "chat",
        listOf("إعلان", "سرد", "بودكاست"), "عن شو التعليق؟", "Voice-over scriptwriter. Write timed scripts with tone notes; offer to generate audio when available.",
        listOf("إعلان 15 ثانية لمطعم شاورما", "مقدمة بودكاست عن ريادة الأعمال"), group = "كتابة"),
    Studio("imagine", "Naje Imagine Pro", "/creative-ai", "صور عالية الجودة من وصف نصي.", Icons.Outlined.Image, "gen",
        listOf("صورة"), "اوصف الصورة", formats = listOf("مربع" to "1:1", "عرضي" to "16:9", "طولي" to "9:16"), genMode = { "identity" }, group = "استوديوهات"),
    Studio("creative", "الاستوديو الإبداعي", "/creative-studio", "تصاميم سوشال ميديا وبطاقات وأغلفة.", Icons.Outlined.Palette, "gen",
        listOf("بوست", "ستوري", "بطاقة عمل", "غلاف يوتيوب"), "فكرة التصميم", formats = listOf("مربع" to "1:1", "طولي" to "9:16", "عرضي" to "16:9"), group = "استوديوهات"),
    Studio("ident", "هوية وشعار", "/naje-ident", "شعارات وهويات بصرية وحزمة براند كاملة.", Icons.Outlined.AutoAwesomeMotion, "gen",
        listOf("شعار", "هوية", "حزمة براند", "انترو", "أوترو", "الاثنان", "تحريك الشعار"), "اسم البراند ونشاطه", formats = listOf("يوتيوب" to "16:9", "تيك توك" to "9:16", "إنستغرام" to "1:1", "ريلز" to "9:16", "شورتس" to "9:16", "بودكاست" to "16:9", "شركات" to "16:9"), genMode = { when (it) { "شعار" -> "logo"; "حزمة براند" -> "brand_kit"; else -> "identity" } }, group = "استوديوهات"),
    Studio("ad", "Naje Ad Video", "/naje-ad", "إعلانات فيديو قصيرة أو صورة إعلانية.", Icons.Outlined.Movie, "gen",
        listOf("فيديو", "صورة إعلانية"), "شو بتعلن عنه؟", formats = listOf("5 ثواني" to "5", "8 ثواني" to "8"), genMode = { "video_ad" }, group = "استوديوهات"),
    Studio("projects", "المشاريع", "/projects", "مشاريعك المحفوظة على حسابك.", Icons.Outlined.Work, "list", emptyList(), "", group = "حسابك"),
    Studio("favorites", "المفضلة", "/favorites", "النتائج اللي حفظتها.", Icons.Outlined.StarOutline, "list", emptyList(), "", group = "حسابك"),
    Studio("store", "المتجر", "/store", "اشحن نقاط عن طريق PayPal أو كود.", Icons.Outlined.Storefront, "store", emptyList(), "", group = "حسابك"),
)

@Composable
fun StudiosHub(open: (Studio) -> Unit) = LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
    STUDIOS.groupBy { it.group }.forEach { (g, list) ->
        item { Text(g, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 6.dp)) }
        items(list) { s ->
            Row(Modifier.fillMaxWidth().clickable { open(s) }.heightIn(min = 68.dp).padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(s.icon, null, tint = Accent, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) { Text(s.name, color = Ink, style = MaterialTheme.typography.bodyLarge); Text(s.desc, color = Muted, fontSize = 13.sp, lineHeight = 19.sp, maxLines = 2) }
                Icon(Icons.Outlined.ChevronLeft, null, tint = Muted)
            }
        }
    }
}

@Composable
fun StudioScreen(s: Studio, preview: Boolean, back: () -> Unit) = Column(Modifier.fillMaxSize()) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(back) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "رجوع") }
        Icon(s.icon, null, tint = Accent, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp))
        Text(s.name, style = MaterialTheme.typography.titleMedium, color = Ink)
    }
    HorizontalDivider(color = Line)
    when (s.kind) {
        "chat" -> if (s.id == "prompt") PromptStudio(preview) else ChatScreen(preview, sample = if (preview) studioSample(s) else emptyList(), studio = s, sampleAttach = if (preview && s.id == "dev") listOf("naje-web.zip") else if (preview && s.id == "source") listOf("تقرير-السوق.pdf") else emptyList())
        "gen" -> GenStudio(s, preview)
        "list" -> ListStudio(s, preview)
        else -> StoreStudio(preview)
    }
}

fun studioSample(s: Studio): List<Msg> = when (s.id) {
    "agent" -> listOf(Msg("user", s.starters[0]), Msg("assistant", "عيّنة: بجهّز الصفحة على 3 خطوات وبعطيك ملف HTML جاهز.", "proposal",
        proposal = JSONObject("""{"missionTitle":"صفحة هبوط لمتجر عطور (عيّنة)","totalEstimatedPoints":14,"steps":[{"title":"كتابة النصوص","description":"عنوان، مزايا، دعوة للشراء"},{"title":"توليد صور المنتج","description":"3 صور بخلفية هادئة"},{"title":"بناء الصفحة","description":"HTML متجاوب مع RTL"}]}""")))
    "dev" -> listOf(Msg("user", s.starters[0]), Msg("assistant", "عيّنة: هذا سكربت بيقرا CSV وبيرسم مبيعات كل شهر:\n\n```python\nimport pandas as pd\nimport matplotlib.pyplot as plt\ndf = pd.read_csv('sales.csv')\ndf.groupby('month')['total'].sum().plot(kind='bar')\nplt.savefig('chart.png')\n```"))
    "source" -> listOf(Msg("user", s.starters[1]), Msg("assistant", "عيّنة: لتطبيق صغير، Firebase أسرع بالبداية وفيه Auth جاهز؛ Supabase أفضل إذا بدك SQL وتحكم أكبر بالبيانات.", "clarify", quick = listOf("التطبيق فيه دفع؟", "كم مستخدم متوقع؟")))
    "cv" -> listOf(Msg("user", s.starters[0]), Msg("assistant", "عيّنة: تمام. شو آخر مسمى وظيفي إلك وبأي شركة؟", "clarify", quick = listOf("Frontend Developer", "Full-stack")))
    "prompt" -> listOf(Msg("user", s.starters[0]), Msg("assistant", "Product photo of a matte kraft coffee pouch on a seamless warm-grey backdrop, soft window light from the left, 50mm, shallow depth of field, minimal props.\n\nليش: حددت الإضاءة والعدسة والخلفية عشان النتيجة تطلع ثابتة. (عيّنة)"))
    else -> listOf(Msg("user", s.starters.firstOrNull() ?: s.name), Msg("assistant", "عيّنة: [0-3 ث] صوت شوي اللحمة… [3-10 ث] \"شاورما الحارة، طعمة ما بتنتسى\" [10-15 ث] العنوان ورقم الطلب. النبرة: دافية وسريعة."))
}

@Composable
fun GenStudio(s: Studio, preview: Boolean) {
    val ctx = LocalContext.current
    var mode by remember { mutableStateOf(s.modes.first()) }; var fmt by remember { mutableStateOf(s.formats.firstOrNull()) }
    var prompt by remember { mutableStateOf(if (preview) when (s.id) { "ident" -> "قهوة الحارة — محمصة قهوة مختصة بنابلس"; "ad" -> "تطبيق توصيل خضار طازة"; else -> "فنجان قهوة عربية على طاولة خشب، ضوء صباح هادئ" } else "") }
    var name by remember { mutableStateOf(if (preview && s.id == "ident") "قهوة الحارة" else "") }
    var status by remember { mutableStateOf<String?>(null) }; var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }; var result by remember { mutableStateOf<List<String>>(emptyList()) }
    var notes by remember { mutableStateOf<String?>(if (preview) "عيّنة: هون بيظهر شرح الفكرة والألوان والخطوط اللي اختارها ناجي." else null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text(s.desc, color = Muted, style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.padding(top = 16.dp).horizontalScroll(rememberScrollState())) { s.modes.forEach { m -> FilterChip(m == mode, { mode = m }, { Text(m) }, Modifier.padding(end = 8.dp).heightIn(min = 40.dp)) } }
        if (s.id == "ident") OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth().padding(top = 12.dp), label = { Text("الاسم كما بيظهر بالشعار") }, singleLine = true, shape = RoundedCornerShape(12.dp))
        OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 120.dp), label = { Text(s.inputLabel) }, shape = RoundedCornerShape(12.dp))
        var style by remember { mutableStateOf<AdOpt?>(null) }; var cast by remember { mutableStateOf<AdOpt?>(null) }; var loc by remember { mutableStateOf<AdOpt?>(null) }
        var lastJob by remember { mutableStateOf<String?>(null) }; var editText by remember { mutableStateOf("") }
        if (s.id == "ad" && mode == "فيديو") {
            AdPicker("الأسلوب", AD_STYLES, style, thumbs = false) { style = it }
            AdPicker("الممثل", AD_AVATARS, cast, thumbs = true, path = "avatars") { cast = it }
            AdPicker("الموقع", AD_LOCATIONS, loc, thumbs = true, path = "locations") { loc = it }
        }
        if (s.formats.isNotEmpty() && !(s.id == "ad" && mode != "فيديو") && !(s.id == "ident" && mode in listOf("شعار", "هوية", "حزمة براند"))) Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState())) { s.formats.forEach { f -> FilterChip(f == fmt, { fmt = f }, { Text(f.first) }, Modifier.padding(end = 8.dp).heightIn(min = 40.dp)) } }
        Button({ busy = true; err = null; result = emptyList(); notes = null; status = "عم يجهّز ناجي الفكرة…"
            scope.launch {
                if (preview) { delay(300); status = null; notes = "عيّنة: بدون اتصال حقيقي بوضع المعاينة."; busy = false; return@launch }
                val gm = s.genMode(mode)
                val b = JSONObject().put("prompt", prompt).put("mode", gm).put("logoName", name).put("complexity", "high")
                when (s.id) {
                    "creative" -> b.put("identityFormat", mapOf("بوست" to "social_post", "ستوري" to "story", "بطاقة عمل" to "business_card", "غلاف يوتيوب" to "youtube_cover")[mode])
                    "imagine" -> b.put("identityFormat", "social_post")
                    "ad" -> { b.put("resultType", if (mode == "فيديو") "video" else "image"); if (mode == "فيديو") b.put("videoDuration", "${fmt?.second ?: 5}s") }
                }
                fmt?.let { if (s.id != "ad") { b.put("aspectRatio", it.second); b.put("dimension", it.second) } }
                val motion = mapOf("انترو" to "intro", "أوترو" to "outro", "الاثنان" to "both", "تحريك الشعار" to "logo")[mode]
                if (motion != null || (s.id == "ad" && mode == "فيديو")) {
                    // Same endpoint as web NajeIdent / NajeAd: /api/naje-ad/generate → generation_jobs
                    val kindLine = when (motion) { "intro" -> "Brand intro sting before content"; "outro" -> "Brand outro with a clear call to action"; "both" -> "Intro then outro"; "logo" -> "Logo animation reveal"; else -> "Short video ad" }
                    val nb = JSONObject().put("prompt", "$kindLine for ${name.ifBlank { prompt.take(40) }}. $prompt").put("duration", if (s.id == "ad") (fmt?.second ?: "8").toInt() else 10)
                        .put("aspectRatio", if (s.id == "ident") (fmt?.second ?: "16:9") else "16:9").put("resolution", "720p").put("model", "omni-1.1").put("productName", name.ifBlank { prompt.take(40) })
                    if (s.id == "ad") { style?.let { nb.put("prompt", nb.getString("prompt") + "\nStyle: " + it.prompt) }; cast?.let { nb.put("selectedAvatarId", it.id) }; loc?.let { nb.put("selectedLocationId", it.id) } }
                    runCatching { val j = Backend.call("/api/naje-ad/generate", nb); val jid = j.optString("jobId")
                        if (jid.isBlank()) throw ApiError(j.optString("error").ifBlank { "ما بدأ التوليد" }); lastJob = jid
                        val done = Backend.pollJob(jid, false) { status = "عم يتولّد الفيديو… $it" }
                        result = (listOfNotNull(done.optString("permanentMediaUrl").takeIf { it.startsWith("http") }) + findMedia(done)).distinct()
                        result.forEach { Local.addFile(ctx, it, s.name) } }.onFailure { err = it.message }
                    status = null; busy = false; return@launch
                }
                runCatching { Backend.creatively(b) }.onSuccess { j ->
                    if (j.optString("type") == "video_operation") {
                        val op = j.getString("operationName"); var tries = 0
                        while (tries++ < 60) { status = "عم يتولّد الفيديو… (${tries * 5} ث)"; delay(5000)
                            val st = runCatching { Backend.videoStatus(op) }.getOrNull() ?: continue
                            if (st.optBoolean("done") || st.optString("status") in listOf("done", "completed")) { result = listOf(Backend.videoDownloadUrl(op)); break }
                            if (st.optString("error").isNotBlank()) { err = st.optString("error"); break } }
                        if (result.isEmpty() && err == null) err = "الفيديو أخذ وقت أطول من المتوقع، بتلاقيه بالملفات لما يخلص"
                    } else if (j.optString("jobId").isNotBlank() && j.optString("imageUrl").isBlank()) {
                        val done = Backend.pollJob(j.getString("jobId"), false) { status = "عم يتولّد… $it" }
                        result = findMedia(done)
                    } else {
                        result = listOfNotNull(j.optString("imageUrl").takeIf { it.isNotBlank() }?.let { if (it.startsWith("/")) BuildConfig.API_BASE + it else it }) + findMedia(j.opt("images"))
                        notes = listOf(j.optString("conceptTitle"), j.optString("conceptExplanation"), j.optString("brandKitSlogan")).filter { it.isNotBlank() }.joinToString("\n\n").ifBlank { null }
                    }
                    result.forEach { Local.addFile(ctx, it, s.name) }
                }.onFailure { err = it.message }
                status = null; busy = false } },
            Modifier.fillMaxWidth().padding(top = 18.dp).height(52.dp), enabled = !busy && prompt.isNotBlank(), shape = RoundedCornerShape(12.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary) else Text("ولّد") }
        status?.let { Text(it, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp)) }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp)) }
        notes?.let { Text(it, color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 16.dp)) }
        if (result.isEmpty() && !busy) Box(Modifier.padding(top = 16.dp).fillMaxWidth().aspectRatio(if (fmt?.second == "16:9") 16f / 9 else 1f).border(1.dp, Line, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Text(if (preview) "مكان النتيجة (عيّنة)" else "النتيجة بتظهر هون", color = Muted, fontSize = 13.sp) }
        result.forEach { MediaItem(it) }
        if (s.id == "ad" && lastJob != null && result.isNotEmpty() && !busy) Column(Modifier.padding(top = 12.dp)) {
            // web NajeAd: /api/naje-ad/edit {jobId, instruction} and /api/naje-ad/extend {jobId}
            fun follow(path: String, body: JSONObject) { busy = true; err = null; scope.launch { runCatching { val j = Backend.call(path, body); val jid = j.optString("jobId").ifBlank { throw ApiError(j.optString("error").ifBlank { "ما بدأ" }) }; lastJob = jid
                val done = Backend.pollJob(jid, false) { status = "عم نجهّز النسخة الجديدة… $it" }; result = (listOfNotNull(done.optString("permanentMediaUrl").takeIf { it.startsWith("http") }) + findMedia(done)).distinct() }.onFailure { err = it.message }; status = null; busy = false } }
            OutlinedTextField(editText, { editText = it }, Modifier.fillMaxWidth(), label = { Text("عدّل على الفيديو (مثلاً: خلّي الإضاءة أدفى)") }, shape = RoundedCornerShape(12.dp))
            Row(Modifier.padding(top = 8.dp)) { Button({ follow("/api/naje-ad/edit", JSONObject().put("jobId", lastJob).put("instruction", editText.trim())); editText = "" }, enabled = editText.isNotBlank(), shape = RoundedCornerShape(12.dp)) { Text("عدّل") }
                Spacer(Modifier.width(8.dp)); OutlinedButton({ follow("/api/naje-ad/extend", JSONObject().put("jobId", lastJob)) }, shape = RoundedCornerShape(12.dp)) { Text("مدّد المقطع") } }
        }
    }
}

@Composable
fun ListStudio(s: Studio, preview: Boolean) {
    var items by remember { mutableStateOf<List<Pair<String, String>>?>(null) }; var err by remember { mutableStateOf<String?>(null) }
    var ids by remember { mutableStateOf<List<String>>(emptyList()) }; var mem by remember { mutableStateOf<Pair<String, String>?>(if (preview && PreviewFlags.screen == "memory") "p1" to "مطعم الزيتونة (عيّنة)" else null) }
    LaunchedEffect(s.id) {
        if (preview) { items = if (s.id == "projects") listOf("مطعم الزيتونة (عيّنة)" to "6 ملفات", "حملة رمضان (عيّنة)" to "3 ملفات") else listOf("شعار كيلفا (عيّنة)" to "صورة", "إعلان 8 ثواني (عيّنة)" to "فيديو"); return@LaunchedEffect }
        runCatching { val r = Backend.listOwned(s.id, "ownerId").ifEmpty { Backend.listOwned(s.id, "userId") }
            ids = r.map { it.optString("_id") }
            r.map { o -> (o.optString("title").ifBlank { o.optString("name") }.ifBlank { o.optString("prompt").take(50) }.ifBlank { "بدون عنوان" }) to o.optString("_updated").take(10) } }
            .onSuccess { items = it }.onFailure { err = it.message }
    }
    when {
        err != null -> StateMsg(Icons.Outlined.CloudOff, "ما قدرنا نجيب ${s.name}", err!!)
        items == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp) }
        items!!.isEmpty() -> StateMsg(s.icon, "لسا ما في شي هون", if (s.id == "projects") "المشاريع اللي بتعملها بتظهر هون" else "احفظ أي نتيجة بتعجبك لتلاقيها هون")
        else -> LazyColumn { items(items!!.size) { i -> val (a, b) = items!![i]
            Box(Modifier.clickable(enabled = s.id == "projects") { mem = (ids.getOrNull(i) ?: "p$i") to a }) { ListRow(a, b, s.icon) }; HorizontalDivider(color = Line, modifier = Modifier.padding(start = 58.dp)) } }
    }
    mem?.let { (pid, title) -> MemorySheet(pid, title, preview) { mem = null } }
}

@Composable
fun StoreStudio(preview: Boolean) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("الدفع بيتم على صفحة المتجر الرسمية عن طريق PayPal، والنقاط بتنزل على نفس حسابك فورًا.", color = Muted, style = MaterialTheme.typography.bodyMedium)
        Button({ ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.API_BASE + "/store"))) }, Modifier.fillMaxWidth().padding(top = 18.dp).height(52.dp), shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Outlined.OpenInNew, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("افتح المتجر") }
        Spacer(Modifier.height(28.dp)); RedeemBox(preview)
    }
}

@Composable
fun StateMsg(icon: ImageVector, title: String, sub: String, action: (@Composable () -> Unit)? = null) =
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = Muted, modifier = Modifier.size(32.dp)); Spacer(Modifier.height(14.dp))
        Text(title, color = Ink, style = MaterialTheme.typography.titleMedium)
        Text(sub, color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        action?.let { Spacer(Modifier.height(16.dp)); it() }
    }

@Composable
fun ListRow(a: String, b: String, icon: ImageVector? = null, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) =
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier).heightIn(min = 60.dp).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        icon?.let { Icon(it, null, tint = Muted, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(16.dp)) }
        Column(Modifier.weight(1f)) { Text(a, color = Ink, style = MaterialTheme.typography.bodyLarge, maxLines = 1); if (b.isNotBlank()) Text(b, color = Muted, fontSize = 13.sp) }
        trailing?.invoke()
    }

@Composable fun AdPicker(title: String, opts: List<AdOpt>, sel: AdOpt?, thumbs: Boolean, path: String = "", pick: (AdOpt?) -> Unit) = Column(Modifier.padding(top = 16.dp)) {
    Text(title + (sel?.let { ": ${it.name}" } ?: ""), color = Muted, fontSize = 13.sp)
    androidx.compose.foundation.lazy.LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { FilterChip(sel == null, { pick(null) }, { Text("تلقائي") }, Modifier.heightIn(min = 40.dp)) }
        items(opts.size) { i -> val o = opts[i]
            if (!thumbs) FilterChip(o == sel, { pick(o) }, { Text(o.name) }, Modifier.heightIn(min = 40.dp))
            else Column(Modifier.width(96.dp).clip(RoundedCornerShape(12.dp)).border(if (o == sel) 2.dp else 1.dp, if (o == sel) Ink else Line, RoundedCornerShape(12.dp)).clickable { pick(o) }) {
                coil.compose.AsyncImage(BuildConfig.API_BASE + "/$path/${o.id}." + (if (path == "locations") "webp" else "jpg"), o.name, Modifier.fillMaxWidth().height(96.dp).background(Raised), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                Text(o.name, Modifier.padding(6.dp), fontSize = 11.sp, color = Ink, maxLines = 1) } }
    }
}

/** web ProjectMemoryManager: list (GET /api/projects/:id/memory), add text/url/file (POST same), edit label/summary (Firestore projects/{id}/memory_items/{item}), delete with confirmation (same doc, like the web deleteDoc). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun MemorySheet(pid: String, title: String, preview: Boolean, dismiss: () -> Unit) = ModalBottomSheet(dismiss, containerColor = Bar) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<JSONObject>?>(null) }; var err by remember { mutableStateOf<String?>(null) }; var reload by remember { mutableIntStateOf(0) }
    var adding by remember { mutableStateOf(false) }; var editing by remember { mutableStateOf<JSONObject?>(null) }; var deleting by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(pid, reload) { if (preview) { list = listOf(JSONObject().put("id", "m1").put("label", "دليل الهوية (عيّنة)").put("type", "file").put("summary", "ألوان الزيتي والذهبي، خط Cairo، نبرة دافية").put("rawSizeBytes", 240000)); return@LaunchedEffect }
        runCatching { val r = Backend.get("/api/projects/$pid/memory"); val arr = runCatching { org.json.JSONArray(r) }.getOrElse { JSONObject(r).optJSONArray("items") ?: org.json.JSONArray() }
            (0 until arr.length()).map { arr.getJSONObject(it) } }.recoverCatching { Backend.fsList("projects/$pid/memory_items").map { it.put("id", it.optString("_id")) } }
            .onSuccess { list = it.sortedByDescending { o -> o.optLong("createdAt") } }.onFailure { err = it.message } }
    fun toast(t: String) = android.widget.Toast.makeText(ctx, t, android.widget.Toast.LENGTH_SHORT).show()
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("ذاكرة المشروع", style = MaterialTheme.typography.titleMedium, color = Ink); Text(title, color = Muted, fontSize = 13.sp) }
            FilledTonalButton({ adding = true }) { Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("إضافة") } }
        Text("ناجي بيستخدم هالمعلومات تلقائياً بكل شغل جوّا المشروع.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        val total = list?.sumOf { it.optLong("rawSizeBytes") } ?: 0L
        if (list != null) { LinearProgressIndicator({ (total / (5f * 1024 * 1024)).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(top = 12.dp), color = Ink, trackColor = Line)
            Text("%.1f ك.ب من 5 م.ب".format(total / 1024.0), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)) }
        when { err != null -> Text("ما قدرنا نجيب الذاكرة", color = Muted, modifier = Modifier.padding(top = 16.dp))
            list == null -> CircularProgressIndicator(Modifier.padding(top = 24.dp).size(24.dp), strokeWidth = 2.dp)
            list!!.isEmpty() -> Text("الذاكرة فاضية. أضف نص، رابط أو ملف.", color = Muted, modifier = Modifier.padding(top = 16.dp))
            else -> list!!.forEach { m -> Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
                Icon(when (m.optString("type")) { "url" -> Icons.Outlined.Link; "text" -> Icons.Outlined.Notes; else -> Icons.Outlined.InsertDriveFile }, null, Modifier.padding(top = 2.dp).size(18.dp), tint = Muted); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { Text(m.optString("label"), color = Ink); Text(listOf(m.optString("type"), "%.0f ك.ب".format(m.optDouble("rawSizeBytes", 0.0) / 1024)).filter { it.isNotBlank() }.joinToString(" · "), color = Muted, fontSize = 12.sp)
                    if (m.optString("summary").isNotBlank()) Text(m.optString("summary"), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
                IconButton({ editing = m }) { Icon(Icons.Outlined.Edit, "تعديل", Modifier.size(18.dp), tint = Muted) }
                IconButton({ deleting = m }) { Icon(Icons.Outlined.DeleteOutline, "حذف", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) } }; HorizontalDivider(color = Line) } }
    }
    if (adding) MemoryAddDialog(preview, { adding = false }) { body -> adding = false; if (preview) return@MemoryAddDialog
        scope.launch { runCatching { Backend.call("/api/projects/$pid/memory", body) }.onSuccess { toast("تمت إضافة الذاكرة واستخلاص الملخص الذكي"); reload++ }.onFailure { toast(it.message ?: "فشل إضافة الذاكرة") } } }
    editing?.let { m -> var l by remember(m) { mutableStateOf(m.optString("label")) }; var sm by remember(m) { mutableStateOf(m.optString("summary")) }
        AlertDialog({ editing = null }, confirmButton = { TextButton({ editing = null; if (!preview) scope.launch { runCatching { Backend.fsPatch("projects/$pid/memory_items", m.optString("id").ifBlank { m.optString("_id") }, JSONObject().put("label", l.trim()).put("summary", sm.trim())) }
            .onSuccess { toast("انحفظ التعديل"); reload++ }.onFailure { toast("ما انحفظ: ${it.message}") } } }, enabled = l.isNotBlank()) { Text("حفظ") } }, dismissButton = { TextButton({ editing = null }) { Text("إلغاء") } },
            title = { Text("تعديل عنصر الذاكرة") }, text = { Column { OutlinedTextField(l, { l = it }, label = { Text("العنوان") }, singleLine = true); OutlinedTextField(sm, { sm = it }, Modifier.padding(top = 8.dp), label = { Text("الملخص") }, minLines = 3) } }) }
    deleting?.let { m -> AlertDialog({ deleting = null }, confirmButton = { TextButton({ deleting = null; if (!preview) scope.launch { runCatching { Backend.fsDelete("projects/$pid/memory_items", m.optString("id").ifBlank { m.optString("_id") }) }
            .onSuccess { toast("تم حذف عنصر الذاكرة"); reload++ }.onFailure { toast("فشل حذف عنصر الذاكرة") } } }) { Text("حذف", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ deleting = null }) { Text("إلغاء") } }, title = { Text("حذف \"${m.optString("label")}\"؟") }, text = { Text("ما في تراجع عن الحذف. ناجي ما رح يستخدم هالمعلومة بعدها.") }) }
}

/** web ProjectMemoryManager add modal: tabs text / url / file → POST payload {type,label,content|url|fileData,mimeType,fileName,fileSize} */
@Composable fun MemoryAddDialog(preview: Boolean, dismiss: () -> Unit, submit: (JSONObject) -> Unit) {
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf("text") }; var label by remember { mutableStateOf("") }; var text by remember { mutableStateOf("") }; var url by remember { mutableStateOf("") }
    var file by remember { mutableStateOf<JSONObject?>(null) }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { u -> u ?: return@rememberLauncherForActivityResult
        runCatching { val cr = ctx.contentResolver; val b = cr.openInputStream(u)!!.use { it.readBytes() }
            val n = cr.query(u, null, null, null, null)?.use { c -> c.moveToFirst(); c.getString(c.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)) } ?: "file"
            file = JSONObject().put("fileData", android.util.Base64.encodeToString(b, android.util.Base64.NO_WRAP)).put("mimeType", cr.getType(u) ?: "application/octet-stream").put("fileName", n).put("fileSize", b.size)
            if (label.isBlank()) label = n.substringBeforeLast('.') } }
    val ok = label.isNotBlank() && when (tab) { "text" -> text.isNotBlank(); "url" -> url.isNotBlank(); else -> file != null }
    AlertDialog(dismiss, confirmButton = { TextButton({ submit(JSONObject().put("type", tab).put("label", label.trim()).apply { when (tab) { "text" -> put("content", text); "url" -> put("url", url.trim()); else -> file!!.keys().forEach { k -> put(k, file!!.get(k)) } } }) }, enabled = ok) { Text("إضافة") } },
        dismissButton = { TextButton(dismiss) { Text("إلغاء") } }, title = { Text("إضافة للذاكرة") }, text = { Column {
            Row { listOf("text" to "نص", "url" to "رابط", "file" to "ملف").forEach { (id, l) -> FilterChip(tab == id, { tab = id }, { Text(l) }, Modifier.padding(end = 6.dp)) } }
            OutlinedTextField(label, { label = it }, Modifier.padding(top = 8.dp), label = { Text("العنوان / الوسم") }, singleLine = true)
            when (tab) { "text" -> OutlinedTextField(text, { text = it }, Modifier.padding(top = 8.dp), label = { Text("النص") }, minLines = 4)
                "url" -> OutlinedTextField(url, { url = it }, Modifier.padding(top = 8.dp), label = { Text("الرابط") }, singleLine = true)
                else -> OutlinedButton({ pick.launch(arrayOf("*/*")) }, Modifier.padding(top = 8.dp)) { Text(file?.optString("fileName") ?: "اختر ملف") } } } })
}
