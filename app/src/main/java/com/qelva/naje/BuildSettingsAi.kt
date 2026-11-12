package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject

private fun L(ar: String, en: String) = if (Lang.en) en else ar

@Composable internal fun BsAi(pid: String, preview: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val sample = JSONObject().apply {
        put("quality", "pro")
        put("knowledge", "استخدم تصميم عصري بألوان دافئة. دعم كامل للعربية من اليمين لليسار. صور عالية الجودة للأطباق والواجهات. تنقل سلس وسريع التحميل.")
    }
    val load = bsLoad(if (preview) null else "/build/projects/$pid/config", preview, sample)

    var quality by remember(load.data) { mutableStateOf(load.data?.optString("quality")?.takeIf { it.isNotBlank() } ?: "pro") }
    var knowledge by remember(load.data) { mutableStateOf(load.data?.optString("knowledge") ?: "") }
    var saving by remember { mutableStateOf(false) }

    fun updateQuality(q: String) {
        if (quality == q) return
        quality = q
        if (preview) return
        scope.launch {
            runCatching {
                Backend.v1("/build/projects/$pid/config", JSONObject().put("quality", q))
            }.onFailure { e ->
                bsToast(ctx, e.message ?: L("فشل التحديث", "Update failed"))
            }
        }
    }

    fun saveRules() {
        if (preview) {
            bsToast(ctx, L("تم الحفظ", "Saved"))
            return
        }
        scope.launch {
            saving = true
            runCatching {
                Backend.v1("/build/projects/$pid/config", JSONObject().put("knowledge", knowledge))
            }.onSuccess {
                bsToast(ctx, L("تم حفظ القواعد", "Rules saved"))
            }.onFailure { e ->
                bsToast(ctx, e.message ?: L("فشل الحفظ", "Save failed"))
            }
            saving = false
        }
    }

    if (load.error != null) {
        BsError(load.error) { load.reload() }
    }

    BsCard(
        title = L("مستوى الجودة", "Quality level"),
        desc = L("اختر نوع التوليد للمشروع", "Choose generation type for the project")
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val isCore = quality == "core"
            val bgCore = if (isCore) W.ink else W.surface
            val fgCore = if (isCore) W.inverse else W.ink
            val mutedCore = if (isCore) W.inverse.copy(alpha = 0.7f) else W.muted
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(bgCore)
                    .border(1.dp, if (isCore) W.ink else W.line, RoundedCornerShape(12.dp))
                    .clickable { updateQuality("core") }.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(L("Core", "Core"), color = fgCore, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(L("سريع واقتصادي", "Fast & economical"), color = mutedCore, fontSize = 11.sp)
                Text(L("توليد سريع", "Quick generation"), color = mutedCore, fontSize = 10.sp)
            }

            val isPro = quality == "pro"
            val bgPro = if (isPro) W.ink else W.surface
            val fgPro = if (isPro) W.inverse else W.ink
            val mutedPro = if (isPro) W.inverse.copy(alpha = 0.7f) else W.muted
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(bgPro)
                    .border(1.dp, if (isPro) W.ink else W.line, RoundedCornerShape(12.dp))
                    .clickable { updateQuality("pro") }.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(L("Pro", "Pro"), color = fgPro, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(L("أعلى جودة للتصميم والكود", "Highest quality for design and code"), color = mutedPro, fontSize = 11.sp)
                Text(L("تصميم وكود محسن", "Enhanced design & code"), color = mutedPro, fontSize = 10.sp)
            }
        }
    }

    BsCard(
        title = L("قواعد المشروع", "Project rules"),
        desc = L("تعليمات مخصصة للذكاء الاصطناعي", "Custom instructions for the AI")
    ) {
        BsField(
            label = L("القواعد والمعرفة", "Rules & knowledge"),
            value = knowledge,
            onChange = { knowledge = it.take(4000) },
            counter = "${knowledge.length}/4000",
            singleLine = false,
            minLines = 4,
            hint = L("مثال: ألوان دافئة، دعم كامل للعربية، صور عالية الجودة.", "Example: warm colors, full Arabic support, high-quality images.")
        )
        Spacer(Modifier.height(8.dp))
        BsBtn(L("حفظ", "Save"), onClick = { saveRules() }, primary = true, busy = saving)
    }

    BsCard(
        title = L("خط أنابيب الذكاء", "AI pipeline"),
        desc = L("الخطوات التلقائية للبناء", "Automatic build steps")
    ) {
        val steps = listOf(
            L("التخطيط (مواصفات + نظام تصميم)", "Planning (specs + design system)"),
            L("خطة الملفات", "File plan"),
            L("كتابة Next.js", "Write Next.js"),
            L("تصدير ثابت وفحص", "Static export & check"),
            L("لقطات جوال/حاسوب + مراجعة مصمم", "Mobile/desktop snapshots + designer review"),
            L("إصلاح تلقائي من سجل البناء", "Auto-fix from build log"),
            L("حفظ أفضل نسخة", "Save best version")
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            steps.forEachIndexed { i, step ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(22.dp).clip(RoundedCornerShape(50)).background(W.zinc100),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${i + 1}", color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(step, color = W.ink, fontSize = 12.sp, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}