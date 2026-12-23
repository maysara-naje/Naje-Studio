package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * «الشخصية» settings. There is no dedicated personality endpoint; the real
 * mechanism that shapes replies today is the assistant's `instructions`
 * (saved via PATCH /api/bots/:id and fed to the assistant server-side).
 * Style/tone/slider choices are therefore composed into a marked block at
 * the top of instructions, ahead of the user's own custom instructions,
 * which are preserved verbatim below it. Parsing reads the block back.
 */
data class AssistantPersonality(
    val style: String = "balanced",
    val tone: String = "warm",
    val warmth: Int = 50,
    val enthusiasm: Int = 50,
    val headings: Int = 50,
    val emoji: Int = 20,
    val custom: String = "",
)

private const val PERSONALITY_START = "[NAJE-PERSONALITY]"
private const val PERSONALITY_END = "[/NAJE-PERSONALITY]"

fun parseAssistantPersonality(instructions: String): AssistantPersonality {
    val start = instructions.indexOf(PERSONALITY_START)
    val end = instructions.indexOf(PERSONALITY_END)
    if (start < 0 || end <= start) return AssistantPersonality(custom = instructions.trim())
    val meta = instructions.substring(start + PERSONALITY_START.length, end)
    fun str(k: String, d: String) =
        Regex("$k=([a-z_]+)").find(meta)?.groupValues?.get(1) ?: d
    fun num(k: String, d: Int) =
        Regex("$k=(\\d+)").find(meta)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 100) ?: d
    val rest = (instructions.substring(0, start) + instructions.substring(end + PERSONALITY_END.length))
        .replace(Regex("(?m)^Assistant personality:.*$"), "").trim()
    return AssistantPersonality(
        style = str("style", "balanced"),
        tone = str("tone", "warm"),
        warmth = num("warmth", 50),
        enthusiasm = num("enthusiasm", 50),
        headings = num("headings", 50),
        emoji = num("emoji", 20),
        custom = rest,
    )
}

fun composeAssistantInstructions(p: AssistantPersonality): String {
    // Directive is assistant prompt text (not UI): English, language-neutral.
    fun level(v: Int) = when {
        v < 25 -> "very low"
        v < 45 -> "low"
        v < 65 -> "medium"
        v < 85 -> "high"
        else -> "very high"
    }
    val block = buildString {
        appendLine(PERSONALITY_START)
        appendLine("style=${p.style} tone=${p.tone} warmth=${p.warmth} enthusiasm=${p.enthusiasm} headings=${p.headings} emoji=${p.emoji}")
        appendLine(PERSONALITY_END)
        append(
            "Assistant personality: ${p.style} style, ${p.tone} tone, warmth ${level(p.warmth)}, " +
                "enthusiasm ${level(p.enthusiasm)}, headings and lists ${level(p.headings)}, " +
                "emoji ${level(p.emoji)}.",
        )
    }
    return if (p.custom.isBlank()) block else block + "\n\n" + p.custom.trim()
}

@Composable
fun AssistantPersonalityScreen(
    preview: Boolean,
    bot: Bot,
    onDismiss: () -> Unit,
    onSaved: (Bot) -> Unit = {},
) {
    val initial = remember(bot.id, bot.instructions) { parseAssistantPersonality(bot.instructions) }
    var style by remember(bot.id) { mutableStateOf(initial.style) }
    var tone by remember(bot.id) { mutableStateOf(initial.tone) }
    var warmth by remember(bot.id) { mutableFloatStateOf(initial.warmth.toFloat()) }
    var enthusiasm by remember(bot.id) { mutableFloatStateOf(initial.enthusiasm.toFloat()) }
    var headings by remember(bot.id) { mutableFloatStateOf(initial.headings.toFloat()) }
    var emoji by remember(bot.id) { mutableFloatStateOf(initial.emoji.toFloat()) }
    var custom by remember(bot.id) { mutableStateOf(initial.custom) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var askDiscard by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val current = AssistantPersonality(
        style, tone, warmth.toInt(), enthusiasm.toInt(), headings.toInt(), emoji.toInt(), custom,
    )
    val dirty = current != initial

    fun close() {
        if (dirty && !busy) askDiscard = true else onDismiss()
    }
    fun save() {
        val instructions = composeAssistantInstructions(current)
        if (preview || bot.id.isEmpty()) {
            onSaved(bot.copy(instructions = instructions))
            onDismiss()
            return
        }
        busy = true
        err = null
        scope.launch {
            runCatching {
                Bots.update(bot.id, JSONObject().put("instructions", instructions))
            }.onSuccess {
                busy = false
                onSaved(bot.copy(instructions = instructions))
                onDismiss()
            }.onFailure {
                busy = false
                err = it.message
            }
        }
    }

    Dialog(
        onDismissRequest = { close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = W.groupedBg) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    androidx.compose.material3.IconButton(onClick = { close() }, modifier = Modifier.floatingCircle()) {
                        Icon(
                            Icons.Outlined.Close,
                            Loc.pick("إغلاق", "Close"), tint = W.ink, modifier = Modifier.size(22.dp),
                        )
                    }
                    Text(
                        Loc.pick("الشخصية", "Personality"),
                        Modifier.weight(1f),
                        color = W.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (busy) "…" else Loc.pick("حفظ", "Save"),
                        color = NajeAccent.onColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(999.dp))
                            .background(if (dirty && !busy) NajeAccent.color else W.muted.copy(alpha = 0.4f))
                            .clickable(enabled = dirty && !busy) { save() }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp).padding(bottom = 40.dp),
                ) {
                    PersonalityLabel(Loc.pick("الأسلوب", "Style"))
                    PersonalityChips(
                        options = listOf(
                            "balanced" to Loc.pick("متوازن", "Balanced"),
                            "concise" to Loc.pick("مختصر", "Concise"),
                            "detailed" to Loc.pick("مفصّل", "Detailed"),
                            "creative" to Loc.pick("إبداعي", "Creative"),
                        ),
                        selected = style,
                    ) { style = it }
                    PersonalityLabel(Loc.pick("النبرة", "Tone"))
                    PersonalityChips(
                        options = listOf(
                            "warm" to Loc.pick("ودودة", "Warm"),
                            "calm" to Loc.pick("هادئة", "Calm"),
                            "playful" to Loc.pick("مرحة", "Playful"),
                            "formal" to Loc.pick("رسمية", "Formal"),
                        ),
                        selected = tone,
                    ) { tone = it }
                    PersonalityLabel(Loc.pick("الدرجات", "Levels"))
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(W.groupedCard)
                            .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        PersonalitySlider(Loc.pick("درجة الود", "Warmth"), warmth) { warmth = it }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .6f)))
                        PersonalitySlider(Loc.pick("الحماس", "Enthusiasm"), enthusiasm) { enthusiasm = it }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .6f)))
                        PersonalitySlider(Loc.pick("العناوين والقوائم", "Headings & lists"), headings) { headings = it }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .6f)))
                        PersonalitySlider(Loc.pick("رموز تعبيرية", "Emoji"), emoji) { emoji = it }
                    }
                    PersonalityLabel(Loc.pick("تعليمات مخصصة", "Custom instructions"))
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(W.groupedCard)
                            .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        BotUnderlineInput(
                            value = custom,
                            onValueChange = { custom = it.take(4000) },
                            placeholder = Loc.pick("اكتب تعليماتك لمساعدك…", "Write instructions for your assistant…"),
                            minLines = 4,
                            divider = false,
                        )
                    }
                    err?.let {
                        Spacer(Modifier.height(10.dp))
                        Text(it, color = W.rose, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(Loc.pick("تغييرات غير محفوظة", "Unsaved changes")) },
            text = {
                Text(
                    Loc.pick(
                        "عندك تغييرات على الشخصية ما انحفظت. تطلع بدون حفظ؟",
                        "You have unsaved personality changes. Leave without saving?",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { askDiscard = false; save() }) {
                    Text(Loc.pick("احفظ واطلع", "Save and leave"), color = W.ink, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { askDiscard = false; onDismiss() }) {
                        Text(Loc.pick("اطلع بدون حفظ", "Leave without saving"), color = W.rose)
                    }
                    TextButton(onClick = { askDiscard = false }) {
                        Text(Loc.pick("كمّل تحرير", "Keep editing"), color = W.ink)
                    }
                }
            },
        )
    }
}

@Composable
private fun PersonalityLabel(text: String) {
    Text(
        text, color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 6.dp, top = 22.dp, bottom = 8.dp),
    )
}

@Composable
private fun PersonalityChips(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(W.groupedCard)
            .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(18.dp)).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { (id, label) ->
            val on = id == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(999.dp))
                    .background(if (on) NajeAccent.color else W.zinc100)
                    .clickable { onSelect(id) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (on) NajeAccent.onColor else W.ink,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PersonalitySlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text("${value.toInt()}%", color = W.muted, fontSize = 12.sp)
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
