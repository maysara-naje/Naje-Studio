package com.qelva.naje

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Naje Brand — logos, ads and identity kits designed in code by one agent loop on the server
 * (/v1/brand): reads the brand knowledge by module, renders, looks at the result, then a bounded
 * critic pass. Price is shown before starting; only what is used is charged.
 * Access: Naje Design plan or Naje Ultra.
 */
object BrandAccess {
    var specialist by mutableStateOf<List<String>>(emptyList())
    suspend fun load() {
        val u = Backend.uid ?: return
        runCatching {
            val a = Backend.fsGet("users", u).optJSONArray("specialistPlans")
            specialist = if (a != null) (0 until a.length()).map { a.optString(it) } else emptyList()
        }
    }
    val allowed get() = UserTier.rank >= 4 || "design" in specialist
}

private val BRAND_KINDS get() = listOf(
    (if (Lang.en) "Logo" else "شعار") to "logo",
    (if (Lang.en) "Ad" else "إعلان") to "ad",
    (if (Lang.en) "Full identity" else "هوية كاملة") to "kit",
)
private val BRAND_TEXT_TIERS: List<Pair<String, String?>> get() = listOf(tr(R.string.s_157d7087) to "core", tr(R.string.s_fd96a386) to "max")
private val BRAND_IMAGE_MODELS get() = listOf(
    (if (Lang.en) "Lite" else "لايت") to "naje-imagine-lite",
    (if (Lang.en) "Imagine" else "تخيّل") to "naje-imagine",
    (if (Lang.en) "Pro" else "برو") to "naje-imagine-pro",
)

private fun pts(v: Double): String {
    val s = if (v % 1.0 == 0.0) v.toLong().toString() else String.format(java.util.Locale.US, "%.1f", v)
    return if (Lang.en) s else s.map { if (it in '0'..'9') ('٠' + (it - '0')) else if (it == '.') '٫' else it }.joinToString("")
}

@Composable fun BrandStudio(preview: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf(BRAND_KINDS[0]) }
    var tier by remember { mutableStateOf(BRAND_TEXT_TIERS[0]) }
    var imageModel by remember { mutableStateOf(BRAND_IMAGE_MODELS[1]) }
    var input by remember { mutableStateOf("") }
    var attachments by remember { mutableStateOf<List<Attachment>>(emptyList()) }
    var quote by remember { mutableStateOf<JSONObject?>(if (preview) JSONObject().put("estimate_points", 9).put("max_points", 19).put("allowed", true) else null) }
    var job by remember { mutableStateOf<JSONObject?>(null) }
    var parentId by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var projects by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var accessKnown by remember { mutableStateOf(preview) }

    LaunchedEffect(Unit) {
        if (preview) return@LaunchedEffect
        UserTier.load(); BrandAccess.load(); accessKnown = true
        runCatching { Backend.v1Get("/brand/jobs").optJSONArray("data") }.getOrNull()?.let { a -> projects = (0 until a.length()).map { a.getJSONObject(it) } }
    }
    val textModel = if (tier.second == "max") "naje-pro" else "naje-core"
    LaunchedEffect(kind, tier, imageModel) {
        if (preview) return@LaunchedEffect
        runCatching { Backend.v1Get("/brand/quote?kind=${kind.second}&model=$textModel&image_model=${imageModel.second}") }
            .onSuccess { quote = it }.onFailure { err = humanError(it) }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val add = uris.take(6 - attachments.size).mapNotNull { u ->
            runCatching {
                val mime = ctx.contentResolver.getType(u) ?: "image/png"
                val bytes = ctx.contentResolver.openInputStream(u)!!.use { it.readBytes() }
                if (bytes.size > 8_000_000) null else Attachment(u.lastPathSegment?.substringAfterLast('/')?.take(40) ?: "image", mime, bytes)
            }.getOrNull()
        }
        attachments = attachments + add
    }

    fun poll(id: String) = scope.launch {
        while (true) {
            delay(2500)
            val j = runCatching { Backend.v1Get("/brand/jobs/$id") }.getOrNull() ?: continue
            job = j
            if (j.optString("status") != "running") {
                busy = false
                runCatching { Backend.v1Get("/brand/jobs").optJSONArray("data") }.getOrNull()?.let { a -> projects = (0 until a.length()).map { a.getJSONObject(it) } }
                break
            }
        }
    }
    fun send() {
        val brief = input.trim()
        if (brief.isBlank() || busy) return
        busy = true; err = null
        val body = JSONObject().put("brief", brief).put("kind", kind.second).put("model", textModel).put("image_model", imageModel.second)
            .put("files", JSONArray(attachments.filter { it.isImage }.map { JSONObject().put("name", it.name).put("mime_type", it.mime).put("data", it.b64()) }))
        quote?.optDouble("max_points")?.takeIf { !it.isNaN() }?.let { body.put("max_points", it) }
        parentId?.let { body.put("parent_id", it) }
        scope.launch {
            runCatching { Backend.v1("/brand/jobs", body) }
                .onSuccess { j ->
                    job = JSONObject().put("id", j.optString("id")).put("status", "running").put("brief", brief).put("events", JSONArray())
                    input = ""; attachments = emptyList(); parentId = null
                    poll(j.optString("id"))
                }
                .onFailure { busy = false; err = humanError(it) }
        }
    }

    if (accessKnown && !preview && !BrandAccess.allowed && quote?.optBoolean("allowed", false) != true) {
        Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(Icons.Outlined.Lock, null, tint = Ink, modifier = Modifier.size(36.dp))
            Text(if (Lang.en) "Naje Brand" else "ناجي براند", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.padding(top = 14.dp))
            Text(if (Lang.en) "Available with the Naje Design plan or Naje Ultra." else "متاح مع باقة Naje Design أو Naje Ultra.", color = Muted, modifier = Modifier.padding(top = 6.dp))
            Button({ PayGate.show = true }, Modifier.padding(top = 18.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)) { Text(if (Lang.en) "See plans" else "عرض الباقات") }
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(if (Lang.en) "Logos, ads and identities designed in code, reviewed by a critic before delivery." else "شعارات وإعلانات وهويات بصرية مصمَّمة بالكود، ويراجعها ناقد قبل التسليم.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            }
            job?.let { j -> item(key = "job") { BrandJobCard(j, onEdit = { parentId = j.optString("id"); kind = BRAND_KINDS.firstOrNull { it.second == j.optString("kind") } ?: kind }) } }
            if (job == null && projects.isEmpty()) item {
                Column(Modifier.fillMaxWidth().tile(16.dp).padding(16.dp)) {
                    Text(if (Lang.en) "Start with a description" else "ابدأ بوصف التصميم", color = Ink, fontWeight = FontWeight.SemiBold)
                    Text(if (Lang.en) "Write the name, the business and the feel you want. Attach your logo or photos with +." else "اكتب الاسم والنشاط والإحساس اللي بدك ياه، وأرفق شعارك أو صورك من زر +.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                    Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState())) {
                        (if (Lang.en) listOf("Arabic logo for a café called Summaq", "Instagram ad for a restaurant opening", "Full identity for a perfume shop")
                         else listOf("شعار عربي لمقهى اسمه «سُمّاق»", "إعلان إنستغرام لافتتاح مطعم", "هوية كاملة لمتجر عطور")).forEach { s ->
                            Text(s, Modifier.padding(end = 8.dp).clip(RoundedCornerShape(12.dp)).field(12.dp).clickable { input = s }.padding(horizontal = 12.dp, vertical = 8.dp), color = Ink, fontSize = 13.sp)
                        }
                    }
                }
            }
            if (projects.isNotEmpty()) {
                item { Text(if (Lang.en) "My brand projects" else "مشاريعي", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp)) }
                items(projects.filter { it.optString("id") != job?.optString("id") }, key = { it.optString("id") }) { p ->
                    Row(Modifier.fillMaxWidth().tile(14.dp).clickable {
                        scope.launch { runCatching { Backend.v1Get("/brand/jobs/${p.optString("id")}") }.onSuccess { job = it } }
                    }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        val cover = p.optString("cover").takeIf { it.isNotBlank() && it != "null" }
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Field), contentAlignment = Alignment.Center) {
                            if (cover != null) coil.compose.AsyncImage(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else Icon(Icons.Outlined.Palette, null, tint = Muted, modifier = Modifier.size(20.dp))
                        }
                        Text(p.optString("brief"), Modifier.weight(1f).padding(start = 12.dp), color = Ink, fontSize = 14.sp, maxLines = 2)
                    }
                }
            }
        }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp)) }
        // Price before starting.
        quote?.let { q ->
            val e = q.optDouble("estimate_points"); val m = q.optDouble("max_points")
            if (!e.isNaN() && !m.isNaN()) Text(
                if (Lang.en) "Expected about ${pts(e)} points, at most ${pts(m)}. Only what is used is charged." else "التكلفة المتوقعة نحو ${pts(e)} نقطة، والحد الأقصى ${pts(m)} نقطة. يُخصم فقط ما يُستهلك فعلاً.",
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp), color = Muted, fontSize = 12.sp)
        }
        if (parentId != null) Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (Lang.en) "Editing the last design" else "تعديل على التصميم الأخير", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Icon(Icons.Outlined.Close, if (Lang.en) "Cancel" else "إلغاء", Modifier.padding(start = 6.dp).size(16.dp).clickable { parentId = null }, tint = Muted)
        }
        // Image model (scenes and photos only; logos and text are drawn in code).
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (Lang.en) "Image model" else "نموذج الصور", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(end = 8.dp))
            BRAND_IMAGE_MODELS.forEach { m ->
                val on = m == imageModel
                Text(m.first, Modifier.padding(end = 6.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, if (on) Ink else Field, RoundedCornerShape(10.dp)).background(if (on) Ink else androidx.compose.ui.graphics.Color.Transparent).clickable { imageModel = m }.padding(horizontal = 10.dp, vertical = 5.dp),
                    color = if (on) Paper else Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
        if (attachments.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp)) {
            attachments.forEachIndexed { i, a ->
                Box(Modifier.padding(end = 8.dp).size(52.dp).clip(RoundedCornerShape(10.dp)).background(Field)) {
                    coil.compose.AsyncImage(a.bytes, a.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Icon(Icons.Outlined.Close, if (Lang.en) "Remove" else "إزالة", Modifier.align(Alignment.TopEnd).padding(2.dp).size(16.dp).clip(RoundedCornerShape(8.dp)).background(Paper).clickable { attachments = attachments.filterIndexed { k, _ -> k != i } }, tint = Ink)
                }
            }
        }
        val studio = STUDIOS.firstOrNull { it.id == "brand" }
        Composer(input, { input = it }, busy, studio, kind.first, { m -> BRAND_KINDS.firstOrNull { it.first == m }?.let { kind = it } },
            tier, { tier = it }, onAttach = { picker.launch("image/*") }, tiers = BRAND_TEXT_TIERS) { send() }
    }
}

@Composable private fun BrandJobCard(j: JSONObject, onEdit: () -> Unit) {
    val ctx = LocalContext.current
    val status = j.optString("status")
    Column(Modifier.fillMaxWidth().tile(18.dp).padding(14.dp)) {
        Text(j.optString("brief"), color = Ink, fontWeight = FontWeight.Medium, maxLines = 3)
        when (status) {
            "running" -> {
                val ev = j.optJSONArray("events")
                val last = if (ev != null && ev.length() > 0) ev.getJSONObject(ev.length() - 1).optString("text") else (if (Lang.en) "Starting…" else "بلّش…")
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    NajeThinking(22.dp); Text(last, Modifier.padding(start = 10.dp), color = Muted, fontSize = 13.sp)
                }
            }
            "failed" -> Text(j.optString("error").ifBlank { if (Lang.en) "The design did not finish." else "ما اكتمل التصميم." }, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            else -> {
                val files = j.optJSONArray("files") ?: JSONArray()
                val pngs = (0 until files.length()).map { files.getJSONObject(it) }.filter { it.optString("mime_type") == "image/png" }
                pngs.forEach { f ->
                    coil.compose.AsyncImage(f.optString("url"), f.optString("name"), Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Field).clickable {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(f.optString("url")))) }
                    }, contentScale = ContentScale.FillWidth)
                }
                j.optString("note").takeIf { it.isNotBlank() }?.let { Text(it, Modifier.padding(top = 10.dp), color = Ink, fontSize = 14.sp, lineHeight = 21.sp) }
                val p = j.optDouble("points")
                if (!p.isNaN()) Text(if (Lang.en) "Charged ${pts(p)} points" else "انخصم ${pts(p)} نقطة", Modifier.padding(top = 6.dp), color = Muted, fontSize = 12.sp)
                Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState())) {
                    (0 until files.length()).map { files.getJSONObject(it) }.filter { it.optString("mime_type") != "image/png" }.forEach { f ->
                        val label = when { f.optString("name").endsWith(".svg") -> if (Lang.en) "SVG file" else "ملف SVG"; else -> if (Lang.en) "Source file" else "ملف المصدر" }
                        OutlinedButton({ runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(f.optString("url")))) } }, Modifier.padding(end = 8.dp)) { Text(label) }
                    }
                    OutlinedButton({
                        val urls = pngs.joinToString("\n") { it.optString("url") }
                        runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, urls), null)) }
                    }, Modifier.padding(end = 8.dp)) { Icon(Icons.Outlined.Share, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(if (Lang.en) "Share" else "مشاركة") }
                    Button(onEdit, colors = ButtonDefaults.buttonColors(Ink, Paper)) { Text(if (Lang.en) "Edit it" else "عدّل عليه") }
                }
            }
        }
    }
}
