package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Owner 12/07: «من أجلك» (For You) — exact port of naje-qv src/components/creatively/ForYouStudioPanel.tsx and
 * src/lib/forYouTemplates.ts (data exported verbatim to assets/for_you_templates.json: 8 categories, 50 templates).
 * Replaces the old «رسمة» card + drawing pad in the Creative / Brand Studio grid.
 */
data class ForYouOption(val value: String, val labelAr: String, val labelEn: String)
data class ForYouField(val id: String, val labelAr: String, val labelEn: String, val type: String, val placeholderAr: String, val placeholderEn: String, val options: List<ForYouOption>)
data class ForYouTemplate(val id: String, val category: String, val nameAr: String, val nameEn: String, val defaultAspectRatio: String, val designBriefEn: String, val fields: List<ForYouField>)
data class ForYouCategory(val id: String, val labelAr: String, val labelEn: String)

object ForYouData {
    @Volatile private var cache: Pair<List<ForYouCategory>, List<ForYouTemplate>>? = null
    fun load(ctx: Context): Pair<List<ForYouCategory>, List<ForYouTemplate>> {
        cache?.let { return it }
        val j = runCatching { JSONObject(ctx.assets.open("for_you_templates.json").bufferedReader().use { it.readText() }) }.getOrNull()
            ?: return emptyList<ForYouCategory>() to emptyList()
        fun JSONObject.s(k: String) = optString(k).takeIf { it != "null" }.orEmpty()
        val cats = j.optJSONArray("categories")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { ForYouCategory(it.s("id"), it.s("labelAr"), it.s("labelEn")) } }.orEmpty()
        val tpls = j.optJSONArray("templates")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { t ->
            val fields = t.optJSONArray("fields")?.let { fa -> (0 until fa.length()).mapNotNull { fa.optJSONObject(it) }.map { f ->
                val opts = f.optJSONArray("options")?.let { oa -> (0 until oa.length()).mapNotNull { oa.optJSONObject(it) }.map { o -> ForYouOption(o.s("value"), o.s("labelAr"), o.s("labelEn")) } }.orEmpty()
                ForYouField(f.s("id"), f.s("labelAr"), f.s("labelEn"), f.s("type").ifBlank { "text" },
                    f.s("placeholderAr").ifBlank { f.s("exampleAr") }, f.s("placeholderEn").ifBlank { f.s("exampleEn") }, opts)
            } }.orEmpty()
            ForYouTemplate(t.s("id"), t.s("category"), t.s("nameAr"), t.s("nameEn"), t.s("defaultAspectRatio").ifBlank { "1:1" }, t.s("designBriefEn"), fields)
        } }.orEmpty()
        return (cats to tpls).also { cache = it }
    }
}

/** buildForYouPrompt() from forYouTemplates.ts, line for line. */
fun buildForYouPrompt(template: ForYouTemplate, values: Map<String, String>, en: Boolean): String {
    val lines = mutableListOf<String>()
    lines += "DESIGN TYPE: ${template.nameEn} (${template.nameAr})"
    lines += "ART DIRECTION BASELINE: ${template.designBriefEn}"
    lines += ""
    lines += "EXACT CONTENT & FIELDS PROVIDED BY THE USER (MUST INCLUDE EVERY SINGLE FILLED FIELD ACCURATELY IN ITS ORIGINAL LANGUAGE — ZERO OMISSIONS, ZERO TYPOS):"
    for (field in template.fields) {
        val raw = values[field.id].orEmpty().trim()
        if (raw.isEmpty()) continue
        var display = raw
        if (field.type == "select" && field.options.isNotEmpty()) {
            field.options.firstOrNull { it.value == raw || it.labelAr == raw || it.labelEn == raw }?.let { display = "${it.labelEn} (${it.labelAr})" }
        }
        val label = if (!en) "${field.labelAr} (${field.labelEn})" else field.labelEn
        lines += "- $label: $display"
    }
    return lines.joinToString("\n")
}

private object FyC {
    val z50 = Color(0xFFFAFAFA); val z200 = Color(0xFFE4E4E7); val z300 = Color(0xFFD4D4D8); val z400 = Color(0xFFA1A1AA); val z500 = Color(0xFF71717A)
    val z600 = Color(0xFF52525B); val z700 = Color(0xFF3F3F46); val z800 = Color(0xFF27272A); val z900 = Color(0xFF18181B); val z950 = Color(0xFF09090B)
}

/** Pill used by both strips: shrink-0 px-3.5 py-2 rounded-xl text-xs font-semibold; active zinc-900 / white, idle zinc-50 / zinc-900 + border zinc-200/90 / zinc-800. */
@Composable private fun FyPill(label: String, active: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val dark = IsDark
    val shape = RoundedCornerShape(12.dp)
    Text(label,
        Modifier.alpha(if (enabled) 1f else .5f).clip(shape)
            .background(if (active) (if (dark) Color.White else FyC.z900) else (if (dark) FyC.z900 else FyC.z50))
            .border(1.dp, if (active) (if (dark) Color.White else FyC.z900) else (if (dark) FyC.z800 else FyC.z200.copy(alpha = .9f)), shape)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        color = if (active) (if (dark) FyC.z950 else Color.White) else (if (dark) FyC.z300 else FyC.z700),
        fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
}

/** ForYouSelectorStrip: «اختر نوع التصميم» header with ‹ › scroll buttons, category strip, template strip. */
@Composable
fun ForYouSelectorStrip(activeCategory: String, onSelectCategory: (String) -> Unit, selectedTemplateId: String?, onSelectTemplate: (ForYouTemplate) -> Unit, disabled: Boolean = false) {
    val ctx = LocalContext.current
    val (cats, tpls) = remember { ForYouData.load(ctx) }
    val dark = IsDark
    val visible = remember(activeCategory, tpls) { tpls.filter { it.category == activeCategory } }
    LaunchedEffect(selectedTemplateId, visible) { if (selectedTemplateId == null && visible.isNotEmpty()) onSelectTemplate(visible[0]) }
    val active = visible.firstOrNull { it.id == selectedTemplateId } ?: visible.firstOrNull()
    val catScroll = rememberScrollState(); val tplScroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val stepPx = with(androidx.compose.ui.platform.LocalDensity.current) { 280.dp.toPx() }
    Column(Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.FavoriteBorder, null, Modifier.size(16.dp), tint = if (dark) FyC.z400 else FyC.z500)
                Text(if (Lang.en) "Choose Design Type" else "اختر نوع التصميم", color = if (dark) Color(0xFFF4F4F5) else FyC.z900, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(-1, 1).forEach { dir ->
                    val shape = RoundedCornerShape(8.dp)
                    Box(Modifier.size(28.dp).clip(shape).background(if (dark) FyC.z900 else FyC.z50).border(1.dp, if (dark) FyC.z800 else FyC.z200.copy(alpha = .9f), shape)
                        .clickable { scope.launch { tplScroll.animateScrollTo((tplScroll.value + dir * stepPx).toInt().coerceIn(0, tplScroll.maxValue)) } },
                        contentAlignment = Alignment.Center) {
                        // Compose scroll follows layout direction, so «السابق» is always the start-pointing chevron.
                        Icon(if ((dir < 0) != Lang.en) LuChevronRight else LuChevronLeft, if (dir < 0) (if (Lang.en) "Previous" else "السابق") else (if (Lang.en) "Next" else "التالي"),
                            Modifier.size(14.dp), tint = if (dark) FyC.z300 else FyC.z600)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(catScroll).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cats.forEach { c ->
                FyPill(if (Lang.en) c.labelEn else c.labelAr, activeCategory == c.id, !disabled) {
                    onSelectCategory(c.id)
                    tpls.firstOrNull { it.category == c.id }?.let(onSelectTemplate)
                    scope.launch { tplScroll.animateScrollTo(0) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(tplScroll).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            visible.forEach { t -> FyPill(if (Lang.en) t.nameEn else t.nameAr, active?.id == t.id, !disabled) { onSelectTemplate(t) } }
        }
    }
}

/** ForYouFieldsForm: template name h3 + one card per field (text / textarea / select chips). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ForYouFieldsForm(selectedTemplateId: String?, values: Map<String, String>, onChangeValue: (String, String) -> Unit, disabled: Boolean = false) {
    val ctx = LocalContext.current
    val (_, tpls) = remember { ForYouData.load(ctx) }
    val tpl = tpls.firstOrNull { it.id == selectedTemplateId } ?: tpls.firstOrNull() ?: return
    val dark = IsDark
    Column(Modifier.fillMaxWidth()) {
        Text(if (Lang.en) tpl.nameEn else tpl.nameAr, Modifier.padding(bottom = 12.dp), color = if (dark) Color(0xFFF4F4F5) else FyC.z900, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Column(Modifier.creativeFadeInUp(key = "fy-${tpl.id}"), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            tpl.fields.forEach { f ->
                val v = values[f.id].orEmpty()
                val card = RoundedCornerShape(16.dp)
                // bg-zinc-50 dark:bg-zinc-900/60 border zinc-200/80 / zinc-800/80 p-5 rounded-2xl shadow-xs
                Column(Modifier.fillMaxWidth().shadow(1.dp, card, clip = false, ambientColor = Color(0x0D000000), spotColor = Color(0x0D000000)).clip(card)
                    .background(if (dark) FyC.z900.copy(alpha = .6f) else FyC.z50).border(1.dp, if (dark) FyC.z800.copy(alpha = .8f) else FyC.z200.copy(alpha = .8f), card).padding(20.dp)) {
                    Text(if (Lang.en) f.labelEn else f.labelAr, Modifier.padding(bottom = 10.dp), color = if (dark) Color(0xFFF4F4F5) else FyC.z950, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    when (f.type) {
                        "select" -> FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            f.options.forEach { o ->
                                val on = v == o.value || v == o.labelAr || v == o.labelEn
                                val sh = RoundedCornerShape(12.dp)
                                Row(Modifier.alpha(if (disabled) .5f else 1f).clip(sh)
                                    .background(if (on) (if (dark) Color.White else FyC.z900) else (if (dark) FyC.z900.copy(alpha = .8f) else Color.White))
                                    .border(1.dp, if (on) (if (dark) Color.White else FyC.z900) else (if (dark) FyC.z800 else FyC.z200.copy(alpha = .9f)), sh)
                                    .clickable(enabled = !disabled) { onChangeValue(f.id, o.value) }.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val fg = if (on) (if (dark) FyC.z950 else Color.White) else (if (dark) FyC.z300 else FyC.z700)
                                    if (on) Icon(LuCheck, null, Modifier.size(14.dp), tint = fg)
                                    Text(if (Lang.en) o.labelEn else o.labelAr, color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        else -> {
                            val multi = f.type == "textarea"
                            val sh = RoundedCornerShape(12.dp)
                            var focused by remember { mutableStateOf(false) }
                            BasicTextField(v, { onChangeValue(f.id, it) }, enabled = !disabled, singleLine = !multi,
                                textStyle = TextStyle(color = if (dark) Color.White else FyC.z900, fontSize = 14.sp),
                                cursorBrush = SolidColor(if (dark) Color.White else FyC.z900),
                                modifier = Modifier.fillMaxWidth().then(if (multi) Modifier.height(96.dp) else Modifier)
                                    .onFocusChangedCompat { focused = it }
                                    .clip(sh).background(if (dark) FyC.z900 else Color.White)
                                    .border(1.dp, if (focused) (if (dark) FyC.z600 else FyC.z400) else (if (dark) FyC.z800 else FyC.z200), sh),
                                decorationBox = { inner ->
                                    Box(Modifier.padding(14.dp)) {
                                        val ph = if (Lang.en) f.placeholderEn else f.placeholderAr
                                        if (v.isEmpty() && ph.isNotBlank()) Text(ph, color = if (dark) FyC.z500 else FyC.z400, fontSize = 14.sp)
                                        inner()
                                    }
                                })
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.onFocusChangedCompat(on: (Boolean) -> Unit): Modifier =
    this.onFocusChanged { on(it.isFocused) }
