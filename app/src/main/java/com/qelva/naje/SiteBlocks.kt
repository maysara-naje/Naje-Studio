package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/*
 * The website's reply environment (Chat.tsx + NajeRichResponseBlocks / NajeAssessmentBlock /
 * NajeInteractivePollBlock / NajeClarificationCard), drawn the app's way: white tiles, ink text.
 * Fences: naje-assessment (the «حلّل شخصيتي» test), naje-poll, naje-steps, naje-architecture,
 * naje-decisions, naje-clarify, naje-canvas. Answers go back into the thread like the site does.
 */
val SITE_FENCES = setOf("naje-assessment", "assessment", "interactive-assessment", "naje-poll", "poll", "naje-choice",
    "naje-steps", "visual-steps", "naje-architecture", "architecture", "naje-decisions", "decisions", "naje-clarify", "clarification", "naje-canvas", "prompt-doc") + MORE_FENCES

private fun L(ar: String, en: String) = if (Lang.en) en else ar

/** Returns true when [lang] is one of the site's fences and it was drawn. */
@Composable fun SiteBlock(lang: String, body: String): Boolean {
    if (lang !in SITE_FENCES) return false
    when (lang) {
        "naje-assessment", "assessment", "interactive-assessment" -> {
            val j = runCatching { JSONObject(body) }.getOrNull() ?: return Preparing()
            AssessmentCard(j)
        }
        "naje-poll", "poll", "naje-choice" -> {
            val j = runCatching { JSONObject(body) }.getOrNull() ?: return Preparing()
            PollCard(j)
        }
        "naje-steps", "visual-steps" -> parseRows(body, L("الخطوات", "Steps")).let { (h, rows) -> if (rows.isEmpty()) return false; StepsCard(h, rows) }
        "naje-architecture", "architecture" -> parseRows(body, L("معمارية النظام المقترحة", "Proposed architecture")).let { (h, rows) -> if (rows.size < 2) return false; ArchitectureCard(h, rows) }
        "naje-decisions", "decisions" -> parseRows(body, L("قرارات هندسية مهمة قبل الإطلاق", "Key decisions before launch")).let { (h, rows) -> if (rows.isEmpty()) return false; DecisionsCard(h, rows) }
        "naje-clarify", "clarification" -> { val qs = parseClarify(body); if (qs.isEmpty()) return false; ClarifyCard(qs) }
        "naje-canvas", "prompt-doc" -> CanvasCard(body)
        else -> { val j = runCatching { JSONObject(body) }.getOrNull() ?: return Preparing(); NajeMoreBlock(lang, j) }
    }
    return true
}

@Composable private fun Preparing(): Boolean {
    Box(Modifier.fillMaxWidth().height(72.dp).field(18.dp), contentAlignment = Alignment.Center) { Text(L("يجهّز…", "Preparing…"), color = Muted, fontSize = 12.sp) }
    return true
}

/** «عنوان: …» heading + «title | body» rows (site parser). JSON {heading, items|nodes} also accepted. */
private fun parseRows(raw: String, fallback: String): Pair<String, List<Pair<String, String>>> {
    val t = raw.trim()
    if (t.startsWith("{")) runCatching {
        val j = JSONObject(t); val a = j.optJSONArray("items") ?: j.optJSONArray("nodes") ?: j.optJSONArray("steps")
        if (a != null) return (j.optString("heading").ifBlank { j.optString("title").ifBlank { fallback } }) to List(a.length()) { i ->
            val o = a.optJSONObject(i); (o?.optString("title").orEmpty()) to (o?.optString("body")?.ifBlank { o.optString("subtitle").ifBlank { o.optString("text") } }.orEmpty()) }.filter { it.first.isNotBlank() }
    }
    var heading = fallback; val rows = mutableListOf<Pair<String, String>>()
    t.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
        if (line.startsWith("#") || line.startsWith("عنوان:") || line.lowercase().startsWith("title:")) { heading = line.replace(Regex("^(#+|عنوان:|title:)\\s*", RegexOption.IGNORE_CASE), "").trim(); return@forEach }
        val parts = line.split("|").map { it.trim() }
        if (parts.size >= 2) rows += parts[0].replace(Regex("^[-*•\\d.)]+\\s*"), "") to parts.drop(1).joinToString(" ")
    }
    return heading to rows
}

internal data class ClarifyQ(val n: Int, val q: String, val options: List<String>)
internal fun parseClarify(raw: String): List<ClarifyQ> {
    val out = mutableListOf<ClarifyQ>(); var n = 0; var q = ""; var opts = mutableListOf<String>()
    fun flush() { if (q.isNotBlank() && opts.size >= 2) out += ClarifyQ(n, q, opts.toList()) }
    raw.lines().map { it.trim() }.forEach { l ->
        val qm = Regex("^(?:###?\\s*)?(\\d+)[.\\-)]\\s+(.+)$").find(l)
        if (qm != null) { flush(); n = qm.groupValues[1].toIntOrNull() ?: (out.size + 1); q = qm.groupValues[2].replace("**", "").trim(); opts = mutableListOf(); return@forEach }
        Regex("^[-*•]\\s+(.+)$").find(l)?.let { if (q.isNotBlank()) opts += it.groupValues[1].replace("**", "").trim() }
    }
    flush(); return out
}

@Composable private fun CardHead(title: String, badge: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f).semantics { heading() })
        badge?.takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, fontSize = 11.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).border(1.dp, Line, RoundedCornerShape(8.dp)).padding(8.dp, 3.dp)) }
    }
}

@Composable private fun NumberDot(n: Int) = Box(Modifier.size(24.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) {
    Text("$n", color = Paper, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }

@Composable private fun StepsCard(heading: String, rows: List<Pair<String, String>>) =
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).chatCard(18.dp).padding(16.dp)) {
        CardHead(heading)
        rows.forEachIndexed { i, (t, b) ->
            Spacer(Modifier.height(12.dp))
            Row { NumberDot(i + 1); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) { Text(t, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium); if (b.isNotBlank()) Text(b, color = Muted, fontSize = 13.sp, lineHeight = 20.sp) } }
        }
    }

@Composable private fun ArchitectureCard(heading: String, rows: List<Pair<String, String>>) =
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).chatCard(18.dp).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CardHead(heading)
        rows.forEachIndexed { i, (t, b) ->
            Spacer(Modifier.height(10.dp))
            Column(Modifier.fillMaxWidth().field(14.dp).padding(12.dp)) {
                Text(t, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold); if (b.isNotBlank()) Text(b, color = Muted, fontSize = 12.sp, lineHeight = 18.sp) }
            if (i < rows.lastIndex) Box(Modifier.padding(top = 10.dp).width(1.5.dp).height(16.dp).background(Line))
        }
    }

@Composable private fun DecisionsCard(heading: String, rows: List<Pair<String, String>>) =
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).chatCard(18.dp).padding(16.dp)) {
        CardHead(heading)
        rows.forEach { (t, b) ->
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Top) { Box(Modifier.padding(top = 7.dp).size(6.dp).clip(CircleShape).background(Ink)); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) { Text(t, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium); if (b.isNotBlank()) Text(b, color = Muted, fontSize = 13.sp, lineHeight = 20.sp) } }
        }
    }

@Composable private fun CanvasCard(raw: String) {
    val lines = raw.trim().lines()
    var title: String? = null; var sub: String? = null; var start = 0
    if (lines.firstOrNull()?.startsWith("# ") == true) { title = lines[0].removePrefix("# ").trim(); start = 1
        if (lines.getOrNull(1)?.startsWith("## ") == true) { sub = lines[1].removePrefix("## ").trim(); start = 2 } }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).chatCard(18.dp).padding(16.dp)) {
        title?.let { CardHead(it) }; sub?.let { Text(it, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp)) }
        Spacer(Modifier.height(8.dp))
        Text(lines.drop(start).joinToString("\n").trim(), color = Ink, fontSize = 13.sp, lineHeight = 21.sp)
    }
}

@Composable private fun PollCard(j: JSONObject) {
    val reply = LocalReply.current
    val opts = j.optJSONArray("options")?.let { a -> List(a.length()) { a.optString(it) } }.orEmpty().filter { it.isNotBlank() }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).chatCard(18.dp).padding(16.dp)) {
        CardHead(j.optString("question", L("اختر للمتابعة", "Pick one to continue")))
        opts.forEach { o -> val on = chosen == o
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().option(on, 12.dp).clickable(enabled = chosen == null) { chosen = o; reply(o) }.padding(12.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(o, color = Ink, fontSize = 14.sp, modifier = Modifier.weight(1f)); if (on) DrawnCheck(true, Ink, 16.dp) }
        }
    }
}

@Composable private fun ClarifyCard(qs: List<ClarifyQ>) {
    val reply = LocalReply.current
    val pick = remember { mutableStateMapOf<Int, String>().apply { qs.forEach { put(it.n, it.options.first()) } } }
    var sent by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).chatCard(18.dp).padding(16.dp)) {
        CardHead(L("خليني أحدد لك التنفيذ المناسب", "Let me pin down the right build"))
        qs.forEach { q ->
            Spacer(Modifier.height(12.dp)); Text("${q.n}. ${q.q}", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium); Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { q.options.forEach { o ->
                Text(o, color = Ink, fontSize = 13.sp, modifier = Modifier.option(pick[q.n] == o, 12.dp).clickable(enabled = !sent) { pick[q.n] = o }.padding(12.dp, 8.dp)) } }
        }
        Spacer(Modifier.height(14.dp))
        if (sent) Row(verticalAlignment = Alignment.CenterVertically) { DrawnCheck(true, Ink, 18.dp); Spacer(Modifier.width(6.dp)); Text(L("انبعت", "Sent"), color = Muted, fontSize = 13.sp) }
        else Button({ sent = true
            reply(L("جهّز خطة التنفيذ: ", "Prepare the implementation plan: ") + qs.joinToString(L("، ", "; ")) { "${it.q}: ${pick[it.n]}" }) },
            colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper)) { Text(L("جهّز خطة التنفيذ لناجي", "Prepare the plan")) }
    }
}

/** «حلّل شخصيتي»: one question at a time (scenario, starter tags, free answer), then all answers go back for the analysis. */
@Composable private fun AssessmentCard(j: JSONObject) {
    val reply = LocalReply.current
    val arr = j.optJSONArray("questions") ?: return
    val qs = List(arr.length()) { arr.optJSONObject(it) ?: JSONObject() }
    if (qs.isEmpty()) return
    val title = j.optString("title", L("ما وراء الشخصية", "Beyond the persona"))
    val answers = remember { mutableStateMapOf<Int, String>() }
    var idx by rememberSaveable { mutableIntStateOf(0) }
    var sent by rememberSaveable { mutableStateOf(false) }
    val q = qs[idx.coerceIn(0, qs.lastIndex)]
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).chatCard(18.dp).padding(16.dp)) {
        CardHead(title, j.optString("badge"))
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(progress = { answers.count { it.value.isNotBlank() } / qs.size.toFloat() }, Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)), color = Ink, trackColor = Line)
        Spacer(Modifier.height(12.dp))
        Text(L("السؤال ${idx + 1} من ${qs.size}", "Question ${idx + 1} of ${qs.size}"), color = Muted, fontSize = 12.sp)
        Text(q.optString("title"), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 2.dp))
        q.optString("scenario").takeIf { it.isNotBlank() }?.let { Text(it, color = Ink, fontSize = 14.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 6.dp)) }
        val tags = q.optJSONArray("starterTags")?.let { a -> List(a.length()) { a.optString(it) } }.orEmpty().filter { it.isNotBlank() }
        if (tags.isNotEmpty()) Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { tags.forEach { t ->
            Text(t, color = Ink, fontSize = 12.sp, modifier = Modifier.option(false, 12.dp).clickable(enabled = !sent) { answers[idx] = (answers[idx].orEmpty().trimEnd() + (if (answers[idx].isNullOrBlank()) "" else " ") + t).trim() }.padding(10.dp, 6.dp)) } }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(answers[idx].orEmpty(), { answers[idx] = it }, Modifier.fillMaxWidth(), enabled = !sent, minLines = 2,
            placeholder = { Text(q.optString("placeholder", L("اكتب ردّك بصراحة…", "Answer honestly…")), color = Muted, fontSize = 13.sp) })
        Spacer(Modifier.height(12.dp))
        if (sent) Row(verticalAlignment = Alignment.CenterVertically) { DrawnCheck(true, Ink, 18.dp); Spacer(Modifier.width(6.dp)); Text(L("انبعتت الإجابات للتحليل", "Answers sent for analysis"), color = Muted, fontSize = 13.sp) }
        else Row(verticalAlignment = Alignment.CenterVertically) {
            if (idx > 0) TextButton({ idx-- }) { Text(L("السابق", "Back"), color = Muted) }
            Spacer(Modifier.weight(1f))
            if (idx < qs.lastIndex) Button({ idx++ }, colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper)) { Text(L("التالي", "Next")) }
            else Button({ sent = true
                val body = qs.mapIndexed { i, x -> "### [${L("السؤال", "Question")} ${x.optString("number", "${i + 1}")} | ${x.optString("title")}]\n${L("السؤال", "Question")}: ${x.optString("scenario")}\n${L("الإجابة", "Answer")}: ${answers[i]?.trim().orEmpty().ifBlank { L("— (لم يقم بالإجابة)", "— (no answer)") }}\n" }.joinToString("\n")
                reply(if (Lang.en) "I answered the «$title» test (${qs.size} questions). My answers for the analysis:\n\n$body\nAnalyse my personality in depth: hidden drivers, reactions under pressure, and the silent contradictions between my answers. Be candid."
                    else "لقد أجبت على اختبار «$title» (${qs.size} سؤالًا). إليك إجاباتي للتحليل النفسي والسلوكي:\n\n$body\nالمطلوب:\nحلّل شخصيتي بعمق ودقة عالية، واكشف المحركات الخفية، وردود الفعل تحت الضغط، والتناقضات الصامتة بين إجاباتي، وقدّم لي رؤية صريحة تجعلني أرى نفسي من زاوية لم أنتبه لها من قبل.") },
                enabled = answers.count { it.value.isNotBlank() } > 0, colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper)) { Text(L("حلّل شخصيتي", "Analyse me")) }
        }
    }
}
