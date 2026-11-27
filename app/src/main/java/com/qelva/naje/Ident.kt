package com.qelva.naje

import android.content.Context
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Native NajeIdent (pages/NajeIdent.tsx). Every rule — presets, templates, variations, the beat plan, practice hints,
 *  the "Naje understood" line and the final prompt — runs from the web's motionStudio.ts bundled in assets (CV.MOTION). */
private fun mo(ctx: Context, fn: String, vararg a: Any) = CvJs.obj(ctx, "MOTION.$fn", *a)
private fun moArr(ctx: Context, fn: String, vararg a: Any) = runCatching { CvJs.arr(ctx, "MOTION.$fn", *a) }.getOrDefault(JSONArray())
private fun moStr(ctx: Context, fn: String, vararg a: Any) = runCatching { CvJs.str(ctx, "MOTION.$fn", *a) }.getOrDefault("")
private fun moConst(ctx: Context, n: String) = runCatching { JSONArray(CvJs.const(ctx, "MOTION.$n")) }.getOrDefault(JSONArray())
private fun JSONArray.objs() = (0 until length()).map { getJSONObject(it) }
private fun JSONObject.nm() = if (Lang.en) optString("en", optString("nameEn", optString("ar", optString("name")))) else optString("ar", optString("name"))
private fun hex(s: String) = runCatching { Color(android.graphics.Color.parseColor(s)) }.getOrDefault(Color.Gray)

@OptIn(ExperimentalLayoutApi::class)
@Composable fun IdentStudio(preview: Boolean) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val prefs = remember { ctx.getSharedPreferences("naje", 0) }
    var d by remember { mutableStateOf(runCatching { if (!preview) prefs.getString("naje-motion-draft-v1", null)?.let { JSONObject(it) } else null }.getOrNull()
        ?: mo(ctx, "emptyDraft").apply { if (preview) put("brandName", if (Lang.en) "Ward Café" else "مقهى ورد").put("tagline", if (Lang.en) "Coffee with a rose" else "قهوة بعطر الورد").put("industry", "restaurant") }) }
    // DETAILS #128 — apply seed from Creatively "Use as Ident"
    LaunchedEffect(IdentSeed.url, IdentSeed.name) {
        val n = IdentSeed.name.trim(); val u = IdentSeed.url
        if (n.isNotEmpty() || u != null) {
            val next = JSONObject(d.toString())
            if (n.isNotEmpty()) next.put("brandName", n)
            u?.let { next.put("logoRef", it) }
            d = next; if (!preview) prefs.edit().putString("naje-motion-draft-v1", next.toString()).apply()
            IdentSeed.name = ""; IdentSeed.url = null
        }
    }
    fun set(n: JSONObject) { d = n; if (!preview) prefs.edit().putString("naje-motion-draft-v1", n.toString()).apply() }
    fun put(k: String, v: Any) = set(JSONObject(d.toString()).put(k, v))
    val slot = remember(d.toString()) { moStr(ctx, "resolveSlot", d.optString("kind"), d.optString("activePiece")) }
    val styles = remember { moConst(ctx, "STYLE_TEMPLATES").objs() }
    val plan = remember(d.toString()) { moArr(ctx, "computeMotionPlan", d, slot).objs() }
    val hints = remember(d.toString()) { moArr(ctx, "draftPracticeHints", d, slot).objs() }
    val understood = remember(d.toString()) { moStr(ctx, "najeUnderstood", d, slot) }
    var busy by remember { mutableStateOf(false) }; var status by remember { mutableStateOf<String?>(null) }; var err by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<List<String>>(emptyList()) }
    val logoPick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u -> u ?: return@rememberLauncherForActivityResult
        val bytes = ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } ?: return@rememberLauncherForActivityResult
        put("logo", "data:" + (ctx.contentResolver.getType(u) ?: "image/png") + ";base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)) }
    fun generate(src: JSONObject = d) {
        if (src.optString("brandName").isBlank()) { err = WebData.t(ctx, "surface.ident.needBrand"); return }
        err = null; busy = true; result = emptyList(); status = WebData.t(ctx, "motion.status.queued", tr(R.string.s_3c7255bc))
        scope.launch {
            if (preview) { busy = false; status = null; return@launch }
            val sl = moStr(ctx, "resolveSlot", src.optString("kind"), src.optString("activePiece"))
            val body = JSONObject().put("prompt", moStr(ctx, "composeMotionPrompt", src, sl)).put("duration", 10).put("aspectRatio", moStr(ctx, "apiAspect", src.optString("aspect")))
                .put("resolution", src.optString("resolution", "720p")).put("model", "omni-1.1").put("surface", "motion").put("productName", src.optString("brandName").trim())
            src.optString("logo").takeIf { it.startsWith("data:") }?.let { body.put("productImageBase64", it.substringAfter("base64,")) }
            runCatching { val j = Backend.call("/api/naje-ad/generate", body); val jid = j.optString("jobId").ifBlank { throw ApiError(j.optString("error").ifBlank { tr(R.string.s_1e6d2e6b) }) }
                var pct = 0
                val done = Backend.pollJob(jid, false) { p -> status = p.toIntOrNull()?.let { n -> pct = n; moStr(ctx, "directorStepForProgress", n).ifBlank { p } } ?: p }
                result = extractGeneratedMedia(done, "video")
                MediaLibrary.saveAll(ctx, result, prompt = src.optString("brandName").trim(), source = "ident")
                result.forEach { Local.addFile(ctx, it, "Naje Ident") } }.onFailure { err = it.message }
            busy = false; status = null }
    }

    val sc = rememberScrollState(); if (preview && PreviewFlags.sub == "plan") LaunchedEffect(Unit) { sc.scrollTo(1900) }
    Column(Modifier.fillMaxSize().verticalScroll(sc).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. What are we making
        Label(tr(R.string.id_kind))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { moConst(ctx, "KIND_OPTIONS").objs().forEach { k -> FilterChip(d.optString("kind") == k.optString("id"), { set(mo(ctx, "applyHeroPreset", d, k.optString("id"))) }, { Text(if (Lang.en) k.optString("en") else k.optString("ar")) }) }
            moConst(ctx, "HERO_PRESETS").objs().forEach { h -> AssistChip({ set(mo(ctx, "applyHeroPreset", d, h.optString("id"))) }, { Text(if (Lang.en) h.optString("en") else h.optString("ar")) }, leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(16.dp)) }) } }
        // 2. Brand
        Label(tr(R.string.id_brand))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)).background(hex(d.optString("bgColor"))).border(1.dp, Line, RoundedCornerShape(14.dp)).clickable { logoPick.launch("image/*") }, contentAlignment = Alignment.Center) {
                val logo = remember(d.optString("logo")) { d.optString("logo").takeIf { it.startsWith("data:") }?.let { Headshot.decode(it) } }
                if (logo != null) androidx.compose.foundation.Image(logo.asImageBitmap(), null, Modifier.fillMaxSize().padding(8.dp))
                else Icon(Icons.Outlined.AddPhotoAlternate, tr(R.string.id_logo), tint = hex(d.optString("textColor"))) }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                OutlinedTextField(d.optString("brandName"), { put("brandName", it) }, Modifier.fillMaxWidth(), label = { Text(tr(R.string.s_e96f4041)) }, singleLine = true, shape = RoundedCornerShape(12.dp))
                OutlinedTextField(d.optString("tagline"), { put("tagline", it) }, Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text(tr(R.string.id_tagline)) }, singleLine = true, shape = RoundedCornerShape(12.dp)) } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("primary", "secondary", "accent", "bgColor").forEach { k -> Box(Modifier.size(26.dp).clip(CircleShape).background(hex(d.optString(k))).border(1.dp, Line, CircleShape)) }
            Text("\u2066" + d.optString("primary") + "  " + d.optString("secondary") + "\u2069", color = Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f), maxLines = 1)
            TextButton({ set(JSONObject(d.toString()).also { n -> mo(ctx, "autoBrandPatch", d).let { p -> p.keys().forEach { k -> n.put(k, p.get(k)) } } }) }) { Text(tr(R.string.id_auto)) } }
        // Web BrandKit: palette presets, harmonise from primary, website, brand lock.
        val pals = remember { moConst(ctx, "COLOR_PALETTES") }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0 until pals.length()) { val pj = pals.getJSONObject(i); val on = d.optString("primary").equals(pj.optString("primary"), true) && d.optString("bgColor").equals(pj.optString("bgColor"), true)
                FilterChip(on, { set(JSONObject(d.toString()).apply { listOf("primary", "secondary", "accent", "bgColor", "textColor").forEach { k -> put(k, pj.optString(k)) } }) }, { Text(pj.optString("ar")) },
                    leadingIcon = { Row { listOf("primary", "accent").forEach { k -> Box(Modifier.size(10.dp).clip(CircleShape).background(hex(pj.optString(k)))) } } }) } }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton({ set(JSONObject(d.toString()).also { n -> mo(ctx, "generatePaletteFromPrimary", d.optString("primary")).let { p -> p.keys().forEach { k -> n.put(k, p.get(k)) } } }) }) { Text(tr(R.string.id_harmonise)) }
            Spacer(Modifier.weight(1f)); Text(tr(R.string.id_lock), color = Ink, fontSize = 13.sp); Switch(d.optBoolean("brandLock", true), { put("brandLock", it) }, Modifier.padding(start = 8.dp)) }
        CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
            OutlinedTextField(d.optString("website"), { put("website", it) }, Modifier.fillMaxWidth(), placeholder = { Text("yoursite.com") }, singleLine = true, shape = RoundedCornerShape(12.dp)) }
        TextButton({ set(mo(ctx, "emptyDraft")) }) { Text(tr(R.string.id_new)) }
        // 3. Look
        Label(tr(R.string.id_style))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) { styles.forEach { st -> val on = d.optString("styleId") == st.optString("id")
            val g = st.optJSONArray("gradient"); val c0 = hex(g?.optString(0) ?: "#222"); val c1 = hex(g?.optString(1) ?: "#888")
            Column(Modifier.width(132.dp).clip(RoundedCornerShape(14.dp)).border(if (on) 2.dp else 1.dp, if (on) Ink else Line, RoundedCornerShape(14.dp)).clickable { set(mo(ctx, "applyTemplate", d, st.optString("id"))) }) {
                // Two flat colour fields (no gradient): the template's ground and its accent.
                Row(Modifier.fillMaxWidth().height(46.dp)) { Box(Modifier.weight(3f).fillMaxHeight().background(c0)); Box(Modifier.weight(1f).fillMaxHeight().background(c1)) }
                Column(Modifier.padding(10.dp)) { Text(if (Lang.en) st.optString("nameEn") else st.optString("name"), fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 14.sp)
                    Text(st.optString("hint"), color = Muted, fontSize = 11.sp, maxLines = 2, lineHeight = 15.sp) } } } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("16:9", "9:16", "1:1").forEach { a -> FilterChip(d.optString("aspect") == a, { put("aspect", a) }, { Text(a) }) }
            listOf("720p", "1080p").forEach { r -> FilterChip(d.optString("resolution") == r, { put("resolution", r) }, { Text(r) }) }
            AssistChip({ set(mo(ctx, "surpriseDirection", d)) }, { Text(tr(R.string.id_surprise)) }, leadingIcon = { Icon(Icons.Outlined.Shuffle, null, Modifier.size(16.dp)) }) }
        // 4. What Naje understood + the beat sheet
        if (understood.isNotBlank()) Text(understood, color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Raised).padding(14.dp))
        if (plan.isNotEmpty()) { Label(tr(R.string.id_plan)); val total = plan.maxOf { it.optDouble("to", 0.0) }.coerceAtLeast(1.0)
            Row(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))) { plan.forEachIndexed { i, b -> Box(Modifier.weight(((b.optDouble("to") - b.optDouble("from")) / total).toFloat().coerceAtLeast(.02f)).fillMaxHeight().padding(end = 2.dp).background(if (i % 2 == 0) Ink else Muted)) } }
            plan.forEach { b -> Row(Modifier.padding(top = 4.dp)) {
                Text("%.1f–%.1fs".format(b.optDouble("from"), b.optDouble("to")), color = Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(78.dp))
                Column { Text(b.optString("title"), fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 14.sp); Text(b.optString("body"), color = Muted, fontSize = 12.sp, lineHeight = 17.sp) } } } }
        hints.forEach { h -> Row(verticalAlignment = Alignment.Top) { Icon(if (h.optString("level") == "warn") Icons.Outlined.ErrorOutline else Icons.Outlined.Info, null, Modifier.size(16.dp).padding(top = 2.dp), tint = Muted)
            Text(if (Lang.en) h.optString("en").ifBlank { h.optString("ar") } else h.optString("ar"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp)) } }
        // 5. Make it
        err?.let { Row(verticalAlignment = Alignment.CenterVertically) { Text(it, Modifier.weight(1f), color = MaterialTheme.colorScheme.error, fontSize = 13.sp); TextButton({ err = null; generate() }) { Text(tr(R.string.id_retry)) } } }
        Button({ generate() }, Modifier.fillMaxWidth().height(52.dp), enabled = !busy, shape = RoundedCornerShape(16.dp)) { if (busy) NajeThinking(20.dp) else Text(tr(R.string.id_make), fontWeight = FontWeight.SemiBold) }
        status?.let { Text(it, color = Muted, fontSize = 13.sp) }
        if (!busy) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            moConst(ctx, "VARIATIONS").objs().forEach { v -> OutlinedButton({ val n = mo(ctx, "applyVariation", d, v.optString("id")); set(n); generate(n) }, shape = RoundedCornerShape(12.dp)) { Text(if (Lang.en) v.optString("en") else v.optString("ar")) } } }
        var safe by remember { mutableStateOf(false) }
        if (result.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
            FilterChip(safe, { safe = !safe }, { Text(tr(R.string.id_safe)) }); Spacer(Modifier.width(8.dp))
            TextButton({ generate() }, enabled = !busy) { Text(tr(R.string.id_again)) } }
        // Web najeMotion/Monitor: safe-area guide (10% inset, where platform UI covers the frame).
        result.forEach { u -> Box { MediaItem(u); if (safe) Box(Modifier.matchParentSize().padding(horizontal = 24.dp, vertical = 28.dp).border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = .7f), RoundedCornerShape(4.dp))) } }
        Text(moStr(ctx, "designExplanation", d, slot), color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable private fun Label(t: String) = Text(t, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
