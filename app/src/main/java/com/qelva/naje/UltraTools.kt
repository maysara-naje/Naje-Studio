package com.qelva.naje

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/** Naje Imagine Ultra tools (owner t1450u), same actions as the website panel: POST /api/image/ultra. */
private fun Lx(ar: String, en: String) = if (Lang.en) en else ar

private data class UltraAct(val id: String, val ar: String, val en: String, val needsImage: Boolean, val needsPrompt: Boolean, val sizes: List<String>)
private val ULTRA_ACTS = listOf(
    UltraAct("transparent", "خلفية شفافة", "Transparent PNG", false, true, listOf("1K", "2K", "4K", "8K")),
    UltraAct("cutout", "قص العنصر", "Cut out", true, false, listOf("1K", "2K", "4K")),
    UltraAct("layers", "تفكيك لطبقات", "Layers", true, false, listOf("1K", "2K")),
    UltraAct("mask_edit", "تعديل بالفرشاة", "Brush edit", true, true, listOf("1K", "2K")),
    UltraAct("upscale", "رفع الدقة", "Upscale", true, false, listOf("2K", "4K", "8K")),
    UltraAct("svg", "SVG بطبقات", "Layered SVG", false, false, listOf("1K", "2K")),
    UltraAct("generate", "توليد 8K", "8K generate", false, true, listOf("8K", "4K", "2K", "1K")),
)

/** Shared request body builder for POST /api/image/ultra (reused by UltraToolsPanel and NajeRoute handoff). */
internal fun buildUltraImageBody(
    action: String,
    size: String,
    aspectRatio: String,
    prompt: String,
    images: JSONArray,
    thinking: String = "MEDIUM",
    search: Boolean = false,
): JSONObject = JSONObject()
    .put("action", action)
    .put("size", size)
    .put("aspectRatio", aspectRatio)
    .put("prompt", prompt)
    .put("images", images)
    .put("thinking", thinking)
    .apply { if (search) put("search", true) }

@Composable
fun UltraToolsEntry(aspect: String) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, Color(0x33888888), RoundedCornerShape(12.dp)).clickable { open = true }.padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(Lx("أدوات Ultra: شفاف · طبقات · قص · فرشاة · رفع دقة · 8K · SVG", "Ultra tools: transparent · layers · cut-out · brush · upscale · 8K · SVG"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
    if (open) Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.92f), shape = RoundedCornerShape(18.dp)) { UltraToolsPanel(aspect) { open = false } }
    }
}

private fun chip(sel: Boolean) = if (sel) Color(0xFF18181B) else Color.Transparent

@Composable
fun UltraToolsPanel(aspect: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var act by remember { mutableStateOf(ULTRA_ACTS[0]) }
    var size by remember { mutableStateOf("1K") }
    var thinking by remember { mutableStateOf("MEDIUM") }
    var search by remember { mutableStateOf(false) }
    var prompt by remember { mutableStateOf("") }
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var outs by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var cost by remember { mutableStateOf<Double?>(null) }
    var prices by remember { mutableStateOf<JSONObject?>(null) }
    val strokes = remember { mutableStateListOf<Pair<Offset, Float>>() }
    var brush by remember { mutableStateOf(36f) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(Unit) { runCatching { prices = JSONObject(Backend.getRaw("/api/image/ultra/prices")).optJSONObject("prices") } }
    LaunchedEffect(act) { if (size !in act.sizes) size = act.sizes.first() }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) scope.launch {
            bmp = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull() }
            strokes.clear()
        }
    }
    fun price(): String {
        val p = prices ?: return ""
        val v = when (act.id) {
            "transparent" -> p.optJSONObject("transparent")?.optDouble(size)
            "generate" -> p.optJSONObject("generate")?.optDouble(size)
            "cutout" -> p.optJSONObject("cutout")?.optDouble(size)
            "mask_edit" -> p.optJSONObject("maskEdit")?.optDouble(size)
            "upscale" -> p.optJSONObject("upscale")?.optDouble(size)
            "layers" -> p.optJSONObject("layers")?.optDouble("typical")
            else -> p.optJSONObject("svg")?.optDouble("typical")
        } ?: return ""
        if (v.isNaN()) return ""
        val te = p.optJSONObject("thinkingExtra")
        val extra = (if (act.id == "upscale" || act.id == "layers") 0.0 else (te?.optDouble(thinking, 0.0) ?: 0.0) - (te?.optDouble("MEDIUM", 0.0) ?: 0.0)) +
            (if (search && (act.id == "transparent" || act.id == "generate")) p.optDouble("search", 0.0) else 0.0)
        return String.format(java.util.Locale.US, "%.2f", v + extra)
    }
    fun pngData(b: Bitmap): String { val o = ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.PNG, 100, o); return "data:image/png;base64," + Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP) }
    fun maskData(b: Bitmap): String? {
        if (strokes.isEmpty() || viewSize.width == 0) return null
        val m = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(m); c.drawColor(android.graphics.Color.BLACK)
        val paint = android.graphics.Paint().apply { color = android.graphics.Color.WHITE; isAntiAlias = false }
        // Image is drawn with ContentScale.Fit inside viewSize: map view → image pixels.
        val scale = minOf(viewSize.width / b.width.toFloat(), viewSize.height / b.height.toFloat())
        val dx = (viewSize.width - b.width * scale) / 2f; val dy = (viewSize.height - b.height * scale) / 2f
        strokes.forEach { (o, r) -> c.drawCircle((o.x - dx) / scale, (o.y - dy) / scale, r / scale, paint) }
        return pngData(m)
    }
    fun run() {
        err = ""; outs = emptyList(); cost = null
        val b = bmp
        if (act.needsImage && b == null) { err = Lx("أرفق صورة أولاً.", "Attach an image first."); return }
        if (act.needsPrompt && prompt.isBlank()) { err = Lx("اكتب الوصف أولاً.", "Write a prompt first."); return }
        busy = true
        scope.launch {
            try {
                val imgs = JSONArray()
                var mask: String? = null
                if (b != null && (act.needsImage || act.id == "svg")) {
                    val base = if (act.id == "mask_edit") Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888).also { val c = android.graphics.Canvas(it); c.drawColor(android.graphics.Color.WHITE); c.drawBitmap(b, 0f, 0f, null) } else b
                    imgs.put(withContext(Dispatchers.Default) { pngData(base) })
                    if (act.id == "mask_edit") {
                        val m = withContext(Dispatchers.Default) { maskData(b) }
                        if (m == null) { err = Lx("لوّن المنطقة اللي بدك تعدّلها بالفرشاة.", "Paint the area to edit."); busy = false; return@launch }
                        mask = m
                    }
                }
                val body = buildUltraImageBody(act.id, size, aspect, prompt, imgs, thinking, search)
                if (mask != null) body.put("mask", mask)
                val j = Backend.send("/api/image/ultra", body, "POST")
                if (!j.optBoolean("success")) throw Exception(j.optString("error").ifBlank { Lx("تعذّر التنفيذ.", "Failed.") })
                val arr = j.optJSONArray("files") ?: JSONArray()
                outs = (0 until arr.length()).map { arr.getJSONObject(it) }
                cost = j.optDouble("cost").takeIf { !it.isNaN() }
            } catch (e: Exception) { err = e.message ?: Lx("تعذّر التنفيذ.", "Failed.") }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Lx("أدوات Naje Imagine Ultra", "Naje Imagine Ultra tools"), fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            val pr = price(); if (pr.isNotEmpty()) Text(Lx("≈ $pr نقطة", "≈ $pr pts"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = onClose) { Text(Lx("إغلاق", "Close")) }
        }
        ULTRA_ACTS.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { a ->
                    val sel = a.id == act.id
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(chip(sel)).border(1.dp, Color(0x33888888), RoundedCornerShape(10.dp)).clickable { act = a }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(if (Lang.en) a.en else a.ar, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (sel) Color.White else Color.Unspecified)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            act.sizes.forEach { s -> FilterChip(selected = size == s, onClick = { size = s }, label = { Text(s, fontSize = 11.sp) }) }
        }
        if (act.id != "upscale" && act.id != "layers") Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("MINIMAL" to Lx("تفكير سريع", "Quick"), "MEDIUM" to Lx("متوسط", "Think"), "HIGH" to Lx("عميق", "Deep")).forEach { (k, l) ->
                FilterChip(selected = thinking == k, onClick = { thinking = k }, label = { Text(l, fontSize = 11.sp) })
            }
            if (act.id == "transparent" || act.id == "generate") FilterChip(selected = search, onClick = { search = !search }, label = { Text(Lx("معلومات حديثة", "Live web"), fontSize = 11.sp) })
        }
        if (act.id != "upscale") OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth(), minLines = 2, textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
            placeholder = { Text(when (act.id) { "cutout" -> Lx("شو العنصر اللي بدك تقصه؟ (اختياري)", "Which object? (optional)"); "layers" -> Lx("سمّي العناصر بالترتيب (اختياري)", "Name objects back to front (optional)"); "mask_edit" -> Lx("شو بدك يصير بالمنطقة الملوّنة؟", "What should change in the painted area?"); else -> Lx("اكتب وصف الصورة…", "Describe the image…") }, fontSize = 12.sp) })
        if (act.needsImage || act.id == "svg") {
            OutlinedButton(onClick = { pick.launch("image/*") }) { Text(if (bmp == null) Lx("ارفع صورة", "Upload image") else Lx("غيّر الصورة", "Change image"), fontSize = 12.sp) }
            bmp?.let { b ->
                Box(Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(12.dp)).onSizeChanged { viewSize = it }) {
                    Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    if (act.id == "mask_edit") Canvas(Modifier.fillMaxSize().pointerInput(brush) {
                        detectDragGestures(onDragStart = { strokes.add(it to brush * density / 2f) }) { ch, _ -> strokes.add(ch.position to brush * density / 2f) }
                    }) { strokes.forEach { (o, r) -> drawCircle(Color.White.copy(alpha = 0.7f), r, o) } }
                }
                if (act.id == "mask_edit") Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Lx("الفرشاة", "Brush"), fontSize = 11.sp); Slider(brush, { brush = it }, valueRange = 4f..100f, modifier = Modifier.weight(1f))
                    TextButton(onClick = { strokes.clear() }) { Text(Lx("امسح", "Clear"), fontSize = 11.sp) }
                }
            }
        }
        if (act.id == "upscale" && size == "8K") Text(Lx("8K بتحتاج صورة 2K أو أكبر.", "8K needs a 2K or larger input."), fontSize = 10.sp, color = Color.Gray)
        if (err.isNotEmpty()) Text(err, fontSize = 12.sp, color = Color(0xFFDC2626))
        Button(onClick = { run() }, enabled = !busy, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            if (busy) { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)) }
            Text(if (busy) Lx("ناجي بيشتغل… (الطبقات و8K ممكن تاخد دقايق)", "Working… (layers and 8K can take minutes)") else Lx("نفّذ", "Run"), fontSize = 13.sp)
        }
        cost?.let { Text(Lx("الخصم الفعلي: $it نقطة", "Charged: $it pts"), fontSize = 11.sp) }
        outs.forEach { f ->
            val role = f.optString("role")
            val label = when (role) { "svg" -> "SVG"; "composite" -> Lx("المعاينة", "Preview"); "background" -> Lx("الخلفية", "Background"); "layer" -> Lx("طبقة ", "Layer ") + f.optInt("index"); else -> "PNG" }
            OutlinedButton(onClick = {
                val u = f.optString("url"); val abs = if (u.startsWith("http")) u else BuildConfig.API_BASE + u
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(abs)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }, modifier = Modifier.fillMaxWidth()) { Text(Lx("فتح / تنزيل: ", "Open / download: ") + label, fontSize = 12.sp) }
        }
    }
}
