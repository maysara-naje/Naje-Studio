package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.URLEncoder

/**
 * «تخصيص ناجي والمساعد» — inside it only memory and personality.
 *
 * One server record (/api/me/customization) drives both the normal Naje
 * reply prompt and the assistant prompt; memory items live in the same
 * typed store the assistant recalls from (/api/me/memory). Nothing here is
 * local-only or decorative: every control saves to the server and the
 * server reads it back on the next reply.
 */

data class NajeCustomization(
    val memoryEnabled: Boolean = true,
    val personality: AssistantPersonality = AssistantPersonality(),
)

fun parseNajeCustomization(json: JSONObject?): NajeCustomization {
    val root = json?.optJSONObject("customization") ?: json ?: return NajeCustomization()
    val p = root.optJSONObject("personality") ?: JSONObject()
    fun level(key: String, fallback: Int) =
        if (p.has(key)) p.optInt(key, fallback).coerceIn(0, 100) else fallback
    return NajeCustomization(
        memoryEnabled = if (root.has("memoryEnabled")) root.optBoolean("memoryEnabled", true) else true,
        personality = AssistantPersonality(
            style = p.optString("style").takeIf { it in listOf("balanced", "concise", "detailed", "creative") } ?: "balanced",
            tone = p.optString("tone").takeIf { it in listOf("warm", "calm", "playful", "formal") } ?: "warm",
            warmth = level("warmth", 50),
            enthusiasm = level("enthusiasm", 50),
            headings = level("headings", 50),
            emoji = level("emoji", 20),
            custom = p.optString("custom").take(4000),
        ),
    )
}

fun personalityPayload(p: AssistantPersonality): JSONObject = JSONObject()
    .put("style", p.style)
    .put("tone", p.tone)
    .put("warmth", p.warmth.coerceIn(0, 100))
    .put("enthusiasm", p.enthusiasm.coerceIn(0, 100))
    .put("headings", p.headings.coerceIn(0, 100))
    .put("emoji", p.emoji.coerceIn(0, 100))
    .put("custom", p.custom.trim().take(4000))

data class NajeMemoryItem(
    val id: String,
    val text: String,
    val type: String,
    val readOnly: Boolean,
)

fun parseNajeMemoryItems(json: JSONObject?): List<NajeMemoryItem> {
    val arr = json?.optJSONArray("items") ?: return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val text = o.optString("text").trim()
        if (text.isBlank()) return@mapNotNull null
        NajeMemoryItem(
            id = o.optString("id"),
            text = text,
            type = o.optString("type", "profile"),
            readOnly = o.optBoolean("readOnly", false) || o.optString("id").startsWith("legacy_"),
        )
    }
}

object CustomizationApi {
    suspend fun load(): NajeCustomization =
        parseNajeCustomization(JSONObject(Backend.get("/api/me/customization")))

    suspend fun saveMemoryEnabled(on: Boolean): NajeCustomization =
        parseNajeCustomization(JSONObject(Backend.put("/api/me/customization", JSONObject().put("memoryEnabled", on))))

    suspend fun savePersonality(p: AssistantPersonality): NajeCustomization =
        parseNajeCustomization(
            JSONObject(Backend.put("/api/me/customization", JSONObject().put("personality", personalityPayload(p)))),
        )

    suspend fun memoryItems(): List<NajeMemoryItem> =
        parseNajeMemoryItems(JSONObject(Backend.get("/api/me/memory")))

    suspend fun addMemory(text: String) {
        Backend.call("/api/me/memory", JSONObject().put("text", text).put("type", "profile"))
    }

    suspend fun deleteMemory(id: String) {
        Backend.del("/api/me/memory/" + URLEncoder.encode(id, "UTF-8"))
    }

    /** Returns (saved, deduped, refused). */
    suspend fun importMemory(text: String): Triple<Int, Int, Int> {
        val res = Backend.call("/api/me/memory/import", JSONObject().put("text", text))
        return Triple(res.optInt("saved"), res.optInt("deduped"), res.optInt("refused"))
    }
}

/** Settings section: «تخصيص ناجي والمساعد» with only الذاكرة + الشخصية inside. */
@Composable
fun CustomizationSettingsSection(preview: Boolean) {
    var open by remember { mutableStateOf<String?>(null) }
    SetLabel(Loc.pick("تخصيص ناجي والمساعد", "Customize Naje & assistant"))
    SetCard {
        SetRow(
            Loc.pick("الذاكرة", "Memory"),
            Icons.Outlined.Psychology,
            Loc.pick("استخدام الذاكرة وعرضها ونقلها إلى ناجي", "Use, view and move memory to Naje"),
        ) { open = "memory" }
        SetDivider()
        SetRow(
            Loc.pick("الشخصية", "Personality"),
            Icons.Outlined.RecordVoiceOver,
            Loc.pick("الأسلوب والنبرة والتعليمات المخصصة", "Style, tone and custom instructions"),
        ) { open = "personality" }
    }
    when (open) {
        "memory" -> SettingsSubScreen({ open = null }) { NajeMemorySettingsScreen(preview) { open = null } }
        "personality" -> SettingsSubScreen({ open = null }) { NajePersonalitySettingsScreen(preview) { open = null } }
    }
}

@Composable
private fun NajeMemorySettingsScreen(preview: Boolean, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf<Boolean?>(if (preview) true else null) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (!preview) {
            runCatching { CustomizationApi.load() }
                .onSuccess { enabled = it.memoryEnabled }
                .onFailure { err = Loc.pick("ما قدرنا نجيب إعداد الذاكرة.", "Couldn't load the memory setting.") }
        }
    }

    SettingsSubColumn("naje_memory_settings") {
        AssistantCenteredHeader(Loc.pick("الذاكرة", "Memory"), onBack = onBack)
        SetLabel(Loc.pick("الذاكرة", "Memory"))
        SetCard {
            val on = enabled
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SetIcon(Icons.Outlined.Psychology)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        Loc.pick("استخدام الذاكرة", "Use memory"),
                        color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                    )
                    Text(
                        Loc.pick(
                            "ناجي ومساعدك بيستخدموا ذاكرتك بالردود",
                            "Naje and your assistant use your memory in replies",
                        ),
                        color = W.muted, fontSize = 13.sp, lineHeight = 18.sp,
                    )
                }
                if (on == null) {
                    NajeLoader(Modifier.size(22.dp), strokeWidth = 2.dp, color = NajeAccent.color)
                } else {
                    SetSwitch(
                        on,
                        { next ->
                            if (busy) return@SetSwitch
                            if (preview) {
                                enabled = next
                                return@SetSwitch
                            }
                            busy = true
                            err = null
                            scope.launch {
                                runCatching { CustomizationApi.saveMemoryEnabled(next) }
                                    .onSuccess { enabled = it.memoryEnabled }
                                    .onFailure {
                                        err = Loc.pick(
                                            "ما انحفظ الإعداد. تأكد من النت وجرّب مرة ثانية.",
                                            "Couldn't save. Check your connection and try again.",
                                        )
                                    }
                                busy = false
                            }
                        },
                        modifier = Modifier.testTag("memory_enabled_toggle"),
                        enabled = !busy,
                    )
                }
            }
            SetDivider()
            SetRow(
                Loc.pick("عرض الذاكرة", "View memory"),
                Icons.Outlined.Visibility,
                Loc.pick("شو بيتذكّر ناجي عنك", "What Naje remembers about you"),
            ) { open = "view" }
            SetDivider()
            SetRow(
                Loc.pick("انقل الذاكرة إلى ناجي", "Move memory to Naje"),
                Icons.Outlined.Download,
                Loc.pick("الصق ذاكرتك من مكان ثاني وبتندمج هون", "Paste memory from elsewhere and it merges here"),
            ) { open = "import" }
        }
        err?.let {
            Text(it, color = W.rose, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp))
        }
    }
    when (open) {
        "view" -> SettingsSubScreen({ open = null }) { NajeMemoryViewScreen(preview) { open = null } }
        "import" -> SettingsSubScreen({ open = null }) { NajeMemoryImportScreen(preview) { open = null } }
    }
}

@Composable
private fun NajeMemoryViewScreen(preview: Boolean, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var items by remember {
        mutableStateOf<List<NajeMemoryItem>?>(
            if (preview) listOf(
                NajeMemoryItem("p1", Loc.pick("اسمي عمر وأعيش في نابلس", "My name is Omar and I live in Nablus"), "profile", false),
                NajeMemoryItem("p2", Loc.pick("أحب القهوة العربية", "I love Arabic coffee"), "profile", false),
            ) else null,
        )
    }
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    fun reload() {
        scope.launch {
            runCatching { CustomizationApi.memoryItems() }
                .onSuccess { items = it }
                .onFailure { err = Loc.pick("ما قدرنا نجيب الذاكرة.", "Couldn't load memory.") }
        }
    }
    LaunchedEffect(Unit) { if (!preview) reload() }

    SettingsSubColumn("naje_memory_view") {
        AssistantCenteredHeader(Loc.pick("عرض الذاكرة", "View memory"), onBack = onBack)
        SetLabel(Loc.pick("ذاكرتك", "Your memory"))
        val list = items
        when {
            list == null -> SetCard(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NajeLoader(Modifier.size(22.dp), strokeWidth = 2.dp, color = NajeAccent.color)
                    Spacer(Modifier.width(12.dp))
                    Text(Loc.pick("جارٍ التحميل…", "Loading…"), color = Ink, fontSize = 15.sp)
                }
            }
            list.isEmpty() -> SetCard(Modifier.padding(20.dp)) {
                Text(
                    Loc.pick("ما في ذاكرة محفوظة بعد.", "No memory saved yet."),
                    color = Ink, fontSize = 15.sp, lineHeight = 22.sp,
                )
            }
            else -> SetCard {
                list.forEachIndexed { i, item ->
                    if (i > 0) SetDivider()
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(item.text, Modifier.weight(1f), color = Ink, fontSize = 15.sp, lineHeight = 21.sp)
                        if (!item.readOnly) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                Modifier.size(40.dp).clip(RoundedCornerShape(50))
                                    .clickable(enabled = !busy) {
                                        if (preview) {
                                            items = list.filterNot { it.id == item.id }
                                        } else {
                                            busy = true
                                            scope.launch {
                                                runCatching { CustomizationApi.deleteMemory(item.id) }
                                                    .onSuccess { reload() }
                                                    .onFailure {
                                                        err = Loc.pick("ما انحذف العنصر.", "Couldn't delete that item.")
                                                    }
                                                busy = false
                                            }
                                        }
                                    }
                                    .testTag("memory_delete_${item.id}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, Loc.pick("حذف", "Delete"), Modifier.size(22.dp), tint = W.muted)
                            }
                        }
                    }
                }
            }
        }
        SetLabel(Loc.pick("إضافة", "Add"))
        SetCard(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
            BotUnderlineInput(
                value = draft,
                onValueChange = { draft = it.take(500) },
                placeholder = Loc.pick("معلومة يتذكّرها ناجي عنك…", "Something Naje should remember…"),
                minLines = 2,
                divider = false,
            )
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(50))
                .background(if (draft.isNotBlank() && !busy) NajeAccent.color else W.muted.copy(alpha = 0.35f))
                .clickable(enabled = draft.isNotBlank() && !busy) {
                    val text = draft.trim()
                    if (preview) {
                        items = listOf(NajeMemoryItem("p_${System.currentTimeMillis()}", text, "profile", false)) + (items ?: emptyList())
                        draft = ""
                    } else {
                        busy = true
                        err = null
                        scope.launch {
                            runCatching { CustomizationApi.addMemory(text) }
                                .onSuccess { draft = ""; reload() }
                                .onFailure {
                                    err = Loc.pick(
                                        "ما انحفظت. الأسرار وكلمات السر ما بتنحفظ بالذاكرة.",
                                        "Not saved. Secrets and passwords are never stored in memory.",
                                    )
                                }
                            busy = false
                        }
                    }
                }
                .testTag("memory_add_save"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                Loc.pick("احفظ بالذاكرة", "Save to memory"),
                color = NajeAccent.onColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        err?.let {
            Text(it, color = W.rose, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp))
        }
    }
}

@Composable
private fun NajeMemoryImportScreen(preview: Boolean, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var err by remember { mutableStateOf<String?>(null) }

    SettingsSubColumn("naje_memory_import") {
        AssistantCenteredHeader(Loc.pick("انقل الذاكرة إلى ناجي", "Move memory to Naje"), onBack = onBack)
        SetLabel(Loc.pick("الصق ذاكرتك", "Paste your memory"))
        SetCard(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
            BotUnderlineInput(
                value = text,
                onValueChange = { text = it.take(20000) },
                placeholder = Loc.pick(
                    "كل معلومة بسطر، مثل:\n- اسمي عمر\n- أعيش في نابلس\n- أحب القهوة العربية",
                    "One fact per line, e.g.:\n- My name is Omar\n- I live in Nablus",
                ),
                minLines = 8,
                divider = false,
            )
        }
        Text(
            Loc.pick(
                "بتنحفظ بذاكرة ناجي ومساعدك وبتندمج مع الموجود. الأسرار وكلمات السر بتنرفض وما بتنحفظ.",
                "Saved into Naje and your assistant's memory, merged with what's there. Secrets and passwords are refused.",
            ),
            color = W.muted, fontSize = 13.sp, lineHeight = 19.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
        )
        Box(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(50))
                .background(if (text.isNotBlank() && !busy) NajeAccent.color else W.muted.copy(alpha = 0.35f))
                .clickable(enabled = text.isNotBlank() && !busy) {
                    if (preview) {
                        result = Loc.pick("اننقلت الذاكرة إلى ناجي.", "Memory moved to Naje.")
                        text = ""
                    } else {
                        busy = true
                        err = null
                        result = null
                        scope.launch {
                            runCatching { CustomizationApi.importMemory(text) }
                                .onSuccess { (saved, deduped, refused) ->
                                    result = Loc.pick(
                                        "اننقلت الذاكرة: $saved جديدة" +
                                            (if (deduped > 0) "، $deduped موجودة أصلًا" else "") +
                                            (if (refused > 0) "، $refused انرفضت لأنها أسرار" else "") + ".",
                                        "Memory moved: $saved new" +
                                            (if (deduped > 0) ", $deduped already there" else "") +
                                            (if (refused > 0) ", $refused refused as secrets" else "") + ".",
                                    )
                                    text = ""
                                }
                                .onFailure {
                                    err = Loc.pick(
                                        "ما اننقلت الذاكرة. تأكد من النص وجرّب مرة ثانية.",
                                        "Couldn't move memory. Check the text and try again.",
                                    )
                                }
                            busy = false
                        }
                    }
                }
                .testTag("memory_import_save"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (busy) Loc.pick("جارٍ النقل…", "Moving…") else Loc.pick("انقل إلى ناجي", "Move to Naje"),
                color = NajeAccent.onColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        result?.let {
            Text(it, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp))
        }
        err?.let {
            Text(it, color = W.rose, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp))
        }
    }
}

@Composable
private fun NajePersonalitySettingsScreen(preview: Boolean, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(preview) }
    var style by remember { mutableStateOf("balanced") }
    var tone by remember { mutableStateOf("warm") }
    var warmth by remember { mutableFloatStateOf(50f) }
    var enthusiasm by remember { mutableFloatStateOf(50f) }
    var headings by remember { mutableFloatStateOf(50f) }
    var emoji by remember { mutableFloatStateOf(20f) }
    var custom by remember { mutableStateOf("") }
    var initial by remember { mutableStateOf(AssistantPersonality()) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var savedNote by remember { mutableStateOf(false) }

    fun apply(p: AssistantPersonality) {
        style = p.style; tone = p.tone
        warmth = p.warmth.toFloat(); enthusiasm = p.enthusiasm.toFloat()
        headings = p.headings.toFloat(); emoji = p.emoji.toFloat()
        custom = p.custom
        initial = p
    }

    LaunchedEffect(Unit) {
        if (preview) return@LaunchedEffect
        runCatching { CustomizationApi.load() }
            .onSuccess { loadedCustom ->
                var p = loadedCustom.personality
                // Seed from the assistant's previous instructions block when the
                // shared record is still untouched, so nothing set before is lost.
                if (p == AssistantPersonality()) {
                    val bot = runCatching { Bots.snapshot().bots.firstOrNull() }.getOrNull()
                    val fromBot = bot?.let { parseAssistantPersonality(it.instructions) }
                    if (fromBot != null && fromBot != AssistantPersonality()) p = fromBot
                }
                apply(p)
                loaded = true
            }
            .onFailure {
                err = Loc.pick("ما قدرنا نجيب الشخصية.", "Couldn't load personality.")
                loaded = true
            }
    }

    val current = AssistantPersonality(
        style, tone, warmth.toInt(), enthusiasm.toInt(), headings.toInt(), emoji.toInt(), custom,
    )
    val dirty = current != initial

    SettingsSubColumn("naje_personality_settings") {
        AssistantCenteredHeader(Loc.pick("الشخصية", "Personality"), onBack = onBack)
        if (!loaded) {
            SetCard(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NajeLoader(Modifier.size(22.dp), strokeWidth = 2.dp, color = NajeAccent.color)
                    Spacer(Modifier.width(12.dp))
                    Text(Loc.pick("جارٍ التحميل…", "Loading…"), color = Ink, fontSize = 15.sp)
                }
            }
            return@SettingsSubColumn
        }
        SetLabel(Loc.pick("الأسلوب والنبرة", "Style & tone"))
        SetCard(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(Loc.pick("الأسلوب", "Style"), color = W.muted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            PersonalityChoiceRow(
                options = listOf(
                    "balanced" to Loc.pick("متوازن", "Balanced"),
                    "concise" to Loc.pick("مختصر", "Concise"),
                    "detailed" to Loc.pick("مفصّل", "Detailed"),
                    "creative" to Loc.pick("إبداعي", "Creative"),
                ),
                selected = style,
            ) { style = it; savedNote = false }
            Spacer(Modifier.height(16.dp))
            Text(Loc.pick("النبرة", "Tone"), color = W.muted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            PersonalityChoiceRow(
                options = listOf(
                    "warm" to Loc.pick("ودودة", "Warm"),
                    "calm" to Loc.pick("هادئة", "Calm"),
                    "playful" to Loc.pick("مرحة", "Playful"),
                    "formal" to Loc.pick("رسمية", "Formal"),
                ),
                selected = tone,
            ) { tone = it; savedNote = false }
        }
        SetLabel(Loc.pick("الدرجات", "Levels"))
        SetCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            PersonalityLevelSlider(Loc.pick("درجة الود", "Warmth"), warmth) { warmth = it; savedNote = false }
            SetDivider()
            PersonalityLevelSlider(Loc.pick("الحماس", "Enthusiasm"), enthusiasm) { enthusiasm = it; savedNote = false }
            SetDivider()
            PersonalityLevelSlider(Loc.pick("العناوين والقوائم", "Headings & lists"), headings) { headings = it; savedNote = false }
            SetDivider()
            PersonalityLevelSlider(Loc.pick("رموز تعبيرية", "Emoji"), emoji) { emoji = it; savedNote = false }
        }
        SetLabel(Loc.pick("التعليمات المخصصة", "Custom instructions"))
        SetCard(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
            BotUnderlineInput(
                value = custom,
                onValueChange = { custom = it.take(4000); savedNote = false },
                placeholder = Loc.pick("اكتب تعليماتك لناجي ومساعدك…", "Write instructions for Naje and your assistant…"),
                minLines = 4,
                divider = false,
            )
        }
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(50))
                .background(if (dirty && !busy) NajeAccent.color else W.muted.copy(alpha = 0.35f))
                .clickable(enabled = dirty && !busy) {
                    if (preview) {
                        initial = current
                        savedNote = true
                    } else {
                        busy = true
                        err = null
                        scope.launch {
                            runCatching { CustomizationApi.savePersonality(current) }
                                .onSuccess {
                                    apply(it.personality)
                                    savedNote = true
                                }
                                .onFailure {
                                    err = Loc.pick(
                                        "ما انحفظت الشخصية. تأكد من النت وجرّب مرة ثانية.",
                                        "Couldn't save personality. Check your connection and try again.",
                                    )
                                }
                            busy = false
                        }
                    }
                }
                .testTag("personality_save"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (busy) Loc.pick("جارٍ الحفظ…", "Saving…") else Loc.pick("حفظ الشخصية", "Save personality"),
                color = NajeAccent.onColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        if (savedNote && !dirty) {
            Text(
                Loc.pick("انحفظت. ناجي ومساعدك بيردوا فيها من الرد الجاي.", "Saved. Naje and your assistant use it from the next reply."),
                color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            )
        }
        err?.let {
            Text(it, color = W.rose, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp))
        }
    }
}

@Composable
private fun PersonalityChoiceRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (IsDark) W.zinc100 else androidx.compose.ui.graphics.Color(0xFFE9E9EC))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (id, label) ->
            val on = id == selected
            Box(
                Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(11.dp))
                    .background(if (on) SetCardBg else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { onSelect(id) }
                    .semantics { this.selected = on }
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .testTag("personality_choice_$id"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (on) Ink else W.muted,
                    fontSize = 13.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PersonalityLevelSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text("${value.toInt()}%", color = W.muted, fontSize = 13.sp)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = NajeAccent.color,
                activeTrackColor = NajeAccent.color,
                inactiveTrackColor = W.zinc100,
            ),
        )
    }
}
