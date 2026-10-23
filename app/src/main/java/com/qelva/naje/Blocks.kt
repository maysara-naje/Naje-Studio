package com.qelva.naje

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/** Sends a structured reply back into the thread (ask-form answers, quiz results). Provided by MessageView. */
val LocalReply = staticCompositionLocalOf<(String) -> Unit> { {} }

private fun L(ar: String, en: String) = if (Lang.en) en else ar

/** Fenced interactive blocks inside a reply. Returns false when the fence is not one of ours (render as code). */
@Composable fun NajeBlock(lang: String, body: String): Boolean {
    if (lang !in setOf("naje-form", "naje-quiz", "naje-cards")) return false
    val j = runCatching { JSONObject(body) }.getOrNull()
    if (j == null) {   // still streaming: a quiet placeholder instead of raw JSON
        Box(Modifier.fillMaxWidth().height(72.dp).field(18.dp).breathe(), contentAlignment = Alignment.Center) { Text(L("يجهّز…", "Preparing…"), color = Muted, fontSize = 12.sp) }
        return true }
    when (lang) {
        "naje-form" -> AskForm(j)
        "naje-quiz" -> QuizCard(j)
        "naje-cards" -> FlashCards(j)
        else -> return false
    }
    return true
}

/**
 * ask_user form (MASTER_PLAN §C): only the missing fields, each with a «ليش بسأل؟» hint, skippable.
 * Field types: text, number, date, chips (single), multi.
 */
@Composable fun AskForm(j: JSONObject, onAnswers: ((org.json.JSONObject) -> Unit)? = null) {
    val reply = LocalReply.current
    val fields = j.optJSONArray("fields") ?: return
    val vals = remember { mutableStateMapOf<String, String>() }
    var sent by rememberSaveable { mutableStateOf(false) }
    var why by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).tile(18.dp).padding(16.dp)) {
        val filled = (0 until fields.length()).count { i -> !vals[fields.optJSONObject(i)?.optString("id", "f$i").orEmpty()].isNullOrBlank() }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(j.optString("title", L("كم تفصيلة ناقصة", "A few details")), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f).semantics { heading() })
            Text(L("$filled من ${fields.length()}", "$filled of ${fields.length()}"), color = Muted, fontSize = 12.sp)
        }
        j.optString("subtitle").takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)) }
        for (i in 0 until fields.length()) { val f = fields.optJSONObject(i) ?: continue; val id = f.optString("id", "f$i")
            val label = f.optString("label"); val req = f.optBoolean("required")
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = Ink, fontSize = 13.sp)
                    if (req) Box(Modifier.padding(start = 6.dp).size(5.dp).clip(CircleShape).background(Ink.copy(alpha = .45f)))
                }
                f.optString("why").takeIf { it.isNotBlank() }?.let { w -> Text(L("ليش بسأل؟", "Why?"), color = Muted, fontSize = 11.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { why = if (why == w) null else w }.padding(6.dp, 2.dp)) } }
            f.optString("why").takeIf { it.isNotBlank() && why == it }?.let { Text(it, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)) }
            Spacer(Modifier.height(6.dp))
            val opts = f.optJSONArray("options")?.let { a -> List(a.length()) { a.optString(it) } }.orEmpty()
            when (f.optString("type", "text")) {
                "chips", "select", "multi" -> { val multi = f.optString("type") == "multi"; val cur = vals[id].orEmpty().split("، ").filter { it.isNotBlank() }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { opts.forEach { o -> val on = o in cur
                        Text(o, color = Ink, fontSize = 13.sp, modifier = Modifier.option(on, 12.dp).clickable(enabled = !sent) {
                            vals[id] = if (multi) (if (on) cur - o else cur + o).joinToString("، ") else if (on) "" else o }.padding(12.dp, 8.dp)) } } }
                else -> OutlinedTextField(vals[id].orEmpty(), { vals[id] = it }, Modifier.fillMaxWidth(), enabled = !sent, singleLine = f.optString("type") != "long",
                    placeholder = { Text(f.optString("placeholder", if (f.optString("type") == "date") L("مثلًا: ٢٠٢٢ – ٢٠٢٤", "e.g. 2022 – 2024") else ""), color = Muted, fontSize = 13.sp) },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = if (f.optString("type") == "number") androidx.compose.ui.text.input.KeyboardType.Number else androidx.compose.ui.text.input.KeyboardType.Text))
            } }
        val missing = (0 until fields.length()).mapNotNull { fields.optJSONObject(it) }.any { it.optBoolean("required") && vals[it.optString("id")].isNullOrBlank() }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (sent) Row(verticalAlignment = Alignment.CenterVertically) { DrawnCheck(true, Ink, 18.dp); Spacer(Modifier.width(6.dp)); Text(L("انبعتت الإجابات", "Answers sent"), color = Muted, fontSize = 13.sp) }
            else { Button({ sent = true
                    val answers = org.json.JSONObject(); for (i in 0 until fields.length()) { val f = fields.optJSONObject(i) ?: continue; val id = f.optString("id", "f$i"); val v = vals[id].orEmpty(); if (v.isNotBlank()) answers.put(id, v) }
                    if (onAnswers != null) onAnswers(answers)
                    else reply(buildString { append(j.optString("title")).append('\n')
                        for (i in 0 until fields.length()) { val f = fields.optJSONObject(i) ?: continue; val v = vals[f.optString("id", "f$i")].orEmpty(); if (v.isNotBlank()) append("• ").append(f.optString("label")).append(": ").append(v).append('\n') } }.trim()) },
                    enabled = !missing, colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper)) { Text(L("أرسل", "Send")) }
                Spacer(Modifier.width(8.dp))
                if (j.optBoolean("skippable", true)) TextButton({ sent = true; if (onAnswers != null) onAnswers(org.json.JSONObject()) else reply(L("تخطّيت الأسئلة، كمّل باللي عندك.", "Skipped — continue with what you have.")) }) { Text(L("تخطَّ", "Skip"), color = Muted) } }
        }
    }
}

/** Learn with NAJE quiz: one question at a time, the right answer explains itself, a score at the end. */
@Composable fun QuizCard(j: JSONObject) {
    val qs = j.optJSONArray("questions") ?: return; val reply = LocalReply.current; val view = rememberView()
    var i by rememberSaveable { mutableIntStateOf(0) }; var pick by rememberSaveable { mutableIntStateOf(-1) }; var score by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).tile(18.dp).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(j.optString("title", L("اختبر نفسك", "Quick quiz")), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f).semantics { heading() })
            Text("${minOf(i + 1, qs.length())}/${qs.length()}", color = Muted, fontSize = 12.sp) }
        LinearProgressIndicator({ (i + if (pick >= 0) 1 else 0).toFloat() / qs.length() }, Modifier.fillMaxWidth().padding(vertical = 10.dp).height(3.dp).clip(CircleShape), color = Accent, trackColor = Field, drawStopIndicator = {})
        if (i >= qs.length()) {
            Text(L("النتيجة: $score من ${qs.length()}", "Score: $score of ${qs.length()}"), color = Ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            TextButton({ reply(L("خلّصت الاختبار ($score/${qs.length()}). راجع معي الأسئلة اللي غلطت فيها.", "Finished the quiz ($score/${qs.length()}). Go over the ones I missed.")) }) { Text(L("راجع أخطائي", "Review my mistakes")) }
            return@Column }
        val q = qs.optJSONObject(i) ?: return@Column; val ans = q.optInt("answer", 0); val opts = q.optJSONArray("options")
        Text(q.optString("q"), color = Ink, fontSize = 15.sp, lineHeight = 22.sp)
        Spacer(Modifier.height(10.dp))
        for (k in 0 until (opts?.length() ?: 0)) { val right = k == ans; val chosen = k == pick
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).option(chosen || (pick >= 0 && right), 12.dp, accent = if (pick >= 0 && right) Accent else null).clickable(enabled = pick < 0) {
                pick = k; if (right) { score++; Haptic.confirm(view) } else Haptic.reject(view) }.padding(14.dp, 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(opts!!.optString(k), color = Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                if (pick >= 0 && right) DrawnCheck(true, Accent, 16.dp) } }
        if (pick >= 0) { q.optString("why").takeIf { it.isNotBlank() }?.let { Text(L("اشرح: ", "Why: ") + it, color = Muted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 8.dp)) }
            TextButton({ i++; pick = -1 }, Modifier.align(Alignment.End)) { Text(if (i + 1 < qs.length()) L("التالي", "Next") else L("النتيجة", "Result")) } }
    }
}

/** Flashcards: tap to flip (a real 3D turn, snapped when reduce-motion is on), swipe-free next/prev. */
@Composable fun FlashCards(j: JSONObject) {
    val cs = j.optJSONArray("cards") ?: return; if (cs.length() == 0) return
    var i by rememberSaveable { mutableIntStateOf(0) }; var back by remember(i) { mutableStateOf(false) }
    var known by rememberSaveable { mutableIntStateOf(0) }; var unknown by rememberSaveable { mutableIntStateOf(0) }
    val calm = reducedMotion()
    val rot by animateFloatAsState(if (back) 180f else 0f, if (calm) snap() else tween(280, easing = FastOutSlowInEasing), label = "flip")
    val c = cs.optJSONObject(i) ?: return
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 150.dp).graphicsLayer { rotationY = rot; cameraDistance = 14 * density }.tile(18.dp).clickable { back = !back }.padding(20.dp), contentAlignment = Alignment.Center) {
            Text(if (rot <= 90f) c.optString("front") else c.optString("back"), color = Ink, fontSize = if (rot <= 90f) 18.sp else 15.sp, lineHeight = 24.sp,
                fontWeight = if (rot <= 90f) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.graphicsLayer { rotationY = if (rot > 90f) 180f else 0f }) }
        // DETAILS #255 — عرفتها / ما عرفتها after the flip
        if (back) Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ known++; if (i < cs.length() - 1) { i++; back = false } else back = false }, Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text(L("عرفتها", "Knew it")) }
            OutlinedButton({ unknown++; if (i < cs.length() - 1) { i++; back = false } else back = false }, Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text(L("ما عرفتها", "Missed it")) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(j.optString("title") + if (known + unknown > 0) L(" · ✓$known · ✗$unknown", " · ✓$known · ✗$unknown") else "", color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            TextButton({ if (i > 0) { i--; back = false } }, enabled = i > 0) { Text(L("السابقة", "Prev")) }
            Text("${i + 1}/${cs.length()}", color = Muted, fontSize = 12.sp)
            TextButton({ if (i < cs.length() - 1) { i++; back = false } }, enabled = i < cs.length() - 1) { Text(L("التالية", "Next")) } }
    }
}

/** Review sheet for the interactive blocks (screenshots only). */
@Composable fun BlocksPreview() = Column(Modifier.fillMaxSize().background(Paper).verticalScrollCompat().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    AskForm(JSONObject("""{"title":"${L("كم تفصيلة ناقصة لسيرتك","A few details for your CV")}","subtitle":"${L("بس اللي ما لقيته بالملف","Only what wasn't in your file")}","fields":[
      {"id":"role","label":"${L("الوظيفة المستهدفة","Target role")}","type":"chips","options":["${L("مصمم منتجات","Product designer")}","${L("مهندس برمجيات","Software engineer")}","${L("مدير مشاريع","Project manager")}"],"required":true,"why":"${L("عشان أرتب الخبرات حسب الأهم للوظيفة","So I can order your experience for this role")}"},
      {"id":"dates","label":"${L("مدة العمل في Qelva","Dates at Qelva")}","type":"date","why":"${L("السِّيَر بدون تواريخ بتخسر نقاط ATS","CVs without dates lose ATS points")}"},
      {"id":"win","label":"${L("إنجاز بالأرقام","A win with numbers")}","type":"text","placeholder":"${L("مثلًا: قللت وقت التسليم ٣٠٪","e.g. cut delivery time 30%")}"}]}"""))
    QuizCard(JSONObject("""{"title":"${L("اختبر نفسك: التمثيل الضوئي","Quiz: photosynthesis")}","questions":[{"q":"${L("وين بصير التمثيل الضوئي في الخلية؟","Where does photosynthesis happen in the cell?")}","options":["${L("الميتوكوندريا","Mitochondria")}","${L("البلاستيدات الخضراء","Chloroplasts")}","${L("النواة","Nucleus")}"],"answer":1,"why":"${L("الكلوروفيل موجود في البلاستيدات الخضراء.","Chlorophyll lives in chloroplasts.")}"}]}"""))
    FlashCards(JSONObject("""{"title":"${L("بطاقات: الفصل ٣","Cards: chapter 3")}","cards":[{"front":"${L("ما هو الكلوروفيل؟","What is chlorophyll?")}","back":"${L("صبغة خضراء تمتص الضوء الأحمر والأزرق.","A green pigment that absorbs red and blue light.")}"},{"front":"CO₂","back":"${L("ثاني أكسيد الكربون","Carbon dioxide")}"}]}"""))
}

@Composable private fun Modifier.verticalScrollCompat() = this.then(Modifier.verticalScroll(rememberScrollState()))
