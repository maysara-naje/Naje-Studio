package com.qelva.naje

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
private val LuSourceLock: ImageVector by lazy {
    lu("lock", "M5 11H19A2 2 0 0 1 21 13V20A2 2 0 0 1 19 22H5A2 2 0 0 1 3 20V13A2 2 0 0 1 5 11z", "M7 11V7a5 5 0 0 1 10 0v4")
}
private val LuSourceUnlock: ImageVector by lazy {
    lu("unlock", "M5 11H19A2 2 0 0 1 21 13V20A2 2 0 0 1 19 22H5A2 2 0 0 1 3 20V13A2 2 0 0 1 5 11z", "M7 11V7a5 5 0 0 1 9.9-1")
}
private val LuSourceCpu: ImageVector by lazy {
    lu(
        "source-cpu",
        "M6 4H18A2 2 0 0 1 20 6V18A2 2 0 0 1 18 20H6A2 2 0 0 1 4 18V6A2 2 0 0 1 6 4z",
        "M9 9H15V15H9V9z",
        "M9 1v3", "M15 1v3", "M9 20v3", "M15 20v3",
        "M20 9h3", "M20 14h3", "M1 9h3", "M1 14h3",
    )
}
private val LuSourceHardDrive: ImageVector by lazy {
    lu(
        "source-hard-drive",
        "M22 12H2",
        "M5.45 5.11 2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z",
        "M6 16h.01", "M10 16h.01",
    )
}
private val LuSourceTable: ImageVector by lazy {
    lu("source-table", "M12 3v18", "M5 3H19A2 2 0 0 1 21 5V19A2 2 0 0 1 19 21H5A2 2 0 0 1 3 19V5A2 2 0 0 1 5 3z", "M3 9h18", "M3 15h18")
}
private val LuSourcePresentation: ImageVector by lazy {
    lu("source-presentation", "M2 3h20", "M21 3v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V3", "m7 21 5-5 5 5")
}
private val LuSourceFileCheck: ImageVector by lazy {
    lu("source-file-check", "M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z", "M14 2v4a2 2 0 0 0 2 2h4", "m9 15 2 2 4-4")
}
private val LuSourceCheckCircle: ImageVector by lazy {
    lu("source-check-circle", "M12 2a10 10 0 1 0 0 20 10 10 0 1 0 0-20z", "m9 12 2 2 4-4")
}
private val LuSourceExternalLink: ImageVector by lazy {
    lu("source-external-link", "M15 3h6v6", "M10 14 21 3", "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6")
}
private val LuSourceLayout: ImageVector by lazy {
    lu("source-layout", "M5 3H19A2 2 0 0 1 21 5V19A2 2 0 0 1 19 21H5A2 2 0 0 1 3 19V5A2 2 0 0 1 5 3z", "M3 9h18", "M9 21V9")
}
private val LuSourceBot: ImageVector by lazy {
    lu("source-bot", "M12 8V4H8", "M6 8H18A2 2 0 0 1 20 10V18A2 2 0 0 1 18 20H6A2 2 0 0 1 4 18V10A2 2 0 0 1 6 8z", "M2 14h2", "M20 14h2", "M15 13v2", "M9 13v2")
}
private val LuSourceArrowLeft: ImageVector by lazy {
    lu("source-arrow-left", "m12 19-7-7 7-7", "M19 12H5")
}
private val LuSourceArrowRight: ImageVector by lazy {
    lu("source-arrow-right", "M5 12h14", "m12 5 7 7-7 7")
}
private val LuSourceMessageSquarePlus: ImageVector by lazy {
    lu(
        "source-message-square-plus",
        "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z",
        "M12 7v6",
        "M9 10h6",
    )
}
private val LuSourceXBold: ImageVector by lazy {
    lu("source-x-bold", "M18 6 6 18", "m6 6 12 12", sw = 2.5f)
}

/**
 * G10-067: Explicit system default font theme wrapper for Bot / Source / Learn screens
 * per OWNER STANDING RULE (independent of MainActivity's Cairo typography).
 */
internal fun Typography.withSystemDefaultFont(): Typography {
    fun TextStyle.sys() = copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp)
    return copy(
        displayLarge = displayLarge.sys(),
        displayMedium = displayMedium.sys(),
        displaySmall = displaySmall.sys(),
        headlineLarge = headlineLarge.sys(),
        headlineMedium = headlineMedium.sys(),
        headlineSmall = headlineSmall.sys(),
        titleLarge = titleLarge.sys(),
        titleMedium = titleMedium.sys(),
        titleSmall = titleSmall.sys(),
        bodyLarge = bodyLarge.sys(),
        bodyMedium = bodyMedium.sys(),
        bodySmall = bodySmall.sys(),
        labelLarge = labelLarge.sys(),
        labelMedium = labelMedium.sys(),
        labelSmall = labelSmall.sys(),
    )
}

@Composable
internal fun SystemFontTheme(content: @Composable () -> Unit) {
    val base = MaterialTheme.typography
    val sysType = remember(base) { base.withSystemDefaultFont() }
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = sysType,
    ) {
        ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = FontFamily.Default)) {
            content()
        }
    }
}

/**
 * G10-058: Exact port of AI Studio ComposerAttachmentTray.tsx (used in NajeSource & NajeBot composers).
 * Supports image thumbnails (max 4) and file/link chips with removable top-end X button and bottom hairline divider.
 */
internal sealed class ComposerAttachmentItem {
    abstract val id: String

    data class Image(
        override val id: String,
        val src: String,
        val title: String = "",
    ) : ComposerAttachmentItem()

    data class File(
        override val id: String,
        val name: String,
        val isLink: Boolean = false,
    ) : ComposerAttachmentItem()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NajeComposerAttachmentTray(
    items: List<ComposerAttachmentItem>,
    onRemove: (Int) -> Unit,
    removeLabel: String = srcText("إزالة", "Remove"),
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val dark = IsDark
    val tileBorder = if (dark) Color(0xCC3F3F46) else Color(0xE6E4E4E7)
    val tileBg = if (dark) Color(0xFF18181B) else Color.White
    val dividerColor = if (dark) Color(0x8027272A) else Color(0x80E4E4E7)

    Column(modifier = modifier.fillMaxWidth().background(Color.Transparent)) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 156.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
        ) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEachIndexed { idx, item ->
                    when (item) {
                        is ComposerAttachmentItem.Image -> {
                            val bmp = rememberSourceThumbnail(item.src)
                            Box(
                                Modifier
                                    .size(56.dp)
                                    .shadow(1.dp, RoundedCornerShape(12.dp), ambientColor = Color(0x0D000000), spotColor = Color(0x0D000000))
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tileBg)
                                    .border(1.dp, tileBorder, RoundedCornerShape(12.dp)),
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = item.title.ifBlank { null },
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        LuImage,
                                        contentDescription = null,
                                        tint = W.muted,
                                        modifier = Modifier.size(20.dp).align(Alignment.Center),
                                    )
                                }
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .shadow(2.dp, CircleShape)
                                        .clip(CircleShape)
                                        .background(Color(0xBF09090B))
                                        .clickable { onRemove(idx) }
                                        .semantics { contentDescription = removeLabel },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        LuSourceXBold,
                                        contentDescription = removeLabel,
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                        }

                        is ComposerAttachmentItem.File -> {
                            val iconWellBg = if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5)
                            val iconWellFg = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)
                            val removeBg = if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5)
                            val removeFg = if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B)
                            Box(
                                Modifier
                                    .height(56.dp)
                                    .widthIn(max = 195.dp)
                                    .shadow(1.dp, RoundedCornerShape(12.dp), ambientColor = Color(0x0D000000), spotColor = Color(0x0D000000))
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (dark) Color(0xE618181B) else Color.White)
                                    .border(1.dp, tileBorder, RoundedCornerShape(12.dp)),
                            ) {
                                Row(
                                    Modifier
                                        .fillMaxHeight()
                                        .padding(start = 10.dp, end = 28.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(iconWellBg),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            if (item.isLink) LuSourceLink2 else LuFileText,
                                            contentDescription = null,
                                            tint = iconWellFg,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = item.name,
                                        color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(removeBg)
                                        .clickable { onRemove(idx) }
                                        .semantics { contentDescription = removeLabel },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        LuSourceXBold,
                                        contentDescription = removeLabel,
                                        tint = removeFg,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = dividerColor)
    }
}

/** Source upload cap: enforced twice — declared-size pre-check via [uriMeta] and a streaming
 * guard via [readCapped] so a lying/missing declared size can never OOM the process. */
internal const val SOURCE_MAX_BYTES = 15 * 1024 * 1024

internal fun isSourceUploadTooLarge(declaredSize: Long): Boolean = declaredSize > SOURCE_MAX_BYTES

/** Maps one remote `messages` doc to chat state. Returns null when the doc carries no usable role,
 * mirroring the history-restore mapping in WebChat (unknown roles read as assistant). */
internal fun mapSourceChatMessage(doc: JSONObject): SourceChatMessage? {
    val role = doc.optString("role")
    if (role.isBlank()) return null
    val images = doc.optJSONArray("images")?.let { a ->
        (0 until a.length()).mapNotNull { i -> a.optString(i).takeIf { it.isNotBlank() } }
    } ?: emptyList()
    val charged = doc.optJSONObject("usage")?.let { u ->
        u.optDouble("charged").takeIf { u.has("charged") && !u.isNull("charged") && !it.isNaN() }
            ?: u.optJSONObject("cost")?.optDouble("points")?.takeIf { !it.isNaN() }
            ?: u.optDouble("points").takeIf { u.has("points") && !u.isNull("points") && !it.isNaN() }
    }
    return SourceChatMessage(
        id = doc.optString("_id").ifBlank {
            doc.optString("id").ifBlank { "r_${System.currentTimeMillis()}_${doc.optString("content").hashCode()}" }
        },
        role = if (role == "user") "user" else "assistant",
        content = doc.optString("content"),
        images = images,
        documentData = doc.optJSONObject("documentData"),
        usageCharged = charged,
    )
}

/** Decodes a data-URL thumbnail off the main thread so large images never jank composition. */
@Composable
private fun rememberSourceThumbnail(dataUrl: String): ImageBitmap? {
    val bmp by produceState<ImageBitmap?>(null, dataUrl) {
        value = withContext(Dispatchers.Default) { decodeBase64Bitmap(dataUrl) }
    }
    return bmp
}

// G10-052: Restricted thinking depth helpers for Naje Source (lite only: low / medium / high)
internal fun normalizeSourceThinkingLevel(level: String): String = when (level.lowercase()) {
    "low" -> "low"
    "high", "xhigh" -> "high"
    else -> "medium"
}

internal fun formatSourceThinkingDepth(level: String): String = when (normalizeSourceThinkingLevel(level)) {
    "low" -> "Low"
    "high" -> "High"
    else -> "Medium"
}

private data class SourceThinkingOption(
    val id: String,
    val label: String,
    val ar: String,
    val en: String,
)

private val NAJE_SOURCE_THINKING_OPTIONS = listOf(
    SourceThinkingOption("low", "Low", "سريع", "Fast"),
    SourceThinkingOption("medium", "Medium", "متوازن", "Balanced"),
    SourceThinkingOption("high", "High", "عميق", "Deep"),
)

// G10-028: Exact SOURCE_PHRASES from useLivePlaceholder.ts
val NAJE_SOURCE_PHRASES_AR = listOf(
    "اسأل عن أي تفصيل دقيق جوا ملفاتك ومستنداتك المرفوعة…",
    "استخراج فوري للمعلومات وصياغة ملخصات ذكية من مصادرك…",
    "مقارنة المستندات والتحقق من الحقائق بدقة عالية…",
    "بحث دقيق بملفات PDF والروابط والنصوص اللي ضفتها…",
)
val NAJE_SOURCE_PHRASES_EN = listOf(
    "Ask about any detail inside your uploaded files and documents…",
    "Instant extraction and smart summaries grounded in your sources…",
    "Compare documents and verify facts with precision…",
    "Deep search across the PDFs, links, and notes you added…",
)

@Composable
fun rememberLiveSourcePlaceholder(enabled: Boolean = true): String {
    val still = LocalStill.current
    val phrases = if (Lang.en) NAJE_SOURCE_PHRASES_EN else NAJE_SOURCE_PHRASES_AR
    var idx by remember { mutableIntStateOf(0) }
    LaunchedEffect(enabled, still, phrases.size) {
        if (!enabled || still || phrases.size <= 1) return@LaunchedEffect
        while (true) {
            delay(4500)
            idx = (idx + 1) % phrases.size
        }
    }
    return phrases[idx % phrases.size]
}

data class SourceChatMessage(
    val id: String,
    val role: String, // "user" | "assistant"
    val content: String,
    val images: List<String> = emptyList(),
    val searchSources: List<Pair<String, String>> = emptyList(),
    val documentData: JSONObject? = null,
    val usageCharged: Double? = null,
)

/**
 * G10-029: Exact NajeSource strict lock toggle button (NajeSource.tsx lines 1707-1722).
 * Locked: bg-zinc-900 / dark:bg-white, inverted ink; Unlocked: bg-white / dark:bg-zinc-900, zinc border.
 */
@Composable
fun NajeSourceStrictLockButton(
    strictLock: Boolean,
    enabled: Boolean = true,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val bg = when {
        strictLock && dark -> Color.White
        strictLock -> Color(0xFF18181B)
        dark -> Color(0xFF18181B)
        else -> Color.White
    }
    val borderColor = when {
        strictLock && dark -> Color.White
        strictLock -> Color(0xFF18181B)
        dark -> Color(0xFF27272A)
        else -> Color(0xFFE4E4E7)
    }
    val tint = when {
        strictLock && dark -> Color(0xFF18181B)
        strictLock -> Color.White
        dark -> Color(0xFFD4D4D8)
        else -> Color(0xFF52525B)
    }
    val desc = if (strictLock) {
        srcText("إلغاء قفل المصادر الصارم", "Disable strict source lock")
    } else {
        srcText("قفل الإجابة على المصادر بس", "Lock answers strictly to sources")
    }
    Box(
        modifier = modifier
            .size(36.dp)
            .pressScale(.94f)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onToggle)
            .semantics {
                selected = strictLock
                contentDescription = desc
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (strictLock) LuSourceLock else LuSourceUnlock,
            contentDescription = desc,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * G10-030: Exact NajeSource generated document card (NajeSource.tsx lines 1456-1491).
 * Renders DeckPreview when documentData.slides is present; otherwise renders bordered elevated
 * file card with FileText icon well, LTR filename, uppercase extension, and Download button with spinner.
 */
@Composable
fun NajeSourceDocumentCard(
    docData: JSONObject,
    downloading: Boolean,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val slides = docData.optJSONArray("slides")
    if (slides != null && slides.length() > 0) {
        DeckPreview(
            title = docData.optString("title").ifBlank { srcText("عرض تقديمي", "Presentation") },
            slides = slides,
            theme = docData.optJSONObject("theme"),
            modifier = modifier.padding(top = 10.dp),
        )
        return
    }

    val dark = IsDark
    val cardBg = if (dark) Color(0xB318181B) else Color(0xCCFAFAFA)
    val cardBorder = if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7)
    val iconWellBg = if (dark) Color(0xFF27272A) else Color.White
    val iconWellBorder = if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7)
    val btnBg = if (dark) Color.White else Color(0xFF18181B)
    val btnFg = if (dark) Color(0xFF18181B) else Color.White

    val filename = docData.optString("filename").ifBlank {
        docData.optString("title").ifBlank { "naje-file" }
    }
    val ext = docData.optString("extension").ifBlank {
        docData.optString("type").ifBlank { "FILE" }
    }.uppercase()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(iconWellBg)
                    .border(1.dp, iconWellBorder, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(LuFileText, null, tint = if (dark) Color(0xFFF4F4F5) else Color(0xFF27272A), modifier = Modifier.size(16.dp))
            }
            Column(Modifier.weight(1f)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = filename,
                        color = if (dark) Color.White else Color(0xFF18181B),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = ext,
                    color = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                )
            }
        }

        Row(
            modifier = Modifier
                .pressScale(.96f)
                .clip(RoundedCornerShape(8.dp))
                .background(if (downloading) btnBg.copy(alpha = 0.55f) else btnBg)
                .clickable(enabled = !downloading, onClick = onDownload)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (downloading) {
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.6.dp, color = btnFg)
            } else {
                Icon(LuDownload, null, tint = btnFg, modifier = Modifier.size(14.dp))
            }
            Text(
                text = if (downloading) srcText("عم يحمّل…", "Downloading…") else srcText("تنزيل الملف", "Download file"),
                color = btnFg,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

private suspend fun downloadAndShareSourceDoc(ctx: Context, docData: JSONObject): Result<File> = runCatching {
    val ext = docData.optString("extension").ifBlank { docData.optString("type").ifBlank { "txt" } }.lowercase()
    val rawName = docData.optString("filename").ifBlank {
        "${docData.optString("title").ifBlank { "naje-file" }}.$ext"
    }
    val safeName = rawName.replace(Regex("[^\\p{L}\\p{N}._\\- ]"), "_").ifBlank { "naje-file.$ext" }
    val dir = File(ctx.cacheDir, "docs").apply { mkdirs() }
    val target = File(dir, safeName)

    val textBody = docData.optString("textBody")
    val base64 = docData.optString("base64")
    val artifactId = docData.optString("artifactId")

    withContext(Dispatchers.IO) {
        when {
            textBody.isNotEmpty() -> target.writeText(textBody)
            base64.length > 16 -> {
                val decoded = Base64.decode(base64.substringAfter(","), Base64.DEFAULT)
                target.writeBytes(decoded)
            }
            artifactId.isNotBlank() -> Backend.downloadGet("/api/artifacts/$artifactId", target)
            else -> error(srcText("ما قدرنا نحمّل الملف حالياً.", "Could not download the file right now."))
        }
    }

    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", target)
    val mime = docData.optString("mimeType").ifBlank { "*/*" }
    val shareIntent = Intent(Intent.ACTION_SEND)
        .setType(mime)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    withContext(Dispatchers.Main) {
        ctx.startActivity(Intent.createChooser(shareIntent, safeName))
    }
    target
}

/**
 * G10-028: Exact NajeSource Composer following OWNER STANDING RULES:
 * - Floating transparent dock around the card
 * - Rounded-3xl card (#F4F4F7 light / #131620 dark) with soft shadow
 * - ComposerAttachmentTray for up to 4 attached images with remove button
 * - 15sp textarea with dynamic SOURCE_PHRASES placeholder
 * - Toolbar: physical LEFT = Send (ALWAYS send, never stop) + Mic;
 *            physical RIGHT = Strict Lock button + Naje Source Lite-only tier pill + "+" attach menu
 */
@Composable
fun NajeSourceComposer(
    value: String,
    onValueChange: (String) -> Unit,
    sourcesCount: Int,
    attachedImages: List<String>,
    onRemoveImage: (Int) -> Unit,
    strictLock: Boolean,
    onToggleStrictLock: () -> Unit,
    thinkingLevel: String,
    onOpenModelSheet: () -> Unit,
    sending: Boolean,
    adding: Boolean,
    onSend: () -> Unit,
    onMic: () -> Unit,
    onUploadDoc: () -> Unit,
    onPickChatImage: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenWorkspace: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val view = LocalView.current
    var showAttachMenu by remember { mutableStateOf(false) }

    val cardBg = if (dark) Color(0xFF131620) else Color(0xFFF4F4F7)
    val cardBorder = if (dark) Color(0xE627272A) else Color(0xE6E4E4E7)
    val pillBg = if (dark) Color(0xFF18181B) else Color.White
    val pillBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val canSend = (value.isNotBlank() || attachedImages.isNotEmpty()) && !sending
    val livePlaceholder = rememberLiveSourcePlaceholder(enabled = !sending && value.isEmpty())
    val placeholderText = when {
        sending -> srcText("ناجي عم يبحث بمصادرك وبجهّز الرد…", "Naje is searching your sources…")
        livePlaceholder.isNotBlank() -> livePlaceholder
        sourcesCount == 0 -> srcText("اسأل أو ضيف مصادر أولاً…", "Ask a question or add sources first…")
        else -> srcText("اسأل أي شي عن مصادرك…", "Ask anything about your sources…")
    }
    val plusRot by animateFloatAsState(
        targetValue = if (showAttachMenu) 45f else 0f,
        animationSpec = tween(150),
        label = "sourceAttachPlusRot",
    )

    // Floating transparent outer dock per OWNER RULE
    SystemFontTheme {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Attached Sources bar above composer when sources exist (NajeSource.tsx lines 1550-1572)
        if (sourcesCount > 0) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (dark) Color(0xFF131620) else Color(0xE6FFFFFF))
                        .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenSources)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(LuBookOpen, null, tint = W.ink, modifier = Modifier.size(14.dp))
                    Text(
                        srcText("المصادر المعتمدة", "Approved sources"),
                        color = if (dark) Color(0xFFE4E4E7) else Color(0xFF27272A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "($sourcesCount)",
                        color = W.muted,
                        fontSize = 11.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }

                Row(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (dark) Color(0xFF131620) else Color(0xE6FFFFFF))
                        .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                        .clickable(enabled = !adding, onClick = onUploadDoc)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(LuSourceUpload, null, tint = W.ink, modifier = Modifier.size(12.dp))
                    Text(
                        srcText("إضافة ملف", "Add file"),
                        color = if (dark) Color(0xFFE4E4E7) else Color(0xFF3F3F46),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Signature rounded-3xl composer card
        Column(
            Modifier
                .fillMaxWidth()
                .shadow(4.dp, RoundedCornerShape(24.dp), ambientColor = Color(0x1E000000), spotColor = Color(0x14000000))
                .clip(RoundedCornerShape(24.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(24.dp)),
        ) {
            // G10-058: Exact ComposerAttachmentTray for attached chat images (max 4)
            NajeComposerAttachmentTray(
                items = attachedImages.mapIndexed { idx, dataUrl ->
                    ComposerAttachmentItem.Image(
                        id = "source-img-$idx",
                        src = dataUrl,
                    )
                },
                onRemove = onRemoveImage,
                removeLabel = srcText("حذف الصورة", "Remove image"),
            )

            // Textarea (15sp, dynamic placeholder)
            Box(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp)) {
                CompositionLocalProvider(LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        enabled = !sending,
                        minLines = 1,
                        maxLines = 6,
                        textStyle = TextStyle(
                            color = if (dark) Color.White else Color(0xFF18181B),
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            fontFamily = FontFamily.Default,
                        ),
                        cursorBrush = SolidColor(W.ink),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 38.dp),
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                if (value.isEmpty()) {
                                    Text(
                                        placeholderText,
                                        color = if (dark) Color(0xFF71717A) else Color(0xFF9CA3AF),
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                }
            }

            // Bottom Toolbar — OWNER STANDING RULE: Send + Mic on LEFT; StrictLock + Model Picker ("Naje Source") + "+" on RIGHT
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // LEFT 1: Send button (ALWAYS send arrow, NEVER stop per OWNER RULE)
                    val sendBg = when {
                        canSend && dark -> Color.White
                        canSend -> Color(0xFF18181B)
                        dark -> Color(0xFF27272A)
                        else -> Color(0xFFE5E7EB)
                    }
                    val sendFg = when {
                        canSend && dark -> Color(0xFF18181B)
                        canSend -> Color.White
                        dark -> Color(0xFF52525B)
                        else -> Color(0xFF9CA3AF)
                    }
                    Box(
                        Modifier
                            .size(36.dp)
                            .pressScale(.92f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(sendBg)
                            .clickable(enabled = canSend) {
                                Haptic.confirm(view)
                                onSend()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuArrowUpBold, srcText("إرسال", "Send"), tint = sendFg, modifier = Modifier.size(17.dp))
                    }

                    // LEFT 2: Mic button
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pillBg)
                            .border(1.dp, pillBorder, RoundedCornerShape(12.dp))
                            .clickable(enabled = !sending, onClick = onMic),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuMic, srcText("صوت", "Voice"), tint = W.icon, modifier = Modifier.size(16.dp))
                    }

                    Spacer(Modifier.weight(1f))

                    // RIGHT 1: Strict Lock button (exact Lock/Unlock hex states)
                    NajeSourceStrictLockButton(
                        strictLock = strictLock,
                        enabled = !sending,
                        onToggle = onToggleStrictLock,
                    )

                    // RIGHT 2: G10-052 Model Tier Selector restricted strictly to lite = "Naje Source" + Low/Medium/High depth
                    val depthLabel = formatSourceThinkingDepth(thinkingLevel)
                    Row(
                        Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pillBg)
                            .border(1.dp, pillBorder, RoundedCornerShape(12.dp))
                            .clickable(enabled = !sending, onClick = onOpenModelSheet)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(LuChevronDown, null, tint = W.muted, modifier = Modifier.size(13.dp))
                        Text(
                            depthLabel,
                            color = W.muted,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            "Naje Source",
                            color = W.ink,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }

                    // RIGHT 3: "+" Attach menu button (file/PDF, image, link/text)
                    Box {
                        val attachActiveBg = if (dark) Color.White else Color(0xFF18181B)
                        val attachActiveFg = if (dark) Color(0xFF18181B) else Color.White
                        Box(
                            Modifier
                                .size(36.dp)
                                .pressScale(.94f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (showAttachMenu) attachActiveBg else pillBg)
                                .border(1.dp, if (showAttachMenu) attachActiveBg else pillBorder, RoundedCornerShape(12.dp))
                                .clickable(enabled = !sending && !adding) { showAttachMenu = !showAttachMenu },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (adding) {
                                CircularProgressIndicator(
                                    Modifier.size(14.dp),
                                    strokeWidth = 1.6.dp,
                                    color = if (showAttachMenu) attachActiveFg else W.ink,
                                )
                            } else {
                                Icon(
                                    LuPlus,
                                    srcText("إرفاق مصدر أو صورة", "Attach source or image"),
                                    tint = if (showAttachMenu) attachActiveFg else W.ink,
                                    modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = plusRot },
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showAttachMenu,
                            onDismissRequest = { showAttachMenu = false },
                            containerColor = if (dark) Color(0xFF141722) else Color.White,
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(LuSourceUpload, null, tint = W.ink, modifier = Modifier.size(16.dp)) },
                                text = { Text(srcText("رفع ملف / PDF كمصدر", "Upload file / PDF as source"), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                onClick = { showAttachMenu = false; onUploadDoc() },
                            )
                            DropdownMenuItem(
                                enabled = attachedImages.size < 4,
                                leadingIcon = { Icon(LuImage, null, tint = W.muted, modifier = Modifier.size(16.dp)) },
                                text = { Text(srcText("إرفاق صورة للسؤال", "Attach image to question"), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                onClick = { showAttachMenu = false; onPickChatImage() },
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(LuSourceLink2, null, tint = W.muted, modifier = Modifier.size(16.dp)) },
                                text = { Text(srcText("إضافة رابط أو نص", "Add link or text"), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                onClick = { showAttachMenu = false; onOpenSources() },
                            )
                            if (onOpenWorkspace != null) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(LuSourceHardDrive, null, tint = Color(0xFF6366F1), modifier = Modifier.size(16.dp)) },
                                    text = { Text(srcText("Google / Drive", "Google / Drive"), color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                    onClick = { showAttachMenu = false; onOpenWorkspace() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }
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
) = SystemFontTheme {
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
) = SystemFontTheme {
    val dark = IsDark
    val chipBg = if (dark) Color(0xFF131620) else Glass.emptyCardFill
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
 * Web NajeSource library & full tabbed source workspace (G10-024..G10-030):
 * - G10-024: Chat / Sources pill header with live source count badge
 * - G10-025: Rounded-2xl Add Link form + Paste Text form + Upload Doc & Upload Image buttons with Toast feedback
 * - G10-026: Rounded-xl bordered elevated item cards (15sp bold title, 10sp type·url, 11sp 2-line excerpt, trash icon + "تم الحذف" toast)
 * - G10-027: NajeSource empty chat state with 5 source-specific starter chips & icons on the Chat tab
 * - G10-028: Source-specific floating transparent composer with attachment tray, Lite-only "Naje Source" tier pill, strict lock toggle, and RTL layout
 * - G10-029: Strict lock toggle in header 3-dots menu ("قفل الإجابة على المصادر" + مقفّل/ذكي badge) and composer button affecting /api/source/chat strictLock param
 * - G10-030: Generated document card (NajeSourceDocumentCard + DeckPreview for slides) with download spinner
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SourceLibrary(ws: String?, preview: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val now = System.currentTimeMillis()
    val dark = IsDark

    var activeWs by remember(ws) { mutableStateOf(ws) }
    var activeChatId by remember(ws) { mutableStateOf<String?>(null) }
    var chatSessionTitle by remember { mutableStateOf(srcText("مساحة ناجي من مصادرك", "Naje from your sources")) }
    var tab by remember { mutableStateOf("sources") }
    var strictLock by remember(activeWs) { mutableStateOf(Prefs.sourceStrictLock(ctx, activeWs)) }
    var thinkingLevel by remember { mutableStateOf("medium") }
    var showHeaderMenu by remember { mutableStateOf(false) }
    var isRenamingChat by remember { mutableStateOf(false) }
    var renameValue by remember { mutableStateOf("") }
    var confirmDeleteChat by remember { mutableStateOf(false) }
    var deletingChat by remember { mutableStateOf(false) }
    val renameFocusRequester = remember { FocusRequester() }
    var showModelSheet by remember { mutableStateOf(false) }
    var showPaywall by remember { mutableStateOf(false) }
    var showWorkspaceModal by remember { mutableStateOf(false) }
    var showBotPagesSheet by remember { mutableStateOf(false) }

    // G10-059: Auto-focus inline rename field when opened inside the 3-dots menu
    LaunchedEffect(isRenamingChat) {
        if (isRenamingChat) {
            delay(50)
            runCatching { renameFocusRequester.requestFocus() }
        }
    }

    var messages by remember {
        mutableStateOf<List<SourceChatMessage>>(emptyList())
    }

    // Sync matching Firestore source chat metadata (id & title) if workspace is linked
    if (!preview && activeWs != null) {
        LaunchedEffect(activeWs) {
            val uid = Backend.uid ?: return@LaunchedEffect
            runCatching {
                Backend.fsQuery("chats", mapOf("ownerId" to uid, "workspaceId" to activeWs!!), limit = 5)
            }.onSuccess { docs ->
                val hit = docs.maxByOrNull { it.optLong("updatedAt", it.optLong("createdAt")) }
                if (hit != null) {
                    activeChatId = hit.optString("_id").takeIf { it.isNotBlank() }
                    hit.optString("title").takeIf { it.isNotBlank() }?.let { chatSessionTitle = it }
                    // Resume the saved turns so reopening the workspace restores the conversation.
                    activeChatId?.let { cid ->
                        runCatching { Backend.remoteMessages(cid) }.onSuccess { saved ->
                            if (messages.isEmpty()) {
                                messages = saved.mapNotNull { mapSourceChatMessage(it) }
                            }
                        }
                    }
                }
            }
        }
    }

    // G10-054: Check najeSource access on open (skip in debug preview)
    LaunchedEffect(preview) {
        if (!preview && studioLocked("source")) showPaywall = true
    }

    fun gated(): Boolean {
        if (!preview && studioLocked("source")) {
            showPaywall = true
            return true
        }
        return false
    }

    var input by remember { mutableStateOf("") }
    var attachedImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var sending by remember { mutableStateOf(false) }
    var liveToolLabel by remember { mutableStateOf("") }
    var downloadingFileId by remember { mutableStateOf("") }
    var copiedMsgId by remember { mutableStateOf<String?>(null) }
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

    fun toggleStrictLock() {
        val next = !strictLock
        strictLock = next
        Prefs.setSourceStrictLock(ctx, next, activeWs)
    }

    if (!preview && activeWs != null) {
        LaunchedEffect(activeWs) {
            runCatching { Backend.sourceItems(activeWs!!) }
                .onSuccess { items = it; err = null }
                .onFailure { err = it.message; if (items == null) items = emptyList() }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty() && tab == "chat") {
            runCatching { listState.animateScrollToItem(messages.lastIndex) }
        }
    }

    fun showToast(msg: String) {
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    }

    fun handleNewSourceChat() {
        activeWs = null
        activeChatId = null
        items = emptyList()
        messages = emptyList()
        input = ""
        attachedImages = emptyList()
        pasteText = ""
        pasteUrl = ""
        sending = false
        liveToolLabel = ""
        adding = false
        err = null
        chatSessionTitle = srcText("مساحة ناجي من مصادرك", "Naje from your sources")
        tab = "chat"
        showHeaderMenu = false
        isRenamingChat = false
        confirmDeleteChat = false
    }

    fun handleRenameSourceChat() {
        val trimmed = renameValue.trim()
        if (trimmed.isEmpty()) return
        chatSessionTitle = trimmed
        isRenamingChat = false
        showHeaderMenu = false
        if (!preview) {
            scope.launch {
                runCatching {
                    val cid = activeChatId
                    if (cid != null) {
                        Backend.fsPatch(
                            "chats",
                            cid,
                            JSONObject()
                                .put("type", "najeSource")
                                .put("title", trimmed)
                                .put("updatedAt", System.currentTimeMillis()),
                        )
                    } else if (Backend.uid != null) {
                        val created = Backend.newChat("najeSource", trimmed)
                        activeChatId = created
                        activeWs?.let { w ->
                            Backend.fsPatch("chats", created, JSONObject().put("workspaceId", w))
                        }
                    }
                }
            }
        }
        showToast(srcText("تم تحديث اسم الدردشة", "Chat renamed"))
    }

    fun handleDeleteSourceChat() {
        if (deletingChat) return
        deletingChat = true
        scope.launch {
            runCatching {
                val cid = activeChatId
                if (!preview && cid != null) {
                    // Every remote failure must surface: swallowing per-message errors here is what
                    // used to report "deleted" while the data was still on the server.
                    val msgs = Backend.remoteMessages(cid)
                    var failed = 0
                    msgs.forEach { msg ->
                        val mid = msg.optString("_id")
                        if (mid.isNotBlank() && runCatching { Backend.fsDelete("messages", mid) }.isFailure) failed++
                    }
                    Backend.fsDelete("chats", cid)
                    if (failed > 0) error("partial")
                    runCatching { Local.deleteChat(ctx, cid) }
                }
            }.onSuccess {
                showToast(srcText("تم حذف الدردشة", "Chat deleted"))
                handleNewSourceChat()
            }.onFailure {
                showToast(srcText("تعذّر حذف الدردشة", "Could not delete chat"))
            }
            deletingChat = false
            confirmDeleteChat = false
        }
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
        if (gated()) return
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
                    if ((e as? ApiError)?.code == 402) showPaywall = true
                    val msg = e.message ?: srcText("تعذّر إضافة المصدر", "Could not add the source")
                    err = msg
                    showToast(msg)
                }
            adding = false
        }
    }

    fun addTextSource(raw: String) {
        if (gated()) return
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
                    if ((e as? ApiError)?.code == 402) showPaywall = true
                    val msg = e.message ?: srcText("تعذّر إضافة المصدر", "Could not add the source")
                    err = msg
                    showToast(msg)
                }
            adding = false
        }
    }

    fun uploadUri(uri: Uri, asImage: Boolean) {
        if (gated()) return
        if (adding) return
        adding = true
        err = null
        scope.launch {
            runCatching {
                // Declared-size pre-check first so a huge file is rejected before any byte is read,
                // then a capped streaming read so a lying/missing size still cannot OOM the process.
                val meta = uriMeta(ctx.contentResolver, uri, if (asImage) "image.jpg" else "document")
                val fileName = meta.name
                val mime = ctx.contentResolver.getType(uri) ?: if (asImage) "image/jpeg" else "application/octet-stream"
                if (isSourceUploadTooLarge(meta.size)) {
                    error(srcText("حجم الملف أكبر من الحد المسموح (15MB).", "File exceeds the 15MB limit."))
                }
                val bytes = withContext(Dispatchers.IO) {
                    try {
                        readCapped(ctx.contentResolver, uri, SOURCE_MAX_BYTES, meta.size)
                    } catch (e: Exception) {
                        if (e.message == "big") error(srcText("حجم الملف أكبر من الحد المسموح (15MB).", "File exceeds the 15MB limit."))
                        else error(srcText("ما قدرنا نقرأ الملف.", "Could not read the file."))
                    }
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
                    val dataUrl = withContext(Dispatchers.Default) { "data:$mime;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}" }
                    val res = Backend.sourceAdd(activeWs, "image", fileName, null, dataUrl, fileName, mime)
                    handleAddedResponse(res, fileName, "image")
                } else if (isDocOrPdf) {
                    showToast(srcText("عم نقرأ المستند ($fileName)...", "Reading document ($fileName)..."))
                    val dataUrl = withContext(Dispatchers.Default) { "data:$mime;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}" }
                    val kind = if (lower.endsWith(".pdf")) "pdf" else "doc"
                    val res = Backend.sourceAdd(activeWs, kind, fileName, null, dataUrl, fileName, mime)
                    handleAddedResponse(res, fileName, kind)
                } else {
                    val bodyText = bytes.toString(Charsets.UTF_8)
                    val res = Backend.sourceAdd(activeWs, "text", fileName, bodyText, null, null, null)
                    handleAddedResponse(res, fileName, "text", fallbackExcerpt = bodyText)
                }
            }.onFailure { e ->
                if ((e as? ApiError)?.code == 402) showPaywall = true
                val msg = e.message ?: srcText("تعذّر رفع الملف", "Could not upload file")
                err = msg
                showToast(msg)
            }
            adding = false
        }
    }

    fun attachChatImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            var remaining = 4 - attachedImages.size
            if (remaining <= 0) {
                showToast(srcText("الحد الأقصى 4 صور بالسؤال.", "Maximum 4 images per message."))
                return@launch
            }
            val added = mutableListOf<String>()
            for (uri in uris) {
                if (remaining <= 0) {
                    showToast(srcText("الحد الأقصى 4 صور بالسؤال.", "Maximum 4 images per message."))
                    break
                }
                runCatching {
                    val mime = ctx.contentResolver.getType(uri) ?: "image/jpeg"
                    val declared = uriMeta(ctx.contentResolver, uri, "image.jpg").size
                    if (isSourceUploadTooLarge(declared)) {
                        error(srcText("الصورة أكبر من الحد المسموح (15MB).", "Image exceeds the 15MB limit."))
                    }
                    val bytes = withContext(Dispatchers.IO) {
                        try {
                            readCapped(ctx.contentResolver, uri, SOURCE_MAX_BYTES, declared)
                        } catch (e: Exception) {
                            if (e.message == "big") error(srcText("الصورة أكبر من الحد المسموح (15MB).", "Image exceeds the 15MB limit."))
                            else error(srcText("ما قدرنا نقرأ الصورة.", "Could not read the image."))
                        }
                    }
                    withContext(Dispatchers.Default) { "data:$mime;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}" }
                }.onSuccess { dataUrl ->
                    added.add(dataUrl)
                    remaining--
                }.onFailure { e ->
                    showToast(e.message ?: srcText("تعذّر إرفاق الصورة", "Could not attach image"))
                }
            }
            if (added.isNotEmpty()) {
                attachedImages = (attachedImages + added).take(4)
            }
        }
    }

    fun sendSourceChat(overridePrompt: String? = null) {
        if (gated()) return
        val prompt = (overridePrompt ?: input).trim()
        val curImages = if (overridePrompt != null) emptyList() else attachedImages
        if ((prompt.isEmpty() && curImages.isEmpty()) || sending) return

        val userMsg = SourceChatMessage(
            id = "u_${System.currentTimeMillis()}",
            role = "user",
            content = prompt,
            images = curImages,
        )
        val asstId = "a_${System.currentTimeMillis() + 1}"
        val historyList = messages.takeLast(10)
        if (overridePrompt == null) {
            input = ""
            attachedImages = emptyList()
        }

        if (preview) {
            val sampleDoc = JSONObject()
                .put("title", srcText("ملخص-المصادر", "sources-summary"))
                .put("filename", "naje-sources-summary.md")
                .put("extension", "md")
                .put("mimeType", "text/markdown")
                .put("textBody", "# ${srcText("ملخص المصادر", "Sources Summary")}\n\n- menu-autumn.pdf\n- ${tr(R.string.sl_sample_note)}\n")
            val reply = SourceChatMessage(
                id = asstId,
                role = "assistant",
                content = srcText(
                    "بناءً على المصادر المعتمدة (${items?.size ?: 0}) وبوضع ${if (strictLock) "القفل الصارم" else "الوصول الذكي"}:\n- جهّزتلك ملخص مرتب بتقدر تنزّله كملف تحت.",
                    "Based on your approved sources (${items?.size ?: 0}) in ${if (strictLock) "Strict lock" else "Smart access"} mode:\n- I prepared a structured summary file below.",
                ),
                documentData = sampleDoc,
                usageCharged = 0.25,
            )
            messages = messages + userMsg + reply
            return
        }

        messages = messages + userMsg + SourceChatMessage(id = asstId, role = "assistant", content = "")
        sending = true
        liveToolLabel = ""

        scope.launch {
            // The server can only bind turns to this conversation when it knows the chat, so make
            // sure one exists (mirrors the rename flow) and send its id with the request.
            var cid = activeChatId
            if (!preview && cid == null) {
                cid = runCatching {
                    val created = Backend.newChat("najeSource", prompt.take(40).ifBlank { chatSessionTitle })
                    activeWs?.let { w ->
                        Backend.fsPatch("chats", created, JSONObject().put("workspaceId", w))
                    }
                    created
                }.getOrNull()
                if (cid != null) activeChatId = cid
            }
            val acc = StringBuilder()
            val body = JSONObject()
                .put("workspaceId", activeWs ?: "")
                .put("prompt", prompt)
                .put("images", JSONArray(curImages))
                .put("strictLock", strictLock)
                .put("modelTier", "lite")
                .put("thinkingLevel", normalizeSourceThinkingLevel(thinkingLevel))
                .put(
                    "history",
                    JSONArray().apply {
                        historyList.forEach { m ->
                            put(JSONObject().put("role", m.role).put("content", m.content))
                        }
                    },
                )
                .apply {
                    cid?.takeIf { it.isNotBlank() }?.let { put("chatId", it) }
                }

            runCatching {
                Backend.sse("/api/source/chat", body) { ev ->
                    val taObj = ev.optJSONObject("toolActivity")
                    if (taObj != null) {
                        val lbl = taObj.optString("label")
                        val det = taObj.optString("detail")
                        if (lbl.isNotBlank()) liveToolLabel = if (det.isNotBlank()) "$lbl: $det" else lbl
                    }
                    (ev.optJSONObject("documentData") ?: ev.optJSONObject("result")?.optJSONObject("documentData"))?.let { doc ->
                        messages = messages.map { m -> if (m.id == asstId) m.copy(documentData = doc) else m }
                    }
                    if (ev.has("replaceContent")) {
                        acc.clear()
                        acc.append(ev.optString("replaceContent"))
                        messages = messages.map { m -> if (m.id == asstId) m.copy(content = acc.toString()) else m }
                    } else {
                        val chunk = ev.optString("text")
                        if (chunk.isNotEmpty()) {
                            acc.append(chunk)
                            messages = messages.map { m -> if (m.id == asstId) m.copy(content = acc.toString()) else m }
                        }
                    }
                    val liveSrcKey = "src_$asstId"
                    val ingestedSites = SearchSourcesStore.ingestEvent(ev, liveKey = liveSrcKey)
                    if (ev.optString("activity") == "surface.activity.searching" && liveToolLabel.isBlank()) {
                        liveToolLabel = srcText("عم يبحث بالويب…", "Searching the web…")
                    }
                    if (ingestedSites > 0 || ev.has("searchSource") || ev.has("searchSources")) {
                        val mergedPairs = SearchSourcesStore.forLive(liveSrcKey).map { it.title to it.url }
                        if (mergedPairs.isNotEmpty()) {
                            messages = messages.map { m -> if (m.id == asstId) m.copy(searchSources = mergedPairs) else m }
                        }
                    }
                    ev.optJSONObject("usage")?.let { u ->
                        val charged = u.optDouble("charged").takeIf { u.has("charged") && !u.isNull("charged") && !it.isNaN() }
                            ?: u.optJSONObject("cost")?.optDouble("points")?.takeIf { !it.isNaN() }
                            ?: u.optDouble("points").takeIf { u.has("points") && !u.isNull("points") && !it.isNaN() }
                        if (charged != null) {
                            messages = messages.map { m -> if (m.id == asstId) m.copy(usageCharged = charged) else m }
                        }
                    }
                    if (ev.has("newBalance")) {
                        ev.optDouble("newBalance").takeIf { !it.isNaN() }?.let { LiveBalance.set(it) }
                    }
                }
            }.onFailure { e ->
                if ((e as? ApiError)?.code == 402) showPaywall = true
                val errText = e.message ?: srcText("صار خطأ أثناء الرد.", "Reply failed.")
                messages = messages.map { m ->
                    if (m.id == asstId && m.content.isBlank()) m.copy(content = errText) else m
                }
                showToast(errText)
            }
            // Best-effort history persistence (mirrors WebChat): never allowed to break the reply UI.
            if (!preview) {
                cid?.takeIf { it.isNotBlank() }?.let { id ->
                    runCatching {
                        val userExtra = if (curImages.isNotEmpty()) JSONObject().put("images", JSONArray(curImages)) else null
                        Backend.saveMessage(id, "user", prompt, userExtra)
                        messages.lastOrNull { it.id == asstId }?.let { reply ->
                            val asstExtra = reply.documentData?.let { JSONObject().put("documentData", it) }
                            if (reply.content.isNotBlank()) {
                                Backend.saveMessage(id, "assistant", reply.content, asstExtra)
                            }
                        }
                        Backend.touchChat(id, null)
                    }
                }
            }
            sending = false
            liveToolLabel = ""
        }
    }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) uploadUri(uri, asImage = false)
    }
    val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadUri(uri, asImage = true)
    }
    val chatImgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) attachChatImages(uris)
    }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val said = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
        if (said.isNotBlank()) input = if (input.isBlank()) said else input.trimEnd() + " " + said
    }

    val cardBg = if (dark) Color(0xFF131620) else Color.White
    val cardBorder = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val inputBg = if (dark) Color(0xFF18181B) else Color(0xFFFAFAFA)
    val bannerBg = if (dark) Color(0xB318181B) else Color(0xCCF4F4F5)
    val btnBg = if (dark) Color.White else Color(0xFF18181B)
    val btnFg = if (dark) Color(0xFF18181B) else Color.White
    val itemsList = items ?: emptyList()

    ModalBottomSheet(onDismissRequest = onClose, containerColor = W.canvas) {
        SystemFontTheme {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 520.dp, max = 680.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
        ) {
            // G10-024 + G10-029 + G10-059: Header with two-pill switcher (Chat vs Sources + count) + full 3-dots menu + live indicator
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NajeSourceTabHeader(
                        tab = tab,
                        sourcesCount = itemsList.size,
                        onTab = { tab = it },
                    )
                    // G10-059: Exact NajeSource header 3-dots menu (Start New Chat, Start Same-Type, Rename inline, Manage Sources, Upload, Strict Lock toggle, Delete inline confirm)
                    Box {
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        showHeaderMenu -> if (dark) Color(0xFF27272A) else Color(0xFF18181B)
                                        dark -> Color(0xE618181B)
                                        else -> Color(0xE6FFFFFF)
                                    },
                                )
                                .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                                .clickable {
                                    showHeaderMenu = !showHeaderMenu
                                    isRenamingChat = false
                                    confirmDeleteChat = false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                LuEllipsisVertical,
                                contentDescription = srcText("خيارات الدردشة", "Chat options"),
                                tint = if (showHeaderMenu) Color.White else W.muted,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        val menuDivider = if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5)
                        val menuPrimaryFg = if (dark) Color(0xFFF4F4F5) else Color(0xFF18181B)
                        val menuSecondaryFg = if (dark) Color(0xFFE4E4E7) else Color(0xFF3F3F46)
                        val menuIconMuted = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)
                        val menuDangerFg = if (dark) Color(0xFFF87171) else Color(0xFFDC2626)

                        DropdownMenu(
                            expanded = showHeaderMenu,
                            onDismissRequest = {
                                showHeaderMenu = false
                                isRenamingChat = false
                                confirmDeleteChat = false
                            },
                            containerColor = if (dark) Color(0xFF161923) else Color.White,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)),
                            modifier = Modifier.width(240.dp),
                        ) {
                            SystemFontTheme {
                            Column(
                                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                // 1. Start New Chat (primary text chat)
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            showHeaderMenu = false
                                            isRenamingChat = false
                                            confirmDeleteChat = false
                                            Prefs.setLastChatType(ctx, "text")
                                            ComposerFocus.request()
                                            onClose()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        LuSourceMessageSquarePlus,
                                        null,
                                        tint = if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46),
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        srcText("بدء دردشة جديدة", "Start New Chat"),
                                        color = menuPrimaryFg,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }

                                // 2. Start Same-Type Source Chat (getSameTypeStartLabel('najeSource', isRtl))
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { handleNewSourceChat() }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        LuNewChat,
                                        null,
                                        tint = if (dark) Color(0xFF34D399) else Color(0xFF059669),
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        srcText("بدء دردشة ناجي من مصادرك", "Start Source Chat"),
                                        color = menuPrimaryFg,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }

                                HorizontalDivider(Modifier.padding(vertical = 4.dp), thickness = 1.dp, color = menuDivider)

                                // 3. Rename Chat (button or inline rename input card)
                                if (isRenamingChat) {
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (dark) Color(0xFF18181B) else Color(0xFFFAFAFA))
                                            .border(1.dp, if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7), RoundedCornerShape(12.dp))
                                            .padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .height(32.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (dark) Color(0xFF27272A) else Color.White)
                                                .border(1.dp, if (dark) Color(0xFF3F3F46) else Color(0xFFD4D4D8), RoundedCornerShape(8.dp))
                                                .padding(horizontal = 10.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            BasicTextField(
                                                value = renameValue,
                                                onValueChange = { renameValue = it },
                                                singleLine = true,
                                                textStyle = TextStyle(
                                                    color = if (dark) Color.White else Color(0xFF18181B),
                                                    fontSize = 12.sp,
                                                    fontFamily = FontFamily.Default,
                                                ),
                                                cursorBrush = SolidColor(W.ink),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                                keyboardActions = KeyboardActions(onDone = { handleRenameSourceChat() }),
                                                modifier = Modifier.fillMaxWidth().focusRequester(renameFocusRequester),
                                                decorationBox = { inner ->
                                                    if (renameValue.isEmpty()) {
                                                        Text(
                                                            srcText("اكتب اسم الدردشة...", "Enter chat name..."),
                                                            color = menuIconMuted,
                                                            fontSize = 12.sp,
                                                            maxLines = 1,
                                                        )
                                                    }
                                                    inner()
                                                },
                                            )
                                        }
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                Modifier
                                                    .height(28.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { isRenamingChat = false }
                                                    .padding(horizontal = 10.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    srcText("إلغاء", "Cancel"),
                                                    color = menuIconMuted,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            val canSaveRename = renameValue.isNotBlank()
                                            Box(
                                                Modifier
                                                    .height(28.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        (if (dark) Color.White else Color(0xFF18181B)).copy(
                                                            alpha = if (canSaveRename) 1f else 0.4f,
                                                        ),
                                                    )
                                                    .clickable(enabled = canSaveRename) { handleRenameSourceChat() }
                                                    .padding(horizontal = 12.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    srcText("حفظ", "Save"),
                                                    color = if (dark) Color(0xFF18181B) else Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                renameValue = chatSessionTitle
                                                isRenamingChat = true
                                                confirmDeleteChat = false
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(LuPencil, null, tint = menuIconMuted, modifier = Modifier.size(16.dp))
                                        Text(
                                            srcText("إعادة تسمية الدردشة", "Rename chat"),
                                            color = menuSecondaryFg,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                // 4. Manage & Add Sources
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            showHeaderMenu = false
                                            isRenamingChat = false
                                            confirmDeleteChat = false
                                            tab = "sources"
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(LuBookOpen, null, tint = menuIconMuted, modifier = Modifier.size(16.dp))
                                    Text(
                                        srcText("إدارة وإضافة المصادر", "Manage & add sources"),
                                        color = menuSecondaryFg,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }

                                // 5. Upload File or PDF as Source
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            showHeaderMenu = false
                                            isRenamingChat = false
                                            confirmDeleteChat = false
                                            docPicker.launch(arrayOf("*/*"))
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(LuSourceUpload, null, tint = menuIconMuted, modifier = Modifier.size(16.dp))
                                    Text(
                                        srcText("رفع ملف أو PDF كمصدر", "Upload file or PDF as source"),
                                        color = menuSecondaryFg,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }

                                // 6. Strict Lock Toggle + مقفّل / ذكي badge
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            toggleStrictLock()
                                            showHeaderMenu = false
                                            isRenamingChat = false
                                            confirmDeleteChat = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            if (strictLock) LuSourceLock else LuSourceUnlock,
                                            null,
                                            tint = if (strictLock) menuPrimaryFg else menuIconMuted,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            srcText("قفل الإجابة على المصادر", "Lock answers to sources"),
                                            color = menuSecondaryFg,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Box(
                                        Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (strictLock) {
                                                    if (dark) Color.White else Color(0xFF18181B)
                                                } else {
                                                    if (dark) Color(0xFF27272A) else Color(0xFFF4F4F5)
                                                },
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            if (strictLock) srcText("مقفّل", "Locked") else srcText("ذكي", "Smart"),
                                            color = if (strictLock) {
                                                if (dark) Color(0xFF18181B) else Color.White
                                            } else {
                                                menuIconMuted
                                            },
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                HorizontalDivider(Modifier.padding(vertical = 4.dp), thickness = 1.dp, color = menuDivider)

                                // 7. Delete Chat (button or inline confirm box)
                                if (confirmDeleteChat) {
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0x14EF4444))
                                            .border(1.dp, Color(0x33EF4444), RoundedCornerShape(12.dp))
                                            .padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            srcText("تأكيد حذف هالدردشة؟", "Confirm deleting this chat?"),
                                            color = menuDangerFg,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                Modifier
                                                    .height(28.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable(enabled = !deletingChat) { confirmDeleteChat = false }
                                                    .padding(horizontal = 10.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    srcText("إلغاء", "Cancel"),
                                                    color = if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            Row(
                                                Modifier
                                                    .height(28.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(0xFFDC2626).copy(alpha = if (deletingChat) 0.5f else 1f))
                                                    .clickable(enabled = !deletingChat) { handleDeleteSourceChat() }
                                                    .padding(horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                if (deletingChat) {
                                                    CircularProgressIndicator(
                                                        Modifier.size(12.dp),
                                                        strokeWidth = 1.6.dp,
                                                        color = Color.White,
                                                    )
                                                } else {
                                                    Icon(LuTrash2, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                                }
                                                Text(
                                                    srcText("حذف", "Delete"),
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                confirmDeleteChat = true
                                                isRenamingChat = false
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(LuTrash2, null, tint = menuDangerFg, modifier = Modifier.size(16.dp))
                                        Text(
                                            srcText("حذف الدردشة", "Delete chat"),
                                            color = menuDangerFg,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                            }
                        }
                    }

                    // Live work indicator in header (never an in-thread pulsing N row per OWNER RULE)
                    if (sending) {
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .background(if (dark) Color(0xFF18181B) else Color(0xFFF4F4F5))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.6.dp, color = W.ink)
                            if (liveToolLabel.isNotBlank()) {
                                Text(liveToolLabel, color = W.ink, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 110.dp))
                            }
                        }
                    }
                }

                Text(
                    text = srcText("إغلاق", "Close"),
                    color = W.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable(onClick = onClose).padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }

            if (tab == "chat") {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (messages.isEmpty()) {
                        // G10-027: Source-specific empty state with 5 starter chips & icons
                        NajeSourceEmptyState(
                            sourcesCount = itemsList.size,
                            adding = adding,
                            onSelectPrompt = { prompt -> input = prompt },
                            onOpenSources = { tab = "sources" },
                            onUploadFile = { docPicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxSize().padding(bottom = 132.dp),
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 148.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(messages, key = { it.id }) { m ->
                                if (m.role == "user") {
                                    // User bubble: light grey per OWNER RULE
                                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                                        Box(
                                            Modifier
                                                .widthIn(max = 310.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(UserBubbleBg)
                                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (m.images.isNotEmpty()) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        m.images.forEach { dataUrl ->
                                                            val bmp = rememberSourceThumbnail(dataUrl)
                                                            if (bmp != null) {
                                                                Image(
                                                                    bitmap = bmp,
                                                                    contentDescription = null,
                                                                    contentScale = ContentScale.Crop,
                                                                    modifier = Modifier.size(96.dp).clip(RoundedCornerShape(10.dp)),
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                if (m.content.isNotBlank()) {
                                                    Text(m.content, color = W.ink, fontSize = 14.sp, lineHeight = 22.sp)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        val isStreamingMsg = sending && m.id == messages.lastOrNull()?.id
                                        val liveSrcKey = "src_${m.id}"
                                        val liveSearchSources = SearchSourcesStore.forLive(liveSrcKey)
                                        val liveSearchQueries = SearchSourcesStore.queriesForLive(liveSrcKey)
                                        val liveSearchingNow = SearchSourcesStore.isSearchingLive(liveSrcKey)
                                        if (isStreamingMsg && (liveSearchSources.isNotEmpty() || liveSearchingNow)) {
                                            Row(
                                                Modifier.padding(bottom = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                SearchFaviconStack(sources = liveSearchSources, maxCount = 4, iconSize = 18.dp)
                                                Text(
                                                    text = formatThinkingSearchLabel(uniqueSiteCount(liveSearchSources), isDone = false, en = Lang.en),
                                                    color = W.muted,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            }
                                            LiveSearchSitesStream(
                                                sources = liveSearchSources,
                                                queries = liveSearchQueries,
                                                isStreaming = true,
                                                maxInlineRows = 5,
                                            )
                                        }
                                        if (m.content.isNotBlank()) {
                                            CompositionLocalProvider(LocalReply provides { next -> sendSourceChat(next) }) {
                                                RichText(m.content)
                                            }
                                        }
                                        // G10-030: Generated document card (or DeckPreview for slides)
                                        m.documentData?.let { doc ->
                                            NajeSourceDocumentCard(
                                                docData = doc,
                                                downloading = downloadingFileId == m.id,
                                                onDownload = {
                                                    if (downloadingFileId.isNotEmpty()) return@NajeSourceDocumentCard
                                                    downloadingFileId = m.id
                                                    scope.launch {
                                                        downloadAndShareSourceDoc(ctx, doc)
                                                            .onFailure { e -> showToast(e.message ?: srcText("صار خطأ بتنزيل الملف.", "Error downloading file.")) }
                                                        downloadingFileId = ""
                                                    }
                                                },
                                            )
                                        }
                                        val finalSearchEntries = remember(liveSearchSources, m.searchSources) {
                                            liveSearchSources.ifEmpty {
                                                m.searchSources.mapNotNull { (title, url) -> normalizeSearchSourceEntry(url, title) }
                                            }
                                        }
                                        if (!isStreamingMsg && finalSearchEntries.isNotEmpty()) {
                                            SearchSourcesFooterChip(sources = finalSearchEntries)
                                        }
                                        if (m.content.isNotBlank() && (!sending || m.id != messages.lastOrNull()?.id)) {
                                            val copied = copiedMsgId == m.id
                                            val footerTint = if (dark) Color(0xFF71717A) else Color(0xFFA1A1AA)
                                            // G10-060: Copy button + 10sp mono tabular-nums per-message usage (balance remains drawer-only per RULE)
                                            Row(
                                                Modifier.padding(top = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                Row(
                                                    Modifier.clickable {
                                                        copyToClipboard(ctx, "source-reply", m.content)
                                                        copiedMsgId = m.id
                                                        showToast(srcText("اننسخ الرد", "Reply copied"))
                                                        scope.launch {
                                                            delay(1600)
                                                            if (copiedMsgId == m.id) copiedMsgId = null
                                                        }
                                                    },
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Icon(
                                                        if (copied) LuCheck else LuCopy,
                                                        null,
                                                        tint = if (copied) Color(0xFF10B981) else footerTint,
                                                        modifier = Modifier.size(12.dp),
                                                    )
                                                    Text(
                                                        if (copied) srcText("تم النسخ", "Copied") else srcText("نسخ", "Copy"),
                                                        color = footerTint,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Medium,
                                                    )
                                                }
                                                m.usageCharged?.let { charged ->
                                                    val formatted = String.format(Locale.US, "%.2f", charged)
                                                    Text(
                                                        text = srcText("التكلفة: $formatted نقطة", "Cost: $formatted points"),
                                                        color = footerTint,
                                                        fontSize = 10.sp,
                                                        fontFamily = FontFamily.Monospace,
                                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // G10-028 + G10-057: Floating transparent bottom composer dock with mode switcher pills & Workspace modal trigger
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color.Transparent),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (messages.isEmpty() && !sending) {
                            NajeSourceModeSwitcherPills(
                                onSelectType = { targetType ->
                                    when (targetType) {
                                        "najeSource" -> Unit
                                        "najeCv" -> { onClose(); OpenStudio.id = "cv" }
                                        "najePrompt" -> { onClose(); OpenStudio.id = "prompt" }
                                        "build" -> { onClose(); OpenStudio.id = "build" }
                                        "uidesign", "ui" -> { onClose(); OpenStudio.id = "uidesign" }
                                        "agent" -> { onClose(); OpenStudio.id = "agent" }
                                        "najeDeveloper" -> { onClose(); OpenStudio.id = "developer" }
                                        "najeBrand" -> { onClose(); OpenStudio.id = "brand" }
                                        "creative" -> { onClose(); OpenStudio.id = "creative" }
                                        else -> {
                                            Prefs.setLastChatType(ctx, targetType)
                                            onClose()
                                        }
                                    }
                                },
                                onOpenWorkspace = { showWorkspaceModal = true },
                            )
                        }
                        NajeSourceComposer(
                            value = input,
                            onValueChange = { input = it },
                            sourcesCount = itemsList.size,
                            attachedImages = attachedImages,
                            onRemoveImage = { idx -> attachedImages = attachedImages.filterIndexed { i, _ -> i != idx } },
                            strictLock = strictLock,
                            onToggleStrictLock = ::toggleStrictLock,
                            thinkingLevel = thinkingLevel,
                            onOpenModelSheet = { showModelSheet = true },
                            sending = sending,
                            adding = adding,
                            onSend = { sendSourceChat() },
                            onMic = {
                                val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.en) "en" else "ar")
                                runCatching { speech.launch(i) }
                            },
                            onUploadDoc = { docPicker.launch(arrayOf("*/*")) },
                            onPickChatImage = { chatImgPicker.launch("image/*") },
                            onOpenSources = { tab = "sources" },
                            onOpenWorkspace = { showWorkspaceModal = true },
                        )
                    }
                }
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
                        Row(
                            Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                                .clickable(enabled = !adding) { showWorkspaceModal = true }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(LuSourceHardDrive, null, tint = Color(0xFF6366F1), modifier = Modifier.size(14.dp))
                            Text(
                                srcText("Google / Drive", "Google / Drive"),
                                color = W.ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (BotFeatureFlags.pagesHubEnabled) {
                            Row(
                                Modifier
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                                    .clickable { showBotPagesSheet = true }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Outlined.AutoStories, null, tint = W.ink, modifier = Modifier.size(14.dp))
                                Text(
                                    srcText("صفحات ناجي والـ Artifacts", "Naje Pages & Artifacts"),
                                    color = W.ink,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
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
                                modifier = Modifier.clickable { tab = "chat" },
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
    }

    // G10-052: Exact NajeSource lite-only model tier & low/medium/high thinking depth selector
    if (showModelSheet) {
        NajeSourceModelTierSheet(
            strictLock = strictLock,
            onToggleStrictLock = ::toggleStrictLock,
            thinkingLevel = thinkingLevel,
            onSelectThinking = { thinkingLevel = normalizeSourceThinkingLevel(it) },
            onDismiss = { showModelSheet = false },
        )
    }

    // G10-054: Exact FeaturePaywallModal for najeSource (no cost confirmation screens per OWNER RULE)
    NajeFeaturePaywallModal(
        isOpen = showPaywall,
        featureId = "source",
        onClose = { showPaywall = false },
        onUpgrade = {
            showPaywall = false
            PayGate.show = true
        },
    )

    // G10-057: Exact WorkspaceIntegrationModal for Google Workspace & Drive sources
    if (showWorkspaceModal) {
        NajeSourceWorkspaceModal(
            activeContextText = input,
            onClose = { showWorkspaceModal = false },
            onAddDriveUrl = { driveUrl ->
                showWorkspaceModal = false
                addUrlSource(driveUrl)
            },
            onPickDriveFile = {
                showWorkspaceModal = false
                docPicker.launch(arrayOf("*/*"))
            },
        )
    }

    if (showBotPagesSheet && BotFeatureFlags.pagesHubEnabled) {
        BotPagesLibrarySheet(
            preview = preview,
            onDismiss = { showBotPagesSheet = false },
        )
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

/**
 * G10-052: Exact NajeSource Model Tier Selector Sheet (NajeSource.tsx:1690-1702 + NajeModelTierSelector.tsx).
 * - Restricted strictly to lite = "Naje Source" (no provider names)
 * - Header: "قوة الشرح من المصادر"
 * - Exact hint text from NajeSource.tsx
 * - Thinking depth strictly limited to low / medium / high (xhigh is excluded for lite)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NajeSourceModelTierSheet(
    strictLock: Boolean,
    onToggleStrictLock: () -> Unit,
    thinkingLevel: String,
    onSelectThinking: (String) -> Unit,
    onDismiss: () -> Unit,
) = SystemFontTheme {
    val dark = IsDark
    val activeDepth = normalizeSourceThinkingLevel(thinkingLevel)
    val cardBg = if (dark) Color(0xFF18181B) else Color(0xFFF4F4F5)
    val activeBorder = if (dark) Color(0xCCE4E4E7) else Color(0xCC18181B)
    val hairline = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val activePillBg = if (dark) Color.White else Color(0xFF18181B)
    val activePillFg = if (dark) Color(0xFF18181B) else Color.White

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = W.canvas,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Compact header matching NajeModelTierSelector.tsx:418-423
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(LuSourceCpu, null, tint = W.muted, modifier = Modifier.size(15.dp))
                Text(
                    text = srcText("قوة الشرح من المصادر", "Source explanation depth"),
                    color = W.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            HorizontalDivider(thickness = 1.dp, color = hairline)

            // Restricted single tier row: lite = "Naje Source"
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardBg)
                    .border(1.2.dp, activeBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Naje Source",
                            color = W.ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Icon(LuCheck, null, tint = W.ink, modifier = Modifier.size(15.dp))
                    }

                    // Tappable lock badge matching tierBadgeOverrides={{ lite: strictLock ? 'مقفّل بالمصادر' : 'وصول ذكي' }}
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (strictLock) activePillBg else (if (dark) Color(0xFF27272A) else Color.White))
                            .border(1.dp, if (strictLock) activePillBg else hairline, RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleStrictLock)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            if (strictLock) LuSourceLock else LuSourceUnlock,
                            null,
                            tint = if (strictLock) activePillFg else W.muted,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = if (strictLock) srcText("مقفّل بالمصادر", "Source-locked") else srcText("وصول ذكي", "Smart access"),
                            color = if (strictLock) activePillFg else W.muted,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // Exact hint from NajeSource.tsx:1698
                Text(
                    text = srcText(
                        "نموذج ناجي من مصادرك — وصول ذكي للمصادر وإنشاء الملفات مع تدرج قوة الشرح (low / medium / high).",
                        "Naje Source model — smart access to your sources and file creation with explanation depth (low / medium / high).",
                    ),
                    color = W.muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }

            // Thinking strength selector (strictly Low / Medium / High for lite)
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = srcText("قوة التفكير", "Strength"),
                    color = W.muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Lite",
                    color = W.muted.copy(alpha = 0.75f),
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                NAJE_SOURCE_THINKING_OPTIONS.forEach { opt ->
                    val isActive = activeDepth == opt.id
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isActive) activePillBg else cardBg)
                            .border(1.dp, if (isActive) activePillBg else hairline, RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectThinking(opt.id)
                                onDismiss()
                            }
                            .semantics { selected = isActive }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = opt.label,
                                color = if (isActive) activePillFg else W.ink,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = srcText(opt.ar, opt.en),
                                color = if (isActive) activePillFg.copy(alpha = 0.8f) else W.muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        if (isActive) {
                            Icon(LuCheck, null, tint = activePillFg, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * G10-054: Exact FeaturePaywallModal port for Naje Source & Naje Learn (FeaturePaywallModal.tsx).
 * Strictly follows OWNER STANDING RULE: no dollar prices or cost confirmation screens; upgrade CTA routes to PlansScreen via PayGate.
 */
@Composable
fun NajeFeaturePaywallModal(
    isOpen: Boolean,
    featureId: String,
    onClose: () -> Unit,
    onUpgrade: () -> Unit,
) {
    if (!isOpen) return
    val en = Lang.en
    val isRtl = !en
    val needRank = STUDIO_MIN_TIER[featureId] ?: 1
    val requiredTierName = TIER_NAME[needRank] ?: "Naje Lite"
    val featureLabel = when (featureId) {
        "source", "najeSource" -> "Naje Source"
        "learn", "najeLearn" -> "Naje Learn"
        else -> featureId
    }
    val highlights = when (featureId) {
        "learn", "najeLearn" -> listOf(
            srcText("دفاتر مصادر مخصصة مع إجابات موثّقة بالاقتباس", "Dedicated source notebooks with cited answers"),
            srcText("أدوات دراسة ذكية: بطاقات حفظ، اختبارات، وخرائط ذهنية", "Smart study tools: flashcards, quizzes, and mind maps"),
            srcText("وصول كامل لوضع الدراسة الحصري من مصادرك", "Full access to source-grounded study mode"),
        )
        else -> listOf(
            srcText("رفع وتحليل ملفات PDF وWord والروابط والصور", "Upload and analyze PDFs, Word docs, links, and images"),
            srcText("قفل الإجابة على المصادر فقط بدقة عالية", "Strict source-only lock for grounded answers"),
            srcText("إنشاء مستندات وعروض تقديمية مباشرة من مصادرك", "Generate files and slide decks straight from your sources"),
        )
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        SystemFontTheme {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.70f))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onClose)
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .widthIn(max = 384.dp)
                        .shadow(24.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0B0C10))
                        .border(1.dp, Color(0x4DF59E0B), RoundedCornerShape(16.dp))
                        .clickable(remember { MutableInteractionSource() }, null) {}
                        .padding(24.dp),
                ) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(LuX, srcText("إغلاق", "Close"), tint = Color(0xFF6B7280), modifier = Modifier.size(18.dp))
                    }

                    Column(Modifier.fillMaxWidth()) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x1AF59E0B))
                                .border(1.dp, Color(0x4DF59E0B), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(LuSourceLock, null, tint = Color(0xFFFBBF24), modifier = Modifier.size(22.dp))
                        }

                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = srcText("افتح ميزة $featureLabel", "Unlock $featureLabel"),
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = srcText(
                                "هالميزة متاحة بدءاً من باقة $requiredTierName. رقّي باقتك لتستخدمها مباشرة.",
                                "This feature is available starting on $requiredTierName. Upgrade your plan to unlock it right away.",
                            ),
                            color = Color(0xFF9CA3AF),
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                        )

                        Spacer(Modifier.height(18.dp))
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF12141A))
                                .border(1.dp, Color(0xFF1F2937), RoundedCornerShape(12.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = requiredTierName,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            highlights.forEach { line ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text("✓", color = Color(0xFF34D399), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text(line, color = Color(0xFF9CA3AF), fontSize = 11.sp, lineHeight = 16.sp)
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .pressScale(.98f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.horizontalGradient(listOf(Color(0xFFF59E0B), Color(0xFFFBBF24))))
                                .clickable(onClick = onUpgrade)
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        ) {
                            Text(
                                text = srcText("ترقية الباقة الآن", "Upgrade now"),
                                color = Color.Black,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Icon(
                                if (isRtl) LuSourceArrowLeft else LuSourceArrowRight,
                                null,
                                tint = Color.Black,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

// ── G10-057: ChatModeSwitcherPills & WorkspaceIntegrationModal for NajeSource ──

private data class SourceModeChipSpec(
    val id: String,
    val type: String,
    val ar: String,
    val en: String,
    val icon: ImageVector,
)

private val NAJE_SOURCE_MODE_CHIPS: List<SourceModeChipSpec> by lazy {
    listOf(
        SourceModeChipSpec("text", "text", "دردشة نصوص", "Text Chat", LuMessageSquare),
        SourceModeChipSpec("prompt", "najePrompt", "صياغة برومبت", "Craft Prompt", LuWandSparkles),
        SourceModeChipSpec("build", "build", "بناء تطبيقات ومواقع", "Build Apps & Sites", LuHammer),
        SourceModeChipSpec("ui", "uidesign", "تصميم الواجهات", "UI Design", LuSourceLayout),
        SourceModeChipSpec("image", "image", "توليد صور", "Create Images", LuImage),
        SourceModeChipSpec("video", "video", "توليد فيديو", "Generate Video", LuFilm),
        SourceModeChipSpec("agent", "agent", "وكيل ناجي", "Naje Agent", LuSourceBot),
        SourceModeChipSpec("developer", "najeDeveloper", "طور مشروع الحالي", "Upgrade My Project", LuCode2),
        SourceModeChipSpec("source", "najeSource", "من مصادرك", "From Sources", LuBookOpen),
        SourceModeChipSpec("brand", "najeBrand", "ناجي براند", "Naje Brand", LuPalette),
        SourceModeChipSpec("creative", "creative", "الاستوديو الإبداعي", "Creative Studio", LuSparkles),
        SourceModeChipSpec("cv", "najeCv", "بناء سيرة ذاتية", "Resume / CV", LuFileText),
        SourceModeChipSpec("voice", "voice", "استوديو الصوت", "Voice Studio", LuMic),
        SourceModeChipSpec("workspace", "workspace_action", "Google Workspace", "Google Workspace", LuSourceHardDrive),
    )
}

/**
 * G10-057: 1:1 port of ChatModeSwitcherPills.tsx rendered above the NajeSource composer when empty.
 */
@Composable
fun NajeSourceModeSwitcherPills(
    onSelectType: (String) -> Unit,
    onOpenWorkspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val activeBg = if (dark) Color.White else Color(0xFF18181B)
    val activeFg = if (dark) Color(0xFF09090B) else Color.White
    val inactiveBg = if (dark) Color(0xFF131620) else Glass.modeChipFill
    val inactiveFg = if (dark) Color(0xFFE4E4E7) else Color(0xFF3F3F46)
    val inactiveBorder = if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NAJE_SOURCE_MODE_CHIPS.forEach { chip ->
            val isActive = chip.type == "najeSource"
            val isWorkspace = chip.type == "workspace_action"
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .pressScale(.95f)
                    .shadow(if (isActive) 2.dp else 1.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isActive) activeBg else inactiveBg)
                    .border(1.dp, if (isActive) activeBg else inactiveBorder, RoundedCornerShape(12.dp))
                    .clickable {
                        if (isWorkspace) onOpenWorkspace() else onSelectType(chip.type)
                    }
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    chip.icon,
                    contentDescription = null,
                    tint = if (isActive) activeFg else inactiveFg.copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = srcText(chip.ar, chip.en),
                    color = if (isActive) activeFg else inactiveFg,
                    fontSize = 11.5.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

private data class SourceWorkspaceTool(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val bg: Color,
    val createUrl: String,
)

/**
 * G10-057: 1:1 port of WorkspaceIntegrationModal.tsx for NajeSource, with direct Google Drive URL / SAF file import into sources.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NajeSourceWorkspaceModal(
    activeContextText: String,
    onClose: () -> Unit,
    onAddDriveUrl: (String) -> Unit,
    onPickDriveFile: () -> Unit,
) = SystemFontTheme {
    val ctx = LocalContext.current
    val dark = IsDark
    val en = Lang.en

    var activeTab by remember { mutableStateOf("create") } // create | drive
    var selectedTool by remember { mutableStateOf("doc") } // doc | sheet | slides | form | note
    var title by remember { mutableStateOf("") }
    var content by remember(activeContextText) { mutableStateOf(activeContextText) }
    var driveUrlInput by remember { mutableStateOf("") }
    var createdResult by remember { mutableStateOf<Pair<String, String>?>(null) }

    val tools = remember {
        listOf(
            SourceWorkspaceTool("doc", "Google Docs", LuFileText, Color(0xFF3B82F6), Color(0x1A3B82F6), "https://docs.new"),
            SourceWorkspaceTool("sheet", "Google Sheets", LuSourceTable, Color(0xFF10B981), Color(0x1A10B981), "https://sheets.new"),
            SourceWorkspaceTool("slides", "Google Slides", LuSourcePresentation, Color(0xFFF59E0B), Color(0x1AF59E0B), "https://slides.new"),
            SourceWorkspaceTool("form", "Google Forms", LuSourceFileCheck, Color(0xFFA855F7), Color(0x1AA855F7), "https://forms.new"),
            SourceWorkspaceTool("note", "Google Keep/Note", LuSparkles, Color(0xFFEAB308), Color(0x1AEAB308), "https://keep.google.com/"),
        )
    }

    fun openExternalUrl(url: String) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            Toast.makeText(
                ctx,
                srcText("ما قدرنا نفتح رابط Google Workspace", "Couldn't open Google Workspace link"),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun executeCreate() {
        val tool = tools.firstOrNull { it.id == selectedTool } ?: tools.first()
        val dateStr = runCatching { SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date()) }.getOrDefault("")
        val targetTitle = title.trim().ifBlank { srcText("مستند ناجي - $dateStr", "Naje Document - $dateStr") }
        val payloadText = buildString {
            if (targetTitle.isNotBlank()) append(targetTitle)
            if (content.isNotBlank()) {
                if (isNotEmpty()) append("\n\n")
                append(content.trim())
            }
        }
        if (payloadText.isNotBlank()) {
            copyToClipboard(ctx, targetTitle, payloadText)
        }
        createdResult = targetTitle to tool.createUrl
        Toast.makeText(
            ctx,
            srcText("اننسخ المحتوى — عم نفتح ${tool.label}", "Content copied — opening ${tool.label}"),
            Toast.LENGTH_SHORT,
        ).show()
        openExternalUrl(tool.createUrl)
    }

    val cardBg = if (dark) Color(0xFF13151E) else Color.White
    val cardBorder = if (dark) Color(0x14FFFFFF) else Color(0xE6E4E4E7)
    val subBarBg = if (dark) Color(0x4D18181B) else Color(0x80FAFAFA)
    val dividerColor = if (dark) Color(0xCC27272A) else Color(0xCCE4E4E7)
    val indigo = if (dark) Color(0xFF818CF8) else Color(0xFF4F46E5)
    val indigoSolid = Color(0xFF4F46E5)
    val fieldBg = if (dark) Color(0xFF18181B) else Color(0xFFFAFAFA)
    val fieldBorder = if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7)
    val titleColor = if (dark) Color.White else Color(0xFF18181B)
    val mutedColor = if (dark) Color(0xFFA1A1AA) else Color(0xFF71717A)

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.60f))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onClose)
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides if (en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .widthIn(max = 576.dp)
                        .heightIn(max = 680.dp)
                        .shadow(24.dp, RoundedCornerShape(24.dp))
                        .clip(RoundedCornerShape(24.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                        .clickable(remember { MutableInteractionSource() }, null) {},
                ) {
                    // Header
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x1A6366F1))
                                .border(1.dp, Color(0x336366F1), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(LuSourceHardDrive, null, tint = indigo, modifier = Modifier.size(20.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = srcText("Google Workspace — نسخ وفتح", "Google Workspace — Copy & Open"),
                                color = titleColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = srcText(
                                    "انسخ المحتوى وافتحه في Docs أو Sheets أو Drive",
                                    "Copy content & open it in Docs, Sheets, Drive, Slides or Forms",
                                ),
                                color = mutedColor,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onClose),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(LuX, srcText("إغلاق", "Close"), tint = mutedColor, modifier = Modifier.size(16.dp))
                        }
                    }

                    HorizontalDivider(color = dividerColor)

                    // Tabs
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(subBarBg)
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        listOf(
                            "create" to srcText("نسخ وفتح في Google", "Copy & Open in Google"),
                            "drive" to srcText("استعراض ملفات Google Drive", "Browse Google Drive"),
                        ).forEach { (tabId, tabLabel) ->
                            val isSel = activeTab == tabId
                            Column(
                                Modifier
                                    .clickable { activeTab = tabId }
                                    .padding(top = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = tabLabel,
                                    color = if (isSel) indigo else mutedColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                )
                                Box(
                                    Modifier
                                        .width(104.dp)
                                        .height(2.dp)
                                        .background(if (isSel) indigo else Color.Transparent),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = dividerColor)

                    // Body
                    Column(
                        Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (activeTab == "create") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = srcText("اختار الأداة المطلوبة:", "Select Workspace Tool:"),
                                    color = mutedColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                FlowRow(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    tools.forEach { tool ->
                                        val isSel = selectedTool == tool.id
                                        val tileShape = RoundedCornerShape(12.dp)
                                        Column(
                                            Modifier
                                                .width(100.dp)
                                                .clip(tileShape)
                                                .background(
                                                    if (isSel) (if (dark) Color(0x661E1B4B) else Color(0xB3EEF2FF))
                                                    else Color.Transparent,
                                                )
                                                .border(
                                                    width = if (isSel) 1.5.dp else 1.dp,
                                                    color = if (isSel) Color(0xFF6366F1) else fieldBorder,
                                                    shape = tileShape,
                                                )
                                                .clickable { selectedTool = tool.id }
                                                .padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Box(
                                                Modifier
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(tool.bg),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(tool.icon, null, tint = tool.tint, modifier = Modifier.size(16.dp))
                                            }
                                            Text(
                                                text = tool.label,
                                                color = titleColor,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = srcText("عنوان الملف:", "Document Title:"),
                                    color = mutedColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(fieldBg)
                                        .border(1.dp, fieldBorder, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (title.isEmpty()) {
                                        Text(
                                            srcText("مثال: تقرير الربع السنوي - ناجي", "e.g., Q2 Report - Naje"),
                                            color = Color(0xFFA1A1AA),
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                        )
                                    }
                                    BasicTextField(
                                        value = title,
                                        onValueChange = { title = it },
                                        singleLine = true,
                                        textStyle = TextStyle(color = titleColor, fontSize = 12.sp, textDirection = TextDirection.Content),
                                        cursorBrush = SolidColor(indigo),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = srcText("المحتوى أو البيانات:", "Content or Data:"),
                                    color = mutedColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 92.dp, max = 150.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(fieldBg)
                                        .border(1.dp, fieldBorder, RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                ) {
                                    if (content.isEmpty()) {
                                        Text(
                                            srcText("اكتب النص أو اتركه فاضي للإنشاء السريع…", "Enter content or leave blank for default…"),
                                            color = Color(0xFFA1A1AA),
                                            fontSize = 12.sp,
                                        )
                                    }
                                    BasicTextField(
                                        value = content,
                                        onValueChange = { content = it },
                                        textStyle = TextStyle(color = titleColor, fontSize = 12.sp, lineHeight = 18.sp, textDirection = TextDirection.Content),
                                        cursorBrush = SolidColor(indigo),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp),
                                    )
                                }
                            }

                            createdResult?.let { (resTitle, resUrl) ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (dark) Color(0x66064E3B) else Color(0xFFECFDF5))
                                        .border(1.dp, if (dark) Color(0x99065F46) else Color(0xFFA7F3D0), RoundedCornerShape(16.dp))
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(LuSourceCheckCircle, null, tint = if (dark) Color(0xFF34D399) else Color(0xFF059669), modifier = Modifier.size(18.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            resTitle,
                                            color = if (dark) Color(0xFFA7F3D0) else Color(0xFF064E3B),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            srcText("جاهز للصق والفتح في Google Workspace", "Ready to paste in Google Workspace"),
                                            color = if (dark) Color(0xFF34D399) else Color(0xFF047857),
                                            fontSize = 10.sp,
                                        )
                                    }
                                    Row(
                                        Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF059669))
                                            .clickable { openExternalUrl(resUrl) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(srcText("فتح في Google", "Open in Google"), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Icon(LuSourceExternalLink, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                        } else {
                            // Browse Google Drive & Add Source from Drive
                            Column(
                                Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                // Paste a Google Drive / Docs / Sheets link directly as a source
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(fieldBg)
                                        .border(1.dp, fieldBorder, RoundedCornerShape(14.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = srcText("إضافة رابط Google Drive / Docs كمصدر:", "Import a Google Drive / Docs link as a source:"),
                                        color = titleColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .height(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(cardBg)
                                                .border(1.dp, fieldBorder, RoundedCornerShape(10.dp))
                                                .padding(horizontal = 10.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            if (driveUrlInput.isEmpty()) {
                                                Text(
                                                    "https://docs.google.com/document/d/…",
                                                    color = Color(0xFFA1A1AA),
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                )
                                            }
                                            BasicTextField(
                                                value = driveUrlInput,
                                                onValueChange = { driveUrlInput = it },
                                                singleLine = true,
                                                textStyle = TextStyle(color = titleColor, fontSize = 12.sp),
                                                cursorBrush = SolidColor(indigo),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                    val canImport = driveUrlInput.trim().isNotEmpty()
                                    Row(
                                        Modifier
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (canImport) indigoSolid else indigoSolid.copy(alpha = 0.45f))
                                            .clickable(enabled = canImport) { onAddDriveUrl(driveUrlInput.trim()) }
                                            .padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(LuPlus, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Text(
                                            srcText("إضافة للمصادر", "Add to sources"),
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                // Pick file via Android Storage Access Framework (includes Google Drive) or open Drive app/web
                                FlowRow(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        Modifier
                                            .height(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(indigoSolid)
                                            .clickable(onClick = onPickDriveFile)
                                            .padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(LuSourceUpload, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Text(
                                            srcText("اختار ملف من Drive / الجهاز", "Pick file from Drive / device"),
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Row(
                                        Modifier
                                            .height(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(fieldBg)
                                            .border(1.dp, fieldBorder, RoundedCornerShape(12.dp))
                                            .clickable { openExternalUrl("https://drive.google.com/drive/my-drive") }
                                            .padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(LuSourceHardDrive, null, tint = indigo, modifier = Modifier.size(14.dp))
                                        Text(
                                            srcText("فتح Google Drive", "Open Google Drive"),
                                            color = titleColor,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Icon(LuSourceExternalLink, null, tint = mutedColor, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = dividerColor)

                    // Footer
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(subBarBg)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(LuSourceExternalLink, null, tint = Color(0xFF10B981), modifier = Modifier.size(14.dp))
                            Text(
                                text = srcText(
                                    "يفتح Google Workspace في المتصفح — الصق المحتوى المنسوخ",
                                    "Opens Google Workspace in your browser — paste the copied content",
                                ),
                                color = mutedColor,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (activeTab == "create") {
                            Row(
                                Modifier
                                    .height(36.dp)
                                    .pressScale(.98f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(indigoSolid)
                                    .clickable(onClick = ::executeCreate)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(LuPlus, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Text(
                                    text = srcText("نسخ وفتح في Google", "Copy & Open in Google"),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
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
