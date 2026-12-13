package com.qelva.naje

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.PhoneDisabled
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

// ───────────────────────── Smart Spell Checker (smartSpellChecker.ts) ─────────────────────────
data class SpellCorrectionItem(val original: String, val corrected: String)

data class SmartSpellCheckResult(
    val rawText: String,
    val correctedText: String,
    val corrections: List<SpellCorrectionItem>,
    val wasCorrected: Boolean,
)

private val ARABIC_WORD_CORRECTIONS = mapOf(
    "انا" to "أنا", "انت" to "أنت", "انتم" to "أنتم", "انتي" to "أنتِ",
    "الى" to "إلى", "ألى" to "إلى", "علي" to "على", "حتي" to "حتى",
    "متي" to "متى", "لدي" to "لدى", "سوي" to "سوى", "مدي" to "مدى",
    "اي" to "أي", "أى" to "أي", "ايضا" to "أيضاً", "أيضا" to "أيضاً",
    "اهلا" to "أهلاً", "أهلا" to "أهلاً", "مرحبا" to "مرحباً", "شكرا" to "شكراً",
    "عفوا" to "عفواً", "طبعا" to "طبعاً", "فعلا" to "فعلاً", "حقا" to "حقاً",
    "ابدا" to "أبداً", "أبدا" to "أبداً", "جدا" to "جداً", "دائما" to "دائماً",
    "غالبا" to "غالباً", "تقريبا" to "تقريباً", "حاليا" to "حالياً", "فورا" to "فوراً",
    "سريعا" to "سريعاً", "تلقائيا" to "تلقائياً", "يدويا" to "يدوياً", "رسميا" to "رسمياً",
    "خصوصا" to "خصوصاً", "عموما" to "عموماً", "مثلا" to "مثلاً", "اولا" to "أولاً",
    "أولا" to "أولاً", "ثانيا" to "ثانياً", "ثالثا" to "ثالثاً", "اخيرا" to "أخيراً",
    "اريد" to "أريد", "اعرف" to "أعرف", "اعمل" to "أعمل", "اقدر" to "أقدر",
    "احتاج" to "أحتاج", "احب" to "أحب", "اتمنى" to "أتمنى", "اتحدث" to "أتحدث",
    "اتكلم" to "أتكلم", "اسمع" to "أسمع", "اشوف" to "أشوف", "افهم" to "أفهم",
    "اكتب" to "أكتب", "ابحث" to "أبحث", "اسال" to "أسأل", "اكمل" to "أكمل",
    "اصمم" to "أصمم", "اطور" to "أطور", "اعتقد" to "أعتقد", "اظن" to "أظن",
    "اكثر" to "أكثر", "اكبر" to "أكبر", "اصغر" to "أصغر", "افضل" to "أفضل",
    "احسن" to "أحسن", "اسرع" to "أسرع", "اجمل" to "أجمل", "اقوى" to "أقوى",
    "اقوي" to "أقوى", "اعلى" to "أعلى", "اعلي" to "أعلى", "ادنى" to "أدنى",
    "اهم" to "أهم", "اول" to "أول", "باول" to "بأول", "اخر" to "آخر",
    "أخر" to "آخر", "اخرى" to "أخرى", "اخري" to "أخرى", "الاول" to "الأول",
    "الاخير" to "الأخير", "الافضل" to "الأفضل", "الاحسن" to "الأحسن",
    "الاكثر" to "الأكثر", "الاكبر" to "الأكبر", "الاهم" to "الأهم", "الان" to "الآن",
    "انترنت" to "إنترنت", "الانترنت" to "الإنترنت", "املائي" to "إملائي",
    "الاملائي" to "الإملائي", "الكتروني" to "إلكتروني", "الالكتروني" to "الإلكتروني",
    "انشاء" to "إنشاء", "اعادة" to "إعادة", "اضافة" to "إضافة", "اضافه" to "إضافة",
    "ادارة" to "إدارة", "اداره" to "إدارة", "اعدادات" to "إعدادات", "الاعدادات" to "الإعدادات",
    "ارسال" to "إرسال", "ايقاف" to "إيقاف", "اصلاح" to "إصلاح", "إستخدام" to "استخدام",
    "مشكله" to "مشكلة", "المشكله" to "المشكلة", "طريقه" to "طريقة", "الطريقه" to "الطريقة",
    "برمجه" to "برمجة", "واجهه" to "واجهة", "شاشه" to "شاشة", "صفحه" to "صفحة",
    "شركه" to "شركة", "خطه" to "خطة", "ميزه" to "ميزة", "فكره" to "فكرة",
    "صوره" to "صورة", "الصوره" to "الصورة", "رساله" to "رسالة", "الرساله" to "الرسالة",
    "مكالمه" to "مكالمة", "محادثه" to "محادثة", "دردشه" to "دردشة", "نقطه" to "نقطة",
    "مهمه" to "مهمة", "كلمه" to "كلمة", "جمله" to "جملة", "لغه" to "لغة",
    "عربيه" to "عربية", "انجليزيه" to "إنجليزية", "جميله" to "جميلة", "سريعه" to "سريعة",
    "ذكيه" to "ذكية", "احترافيه" to "احترافية", "تلقائيه" to "تلقائية", "مباشره" to "مباشرة",
    "دقيقه" to "دقيقة", "ساعه" to "ساعة", "ثانيه" to "ثانية", "نتيجه" to "نتيجة",
    "خدمه" to "خدمة", "منصه" to "منصة", "قائمه" to "قائمة", "نافذه" to "نافذة",
    "بطاقه" to "بطاقة", "أداه" to "أداة", "اداه" to "أداة", "شبكه" to "شبكة",
    "سرعه" to "سرعة", "جوده" to "جودة", "تجربه" to "تجربة", "عمليه" to "عملية",
    "صوتيه" to "صوتية", "نصيه" to "نصية", "تفاعليه" to "تفاعلية", "حقيقيه" to "حقيقية",
    "لاكن" to "لكن", "هاذا" to "هذا", "هاذه" to "هذه", "هاؤلاء" to "هؤلاء",
)

private data class PhraseFix(val regex: Regex, val replacement: String, val from: String, val to: String)

private val PHRASE_CORRECTIONS = listOf(
    PhraseFix(Regex("(?<=\\s|^)ان شاء الله(?=\\s|$)"), "إن شاء الله", "ان شاء الله", "إن شاء الله"),
    PhraseFix(Regex("(?<=\\s|^)إنشاء الله(?=\\s|$)"), "إن شاء الله", "إنشاء الله", "إن شاء الله"),
    PhraseFix(Regex("(?<=\\s|^)انشاء الله(?=\\s|$)"), "إن شاء الله", "انشاء الله", "إن شاء الله"),
    PhraseFix(Regex("(?<=\\s|^)ماشاء الله(?=\\s|$)"), "ما شاء الله", "ماشاء الله", "ما شاء الله"),
    PhraseFix(Regex("(?<=\\s|^)اول باول(?=\\s|$)"), "أول بأول", "اول باول", "أول بأول"),
    PhraseFix(Regex("(?<=\\s|^)أول باول(?=\\s|$)"), "أول بأول", "أول باول", "أول بأول"),
    PhraseFix(Regex("(?<=\\s|^)اول بأول(?=\\s|$)"), "أول بأول", "اول بأول", "أول بأول"),
    PhraseFix(Regex("(?<=\\s|^)السلام وعليكم(?=\\s|$)"), "السلام عليكم", "السلام وعليكم", "السلام عليكم"),
)

fun smartSpellCheckText(rawText: String, isCompleteSentence: Boolean = false): SmartSpellCheckResult {
    if (rawText.isBlank()) return SmartSpellCheckResult(rawText, rawText, emptyList(), false)
    val corrections = mutableListOf<SpellCorrectionItem>()
    val seen = mutableSetOf<String>()
    var text = rawText.replace(Regex("\\s{2,}"), " ")

    PHRASE_CORRECTIONS.forEach { fix ->
        if (fix.regex.containsMatchIn(text)) {
            text = fix.regex.replace(text, fix.replacement)
            val key = "${fix.from}->${fix.to}"
            if (seen.add(key)) corrections += SpellCorrectionItem(fix.from, fix.to)
        }
    }

    val tokens = text.split(" ")
    val fixedTokens = tokens.map { tok ->
        val lead = tok.takeWhile { it in ".,!?،؛:()\"'«»" }
        val tail = tok.takeLastWhile { it in ".,!?،؛:()\"'«»" }
        val core = tok.removePrefix(lead).removeSuffix(tail)
        val repl = ARABIC_WORD_CORRECTIONS[core]
        if (repl != null && repl != core) {
            val key = "$core->$repl"
            if (seen.add(key)) corrections += SpellCorrectionItem(core, repl)
            lead + repl + tail
        } else {
            tok
        }
    }
    var out = fixedTokens.joinToString(" ")
    if (isCompleteSentence) out = out.trim()
    return SmartSpellCheckResult(rawText, out, corrections, corrections.isNotEmpty())
}

private fun mergeCorrections(a: List<SpellCorrectionItem>, b: List<SpellCorrectionItem>): List<SpellCorrectionItem> {
    val out = mutableListOf<SpellCorrectionItem>()
    val seen = mutableSetOf<String>()
    for (item in a + b) {
        if (item.original.isBlank() || item.corrected.isBlank() || item.original == item.corrected) continue
        if (seen.add("${item.original}->${item.corrected}")) out += item
    }
    return out
}

// ───────────────────────── Live-call turn helpers (pure, unit-tested) ─────────────────────────
/** Status the overlay must return to after a turn finishes or is interrupted. */
fun liveCallStatusAfterTurn(isMicMuted: Boolean, activationMode: String, isPttPressed: Boolean): String =
    when {
        isMicMuted -> "muted"
        activationMode == "ptt" && !isPttPressed -> "ptt_idle"
        else -> "listening"
    }

/** Whether a press-and-hold gesture may start a Push-to-Talk burst right now. */
fun liveCallPttPressAllowed(activationMode: String, isMicMuted: Boolean, isProcessingTurn: Boolean): Boolean =
    activationMode == "ptt" && !isMicMuted && !isProcessingTurn

/**
 * Speech to send when recognition ends: committed text first, falling back to the latest
 * interim transcript so a quick PTT release before `onFinal` never drops what was said.
 */
fun liveCallEffectiveSpokenText(accumulated: String, fallbackInterim: String): String {
    val committed = accumulated.trim()
    if (committed.isNotEmpty()) return committed
    return fallbackInterim.trim()
}

/** Word-paced fallback wait while the streamed assistant text animates (no audio available). */
fun liveCallFallbackSpeechDelayMs(wordCount: Int, perWordMs: Long = 65L, capMs: Long = 1800L): Long =
    minOf(capMs, (wordCount.coerceAtLeast(0)) * perWordMs)

/** Generous upper bound for awaiting real TTS completion before the mic reopens. */
fun liveCallTtsWaitMs(wordCount: Int): Long =
    minOf(60_000L, 1_200L + (wordCount.coerceAtLeast(0)) * 450L)

/**
 * Auto-restart delay for the recognizer after `onEnded`, or null when it must stay stopped:
 * muted / busy / PTT never auto-restart; a clean end restarts fast; a transient STT error
 * retries once after a backoff and then surfaces an explicit error state instead of a dead mic.
 */
fun liveCallRestartDelayMs(
    hadError: Boolean,
    retryCount: Int,
    isMicMuted: Boolean,
    isProcessingTurn: Boolean,
    activationMode: String,
): Long? {
    if (isMicMuted || isProcessingTurn || activationMode != "auto") return null
    if (!hadError) return 600L
    return if (retryCount < 1) 2_000L else null
}

/**
 * Turn errors from real coroutine cancellation must propagate, never be swallowed or toasted.
 * Follows the repo convention ([isJobCancellation]): timeouts still surface as error toasts.
 */
fun liveCallShouldRethrowTurnError(e: Throwable): Boolean = e.isJobCancellation()

/** 402 / insufficient-balance failures must open the plans sheet, every other error just toasts. */
fun liveCallIsPaywallError(e: Throwable): Boolean {
    val api = e as? ApiError ?: return false
    return api.code == 402 || api.errorCode == Insufficient.CODE || api.insufficient != null
}

/** User-visible, vendor-neutral message for a failed live turn (Arabic-first). */
fun liveCallTurnErrorText(e: Throwable, en: Boolean): String {
    val fromServer = e.message?.let { brand(it) }?.trim().orEmpty()
    if (fromServer.isNotBlank()) return fromServer
    val api = e as? ApiError
    return when (api?.code) {
        401 -> if (en) "Please sign in to continue the call." else "يرجى تسجيل الدخول لمتابعة المكالمة."
        429 -> if (en) "Too many requests. Try again in a moment." else "طلبات كثيرة، حاول مجدداً بعد لحظات."
        else -> if (en) "Couldn't complete the turn. Try again." else "تعذّر إكمال الدور، حاول مجدداً."
    }
}

// ───────────────────────── G2-034: LiveCallDraftState & In-Thread Bubbles ─────────────────────────
data class LiveCallDraftState(
    val userText: String = "",
    val rawUserText: String = "",
    val userDraftText: String = userText,
    val corrections: List<SpellCorrectionItem> = emptyList(),
    val assistantText: String = "",
    val assistantStreamingText: String = assistantText,
    val status: String = "listening", // "listening" | "thinking" | "speaking" | "processing"
)

/**
 * 1:1 port of TextChatPanel.tsx:1486-1553 — Live On-Screen Voice Transcription & Smart Spell-Checking Bubble (أول بأول)
 * with exact emerald-400 (#34D399) / emerald-600 (#059669) ping, smart spellcheck badge, corrections list, and assistant processing/streaming states.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveCallDraftBubbles(draft: LiveCallDraftState, modifier: Modifier = Modifier) {
    val en = Lang.en
    val dark = IsDark
    val still = LocalStill.current || reducedMotion()
    val hasUser = draft.userDraftText.isNotBlank() || draft.status == "speaking" || draft.status == "processing" || draft.status == "listening"
    val hasAssistant = draft.status == "processing" || draft.status == "thinking" || draft.assistantStreamingText.isNotBlank()
    if (!hasUser && !hasAssistant) return

    val emerald = if (dark) Color(0xFF059669) else Color(0xFF34D399) // emerald-400 / dark:emerald-600
    val emeraldCorr = if (dark) Color(0xFF047857) else Color(0xFF6EE7B7) // emerald-300 / dark:emerald-700
    val inf = rememberInfiniteTransition(label = "live_ping")
    val pingScale by inf.animateFloat(1f, 2.2f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "ps")
    val pingAlpha by inf.animateFloat(0.85f, 0f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "pa")
    val pulseAlpha by inf.animateFloat(1f, 0.35f, infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse), label = "cu")

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (hasUser) {
            val bubbleBg = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
            val bubbleFg = if (dark) Color(0xFF18181B) else Color.White
            val bubbleBorder = if (dark) Color(0xCCE4E4E7) else Color(0xCC27272A)
            val chipBg = if (dark) Color(0x1A18181B) else Color(0x1AFFFFFF)
            val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Column(
                    Modifier
                        .widthIn(max = 320.dp)
                        .shadow(6.dp, shape)
                        .clip(shape)
                        .background(bubbleBg)
                        .border(1.dp, bubbleBorder, shape)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    // Header: emerald-400 ping + status + smart spellcheck badge
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            Modifier.weight(1f, fill = false),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(Modifier.size(12.dp), contentAlignment = Alignment.Center) {
                                if (!still) {
                                    Box(
                                        Modifier
                                            .size(8.dp)
                                            .graphicsLayer { scaleX = pingScale; scaleY = pingScale; alpha = pingAlpha }
                                            .clip(CircleShape)
                                            .background(emerald)
                                    )
                                }
                                Box(Modifier.size(8.dp).clip(CircleShape).background(emerald))
                            }
                            Text(
                                when (draft.status) {
                                    "processing", "thinking" -> if (en) "Smart spell-checking & replying..." else "عم يدقّق إملائياً ويرد..."
                                    else -> if (en) "Transcribing live..." else "عم يكتب كلامك أول بأول..."
                                },
                                color = emerald,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .background(chipBg)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(LuCheckCircle2, null, Modifier.size(12.dp), tint = emerald)
                            Text(
                                if (en) "Smart spellcheck" else "تدقيق إملائي ذكي",
                                color = if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }

                    // Live user transcript + pulsing emerald cursor
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            draft.userDraftText.ifBlank {
                                if (en) "Keep speaking... converting your voice to text live" else "كمّل حكي... عم يحوّل صوتك لنص فوراً"
                            },
                            Modifier.weight(1f, fill = false),
                            color = bubbleFg,
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(textDirection = TextDirection.Content),
                        )
                        Spacer(Modifier.width(5.dp))
                        Box(
                            Modifier
                                .size(width = 6.dp, height = 16.dp)
                                .graphicsLayer { alpha = if (still) 1f else pulseAlpha }
                                .clip(CircleShape)
                                .background(emerald)
                        )
                    }

                    // Smart spellcheck corrections chips (last 4)
                    if (draft.corrections.isNotEmpty()) {
                        Box(
                            Modifier
                                .padding(top = 8.dp, bottom = 8.dp)
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(if (dark) Color(0x2618181B) else Color(0x26FFFFFF))
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                if (en) "Auto-fixed:" else "تصحيح تلقائي:",
                                color = if (dark) Color(0xFF52525B) else Color(0xFFD4D4D8),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.CenterVertically),
                            )
                            draft.corrections.takeLast(4).forEach { item ->
                                Row(
                                    Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(chipBg)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        item.original,
                                        color = bubbleFg.copy(alpha = 0.65f),
                                        fontSize = 10.sp,
                                        textDecoration = TextDecoration.LineThrough,
                                    )
                                    Text(if (en) "→" else "←", color = bubbleFg.copy(alpha = 0.7f), fontSize = 10.sp)
                                    Text(
                                        item.corrected,
                                        color = emeraldCorr,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (hasAssistant) {
            val aBg = if (dark) Color(0xE618181B) else Color(0xFFFAFAFA)
            val aFg = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
            val aBorder = if (dark) Color(0xFF27272A) else Color(0xCCE4E4E7)
            val aShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 4.dp)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Column(
                    Modifier
                        .widthIn(max = 332.dp)
                        .clip(aShape)
                        .background(aBg)
                        .border(1.dp, aBorder, aShape)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        Modifier.padding(bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .graphicsLayer { alpha = if (still) 1f else pulseAlpha }
                                .clip(CircleShape)
                                .background(if (dark) Color.White else Color(0xFF18181B))
                        )
                        Text(
                            if (draft.assistantStreamingText.isNotBlank()) {
                                if (en) "Naje is speaking now..." else "ناجي عم يحكي هلق..."
                            } else {
                                if (en) "Naje is analyzing & replying..." else "ناجي عم يحلّل ويجاوب..."
                            },
                            color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    if (draft.assistantStreamingText.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                draft.assistantStreamingText,
                                Modifier.weight(1f, fill = false),
                                color = aFg,
                                fontSize = 14.sp,
                                lineHeight = 22.sp,
                                style = TextStyle(textDirection = TextDirection.Content),
                            )
                            Spacer(Modifier.width(5.dp))
                            Box(
                                Modifier
                                    .size(width = 6.dp, height = 16.dp)
                                    .graphicsLayer { alpha = if (still) 1f else pulseAlpha }
                                    .clip(CircleShape)
                                    .background(if (dark) Color.White else Color(0xFF18181B))
                            )
                        }
                    } else {
                        // 3 staggered bouncing dots
                        Row(
                            Modifier.padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for (i in 0..2) {
                                val bounce by inf.animateFloat(
                                    initialValue = 0f,
                                    targetValue = -5f,
                                    animationSpec = infiniteRepeatable(
                                        tween(450, delayMillis = i * 120, easing = FastOutSlowInEasing),
                                        RepeatMode.Reverse,
                                    ),
                                    label = "b$i",
                                )
                                Box(
                                    Modifier
                                        .size(6.dp)
                                        .graphicsLayer { translationY = if (still) 0f else bounce }
                                        .clip(CircleShape)
                                        .background(Color(0xFFA1A1AA))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── G2-034: NajeLiveCallOverlay Dock & Settings ─────────────────────────
private data class LiveVoiceOpt(val id: String, val label: String, val engineVoice: String, val descAr: String, val descEn: String)
private val OVERLAY_VOICES = listOf(
    LiveVoiceOpt("Ara", "Ara", "Zephyr", "صوت طبيعي ودافي ومتوازن", "Natural, warm & balanced"),
    LiveVoiceOpt("Sol", "Sol", "Puck", "صوت حيوي وودود وسريع البديهة", "Lively, friendly & quick"),
    LiveVoiceOpt("Nour", "Nour", "Kore", "صوت هادي وواضح ومريح", "Calm, clear & soothing"),
    LiveVoiceOpt("Rami", "Rami", "Charon", "صوت عميق وواثق ورزين", "Deep, confident & composed"),
    LiveVoiceOpt("Zaid", "Zaid", "Fenrir", "صوت قوي وحماسي ومعبّر", "Strong, energetic & expressive"),
)

private data class LivePersonaOpt(val id: String, val titleAr: String, val titleEn: String, val subAr: String? = null, val subEn: String? = null)
private val OVERLAY_PERSONAS = listOf(
    LivePersonaOpt("assistant", "مساعد", "Assistant"),
    LivePersonaOpt("therapist", "\"المعالج النفسي\"", "Supportive Listener"),
    LivePersonaOpt("storyteller", "راوي", "Storyteller"),
    LivePersonaOpt("kids_story", "وقت القصة", "Story Time", "أطفال", "Kids"),
    LivePersonaOpt("kids_trivia", "لعبة تريفيا", "Trivia", "أطفال", "Kids"),
    LivePersonaOpt("meditation", "تأمل", "Meditation"),
    LivePersonaOpt("doctor", "\"الطبيب\"", "Health Explainer"),
    LivePersonaOpt("conspiracy", "مؤامرة", "Fun Theories"),
)

private fun personaIcon(id: String): ImageVector = when (id) {
    "therapist" -> Icons.Outlined.Psychology
    "storyteller" -> Icons.Outlined.MenuBook
    "kids_story" -> Icons.Outlined.ChildCare
    "kids_trivia" -> Icons.Outlined.EmojiEvents
    "meditation" -> Icons.Outlined.SelfImprovement
    "doctor" -> Icons.Outlined.MedicalServices
    "conspiracy" -> Icons.Outlined.Public
    else -> Icons.Outlined.Lightbulb
}

/**
 * 1:1 port of AI Studio NajeLiveCallOverlay.tsx embedded in WebChatScreen:
 * - Real-time HUD card with emerald dot, smart spellcheck badge, corrections chips, live assistant stream
 * - Floating status pill ("تفضل" / listening / thinking / speaking / muted / PTT) with animated 5-bar equalizer
 * - 4-column control pills row (Camera, Speaker mute, Mic mute + 5 audio dots / PTT, Voice settings + persona badge)
 * - Bottom row: Red End-Call pill (#F25749) + compact inline input with live smartSpellCheckText
 * - Voice Settings bottom sheet ("إعدادات الصوت")
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NajeLiveCallOverlay(
    isActive: Boolean,
    preview: Boolean = false,
    onEndCall: () -> Unit,
    onTurnComplete: (userText: String, assistantText: String, corrections: List<SpellCorrectionItem>) -> Unit,
    onLiveDraftChange: (LiveCallDraftState?) -> Unit,
    onOpenAttachmentMenu: (() -> Unit)? = null,
    onOpenCamera: (() -> Unit)? = null,
    chatHistory: List<Pair<String, String>>,
    frameBase64: String = "",
) {
    if (!isActive) return
    val ctx = LocalContext.current
    val en = Lang.en
    val dark = IsDark
    val scope = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("naje_live_overlay", 0) }

    var callStatus by remember { mutableStateOf("listening") } // listening | thinking | speaking | muted | ptt_idle
    var isMicMuted by remember { mutableStateOf(false) }
    var isSpeakerMuted by remember { mutableStateOf(false) }
    var selectedVoiceId by remember { mutableStateOf(prefs.getString("voice", "Ara") ?: "Ara") }
    var selectedPersona by remember { mutableStateOf(prefs.getString("persona", "assistant") ?: "assistant") }
    var activationMode by remember { mutableStateOf(prefs.getString("activation", "auto") ?: "auto") }
    var voiceSpeed by remember { mutableFloatStateOf(prefs.getFloat("speed", 1.0f).coerceIn(0.5f, 2.0f)) }
    var audioOutputDevice by remember { mutableStateOf(prefs.getString("audio_output", "speaker") ?: "speaker") }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showVoicePicker by remember { mutableStateOf(false) }
    var isPttPressed by remember { mutableStateOf(false) }
    var isUserSpeakingNow by remember { mutableStateOf(false) }

    var inlineInput by remember { mutableStateOf("") }
    var liveTranscript by remember { mutableStateOf("") }
    var liveCorrections by remember { mutableStateOf<List<SpellCorrectionItem>>(emptyList()) }
    var liveAssistantStream by remember { mutableStateOf("") }
    var isProcessingTurn by remember { mutableStateOf(false) }
    var creditState by remember { mutableStateOf(initialLiveTurnCreditState(LiveBalance.value)) }
    val audioLevels = remember { mutableStateListOf(0.25f, 0.55f, 0.85f, 0.45f, 0.25f) }

    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var sttClient by remember { mutableStateOf<NajeSttStreamClient?>(null) }
    var accumulatedSpeech by remember { mutableStateOf("") }
    var streamJob by remember { mutableStateOf<Job?>(null) }
    // Completes when the current assistant-audio playback ends AND when stopPlayback()
    // interrupts it — stop() alone never fires OnCompletionListener, so without this the
    // turn coroutine would hang on done.await() forever after an interrupt/mute.
    var playbackDone by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }
    var turnJob by remember { mutableStateOf<Job?>(null) }
    var restartListenJob by remember { mutableStateOf<Job?>(null) }
    // Latest interim transcript kept as a fallback so a quick PTT release before onFinal
    // never drops what was said; cleared together with accumulatedSpeech.
    var lastInterimText by remember { mutableStateOf("") }
    var sttRetryCount by remember { mutableIntStateOf(0) }

    // Fresh closures for callbacks captured by pointerInput blocks and LaunchedEffects that
    // intentionally do NOT restart on every turn (avoids stale chat history / callbacks).
    val latestHistory by rememberUpdatedState(chatHistory)
    val latestOnTurnComplete by rememberUpdatedState(onTurnComplete)
    val latestOnLiveDraftChange by rememberUpdatedState(onLiveDraftChange)
    val latestOnEndCall by rememberUpdatedState(onEndCall)
    val latestIsActive by rememberUpdatedState(isActive)
    val latestFrameBase64 by rememberUpdatedState(frameBase64)

    // Original audio route, restored when the call overlay leaves.
    val origAudioMode = remember {
        runCatching {
            (ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as? AudioManager)?.mode
        }.getOrNull()
    }
    val origSpeakerOn = remember {
        runCatching {
            @Suppress("DEPRECATION")
            (ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as? AudioManager)?.isSpeakerphoneOn
        }.getOrNull()
    }

    fun applyAudioRoute() {
        val am = ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val targetType =
                    if (audioOutputDevice == "speaker") AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    else AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                am.availableCommunicationDevices.firstOrNull { it.type == targetType }?.let {
                    am.setCommunicationDevice(it)
                }
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = (audioOutputDevice == "speaker")
            }
        }
    }

    var hasAudioPerm by remember {
        mutableStateOf(preview || ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val audioPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasAudioPerm = granted
    }

    fun stopPlayback() {
        streamJob?.cancel()
        streamJob = null
        // Unblock any turn coroutine parked in done.await(): stop()/release() never fire
        // MediaPlayer completion/error listeners, so complete the gate explicitly here.
        playbackDone?.let { done -> if (!done.isCompleted) done.complete(Unit) }
        playbackDone = null
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        NajeSpeechReader.stop()
    }

    fun cancelTurn() {
        turnJob?.cancel()
        turnJob = null
    }

    fun stopRecognizer() {
        restartListenJob?.cancel()
        restartListenJob = null
        runCatching { sttClient?.cancel() }
        sttClient = null
        accumulatedSpeech = ""
        lastInterimText = ""
        isUserSpeakingNow = false
    }

    fun executeLiveTurn(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty() || isProcessingTurn) return
        // Drop any stale turn job before starting (normally already complete; the
        // isProcessingTurn guard above is the real single-turn gate).
        turnJob?.let { if (it.isActive) it.cancel() }
        turnJob = null
        isProcessingTurn = true
        stopRecognizer()
        stopPlayback()
        callStatus = "thinking"

        val initialSpell = smartSpellCheckText(trimmed, isCompleteSentence = true)
        val mergedInitial = mergeCorrections(liveCorrections, initialSpell.corrections)
        liveTranscript = initialSpell.correctedText
        liveCorrections = mergedInitial
        liveAssistantStream = ""
        latestOnLiveDraftChange(
            LiveCallDraftState(
                userText = initialSpell.correctedText,
                rawUserText = trimmed,
                userDraftText = initialSpell.correctedText,
                corrections = mergedInitial,
                status = "processing",
            )
        )

        if (preview) {
            isProcessingTurn = false
            return
        }

        val voiceObj = OVERLAY_VOICES.firstOrNull { it.id == selectedVoiceId } ?: OVERLAY_VOICES.first()
        turnJob = scope.launch {
            val thisTurn = coroutineContext[Job]
            var paywallEnded = false
            try {
                val histArr = JSONArray().apply {
                    latestHistory.takeLast(10).forEach { (r, c) ->
                        put(JSONObject().put("role", r).put("content", c.take(1500)))
                    }
                }
                val payload = JSONObject()
                    .put("text", initialSpell.correctedText)
                    .put("audioBase64", "")
                    .put("audioMimeType", "audio/webm")
                    .put("frameBase64", latestFrameBase64)
                    .put("voice", voiceObj.engineVoice)
                    .put("persona", selectedPersona)
                    .put("history", histArr)
                    .put("isGreeting", false)

                val data = withContext(Dispatchers.IO) { Backend.call("/api/naje-live-turn", payload) }
                creditState = applyLiveTurnCredit(creditState, data)
                creditState.remaining?.let { LiveBalance.set(it) }

                val serverUserText = data.optStr("userTranscript").ifBlank { initialSpell.correctedText }.trim()
                val replyText = data.optStr("replyText").trim()
                if (data.optBoolean("silent", false) || serverUserText.isEmpty() || replyText.isEmpty()) {
                    latestOnLiveDraftChange(null)
                    return@launch
                }

                val serverCorrs = buildList {
                    val arr = data.optJSONArray("corrections")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            add(SpellCorrectionItem(o.optStr("original"), o.optStr("corrected")))
                        }
                    }
                }
                val finalSpell = smartSpellCheckText(serverUserText, isCompleteSentence = true)
                val finalUserText = finalSpell.correctedText.ifBlank { serverUserText }
                val allCorrs = mergeCorrections(mergeCorrections(mergedInitial, serverCorrs), finalSpell.corrections)
                liveTranscript = finalUserText
                liveCorrections = allCorrs

                // Stream Naje's response word-by-word while speaking
                val words = replyText.split(Regex("\\s+")).filter { it.isNotBlank() }
                callStatus = "speaking"
                streamJob = scope.launch {
                    var idx = 0
                    while (idx < words.size) {
                        idx = minOf(words.size, idx + 2)
                        val partial = words.take(idx).joinToString(" ")
                        liveAssistantStream = partial
                        latestOnLiveDraftChange(
                            LiveCallDraftState(
                                userText = finalUserText,
                                rawUserText = trimmed,
                                userDraftText = finalUserText,
                                corrections = allCorrs,
                                assistantText = partial,
                                assistantStreamingText = partial,
                                status = "speaking",
                            )
                        )
                        delay(110)
                    }
                }

                val audioUrl = data.optStr("audioDataUrl").takeIf { it.isNotBlank() }
                val speakerMutedNow = isSpeakerMuted
                val speedNow = voiceSpeed
                if (audioUrl != null && !speakerMutedNow) {
                    applyAudioRoute()
                    val done = CompletableDeferred<Unit>()
                    playbackDone = done
                    val played = withContext(Dispatchers.IO) {
                        var mp: MediaPlayer? = null
                        var tmp: File? = null
                        try {
                            val rawB64 = audioUrl.substringAfter(",")
                            val bytes = Base64.decode(rawB64, Base64.DEFAULT)
                            val ext = if (audioUrl.contains("mpeg") || audioUrl.contains("mp3")) "mp3" else "wav"
                            tmp = File(ctx.cacheDir, "naje_live_${System.currentTimeMillis()}.$ext")
                                .apply { writeBytes(bytes) }
                            val file = tmp
                            mp = MediaPlayer().apply {
                                setAudioAttributes(
                                    AudioAttributes.Builder()
                                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                        .build()
                                )
                                setDataSource(file.absolutePath)
                                setOnPreparedListener {
                                    runCatching { it.playbackParams = it.playbackParams.setSpeed(speedNow) }
                                    it.start()
                                }
                                setOnCompletionListener { done.complete(Unit) }
                                setOnErrorListener { _, _, _ -> done.complete(Unit); true }
                                prepareAsync()
                            }
                            val player = mp
                            // Compose state is owned by the main thread; keep IO work off it.
                            withContext(Dispatchers.Main) { mediaPlayer = player }
                            // Completed by the player listeners on natural/error end, and by
                            // stopPlayback() on interrupt/mute — never hangs the turn again.
                            done.await()
                            true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            false
                        } finally {
                            withContext(NonCancellable) {
                                runCatching { mp?.release() }
                                withContext(Dispatchers.Main) {
                                    if (mediaPlayer === mp) mediaPlayer = null
                                }
                                runCatching { tmp?.delete() }
                            }
                        }
                    }
                    if (playbackDone === done) playbackDone = null
                    if (!played) delay(liveCallFallbackSpeechDelayMs(words.size))
                } else if (!speakerMutedNow) {
                    // No server audio: speak the reply with on-device TTS at the chosen speed
                    // and await REAL completion, so the mic never reopens over Naje's voice
                    // (that self-hearing loop drained points with phantom user turns).
                    val ttsDone = CompletableDeferred<Unit>()
                    NajeSpeechReader.speak(ctx, -999L, replyText, speedNow) {
                        if (!ttsDone.isCompleted) ttsDone.complete(Unit)
                    }
                    withTimeoutOrNull(liveCallTtsWaitMs(words.size)) { ttsDone.await() }
                    NajeSpeechReader.stopIfCurrent(-999L)
                } else {
                    delay(liveCallFallbackSpeechDelayMs(words.size))
                }

                streamJob?.cancel()
                liveAssistantStream = replyText
                latestOnLiveDraftChange(null)
                latestOnTurnComplete(finalUserText, replyText, allCorrs)
            } catch (e: Exception) {
                e.rethrowIfJobCancelled()
                val decision = decideLiveTurnErrorAction(e, creditState)
                creditState = decision.updatedCredit
                if (decision.endGracefullyWithPlans) {
                    paywallEnded = true
                    stopRecognizer()
                    stopPlayback()
                    decision.insufficient?.let { PayGate.reason = it }
                    PayGate.show = true
                    latestOnLiveDraftChange(null)
                    latestOnEndCall()
                } else {
                    Toast.makeText(ctx, liveCallTurnErrorText(e, en), Toast.LENGTH_SHORT).show()
                    latestOnLiveDraftChange(null)
                }
            } finally {
                // Cancellation (interrupt/end-call) must still reset the gate: run the reset
                // non-cancellably so isProcessingTurn can never stick at true.
                withContext(NonCancellable) {
                    streamJob?.cancel()
                    streamJob = null
                    // Only the owning turn clears the slot; a newer turn may have replaced it.
                    if (turnJob === thisTurn) turnJob = null
                    if (paywallEnded) {
                        isProcessingTurn = false
                        callStatus = "ended"
                    } else {
                        delay(280)
                        isProcessingTurn = false
                        liveTranscript = ""
                        liveCorrections = emptyList()
                        liveAssistantStream = ""
                        callStatus = liveCallStatusAfterTurn(isMicMuted, activationMode, isPttPressed)
                    }
                }
            }
        }
    }

    fun startSpeechListen() {
        if (preview || isMicMuted || isProcessingTurn || !hasAudioPerm) return
        // Never listen over Naje's own voice: make sure no TTS fallback is still playing.
        NajeSpeechReader.stop()
        stopRecognizer()
        accumulatedSpeech = ""
        lastInterimText = ""
        var hadErr = false
        val client = NajeSttStreamClient(
            ctx = ctx,
            scope = scope,
            silenceAfterSpeechMs = if (activationMode == "ptt") 8000L else 1500L,
            initialSilenceTimeoutMs = if (activationMode == "ptt") 15_000L else 10_000L,
            onState = { activeNow, _ ->
                if (activeNow && !isProcessingTurn) callStatus = "listening"
            },
            onLevel = { lvl ->
                val norm = lvl.coerceIn(0.15f, 1f)
                for (i in 0 until 5) {
                    audioLevels[i] = (norm * (0.65f + ((i + 1) % 3) * 0.18f)).coerceIn(0.15f, 1f)
                }
            },
            onInterim = { partial ->
                if (partial.isNotBlank() && !isProcessingTurn) {
                    isUserSpeakingNow = true
                    lastInterimText = partial
                    sttRetryCount = 0
                    val merged = joinDictationText(accumulatedSpeech, partial)
                    val spell = smartSpellCheckText(merged, isCompleteSentence = false)
                    liveTranscript = spell.correctedText
                    liveCorrections = mergeCorrections(liveCorrections, spell.corrections)
                    latestOnLiveDraftChange(
                        LiveCallDraftState(
                            userText = spell.correctedText,
                            rawUserText = merged,
                            userDraftText = spell.correctedText,
                            corrections = liveCorrections,
                            status = "listening",
                        )
                    )
                }
            },
            onFinal = { finalChunk ->
                if (finalChunk.isNotBlank() && !isProcessingTurn) {
                    accumulatedSpeech = joinDictationText(accumulatedSpeech, finalChunk)
                    lastInterimText = ""
                    sttRetryCount = 0
                    val spell = smartSpellCheckText(accumulatedSpeech, isCompleteSentence = true)
                    liveTranscript = spell.correctedText
                    liveCorrections = mergeCorrections(liveCorrections, spell.corrections)
                    latestOnLiveDraftChange(
                        LiveCallDraftState(
                            userText = spell.correctedText,
                            rawUserText = accumulatedSpeech,
                            userDraftText = spell.correctedText,
                            corrections = liveCorrections,
                            status = "listening",
                        )
                    )
                }
            },
            onError = { errMsg, lostTranscript ->
                hadErr = true
                isUserSpeakingNow = false
                // Same no-drop rule as the composer path: keep the last interim the error path never promoted.
                if (lostTranscript.isNotBlank() && !isProcessingTurn) {
                    accumulatedSpeech = joinDictationText(accumulatedSpeech, lostTranscript)
                }
                Toast.makeText(ctx, errMsg, Toast.LENGTH_SHORT).show()
            },
            onEnded = { _ ->
                isUserSpeakingNow = false
                // Fall back to the latest interim text: a quick PTT release (or an STT
                // error flush) may arrive before onFinal, and that speech is still valid.
                val spoken = liveCallEffectiveSpokenText(accumulatedSpeech, lastInterimText)
                accumulatedSpeech = ""
                lastInterimText = ""
                if (spoken.isNotEmpty() && !isProcessingTurn) {
                    sttRetryCount = 0
                    executeLiveTurn(spoken)
                } else {
                    if (spoken.isEmpty()) {
                        liveTranscript = ""
                        liveCorrections = emptyList()
                        latestOnLiveDraftChange(null)
                    }
                    val modeNow = activationMode
                    val restartDelay = liveCallRestartDelayMs(
                        hadError = hadErr,
                        retryCount = sttRetryCount,
                        isMicMuted = isMicMuted,
                        isProcessingTurn = isProcessingTurn,
                        activationMode = modeNow,
                    )
                    if (hadErr) sttRetryCount++
                    if (restartDelay != null && latestIsActive) {
                        callStatus = "listening"
                        restartListenJob?.cancel()
                        restartListenJob = scope.launch {
                            delay(restartDelay)
                            if (latestIsActive && !isMicMuted && !isProcessingTurn && activationMode == "auto") {
                                startSpeechListen()
                            }
                        }
                    } else {
                        callStatus = when {
                            isMicMuted -> "muted"
                            modeNow == "ptt" && !isPttPressed -> "ptt_idle"
                            hadErr -> "error"
                            else -> liveCallStatusAfterTurn(isMicMuted, modeNow, isPttPressed)
                        }
                    }
                }
            },
        )
        sttClient = client
        client.start(language = if (en) "en-US" else "ar-PS")
    }

    // Microphone permission is requested once per call mount — never again on unrelated
    // state flips (sends, mode switches, mute toggles), which used to re-prompt endlessly.
    LaunchedEffect(isActive) {
        if (isActive && !preview && !hasAudioPerm) {
            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(isActive, hasAudioPerm, isMicMuted, activationMode, isProcessingTurn) {
        if (preview || !isActive) return@LaunchedEffect
        if (!hasAudioPerm) {
            stopRecognizer()
            callStatus = "permission_denied"
        } else if (callStatus == "error" || callStatus == "ended") {
            // Explicit failure state: stays put until the user taps the pill to retry,
            // instead of pretending to listen on a dead mic.
        } else if (!isMicMuted && !isProcessingTurn && activationMode == "auto") {
            startSpeechListen()
        } else if (isMicMuted) {
            stopRecognizer()
            callStatus = "muted"
        } else if (activationMode == "ptt" && !isPttPressed) {
            stopRecognizer()
            callStatus = "ptt_idle"
        }
    }

    // Idle equalizer sway when listening/speaking
    val stillDock = LocalStill.current
    val appLayoutDir = LocalLayoutDirection.current
    LaunchedEffect(callStatus, isActive, stillDock) {
        if (stillDock) return@LaunchedEffect
        var tick = 0
        while (isActive) {
            delay(130)
            tick++
            if (callStatus == "listening" || callStatus == "speaking") {
                for (i in 0 until 5) {
                    val wave = kotlin.math.abs(kotlin.math.sin((tick * 0.45 + i * 0.85)))
                    audioLevels[i] = (0.25f + wave.toFloat() * 0.7f).coerceIn(0.2f, 1f)
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopRecognizer()
            stopPlayback()
            cancelTurn()
            latestOnLiveDraftChange(null)
            // Restore the system audio route we may have changed for the call.
            runCatching {
                val am = ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as? AudioManager
                if (am != null) {
                    origAudioMode?.let { am.mode = it }
                    origSpeakerOn?.let { wasOn ->
                        @Suppress("DEPRECATION")
                        am.isSpeakerphoneOn = wasOn
                    }
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        runCatching { am.clearCommunicationDevice() }
                    }
                }
            }
        }
    }
    val overlayLifecycleOwner = LocalLifecycleOwner.current
    val curEndOverlay = rememberUpdatedState {
        stopRecognizer()
        stopPlayback()
        cancelTurn()
        latestOnLiveDraftChange(null)
        latestOnEndCall()
    }
    DisposableEffect(overlayLifecycleOwner, preview) {
        val obs = LifecycleEventObserver { _, event ->
            if (liveShouldEndOnBackground(event == Lifecycle.Event.ON_STOP, started = true, preview = preview)) {
                curEndOverlay.value()
            }
        }
        overlayLifecycleOwner.lifecycle.addObserver(obs)
        onDispose { overlayLifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val activeVoiceObj = OVERLAY_VOICES.firstOrNull { it.id == selectedVoiceId } ?: OVERLAY_VOICES.first()
    val statusLabel = when {
        isMicMuted -> if (en) "Mic muted" else "الميكروفون مكتوم"
        !hasAudioPerm || callStatus == "permission_denied" ->
            if (en) "Mic permission needed — tap to allow" else "يلزم إذن الميكروفون — اضغط للسماح"
        callStatus == "thinking" -> if (en) "Naje is thinking..." else "ناجي عم يفكّر..."
        callStatus == "speaking" -> if (en) "Naje is speaking..." else "ناجي عم يحكي..."
        callStatus == "error" ->
            if (en) "Listening failed — tap to retry" else "تعذّر الاستماع — اضغط لإعادة المحاولة"
        activationMode == "ptt" && !isPttPressed -> if (en) "Hold to speak" else "اضغط مطوّلاً للحكي"
        isUserSpeakingNow -> if (en) "Listening & transcribing..." else "عم يسمعك ويكتب..."
        else -> if (en) "Go ahead" else "تفضل"
    }

    val pillBg = if (dark) Color(0xE627272A) else Color(0xFFF4F4F5)
    val pillFg = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val orangeActive = Color(0xFFF95700)

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Real-Time On-Screen Speech & Smart Spell-Check HUD Card
        AnimatedVisibility(
            visible = liveTranscript.isNotBlank() || isUserSpeakingNow || liveAssistantStream.isNotBlank(),
            enter = fadeIn(tween(150)) + slideInVertically { it / 4 },
            exit = fadeOut(tween(120)) + slideOutVertically { it / 4 },
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 576.dp)
                    .padding(bottom = 12.dp)
                    .shadow(8.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (dark) Color(0xF218181B) else Color(0xF2FFFFFF))
                    .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF10B981)))
                        Text(
                            if (callStatus == "speaking") {
                                if (en) "Naje live reply" else "رد ناجي المباشر"
                            } else {
                                if (en) "Transcribing live" else "كتابة كلامك أول بأول"
                            },
                            color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5))
                            .border(1.dp, if (dark) Color(0xFF3F3F46) else Color(0xCCE4E4E7), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(LuCheck, null, Modifier.size(12.dp), tint = if (dark) Color(0xFF34D399) else Color(0xFF059669))
                        Text(
                            if (en) "Smart spellcheck" else "تدقيق إملائي ذكي",
                            color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Text(
                    liveTranscript.ifBlank { if (en) "Listening to your voice..." else "عم يلتقط كلامك ويكتبه فوراً..." },
                    color = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )

                if (liveCorrections.isNotEmpty()) {
                    Box(Modifier.padding(vertical = 6.dp).fillMaxWidth().height(1.dp).background(if (dark) Color(0xCC27272A) else Color(0xFFF4F4F5)))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            if (en) "Auto-fixed:" else "تم التصحيح تلقائياً:",
                            color = W.muted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                        liveCorrections.takeLast(4).forEach { corr ->
                            Row(
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (dark) Color(0x66022C22) else Color(0xFFECFDF5))
                                    .border(1.dp, if (dark) Color(0x80065F46) else Color(0xB3A7F3D0), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    corr.original,
                                    color = if (dark) Color(0x996EE7B7) else Color(0x99065F46),
                                    fontSize = 11.sp,
                                    textDecoration = TextDecoration.LineThrough,
                                )
                                Text(if (en) "→" else "←", color = if (dark) Color(0xFF6EE7B7) else Color(0xFF065F46), fontSize = 11.sp)
                                Text(
                                    corr.corrected,
                                    color = if (dark) Color(0xFF6EE7B7) else Color(0xFF065F46),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                if (liveAssistantStream.isNotBlank()) {
                    Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(1.dp).background(if (dark) Color(0xFF27272A) else Color(0xB3E4E4E7)))
                    Text(
                        (if (en) "Naje: " else "ناجي: ") + liveAssistantStream,
                        color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                    )
                }
            }
        }

        // Compact live credit indicator (used + remaining)
        LiveCreditBadge(
            used = creditState.usedThisCall,
            remaining = creditState.remaining,
            low = creditState.low,
            modifier = Modifier.padding(bottom = 8.dp),
            en = en,
        )
        if (creditState.low) {
            LiveLowBalanceNotice(
                secondsLeft = null,
                modifier = Modifier.padding(bottom = 8.dp),
                en = en,
            )
        }

        // Floating "تفضل" Status Pill with 5 Equalizer Bars
        Row(
            Modifier
                .padding(bottom = 14.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(if (dark) Color(0xFF18181B) else Color.White)
                .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7), CircleShape)
                // Key is Unit so status/mute/mode flips never cancel tryAwaitRelease()
                // mid-press and strand isPttPressed=true with the recorder never stopped.
                // Fresh values are read from state at gesture time; cleanup always runs via try/finally.
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            val startedPtt =
                                liveCallPttPressAllowed(activationMode, isMicMuted, isProcessingTurn) &&
                                    livePttPressShouldStart(activationMode == "ptt", isMicMuted, callStatus == "speaking")
                            if (startedPtt) {
                                try {
                                    isPttPressed = true
                                    startSpeechListen()
                                    tryAwaitRelease()
                                } finally {
                                    isPttPressed = false
                                    runCatching { sttClient?.stop() }
                                }
                            }
                        },
                        onTap = {
                            when {
                                !hasAudioPerm || callStatus == "permission_denied" -> {
                                    audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                                callStatus == "error" -> {
                                    sttRetryCount = 0
                                    callStatus = "listening"
                                    startSpeechListen()
                                }
                                callStatus == "speaking" -> {
                                    stopPlayback()
                                    callStatus = "listening"
                                    startSpeechListen()
                                }
                                isMicMuted -> {
                                    isMicMuted = false
                                    callStatus = "listening"
                                    if (activationMode == "auto" && !isProcessingTurn) {
                                        startSpeechListen()
                                    }
                                }
                                activationMode == "auto" && !isProcessingTurn -> {
                                    startSpeechListen()
                                }
                            }
                        },
                    )
                }
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.height(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.5.dp),
            ) {
                val activeAnim = hasAudioPerm && (callStatus == "listening" || callStatus == "speaking")
                for (i in 0 until 5) {
                    val hDp = if (activeAnim) maxOf(4f, audioLevels[i] * 16f).dp else 4.dp
                    Box(Modifier.width(2.2.dp).height(hDp).clip(CircleShape).background(if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)))
                }
            }
            Text(
                statusLabel,
                color = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // 4 Main Control Pills Row (dir="ltr" matching NajeLiveCallOverlay.tsx:1233)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 1. Camera / Video button (visibly disabled when no callback is wired).
            val cameraEnabled = onOpenCamera != null
            Box(
                Modifier
                    .weight(1f)
                    .height(52.dp)
                    .pressScale(.95f)
                    .clip(CircleShape)
                    .background(pillBg)
                    .alpha(if (cameraEnabled) 1f else 0.4f)
                    .clickable(enabled = cameraEnabled) { onOpenCamera?.invoke() }
                    .semantics {
                        role = Role.Button
                        contentDescription = if (en) "Camera" else "الكاميرا"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Videocam, null, Modifier.size(20.dp), tint = pillFg)
            }

            // 2. Speaker Mute / Unmute
            Box(
                Modifier
                    .weight(1f)
                    .height(52.dp)
                    .pressScale(.95f)
                    .clip(CircleShape)
                    .background(if (isSpeakerMuted) orangeActive else pillBg)
                    .clickable {
                        isSpeakerMuted = !isSpeakerMuted
                        if (isSpeakerMuted) stopPlayback()
                    }
                    .semantics {
                        role = Role.Button
                        contentDescription = if (isSpeakerMuted) tr(R.string.cp_unmute_spoken) else tr(R.string.cp_mute_spoken)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (isSpeakerMuted) LuVolumeX else LuVolume2, null, Modifier.size(20.dp), tint = if (isSpeakerMuted) Color.White else pillFg)
            }

            // 3. Mic Mute / Unmute (with 5 dots underneath when unmuted)
            Box(
                Modifier
                    .weight(1f)
                    .height(52.dp)
                    .pressScale(.95f)
                    .clip(CircleShape)
                    .background(
                        when {
                            isMicMuted -> orangeActive
                            isPttPressed -> W.ink
                            else -> pillBg
                        }
                    )
                    // Key is Unit so status/mute/mode flips never cancel tryAwaitRelease()
                    // mid-press and strand isPttPressed=true with the recorder never stopped.
                    // Fresh values are read from state at gesture time; cleanup always runs via try/finally.
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                val startedPtt =
                                    liveCallPttPressAllowed(activationMode, isMicMuted, isProcessingTurn) &&
                                        livePttPressShouldStart(activationMode == "ptt", isMicMuted, callStatus == "speaking")
                                if (startedPtt) {
                                    try {
                                        isPttPressed = true
                                        startSpeechListen()
                                        tryAwaitRelease()
                                    } finally {
                                        isPttPressed = false
                                        runCatching { sttClient?.stop() }
                                    }
                                }
                            },
                            onTap = {
                                // Tapping always unmutes — including in PTT mode, where the old
                                // auto-only guard could strand the user muted with no way out.
                                if (isMicMuted) {
                                    isMicMuted = false
                                    callStatus = "listening"
                                    if (activationMode == "auto" && !isProcessingTurn) {
                                        startSpeechListen()
                                    }
                                } else if (activationMode == "auto") {
                                    isMicMuted = true
                                    stopRecognizer()
                                    callStatus = "muted"
                                }
                            },
                        )
                    }
                    .semantics {
                        role = Role.Button
                        contentDescription = if (isMicMuted) (if (en) "Unmute mic" else "إلغاء كتم الميكروفون") else (if (en) "Mute mic" else "كتم الميكروفون")
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (isMicMuted) {
                    Icon(Icons.Outlined.MicOff, null, Modifier.size(20.dp), tint = Color.White)
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(LuMic, null, Modifier.size(18.dp), tint = if (isPttPressed) W.inverse else pillFg)
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (i in 0 until 5) {
                                val lit = callStatus == "listening" && audioLevels[i] > 0.32f
                                Box(
                                    Modifier
                                        .size(3.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isPttPressed -> W.inverse
                                                lit -> if (dark) Color.White else Color(0xFF18181B)
                                                else -> if (dark) Color(0x9971717A) else Color(0x99A1A1AA)
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
            }

            // 4. Voice Settings Button with active Persona badge
            Box(Modifier.weight(1f).height(52.dp)) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .pressScale(.95f)
                        .clip(CircleShape)
                        .background(pillBg)
                        .clickable { showSettingsSheet = true }
                        .semantics {
                            role = Role.Button
                            contentDescription = if (en) "Voice & persona settings" else "إعدادات الصوت والشخصية"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LuSettings, null, Modifier.size(20.dp), tint = pillFg)
                }
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .offset(x = 6.dp, y = (-3).dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (dark) Color(0xFF18181B) else Color.White)
                        .border(1.dp, if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        personaIcon(selectedPersona),
                        null,
                        Modifier.size(12.dp),
                        tint = pillFg,
                    )
                }
            }
        }

        // Bottom Row: Red End-Call Pill (#F25749) + Compact Inline Input ("اسأل عن أي شيء")
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .height(48.dp)
                    .pressScale(.95f)
                    .clip(CircleShape)
                    .background(Color(0xFFF25749))
                    .clickable {
                        stopRecognizer()
                        stopPlayback()
                        cancelTurn()
                        latestOnLiveDraftChange(null)
                        latestOnEndCall()
                    }
                    .padding(horizontal = 24.dp)
                    .semantics {
                        role = Role.Button
                        contentDescription = if (en) "End call" else "إنهاء المكالمة"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.PhoneDisabled, null, Modifier.size(20.dp), tint = Color.White)
            }

            CompositionLocalProvider(LocalLayoutDirection provides appLayoutDir) {
            Row(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(pillBg)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (inlineInput.isEmpty()) {
                        Text(
                            if (en) "Ask anything (smart spellcheck)" else "اسأل عن أي شيء (مع تدقيق إملائي ذكي)",
                            color = W.muted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = inlineInput,
                        onValueChange = { valStr ->
                            val hasBoundary = valStr.endsWith(" ") || valStr.lastOrNull() in listOf('،', '؟', '!', '.')
                            if (hasBoundary) {
                                val trailing = valStr.takeLastWhile { it.isWhitespace() }
                                val checked = smartSpellCheckText(valStr.trimEnd(), isCompleteSentence = false)
                                inlineInput = checked.correctedText + trailing
                                liveTranscript = checked.correctedText
                                if (checked.corrections.isNotEmpty()) {
                                    liveCorrections = mergeCorrections(liveCorrections, checked.corrections)
                                }
                                onLiveDraftChange(
                                    LiveCallDraftState(
                                        userText = checked.correctedText,
                                        rawUserText = valStr.trim(),
                                        userDraftText = checked.correctedText,
                                        corrections = liveCorrections,
                                        status = "listening",
                                    )
                                )
                            } else {
                                inlineInput = valStr
                                val previewSpell = smartSpellCheckText(valStr, isCompleteSentence = false)
                                liveTranscript = previewSpell.correctedText
                                if (previewSpell.corrections.isNotEmpty()) liveCorrections = previewSpell.corrections
                                if (valStr.isNotBlank()) {
                                    onLiveDraftChange(
                                        LiveCallDraftState(
                                            userText = previewSpell.correctedText,
                                            rawUserText = valStr,
                                            userDraftText = previewSpell.correctedText,
                                            corrections = previewSpell.corrections,
                                            status = "listening",
                                        )
                                    )
                                } else if (!isUserSpeakingNow && !isProcessingTurn) {
                                    liveTranscript = ""
                                    liveCorrections = emptyList()
                                    onLiveDraftChange(null)
                                }
                            }
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = pillFg,
                            fontSize = 14.sp,
                            fontFamily = FontFamily.Default,
                            textDirection = TextDirection.Content,
                        ),
                        cursorBrush = SolidColor(W.ink),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            val t = inlineInput.trim()
                            if (t.isNotEmpty()) {
                                val checked = smartSpellCheckText(t, isCompleteSentence = true)
                                inlineInput = ""
                                executeLiveTurn(checked.correctedText)
                            }
                        }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (inlineInput.isNotBlank()) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(W.ink)
                            .clickable {
                                val t = inlineInput.trim()
                                if (t.isNotEmpty()) {
                                    val checked = smartSpellCheckText(t, isCompleteSentence = true)
                                    inlineInput = ""
                                    executeLiveTurn(checked.correctedText)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuArrowUpBold, if (en) "Send" else "إرسال", Modifier.size(16.dp), tint = W.inverse)
                    }
                } else {
                    // Dead when neither callback is wired: visibly disabled instead of a
                    // tappable button that silently does nothing.
                    val attachEnabled = onOpenAttachmentMenu != null || onOpenCamera != null
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .alpha(if (attachEnabled) 1f else 0.4f)
                            .clickable(enabled = attachEnabled) { onOpenAttachmentMenu?.invoke() ?: onOpenCamera?.invoke() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuPlus, if (en) "Add attachment" else "إضافة مرفق", Modifier.size(18.dp), tint = W.icon)
                    }
                }
            }
            }
        }
        }
    }

    // Voice Settings Bottom Sheet ("إعدادات الصوت")
    if (showSettingsSheet) {
        Dialog(
            onDismissRequest = { showSettingsSheet = false; showVoicePicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
                    .clickable(remember { MutableInteractionSource() }, null) { showSettingsSheet = false; showVoicePicker = false },
                contentAlignment = Alignment.BottomCenter,
            ) {
                val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                val sheetBg = if (dark) Color(0xFF18181B) else Color(0xFFF4F4F6)
                val cardBg = if (dark) Color(0xE627272A) else Color.White

                Column(
                    Modifier
                        .fillMaxWidth()
                        .widthIn(max = 512.dp)
                        .clip(sheetShape)
                        .background(sheetBg)
                        .clickable(remember { MutableInteractionSource() }, null) {}
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(40.dp, 5.dp).clip(CircleShape).background(if (dark) Color(0xFF3F3F46) else Color(0xFFD4D4D8)))
                    }
                    Text(
                        if (en) "Voice Settings" else "إعدادات الصوت",
                        Modifier.fillMaxWidth(),
                        color = pillFg,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )

                    // 1. Voice Picker Card
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .clickable { showVoicePicker = !showVoicePicker }
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(if (en) "Voice" else "الصوت", color = pillFg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(activeVoiceObj.label, color = W.icon, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Icon(if (showVoicePicker) LuChevronDown else LuChevronLeft, null, Modifier.size(16.dp), tint = W.icon)
                            }
                        }
                        AnimatedVisibility(showVoicePicker) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cardBg)
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                OVERLAY_VOICES.forEach { v ->
                                    val isSel = v.id == selectedVoiceId
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isSel) W.ink else Color.Transparent)
                                            .clickable {
                                                selectedVoiceId = v.id
                                                prefs.edit().putString("voice", v.id).apply()
                                                showVoicePicker = false
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(v.label, color = if (isSel) W.inverse else pillFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                            Text(
                                                if (en) v.descEn else v.descAr,
                                                color = if (isSel) W.inverse.copy(alpha = 0.7f) else W.muted,
                                                fontSize = 12.sp,
                                            )
                                        }
                                        if (isSel) Icon(LuCheck, null, Modifier.size(16.dp), tint = W.inverse)
                                    }
                                }
                            }
                        }
                    }

                    // 2. Persona Horizontal Carousel
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (en) "Persona" else "الشخصية", color = pillFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OVERLAY_PERSONAS.forEach { p ->
                                val isSel = p.id == selectedPersona
                                Row(
                                    Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(cardBg)
                                        .border(if (isSel) 2.dp else 1.dp, if (isSel) W.ink else Color.Transparent, RoundedCornerShape(16.dp))
                                        .clickable {
                                            selectedPersona = p.id
                                            prefs.edit().putString("persona", p.id).apply()
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(personaIcon(p.id), null, Modifier.size(18.dp), tint = pillFg)
                                    Text(if (en) p.titleEn else p.titleAr, color = pillFg, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    val sub = if (en) p.subEn else p.subAr
                                    if (sub != null) {
                                        Text(sub, color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }

                    // 3. Activation Mode (Default / Push-to-Talk)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (en) "Voice Activation" else "تفعيل الصوت", color = pillFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            listOf("auto" to (if (en) "Default" else "الافتراضي"), "ptt" to (if (en) "Push to Talk" else "اضغط للكلام")).forEach { (id, lbl) ->
                                val isSel = activationMode == id
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clip(if (isSel) CircleShape else RoundedCornerShape(16.dp))
                                        .background(if (isSel) W.ink else cardBg)
                                        .clickable {
                                            activationMode = id
                                            prefs.edit().putString("activation", id).apply()
                                            if (id == "ptt") {
                                                // PTT talks through a press-and-hold; a stale mute
                                                // would leave the mode unusable, so clear it here.
                                                isMicMuted = false
                                            }
                                        }
                                        .padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(lbl, color = if (isSel) W.inverse else pillFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // 4. Voice Speed Slider (0.5x – 2.0x) with the common speed chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(tr(R.string.cp_voice_speed), color = pillFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            val spTxt = if (voiceSpeed == voiceSpeed.roundToInt().toFloat()) "${voiceSpeed.roundToInt()}x" else "%.1fx".format(Locale.US, voiceSpeed)
                            Text(spTxt, color = pillFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0.8f, 1.0f, 1.25f, 1.5f).forEach { rate ->
                                val picked = kotlin.math.abs(voiceSpeed - rate) < 0.01f
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (picked) W.ink else cardBg)
                                        .clickable {
                                            voiceSpeed = rate
                                            prefs.edit().putFloat("speed", voiceSpeed).apply()
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        if (rate == rate.roundToInt().toFloat()) "${rate.roundToInt()}×" else "${rate}×",
                                        color = if (picked) W.inverse else pillFg,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Slider(
                            value = voiceSpeed,
                            onValueChange = { v ->
                                val stepped = (v * 10f).roundToInt() / 10f
                                voiceSpeed = stepped.coerceIn(0.5f, 2.0f)
                                prefs.edit().putFloat("speed", voiceSpeed).apply()
                            },
                            valueRange = 0.5f..2.0f,
                            steps = 14,
                            colors = SliderDefaults.colors(
                                thumbColor = W.ink,
                                activeTrackColor = W.ink,
                                inactiveTrackColor = if (dark) Color(0xFF27272A) else Color.White,
                            ),
                        )
                    }

                    // 5. Audio Output Device Card (persisted; applied to live playback too).
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .clickable {
                                audioOutputDevice = if (audioOutputDevice == "speaker") "earpiece" else "speaker"
                                prefs.edit().putString("audio_output", audioOutputDevice).apply()
                                applyAudioRoute()
                            }
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(if (en) "Audio Output Device" else "جهاز تشغيل الصوت", color = pillFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(LuVolume2, null, Modifier.size(14.dp), tint = W.muted)
                            Text(
                                if (audioOutputDevice == "speaker") (if (en) "Speaker" else "مكبر الصوت") else (if (en) "Earpiece" else "سماعة الجهاز"),
                                color = W.muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}
