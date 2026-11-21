package com.qelva.naje

import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private fun srcText(ar: String, en: String) = if (Lang.en) en else ar

// Exact Lucide icons used in NajeSource.tsx
private val LuSourceLink2: ImageVector by lazy {
    lu("link-2", "M9 17H7A5 5 0 0 1 7 7h2", "M15 7h2a5 5 0 1 1 0 10h-2", "M8 12h8")
}
private val LuSourceListChecks: ImageVector by lazy {
    lu("list-checks", "m3 17 2 2 4-4", "m3 7 2 2 4-4", "M13 6h8", "M13 12h8", "M13 18h8")
}
private val LuSourceQuote: ImageVector by lazy {
    lu(
        "quote",
        "M16 3a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2 1 1 0 0 1 1 1v1a2 2 0 0 1-2 2 1 1 0 0 0-1 1v2a1 1 0 0 0 1 1 6 6 0 0 0 6-6V5a2 2 0 0 0-2-2z",
        "M5 3a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2 1 1 0 0 1 1 1v1a2 2 0 0 1-2 2 1 1 0 0 0-1 1v2a1 1 0 0 0 1 1 6 6 0 0 0 6-6V5a2 2 0 0 0-2-2z",
    )
}
private val LuSourceGitCompare: ImageVector by lazy {
    lu(
        "git-compare",
        "M15 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
        "M3 6a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
        "M13 6h3a2 2 0 0 1 2 2v7",
        "M11 18H8a2 2 0 0 1-2-2V9",
    )
}
private val LuSourceTable2: ImageVector by lazy {
    lu(
        "table-2",
        "M9 3H5a2 2 0 0 0-2 2v4m6-6h10a2 2 0 0 1 2 2v4M9 3v18m0 0h10a2 2 0 0 0 2-2V9M9 21H5a2 2 0 0 1-2-2V9m0 0h18",
    )
}
private val LuSourceUpload: ImageVector by lazy {
    lu("upload", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "m17 8-5-5-5 5", "M12 3v12")
}

// G10-027: Exact 5 source starter prompts from NajeSource.tsx
data class SourcePromptStarter(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val shortLabelAr: String,
    val shortLabelEn: String,
    val promptAr: String,
    val promptEn: String,
    val icon: ImageVector,
)

val NAJE_SOURCE_STARTERS: List<SourcePromptStarter> by lazy {
    listOf(
        SourcePromptStarter(
            id = "summarize-sources",
            labelAr = "لخّص المصادر المرفقة...",
            labelEn = "Summarize attached sources...",
            shortLabelAr = "تلخيص المصادر",
            shortLabelEn = "Summarize",
            promptAr = "لخّص لي المصادر المرفقة بشكل مرتب وواضح:\n- الفكرة الرئيسية لكل مصدر\n- أهم المعلومات والأرقام المذكورة\n- الخلاصة العملية بدون أي إضافة خارجية",
            promptEn = "Summarize the attached sources clearly:\n- Main idea of each source\n- Key facts and figures\n- Practical takeaway without outside additions",
            icon = LuFileText,
        ),
        SourcePromptStarter(
            id = "key-points",
            labelAr = "استخرج أهم النقاط...",
            labelEn = "Extract key points...",
            shortLabelAr = "أهم النقاط",
            shortLabelEn = "Key points",
            promptAr = "استخرج أهم النقاط والحقائق الأساسية من المصادر المرفقة في شكل نقاط مرقمة مع ذكر رقم المصدر أمام كل نقطة.",
            promptEn = "Extract the main points and facts from the attached sources as a numbered list with the source number next to each point.",
            icon = LuSourceListChecks,
        ),
        SourcePromptStarter(
            id = "cite-answer",
            labelAr = "أجب من المصادر مع التوثيق...",
            labelEn = "Answer with citations...",
            shortLabelAr = "إجابة موثّقة",
            shortLabelEn = "Cited answer",
            promptAr = "أجب عن سؤالي التالي حصرياً من المصادر المرفقة مع الاقتباس وذكر رقم المصدر:\nالسؤال: ",
            promptEn = "Answer my question strictly from the attached sources with quotes and source numbers:\nQuestion: ",
            icon = LuSourceQuote,
        ),
        SourcePromptStarter(
            id = "compare-sources",
            labelAr = "قارن بين المصادر...",
            labelEn = "Compare sources...",
            shortLabelAr = "مقارنة المصادر",
            shortLabelEn = "Compare",
            promptAr = "قارن بين المصادر المرفقة من حيث:\n- نقاط الاتفاق\n- نقاط الاختلاف أو التعارض\n- التفاصيل التي ينفرد بها كل مصدر",
            promptEn = "Compare the attached sources across:\n- Points of agreement\n- Differences or conflicts\n- Details unique to each source",
            icon = LuSourceGitCompare,
        ),
        SourcePromptStarter(
            id = "structured-table",
            labelAr = "رتّب المعلومات في جدول...",
            labelEn = "Organize in a table...",
            shortLabelAr = "تنظيم بجدول",
            shortLabelEn = "Table",
            promptAr = "نظّم البيانات والمعلومات الموجودة في مصادري داخل جدول واضح ومقروء مع ذكر رقم المصدر المرجعي.",
            promptEn = "Organize the data and details from my sources into a clear table with reference source numbers.",
            icon = LuSourceTable2,
        ),
    )
}

/**
 * G10-024: Exact NajeSource StudioHeader tab pill switcher (chat vs sources + count badge).
 * Mirrors NajeSource.tsx lines 964-1001.
 */
@Composable
fun NajeSourceTabHeader(
    tab: String,
    sourcesCount: Int,
    onTab: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val trayBg = if (dark) Color(0xE618181B) else Color(0xE6FFFFFF)
    val trayBorder = if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7)
    val activeBg = if (dark) Color(0xFF27272A) else Color(0xFF18181B)
    val inactiveFg = Color(0xFF71717A)

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(trayBg)
            .border(1.dp, trayBorder, RoundedCornerShape(12.dp))
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val chatOn = tab == "chat"
        Row(
            modifier = Modifier
                .height(32.dp)
                .then(if (chatOn) Modifier.shadow(1.dp, RoundedCornerShape(8.dp)) else Modifier)
                .clip(RoundedCornerShape(8.dp))
                .background(if (chatOn) activeBg else Color.Transparent)
                .clickable { onTab("chat") }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(LuMessageSquare, null, tint = if (chatOn) Color.White else inactiveFg, modifier = Modifier.size(14.dp))
            Text(
                text = srcText("الدردشة", "Chat"),
                color = if (chatOn) Color.White else inactiveFg,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        val srcOn = tab == "sources"
        Row(
            modifier = Modifier
                .height(32.dp)
                .then(if (srcOn) Modifier.shadow(1.dp, RoundedCornerShape(8.dp)) else Modifier)
                .clip(RoundedCornerShape(8.dp))
                .background(if (srcOn) activeBg else Color.Transparent)
                .clickable { onTab("sources") }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(LuBookOpen, null, tint = if (srcOn) Color.White else inactiveFg, modifier = Modifier.size(14.dp))
            Text(
                text = srcText("المصادر", "Sources"),
                color = if (srcOn) Color.White else inactiveFg,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            if (sourcesCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            when {
                                srcOn -> Color.White.copy(alpha = 0.15f)
                                dark -> Color(0xFF27272A)
                                else -> Color(0xCCE4E4E7)
                            },
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = sourcesCount.toString(),
                        color = when {
                            srcOn -> Color.White
                            dark -> Color(0xFFD4D4D8)
                            else -> Color(0xFF3F3F46)
                        },
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }
        }
    }
}

/**
 * G10-027: Exact NajeSource empty chat state (title "ناجي من مصادرك", description, 5 starter chips with icons + shortLabel, add-source & upload buttons).
 * Mirrors NajeSource.tsx lines 1361-1420.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NajeSourceEmptyState(
    sourcesCount: Int,
    adding: Boolean = false,
    onSelectPrompt: (String) -> Unit,
    onOpenSources: () -> Unit,
    onUploadFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val chipBg = if (dark) Color(0xFF131620) else Color(0xFFF8F8FA)
    val chipBorder = if (dark) Color(0xE627272A) else Color(0xE6E4E4E7)
    val iconBoxBg = if (dark) Color(0xE627272A) else Color.White
    val iconBoxBorder = if (dark) Color(0xFF3F3F46) else Color(0xCCE4E4E7)
    val primaryBg = if (dark) Color.White else Color(0xFF18181B)
    val primaryFg = if (dark) Color(0xFF18181B) else Color.White
    val secondaryBg = if (dark) Color(0xFF131620) else Color.White
    val secondaryFg = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = srcText("ناجي من مصادرك", "Naje from your sources"),
            color = W.ink,
            fontSize = 24.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.4).sp,
            textAlign = TextAlign.Center,
        )
        Text(
            text = srcText(
                "إذا بدك ناجي يجاوب إجابة مباشرة من مصادرك بس، اضغط على أيقونة القفل",
                "If you want Naje to answer strictly from your sources, tap the lock icon.",
            ),
            color = W.muted,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp, bottom = 18.dp).widthIn(max = 420.dp),
        )

        BoxWithConstraints(Modifier.fillMaxWidth().widthIn(max = 576.dp)) {
            val compact = maxWidth < 520.dp
            if (compact) {
                // 2-column grid matching grid-cols-2 gap-1.5, with 5th starter centered at half width
                Column(
                    Modifier.fillMaxWidth().widthIn(max = 380.dp).align(Alignment.Center),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val pairs = NAJE_SOURCE_STARTERS.take(4).chunked(2)
                    pairs.forEach { rowItems ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowItems.forEach { item ->
                                SourceStarterChip(
                                    item = item,
                                    compact = true,
                                    bg = chipBg,
                                    border = chipBorder,
                                    iconBg = iconBoxBg,
                                    iconBorder = iconBoxBorder,
                                    onClick = { onSelectPrompt(srcText(item.promptAr, item.promptEn)) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    NAJE_SOURCE_STARTERS.getOrNull(4)?.let { last ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            SourceStarterChip(
                                item = last,
                                compact = true,
                                bg = chipBg,
                                border = chipBorder,
                                iconBg = iconBoxBg,
                                iconBorder = iconBoxBorder,
                                onClick = { onSelectPrompt(srcText(last.promptAr, last.promptEn)) },
                                modifier = Modifier.fillMaxWidth(0.5f),
                            )
                        }
                    }
                }
            } else {
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NAJE_SOURCE_STARTERS.forEach { item ->
                        SourceStarterChip(
                            item = item,
                            compact = false,
                            bg = chipBg,
                            border = chipBorder,
                            iconBg = iconBoxBg,
                            iconBorder = iconBoxBorder,
                            onClick = { onSelectPrompt(srcText(item.promptAr, item.promptEn)) },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(primaryBg)
                    .clickable(onClick = onOpenSources)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(LuBookOpen, null, tint = primaryFg, modifier = Modifier.size(14.dp))
                Text(
                    text = if (sourcesCount == 0) {
                        srcText("إضافة مصادر", "Add sources")
                    } else {
                        srcText("إدارة المصادر ($sourcesCount)", "Manage sources ($sourcesCount)")
                    },
                    color = primaryFg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(secondaryBg)
                    .border(1.dp, chipBorder, RoundedCornerShape(12.dp))
                    .clickable(enabled = !adding, onClick = onUploadFile)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (adding) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.6.dp, color = W.ink)
                } else {
                    Icon(LuSourceUpload, null, tint = W.ink, modifier = Modifier.size(14.dp))
                }
                Text(
                    text = srcText("رفع ملف / PDF", "Upload file / PDF"),
                    color = secondaryFg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun SourceStarterChip(
    item: SourcePromptStarter,
    compact: Boolean,
    bg: Color,
    border: Color,
    iconBg: Color,
    iconBorder: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .shadow(1.dp, RoundedCornerShape(12.dp), ambientColor = Color(0x0D000000), spotColor = Color(0x0D000000))
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 7.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 20.dp else 24.dp)
                .clip(RoundedCornerShape(if (compact) 6.dp else 8.dp))
                .background(iconBg)
                .border(1.dp, iconBorder, RoundedCornerShape(if (compact) 6.dp else 8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(item.icon, null, tint = W.ink, modifier = Modifier.size(if (compact) 12.dp else 14.dp))
        }
        Text(
            text = if (compact) srcText(item.shortLabelAr, item.shortLabelEn) else srcText(item.labelAr, item.labelEn),
            color = if (IsDark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
            fontSize = if (compact) 11.sp else 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * G10-026: Exact NajeSource list item card (rounded-xl bordered elevated card, title 15sp bold, type·url 10sp muted, excerpt 11sp 2-line clamp, trash icon).
 */
@Composable
fun NajeSourceItemCard(
    item: JSONObject,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val cardBg = if (dark) Color(0xFF131620) else Color.White
    val cardBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val title = item.optString("title").ifBlank { srcText("مصدر", "Source") }
    val type = item.optString("type").ifBlank { "file" }
    val url = item.optString("url").takeUnless { it == "null" }.orEmpty()
    val excerpt = item.optString("excerpt").takeUnless { it == "null" }.orEmpty()
    val meta = if (url.isNotBlank()) "$type · $url" else type

    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(1.dp, RoundedCornerShape(12.dp), ambientColor = Color(0x0D000000), spotColor = Color(0x0D000000))
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = W.ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = meta,
                color = W.muted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (excerpt.isNotBlank()) {
                Text(
                    text = excerpt,
                    color = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B),
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center,
        ) {
            Icon(LuTrash2, tr(R.string.sl_delete), tint = W.muted, modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * Web NajeSource library & full tabbed source workspace (G10-024, G10-025, G10-026, G10-027):
 * - G10-024: Chat / Sources pill header with live source count badge
 * - G10-025: Rounded-2xl Add Link form + Paste Text form + Upload Doc & Upload Image buttons with Toast feedback
 * - G10-026: Rounded-xl bordered elevated item cards (15sp bold title, 10sp type·url, 11sp 2-line excerpt, trash icon + "تم الحذف" toast)
 * - G10-027: NajeSource empty chat state with 5 source-specific starter chips & icons on the Chat tab
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SourceLibrary(ws: String?, preview: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = System.currentTimeMillis()
    val dark = IsDark

    var activeWs by remember(ws) { mutableStateOf(ws) }
    var tab by remember { mutableStateOf("sources") }
    var pasteUrl by remember { mutableStateOf("") }
    var pasteText by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var ask by remember { mutableStateOf<JSONObject?>(null) }
    var items by remember {
        mutableStateOf<List<JSONObject>?>(
            if (preview) {
                listOf(
                    JSONObject()
                        .put("_id", "a").put("id", "a")
                        .put("title", "menu-autumn.pdf")
                        .put("type", "pdf")
                        .put("excerpt", srcText("قائمة موسم الخريف الكاملة مع الأسعار وملاحظات التحضير.", "Full autumn menu with pricing and prep notes."))
                        .put("createdAt", now - 3_600_000),
                    JSONObject()
                        .put("_id", "b").put("id", "b")
                        .put("title", tr(R.string.sl_sample_note))
                        .put("type", "text")
                        .put("excerpt", srcText("نقاط الاجتماع الأسبوعي وأولويات التسليم.", "Weekly meeting takeaways and delivery priorities."))
                        .put("createdAt", now - 86_400_000),
                    JSONObject()
                        .put("_id", "c").put("id", "c")
                        .put("title", "https://qelvaai.com/guide")
                        .put("type", "url")
                        .put("url", "https://qelvaai.com/guide")
                        .put("excerpt", srcText("دليل الاستخدام والأسئلة المتكررة من الموقع الرسمي.", "Usage guide and FAQ from the official site."))
                        .put("createdAt", now - 2 * 86_400_000),
                )
            } else {
                if (ws == null) emptyList() else null
            },
        )
    }

    if (!preview && activeWs != null) {
        LaunchedEffect(activeWs) {
            runCatching { Backend.sourceItems(activeWs!!) }
                .onSuccess { items = it; err = null }
                .onFailure { err = it.message; if (items == null) items = emptyList() }
        }
    }

    fun showToast(msg: String) {
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    }

    fun handleAddedResponse(res: JSONObject, fallbackTitle: String, fallbackType: String, fallbackUrl: String = "", fallbackExcerpt: String = "") {
        val nextWs = res.optString("workspaceId").takeIf { it.isNotBlank() }
        if (nextWs != null) activeWs = nextWs
        val serverItem = res.optJSONObject("item")?.apply {
            if (!has("_id")) put("_id", optString("id").ifBlank { "src_${System.currentTimeMillis()}" })
        } ?: JSONObject()
            .put("_id", "src_${System.currentTimeMillis()}")
            .put("id", "src_${System.currentTimeMillis()}")
            .put("title", fallbackTitle)
            .put("type", fallbackType)
            .apply {
                if (fallbackUrl.isNotBlank()) put("url", fallbackUrl)
                if (fallbackExcerpt.isNotBlank()) put("excerpt", fallbackExcerpt.take(180))
            }
        val itemId = serverItem.optString("_id").ifBlank { serverItem.optString("id") }
        items = listOf(serverItem) + (items ?: emptyList()).filter { it.optString("_id").ifBlank { it.optString("id") } != itemId }
        showToast(srcText("انضاف المصدر بنجاح", "Source added"))
    }

    fun addUrlSource(raw: String) {
        val url = raw.trim()
        if (url.isEmpty() || adding) return
        if (preview) {
            handleAddedResponse(JSONObject(), url, "url", fallbackUrl = url, fallbackExcerpt = url)
            pasteUrl = ""
            return
        }
        adding = true
        err = null
        scope.launch {
            runCatching { Backend.sourceAdd(activeWs, "url", url, null, null, null, null, url) }
                .onSuccess { res ->
                    handleAddedResponse(res, url, "url", fallbackUrl = url)
                    pasteUrl = ""
                }
                .onFailure { e ->
                    val msg = e.message ?: srcText("تعذّر إضافة المصدر", "Could not add the source")
                    err = msg
                    showToast(msg)
                }
            adding = false
        }
    }

    fun addTextSource(raw: String) {
        val text = raw.trim()
        if (text.isEmpty() || adding) return
        val title = srcText("نص مضاف", "Pasted text")
        if (preview) {
            handleAddedResponse(JSONObject(), title, "text", fallbackExcerpt = text)
            pasteText = ""
            return
        }
        adding = true
        err = null
        scope.launch {
            runCatching { Backend.sourceAdd(activeWs, "text", title, text, null, null, null) }
                .onSuccess { res ->
                    handleAddedResponse(res, title, "text", fallbackExcerpt = text)
                    pasteText = ""
                }
                .onFailure { e ->
                    val msg = e.message ?: srcText("تعذّر إضافة المصدر", "Could not add the source")
                    err = msg
                    showToast(msg)
                }
            adding = false
        }
    }

    fun uploadUri(uri: Uri, asImage: Boolean) {
        if (adding) return
        adding = true
        err = null
        scope.launch {
            runCatching {
                val fileName = ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                } ?: if (asImage) "image.jpg" else "document"
                val mime = ctx.contentResolver.getType(uri) ?: if (asImage) "image/jpeg" else "application/octet-stream"
                val bytes = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } }
                    ?: error(srcText("ما قدرنا نقرأ الملف.", "Could not read the file."))
                if (bytes.size > 15 * 1024 * 1024) {
                    error(srcText("حجم الملف أكبر من الحد المسموح (15MB).", "File exceeds the 15MB limit."))
                }
                val lower = fileName.lowercase()
                val isDocOrPdf = lower.endsWith(".pdf") || lower.endsWith(".docx") || lower.endsWith(".doc") || mime.contains("pdf") || mime.contains("word")
                if (preview) {
                    val kind = when {
                        asImage -> "image"
                        lower.endsWith(".pdf") -> "pdf"
                        isDocOrPdf -> "doc"
                        else -> "text"
                    }
                    handleAddedResponse(JSONObject(), fileName, kind)
                } else if (asImage) {
                    val dataUrl = "data:$mime;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}"
                    val res = Backend.sourceAdd(activeWs, "image", fileName, null, dataUrl, fileName, mime)
                    handleAddedResponse(res, fileName, "image")
                } else if (isDocOrPdf) {
                    showToast(srcText("عم نقرأ المستند ($fileName)...", "Reading document ($fileName)..."))
                    val dataUrl = "data:$mime;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}"
                    val kind = if (lower.endsWith(".pdf")) "pdf" else "doc"
                    val res = Backend.sourceAdd(activeWs, kind, fileName, null, dataUrl, fileName, mime)
                    handleAddedResponse(res, fileName, kind)
                } else {
                    val bodyText = bytes.toString(Charsets.UTF_8)
                    val res = Backend.sourceAdd(activeWs, "text", fileName, bodyText, null, null, null)
                    handleAddedResponse(res, fileName, "text", fallbackExcerpt = bodyText)
                }
            }.onFailure { e ->
                val msg = e.message ?: srcText("تعذّر رفع الملف", "Could not upload file")
                err = msg
                showToast(msg)
            }
            adding = false
        }
    }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) uploadUri(uri, asImage = false)
    }
    val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadUri(uri, asImage = true)
    }

    val cardBg = if (dark) Color(0xFF131620) else Color.White
    val cardBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val inputBg = if (dark) Color(0xFF18181B) else Color(0xFFFAFAFA)
    val bannerBg = if (dark) Color(0xB318181B) else Color(0xCCF4F4F5)
    val btnBg = if (dark) Color.White else Color(0xFF18181B)
    val btnFg = if (dark) Color(0xFF18181B) else Color.White
    val itemsList = items ?: emptyList()

    ModalBottomSheet(onDismissRequest = onClose, containerColor = W.canvas) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            // G10-024: Header with exact two-pill switcher (Chat vs Sources + count badge)
            Row(
                Modifier.fillMaxWidth().padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                NajeSourceTabHeader(
                    tab = tab,
                    sourcesCount = itemsList.size,
                    onTab = { tab = it },
                )
                Text(
                    text = srcText("إغلاق", "Close"),
                    color = W.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable(onClick = onClose).padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }

            if (tab == "chat") {
                // G10-027: Source-specific empty state with 5 starter chips & icons
                NajeSourceEmptyState(
                    sourcesCount = itemsList.size,
                    adding = adding,
                    onSelectPrompt = { prompt ->
                        copyToClipboard(ctx, "source-prompt", prompt)
                        showToast(srcText("اننسخ الأمر — الصقه بالدردشة", "Prompt copied — paste in chat"))
                        onClose()
                    },
                    onOpenSources = { tab = "sources" },
                    onUploadFile = { docPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f, fill = false),
                )
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Intro callout banner (rounded-2xl)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(bannerBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(LuBookOpen, null, tint = W.ink, modifier = Modifier.size(18.dp))
                        Text(
                            text = srcText(
                                "ضيف المستندات، الروابط، النصوص، أو الصور المرجعية. ناجي بفهم سياق رسالتك وبوصل للمصادر وقت الحاجة، ولما تفعّل القفل بيجاوب من المصادر بس.",
                                "Add documents, links, text, or reference images. Naje answers from your sources when needed, and stays strictly within them when locked.",
                            ),
                            color = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // G10-025: Add link form (rounded-2xl border, Link2 icon + "أضف رابط", https://..., "إضافة" button)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .shadow(1.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x0A000000), spotColor = Color(0x0A000000))
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(LuSourceLink2, null, tint = W.ink, modifier = Modifier.size(16.dp))
                            Text(
                                text = srcText("أضف رابط", "Add link"),
                                color = W.ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(inputBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                BasicTextField(
                                    value = pasteUrl,
                                    onValueChange = { pasteUrl = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = W.ink, fontSize = 13.sp),
                                    cursorBrush = SolidColor(W.ink),
                                    modifier = Modifier.fillMaxWidth(),
                                    decorationBox = { inner ->
                                        if (pasteUrl.isEmpty()) {
                                            Text("https://example.com/article", color = W.muted, fontSize = 13.sp)
                                        }
                                        inner()
                                    },
                                )
                            }
                        }
                        val canAddUrl = !adding && pasteUrl.isNotBlank()
                        Box(
                            Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (canAddUrl) btnBg else btnBg.copy(alpha = 0.45f))
                                .clickable(enabled = canAddUrl) { addUrlSource(pasteUrl) }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (adding) srcText("عم يستورد...", "Importing...") else srcText("إضافة", "Add link"),
                                color = btnFg,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }

                    // G10-025: Paste text form (rounded-2xl border)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .shadow(1.dp, RoundedCornerShape(16.dp), ambientColor = Color(0x0A000000), spotColor = Color(0x0A000000))
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(LuFileText, null, tint = W.ink, modifier = Modifier.size(16.dp))
                            Text(
                                text = srcText("لصق نص مباشرة", "Paste text directly"),
                                color = W.ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 76.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(inputBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            BasicTextField(
                                value = pasteText,
                                onValueChange = { pasteText = it },
                                minLines = 3,
                                maxLines = 6,
                                textStyle = TextStyle(color = W.ink, fontSize = 13.sp, lineHeight = 19.sp),
                                cursorBrush = SolidColor(W.ink),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { inner ->
                                    if (pasteText.isEmpty()) {
                                        Text(
                                            srcText("الصق أي مقال، محضر اجتماع، وثيقة أو نص هون...", "Paste an article, meeting notes, document, or any text here..."),
                                            color = W.muted,
                                            fontSize = 13.sp,
                                            lineHeight = 19.sp,
                                        )
                                    }
                                    inner()
                                },
                            )
                        }
                        val canSaveText = !adding && pasteText.isNotBlank()
                        Box(
                            Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (canSaveText) btnBg else btnBg.copy(alpha = 0.45f))
                                .clickable(enabled = canSaveText) { addTextSource(pasteText) }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (adding) srcText("عم يحفظ...", "Saving...") else srcText("احفظ النص كمصدر", "Save text as a source"),
                                color = btnFg,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }

                    // G10-025: Upload Document & Upload Image buttons
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                                .clickable(enabled = !adding) { docPicker.launch(arrayOf("*/*")) }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(LuFileText, null, tint = W.ink, modifier = Modifier.size(14.dp))
                            Text(
                                srcText("ارفع مستند (Word, PDF, نص)", "Upload document (Word, PDF, text)"),
                                color = W.ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(
                            Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                                .clickable(enabled = !adding) { imgPicker.launch("image/*") }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(LuImage, null, tint = W.ink, modifier = Modifier.size(14.dp))
                            Text(
                                srcText("ارفع صورة أو وثيقة مصوّرة", "Upload image or scanned doc"),
                                color = W.ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (adding) {
                            Row(
                                Modifier.height(36.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.6.dp, color = W.muted)
                                Text(srcText("عم يعالج ويحفظ…", "Processing and saving…"), color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }

                    // G10-026: Sources list header + cards
                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = srcText("المصادر المعتمدة هلأ", "Currently approved sources"),
                                color = W.ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (dark) Color.White.copy(alpha = 0.1f) else Color(0x1A18181B))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(itemsList.size.toString(), color = W.ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (itemsList.isNotEmpty()) {
                            Text(
                                text = srcText("روح ع الدردشة", "Go to chat"),
                                color = W.ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable(onClick = onClose),
                            )
                        }
                    }

                    val loaded = items
                    when {
                        loaded == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        loaded.isEmpty() -> Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.5.dp, cardBorder, RoundedCornerShape(16.dp))
                                .padding(vertical = 32.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(LuBookOpen, null, tint = W.muted, modifier = Modifier.size(30.dp))
                            Text(
                                srcText("ما في مصادر مضافة لسا.", "No sources added yet."),
                                color = W.muted,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                            Text(
                                srcText("ضيف رابط أو نص أو ملف فوق عشان تبلّش.", "Add a link, text, or file above to get started."),
                                color = W.muted.copy(alpha = 0.75f),
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 4.dp),
                                textAlign = TextAlign.Center,
                            )
                        }
                        else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            loaded.forEach { item ->
                                NajeSourceItemCard(item = item, onDelete = { ask = item })
                            }
                        }
                    }
                }
            }
        }
    }

    ask?.let { item ->
        AlertDialog(
            onDismissRequest = { ask = null },
            confirmButton = {
                TextButton({
                    ask = null
                    val id = item.optString("_id").ifBlank { item.optString("id") }
                    if (preview || activeWs == null) {
                        items = items?.filter { it !== item }
                        showToast(srcText("تم الحذف", "Deleted"))
                    } else {
                        scope.launch {
                            runCatching { Backend.sourceDelete(activeWs!!, id) }
                                .onSuccess {
                                    items = items?.filter { it !== item }
                                    showToast(srcText("تم الحذف", "Deleted"))
                                }
                                .onFailure { e ->
                                    err = e.message
                                    showToast(srcText("تعذّر الحذف", "Could not delete"))
                                }
                        }
                    }
                }) { Text(tr(R.string.sl_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton({ ask = null }) { Text(tr(R.string.sl_cancel)) } },
            title = { Text(tr(R.string.sl_ask)) },
            text = { Text(item.optString("title")) },
        )
    }
}

/** Web NajeDeveloper file tree + read-only viewer: GET /api/developer/workspace/:id and /api/developer/file. */
/** Files view state; Build keeps one per project so the Code tab comes back to the same file. */
class DevFilesState(preview: Boolean) {
    private val sample = listOf("src/App.tsx" to "tsx", "src/main.tsx" to "tsx", "src/styles.css" to "css", "package.json" to "json", "README.md" to "markdown")
    var tree by mutableStateOf<List<JSONObject>?>(if (preview) sample.map { (p, l) -> JSONObject().put("path", p).put("language", l).put("bytes", p.length * 97) } else null)
    var open by mutableStateOf<JSONObject?>(if (preview && PreviewFlags.sub == "files-open") JSONObject().put("path", "src/App.tsx").put("language", "tsx").put("content", "import { useState } from 'react';\n\nexport default function App() {\n  const [count, setCount] = useState(0);\n  return (\n    <main className=\"app\">\n      <h1>Naje Cafe</h1>\n      <button onClick={() => setCount(count + 1)}>Order ({count})</button>\n    </main>\n  );\n}\n") else null)
    var err by mutableStateOf<String?>(null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun DevFiles(ws: String?, preview: Boolean, onClose: () -> Unit) {
    val st = remember { DevFilesState(preview) }
    ModalBottomSheet(onClose) { DevFilesBody(ws, preview, st, Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) }
}

/** The Build Code tab: the same tree inline, filling the screen. */
@Composable fun DevFilesPane(ws: String?, preview: Boolean, st: DevFilesState, modifier: Modifier) =
    Box(modifier.background(W.canvas)) { DevFilesBody(ws, preview, st, Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 8.dp), maxH = 2000.dp) }

@Composable fun DevFilesBody(ws: String?, preview: Boolean, st: DevFilesState, modifier: Modifier, maxH: androidx.compose.ui.unit.Dp = 520.dp) {
    var tree by st::tree; var open by st::open; var err by st::err; val scope = rememberCoroutineScope()
    if (!preview && ws != null) LaunchedEffect(ws) { if (tree == null) runCatching { tree = Backend.devTree(ws) }.onFailure { err = it.message; tree = emptyList() } }
    Column(modifier) {
        val f = open
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (f != null) IconButton({ open = null }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = Ink) }
            Text(f?.optString("path") ?: tr(R.string.df_title), fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        if (f != null) {
            Text(tr(R.string.rc_lines, f.optString("content").lines().size), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
            CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                Box(Modifier.fillMaxWidth().heightIn(max = maxH).androidx_bg().verticalScrollCompat().horizontalScrollCompat().padding(14.dp)) {
                    Text(f.optString("content"), fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 12.5.sp, color = Ink, softWrap = false) } }
        } else { val l = tree
            when { l == null -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
                l.isEmpty() -> Text(tr(R.string.sl_empty), color = Muted, modifier = Modifier.padding(vertical = 24.dp))
                else -> LazyColumn(Modifier.heightIn(max = maxH).padding(top = 8.dp)) { items(l, key = { it.optString("path") }) { x ->
                    Row(Modifier.fillMaxWidth().clickableCompat { if (preview) open = JSONObject().put("path", x.optString("path")).put("content", "// " + x.optString("path") + "\n") else if (ws != null) scope.launch { runCatching { open = Backend.devFile(ws, x.optString("path")) }.onFailure { err = it.message } } }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Description, null, tint = Muted, modifier = Modifier.size(20.dp))
                        CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                            Text(x.optString("path"), Modifier.weight(1f).padding(horizontal = 12.dp), color = Ink, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        Text("${(x.optInt("bytes") + 1023) / 1024} KB", color = Muted, fontSize = 12.sp) } } } } }
    }
}
@Composable private fun Modifier.androidx_bg() = this.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f), androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
@Composable private fun Modifier.verticalScrollCompat() = this.verticalScroll(androidx.compose.foundation.rememberScrollState())
@Composable private fun Modifier.horizontalScrollCompat() = this.horizontalScroll(androidx.compose.foundation.rememberScrollState())
private fun Modifier.clickableCompat(f: () -> Unit) = this.clickable(onClick = f)
