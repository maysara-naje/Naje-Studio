package com.qelva.naje

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

/**
 * «استيراد الذاكرة» بالشكل النهائي المعتمد من معاينة المستخدم:
 * الخطوة ١ نسخ الأمر ولصقه في مساعد الذكاء الاصطناعي الآخر،
 * الخطوة ٢ لصق التفاصيل وإضافتها إلى ذاكرة المساعد عبر مسارها الحقيقي
 * ([CustomizationApi.importMemory] → POST /api/me/memory/import)،
 * الذي يدمج مع الموجود ويرفض الأسرار.
 */

/** نص أمر الاستيراد الحرفي كما اعتمده المستخدم في ملف المعاينة. */
internal const val MEMORY_EXPORT_PROMPT: String = """Export all of my stored memories and any context you've learned about me from past conversations. Preserve my words verbatim where possible, especially for instructions and preferences.

## Categories (output in this order):

1. **Instructions**: Rules I've explicitly asked you to follow going forward — tone, format, style, "always do X", "never do Y", and corrections to your behavior. Only include rules from stored memories, not from conversations.

2. **Identity**: Name, age, location, education, family, relationships, languages, and personal interests.

3. **Career**: Current and past roles, companies, and general skill areas.

4. **Projects**: Projects I meaningfully built or committed to. Ideally ONE entry per project. Include what it does, current status, and any key decisions. Use the project name or a short descriptor as the first words of the entry.

5. **Preferences**: Opinions, tastes, and working-style preferences that apply broadly.

## Format:

Use section headers for each category. Within each category, list one entry per line, sorted by oldest date first. Format each line as:

[YYYY-MM-DD] - Entry content here.

If no date is known, use [unknown] instead.

## Output:
- Wrap the entire export in a single code block for easy copying.
- After the code block, state whether this is the complete set or if more remain."""

@Composable
private fun ImportSectionTitle(text: String) {
    Text(
        text, color = W.ink, fontSize = 21.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 26.dp, bottom = 12.dp),
    )
}

@Composable
internal fun BotMemoryImportSheet(
    preview: Boolean,
    onImported: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var err by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = AssistantUiBg) {
            Column(
                Modifier.fillMaxSize().background(AssistantUiBg)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .testTag("bot_memory_import_screen"),
            ) {
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    AssistantFloatingButton(
                        icon = Icons.Outlined.Close,
                        description = Loc.pick("إغلاق", "Close"),
                        onClick = onDismiss,
                        modifier = Modifier.size(52.dp),
                    )
                }
                ImportSectionTitle(Loc.pick("استيراد الذاكرة", "Import memory"))
                Text(
                    Loc.pick(
                        "انقل ما يعرفه مساعد آخر عنك إلى ذاكرة مساعدك في ناجي بخطوتين.",
                        "Move what another assistant knows about you into your Naje assistant's memory in two steps.",
                    ),
                    color = W.muted, fontSize = 15.sp, lineHeight = 23.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                )

                // ── الخطوة ١: نسخ الأمر ──
                ImportSectionTitle(Loc.pick("الخطوة ١: انسخ الأمر", "Step 1: Copy the prompt"))
                Text(
                    Loc.pick(
                        "انسخ هذا الموجّه والصقه في محادثة مساعد الذكاء الاصطناعي الآخر الذي تستخدمه",
                        "Copy this prompt and paste it into a chat with the other AI assistant you use",
                    ),
                    color = W.muted, fontSize = 15.sp, lineHeight = 23.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                )
                Spacer(Modifier.height(8.dp))
                AssistantGroupCard {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                MEMORY_EXPORT_PROMPT,
                                color = W.ink, fontSize = 16.sp, lineHeight = 25.sp,
                                modifier = Modifier.fillMaxWidth().testTag("bot_memory_import_prompt"),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            Modifier.clip(RoundedCornerShape(20.dp)).background(AssistantUiBg)
                                .clickable {
                                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(
                                        ClipData.newPlainText("memory-export-prompt", MEMORY_EXPORT_PROMPT),
                                    )
                                    copied = true
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("bot_memory_import_copy"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.ContentCopy, contentDescription = null,
                                tint = W.ink, modifier = Modifier.size(19.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(Loc.pick("نسخ الأمر", "Copy prompt"), color = W.ink, fontSize = 16.sp)
                        }
                        if (copied) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                Loc.pick(
                                    "تم نسخ الأمر. الصقه في محادثة المساعد الآخر.",
                                    "Prompt copied. Paste it into the other assistant's chat.",
                                ),
                                color = W.emerald, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // ── الخطوة ٢: لصق التفاصيل ──
                ImportSectionTitle(Loc.pick("الخطوة ٢: الصق التفاصيل", "Step 2: Paste the details"))
                Text(
                    Loc.pick(
                        "الصق النتائج أدناه لإضافتها إلى ذاكرة المساعد",
                        "Paste the results below to add them to your assistant's memory",
                    ),
                    color = W.muted, fontSize = 15.sp, lineHeight = 23.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                )
                Spacer(Modifier.height(8.dp))
                AssistantGroupCard {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        BotUnderlineInput(
                            value = text,
                            onValueChange = { text = it.take(20000) },
                            placeholder = Loc.pick("الصق الملخص هون…", "Paste the summary here…"),
                            minLines = 8,
                            divider = false,
                            modifier = Modifier.testTag("bot_memory_import_input"),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    Loc.pick(
                        "بتنحفظ بذاكرة ناجي ومساعدك وبتندمج مع الموجود. الأسرار وكلمات السر بتنرفض وما بتنحفظ.",
                        "Saved into Naje and your assistant's memory, merged with what's there. Secrets and passwords are refused.",
                    ),
                    color = W.muted, fontSize = 13.sp, lineHeight = 19.sp,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                Spacer(Modifier.height(24.dp))
                Box(
                    Modifier.fillMaxWidth().height(62.dp).clip(RoundedCornerShape(31.dp))
                        .background(
                            if (text.isNotBlank() && !busy) {
                                if (IsDark) Color(0xFFF2F2F4) else Color(0xFF2E2E33)
                            } else {
                                W.muted.copy(alpha = 0.35f)
                            },
                        )
                        .clickable(enabled = text.isNotBlank() && !busy) {
                            if (preview) {
                                result = Loc.pick("اننقلت الذاكرة إلى ناجي.", "Memory moved to Naje.")
                                err = null
                                text = ""
                                onImported()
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
                                            onImported()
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
                        .testTag("bot_memory_import_save"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (busy) Loc.pick("جارٍ النقل…", "Moving…")
                        else Loc.pick("إضافة إلى الذاكرة", "Add to memory"),
                        color = if (IsDark) Color(0xFF2E2E33) else Color.White,
                        fontSize = 19.sp, fontWeight = FontWeight.Medium,
                    )
                }
                result?.let {
                    Spacer(Modifier.height(14.dp))
                    Text(it, color = W.emerald, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                err?.let {
                    Spacer(Modifier.height(14.dp))
                    Text(it, color = W.rose, fontSize = 13.sp)
                }
                Spacer(Modifier.height(36.dp))
            }
        }
    }
}
