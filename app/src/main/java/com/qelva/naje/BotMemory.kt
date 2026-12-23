package com.qelva.naje

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Naje Bot Memory, Save Suggestions, Todos Panel & Filtered Tasks Screen
 * (P04-04 «شو بتعرف عني», P04-05 save suggestions, P04-08 todos panel, P04-09 tasks screen).
 *
 * - Glass style (`Modifier.najeGlass`), Arabic-first RTL, English toggle (`!Lang.rtl`).
 * - Hidden unless `NAJE_BOT_*` feature flags are enabled by the server; shows Arabic «قريباً»
 *   whenever any server endpoint is missing or not enabled.
 * - Never displays model or vendor names (all dynamic copy passes through [sanitizeBotCopy]).
 * - Screens sensitive secrets (passwords, Luhn card numbers, OTPs, API keys/tokens) locally
 *   before sending and guides the user to Naje Vault («الخزنة»).
 */

private fun bm(ar: String, en: String): String = Loc.pick(ar, en)

// ── Memory Types & Data Models (P04-01, P04-04) ──────────────────────────────

enum class BotMemoryType(
    val wire: String,
    val labelAr: String,
    val labelEn: String,
    val descAr: String,
    val descEn: String,
) {
    PROFILE(
        wire = "profile",
        labelAr = "عني",
        labelEn = Loc.en("Profile"),
        descAr = "معلومات وتفضيلات شخصية",
        descEn = Loc.en("Personal facts & preferences"),
    ),
    BEHAVIOR(
        wire = "behavior",
        labelAr = "أسلوبي",
        labelEn = Loc.en("Behavior"),
        descAr = "كيف يرد ناجي ويتصرف",
        descEn = Loc.en("How Naje responds & behaves"),
    ),
    WORKSTREAM(
        wire = "workstream",
        labelAr = "شغلي",
        labelEn = Loc.en("Workstream"),
        descAr = "مشاريع ومهام جارية",
        descEn = Loc.en("Active projects & workstreams"),
    ),
    WORLD(
        wire = "world",
        labelAr = "حقائق",
        labelEn = Loc.en("World"),
        descAr = "حقائق عامة ومراجع",
        descEn = Loc.en("General facts & context"),
    );

    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr, labelEn, en)
    fun desc(en: Boolean = !Lang.rtl): String = Loc.pick(descAr, descEn, en)

    fun icon(): ImageVector = when (this) {
        PROFILE -> Icons.Outlined.Person
        BEHAVIOR -> Icons.Outlined.Tune
        WORKSTREAM -> Icons.Outlined.WorkOutline
        WORLD -> Icons.Outlined.Public
    }

    fun accentColor(): Color = when (this) {
        PROFILE -> Color(0xFF0EA5E9)
        BEHAVIOR -> Color(0xFF8B5CF6)
        WORKSTREAM -> Color(0xFF10B981)
        WORLD -> Color(0xFFF59E0B)
    }

    companion object {
        fun fromWire(raw: String?): BotMemoryType = when (raw?.trim()?.lowercase()) {
            "profile", "user", "about", "personal", "brand_dna" -> PROFILE
            "behavior", "behaviour", "style", "preference", "lesson", "lessons" -> BEHAVIOR
            "workstream", "work", "project", "task", "ongoing" -> WORKSTREAM
            "world", "fact", "facts", "context", "general" -> WORLD
            else -> PROFILE
        }
    }
}

data class BotMemoryItem(
    val id: String,
    val type: BotMemoryType,
    val text: String,
    val source: String = "manual",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val readOnly: Boolean = false,
    val scopeBotId: String? = null,
    val scopeProjectId: String? = null,
) {
    fun localizedSource(en: Boolean = !Lang.rtl): String = when (source.trim().lowercase()) {
        "manual", "user" -> Loc.pick("أضفتها بنفسك", "Added by you", en)
        "extracted", "suggestion", "auto" -> Loc.pick("من محادثة", "From conversation", en)
        "conversation", "chat" -> Loc.pick("محادثة", "Chat", en)
        "brand_dna", "brand" -> Loc.pick("هوية العلامة", "Brand DNA", en)
        "agent_memory", "lesson", "lessons" -> Loc.pick("دروس سابقة", "Agent lessons", en)
        "bot", "memory_save", "save_memory" -> Loc.pick("حفظها مساعدك", "Saved by Assistant", en)
        else -> sanitizeBotCopy(source).ifBlank { Loc.pick("الذاكرة", "Memory", en) }
    }

    fun toExportJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type.wire)
        put("text", text)
        put("source", source)
        if (createdAt > 0L) put("createdAt", createdAt)
        if (updatedAt > 0L) put("updatedAt", updatedAt)
        if (readOnly) put("readOnly", true)
        if (!scopeBotId.isNullOrBlank() || !scopeProjectId.isNullOrBlank()) {
            put(
                "scope",
                JSONObject().apply {
                    scopeBotId?.let { put("botId", it) }
                    scopeProjectId?.let { put("projectId", it) }
                },
            )
        }
    }
}

// ── Client-Side Secret Filter (P04-03) ───────────────────────────────────────

data class BotSecretCheckResult(
    val blocked: Boolean,
    val kind: String = "",
    val reasonAr: String = "",
    val reasonEn: String = "",
) {
    fun toArabicError(): BotArabicError = BotArabicError(
        code = "secret_detected",
        messageAr = reasonAr.ifBlank { "لا يمكن حفظ كلمات السر أو أرقام البطاقات أو الأكواد في الذاكرة." },
        nextStepAr = "احفظ البيانات الحساسة في «الخزنة» الآمنة بدلاً من الذاكرة.",
        messageEn = reasonEn.ifBlank { Loc.en("Passwords, card numbers, OTP codes, and secret keys cannot be saved in memory.") },
        nextStepEn = "Store sensitive credentials in Naje Vault instead of memory.",
        retryable = false,
    )
}

object BotMemorySecretFilter {
    private val PASSWORD_PATTERN = Regex(
        """(?:\b(?:password|passwd|pwd|passcode|cvv|cvc|pin\s*code)\b|كلمة\s*(?:السر|المرور)|باسورد|الرقم\s*السري|رمز\s*البطاقة)""",
        RegexOption.IGNORE_CASE,
    )
    private val OTP_PATTERN = Regex(
        """(?:(?:\b(?:otp|verification\s*code|2fa|mfa)\b|رمز\s*التحقق|كود\s*التحقق)[^\n]{0,24}\b\d{4,8}\b|\b\d{4,8}\b[^\n]{0,24}(?:\b(?:otp|verification\s*code|2fa)\b|رمز\s*التحقق|كود\s*التحقق))""",
        RegexOption.IGNORE_CASE,
    )
    private val TOKEN_PATTERN = Regex(
        """(?:\bsk-[A-Za-z0-9_-]{16,}\b|\bAIza[0-9A-Za-z_-]{20,}\b|\bgh[pousr]_[A-Za-z0-9]{20,}\b|\bxox[baprs]-[A-Za-z0-9-]{16,}\b|\bBearer\s+[A-Za-z0-9._-]{20,}\b|-----BEGIN\s+[A-Z ]*PRIVATE\s+KEY-----|\b(?:api[_-]?key|secret[_-]?key|access[_-]?token|private[_-]?key)\s*[:=]\s*\S{8,})""",
        RegexOption.IGNORE_CASE,
    )
    private val CARD_CANDIDATE_PATTERN = Regex("""(?<!\d)(?:\d[ -]?){13,19}(?!\d)""")

    /** Standard Luhn checksum for payment card detection. */
    fun passesLuhn(digits: String): Boolean {
        if (digits.length !in 13..19 || !digits.all { it.isDigit() }) return false
        var sum = 0
        var alternate = false
        for (i in digits.length - 1 downTo 0) {
            var n = digits[i] - '0'
            if (alternate) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            alternate = !alternate
        }
        return sum % 10 == 0
    }

    fun check(rawText: String): BotSecretCheckResult {
        val text = rawText.trim()
        if (text.isEmpty()) return BotSecretCheckResult(blocked = false)

        // Check Luhn-valid payment card numbers
        for (m in CARD_CANDIDATE_PATTERN.findAll(text)) {
            val digits = m.value.filter { it.isDigit() }
            if (passesLuhn(digits)) {
                return BotSecretCheckResult(
                    blocked = true,
                    kind = "card",
                    reasonAr = "تم رفض الحفظ: النص يحتوي على رقم بطاقة دفع. استخدم «الخزنة» لحفظ البطاقات بأمان.",
                    reasonEn = "Refused: payment card numbers cannot be stored in memory. Use Naje Vault instead.",
                )
            }
        }

        if (TOKEN_PATTERN.containsMatchIn(text)) {
            return BotSecretCheckResult(
                blocked = true,
                kind = "token",
                reasonAr = "تم رفض الحفظ: النص يحتوي على مفتاح سري أو رمز دخول. احفظه في «الخزنة» بدل الذاكرة.",
                reasonEn = "Refused: API keys and tokens cannot be stored in memory. Use Naje Vault instead.",
            )
        }

        if (OTP_PATTERN.containsMatchIn(text)) {
            return BotSecretCheckResult(
                blocked = true,
                kind = "otp",
                reasonAr = "تم رفض الحفظ: رموز التحقق المؤقتة لا تُحفظ في الذاكرة.",
                reasonEn = "Refused: one-time verification codes are never stored in memory.",
            )
        }

        if (PASSWORD_PATTERN.containsMatchIn(text)) {
            return BotSecretCheckResult(
                blocked = true,
                kind = "password",
                reasonAr = "تم رفض الحفظ: كلمات السر ورموز الأمان تُحفظ في «الخزنة» فقط وليس في الذاكرة.",
                reasonEn = "Refused: passwords and security codes belong in Naje Vault, not memory.",
            )
        }

        return BotSecretCheckResult(blocked = false)
    }
}

// ── Memory JSON Parsing, Filtering & Export Helpers ──────────────────────────

private fun JSONObject.mStr(vararg keys: String): String {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            val v = optString(k).trim()
            if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
        }
    }
    return ""
}

private fun JSONObject.mLong(vararg keys: String): Long {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            when (val raw = opt(k)) {
                is Number -> return raw.toLong()
                is String -> raw.trim().toLongOrNull()?.let { return it }
            }
        }
    }
    return 0L
}

fun parseBotMemoryItem(json: JSONObject): BotMemoryItem? {
    val id = json.mStr("id", "_id", "memoryId", "memory_id")
    val text = sanitizeBotCopy(json.mStr("text", "content", "fact", "value", "line"))
    if (id.isEmpty() || text.isEmpty()) return null

    val type = BotMemoryType.fromWire(json.mStr("type", "category", "kind"))
    val source = json.mStr("source", "origin").ifBlank { "manual" }
    val createdAt = json.mLong("createdAt", "created_at")
    val updatedAt = json.mLong("updatedAt", "updated_at").let { if (it > 0L) it else createdAt }
    val readOnly = json.optBoolean("readOnly", json.optBoolean("read_only", false)) ||
        source.equals("brand_dna", ignoreCase = true) ||
        source.equals("agent_memory", ignoreCase = true)
    val scope = json.optJSONObject("scope")
    val scopeBotId = (scope?.mStr("botId", "bot_id") ?: json.mStr("botId", "bot_id")).ifBlank { null }
    val scopeProjectId = (scope?.mStr("projectId", "project_id") ?: json.mStr("projectId", "project_id")).ifBlank { null }

    return BotMemoryItem(
        id = id,
        type = type,
        text = text,
        source = source,
        createdAt = createdAt,
        updatedAt = updatedAt,
        readOnly = readOnly,
        scopeBotId = scopeBotId,
        scopeProjectId = scopeProjectId,
    )
}

fun parseBotMemoryList(json: JSONObject): List<BotMemoryItem> {
    val arr = json.optJSONArray("items")
        ?: json.optJSONArray("memories")
        ?: json.optJSONArray("data")
        ?: JSONArray()
    return buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            parseBotMemoryItem(obj)?.let { add(it) }
        }
    }.sortedByDescending { maxOf(it.updatedAt, it.createdAt) }
}

/** Filters memories by optional [type] and optional free-text [query]. */
fun filterBotMemories(
    items: List<BotMemoryItem>,
    type: BotMemoryType? = null,
    query: String = "",
): List<BotMemoryItem> {
    val q = query.trim().lowercase()
    return items.filter { item ->
        val matchesType = type == null || item.type == type
        val matchesQuery = q.isEmpty() ||
            item.text.lowercase().contains(q) ||
            item.type.labelAr.lowercase().contains(q) ||
            item.type.labelEn.lowercase().contains(q) ||
            item.localizedSource(en = false).lowercase().contains(q) ||
            item.localizedSource(en = true).lowercase().contains(q)
        matchesType && matchesQuery
    }
}

/** Counts memories grouped by [BotMemoryType]. */
fun countBotMemoriesByType(items: List<BotMemoryItem>): Map<BotMemoryType, Int> {
    val counts = LinkedHashMap<BotMemoryType, Int>()
    for (t in BotMemoryType.entries) counts[t] = 0
    for (item in items) {
        counts[item.type] = (counts[item.type] ?: 0) + 1
    }
    return counts
}

/** Builds a clean deterministic JSON export document for «شو بتعرف عني». */
fun buildBotMemoryExportJson(
    items: List<BotMemoryItem>,
    exportedAtMs: Long = System.currentTimeMillis(),
): JSONObject {
    val arr = JSONArray()
    items.forEach { arr.put(it.toExportJson()) }
    return JSONObject()
        .put("schema", "naje.bot.memory.export.v1")
        .put("exportedAt", exportedAtMs)
        .put("count", items.size)
        .put("items", arr)
}

internal fun shareOrCopyMemoryExport(
    ctx: Context,
    exportJson: JSONObject,
    copyOnly: Boolean = false,
): Boolean {
    val pretty = exportJson.toString(2)
    if (copyOnly) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Naje Memory Export", pretty))
        Toast.makeText(
            ctx,
            Loc.pick("تم نسخ ملف الذاكرة (JSON)", "Memory JSON copied"),
            Toast.LENGTH_SHORT,
        ).show()
        return true
    }
    return runCatching {
        val dir = File(ctx.cacheDir, "docs").apply { mkdirs() }
        val file = File(dir, "naje-memory-export.json")
        file.writeText(pretty, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/json")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, Loc.pick("تصدير ذاكرة ناجي", "Naje Memory Export"))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, Loc.pick("تصدير الذاكرة (JSON)", "Export memory JSON")))
        true
    }.getOrElse {
        // Fallback to clipboard if share sheet is unavailable
        shareOrCopyMemoryExport(ctx, exportJson, copyOnly = true)
    }
}

private fun formatMemoryTimestamp(tsMs: Long, en: Boolean): String {
    if (tsMs <= 0L) return ""
    val pattern = Loc.pick("d MMM yyyy", "MMM d, yyyy", en)
    val locale = Lang.locale
    return runCatching { SimpleDateFormat(pattern, locale).format(Date(tsMs)) }.getOrDefault("")
}

// ── Sample Preview Data for Tests & Previews ─────────────────────────────────

fun sampleBotMemoryItems(): List<BotMemoryItem> = listOf(
    BotMemoryItem(
        id = "mem_1",
        type = BotMemoryType.PROFILE,
        text = "أفضّل الوجبات النباتية وأسكن في الخليل.",
        source = "extracted",
        createdAt = 1_764_200_000_000L,
        updatedAt = 1_764_200_000_000L,
    ),
    BotMemoryItem(
        id = "mem_2",
        type = BotMemoryType.BEHAVIOR,
        text = "اجعل الردود مختصرة وواضحة بالعربي مع نقاط مرتبة.",
        source = "manual",
        createdAt = 1_764_210_000_000L,
        updatedAt = 1_764_210_000_000L,
    ),
    BotMemoryItem(
        id = "mem_3",
        type = BotMemoryType.WORKSTREAM,
        text = "أجهّز إطلاق متجر عطور جديد وأحتاج متابعة التصميم الأسبوعي.",
        source = "bot",
        createdAt = 1_764_220_000_000L,
        updatedAt = 1_764_220_000_000L,
    ),
    BotMemoryItem(
        id = "mem_4",
        type = BotMemoryType.WORLD,
        text = "توقيت الاجتماعات الرسمي للفريق هو بتوقيت الخليل (UTC+2).",
        source = "conversation",
        createdAt = 1_764_230_000_000L,
        updatedAt = 1_764_230_000_000L,
    ),
)

// ── Entry Banner (used in ChatMemory.kt & BotBetaSheet) ──────────────────────

@Composable
fun BotMemoryEntryBanner(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 16.dp, lift = 6.dp)
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(W.zinc100),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Psychology,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bm("شو بتعرف عني", "What you know about me"),
                color = Ink,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = bm("الذاكرة المصنّفة (عني · أسلوبي · شغلي · حقائق) مع تعديل وتصدير", "Typed memory (Profile · Behavior · Workstream · World) with edit & export"),
                color = W.muted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Outlined.ChevronLeft,
            contentDescription = null,
            tint = W.muted,
            modifier = Modifier.size(20.dp),
        )
    }
}

// ── «شو بتعرف عني» Memory Screen Sheet & Pure Content (P04-04) ───────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotMemoryScreenSheet(
    preview: Boolean = false,
    botId: String? = null,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf(if (preview) sampleBotMemoryItems() else emptyList()) }
    var selectedType by remember { mutableStateOf<BotMemoryType?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(!preview) }
    var comingSoon by remember { mutableStateOf(false) }
    var comingSoonMsg by remember { mutableStateOf<Pair<String, String>?>(null) }
    var bannerError by remember { mutableStateOf<BotArabicError?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var busyIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var exporting by remember { mutableStateOf(false) }

    var editingItem by remember { mutableStateOf<BotMemoryItem?>(null) }
    var addingNew by remember { mutableStateOf(false) }
    var deletingItem by remember { mutableStateOf<BotMemoryItem?>(null) }
    var editorBusy by remember { mutableStateOf(false) }
    var editorError by remember { mutableStateOf<BotArabicError?>(null) }

    fun reload() {
        if (preview) return
        scope.launch {
            loading = true
            bannerError = null
            when (val res = BotApi.listMemories(botId = botId)) {
                is BotApiResult.Success -> {
                    comingSoon = false
                    items = res.data
                }
                is BotApiResult.ComingSoon -> {
                    comingSoon = true
                    comingSoonMsg = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> {
                    bannerError = res.error
                }
            }
            loading = false
        }
    }

    LaunchedEffect(botId, preview) {
        if (!preview) reload()
    }

    fun handleExport(copyOnly: Boolean) {
        if (exporting) return
        val visible = filterBotMemories(items, selectedType, searchQuery)
        if (preview) {
            val exportObj = buildBotMemoryExportJson(visible)
            shareOrCopyMemoryExport(ctx, exportObj, copyOnly = copyOnly)
            statusNotice = bm("تم تجهيز ملف التصدير (${visible.size} عنصر).", "Export ready (${visible.size} items).")
            return
        }
        exporting = true
        bannerError = null
        scope.launch {
            val payload = when (val res = BotApi.exportMemories(type = selectedType)) {
                is BotApiResult.Success -> res.data
                is BotApiResult.ComingSoon, is BotApiResult.Error -> {
                    if (visible.isNotEmpty()) buildBotMemoryExportJson(visible)
                    else {
                        if (res is BotApiResult.ComingSoon) {
                            comingSoon = true
                            comingSoonMsg = res.messageAr to res.messageEn
                        } else if (res is BotApiResult.Error) {
                            bannerError = res.error
                        }
                        null
                    }
                }
            }
            if (payload != null) {
                shareOrCopyMemoryExport(ctx, payload, copyOnly = copyOnly)
                statusNotice = bm("تم تصدير الذاكرة بنجاح.", "Memory exported.")
            }
            exporting = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        dragHandle = { NajeGrabber() },
    ) {
        BotMemoryScreenContent(
            items = items,
            selectedType = selectedType,
            searchQuery = searchQuery,
            loading = loading,
            comingSoon = comingSoon,
            comingSoonMsg = comingSoonMsg,
            bannerError = bannerError,
            statusNotice = statusNotice,
            busyIds = busyIds,
            exporting = exporting,
            onSelectType = { selectedType = it },
            onSearchChange = { searchQuery = it },
            onRefresh = { if (preview) statusNotice = bm("المعاينة محلية — التحديث من الخادم بالجلسة الحقيقية.", "Preview is local — server refresh runs in the live session.") else reload() },
            onAddClick = { editorError = null; addingNew = true },
            onEditClick = { item -> editorError = null; editingItem = item },
            onDeleteClick = { item -> deletingItem = item },
            onExportShare = { handleExport(copyOnly = false) },
            onExportCopy = { handleExport(copyOnly = true) },
            onDismissNotice = { statusNotice = null },
        )
    }

    if (addingNew) {
        BotMemoryEditorDialog(
            initialItem = null,
            defaultType = selectedType ?: BotMemoryType.PROFILE,
            busy = editorBusy,
            error = editorError,
            onDismiss = { if (!editorBusy) { addingNew = false; editorError = null } },
            onSave = { newType, newText ->
                val check = BotMemorySecretFilter.check(newText)
                if (check.blocked) {
                    editorError = check.toArabicError()
                    return@BotMemoryEditorDialog
                }
                if (preview) {
                    val created = BotMemoryItem(
                        id = "mem_pv_${System.currentTimeMillis()}",
                        type = newType,
                        text = sanitizeBotCopy(newText),
                        source = "manual",
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                    )
                    items = listOf(created) + items
                    addingNew = false
                    statusNotice = bm("تم الحفظ في الذاكرة.", "Saved to memory.")
                    return@BotMemoryEditorDialog
                }
                editorBusy = true
                editorError = null
                scope.launch {
                    when (val res = BotApi.createMemory(type = newType, text = newText, botId = botId)) {
                        is BotApiResult.Success -> {
                            items = listOf(res.data) + items.filterNot { it.id == res.data.id }
                            addingNew = false
                            statusNotice = bm("تم الحفظ في الذاكرة.", "Saved to memory.")
                        }
                        is BotApiResult.ComingSoon -> {
                            addingNew = false
                            comingSoon = true
                            comingSoonMsg = res.messageAr to res.messageEn
                        }
                        is BotApiResult.Error -> {
                            editorError = res.error
                        }
                    }
                    editorBusy = false
                }
            },
        )
    }

    editingItem?.let { current ->
        BotMemoryEditorDialog(
            initialItem = current,
            defaultType = current.type,
            busy = editorBusy,
            error = editorError,
            onDismiss = { if (!editorBusy) { editingItem = null; editorError = null } },
            onSave = { newType, newText ->
                val check = BotMemorySecretFilter.check(newText)
                if (check.blocked) {
                    editorError = check.toArabicError()
                    return@BotMemoryEditorDialog
                }
                if (preview) {
                    val updated = current.copy(
                        type = newType,
                        text = sanitizeBotCopy(newText),
                        updatedAt = System.currentTimeMillis(),
                    )
                    items = items.map { if (it.id == current.id) updated else it }
                    editingItem = null
                    statusNotice = bm("تم تعديل العنصر.", "Memory updated.")
                    return@BotMemoryEditorDialog
                }
                editorBusy = true
                editorError = null
                scope.launch {
                    when (val res = BotApi.updateMemory(memoryId = current.id, text = newText, type = newType)) {
                        is BotApiResult.Success -> {
                            items = items.map { if (it.id == current.id) res.data else it }
                            editingItem = null
                            statusNotice = bm("تم تعديل العنصر.", "Memory updated.")
                        }
                        is BotApiResult.ComingSoon -> {
                            editingItem = null
                            comingSoon = true
                            comingSoonMsg = res.messageAr to res.messageEn
                        }
                        is BotApiResult.Error -> {
                            editorError = res.error
                        }
                    }
                    editorBusy = false
                }
            },
        )
    }

    deletingItem?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            title = {
                Text(
                    text = bm("حذف من الذاكرة؟", "Delete from memory?"),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = target.text,
                        color = Ink,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                    )
                    Text(
                        text = bm("رح يختفي هذا العنصر من استرجاع المساعد فوراً.", "This item will disappear from assistant recall immediately."),
                        color = W.muted,
                        fontSize = 12.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deletingItem = null
                        if (preview) {
                            items = items.filterNot { it.id == target.id }
                            statusNotice = bm("تم الحذف — لن يظهر في الاسترجاع.", "Deleted — removed from recall.")
                            return@TextButton
                        }
                        if (target.id in busyIds) return@TextButton
                        busyIds = busyIds + target.id
                        bannerError = null
                        scope.launch {
                            when (val res = BotApi.deleteMemory(target.id)) {
                                is BotApiResult.Success -> {
                                    items = items.filterNot { it.id == target.id }
                                    statusNotice = bm("تم الحذف — لن يظهر في الاسترجاع.", "Deleted — removed from recall.")
                                }
                                is BotApiResult.ComingSoon -> {
                                    comingSoon = true
                                    comingSoonMsg = res.messageAr to res.messageEn
                                }
                                is BotApiResult.Error -> {
                                    bannerError = res.error
                                }
                            }
                            busyIds = busyIds - target.id
                        }
                    },
                ) {
                    Text(bm("حذف", "Delete"), color = W.rose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingItem = null }) {
                    Text(bm("إلغاء", "Cancel"), color = Ink)
                }
            },
        )
    }
}

@Composable
fun BotMemoryScreenContent(
    items: List<BotMemoryItem>,
    selectedType: BotMemoryType?,
    searchQuery: String,
    loading: Boolean,
    comingSoon: Boolean,
    comingSoonMsg: Pair<String, String>?,
    bannerError: BotArabicError?,
    statusNotice: String?,
    busyIds: Set<String>,
    exporting: Boolean,
    onSelectType: (BotMemoryType?) -> Unit,
    onSearchChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onAddClick: () -> Unit,
    onEditClick: (BotMemoryItem) -> Unit,
    onDeleteClick: (BotMemoryItem) -> Unit,
    onExportShare: () -> Unit,
    onExportCopy: () -> Unit,
    onDismissNotice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val en = !Lang.rtl
    val counts = remember(items) { countBotMemoriesByType(items) }
    val filtered = remember(items, selectedType, searchQuery) {
        filterBotMemories(items, selectedType, searchQuery)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp)
            .testTag("bot_memory_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ── Header ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bm("شو بتعرف عني", "What you know about me"),
                    color = Ink,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = bm("كل ما يحفظه مساعدك عنك — عدّل أو احذف أو صدّر في أي وقت.", "Everything Assistant remembers — edit, delete, or export anytime."),
                    color = W.muted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            IconButton(onClick = onAddClick, modifier = Modifier.floatingCircle().testTag("bot_memory_add_btn")) {
                Icon(Icons.Outlined.AddCircleOutline, contentDescription = bm("إضافة", "Add"), tint = Ink)
            }
            IconButton(
                onClick = onExportShare,
                enabled = !exporting && !comingSoon,
                modifier = Modifier.floatingCircle().testTag("bot_memory_export_btn"),
            ) {
                Icon(Icons.Outlined.FileDownload, contentDescription = bm("تصدير JSON", "Export JSON"), tint = Ink)
            }
            IconButton(onClick = onRefresh, enabled = !loading, modifier = Modifier.floatingCircle()) {
                Icon(Icons.Outlined.Refresh, contentDescription = bm("تحديث", "Refresh"), tint = Ink)
            }
        }

        // ── Type filter chips (All / Profile / Behavior / Workstream / World) ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BotFilterPill(
                label = bm("الكل (${items.size})", "All (${items.size})"),
                selected = selectedType == null,
                accent = W.ink,
                onClick = { onSelectType(null) },
                modifier = Modifier.testTag("bot_memory_filter_all"),
            )
            BotMemoryType.entries.forEach { t ->
                val count = counts[t] ?: 0
                BotFilterPill(
                    label = "${t.label(en)} ($count)",
                    selected = selectedType == t,
                    accent = t.accentColor(),
                    icon = t.icon(),
                    onClick = { onSelectType(if (selectedType == t) null else t) },
                    modifier = Modifier.testTag("bot_memory_filter_${t.wire}"),
                )
            }
        }

        // ── Search input + quick export bar ──
        if (!comingSoon) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .najeGlass(radius = 14.dp, lift = 0.dp, variant = NajeGlassVariant.INPUT)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = W.muted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                androidx.compose.foundation.text.BasicTextField(
                    value = searchQuery,
                    onValueChange = { onSearchChange(it.take(120)) },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 13.5.sp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp)
                        .testTag("bot_memory_search_input"),
                    decorationBox = { inner ->
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = bm("ابحث في ذاكرتك…", "Search your memory…"),
                                color = W.muted,
                                fontSize = 13.5.sp,
                            )
                        }
                        inner()
                    },
                )
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = bm("مسح", "Clear"), tint = W.muted, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = W.zinc100)
        }

        statusNotice?.let { notice ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(W.emerald.copy(alpha = if (IsDark) 0.16f else 0.10f))
                    .border(1.dp, W.emerald.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onDismissNotice)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = W.emerald, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(notice, color = Ink, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                Icon(Icons.Outlined.Close, contentDescription = null, tint = W.muted, modifier = Modifier.size(15.dp))
            }
        }

        bannerError?.let { err ->
            BotInlineErrorBanner(error = err)
        }

        when {
            comingSoon -> {
                BotComingSoonCard(
                    messageAr = comingSoonMsg?.first ?: "شاشة «شو بتعرف عني» والذاكرة المصنّفة قريباً على حسابك.",
                    messageEn = comingSoonMsg?.second ?: Loc.en("Structured Assistant Memory is coming soon to your account."),
                )
            }
            !loading && filtered.isEmpty() -> {
                EmptyState(
                    icon = Icons.Outlined.Psychology,
                    title = if (items.isEmpty()) bm("لا توجد عناصر محفوظة بعد", "Nothing saved yet")
                    else bm("لا توجد نتائج مطابقة للفلتر", "No memories match this filter"),
                    body = selectedType?.desc(en)
                        ?: bm("أضف أول معلومة أو وافق على اقتراحات الحفظ بعد المحادثات.", "Add your first note or accept suggestions after conversations."),
                    modifier = Modifier.fillMaxWidth().najeGlass(radius = 18.dp, lift = 6.dp).padding(20.dp),
                )
            }
            else -> {
                filtered.forEach { item ->
                    BotMemoryItemCard(
                        item = item,
                        busy = item.id in busyIds,
                        onEdit = { onEditClick(item) },
                        onDelete = { onDeleteClick(item) },
                    )
                }

                // ── Footer export & privacy strip ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .najeGlass(radius = 14.dp, lift = 0.dp, variant = NajeGlassVariant.WELL)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Shield, contentDescription = null, tint = W.muted, modifier = Modifier.size(16.dp))
                    Text(
                        text = bm("كلمات السر والبطاقات تُرفض تلقائياً وتُحفظ في الخزنة فقط.", "Passwords & card numbers are blocked here and kept in Vault only."),
                        color = W.muted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onExportCopy,
                        enabled = !exporting,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(bm("نسخ JSON", "Copy JSON"), color = Ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun BotMemoryItemCard(
    item: BotMemoryItem,
    busy: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val en = !Lang.rtl
    val accent = item.type.accentColor()
    val dateLabel = remember(item.updatedAt, item.createdAt, en) {
        formatMemoryTimestamp(maxOf(item.updatedAt, item.createdAt), en)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .najeGlass(radius = 16.dp, lift = 6.dp)
            .animateContentSize()
            .padding(14.dp)
            .testTag("bot_memory_item_${item.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent.copy(alpha = if (IsDark) 0.18f else 0.11f))
                    .border(1.dp, accent.copy(alpha = 0.32f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(item.type.icon(), contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                Text(item.type.label(en), color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            if (item.readOnly) {
                Text(
                    text = bm("للقراءة فقط", "Read-only"),
                    color = W.muted,
                    fontSize = 10.5.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(W.zinc100)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            if (!item.readOnly) {
                IconButton(
                    onClick = onEdit,
                    enabled = !busy,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("bot_memory_edit_${item.id}"),
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = bm("تعديل", "Edit"), tint = W.muted, modifier = Modifier.size(17.dp))
                }
                IconButton(
                    onClick = onDelete,
                    enabled = !busy,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("bot_memory_delete_${item.id}"),
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = bm("حذف", "Delete"), tint = W.rose, modifier = Modifier.size(17.dp))
                }
            }
        }

        Text(
            text = item.text,
            color = Ink,
            fontSize = 14.sp,
            lineHeight = 21.sp,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = item.localizedSource(en),
                color = W.muted,
                fontSize = 11.sp,
            )
            if (dateLabel.isNotBlank()) {
                Text("·", color = W.muted, fontSize = 11.sp)
                Text(dateLabel, color = W.muted, fontSize = 11.sp)
            }
            if (!item.scopeProjectId.isNullOrBlank()) {
                Text("·", color = W.muted, fontSize = 11.sp)
                Text(bm("مشروع محدد", "Project scope"), color = W.muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun BotMemoryEditorDialog(
    initialItem: BotMemoryItem?,
    defaultType: BotMemoryType,
    busy: Boolean,
    error: BotArabicError?,
    onDismiss: () -> Unit,
    onSave: (BotMemoryType, String) -> Unit,
) {
    val en = !Lang.rtl
    var selectedType by remember(initialItem, defaultType) { mutableStateOf(initialItem?.type ?: defaultType) }
    var text by remember(initialItem) { mutableStateOf(initialItem?.text.orEmpty()) }
    val liveSecret = remember(text) { BotMemorySecretFilter.check(text) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialItem == null) bm("إضافة إلى الذاكرة", "Add to memory")
                else bm("تعديل عنصر الذاكرة", "Edit memory item"),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = bm("اختر النوع", "Category"),
                    color = W.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BotMemoryType.entries.forEach { t ->
                        BotFilterPill(
                            label = t.label(en),
                            selected = selectedType == t,
                            accent = t.accentColor(),
                            icon = t.icon(),
                            onClick = { selectedType = t },
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(400) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bot_memory_editor_input"),
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    placeholder = {
                        Text(
                            text = selectedType.desc(en),
                            color = W.muted,
                            fontSize = 13.sp,
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                        disabledContainerColor = W.groupedCard,
                        focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                    ),
                )
                if (liveSecret.blocked) {
                    BotInlineErrorBanner(error = liveSecret.toArabicError())
                } else if (error != null) {
                    BotInlineErrorBanner(error = error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(selectedType, text.trim()) },
                enabled = !busy && text.trim().length >= 3 && !liveSecret.blocked,
                modifier = Modifier.testTag("bot_memory_editor_save"),
            ) {
                Text(
                    text = if (busy) "…" else bm("حفظ", "Save"),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(bm("إلغاء", "Cancel"), color = Ink)
            }
        },
    )
}

// ── Shared Compact UI Building Blocks ────────────────────────────────────────

@Composable
internal fun BotFilterPill(
    label: String,
    selected: Boolean,
    accent: Color,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // One approved pill style everywhere: accent fill when selected,
    // white grouped card + hairline otherwise (no per-category rainbow).
    val bg = if (selected) NajeAccent.color else W.groupedCard
    val fg = if (selected) NajeAccent.onColor else W.muted
    val borderColor = if (selected) NajeAccent.color else W.line.copy(alpha = .6f)

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
internal fun BotInlineErrorBanner(
    error: BotArabicError,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(W.rose.copy(alpha = if (IsDark) 0.15f else 0.08f))
            .border(1.dp, W.rose.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = W.rose, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(error.message(!Lang.rtl), color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp)
            if (error.nextStep(!Lang.rtl).isNotBlank()) {
                Text(error.nextStep(!Lang.rtl), color = W.muted, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

// ── Memory Save Suggestions Bar After Conversation (P04-05) ──────────────────

enum class BotMemorySuggestionStatus { PENDING, SAVING, ACCEPTED, REJECTED }

data class BotMemorySuggestion(
    val id: String,
    val type: BotMemoryType,
    val text: String,
    val reasonAr: String = "",
    val conversationId: String? = null,
    val confidence: Float? = null,
    val status: BotMemorySuggestionStatus = BotMemorySuggestionStatus.PENDING,
)

fun parseBotMemorySuggestion(json: JSONObject, index: Int = 0): BotMemorySuggestion? {
    val text = sanitizeBotCopy(json.mStr("text", "fact", "content", "summary", "line"))
    if (text.length < 3) return null
    // Defense in depth: never surface a suggestion containing secrets/cards/OTPs/tokens.
    if (BotMemorySecretFilter.check(text).blocked) return null

    val id = json.mStr("id", "suggestionId", "suggestion_id", "_id").ifBlank {
        "sug_${index}_${text.hashCode().toUInt().toString(16)}"
    }
    val type = BotMemoryType.fromWire(json.mStr("type", "category", "kind"))
    val reasonAr = sanitizeBotCopy(json.mStr("reasonAr", "reason_ar", "reason"))
    val convId = json.mStr("conversationId", "conversation_id", "chatId").ifBlank { null }
    val conf = if (json.has("confidence") && !json.isNull("confidence")) {
        json.optDouble("confidence", -1.0).takeIf { it in 0.0..1.0 }?.toFloat()
    } else null

    return BotMemorySuggestion(
        id = id,
        type = type,
        text = text,
        reasonAr = reasonAr,
        conversationId = convId,
        confidence = conf,
        status = BotMemorySuggestionStatus.PENDING,
    )
}

fun parseBotMemorySuggestionList(json: JSONObject): List<BotMemorySuggestion> {
    val arr = json.optJSONArray("suggestions")
        ?: json.optJSONArray("candidates")
        ?: json.optJSONArray("items")
        ?: json.optJSONArray("facts")
        ?: json.optJSONArray("data")
        ?: JSONArray()
    val seenTexts = HashSet<String>()
    return buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val parsed = parseBotMemorySuggestion(obj, i) ?: continue
            val key = parsed.text.lowercase()
            if (seenTexts.add(key)) add(parsed)
        }
    }.take(5)
}

/** Pure state update for accepting/rejecting a memory suggestion. Reject never saves. */
fun reduceMemorySuggestionDecision(
    suggestions: List<BotMemorySuggestion>,
    suggestionId: String,
    nextStatus: BotMemorySuggestionStatus,
): List<BotMemorySuggestion> = suggestions.map { s ->
    if (s.id == suggestionId) s.copy(status = nextStatus) else s
}

fun sampleBotMemorySuggestions(): List<BotMemorySuggestion> = listOf(
    BotMemorySuggestion(
        id = "sug_1",
        type = BotMemoryType.PROFILE,
        text = "يفضّل الطعام النباتي عند اقتراح المطاعم.",
        reasonAr = "ذُكر في نهاية المحادثة",
    ),
    BotMemorySuggestion(
        id = "sug_2",
        type = BotMemoryType.BEHAVIOR,
        text = "يفضّل الملخصات العربية القصيرة بنقاط واضحة.",
    ),
)

/**
 * Glass RTL suggestion bar shown after a conversation (`P04-05`).
 * Shows 2–3 extracted facts with one-tap Accept («احفظ») and Reject («رفض»).
 * Rejecting dismisses without saving anything to memory.
 */
@Composable
fun BotMemorySuggestionBar(
    suggestions: List<BotMemorySuggestion>,
    onAccept: (BotMemorySuggestion) -> Unit,
    onReject: (BotMemorySuggestion) -> Unit,
    onDismissAll: () -> Unit,
    modifier: Modifier = Modifier,
    error: BotArabicError? = null,
    savedNotice: String? = null,
) {
    val en = !Lang.rtl
    val pending = remember(suggestions) {
        suggestions.filter { it.status == BotMemorySuggestionStatus.PENDING || it.status == BotMemorySuggestionStatus.SAVING }
    }
    if (pending.isEmpty() && savedNotice.isNullOrBlank() && error == null) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 8.dp)
            .animateContentSize()
            .padding(14.dp)
            .testTag("bot_memory_suggestion_bar"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0EA5E9).copy(alpha = if (IsDark) 0.20f else 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFF0EA5E9),
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bm("اقتراحات للحفظ بالذاكرة", "Save to memory?"),
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = bm("لن يُحفظ أي شيء إلا بموافقتك.", "Nothing is saved unless you accept."),
                    color = W.muted,
                    fontSize = 11.sp,
                )
            }
            if (pending.isNotEmpty()) {
                TextButton(
                    onClick = onDismissAll,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("bot_memory_suggestions_dismiss_all"),
                ) {
                    Text(bm("تجاهل", "Dismiss"), color = W.muted, fontSize = 12.sp)
                }
            }
        }

        savedNotice?.takeIf { it.isNotBlank() }?.let { note ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(W.emerald.copy(alpha = if (IsDark) 0.16f else 0.10f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = W.emerald, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(note, color = Ink, fontSize = 12.sp)
            }
        }

        error?.let { BotInlineErrorBanner(error = it) }

        pending.forEach { sug ->
            val accent = sug.type.accentColor()
            val saving = sug.status == BotMemorySuggestionStatus.SAVING
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .najeGlass(radius = 14.dp, lift = 0.dp, variant = NajeGlassVariant.WELL)
                    .padding(11.dp)
                    .testTag("bot_memory_suggestion_${sug.id}"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(accent.copy(alpha = if (IsDark) 0.18f else 0.11f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(sug.type.icon(), contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(sug.type.label(en), color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = sug.text,
                        color = Ink,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(W.ink)
                            .clickable(enabled = !saving) { onAccept(sug) }
                            .padding(horizontal = 10.dp)
                            .testTag("bot_memory_suggestion_accept_${sug.id}"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = W.inverse, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (saving) "…" else bm("احفظ", "Save"),
                            color = W.inverse,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(W.zinc100)
                            .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(999.dp))
                            .clickable(enabled = !saving) { onReject(sug) }
                            .padding(horizontal = 10.dp)
                            .testTag("bot_memory_suggestion_reject_${sug.id}"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = null, tint = W.muted, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = bm("رفض", "Reject"),
                            color = Ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Stateful host for [BotMemorySuggestionBar] that loads pending suggestions from the server
 * and merges any live SSE `memory.suggestion` events. Stays hidden when the flag is OFF or
 * the server endpoint is not enabled yet.
 */
@Composable
fun BotMemorySuggestionsHost(
    streamSuggestions: List<BotMemorySuggestion> = emptyList(),
    conversationId: String? = null,
    botId: String? = null,
    preview: Boolean = false,
    onSaved: ((BotMemoryItem) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (!BotFeatureFlags.memoryEnabled && !preview) return

    val scope = rememberCoroutineScope()
    var suggestions by remember { mutableStateOf(if (preview) sampleBotMemorySuggestions() else emptyList()) }
    var bannerError by remember { mutableStateOf<BotArabicError?>(null) }
    var savedNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(streamSuggestions) {
        if (streamSuggestions.isNotEmpty()) {
            val existingIds = suggestions.map { it.id }.toSet()
            val added = streamSuggestions.filterNot { it.id in existingIds }
            if (added.isNotEmpty()) suggestions = suggestions + added
        }
    }

    LaunchedEffect(conversationId, botId, preview) {
        if (preview) return@LaunchedEffect
        when (val res = BotApi.listMemorySuggestions(conversationId = conversationId, botId = botId)) {
            is BotApiResult.Success -> {
                val existingIds = suggestions.map { it.id }.toSet()
                val added = res.data.filterNot { it.id in existingIds }
                if (added.isNotEmpty()) suggestions = suggestions + added
            }
            is BotApiResult.ComingSoon, is BotApiResult.Error -> Unit
        }
    }

    BotMemorySuggestionBar(
        suggestions = suggestions,
        error = bannerError,
        savedNotice = savedNotice,
        modifier = modifier,
        onAccept = { sug ->
            if (preview) {
                suggestions = reduceMemorySuggestionDecision(suggestions, sug.id, BotMemorySuggestionStatus.ACCEPTED)
                savedNotice = bm("انحفظت بالذاكرة.", "Saved to memory.")
                return@BotMemorySuggestionBar
            }
            bannerError = null
            suggestions = reduceMemorySuggestionDecision(suggestions, sug.id, BotMemorySuggestionStatus.SAVING)
            scope.launch {
                when (val res = BotApi.acceptMemorySuggestion(sug, botId = botId)) {
                    is BotApiResult.Success -> {
                        suggestions = reduceMemorySuggestionDecision(suggestions, sug.id, BotMemorySuggestionStatus.ACCEPTED)
                        savedNotice = bm("انحفظت بالذاكرة.", "Saved to memory.")
                        onSaved?.invoke(res.data)
                    }
                    is BotApiResult.ComingSoon -> {
                        suggestions = reduceMemorySuggestionDecision(suggestions, sug.id, BotMemorySuggestionStatus.PENDING)
                        bannerError = BotArabicErrors.resolve(code = "endpoint_missing")
                    }
                    is BotApiResult.Error -> {
                        suggestions = reduceMemorySuggestionDecision(suggestions, sug.id, BotMemorySuggestionStatus.PENDING)
                        bannerError = res.error
                    }
                }
            }
        },
        onReject = { sug ->
            // Reject NEVER saves anything to memory; immediately hides locally and notifies server if mounted.
            suggestions = reduceMemorySuggestionDecision(suggestions, sug.id, BotMemorySuggestionStatus.REJECTED)
            bannerError = null
            if (!preview) {
                scope.launch { BotApi.rejectMemorySuggestion(sug.id) }
            }
        },
        onDismissAll = {
            val toReject = suggestions.filter { it.status == BotMemorySuggestionStatus.PENDING }
            suggestions = suggestions.map {
                if (it.status == BotMemorySuggestionStatus.PENDING) it.copy(status = BotMemorySuggestionStatus.REJECTED) else it
            }
            bannerError = null
            savedNotice = null
            if (!preview) {
                scope.launch { toReject.forEach { BotApi.rejectMemorySuggestion(it.id) } }
            }
        },
    )
}

// ── Todos Panel Rendered from Todo Events (P04-08) ───────────────────────────

enum class BotTodoStatus(val wire: String) {
    PENDING("pending"),
    IN_PROGRESS("in_progress"),
    COMPLETED("completed"),
    CANCELLED("cancelled");

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        PENDING -> Loc.pick("معلّقة", "Pending", en)
        IN_PROGRESS -> Loc.pick("قيد التنفيذ", "In progress", en)
        COMPLETED -> Loc.pick("مكتملة", "Completed", en)
        CANCELLED -> Loc.pick("ملغاة", "Cancelled", en)
    }

    companion object {
        fun fromWire(raw: String?): BotTodoStatus = when (raw?.trim()?.lowercase()?.replace('-', '_')) {
            "in_progress", "inprogress", "running", "active", "working" -> IN_PROGRESS
            "completed", "complete", "done", "succeeded", "finished" -> COMPLETED
            "cancelled", "canceled", "skipped", "aborted" -> CANCELLED
            else -> PENDING
        }
    }
}

data class BotTodoItem(
    val id: String,
    val content: String,
    val status: BotTodoStatus = BotTodoStatus.PENDING,
    val updatedAt: Long = 0L,
)

fun parseBotTodoItem(json: JSONObject, index: Int = 0): BotTodoItem? {
    val content = sanitizeBotCopy(json.mStr("content", "title", "text", "label", "task"))
    if (content.isEmpty()) return null
    val id = json.mStr("id", "todoId", "todo_id", "_id").ifBlank { "todo_$index" }
    val status = BotTodoStatus.fromWire(json.mStr("status", "state"))
    val updatedAt = json.mLong("updatedAt", "updated_at", "ts")
    return BotTodoItem(id = id, content = content, status = status, updatedAt = updatedAt)
}

fun parseBotTodoList(json: JSONObject): List<BotTodoItem> {
    val nested = json.optJSONObject("data")
    val arr = json.optJSONArray("todos")
        ?: json.optJSONArray("checklist")
        ?: nested?.optJSONArray("todos")
        ?: nested?.optJSONArray("checklist")
        ?: if (json.has("items") && (json.optString("type").contains("todo", true) || looksLikeTodoArray(json.optJSONArray("items")))) {
            json.optJSONArray("items")
        } else null

    if (arr != null) {
        val seen = HashSet<String>()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val item = parseBotTodoItem(obj, i) ?: continue
                if (seen.add(item.id)) add(item)
            }
        }
    }

    val single = json.optJSONObject("todo") ?: nested?.optJSONObject("todo")
    if (single != null) {
        return listOfNotNull(parseBotTodoItem(single, 0))
    }
    return emptyList()
}

private fun looksLikeTodoArray(arr: JSONArray?): Boolean {
    if (arr == null || arr.length() == 0) return false
    val first = arr.optJSONObject(0) ?: return false
    return first.has("content") && first.has("status")
}

/**
 * Pure reducer that folds [BotEvent.TodoUpdate] and [BotEvent.TaskUpdate] (with `todos`)
 * into the live conversation todo list (`P04-08`).
 */
fun reduceBotTodoEvent(
    current: List<BotTodoItem>,
    event: BotEvent,
): List<BotTodoItem> = when (event) {
    is BotEvent.TodoUpdate -> mergeBotTodos(current, event.todos, replace = event.replace)
    is BotEvent.TaskUpdate -> {
        if (event.task.todos.isNotEmpty()) mergeBotTodos(current, event.task.todos, replace = true)
        else current
    }
    else -> current
}

fun mergeBotTodos(
    current: List<BotTodoItem>,
    incoming: List<BotTodoItem>,
    replace: Boolean,
): List<BotTodoItem> {
    if (incoming.isEmpty()) return if (replace) emptyList() else current
    if (replace) return incoming
    val byId = LinkedHashMap<String, BotTodoItem>()
    current.forEach { byId[it.id] = it }
    incoming.forEach { item ->
        val prev = byId[item.id]
        byId[item.id] = if (prev != null) {
            prev.copy(
                content = item.content.ifBlank { prev.content },
                status = item.status,
                updatedAt = maxOf(prev.updatedAt, item.updatedAt),
            )
        } else {
            item
        }
    }
    return byId.values.toList()
}

fun sampleBotTodos(): List<BotTodoItem> = listOf(
    BotTodoItem("td_1", "جمع متطلبات متجر العطور وتحديد الأقسام", BotTodoStatus.COMPLETED),
    BotTodoItem("td_2", "تجهيز الهوية البصرية والألوان الرئيسية", BotTodoStatus.IN_PROGRESS),
    BotTodoItem("td_3", "كتابة وصف المنتجات بالعربية", BotTodoStatus.PENDING),
    BotTodoItem("td_4", "مراجعة خطة الإطلاق النهائية", BotTodoStatus.PENDING),
)

/**
 * Live glass RTL Todos panel rendered from `todo_write` / `todo_update` (`task.update` / `todo.update`) events (`P04-08`).
 */
@Composable
fun BotTodosPanel(
    todos: List<BotTodoItem>,
    modifier: Modifier = Modifier,
    titleAr: String = "قائمة مهام المساعد",
    titleEn: String = Loc.en("Assistant task checklist"),
    collapsible: Boolean = true,
    initiallyExpanded: Boolean = true,
) {
    if (todos.isEmpty()) return
    val en = !Lang.rtl
    var expanded by remember { mutableStateOf(initiallyExpanded) }

    val activeTotal = remember(todos) { todos.count { it.status != BotTodoStatus.CANCELLED }.coerceAtLeast(1) }
    val completedCount = remember(todos) { todos.count { it.status == BotTodoStatus.COMPLETED } }
    val inProgressCount = remember(todos) { todos.count { it.status == BotTodoStatus.IN_PROGRESS } }
    val ratio = (completedCount.toFloat() / activeTotal.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 6.dp)
            .animateContentSize()
            .padding(14.dp)
            .testTag("bot_todos_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (collapsible) Modifier.clickable { expanded = !expanded } else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(W.emerald.copy(alpha = if (IsDark) 0.18f else 0.11f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Checklist,
                    contentDescription = null,
                    tint = W.emerald,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = Loc.pick(titleAr, titleEn),
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (inProgressCount > 0) {
                        bm("مكتمل $completedCount من $activeTotal · $inProgressCount قيد التنفيذ", "$completedCount/$activeTotal completed · $inProgressCount active")
                    } else {
                        bm("مكتمل $completedCount من $activeTotal", "$completedCount of $activeTotal completed")
                    },
                    color = W.muted,
                    fontSize = 11.sp,
                )
            }
            Text(
                text = "$completedCount/$activeTotal",
                color = if (completedCount >= activeTotal) W.emerald else Ink,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(W.zinc100)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            )
            if (collapsible) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = W.muted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = if (completedCount >= activeTotal) W.emerald else W.live,
            trackColor = W.zinc100,
        )

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                todos.forEach { todo ->
                    BotTodoRow(todo = todo, en = en)
                }
            }
        }
    }
}

@Composable
private fun BotTodoRow(
    todo: BotTodoItem,
    en: Boolean,
) {
    val (icon, tint) = when (todo.status) {
        BotTodoStatus.COMPLETED -> Icons.Outlined.CheckCircle to W.emerald
        BotTodoStatus.IN_PROGRESS -> Icons.Outlined.Sync to W.live
        BotTodoStatus.CANCELLED -> Icons.Outlined.RemoveCircleOutline to W.muted
        BotTodoStatus.PENDING -> Icons.Outlined.RadioButtonUnchecked to W.muted
    }
    val strike = todo.status == BotTodoStatus.COMPLETED || todo.status == BotTodoStatus.CANCELLED
    val isCurrent = todo.status == BotTodoStatus.IN_PROGRESS

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isCurrent) Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(W.live.copy(alpha = if (IsDark) 0.14f else 0.08f))
                    .border(1.dp, W.live.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                else Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
            .testTag("bot_todo_item_${todo.id}"),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = todo.status.label(en),
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = todo.content,
            color = if (strike) W.muted else Ink,
            fontSize = 13.sp,
            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
            lineHeight = 19.sp,
            textDecoration = if (strike) TextDecoration.LineThrough else TextDecoration.None,
            modifier = Modifier.weight(1f),
        )
        if (isCurrent || todo.status == BotTodoStatus.CANCELLED) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (isCurrent) bm("الآن", "Now") else todo.status.label(en),
                color = if (isCurrent) W.live else W.muted,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background((if (isCurrent) W.live else W.muted).copy(alpha = if (IsDark) 0.18f else 0.12f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
    }
}

// ── Filtered Tasks & Queues Screen (P04-09) ──────────────────────────────────

enum class BotTaskFilter(
    val wire: String?,
    val labelAr: String,
    val labelEn: String,
) {
    ALL(null, "الكل", "All"),
    RUNNING("running", "قيد التشغيل", "Running"),
    WAITING("waiting", "بانتظار موافقة", "Waiting"),
    FAILED("failed", "فاشلة", "Failed");

    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr, labelEn, en)

    @Composable
    fun accentColor(): Color = when (this) {
        ALL -> W.ink
        RUNNING -> W.live
        WAITING -> W.amber
        FAILED -> W.rose
    }

    fun matches(status: BotTaskStatus): Boolean = when (this) {
        ALL -> true
        RUNNING -> status == BotTaskStatus.RUNNING || status == BotTaskStatus.QUEUED
        WAITING -> status == BotTaskStatus.WAITING_APPROVAL
        FAILED -> status == BotTaskStatus.FAILED
    }
}

data class BotTasksPage(
    val tasks: List<BotUnifiedTask>,
    val nextCursor: String? = null,
    val page: Int = 1,
    val totalPages: Int? = null,
    val total: Int? = null,
    val hasMore: Boolean = false,
)

fun parseBotTasksPage(json: JSONObject, requestedPage: Int = 1): BotTasksPage {
    val arr = json.optJSONArray("tasks")
        ?: json.optJSONArray("items")
        ?: json.optJSONArray("data")
        ?: JSONArray()
    val tasks = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            parseBotUnifiedTask(obj)?.let { add(it) }
        }
    }.sortedWith(
        compareByDescending<BotUnifiedTask> { it.status.isActive }
            .thenByDescending { maxOf(it.updatedAt, it.createdAt) },
    )
    val nextCursor = json.mStr("nextCursor", "next_cursor", "cursor").ifBlank { null }
    val page = if (json.has("page") && !json.isNull("page")) json.optInt("page", requestedPage).coerceAtLeast(1) else requestedPage
    val totalPages = if (json.has("totalPages") && !json.isNull("totalPages")) json.optInt("totalPages", 0).takeIf { it > 0 }
    else if (json.has("total_pages") && !json.isNull("total_pages")) json.optInt("total_pages", 0).takeIf { it > 0 }
    else null
    val total = if (json.has("total") && !json.isNull("total")) json.optInt("total", -1).takeIf { it >= 0 } else null
    val explicitHasMore = when {
        json.has("hasMore") -> json.optBoolean("hasMore", false)
        json.has("has_more") -> json.optBoolean("has_more", false)
        else -> null
    }
    val hasMore = explicitHasMore ?: (nextCursor != null || (totalPages != null && page < totalPages))

    return BotTasksPage(
        tasks = tasks,
        nextCursor = nextCursor,
        page = page,
        totalPages = totalPages,
        total = total,
        hasMore = hasMore,
    )
}

fun filterBotTasks(
    tasks: List<BotUnifiedTask>,
    filter: BotTaskFilter,
): List<BotUnifiedTask> = tasks
    .filter { filter.matches(it.status) }
    .sortedWith(
        compareByDescending<BotUnifiedTask> { it.status.isActive }
            .thenByDescending { maxOf(it.updatedAt, it.createdAt) },
    )

fun countBotTasksByFilter(tasks: List<BotUnifiedTask>): Map<BotTaskFilter, Int> = mapOf(
    BotTaskFilter.ALL to tasks.size,
    BotTaskFilter.RUNNING to tasks.count { BotTaskFilter.RUNNING.matches(it.status) },
    BotTaskFilter.WAITING to tasks.count { BotTaskFilter.WAITING.matches(it.status) },
    BotTaskFilter.FAILED to tasks.count { BotTaskFilter.FAILED.matches(it.status) },
)

fun mergeBotTasksMap(
    current: Map<String, BotUnifiedTask>,
    incoming: List<BotUnifiedTask>,
): Map<String, BotUnifiedTask> {
    if (incoming.isEmpty()) return current
    val out = LinkedHashMap(current)
    incoming.forEach { t -> out[t.id] = t }
    return out
}

/** Newest-wins version stamp for a task (server page vs. live SSE update). */
private fun botTaskVersionOf(t: BotUnifiedTask): Long = maxOf(t.updatedAt, t.createdAt)

/**
 * Merges a server page into the live map without wiping fresher SSE updates:
 * an entry is replaced only when the incoming task is at least as new as the
 * cached one. Tasks missing from the page (e.g. SSE-only arrivals during the
 * request) are kept.
 */
fun mergeBotTasksPreferNewer(
    current: Map<String, BotUnifiedTask>,
    incoming: List<BotUnifiedTask>,
): Map<String, BotUnifiedTask> {
    if (incoming.isEmpty()) return current
    val out = LinkedHashMap(current)
    incoming.forEach { t ->
        val prev = out[t.id]
        if (prev == null || botTaskVersionOf(t) >= botTaskVersionOf(prev)) out[t.id] = t
    }
    return out
}

fun sampleBotTasksForFilters(): List<BotUnifiedTask> = listOf(
    BotUnifiedTask(
        id = "tsk_run",
        kind = "research",
        title = "بحث عميق عن مورّدي عبوات العطور",
        status = BotTaskStatus.RUNNING,
        progress = 64,
        currentStep = "مقارنة الأسعار وتجهيز الجدول",
        currentTool = "deep_research",
        updatedAt = 3_000L,
    ),
    BotUnifiedTask(
        id = "tsk_wait",
        kind = "bot",
        title = "إرسال عرض الأسعار إلى المورّد بالبريد",
        status = BotTaskStatus.WAITING_APPROVAL,
        progress = 80,
        approvalReasonAr = "يحتاج المساعد لموافقتك قبل إرسال البريد الإلكتروني.",
        updatedAt = 2_500L,
    ),
    BotUnifiedTask(
        id = "tsk_fail",
        kind = "build",
        title = "بناء صفحة الهبوط لمتجر العطور",
        status = BotTaskStatus.FAILED,
        progress = 45,
        errorCode = "timeout",
        errorAr = "انتهت المهلة قبل ما تكمّل الخطوة.",
        nextStepAr = "اضغط «استئناف» للمتابعة من نفس النقطة.",
        resumeToken = "rt_resume_45",
        updatedAt = 2_000L,
    ),
)

/** Compact flag-gated entry row inside BgTaskSheet (`BgTasks.kt`) to jump to the full Tasks & Queues screen. */
@Composable
fun BotTasksEntryBanner(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 16.dp, lift = 6.dp)
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("bot_tasks_entry_banner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(W.zinc100),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.PlaylistPlay, contentDescription = null, tint = Ink, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bm("مهام مساعدك والطوابير", "Assistant tasks & queues"),
                color = Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = bm("تصفية الجارية · المعلقة · الفاشلة مع استئناف فوري", "Filter running · waiting · failed with instant resume"),
                color = W.muted,
                fontSize = 11.5.sp,
            )
        }
        Icon(Icons.Outlined.ChevronLeft, contentDescription = null, tint = W.muted, modifier = Modifier.size(20.dp))
    }
}

/**
 * Full Tasks & Queues screen (`P04-09`) with filters (`running` / `waiting` / `failed` / `all`),
 * pagination, live SSE updates, cancel, and resume from the exact failed step.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotTasksScreenSheet(
    preview: Boolean = false,
    botId: String? = null,
    initialFilter: BotTaskFilter = BotTaskFilter.ALL,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var tasksById by remember {
        mutableStateOf<Map<String, BotUnifiedTask>>(
            if (preview) sampleBotTasksForFilters().associateBy { it.id } else emptyMap(),
        )
    }
    var selectedFilter by remember { mutableStateOf(initialFilter) }
    var loading by remember { mutableStateOf(!preview) }
    var loadingMore by remember { mutableStateOf(false) }
    var nextCursor by remember { mutableStateOf<String?>(null) }
    var currentPage by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(false) }
    var comingSoon by remember { mutableStateOf(false) }
    var comingSoonMsg by remember { mutableStateOf<Pair<String, String>?>(null) }
    var bannerError by remember { mutableStateOf<BotArabicError?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var busyIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun loadFirstPage(filter: BotTaskFilter = selectedFilter) {
        if (preview) return
        val requested = filter
        scope.launch {
            loading = true
            bannerError = null
            when (val res = BotApi.listTasksPage(botId = botId, filter = filter, page = 1, limit = 30)) {
                is BotApiResult.Success -> {
                    // Drop stale responses: the user may have switched filters
                    // while this request was in flight. Applying its cursor to
                    // another filter corrupts pagination.
                    if (requested != selectedFilter) {
                        loading = false
                        return@launch
                    }
                    comingSoon = false
                    // Merge, newest-wins: a full replace would wipe live SSE
                    // updates that arrived between request and response.
                    tasksById = mergeBotTasksPreferNewer(tasksById, res.data.tasks)
                    nextCursor = res.data.nextCursor
                    currentPage = res.data.page
                    hasMore = res.data.hasMore
                }
                is BotApiResult.ComingSoon -> {
                    comingSoon = true
                    comingSoonMsg = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> {
                    bannerError = res.error
                }
            }
            loading = false
        }
    }

    fun loadNextPage() {
        if (preview || loadingMore || !hasMore) return
        val requested = selectedFilter
        scope.launch {
            loadingMore = true
            bannerError = null
            when (
                val res = BotApi.listTasksPage(
                    botId = botId,
                    filter = requested,
                    cursor = nextCursor,
                    page = currentPage + 1,
                    limit = 30,
                )
            ) {
                is BotApiResult.Success -> {
                    // The cursor belongs to `requested`; ignore the page when
                    // the user has since switched filters.
                    if (requested != selectedFilter) {
                        loadingMore = false
                        return@launch
                    }
                    tasksById = mergeBotTasksPreferNewer(tasksById, res.data.tasks)
                    nextCursor = res.data.nextCursor
                    currentPage = res.data.page
                    hasMore = res.data.hasMore
                }
                is BotApiResult.ComingSoon -> {
                    hasMore = false
                }
                is BotApiResult.Error -> {
                    bannerError = res.error
                }
            }
            loadingMore = false
        }
    }

    LaunchedEffect(botId, preview, initialFilter) {
        if (preview) return@LaunchedEffect
        // Load the filter that is actually shown: loading ALL while displaying
        // another filter would pair that filter with ALL's cursor on page 2.
        selectedFilter = initialFilter
        loadFirstPage(initialFilter)
        BotApi.streamEvents(botId = botId).collect { sig ->
            if (sig is BotStreamSignal.Event) {
                tasksById = reduceBotEvent(tasksById, sig.event)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        dragHandle = { NajeGrabber() },
    ) {
        BotTasksScreenContent(
            tasks = tasksById.values.toList(),
            selectedFilter = selectedFilter,
            loading = loading,
            loadingMore = loadingMore,
            hasMore = hasMore,
            comingSoon = comingSoon,
            comingSoonMsg = comingSoonMsg,
            bannerError = bannerError,
            statusNotice = statusNotice,
            busyIds = busyIds,
            onSelectFilter = { next ->
                selectedFilter = next
                if (!preview && !comingSoon) loadFirstPage(next)
            },
            onRefresh = { if (preview) statusNotice = bm("المعاينة محلية — التحديث من الخادم بالجلسة الحقيقية.", "Preview is local — server refresh runs in the live session.") else loadFirstPage(selectedFilter) },
            onLoadMore = { loadNextPage() },
            onDismissNotice = { statusNotice = null },
            onCancel = { task ->
                if (task.id in busyIds) return@BotTasksScreenContent
                if (preview) {
                    tasksById = tasksById + (task.id to task.copy(status = BotTaskStatus.CANCELLED))
                    statusNotice = bm("تم إيقاف المهمة.", "Task cancelled.")
                    return@BotTasksScreenContent
                }
                busyIds = busyIds + task.id
                bannerError = null
                scope.launch {
                    when (val res = BotApi.cancelTask(task.id)) {
                        is BotApiResult.Success -> {
                            val updated = res.data ?: task.copy(status = BotTaskStatus.CANCELLED)
                            tasksById = tasksById + (task.id to updated)
                            statusNotice = bm("تم إيقاف المهمة.", "Task cancelled.")
                        }
                        is BotApiResult.ComingSoon -> {
                            comingSoon = true
                            comingSoonMsg = res.messageAr to res.messageEn
                        }
                        is BotApiResult.Error -> bannerError = res.error
                    }
                    busyIds = busyIds - task.id
                }
            },
            onResume = { task ->
                if (task.id in busyIds) return@BotTasksScreenContent
                if (preview) {
                    tasksById = tasksById + (
                        task.id to task.copy(
                            status = BotTaskStatus.RUNNING,
                            errorCode = null,
                            errorAr = null,
                            nextStepAr = null,
                            errorEn = null,
                            nextStepEn = null,
                        )
                    )
                    statusNotice = bm("تم استئناف المهمة من نفس النقطة.", "Task resumed from last checkpoint.")
                    return@BotTasksScreenContent
                }
                busyIds = busyIds + task.id
                bannerError = null
                scope.launch {
                    when (val res = BotApi.resumeTask(task.id, task.resumeToken)) {
                        is BotApiResult.Success -> {
                            val updated = res.data ?: task.copy(
                                status = BotTaskStatus.RUNNING,
                                errorCode = null,
                                errorAr = null,
                                nextStepAr = null,
                                errorEn = null,
                                nextStepEn = null,
                            )
                            tasksById = tasksById + (task.id to updated)
                            statusNotice = bm("تم استئناف المهمة من نفس النقطة.", "Task resumed from last checkpoint.")
                        }
                        is BotApiResult.ComingSoon -> {
                            comingSoon = true
                            comingSoonMsg = res.messageAr to res.messageEn
                        }
                        is BotApiResult.Error -> bannerError = res.error
                    }
                    busyIds = busyIds - task.id
                }
            },
        )
    }
}

@Composable
fun BotTasksScreenContent(
    tasks: List<BotUnifiedTask>,
    selectedFilter: BotTaskFilter,
    loading: Boolean,
    loadingMore: Boolean,
    hasMore: Boolean,
    comingSoon: Boolean,
    comingSoonMsg: Pair<String, String>?,
    bannerError: BotArabicError?,
    statusNotice: String?,
    busyIds: Set<String>,
    onSelectFilter: (BotTaskFilter) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onDismissNotice: () -> Unit,
    onCancel: (BotUnifiedTask) -> Unit,
    onResume: (BotUnifiedTask) -> Unit,
    modifier: Modifier = Modifier,
) {
    val en = !Lang.rtl
    val counts = remember(tasks) { countBotTasksByFilter(tasks) }
    val filtered = remember(tasks, selectedFilter) { filterBotTasks(tasks, selectedFilter) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp)
            .testTag("bot_tasks_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ── Header ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bm("المهام والطوابير", "Tasks & Queues"),
                    color = Ink,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = bm("تابع المهام الجارية والمعلقة واستأنف الفاشلة من نفس النقطة.", "Monitor running & waiting tasks and resume failed ones."),
                    color = W.muted,
                    fontSize = 12.sp,
                )
            }
            IconButton(onClick = onRefresh, enabled = !loading, modifier = Modifier.floatingCircle()) {
                Icon(Icons.Outlined.Refresh, contentDescription = bm("تحديث", "Refresh"), tint = Ink)
            }
        }

        // ── Filter bar: All / Running / Waiting / Failed ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BotTaskFilter.entries.forEach { f ->
                val count = counts[f] ?: 0
                val tag = "bot_tasks_filter_${f.wire ?: "all"}"
                BotFilterPill(
                    label = "${f.label(en)} ($count)",
                    selected = selectedFilter == f,
                    accent = f.accentColor(),
                    onClick = { onSelectFilter(f) },
                    modifier = Modifier.testTag(tag),
                )
            }
        }

        if (loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = W.zinc100)
        }

        statusNotice?.let { notice ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(W.emerald.copy(alpha = if (IsDark) 0.16f else 0.10f))
                    .border(1.dp, W.emerald.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onDismissNotice)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = W.emerald, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(notice, color = Ink, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                Icon(Icons.Outlined.Close, contentDescription = null, tint = W.muted, modifier = Modifier.size(15.dp))
            }
        }

        bannerError?.let { BotInlineErrorBanner(error = it) }

        when {
            comingSoon -> {
                BotComingSoonCard(
                    messageAr = comingSoonMsg?.first ?: "شاشة المهام والطوابير قريباً على حسابك.",
                    messageEn = comingSoonMsg?.second ?: Loc.en("Assistant Tasks & Queues screen is coming soon."),
                )
            }
            !loading && filtered.isEmpty() -> {
                val (emptyTitle, emptyDesc) = when (selectedFilter) {
                    BotTaskFilter.RUNNING -> bm("لا توجد مهام قيد التشغيل حالياً", "No running tasks") to
                        bm("أي مهمة جديدة تبدأها ستظهر هنا فوراً.", "Any task you start will appear here live.")
                    BotTaskFilter.WAITING -> bm("لا توجد مهام بانتظار موافقتك", "No waiting tasks") to
                        bm("المهام التي تحتاج تأكيدك تظهر هنا.", "Tasks awaiting your confirmation appear here.")
                    BotTaskFilter.FAILED -> bm("لا توجد مهام فاشلة", "No failed tasks") to
                        bm("كل المهام تعمل بسلاسة الآن.", "Everything is running smoothly.")
                    BotTaskFilter.ALL -> bm("لا توجد مهام مسجّلة بعد", "No tasks yet") to
                        bm("مهام مساعدك والطوابير الخلفية تظهر هنا.", "Assistant tasks and background queues appear here.")
                }
                EmptyState(
                    icon = Icons.Outlined.TaskAlt,
                    title = emptyTitle,
                    body = emptyDesc,
                    modifier = Modifier.fillMaxWidth().najeGlass(radius = 18.dp, lift = 6.dp).padding(20.dp),
                )
            }
            else -> {
                filtered.forEach { task ->
                    val busy = task.id in busyIds
                    BotTaskCard(
                        task = task,
                        busy = busy,
                        onCancel = if (task.canCancel) ({ onCancel(task) }) else null,
                        onResume = if (task.canResume) ({ onResume(task) }) else null,
                        modifier = Modifier.testTag("bot_tasks_card_${task.id}"),
                    )
                }
                if (hasMore) {
                    OutlinedButton(
                        onClick = onLoadMore,
                        enabled = !loadingMore,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bot_tasks_load_more"),
                    ) {
                        Text(
                            text = if (loadingMore) bm("جاري التحميل…", "Loading…") else bm("تحميل المزيد", "Load more"),
                            color = Ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
