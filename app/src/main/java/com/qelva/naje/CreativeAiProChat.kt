package com.qelva.naje

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Exact 6 modes from CreativeAiProChat.tsx (AVAILABLE_MODES), with Naje-safe badge labels. */
data class CreativeProModeSpec(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val descAr: String,
    val descEn: String,
    val icon: ImageVector,
    val accentColor: Color,
    val accentColorLight: Color,
    val activeBorder: Color,
    val activeBgDark: Color,
    val activeBgLight: Color,
    val badge: String?,
)

val CREATIVE_PRO_MODES: List<CreativeProModeSpec> = listOf(
    CreativeProModeSpec(
        id = "standard",
        nameAr = "المساعد الافتراضي",
        nameEn = "Virtual Assistant",
        descAr = "سريع وذكي جداً، بيجاوبك على أي تفصيلة جوّا وبرّا الاستوديو.",
        descEn = "Fast & smart virtual assistant for quick, comprehensive answers.",
        icon = Icons.Outlined.SmartToy,
        accentColor = Color(0xFFFBBF24),      // amber-400
        accentColorLight = Color(0xFFD97706), // amber-600
        activeBorder = Color(0xFFF59E0B),     // amber-500
        activeBgDark = Color(0x1AF59E0B),     // amber-500/10
        activeBgLight = Color(0x1FF59E0B),
        badge = null,
    ),
    CreativeProModeSpec(
        id = "thinking",
        nameAr = "نمط التفكير العميق",
        nameEn = "Deep Thinking",
        descAr = "تفكير عميق ومنطقي لحل أعقد المسائل الرياضية والبرمجية.",
        descEn = "Supercharged model reasoning for mathematics, code, and complex analytics.",
        icon = Icons.Outlined.Psychology,
        accentColor = Color(0xFFE4E4E7),      // zinc-200
        accentColorLight = Color(0xFF3F3F46), // zinc-700
        activeBorder = Color(0xFFA1A1AA),     // zinc-400
        activeBgDark = Color(0x9927272A),     // zinc-800/60
        activeBgLight = Color(0xFFE4E4E7),
        badge = "Deep",                       // Standing rule: never reveal third-party model names (e.g. o1)
    ),
    CreativeProModeSpec(
        id = "search",
        nameAr = "البحث المباشر بالويب",
        nameEn = "Web Search",
        descAr = "بيتصفّح الإنترنت مباشرة ليعطيك وقائع حية وآخر المستجدات.",
        descEn = "Integrates live internet browsing to answer queries with real-time facts.",
        icon = Icons.Outlined.Public,
        accentColor = Color(0xFF34D399),      // emerald-400
        accentColorLight = Color(0xFF059669), // emerald-600
        activeBorder = Color(0xFF10B981),     // emerald-500
        activeBgDark = Color(0x1A10B981),     // emerald-500/10
        activeBgLight = Color(0x1F10B981),
        badge = "Live",
    ),
    CreativeProModeSpec(
        id = "image",
        nameAr = "مصمم الصور الفنية",
        nameEn = "Image Designer",
        descAr = "بيصيغ وبينشئ صور فنية فائقة الخيال بتفاصيل سينمائية.",
        descEn = "Expands simple text into cinematic, high-detail prompts and generates premium images.",
        icon = Icons.Outlined.Image,
        accentColor = Color(0xFFF472B6),      // pink-400
        accentColorLight = Color(0xFFDB2777), // pink-600
        activeBorder = Color(0xFFEC4899),     // pink-500
        activeBgDark = Color(0x1AEC4899),     // pink-500/10
        activeBgLight = Color(0x1FEC4899),
        badge = "4K",
    ),
    CreativeProModeSpec(
        id = "video",
        nameAr = "صانع ومخرج الفيديو AI",
        nameEn = "AI Video Creator",
        descAr = "بيحوّل أفكارك لمشاهد سينمائية غنية وبينتج فيديو بجودة عالية.",
        descEn = "Converts simple requests into detailed cinematic scenes and produces up to 10-second HD clips.",
        icon = Icons.Outlined.Videocam,
        accentColor = Color(0xFFFB7185),      // rose-400
        accentColorLight = Color(0xFFE11D48), // rose-600
        activeBorder = Color(0xFFF43F5E),     // rose-500
        activeBgDark = Color(0x1AF43F5E),     // rose-500/10
        activeBgLight = Color(0x1FF43F5E),
        badge = "HD 10s",
    ),
    CreativeProModeSpec(
        id = "study",
        nameAr = "ذاكر وتعلم وتلخيص",
        nameEn = "Study & Learn",
        descAr = "بيبسّط المفاهيم الصعبة، بيساعدك عالحفظ، وبيلخّص المقالات.",
        descEn = "Simplifies complex definitions, structures study plans, and breaks down knowledge easily.",
        icon = Icons.Outlined.MenuBook,
        accentColor = Color(0xFF38BDF8),      // sky-400
        accentColorLight = Color(0xFF0284C7), // sky-600
        activeBorder = Color(0xFF0EA5E9),     // sky-500
        activeBgDark = Color(0x1A0EA5E9),     // sky-500/10
        activeBgLight = Color(0x1F0EA5E9),
        badge = "Study",
    ),
)

/** Live rotating placeholders matching hooks/useLivePlaceholder.ts CREATIVE_AI_PHRASES. */
private val CREATIVE_AI_PHRASES_AR = listOf(
    "اكتب فكرة تصميمك ورح أبتكرها بأسلوب سينمائي مبهر…",
    "صمّم بوستر، إعلان، أو هوية احترافية بلمسة فنية…",
    "حوّل خيالك لتصاميم بصرية خارقة مع التفكير العميق…",
    "ابتكار تصاميم إبداعية غير مسبوقة بدمج الذكاء الفائق…",
)
private val CREATIVE_AI_PHRASES_EN = listOf(
    "Describe your design idea for a cinematic creation…",
    "Design a poster, ad, or brand identity with artistic flair…",
    "Turn your imagination into visuals with deep thinking…",
    "Craft standout creative concepts with Naje Pro…",
)

data class ProChatMessage(
    val id: String,
    val role: String, // "user" | "model"
    val text: String,
    val thought: String? = null,
    val isGeneratingImage: Boolean = false,
    val isGeneratingVideo: Boolean = false,
    val generatedImageUrl: String? = null,
    val generatedVideoUrl: String? = null,
    val videoStatus: String? = null, // "processing" | "ready" | "failed"
    val videoProgress: Int = 0,
    val conceptOptions: List<JSONObject> = emptyList(),
    val attachedImagePreview: String? = null,
    val isFresh: Boolean = false,
)

data class ProChatSession(
    val id: String,
    val title: String,
    val messages: List<ProChatMessage>,
    val proMode: String = "standard",
    val createdAt: Long = System.currentTimeMillis(),
)

data class ProGalleryItem(
    val id: String,
    val type: String, // "image" | "video"
    val url: String,
    val prompt: String,
    val createdAt: Long = System.currentTimeMillis(),
)

private data class ProAttachment(
    val id: String,
    val name: String,
    val isImage: Boolean,
    val previewUri: android.net.Uri?,
    val dataUrl: String,
)

/** Max attachments per Creative AI Pro message (pickers, camera, edit-attach). */
internal const val MAX_PRO_ATTACHMENTS = 4

/** Room left for new attachments; never negative so `take()` can't crash ([1]). */
internal fun attachmentRoom(used: Int, max: Int = MAX_PRO_ATTACHMENTS): Int = (max - used).coerceAtLeast(0)

/** Whether one more attachment (e.g. a camera shot) may be appended ([1]). */
internal fun canAddAttachment(used: Int, max: Int = MAX_PRO_ATTACHMENTS): Boolean = used < max

/**
 * Merge a generated image/video URL into the attachment URL list ([3]): dedupe by URL,
 * keep the cap by dropping the oldest entries. Pure policy helper; the composable mirrors it
 * on the SnapshotStateList.
 */
internal fun mergeEditAttachmentUrls(existing: List<String>, url: String, max: Int = MAX_PRO_ATTACHMENTS): List<String> {
    if (url.isBlank()) return existing
    if (existing.contains(url)) return existing
    return (existing + url).takeLast(max)
}

/** Outcome of the `/api/generate` video branch ([4]). */
internal enum class ProVideoOutcome { POLL, DIRECT, FAILED }

/** Classify a video-generation response: poll when an operation is returned, direct URL next, else failed. */
internal fun classifyVideoResponse(operationName: String, directUrl: String): ProVideoOutcome = when {
    operationName.isNotBlank() -> ProVideoOutcome.POLL
    directUrl.isNotBlank() -> ProVideoOutcome.DIRECT
    else -> ProVideoOutcome.FAILED
}

/** Local-only gallery ids (never synced) vs server `generated_media` doc ids ([5]). */
internal fun isServerGalleryId(id: String): Boolean = !id.startsWith("gallery-")

private object CreativeProStore {
    private const val PREF = "creative_ai_pro_v1"

    fun loadSessions(ctx: Context): List<ProChatSession> = runCatching {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("sessions", null) ?: return emptyList()
        parseSessions(JSONArray(raw))
    }.getOrDefault(emptyList())

    fun saveSessions(ctx: Context, list: List<ProChatSession>) {
        runCatching {
            val arr = serializeSessions(list)
            ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("sessions", arr.toString()).apply()
        }
    }

    fun loadCurrentId(ctx: Context): String? =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("current_id", null)

    fun saveCurrentId(ctx: Context, id: String) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("current_id", id).apply()
    }

    fun loadGallery(ctx: Context): List<ProGalleryItem> = runCatching {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("gallery", null) ?: return emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val url = o.optString("url")
            if (url.isBlank()) null
            else ProGalleryItem(
                id = o.optString("id", "g-$i"),
                type = o.optString("type", "image"),
                url = url,
                prompt = o.optString("prompt"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }
    }.getOrDefault(emptyList())

    fun saveGallery(ctx: Context, items: List<ProGalleryItem>) {
        runCatching {
            val arr = JSONArray()
            items.take(80).forEach { it ->
                arr.put(
                    JSONObject()
                        .put("id", it.id)
                        .put("type", it.type)
                        .put("url", it.url)
                        .put("prompt", it.prompt)
                        .put("createdAt", it.createdAt)
                )
            }
            ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("gallery", arr.toString()).apply()
        }
    }

    fun serializeSessions(list: List<ProChatSession>): JSONArray = JSONArray().apply {
        list.take(30).forEach { s ->
            val msgs = JSONArray()
            s.messages.takeLast(50).forEach { m ->
                val mo = JSONObject()
                    .put("id", m.id)
                    .put("role", m.role)
                    .put("text", m.text)
                m.thought?.takeIf { it.isNotBlank() }?.let { mo.put("thought", it) }
                m.generatedImageUrl?.takeIf { it.isNotBlank() }?.let { mo.put("generatedImageUrl", it) }
                m.generatedVideoUrl?.takeIf { it.isNotBlank() }?.let { mo.put("generatedVideoUrl", it) }
                if (m.conceptOptions.isNotEmpty()) {
                    mo.put("conceptOptions", JSONArray().apply { m.conceptOptions.forEach { put(it) } })
                }
                msgs.put(mo)
            }
            put(
                JSONObject()
                    .put("id", s.id)
                    .put("title", s.title)
                    .put("proMode", s.proMode)
                    .put("createdAt", s.createdAt)
                    .put("updatedAt", System.currentTimeMillis())
                    .put("messages", msgs)
            )
        }
    }

    fun parseSessions(arr: JSONArray): List<ProChatSession> = (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val id = o.optString("id").ifBlank { "session-$i" }
        val msgsArr = o.optJSONArray("messages") ?: JSONArray()
        val msgs = (0 until msgsArr.length()).mapNotNull { j ->
            val mo = msgsArr.optJSONObject(j) ?: return@mapNotNull null
            val concepts = mo.optJSONArray("conceptOptions")?.let { ca ->
                (0 until ca.length()).mapNotNull { ca.optJSONObject(it) }
            }.orEmpty()
            ProChatMessage(
                id = mo.optString("id", "m-$j"),
                role = mo.optString("role", "model"),
                text = mo.optString("text"),
                thought = mo.optString("thought").takeIf { it.isNotBlank() },
                generatedImageUrl = mo.optString("generatedImageUrl").takeIf { it.isNotBlank() },
                generatedVideoUrl = mo.optString("generatedVideoUrl").takeIf { it.isNotBlank() },
                conceptOptions = concepts,
                isFresh = false,
            )
        }
        ProChatSession(
            id = id,
            title = o.optString("title", if (Lang.en) "New Intelligent Chat" else "محادثة ذكية جديدة"),
            messages = msgs,
            proMode = o.optString("proMode", "standard").ifBlank { "standard" },
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
        )
    }
}

/** Sequential typing reveal matching CreativeAiProChat.tsx SequentialText (speed=14ms, tap to skip, RichText markdown). */
@Composable
fun SequentialText(
    text: String,
    animate: Boolean = true,
    speedMs: Long = 14L,
) {
    var displayedLength by remember(text, animate) {
        mutableIntStateOf(
            if (!animate || text.isEmpty()) text.length
            else if (text.length < 80) 0 else minOf(30, text.length)
        )
    }

    LaunchedEffect(text, animate) {
        if (!animate || text.isEmpty()) {
            displayedLength = text.length
            return@LaunchedEffect
        }
        val step = maxOf(1, text.length / 70)
        while (displayedLength < text.length) {
            delay(speedMs)
            displayedLength = minOf(text.length, displayedLength + step)
        }
    }

    val isTyping = displayedLength < text.length
    val shown = if (isTyping) text.take(displayedLength) else text

    val inf = rememberInfiniteTransition(label = "seqCursor")
    val cursorAlpha by inf.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "seqCursorAlpha",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isTyping) { displayedLength = text.length }
    ) {
        RichText(shown)
        if (isTyping) {
            Box(
                Modifier
                    .padding(top = 4.dp)
                    .size(width = 6.dp, height = 14.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFFF59E0B).copy(alpha = cursorAlpha))
            )
        }
    }
}

/** Exact 6-mode horizontal pill strip (G9-008): exact icons, Arabic/English labels, hex colors, corner badges & active shadows. */
@Composable
fun CreativeProModePills(
    activeMode: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CREATIVE_PRO_MODES.forEach { m ->
            val isActive = activeMode == m.id
            val iconTint = if (dark) m.accentColor else m.accentColorLight
            val bg = when {
                isActive && dark -> m.activeBgDark
                isActive && !dark -> m.activeBgLight
                dark -> Color(0xFF131620)
                else -> Color.White
            }
            val borderCol = if (isActive) m.activeBorder else if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7)
            val labelCol = when {
                isActive && dark -> Color.White
                isActive && !dark -> Color(0xFF09090B)
                dark -> Color(0xFFE4E4E7)
                else -> Color(0xFF3F3F46)
            }
            Surface(
                onClick = { onSelect(m.id) },
                modifier = Modifier
                    .pressScale()
                    .then(
                        if (isActive) Modifier.shadow(
                            elevation = 8.dp,
                            shape = RoundedCornerShape(12.dp),
                            ambientColor = m.activeBorder.copy(alpha = 0.25f),
                            spotColor = m.activeBorder.copy(alpha = 0.30f),
                        ) else Modifier
                    ),
                shape = RoundedCornerShape(12.dp),
                color = bg,
                border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderCol),
            ) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(m.icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = iconTint)
                    Text(
                        text = if (Lang.en) m.nameEn else m.nameAr,
                        color = labelCol,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    m.badge?.let { badgeText ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = iconTint.copy(alpha = if (dark) 0.18f else 0.14f),
                            border = BorderStroke(0.5.dp, iconTint.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = badgeText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                color = iconTint,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Fullscreen Personal Creations Gallery Modal (G9-014) with backdrop scrim, History icon + count badge, video hover/tap play, download & delete. */
@Composable
internal fun CreativeGalleryModal(
    items: List<ProGalleryItem>,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
    loading: Boolean = false,
    error: String? = null,
) {
    val ctx = LocalContext.current
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.80f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 896.dp)
                    .fillMaxHeight(0.86f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF0E0E0E),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                shadowElevation = 24.dp,
            ) {
                Column(Modifier.fillMaxSize()) {
                    // Modal Header
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.40f))
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                Icons.Outlined.History,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = Color(0xFFFBBF24), // amber-400
                            )
                            Text(
                                text = WebData.t(ctx, "creative.m218", if (Lang.en) "My Personal Media Library" else "مكتبتي الفنية الشخصية للوسائط"),
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color(0x1AF59E0B), // amber-500/10
                            ) {
                                Text(
                                    text = "${items.size} ${WebData.t(ctx, "creative.m217", if (Lang.en) "items" else "عنصر")}",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    color = Color(0xFFFBBF24),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = null, tint = Color(0xFF94A3B8))
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

                    // Body
                    if (loading && items.isEmpty()) {
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(32.dp),
                                color = Color(0xFFFBBF24),
                                strokeWidth = 3.dp,
                            )
                        }
                    } else if (error != null && items.isEmpty()) {
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = error,
                                color = Color(0xFFF87171),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else if (items.isEmpty()) {
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.06f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(24.dp), tint = Color(0xFF64748B))
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = WebData.t(ctx, "creative.m216", if (Lang.en) "No media generated yet." else "ما في وسائط مولّدة لسا."),
                                color = Color(0xFF94A3B8),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = WebData.t(ctx, "creative.m215", if (Lang.en) "Use Image Designer or AI Video Creator to save creations here!" else "استخدم مصمّم الصور أو صانع الفيديو لتنحفظ إبداعاتك هون تلقائياً!"),
                                color = Color(0xFF64748B),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                            val cols = when {
                                maxWidth >= 720.dp -> 3
                                maxWidth >= 460.dp -> 2
                                else -> 1
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(cols),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(items.size, key = { items[it].id }) { idx ->
                                    val item = items[idx]
                                    PersonalGalleryCard(
                                        item = item,
                                        onDownload = { downloadDesign(ctx, item.url, item.type == "video") },
                                        onDelete = { pendingDeleteId = item.id },
                                    )
                                }
                            }
                        }
                    }

                    // Footer
                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                    Text(
                        text = if (Lang.en) "All creations are saved locally on your device for privacy." else "كل إبداعاتك محفوظة محلياً على جهازك لخصوصية تامة.",
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.40f))
                            .padding(12.dp),
                        color = Color(0xFF64748B),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    pendingDeleteId?.let { delId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            containerColor = Color(0xFF18181B),
            title = {
                Text(
                    WebData.t(ctx, "creative.m213", if (Lang.en) "Delete this item?" else "بدك تحذف هاد التصميم من مكتبتك؟"),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            },
            confirmButton = {
                TextButton(onClick = { onDelete(delId); pendingDeleteId = null }) {
                    Text(WebData.t(ctx, "common.delete", if (Lang.en) "Delete" else "حذف"), color = Color(0xFFF87171))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text(WebData.t(ctx, "common.cancel", if (Lang.en) "Cancel" else "إلغاء"), color = Color(0xFFA1A1AA))
                }
            },
        )
    }
}

@Composable
private fun PersonalGalleryCard(
    item: ProGalleryItem,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    val ctx = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var playing by remember { mutableStateOf(false) }
    var zoom by remember { mutableStateOf(false) }
    val isVideo = item.type == "video" || item.url.lowercase(Locale.US).substringBefore("?").endsWith(".mp4")
    val dateLabel = remember(item.createdAt, Lang.en) {
        runCatching {
            SimpleDateFormat("d MMM yyyy", if (Lang.en) Locale.US else Locale("ar")).format(Date(item.createdAt))
        }.getOrDefault("")
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .hoverable(interaction)
            .clickable {
                if (isVideo) playing = !playing else zoom = true
            },
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.05f),
        border = BorderStroke(
            1.dp,
            if (hovered) Color(0x4DF59E0B) else Color.White.copy(alpha = 0.06f),
        ),
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
            ) {
                if (isVideo) {
                    GalleryVideoTile(
                        url = item.url,
                        playing = hovered || playing,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Outlined.PlayArrow, null, Modifier.size(11.dp), tint = Color(0xFFFB7185))
                            Text("VIDEO", color = Color(0xFFFB7185), fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    AsyncImage(
                        model = ImageRequest.Builder(ctx).data(item.url).crossfade(true).build(),
                        contentDescription = item.prompt,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }

                // Download action button in bottom-end corner
                Surface(
                    onClick = onDownload,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                ) {
                    Icon(
                        Icons.Outlined.Download,
                        contentDescription = WebData.t(ctx, "creative.m214", if (Lang.en) "Download" else "تنزيل"),
                        modifier = Modifier
                            .padding(7.dp)
                            .size(16.dp),
                        tint = Color(0xFFFBBF24),
                    )
                }
            }

            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = item.prompt.ifBlank { WebData.t(ctx, "creative.noDescription", if (Lang.en) "No description" else "بدون وصف") },
                    color = Color(0xFFCBD5E1),
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(dateLabel, color = Color(0xFF64748B), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = WebData.t(ctx, "common.delete", if (Lang.en) "Delete" else "حذف"),
                            modifier = Modifier.size(15.dp),
                            tint = Color(0xFFF87171),
                        )
                    }
                }
            }
        }
    }

    if (zoom && !isVideo) ZoomDialog(item.url, { zoom = false })
}

/**
 * Full-screen Creative AI Pro Chat (G9-007 / G9-008 / G9-013 / G9-014 / G9-016).
 * Follows all Owner Standing Rules:
 * - RTL Composer: "+" & model tier picker on RIGHT (start), mic & send on LEFT (end); send is always send (never stop).
 * - Transparent area around composer.
 * - Light grey user bubbles.
 * - No in-thread pulsing N / "ناجي عم يفكر" row; live work shows inside the bot icon in the header.
 * - No balance card or cost confirmation modal; no provider names; no prompt enhancement layer.
 */
@Composable
fun CreativeAiProChat(
    preview: Boolean,
    onClose: () -> Unit = {},
    onSwitchToStandard: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = IsDark
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    fun newSession(index: Int = 1): ProChatSession = ProChatSession(
        id = "session-${System.currentTimeMillis()}-${(1000..9999).random()}",
        title = if (index <= 1) {
            WebData.t(ctx, "creative.m290", if (Lang.en) "New Intelligent Chat" else "محادثة ذكية جديدة")
        } else {
            WebData.t(ctx, "creative.m303", if (Lang.en) "Intelligent Chat $index" else "محادثة ذكية $index").replace("{{p0}}", "$index")
        },
        messages = listOf(
            ProChatMessage(
                id = "init",
                role = "model",
                text = WebData.t(
                    ctx,
                    "creative.m302",
                    if (Lang.en) "Welcome to **Creative AI Pro**. How can I help you create today?" else "أهلاً فيك بجلسة **Creative AI Pro** الجديدة! كيف بقدر ساعدك بالإبداع اليوم؟",
                ),
            )
        ),
        proMode = "standard",
    )

    var sessions by remember {
        mutableStateOf(
            if (preview) listOf(
                ProChatSession(
                    id = "pv-1",
                    title = if (Lang.en) "Luxury Coffee Campaign" else "حملة قهوة مختصة",
                    proMode = "image",
                    messages = listOf(
                        ProChatMessage("u1", "user", if (Lang.en) "Give me 5 campaign concepts for a specialty coffee brand." else "اقترح لي 5 مفاهيم إعلانية مبتكرة لعلامة قهوة مختصة فاخرة."),
                        ProChatMessage(
                            id = "m1",
                            role = "model",
                            text = if (Lang.en) "Here are 5 distinct creative directions tailored for your brand:" else "هي 5 توجهات إبداعية مخصصة لعلامتك التجارية:",
                            thought = if (Lang.en) "Evaluating tactile minimalism, warm roast palette, and sculptural typography..." else "عم حلّل الهوية البصرية، الألوان الدافئة لحبات البن، وتوازن الخطوط العربية الفاخرة...",
                            conceptOptions = listOf(
                                JSONObject()
                                    .put("philosophyName", if (Lang.en) "Liquid Gold Ritual" else "طقس الذهب السائل")
                                    .put("artMovementUsed", "Neo-Minimalism")
                                    .put("synthesisPrincipleUsed", "Chiaroscuro Lighting")
                                    .put("whyItWorks", if (Lang.en) "High contrast amber pour highlights craft quality instantly." else "التباين العالي مع الإضاءة الكهرمانية بيبرز فخامة الحرفية فوراً.")
                                    .put("imagePromptDraft", "Specialty coffee pour chiaroscuro luxury minimal campaign"),
                                JSONObject()
                                    .put("philosophyName", if (Lang.en) "Architectural Roast" else "التحميص المعماري")
                                    .put("artMovementUsed", "Bauhaus")
                                    .put("synthesisPrincipleUsed", "Geometric Grid")
                                    .put("whyItWorks", if (Lang.en) "Clean geometry signals precision and modern taste." else "الهندسة النظيفة بتعكس الدقة والذوق العصري.")
                                    .put("imagePromptDraft", "Bauhaus geometric specialty coffee poster"),
                            ),
                        ),
                    ),
                )
            ) else emptyList()
        )
    }
    var currentSessionId by remember { mutableStateOf(if (preview) "pv-1" else "") }
    var gallery by remember { mutableStateOf<List<ProGalleryItem>>(emptyList()) }
    var storageLoaded by remember { mutableStateOf(preview) }

    var input by remember { mutableStateOf("") }
    var modelTier by remember { mutableStateOf("core") } // "lite" | "core" | "max"
    var thinkingLevel by remember { mutableStateOf("medium") } // "low" | "medium" | "high"
    var showModelMenu by remember { mutableStateOf(false) }
    var showAttachmentMenu by remember { mutableStateOf(false) }
    val attachments = remember { mutableStateListOf<ProAttachment>() }

    var isSidebarOpen by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var proPaywall by remember { mutableStateOf(false) }
    var editingSessionId by remember { mutableStateOf<String?>(null) }
    var editTitleInput by remember { mutableStateOf("") }
    val expandedThoughts = remember { mutableStateMapOf<String, Boolean>() }
    var isGalleryOpen by remember { mutableStateOf(false) }
    var modeNotification by remember { mutableStateOf<String?>(null) }
    var selectedImageModal by remember { mutableStateOf<Triple<String, String, String>?>(null) } // url, prompt, msgId
    var confirmClearAll by remember { mutableStateOf(false) }
    var clearingAll by remember { mutableStateOf(false) }

    // Live rotating placeholder every 4500ms (CREATIVE_AI_PHRASES)
    val phrases = if (Lang.en) CREATIVE_AI_PHRASES_EN else CREATIVE_AI_PHRASES_AR
    var phraseIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(preview) {
        if (preview) return@LaunchedEffect
        while (true) {
            delay(4500L)
            phraseIndex = (phraseIndex + 1) % phrases.size
        }
    }

    // Load local + Firestore sessions & gallery
    LaunchedEffect(Unit) {
        if (preview) return@LaunchedEffect
        var loaded = CreativeProStore.loadSessions(ctx)
        val uid = Backend.uid
        if (uid != null) {
            runCatching {
                val remote = Backend.fsGet("chats", "pro_$uid")
                val arr = remote.optJSONArray("sessions")
                if (arr != null && arr.length() > 0) {
                    val parsed = CreativeProStore.parseSessions(arr)
                    if (parsed.isNotEmpty() && loaded.isEmpty()) loaded = parsed
                }
            }
        }
        if (loaded.isEmpty()) loaded = listOf(newSession(1))
        sessions = loaded
        val savedId = CreativeProStore.loadCurrentId(ctx)
        currentSessionId = loaded.firstOrNull { it.id == savedId }?.id ?: loaded.first().id

        var g = CreativeProStore.loadGallery(ctx)
        if (uid != null) {
            runCatching {
                val remoteMedia = Backend.fsQuery("generated_media", mapOf("ownerId" to uid), limit = 60)
                val map = LinkedHashMap<String, ProGalleryItem>()
                g.forEach { map[it.url] = it }
                remoteMedia.forEach { d ->
                    val url = d.optString("mediaUrl").ifBlank { d.optString("url") }
                    if (url.isNotBlank() && !map.containsKey(url)) {
                        val t = if (d.optString("type") == "video" || d.optString("mediaType") == "video") "video" else "image"
                        map[url] = ProGalleryItem(
                            id = d.optString("_id", "rem-${map.size}"),
                            type = t,
                            url = url,
                            prompt = d.optString("prompt").ifBlank { d.optString("title") },
                            createdAt = d.optLong("createdAt", System.currentTimeMillis()),
                        )
                    }
                }
                g = map.values.toList()
            }
        }
        gallery = g
        storageLoaded = true
    }

    // Persist sessions & sync to Firestore
    LaunchedEffect(sessions, storageLoaded) {
        if (!storageLoaded || preview || sessions.isEmpty()) return@LaunchedEffect
        CreativeProStore.saveSessions(ctx, sessions)
        val uid = Backend.uid ?: return@LaunchedEffect
        runCatching {
            val payload = JSONObject()
                .put("ownerId", uid)
                .put("userId", uid)
                .put("type", "creativePro")
                .put("title", "Creative AI Pro")
                .put("sessions", CreativeProStore.serializeSessions(sessions))
                .put("updatedAt", System.currentTimeMillis())
            Backend.fsSet("chats", "pro_$uid", payload)
        }
    }
    LaunchedEffect(currentSessionId, storageLoaded) {
        if (storageLoaded && !preview && currentSessionId.isNotBlank()) {
            CreativeProStore.saveCurrentId(ctx, currentSessionId)
        }
    }
    LaunchedEffect(gallery, storageLoaded) {
        if (storageLoaded && !preview) {
            CreativeProStore.saveGallery(ctx, gallery)
        }
    }

    val activeSession = sessions.firstOrNull { it.id == currentSessionId } ?: sessions.firstOrNull() ?: newSession(1)
    val proMode = activeSession.proMode.ifBlank { "standard" }
    val listState = rememberLazyListState()

    LaunchedEffect(activeSession.messages.size) {
        if (activeSession.messages.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(activeSession.messages.lastIndex) }
        }
    }

    fun updateSession(id: String, transform: (ProChatSession) -> ProChatSession) {
        sessions = sessions.map { if (it.id == id) transform(it) else it }
    }

    fun setProMode(modeId: String) {
        updateSession(activeSession.id) { it.copy(proMode = modeId) }
        val spec = CREATIVE_PRO_MODES.firstOrNull { it.id == modeId }
        if (spec != null) {
            val label = if (Lang.en) spec.nameEn else spec.nameAr
            modeNotification = WebData.t(ctx, "creative.m304", if (Lang.en) "Activated: $label" else "تم تفعيل: $label بنجاح")
                .replace("{{p0}}", label)
            scope.launch {
                delay(2800L)
                modeNotification = null
            }
        }
        isSidebarOpen = false
    }

    fun addNewSession() {
        val s = newSession(sessions.size + 1)
        sessions = listOf(s) + sessions
        currentSessionId = s.id
        showAttachmentMenu = false
        isSidebarOpen = false
    }

    fun deleteSession(id: String) {
        if (sessions.size <= 1) {
            val s = newSession(1)
            sessions = listOf(s)
            currentSessionId = s.id
            return
        }
        val next = sessions.filterNot { it.id == id }
        sessions = next
        if (currentSessionId == id) currentSessionId = next.first().id
    }

    fun attachGeneratedForEdit(url: String, name: String, isImage: Boolean) {
        // Attach the generated media so the model actually receives it via `mediaUrls` ([3]).
        // Mirrors mergeEditAttachmentUrls: dedupe by URL, keep the cap by dropping the oldest.
        // previewUri carries the remote URL so Coil can render the tray thumbnail.
        if (url.isBlank() || attachments.any { it.dataUrl == url }) return
        while (attachments.size >= MAX_PRO_ATTACHMENTS) attachments.removeAt(0)
        attachments.add(
            ProAttachment(
                id = "att-${System.nanoTime()}",
                name = name,
                isImage = isImage,
                previewUri = if (isImage) runCatching { android.net.Uri.parse(url) }.getOrNull() else null,
                dataUrl = url,
            )
        )
    }

    fun addGalleryItem(type: String, url: String, promptText: String) {
        if (url.isBlank() || gallery.any { it.url == url }) return
        val item = ProGalleryItem("gallery-${System.currentTimeMillis()}", type, url, promptText)
        gallery = listOf(item) + gallery
        scope.launch {
            runCatching {
                val uid = Backend.uid ?: return@runCatching
                val docId = Backend.fsCreate(
                    "generated_media",
                    JSONObject()
                        .put("ownerId", uid)
                        .put("userId", uid)
                        .put("type", type)
                        .put("mediaType", type)
                        .put("mediaUrl", url)
                        .put("prompt", promptText)
                        .put("title", if (type == "video") "Creative AI Pro Video" else "Creative AI Pro Image")
                        .put("studio", "creative_pro")
                        .put("createdAt", System.currentTimeMillis()),
                )
                // Swap the local id for the server doc id so delete can target it ([5]).
                // If the item was already removed locally, the map is a harmless no-op.
                if (docId.isNotBlank()) {
                    gallery = gallery.map { if (it.id == item.id) it.copy(id = docId) else it }
                }
            }
        }
    }

    fun deleteGalleryItem(id: String) {
        // Optimistic delete with rollback ([5]). The gallery merges local SharedPreferences
        // with the server `generated_media` collection, so a local-only removal would resurrect
        // on next load: also delete the server doc when this item has one.
        val target = gallery.firstOrNull { it.id == id } ?: return
        gallery = gallery.filterNot { it.id == id }
        if (!isServerGalleryId(target.id)) return // Local-only item: nothing on the server.
        scope.launch {
            runCatching { Backend.fsDelete("generated_media", id) }
                .onFailure { e ->
                    if (gallery.none { it.id == id }) gallery = listOf(target) + gallery
                    val msg = humanError(e)
                    modeNotification = msg
                    delay(2800L)
                    if (modeNotification == msg) modeNotification = null
                }
        }
    }

    fun handleGenerateMedia(
        mediaPrompt: String,
        type: String, // "image" | "video"
        messageId: String,
        aspectRatio: String = "16:9",
        selectedConceptPrompt: String? = null,
        durationSeconds: Int? = null,
        baseImages: List<String> = emptyList(),
    ) {
        val sessId = activeSession.id
        scope.launch {
            runCatching {
                // Auth travels via the Authorization Bearer header in Backend.raw; no client-side flag ([2]).
                val body = JSONObject()
                    .put("prompt", mediaPrompt)
                    .put("mode", if (type == "video") "video_ad" else "social_media")
                    .put("resultType", type)
                    .put("dimension", aspectRatio)
                    .put("complexity", "high")
                    .put("isCreativeAiProUI", true)
                    .put("chatId", sessId)
                applyCreativeActivationCode(body, loadVerifiedCreativeActivationCode(ctx))
                if (baseImages.isNotEmpty()) body.put("baseImage", baseImages.first())
                if (baseImages.size > 1) body.put("productImages", JSONArray(baseImages))
                selectedConceptPrompt?.let { body.put("selectedConceptPrompt", it) }
                if (type == "video") body.put("videoDuration", "${durationSeconds ?: 5}s")

                val data = Backend.call("/api/generate", body)
                if (data.optString("type") == "concepts") {
                    val ca = data.optJSONArray("concepts")
                    val list = if (ca != null) (0 until ca.length()).mapNotNull { ca.optJSONObject(it) } else emptyList()
                    updateSession(sessId) { s ->
                        s.copy(messages = s.messages.map { m ->
                            if (m.id == messageId) m.copy(isGeneratingImage = false, conceptOptions = list) else m
                        })
                    }
                    return@launch
                }
                if (data.optBoolean("needsClarification") && data.optString("message").isNotBlank()) {
                    updateSession(sessId) { s ->
                        s.copy(messages = s.messages.map { m ->
                            if (m.id == messageId) m.copy(isGeneratingImage = false, isGeneratingVideo = false, text = data.optString("message")) else m
                        })
                    }
                    return@launch
                }
                if (type == "image") {
                    val imgUrl = data.optString("imageUrl")
                        .ifBlank { data.optString("url") }
                        .ifBlank { data.optJSONArray("designs")?.optString(0).orEmpty() }
                    if (imgUrl.isNotBlank()) addGalleryItem("image", imgUrl, mediaPrompt)
                    updateSession(sessId) { s ->
                        s.copy(messages = s.messages.map { m ->
                            if (m.id == messageId) m.copy(
                                isGeneratingImage = false,
                                generatedImageUrl = imgUrl.ifBlank { null },
                            ) else m
                        })
                    }
                } else {
                    val op = data.optString("operationName")
                    val directUrl = data.optString("videoUrl").ifBlank { data.optString("url") }
                    when (classifyVideoResponse(op, directUrl)) {
                        ProVideoOutcome.POLL -> {
                        updateSession(sessId) { s ->
                            s.copy(messages = s.messages.map { m ->
                                if (m.id == messageId) m.copy(
                                    isGeneratingVideo = true,
                                    videoStatus = "processing",
                                    videoProgress = 0,
                                    text = WebData.t(ctx, "creative.m299", if (Lang.en) "Video is processing..." else "الفيديو قيد المعالجة (ممكن ياخد كم دقيقة)..."),
                                ) else m
                            })
                        }
                        val pollRes = pollCreativelyVideo(
                            ctx = ctx,
                            operationName = op,
                            onProgress = { pct ->
                                updateSession(sessId) { s ->
                                    s.copy(messages = s.messages.map { m ->
                                        if (m.id == messageId) m.copy(videoProgress = pct) else m
                                    })
                                }
                            },
                        )
                        if (pollRes.url != null) {
                            addGalleryItem("video", pollRes.url, mediaPrompt)
                            updateSession(sessId) { s ->
                                s.copy(messages = s.messages.map { m ->
                                    if (m.id == messageId) m.copy(
                                        isGeneratingVideo = false,
                                        videoStatus = "ready",
                                        videoProgress = 100,
                                        generatedVideoUrl = pollRes.url,
                                        text = WebData.t(ctx, "creative.m297", if (Lang.en) "Video generated successfully!" else "تم إنشاء الفيديو بنجاح!"),
                                    ) else m
                                })
                            }
                        } else {
                            updateSession(sessId) { s ->
                                s.copy(messages = s.messages.map { m ->
                                    if (m.id == messageId) m.copy(
                                        isGeneratingVideo = false,
                                        videoStatus = "failed",
                                        text = pollRes.error ?: WebData.t(ctx, "creative.m296", if (Lang.en) "Failed to generate video." else "فشل إنشاء الفيديو."),
                                    ) else m
                                })
                            }
                        }
                        }
                        ProVideoOutcome.DIRECT -> {
                            addGalleryItem("video", directUrl, mediaPrompt)
                            updateSession(sessId) { s ->
                                s.copy(messages = s.messages.map { m ->
                                    if (m.id == messageId) m.copy(
                                        isGeneratingVideo = false,
                                        videoStatus = "ready",
                                        generatedVideoUrl = directUrl,
                                    ) else m
                                })
                            }
                        }
                        ProVideoOutcome.FAILED -> {
                            // Neither operationName nor a direct URL came back: fail loudly instead of
                            // leaving the message stuck on "processing" forever ([4]).
                            updateSession(sessId) { s ->
                                s.copy(messages = s.messages.map { m ->
                                    if (m.id == messageId) m.copy(
                                        isGeneratingVideo = false,
                                        videoStatus = "failed",
                                        text = WebData.t(ctx, "creative.m296", if (Lang.en) "Failed to generate video." else "فشل إنشاء الفيديو."),
                                    ) else m
                                })
                            }
                        }
                    }
                }
            }.onFailure { e ->
                updateSession(sessId) { s ->
                    s.copy(messages = s.messages.map { m ->
                        if (m.id == messageId) m.copy(
                            isGeneratingImage = false,
                            isGeneratingVideo = false,
                            videoStatus = if (type == "video") "failed" else m.videoStatus,
                            text = humanError(e),
                        ) else m
                    })
                }
            }
        }
    }

    fun handleSend(customText: String? = null) {
        val textToSend = (customText ?: input)
        if (textToSend.isBlank() && attachments.isEmpty()) return
        if (isLoading) return

        val mediaUrls = attachments.map { it.dataUrl }.filter { it.isNotBlank() }
        val previewThumb = attachments.firstOrNull { it.isImage }?.dataUrl
        val displayMsg = if (attachments.isNotEmpty()) {
            "$textToSend\n\n[${attachments.size} ${if (Lang.en) "attached" else "مرفق"}]".trim()
        } else textToSend

        val sessId = activeSession.id
        val userMsgId = "msg-${System.currentTimeMillis()}"
        val aiMsgId = "msg-${System.currentTimeMillis() + 1}"
        val historySlice = activeSession.messages.takeLast(6)

        updateSession(sessId) { s ->
            val nextTitle = if (s.messages.size <= 1 && textToSend.isNotBlank()) textToSend.trim().take(36) else s.title
            s.copy(
                title = nextTitle,
                messages = s.messages + ProChatMessage(
                    id = userMsgId,
                    role = "user",
                    text = displayMsg,
                    attachedImagePreview = previewThumb,
                ),
            )
        }
        input = ""
        attachments.clear()
        showAttachmentMenu = false
        selectedImageModal = null
        isLoading = true

        scope.launch {
            runCatching {
                val historyJson = JSONArray().apply {
                    historySlice.forEach { m ->
                        put(JSONObject().put("id", m.id).put("role", m.role).put("text", m.text))
                    }
                }
                val reqBody = JSONObject()
                    .put("message", textToSend) // Standing rule: send user text as typed (no prompt enhancement)
                    .put("proMode", proMode)
                    .put("najeTier", if (modelTier == "max") "pro" else modelTier)
                    .put("thinkingLevel", thinkingLevel)
                    .put("lang", if (Lang.en) "en" else "ar")
                    .put("history", historyJson)
                    .put("media", JSONArray(mediaUrls))
                applyCreativeActivationCode(reqBody, loadVerifiedCreativeActivationCode(ctx))

                val data = Backend.call("/api/creative-pro-chat", reqBody)
                val fn = data.optJSONObject("functionCall")
                val fnName = fn?.optString("name").orEmpty()
                val fnArgs = fn?.optJSONObject("args")
                val conceptsArr = data.optJSONArray("conceptOptions")
                val conceptsList = if (conceptsArr != null) {
                    (0 until conceptsArr.length()).mapNotNull { conceptsArr.optJSONObject(it) }
                } else emptyList()

                val aiMsg = ProChatMessage(
                    id = aiMsgId,
                    role = "model",
                    text = data.optString("text").ifBlank {
                        data.optString("error").ifBlank { WebData.t(ctx, "creative.m300", if (Lang.en) "An error occurred" else "صار شي غلط") }
                    },
                    thought = data.optString("thought").takeIf { it.isNotBlank() },
                    conceptOptions = conceptsList,
                    isGeneratingImage = fnName == "generate_image",
                    isGeneratingVideo = fnName == "generate_video",
                    isFresh = true,
                )
                updateSession(sessId) { s -> s.copy(messages = s.messages + aiMsg) }

                if (fnName == "generate_image" && fnArgs != null) {
                    val p = fnArgs.optString("prompt")
                    handleGenerateMedia(
                        mediaPrompt = p,
                        type = "image",
                        messageId = aiMsgId,
                        aspectRatio = fnArgs.optString("aspectRatio", "1:1").ifBlank { "1:1" },
                        selectedConceptPrompt = if (fnArgs.optBoolean("is_concept_selection")) p else null,
                        baseImages = mediaUrls,
                    )
                } else if (fnName == "generate_video" && fnArgs != null) {
                    handleGenerateMedia(
                        mediaPrompt = fnArgs.optString("prompt"),
                        type = "video",
                        messageId = aiMsgId,
                        aspectRatio = fnArgs.optString("aspectRatio", "16:9").ifBlank { "16:9" },
                        durationSeconds = fnArgs.optInt("durationSeconds", 5),
                        baseImages = mediaUrls,
                    )
                }
            }.onFailure { e ->
                if ((e as? ApiError)?.code == 402 || e.message?.contains("feature_locked") == true) proPaywall = true
                val errMsg = ProChatMessage(
                    id = aiMsgId,
                    role = "model",
                    text = humanError(e),
                    isFresh = false,
                )
                updateSession(sessId) { s -> s.copy(messages = s.messages + errMsg) }
            }
            isLoading = false
        }
    }

    // Pickers: images, files, camera photo, voice mic
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        // OWNER-EDITS-1206 #41: Photos opens the system photo picker (gallery), not the file browser.
        // Clamp to remaining room: take() throws on a negative count ([1]).
        uris.take(attachmentRoom(attachments.size)).forEach { u ->
            runCatching {
                val enc = encodeImage(ctx, u)
                val nm = "photo_${attachments.size + 1}.jpg"
                attachments.add(ProAttachment("att-${System.nanoTime()}", nm, true, u, "data:image/jpeg;base64,$enc"))
            }
        }
        showAttachmentMenu = false
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        // Clamp to remaining room: take() throws on a negative count ([1]).
        uris.take(attachmentRoom(attachments.size)).forEach { u ->
            runCatching {
                val mime = ctx.contentResolver.getType(u) ?: "application/octet-stream"
                val isImg = mime.startsWith("image/")
                val name = runCatching {
                    ctx.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }
                }.getOrNull()?.takeIf { !it.isNullOrBlank() } ?: "file_${attachments.size + 1}"
                val dataUrl = if (isImg) {
                    "data:image/jpeg;base64,${encodeImage(ctx, u)}"
                } else {
                    val bytes = ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } ?: ByteArray(0)
                    val b64 = android.util.Base64.encodeToString(bytes.take(2 * 1024 * 1024).toByteArray(), android.util.Base64.NO_WRAP)
                    "data:$mime;base64,$b64"
                }
                attachments.add(ProAttachment("att-${System.nanoTime()}", name, isImg, if (isImg) u else null, dataUrl))
            }
        }
        showAttachmentMenu = false
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        // Enforce the same cap as the pickers: never grow past MAX_PRO_ATTACHMENTS ([1]).
        if (bmp != null && canAddAttachment(attachments.size)) {
            runCatching {
                val out = java.io.ByteArrayOutputStream()
                bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
                val b64 = android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
                attachments.add(
                    ProAttachment(
                        id = "cam-${System.nanoTime()}",
                        name = "camera_${System.currentTimeMillis()}.jpg",
                        isImage = true,
                        previewUri = null,
                        dataUrl = "data:image/jpeg;base64,$b64",
                    )
                )
            }
        }
        showAttachmentMenu = false
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                input = if (input.isBlank()) spoken else "$input $spoken"
            }
        }
    }

    val bgColor = if (dark) Color(0xFF070709) else Color.White
    val headerBg = if (dark) Color(0xF2070709) else Color(0xF2FFFFFF)
    val borderSubtle = if (dark) Color.White.copy(alpha = 0.10f) else Color(0xFFE4E4E7)

    Box(Modifier.fillMaxSize().background(bgColor)) {
        // Subtle amber top ambient light (matching CreativeAiProChat.tsx)
        Box(
            Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFF59E0B).copy(alpha = if (dark) 0.14f else 0.05f),
                            Color.Transparent,
                        )
                    )
                )
        )

        Column(Modifier.fillMaxSize()) {
            // Header bar with live work inside the bot icon (Owner Standing Rule)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        onClick = { isSidebarOpen = !isSidebarOpen },
                        shape = RoundedCornerShape(12.dp),
                        color = if (dark) Color.White.copy(alpha = 0.06f) else Color(0xFFF4F4F5),
                        border = BorderStroke(1.dp, borderSubtle),
                    ) {
                        Icon(
                            Icons.Outlined.Menu,
                            contentDescription = WebData.t(ctx, "creative.m275", if (Lang.en) "Open Sidebar" else "فتح المحادثات"),
                            modifier = Modifier.padding(8.dp).size(18.dp),
                            tint = if (dark) Color(0xFFE4E4E7) else Color(0xFF3F3F46),
                        )
                    }

                    // Live work indicator inside header bot icon (no in-thread pulsing N row!)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isLoading) Color(0x26F59E0B) else if (dark) Color.White.copy(alpha = 0.06f) else Color(0xFFF4F4F5))
                            .border(1.dp, if (isLoading) Color(0xFFF59E0B) else borderSubtle, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        BotAvatar(
                            shape = 0,
                            color = Color(0xFFF59E0B),
                            size = 24.dp,
                            state = if (isLoading) "thinking" else "idle",
                            animate = isLoading && !preview,
                        )
                    }

                    // Switcher [عادي | برو]
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (dark) Color.White.copy(alpha = 0.05f) else Color(0xFFF4F4F5),
                        border = BorderStroke(1.dp, borderSubtle),
                    ) {
                        Row(Modifier.padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (onSwitchToStandard != null) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { onSwitchToStandard() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(13.dp), tint = Color(0xFFA855F7))
                                    Text(
                                        if (Lang.en) "Standard" else "عادي",
                                        color = if (dark) Color(0xFFA1A1AA) else Color(0xFF52525B),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color(0xFFF59E0B))
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(Icons.Outlined.Bolt, null, Modifier.size(13.dp), tint = Color(0xFF09090B))
                                Text(
                                    if (Lang.en) "Pro" else "برو",
                                    color = Color(0xFF09090B),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                )
                            }
                        }
                    }
                }

                // End actions: History Gallery + Close
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        onClick = { isGalleryOpen = true },
                        shape = RoundedCornerShape(12.dp),
                        color = if (dark) Color.White.copy(alpha = 0.06f) else Color(0xFFF4F4F5),
                        border = BorderStroke(1.dp, borderSubtle),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Outlined.History, null, Modifier.size(16.dp), tint = Color(0xFFF59E0B))
                            if (gallery.isNotEmpty()) {
                                Text(
                                    "${gallery.size}",
                                    color = if (dark) Color(0xFFFBBF24) else Color(0xFFB45309),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onClose,
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x1AEF4444),
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = WebData.t(ctx, "creative.m270", if (Lang.en) "Exit Pro" else "خروج"),
                            modifier = Modifier.padding(7.dp).size(17.dp),
                            tint = Color(0xFFEF4444),
                        )
                    }
                }
            }
            HorizontalDivider(color = borderSubtle)

            // Main chat content + transparent floating bottom dock
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val isEmptyWelcome = activeSession.messages.size == 1 && activeSession.messages.first().id == "init"

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 185.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (isEmptyWelcome) {
                        item(key = "welcome") {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Text(
                                    text = WebData.t(ctx, "creative.m268", if (Lang.en) "What shall we create today?" else "شو بدنا نُبدع اليوم؟"),
                                    color = Ink,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Black,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = WebData.t(ctx, "creative.m267", if (Lang.en) "Start chatting now by describing what you want below..." else "ابدأ المحادثة واكتب شو ببالك تحت..."),
                                    color = Muted,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                )
                                val starters = listOf(
                                    Triple("image", if (Lang.en) "5 Divergent Visual Concepts" else "5 مفاهيم تصميم بصري", if (Lang.en) "Generate 5 distinct visual campaign concepts for a specialty coffee brand." else "اقترح لي 5 مفاهيم إعلانية مبتكرة لعلامة قهوة مختصة فاخرة وصمّم الأبرز."),
                                    Triple("thinking", if (Lang.en) "Deep Strategic Thinking" else "تفكير تحليلي واستراتيجي", if (Lang.en) "Analyze a digital product launch strategy step by step including key risks." else "حلّل لي استراتيجية إطلاق منتج رقمي جديد خطوة بخطوة مع أبرز المخاطر."),
                                    Triple("search", if (Lang.en) "Live Grounded Web Search" else "بحث ويب حي وموثّق", if (Lang.en) "Search the latest visual identity and brand design trends with key takeaways." else "ابحث عن أحدث اتجاهات التصميم والهوية البصرية لهالسنة مع الخلاصة."),
                                    Triple("video", if (Lang.en) "Cinematic Video Concept" else "مشهد فيديو سينمائي", if (Lang.en) "Create a 6-second cinematic product ad video for a modern smartwatch." else "صمّم مشهد سينمائي احترافي مدته 6 ثواني لإعلان ساعة ذكية."),
                                )
                                starters.chunked(2).forEach { pair ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        pair.forEach { (mId, title, promptStr) ->
                                            Surface(
                                                onClick = {
                                                    setProMode(mId)
                                                    input = promptStr
                                                },
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(16.dp),
                                                color = if (dark) Color(0xBF18181B) else Color.White,
                                                border = BorderStroke(1.dp, borderSubtle),
                                            ) {
                                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(title, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(promptStr, color = Muted, fontSize = 11.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        itemsIndexed(activeSession.messages, key = { idx, m -> "${m.id}-$idx" }) { idx, msg ->
                            val isUser = msg.role == "user"
                            val isLastModel = !isUser && idx == activeSession.messages.lastIndex
                            val thoughtExpanded = expandedThoughts[msg.id] ?: false

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                            ) {
                                // Standing Rule: User bubble light grey (NOT amber!)
                                val bubbleBg = if (isUser) {
                                    if (dark) Color(0xFF27272A) else Color(0xFFF3F4F6)
                                } else {
                                    if (dark) Color(0xF218181B) else Color.White
                                }
                                val bubbleBorder = if (isUser) {
                                    if (dark) Color(0xFF3F3F46) else Color(0xFFE4E4E7)
                                } else borderSubtle

                                Surface(
                                    modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth(if (isUser) 0.84f else 0.94f),
                                    shape = RoundedCornerShape(
                                        topStart = 22.dp,
                                        topEnd = 22.dp,
                                        bottomStart = if (isUser) 22.dp else 6.dp,
                                        bottomEnd = if (isUser) 6.dp else 22.dp,
                                    ),
                                    color = bubbleBg,
                                    border = BorderStroke(1.dp, bubbleBorder),
                                    shadowElevation = if (dark) 0.dp else 2.dp,
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (isUser && !msg.attachedImagePreview.isNullOrBlank()) {
                                            val previewBytes = remember(msg.attachedImagePreview) {
                                                runCatching {
                                                    if (msg.attachedImagePreview.startsWith("data:")) {
                                                        android.util.Base64.decode(msg.attachedImagePreview.substringAfter(","), 0)
                                                    } else msg.attachedImagePreview
                                                }.getOrNull()
                                            }
                                            AsyncImage(
                                                model = previewBytes,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(max = 180.dp)
                                                    .clip(RoundedCornerShape(12.dp)),
                                                contentScale = ContentScale.Crop,
                                            )
                                        }

                                        if (!isUser) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Icon(Icons.Outlined.SmartToy, null, Modifier.size(15.dp), tint = if (dark) Color(0xFFFBBF24) else Color(0xFFB45309))
                                                    Text(
                                                        WebData.t(ctx, "creative.m266", if (Lang.en) "INTELLIGENT PRO" else "مساعد PRO الذكي"),
                                                        color = if (dark) Color(0xFFFCD34D) else Color(0xFF18181B),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                    )
                                                }
                                                val modeSpec = CREATIVE_PRO_MODES.firstOrNull { it.id == proMode }
                                                if (proMode != "standard" && modeSpec != null) {
                                                    Text(
                                                        if (Lang.en) modeSpec.nameEn else modeSpec.nameAr,
                                                        color = Muted,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Medium,
                                                    )
                                                }
                                            }
                                            HorizontalDivider(color = borderSubtle.copy(alpha = 0.6f))
                                        }

                                        // Thought Accordion (Brain icon)
                                        if (!isUser && !msg.thought.isNullOrBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (dark) Color(0x9918181B) else Color(0xFFF4F4F5),
                                                border = BorderStroke(1.dp, borderSubtle),
                                            ) {
                                                Column(Modifier.animateContentSize()) {
                                                    Row(
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .clickable { expandedThoughts[msg.id] = !thoughtExpanded }
                                                            .padding(horizontal = 10.dp, vertical = 9.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                    ) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            Icon(Icons.Outlined.Psychology, null, Modifier.size(15.dp), tint = Ink)
                                                            Text(
                                                                WebData.t(ctx, "creative.m261", if (Lang.en) "Detailed Logic & Thinking Process" else "عملية التفكير والتحليل المنطقي المتكاملة"),
                                                                color = Ink,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                            )
                                                        }
                                                        Icon(
                                                            if (thoughtExpanded) Icons.Outlined.Close else Icons.Outlined.Add,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(14.dp),
                                                            tint = Muted,
                                                        )
                                                    }
                                                    AnimatedVisibility(
                                                        visible = thoughtExpanded,
                                                        enter = expandVertically() + fadeIn(),
                                                        exit = shrinkVertically() + fadeOut(),
                                                    ) {
                                                        Column {
                                                            HorizontalDivider(color = borderSubtle)
                                                            Box(Modifier.padding(12.dp)) {
                                                                RichText(msg.thought)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // Main text (SequentialText for fresh last model reply, RichText otherwise)
                                        if (msg.text.isNotBlank()) {
                                            if (isUser) {
                                                Text(msg.text, color = Ink, fontSize = 14.sp, lineHeight = 21.sp)
                                            } else if (isLastModel && msg.isFresh && !preview) {
                                                SequentialText(text = msg.text, animate = true)
                                            } else {
                                                RichText(msg.text)
                                            }
                                        }

                                        // Image generation placeholder
                                        if (msg.isGeneratingImage) {
                                            InkPlaceholder("image", 1f)
                                        }

                                        // Video processing progress bar (G9-024)
                                        if (msg.isGeneratingVideo && msg.videoStatus == "processing") {
                                            VideoProcessingBar(progress = msg.videoProgress)
                                        }

                                        // Concept Options 5-card grid (G9-013)
                                        if (msg.generatedImageUrl == null && msg.conceptOptions.isNotEmpty()) {
                                            CreativeConceptsGrid(
                                                concepts = msg.conceptOptions,
                                                busy = msg.isGeneratingImage,
                                                onSelect = { draftPrompt ->
                                                    updateSession(activeSession.id) { s ->
                                                        s.copy(messages = s.messages.map { m ->
                                                            if (m.id == msg.id) m.copy(isGeneratingImage = true) else m
                                                        })
                                                    }
                                                    handleGenerateMedia(
                                                        mediaPrompt = draftPrompt,
                                                        type = "image",
                                                        messageId = msg.id,
                                                        aspectRatio = "1:1",
                                                        selectedConceptPrompt = draftPrompt,
                                                    )
                                                },
                                            )
                                        }

                                        // Generated Image card -> opens modal with Download / Edit / Redesign
                                        msg.generatedImageUrl?.let { imgUrl ->
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .border(1.dp, borderSubtle, RoundedCornerShape(14.dp))
                                                    .clickable { selectedImageModal = Triple(imgUrl, msg.text, msg.id) }
                                            ) {
                                                AsyncImage(
                                                    model = ImageRequest.Builder(ctx).data(imgUrl).crossfade(true).build(),
                                                    contentDescription = null,
                                                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                                                    contentScale = ContentScale.Crop,
                                                )
                                                Surface(
                                                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = Color.Black.copy(alpha = 0.65f),
                                                ) {
                                                    Text(
                                                        WebData.t(ctx, "creative.m259", if (Lang.en) "View Options" else "عرض الخيارات"),
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                        color = Color.White,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                            }
                                        }

                                        // Generated Video card with download & edit buttons
                                        msg.generatedVideoUrl?.let { vidUrl ->
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                MediaItem(vidUrl)
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    OutlinedButton(
                                                        onClick = { downloadDesign(ctx, vidUrl, isVideo = true) },
                                                        shape = RoundedCornerShape(10.dp),
                                                    ) {
                                                        Icon(Icons.Outlined.Download, null, Modifier.size(15.dp))
                                                        Spacer(Modifier.width(5.dp))
                                                        Text(WebData.t(ctx, "common.download", if (Lang.en) "Download" else "تنزيل"), fontSize = 12.sp)
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            attachGeneratedForEdit(vidUrl, "edit-video.mp4", false)
                                                            input = if (Lang.en) {
                                                                "I want to edit this video. Please follow my instructions carefully: "
                                                            } else {
                                                                "بدي عدّل هاد الفيديو. التزم بتعليماتي بدون ما تغيّر باقي التفاصيل: "
                                                            }
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                    ) {
                                                        Icon(Icons.Outlined.Edit, null, Modifier.size(15.dp))
                                                        Spacer(Modifier.width(5.dp))
                                                        Text(WebData.t(ctx, "creative.m237", if (Lang.en) "Edit Design" else "تعديل التصميم"), fontSize = 12.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating Transparent Bottom Dock (Owner Standing Rule: transparent area around composer)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Transparent)
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Floating Attachment Menu Popup (Photos / Camera / Files)
                    AnimatedVisibility(
                        visible = showAttachmentMenu,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = if (dark) Color(0xFF0D0D0D) else Color.White,
                            border = BorderStroke(1.dp, borderSubtle),
                            shadowElevation = 12.dp,
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        WebData.t(ctx, "creative.m255", if (Lang.en) "ATTACH PRO CONTENT" else "إرفاق محتوى أو وسائط"),
                                        color = if (dark) Color(0xFFFBBF24) else Ink,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    IconButton(onClick = { showAttachmentMenu = false }, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Outlined.Close, null, Modifier.size(15.dp), tint = Muted)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        Triple(Icons.Outlined.Image, WebData.t(ctx, "creative.m254", if (Lang.en) "Photos" else "الصور")) { imagePicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                        Triple(Icons.Outlined.PhotoCamera, WebData.t(ctx, "creative.m253", if (Lang.en) "Camera" else "الكاميرا")) { cameraLauncher.launch(null) },
                                        Triple(Icons.Outlined.AttachFile, WebData.t(ctx, "creative.m252", if (Lang.en) "Files" else "الملفات")) { filePicker.launch(arrayOf("*/*")) },
                                    ).forEach { (ic, lbl, act) ->
                                        Surface(
                                            onClick = act,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (dark) Color.White.copy(alpha = 0.05f) else Color(0xFFF4F4F5),
                                            border = BorderStroke(1.dp, borderSubtle),
                                        ) {
                                            Column(
                                                Modifier.padding(vertical = 12.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(ic, null, Modifier.size(20.dp), tint = Ink)
                                                Text(lbl, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 6-Mode Horizontal Scrollable Pills (G9-008)
                    CreativeProModePills(activeMode = proMode, onSelect = ::setProMode)

                    // Composer Card (light glass + attached soft shadow; transparent outer dock)
                    val inputScroll = rememberScrollState()
                    LaunchedEffect(input.length, input.count { it == '\n' }) {
                        if (input.contains('\n')) {
                            kotlinx.coroutines.yield()
                            inputScroll.scrollTo(inputScroll.maxValue)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .najeComposerGlass(radius = 24.dp),
                    ) {
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            // Attachment preview tray
                            if (attachments.isNotEmpty()) {
                                LazyRow(
                                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(attachments, key = { it.id }) { att ->
                                        Box {
                                            if (att.isImage) {
                                                val imgData = remember(att.dataUrl, att.previewUri) {
                                                    att.previewUri ?: runCatching {
                                                        android.util.Base64.decode(att.dataUrl.substringAfter(","), 0)
                                                    }.getOrNull()
                                                }
                                                AsyncImage(
                                                    model = imgData,
                                                    contentDescription = att.name,
                                                    modifier = Modifier
                                                        .size(56.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .border(1.dp, borderSubtle, RoundedCornerShape(10.dp)),
                                                    contentScale = ContentScale.Crop,
                                                )
                                            } else {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (dark) Color(0xFF1F2433) else Color.White,
                                                    border = BorderStroke(1.dp, borderSubtle),
                                                ) {
                                                    Row(
                                                        Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                    ) {
                                                        Icon(Icons.Outlined.Description, null, Modifier.size(16.dp), tint = Muted)
                                                        Text(att.name.take(16), color = Ink, fontSize = 11.sp, maxLines = 1)
                                                    }
                                                }
                                            }
                                            Box(
                                                Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.Black.copy(alpha = 0.75f))
                                                    .clickable { attachments.remove(att) },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(Icons.Outlined.Close, null, Modifier.size(11.dp), tint = Color.White)
                                            }
                                        }
                                    }
                                }
                            }

                            // Text input with live rotating CREATIVE_AI_PHRASES placeholder
                            val modeFallbackPh = when (proMode) {
                                "thinking" -> WebData.t(ctx, "creative.m249")
                                "search" -> WebData.t(ctx, "creative.m248")
                                "image" -> WebData.t(ctx, "creative.m247")
                                "study" -> WebData.t(ctx, "creative.m246")
                                else -> WebData.t(ctx, "creative.m245")
                            }
                            val livePlaceholder = phrases[phraseIndex % phrases.size].ifBlank { modeFallbackPh }

                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 42.dp, max = 148.dp)
                                    .verticalScroll(inputScroll)
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                contentAlignment = Alignment.TopStart,
                            ) {
                                if (input.isEmpty()) {
                                    Text(
                                        text = livePlaceholder,
                                        color = Muted,
                                        fontSize = 14.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = input,
                                    onValueChange = { input = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    textStyle = TextStyle(color = Ink, fontSize = 14.sp, lineHeight = 20.sp),
                                    cursorBrush = SolidColor(Color(0xFFF59E0B)),
                                    maxLines = Int.MAX_VALUE,
                                )
                            }

                            // Composer bottom row — OWNER STANDING RULE:
                            // In RTL: START (RIGHT) = "+" & model picker, END (LEFT) = mic & send (send is ALWAYS send, never stop!)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                // RIGHT in RTL: "+" attachment button + Model Tier Picker
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Surface(
                                        onClick = { showAttachmentMenu = !showAttachmentMenu },
                                        shape = CircleShape,
                                        color = if (showAttachmentMenu) Color(0x33F59E0B) else Color.Transparent,
                                    ) {
                                        Icon(
                                            Icons.Outlined.Add,
                                            contentDescription = WebData.t(ctx, "creative.m244", if (Lang.en) "Attach" else "إرفاق"),
                                            modifier = Modifier.padding(8.dp).size(20.dp),
                                            tint = if (showAttachmentMenu) Color(0xFFF59E0B) else Ink,
                                        )
                                    }

                                    // Model tier selector (Naje Lite / Naje Core / Naje Max — no provider names)
                                    Box {
                                        val tierLabel = when (modelTier) {
                                            "lite" -> "Naje Lite"
                                            "max" -> "Naje Max"
                                            else -> "Naje Core"
                                        }
                                        Surface(
                                            onClick = { showModelMenu = true },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (dark) Color.White.copy(alpha = 0.06f) else Color.White,
                                            border = BorderStroke(1.dp, borderSubtle),
                                        ) {
                                            Row(
                                                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(tierLabel, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                Icon(Icons.Outlined.ExpandMore, null, Modifier.size(14.dp), tint = Muted)
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = showModelMenu,
                                            onDismissRequest = { showModelMenu = false },
                                        ) {
                                            listOf(
                                                Triple("lite", "Naje Lite", if (Lang.en) "Fast everyday responses" else "سريع للمهام اليومية"),
                                                Triple("core", "Naje Core", if (Lang.en) "Balanced intelligence" else "توازن مثالي بالذكاء"),
                                                Triple("max", "Naje Max", if (Lang.en) "Maximum creative depth" else "أقصى عمق وإبداع"),
                                            ).forEach { (id, name, sub) ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Column {
                                                            Text(name, fontWeight = if (modelTier == id) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp)
                                                            Text(sub, color = Muted, fontSize = 11.sp)
                                                        }
                                                    },
                                                    trailingIcon = {
                                                        if (modelTier == id) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = Color(0xFFF59E0B))
                                                    },
                                                    onClick = { modelTier = id; showModelMenu = false },
                                                )
                                            }
                                            HorizontalDivider()
                                            listOf("low" to (if (Lang.en) "Thinking: Low" else "تفكير: خفيف"), "medium" to (if (Lang.en) "Thinking: Medium" else "تفكير: متوسط"), "high" to (if (Lang.en) "Thinking: Deep" else "تفكير: عميق")).forEach { (lvl, lbl) ->
                                                DropdownMenuItem(
                                                    text = { Text(lbl, fontSize = 12.sp) },
                                                    trailingIcon = {
                                                        if (thinkingLevel == lvl) Icon(Icons.Outlined.Check, null, Modifier.size(15.dp), tint = Color(0xFFF59E0B))
                                                    },
                                                    onClick = { thinkingLevel = lvl; showModelMenu = false },
                                                )
                                            }
                                        }
                                    }
                                }

                                // LEFT in RTL: Mic + Send (ALWAYS Send, never Stop!)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Surface(
                                        onClick = {
                                            runCatching {
                                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.en) "en-US" else "ar-JO")
                                                }
                                                micLauncher.launch(intent)
                                            }
                                        },
                                        shape = CircleShape,
                                        color = Color.Transparent,
                                    ) {
                                        Icon(
                                            Icons.Outlined.Mic,
                                            contentDescription = if (Lang.en) "Voice input" else "إدخال صوتي",
                                            modifier = Modifier.padding(8.dp).size(20.dp),
                                            tint = Muted,
                                        )
                                    }

                                    val canSend = !isLoading && (input.isNotBlank() || attachments.isNotEmpty())
                                    Surface(
                                        onClick = { if (canSend) handleSend() },
                                        shape = CircleShape,
                                        color = (if (dark) Color(0xFFF59E0B) else Color(0xFF18181B)).copy(alpha = if (canSend) 1f else 0.35f),
                                    ) {
                                        Icon(
                                            Icons.Outlined.ArrowUpward,
                                            contentDescription = if (Lang.en) "Send" else "إرسال",
                                            modifier = Modifier.padding(9.dp).size(18.dp),
                                            tint = if (dark) Color(0xFF09090B) else Color.White,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Mode Activation Floating Toast
                androidx.compose.animation.AnimatedVisibility(
                    visible = modeNotification != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF18181B),
                        border = BorderStroke(1.dp, Color(0x4DF59E0B)),
                        shadowElevation = 10.dp,
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(15.dp), tint = Color(0xFFFBBF24))
                            Text(modeNotification.orEmpty(), color = Color(0xFFFCD34D), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // SIDEBAR SESSIONS DRAWER (Slide-in from Start)
        AnimatedVisibility(
            visible = isSidebarOpen,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.60f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { isSidebarOpen = false },
                    )
            )
        }
        AnimatedVisibility(
            visible = isSidebarOpen,
            enter = slideInHorizontally(initialOffsetX = { if (isRtl) it else -it }),
            exit = slideOutHorizontally(targetOffsetX = { if (isRtl) it else -it }),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(292.dp),
                color = if (dark) Color(0xFF0C0D12) else Color.White,
                border = BorderStroke(1.dp, borderSubtle),
                shadowElevation = 18.dp,
            ) {
                Column(Modifier.fillMaxSize()) {
                    // Sidebar Header
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(17.dp), tint = Color(0xFFF59E0B))
                            Text(
                                WebData.t(ctx, "creative.m295", if (Lang.en) "PRO LIBRARY" else "مكتبة برو"),
                                color = Ink,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        IconButton(onClick = { isSidebarOpen = false }) {
                            Icon(Icons.Outlined.Close, null, tint = Color(0xFFF59E0B))
                        }
                    }
                    HorizontalDivider(color = borderSubtle)

                    // New Chat Button
                    Surface(
                        onClick = ::addNewSession,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = if (dark) Color.White.copy(alpha = 0.06f) else Color(0xFFF4F4F5),
                        border = BorderStroke(1.dp, borderSubtle),
                    ) {
                        Row(
                            Modifier.padding(vertical = 11.dp, horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Outlined.Add, null, Modifier.size(17.dp), tint = Ink)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                WebData.t(ctx, "creative.m293", if (Lang.en) "New Intelligent Chat" else "دردشة ذكية جديدة"),
                                color = Ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    // Previous conversations header + clear all
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            WebData.t(ctx, "creative.m292", if (Lang.en) "PREVIOUS CONVERSATIONS" else "المحادثات السابقة"),
                            color = Color(0x99F59E0B),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (sessions.isNotEmpty()) {
                            IconButton(onClick = { confirmClearAll = true }, modifier = Modifier.size(26.dp)) {
                                Icon(Icons.Outlined.Delete, null, Modifier.size(15.dp), tint = Muted)
                            }
                        }
                    }

                    // Sessions list with proMode badges + edit/delete icons
                    LazyColumn(
                        Modifier.weight(1f).padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(sessions, key = { it.id }) { sess ->
                            val isAct = sess.id == currentSessionId
                            val isEd = editingSessionId == sess.id
                            val mSpec = CREATIVE_PRO_MODES.firstOrNull { it.id == sess.proMode } ?: CREATIVE_PRO_MODES.first()
                            Surface(
                                onClick = {
                                    if (!isEd) {
                                        currentSessionId = sess.id
                                        isSidebarOpen = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isAct) {
                                    if (dark) Color(0x26F59E0B) else Color(0xFFFEF3C7)
                                } else Color.Transparent,
                                border = if (isAct) BorderStroke(1.dp, Color(0x4DF59E0B)) else null,
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        mSpec.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (dark) mSpec.accentColor else mSpec.accentColorLight,
                                    )
                                    if (isEd) {
                                        BasicTextField(
                                            value = editTitleInput,
                                            onValueChange = { editTitleInput = it },
                                            modifier = Modifier
                                                .weight(1f)
                                                .background(if (dark) Color.Black.copy(alpha = 0.4f) else Color.White, RoundedCornerShape(6.dp))
                                                .border(1.dp, Color(0x80F59E0B), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                            singleLine = true,
                                            textStyle = TextStyle(color = Ink, fontSize = 12.sp),
                                        )
                                        IconButton(
                                            onClick = {
                                                val trimmed = editTitleInput.trim()
                                                if (trimmed.isNotEmpty()) {
                                                    updateSession(sess.id) { it.copy(title = trimmed) }
                                                }
                                                editingSessionId = null
                                            },
                                            modifier = Modifier.size(26.dp),
                                        ) {
                                            Icon(Icons.Outlined.Check, null, Modifier.size(15.dp), tint = Color(0xFF10B981))
                                        }
                                    } else {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                sess.title,
                                                color = Ink,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            mSpec.badge?.let { b ->
                                                Text(
                                                    b,
                                                    color = if (dark) mSpec.accentColor else mSpec.accentColorLight,
                                                    fontSize = 9.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                editingSessionId = sess.id
                                                editTitleInput = sess.title
                                            },
                                            modifier = Modifier.size(26.dp),
                                        ) {
                                            Icon(Icons.Outlined.Edit, null, Modifier.size(14.dp), tint = Muted)
                                        }
                                    }
                                    IconButton(
                                        onClick = { deleteSession(sess.id) },
                                        modifier = Modifier.size(26.dp),
                                    ) {
                                        Icon(Icons.Outlined.Delete, null, Modifier.size(14.dp), tint = Color(0xFFEF4444))
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = borderSubtle)
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Outlined.Info, null, Modifier.size(13.dp), tint = Color(0xB3F59E0B))
                        Spacer(Modifier.width(5.dp))
                        Text("Creative AI Pro", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    // Selected Image Modal (Download / Edit / Redesign)
    selectedImageModal?.let { (url, origPrompt, _) ->
        Dialog(
            onDismissRequest = { selectedImageModal = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.82f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { selectedImageModal = null },
                    )
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0F172A),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                ) {
                    Column {
                        Row(
                            Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.25f)).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                WebData.t(ctx, "creative.m239", if (Lang.en) "Design Options" else "خيارات التصميم"),
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            IconButton(onClick = { selectedImageModal = null }) {
                                Icon(Icons.Outlined.Close, null, tint = Color(0xFF94A3B8))
                            }
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .background(Color.Black.copy(alpha = 0.50f))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(ctx).data(url).crossfade(true).build(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Fit,
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { downloadDesign(ctx, url, isVideo = false) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B), contentColor = Color(0xFF09090B)),
                            ) {
                                Icon(Icons.Outlined.Download, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(WebData.t(ctx, "creative.m238", if (Lang.en) "Download" else "تنزيل"), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    attachGeneratedForEdit(url, "edit-image.jpg", true)
                                    input = if (Lang.en) "[Edit Image]: Edit or add to the image:\n" else "[تعديل الصورة]: عدّل أو ضيف على الصورة:\n"
                                    selectedImageModal = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            ) {
                                Icon(Icons.Outlined.Edit, null, Modifier.size(15.dp), tint = Color.White)
                                Spacer(Modifier.width(4.dp))
                                Text(WebData.t(ctx, "creative.m237", if (Lang.en) "Edit" else "تعديل"), color = Color.White, fontSize = 12.sp, maxLines = 1)
                            }
                            Surface(
                                onClick = {
                                    attachGeneratedForEdit(url, "redesign-image.jpg", true)
                                    input = if (Lang.en) "[Redesign]: Redesign this image based on original idea:\n$origPrompt" else "[إعادة التصميم]: أعد تصميم هالصورة بناءً عالفكرة الأصلية:\n$origPrompt"
                                    selectedImageModal = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x33D946EF),
                                border = BorderStroke(1.dp, Color(0x4DD946EF)),
                            ) {
                                Row(
                                    Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Outlined.Refresh, null, Modifier.size(15.dp), tint = Color(0xFFF0ABFC))
                                    Spacer(Modifier.width(4.dp))
                                    Text(WebData.t(ctx, "creative.m236", if (Lang.en) "Redesign" else "إعادة تصميم"), color = Color(0xFFF0ABFC), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Personal Creations Gallery Modal (G9-014)
    if (isGalleryOpen) {
        CreativeGalleryModal(
            items = gallery,
            onDelete = ::deleteGalleryItem,
            onDismiss = { isGalleryOpen = false },
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text(WebData.t(ctx, "creative.m291", if (Lang.en) "Delete all chats?" else "متأكد بدك تحذف كل المحادثات؟"), fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            confirmButton = {
                TextButton(enabled = !clearingAll, onClick = {
                    if (clearingAll) return@TextButton
                    clearingAll = true
                    // Reset all chat state, not just the session list ([6]): composer leftovers
                    // (attachments/input/modal/rename) must not leak into the fresh session.
                    // The gallery is a separate media library with its own per-item delete: kept.
                    val fresh = newSession(1)
                    sessions = listOf(fresh)
                    currentSessionId = fresh.id
                    attachments.clear()
                    input = ""
                    showAttachmentMenu = false
                    selectedImageModal = null
                    editingSessionId = null
                    editTitleInput = ""
                    // Persist synchronously; the remote chats doc follows via the sessions LaunchedEffect.
                    CreativeProStore.saveSessions(ctx, listOf(fresh))
                    CreativeProStore.saveCurrentId(ctx, fresh.id)
                    confirmClearAll = false
                    clearingAll = false
                }) { Text(WebData.t(ctx, "common.delete", if (Lang.en) "Delete" else "حذف"), color = Color(0xFFEF4444)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) { Text(WebData.t(ctx, "common.cancel", if (Lang.en) "Cancel" else "إلغاء")) }
            },
        )
    }
    if (proPaywall) PaywallSheet { proPaywall = false }
}
