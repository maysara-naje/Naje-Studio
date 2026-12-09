package com.qelva.naje

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private fun a(ctx: Context, k: String, fb: String = "") = WebData.t(ctx, "tools.agent.$k", fb.ifEmpty { k })
private fun al(ar: String, en: String) = if (Lang.en) en else ar

/** Web lib/agentContext.ts compactProjectSources: UI 18000, other 1000 each / 6000 total. */
fun compactSources(src: List<JSONObject>, mediaLabel: String): JSONArray {
    var used = 0
    return JSONArray(src.map { s ->
        val ui = s.optString("id").startsWith("src_ui_")
        val raw = s.optString("content").takeIf { it.isNotEmpty() }?.take(if (ui) 18000 else 1000)
            ?: s.optString("url").ifEmpty { mediaLabel }
        val room = if (ui) raw.length else maxOf(0, 6000 - used)
        val snip = raw.take(room)
        if (!ui) used += snip.length
        JSONObject()
            .put("title", s.optString("title"))
            .put("type", s.optString("type", "file"))
            .put("snippet", snip.ifEmpty { s.optString("title").ifEmpty { mediaLabel } })
            .apply {
                s.optString("mimeType").ifBlank { s.optString("mime") }.takeIf { it.isNotBlank() }?.let { put("mimeType", it) }
                s.optString("url").takeIf { it.isNotBlank() }?.let { put("url", it) }
                s.optString("fileId").takeIf { it.isNotBlank() }?.let { put("fileId", it) }
            }
    })
}

/** Records a finished /v1/files (or /api/upload-media) upload on an agent image source so compactSources
 *  forwards a fetchable `url`/`fileId` — i.e. the agent receives the image itself, not just name+size.
 *  Local `previewUrl` (file://) stays for on-device display; sanitizeSourcesForRemote strips it remotely. */
fun stampSourceUpload(src: JSONObject, url: String?, fileId: String?, mime: String?): JSONObject {
    if (!url.isNullOrBlank()) src.put("url", url)
    if (!fileId.isNullOrBlank()) src.put("fileId", fileId)
    if (!mime.isNullOrBlank() && src.optString("mimeType").isBlank()) src.put("mimeType", mime)
    return src
}

/** Strips oversized inline image previews before saving sources to Firestore chats/{id}.sources. */
fun sanitizeSourcesForRemote(src: List<JSONObject>): JSONArray {
    val out = JSONArray()
    src.forEach { s ->
        val copy = JSONObject(s.toString())
        val prev = copy.optString("previewUrl")
        if (prev.startsWith("file://") || prev.length > 80_000) copy.remove("previewUrl")
        out.put(copy)
    }
    return out
}

/**
 * 1:1 port of web NajeAgent.tsx POST /api/agent/chat-turn request contract (server.ts:13420).
 * Sends top-level chatId + autoExecute so the server launches background missions and returns
 * immediate launchMessage + autoStarted + missionId + mission.
 */
suspend fun agentChatTurn(
    history: List<Msg>,
    chatId: String?,
    autoExecute: Boolean,
    context: JSONObject,
    userMemory: JSONObject? = null,
    najeComputer: Boolean = false,
): JSONObject {
    val arr = JSONArray()
    history.filter { it.role == "user" || it.role == "assistant" }.takeLast(10).forEach {
        arr.put(
            JSONObject()
                .put("role", if (it.role == "user") "user" else "model")
                .put("content", it.memoryText().take(3500))
        )
    }
    val body = JSONObject()
        .put("messages", arr)
        .put("autoExecute", autoExecute)
        .put("projectContext", context)
    if (najeComputer) {
        body.put("najeComputer", true)
    }
    val safeChatId = chatId?.trim().orEmpty()
    if (safeChatId.matches(Regex("^[A-Za-z0-9_-]{1,128}$"))) {
        body.put("chatId", safeChatId)
    }
    // Per-chat isolation matching NajeAgent.tsx:952 and server.ts:13485 (never carry global brandDna across chats).
    if (userMemory != null) {
        val scoped = JSONObject(userMemory.toString())
        scoped.remove("brandDna")
        body.put("userMemory", scoped)
    }
    val res = Backend.call("/api/agent/chat-turn", body)
    res.optJSONObject("media")?.takeIf { !it.isNull("balanceAfter") }
        ?.optDouble("balanceAfter")?.takeIf { !it.isNaN() }?.let { LiveBalance.set(it) }
        ?: res.optJSONObject("usage")?.takeIf { !it.isNull("newBalance") }
            ?.optDouble("newBalance")?.takeIf { !it.isNaN() }?.let { LiveBalance.set(it) }
    return res
}

private val AGENT_DIRECTIVE_RE = Regex("^(لا|دائما|دائمًا|احرص|بدون|لا تستخدم|خلي |خلّي |يفضل|يفضّل|تذكر|من الآن)")

/** Web NajeAgent.tsx:832 — auto-records short user directives as persistent lessons in agent memory. */
suspend fun recordAgentDirectiveIfNeeded(text: String, currentMemory: JSONObject?): JSONObject? {
    val trimmed = text.trim()
    val uid = Backend.uid ?: return currentMemory
    if (trimmed.isEmpty() || trimmed.length > 280 || !AGENT_DIRECTIVE_RE.containsMatchIn(trimmed)) return currentMemory
    val base = currentMemory?.let { JSONObject(it.toString()) } ?: JSONObject().put("userId", uid)
    val existing = base.optJSONArray("lessonsLearned") ?: JSONArray()
    for (i in 0 until existing.length()) {
        if (existing.optJSONObject(i)?.optString("lesson")?.trim() == trimmed) return currentMemory
    }
    val next = JSONArray()
    next.put(
        JSONObject()
            .put("id", "lesson_${System.currentTimeMillis()}")
            .put("context", "توجيه أثناء الحوار")
            .put("lesson", trimmed)
            .put("createdAt", System.currentTimeMillis())
    )
    for (i in 0 until minOf(existing.length(), 49)) {
        next.put(existing.get(i))
    }
    base.put("userId", uid).put("lessonsLearned", next).put("updatedAt", System.currentTimeMillis())
    runCatching { Backend.call("/api/agent/memory", JSONObject().put("memory", base)) }
        .recoverCatching { Backend.fsPatch("naje_agent_memory", uid, base) }
    return base
}

/** Artifact model mirroring web src/types/agent.ts AgentArtifact & NajeAgent.tsx allArtifacts. */
data class AgentArtifactItem(
    val id: String,
    val type: String,
    val title: String,
    val url: String? = null,
    val downloadFilename: String? = null,
    val data: JSONObject? = null,
    val files: JSONArray? = null,
    val sources: JSONArray? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val sourceTool: String? = null,
    val sourceMission: String? = null,
    val isFavorite: Boolean = false,
)

/** Mirrors agentPlanner.ts buildMissionCompletionSummary / buildLiteDeliverableUpdate for local fallback delivery. */
fun buildLocalMissionSummary(missionTitle: String, artifacts: List<AgentArtifactItem>): String {
    val title = missionTitle.ifBlank { al("المهمة", "your mission") }
    val names = artifacts.mapNotNull { it.title.takeIf { s -> s.isNotBlank() } }.distinct().take(5)
    return if (Lang.en) {
        if (names.isNotEmpty()) "Finished \"$title\" and attached your deliverables (${names.joinToString(", ")}) — ready to preview in Chat and Results."
        else "Finished \"$title\" successfully."
    } else {
        if (names.isNotEmpty()) "خلصنا «$title» وجهّزنا المخرجات (${names.joinToString("، ")}) — بتلاقيها هون وبمعرض النتائج جاهزة للمعاينة."
        else "خلصنا «$title» بنجاح."
    }
}

private fun parseArtifactJson(obj: JSONObject, fallbackMissionId: String? = null, fallbackTime: Long = System.currentTimeMillis()): AgentArtifactItem? {
    val id = obj.optString("id").ifBlank { return null }
    val type = obj.optString("type").ifBlank { "document" }
    val title = obj.optString("title").ifBlank { obj.optString("downloadFilename").ifBlank { al("مخرج", "Deliverable") } }
    val url = obj.optString("url").ifBlank { obj.optJSONObject("data")?.optString("url").orEmpty() }
        .ifBlank { obj.optJSONObject("data")?.optString("imageUrl").orEmpty() }
        .ifBlank { obj.optJSONObject("data")?.optString("videoUrl").orEmpty() }
        .ifBlank { obj.optJSONObject("data")?.optString("audioUrl").orEmpty() }
        .takeIf { it.isNotBlank() }
    return AgentArtifactItem(
        id = id,
        type = type,
        title = title,
        url = url,
        downloadFilename = obj.optString("downloadFilename").takeIf { it.isNotBlank() },
        data = obj.optJSONObject("data"),
        files = obj.optJSONArray("files") ?: obj.optJSONObject("data")?.optJSONArray("files"),
        sources = obj.optJSONArray("sources") ?: obj.optJSONObject("data")?.optJSONArray("sources"),
        createdAt = obj.optLong("createdAt").takeIf { it > 0 } ?: fallbackTime,
        sourceTool = obj.optString("sourceTool").takeIf { it.isNotBlank() },
        sourceMission = obj.optString("sourceMission").ifBlank { fallbackMissionId.orEmpty() }.takeIf { it.isNotBlank() },
        isFavorite = obj.optBoolean("isFavorite", false),
    )
}

/** A synthesized artifact is a finished deliverable only when the tool output carries a viewable payload.
 * Pending/partial outputs (an operation name with no playable URL, a bare title with no file, an empty report)
 * synthesize to null: the running step already shows progress, and the Results gallery must not offer
 * "ready" cards that open onto an empty dialog. */
fun synthesizeToolArtifact(missionId: String, stepId: String, tcId: String, toolName: String, stepTitle: String, out: JSONObject?): JSONObject? {
    if (out == null) return null
    val recId = "step_art_${missionId}_${stepId}_${tcId.ifBlank { toolName }}"
    val now = System.currentTimeMillis()
    return when {
        toolName == "brand_identity" && (out.has("palette") || out.has("colorPalette")) -> JSONObject()
            .put("id", recId).put("type", "brand_palette")
            .put("title", out.optString("brandName").takeIf { it.isNotBlank() }?.let { al("هوية $it", "Brand: $it") } ?: al("دليل ألوان الهوية", "Brand palette"))
            .put("data", out).put("createdAt", now).put("sourceTool", toolName).put("sourceMission", missionId)
        toolName == "image_studio" && (out.optString("url").isNotBlank() || out.optString("imageUrl").isNotBlank()) -> JSONObject()
            .put("id", recId).put("type", "image")
            .put("title", stepTitle.ifBlank { al("تصميم إبداعي", "Creative visual") })
            .put("url", out.optString("url").ifBlank { out.optString("imageUrl") })
            .put("createdAt", now).put("sourceTool", toolName).put("sourceMission", missionId)
        toolName == "video_director" && (out.optString("url").isNotBlank() || out.optString("videoUrl").isNotBlank()) -> JSONObject()
            .put("id", recId).put("type", "video")
            .put("title", stepTitle.ifBlank { al("فيديو ترويجي", "Video clip") })
            .put("url", out.optString("url").ifBlank { out.optString("videoUrl") })
            .put("data", out).put("createdAt", now).put("sourceTool", toolName).put("sourceMission", missionId)
        (toolName == "voice_narration" || toolName == "audio_music_lab") && (out.optString("url").isNotBlank() || out.optString("audioUrl").isNotBlank()) -> JSONObject()
            .put("id", recId).put("type", "audio")
            .put("title", out.optString("trackTitle").ifBlank { stepTitle.ifBlank { al("ملف صوتي", "Audio clip") } })
            .put("url", out.optString("url").ifBlank { out.optString("audioUrl") })
            .put("data", out).put("createdAt", now).put("sourceTool", toolName).put("sourceMission", missionId)
        toolName == "fullstack_engineer" && ((out.optJSONArray("files")?.length() ?: 0) > 0 ||
            out.optString("previewHtml").isNotBlank() || out.optString("previewUrl").isNotBlank()) -> JSONObject()
            .put("id", recId).put("type", "code_project")
            .put("title", out.optString("projectName").ifBlank { stepTitle.ifBlank { al("مشروع ويب", "Web project") } })
            .put("data", out).apply { out.optJSONArray("files")?.let { put("files", it) } }
            .put("createdAt", now).put("sourceTool", toolName).put("sourceMission", missionId)
        (toolName == "deep_web_researcher" || toolName == "web_grounding") && ((out.optJSONArray("sources")?.length() ?: 0) > 0 ||
            out.optString("reportMarkdown").isNotBlank() || out.optString("analysis").isNotBlank()) -> JSONObject()
            .put("id", recId).put("type", "grounding_search")
            .put("title", stepTitle.ifBlank { al("تقرير بحث السوق", "Research report") })
            .put("data", out).apply { out.optJSONArray("sources")?.let { put("sources", it) } }
            .put("createdAt", now).put("sourceTool", toolName).put("sourceMission", missionId)
        toolName == "social_and_export_dispatcher" || toolName == "social_campaign" -> JSONObject()
            .put("id", recId).put("type", "social_campaign")
            .put("title", out.optString("campaignName").ifBlank { stepTitle.ifBlank { al("حملة نشر ومحتوى", "Social campaign") } })
            .put("data", out).put("createdAt", now).put("sourceTool", toolName).put("sourceMission", missionId)
        (toolName == "document_architect" || toolName == "compose_artifact") && ((out.optJSONArray("slides")?.length() ?: 0) > 0 ||
            out.optString("content").isNotBlank() || out.optString("text").isNotBlank() || out.optString("textBody").isNotBlank() ||
            out.optString("markdown").isNotBlank() || out.optString("summary").isNotBlank() ||
            out.optString("url").isNotBlank() || out.optString("downloadFilename").isNotBlank()) -> JSONObject()
            .put("id", recId).put("type", "document")
            .put("title", out.optString("title").ifBlank { stepTitle.ifBlank { al("مستند جاهز", "Document") } })
            .put("data", out).put("createdAt", now).put("sourceTool", toolName).put("sourceMission", missionId)
        else -> null
    }
}

/** 1:1 port of NajeAgent.tsx:1588-1729 allArtifacts aggregation scoped to this chat's missions & messages. */
fun extractArtifactsFromMissions(missions: List<JSONObject>, msgs: List<Msg>): List<AgentArtifactItem> {
    val map = LinkedHashMap<String, AgentArtifactItem>()
    val seenMediaKeys = HashSet<String>()

    for (mission in missions) {
        val mid = mission.optString("_id").ifBlank { mission.optString("id") }
        val updatedAt = mission.optLong("updatedAt").takeIf { it > 0 } ?: mission.optLong("createdAt").takeIf { it > 0 } ?: System.currentTimeMillis()

        // 1. Persisted mission.artifacts (JSONObjects or legacy URL strings)
        val arts = mission.optJSONArray("artifacts")
        if (arts != null) {
            for (i in 0 until arts.length()) {
                val raw = arts.opt(i)
                when (raw) {
                    is JSONObject -> parseArtifactJson(raw, mid, updatedAt)?.let { item ->
                        map[item.id] = item
                        item.url?.let { seenMediaKeys.add(mediaKey(it)) }
                    }
                    is String -> if (raw.startsWith("http") || raw.startsWith("file://")) {
                        val k = mediaKey(raw)
                        if (seenMediaKeys.add(k)) {
                            val t = when {
                                isImage(raw) -> "image"
                                isVideoUrl(raw) -> "video"
                                isAudioUrl(raw) -> "audio"
                                else -> "document"
                            }
                            val aid = "m_url_${mid}_$i"
                            map[aid] = AgentArtifactItem(
                                id = aid,
                                type = t,
                                title = mediaNameOf(raw).take(48).ifBlank { al("مخرج", "Deliverable") },
                                url = raw,
                                createdAt = updatedAt,
                                sourceMission = mid.takeIf { it.isNotBlank() },
                            )
                        }
                    }
                }
            }
        }

        // 2. Synthesize artifacts from completed steps[].toolCalls[] if missing
        val steps = mission.optJSONArray("steps")
        if (steps != null) {
            for (si in 0 until steps.length()) {
                val st = steps.optJSONObject(si) ?: continue
                val sid = st.optString("id").ifBlank { "step_${si + 1}" }
                val tcs = st.optJSONArray("toolCalls") ?: continue
                for (ti in 0 until tcs.length()) {
                    val tc = tcs.optJSONObject(ti) ?: continue
                    if (tc.optString("status") != "completed") continue
                    val out = tc.optJSONObject("output") ?: continue
                    val synth = synthesizeToolArtifact(
                        mid, sid, tc.optString("id"), tc.optString("name"),
                        tc.optString("title").ifBlank { st.optString("title") }, out
                    )
                    if (synth != null) {
                        val parsed = parseArtifactJson(synth, mid, updatedAt)
                        if (parsed != null && !map.containsKey(parsed.id)) {
                            map[parsed.id] = parsed
                            parsed.url?.let { seenMediaKeys.add(mediaKey(it)) }
                        }
                    }
                }
            }
        }
    }

    // 3. Chat-generated artifacts (documentData, decks, media URLs in messages)
    for (m in msgs) {
        if (m.role != "assistant") continue
        val doc = MsgExtrasStore.documentData(m.id)
        if (doc != null) {
            val isDeck = (doc.optJSONArray("slides")?.length() ?: 0) > 0
            val id = "chat_doc_${m.id}"
            if (!map.containsKey(id)) {
                map[id] = AgentArtifactItem(
                    id = id,
                    type = if (isDeck) "document" else "text",
                    title = doc.optString("title").ifBlank { doc.optString("filename").ifBlank { al("ملف من المحادثة", "Chat file") } },
                    downloadFilename = doc.optString("filename").takeIf { it.isNotBlank() },
                    data = doc,
                    createdAt = m.at,
                )
            }
        }
        m.media.forEachIndexed { idx, url ->
            val k = mediaKey(url)
            if (seenMediaKeys.add(k)) {
                val type = when {
                    isImage(url) || url.startsWith("data:image") -> "image"
                    isVideoUrl(url) -> "video"
                    isAudioUrl(url) -> "audio"
                    else -> "document"
                }
                val id = "chat_media_${m.id}_$idx"
                map[id] = AgentArtifactItem(
                    id = id,
                    type = type,
                    title = mediaNameOf(url).take(44).ifBlank { al("مخرج", "Deliverable") },
                    url = url,
                    createdAt = m.at,
                )
            }
        }
    }

    return map.values.sortedByDescending { it.createdAt }
}

/** 1:1 port of NajeAgent.tsx:1731-1740 resultsFilter logic. */
fun filterAgentArtifacts(all: List<AgentArtifactItem>, filter: String): List<AgentArtifactItem> = when (filter) {
    "brand" -> all.filter { it.type == "brand_palette" || it.type == "image" }
    "ads" -> all.filter { it.type == "image" || it.type == "document" || it.type == "social_campaign" }
    "video" -> all.filter { it.type == "video" }
    "audio" -> all.filter { it.type == "audio" }
    "code" -> all.filter { it.type == "code_project" }
    "docs" -> all.filter { it.type == "pdf" || it.type == "document" || it.type == "text" || it.type == "grounding_search" }
    else -> all
}

fun previewSampleArtifacts(): List<AgentArtifactItem> = listOf(
    AgentArtifactItem(
        id = "pv_brand",
        type = "brand_palette",
        title = al("هوية مطعم الياسمين", "Jasmine Bistro Identity"),
        data = JSONObject()
            .put("name", al("لوحة ألوان دافئة وعصرية", "Warm modern palette"))
            .put("palette", JSONObject().put("primary", "#1C1917").put("accent", "#D97706").put("surface", "#FAF7F2").put("olive", "#3F6212")),
        isFavorite = true,
    ),
    AgentArtifactItem(
        id = "pv_code",
        type = "code_project",
        title = al("موقع المتجر التفاعلي", "Interactive Storefront"),
        data = JSONObject().put("previewHtml", "<html><body style='font-family:sans-serif;padding:24px'><h2>Jasmine Bistro</h2><p>Ready for preview</p></body></html>"),
        files = JSONArray().put(JSONObject().put("path", "index.html").put("content", "<html><body>Hello</body></html>")),
    ),
    AgentArtifactItem(
        id = "pv_social",
        type = "social_campaign",
        title = al("حملة الإطلاق", "Launch Campaign"),
        data = JSONObject().put("totalPosts", 4).put(
            "posts",
            JSONArray().put(
                JSONObject()
                    .put("platform", "Instagram")
                    .put("headline", al("افتتاح قريب", "Opening soon"))
                    .put("copy", al("أطيب نكهة شامية بلمسة عصرية.", "Authentic Levantine flavor with a modern touch."))
                    .put("suggestedHashtags", JSONArray().put("#الياسمين").put("#ناجي"))
            )
        ),
    ),
)

/** Compact segmented sub-tab bar for Naje Agent (الدردشة · النتائج · المصادر) + quiet Cancel pill when background mission runs. */
@Composable
fun AgentSubTabBar(
    tab: String,
    resultsCount: Int,
    sourcesCount: Int,
    runningTitle: String?,
    cancelling: Boolean,
    onTab: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val dark = IsDark
    // NajeAgent.tsx header capsule: bg-zinc-100 dark:bg-zinc-900, border zinc-200/90 dark:zinc-800
    val pillBg = if (dark) Color(0xFF18181B) else Color(0xFFF4F4F5)
    val pillBorder = if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7)

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Spacer(Modifier.weight(1f))
        Row(
            Modifier
                .clip(CircleShape)
                .background(pillBg)
                .border(1.dp, pillBorder, CircleShape)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val tabs = listOf(
                Triple("chat", al("الدردشة", "Chat"), 0),
                Triple("results", al("النتائج", "Results"), resultsCount),
                Triple("sources", al("المصادر", "Sources"), sourcesCount),
            )
            tabs.forEach { (id, label, count) ->
                val active = tab == id
                // web: active bg-zinc-900 dark:bg-white text-white dark:text-zinc-900; idle text-zinc-600 dark:text-zinc-300
                val bg = if (active) (if (dark) Color.White else Color(0xFF18181B)) else Color.Transparent
                val fg = if (active) (if (dark) Color(0xFF18181B) else Color.White) else (if (dark) Color(0xFFD4D4D8) else Color(0xFF52525B))
                Row(
                    Modifier
                        .height(32.dp)
                        .clip(CircleShape)
                        .background(bg)
                        .clickable { onTab(id) }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        when (id) {
                            "results" -> Icons.Outlined.AutoAwesome
                            "sources" -> Icons.Outlined.MenuBook
                            else -> Icons.Outlined.ChatBubbleOutline
                        },
                        contentDescription = label,
                        tint = fg,
                        modifier = Modifier.size(16.dp),
                    )
                    // web hides the tab label below sm (phones); the icon carries the contentDescription.
                    if (count > 0) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(if (active) fg.copy(alpha = 0.20f) else (if (dark) Color(0xFF27272A) else Color(0xE6E4E4E7)))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                count.toString(),
                                color = if (active) fg else (if (dark) Color(0xFFD4D4D8) else Color(0xFF3F3F46)),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
        }

        // Quiet non-pulsing Stop button whenever a background mission is actively executing.
        if (!runningTitle.isNullOrBlank()) {
            Row(
                Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (dark) Color(0xFF27171A) else Color(0xFFFEF2F2))
                    .border(1.dp, if (dark) Color(0xFF7F1D1D) else Color(0xFFFECACA), RoundedCornerShape(12.dp))
                    .clickable(enabled = !cancelling, onClick = onCancel)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = al("إيقاف الشغل", "Stop execution"),
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    if (cancelling) al("عم يوقّف…", "Stopping…") else al("وقّف", "Stop"),
                    color = Color(0xFFDC2626),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Composer sources preview tray mirroring NajeAgent.tsx ComposerAttachmentTray (lines 2281-2313). */
@Composable
fun AgentSourcesComposerTray(
    sources: List<JSONObject>,
    onRemove: (JSONObject) -> Unit,
    onOpenSources: () -> Unit,
) {
    if (sources.isEmpty()) return
    val dark = IsDark
    val cardBg = if (dark) Color(0xFF18181B) else Color.White
    val borderCol = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)

    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        sources.take(6).forEach { src ->
            val type = src.optString("type", "file")
            val previewUrl = src.optString("previewUrl").takeIf { it.isNotBlank() }
            if (type == "image" && previewUrl != null) {
                Box(
                    Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardBg)
                        .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenSources)
                ) {
                    AsyncImage(
                        imageModel(previewUrl),
                        contentDescription = src.optString("title"),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .clickable { onRemove(src) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Close, al("حذف", "Remove"), tint = Color.White, modifier = Modifier.size(11.dp))
                    }
                }
            } else {
                Row(
                    Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardBg)
                        .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenSources)
                        .padding(start = 10.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        when (type) {
                            "image" -> Icons.Outlined.Image
                            "link" -> Icons.Outlined.Link
                            "text" -> Icons.Outlined.Notes
                            else -> Icons.Outlined.Description
                        },
                        contentDescription = null,
                        tint = W.muted,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        src.optString("title").ifBlank { al("مصدر", "Source") },
                        color = W.ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 130.dp),
                    )
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .clickable { onRemove(src) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Close, al("حذف", "Remove"), tint = W.muted, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
        if (sources.size > 6) {
            Box(
                Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(cardBg)
                    .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenSources)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("+${sources.size - 6}", color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun saveSourceImageLocally(ctx: Context, bytes: ByteArray, name: String): String? = runCatching {
    val dir = java.io.File(ctx.cacheDir, "agent_sources").apply { mkdirs() }
    val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(40).ifBlank { "img.jpg" }
    val f = java.io.File(dir, "${System.currentTimeMillis()}_$safe")
    f.writeBytes(bytes)
    "file://" + f.path
}.getOrNull()

/** Full Sources tab (1:1 port of NajeAgent.tsx TAB 3: المصادر, lines 2753-2995). */
@Composable
fun AgentSourcesTabView(
    sources: androidx.compose.runtime.snapshots.SnapshotStateList<JSONObject>,
    save: () -> Unit,
    onLaunchWithSources: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val dark = IsDark
    val cardBg = if (dark) Color(0xFF131620) else Color.White
    val bannerBg = if (dark) Color(0xFF151822) else Color(0xFFF8F8FA)
    val borderCol = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)

    var adding by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    val upScope = rememberCoroutineScope()

    fun addSource(o: JSONObject) {
        sources.add(
            0,
            o.put("id", "src_${System.currentTimeMillis()}_${(Math.random() * 1e6).toInt().toString(36)}")
                .put("addedAt", System.currentTimeMillis())
        )
        save()
        adding = null
        title = ""
        body = ""
        Toast.makeText(ctx, al("انضاف المصدر وراح يعتمد عليه ناجي.", "Source added for the agent."), Toast.LENGTH_SHORT).show()
    }

    fun readUri(u: Uri, image: Boolean) {
        runCatching {
            val cr = ctx.contentResolver
            val meta = uriMeta(cr, u, if (image) "image.jpg" else "file.txt")
            val mime = runCatching { cr.getType(u) }.getOrNull()
            val bytes = readCapped(cr, u, 12 * 1024 * 1024, meta.size)
            if (image) {
                val localUrl = saveSourceImageLocally(ctx, bytes, meta.name)
                val src = JSONObject()
                    .put("title", meta.name)
                    .put("type", "image")
                    .put("content", a(ctx, "refImage", al("صورة مرجعية: {{name}} ({{size}} KB)", "Reference image: {{name}} ({{size}} KB)"))
                        .replace("{{name}}", meta.name)
                        .replace("{{size}}", "%.1f".format(java.util.Locale.US, bytes.size / 1024.0)))
                    .put("size", bytes.size)
                    .apply {
                        localUrl?.let { put("previewUrl", it) }
                        if (!mime.isNullOrBlank()) put("mimeType", mime)
                    }
                addSource(src)
                // Real media upload (same contract as chat attachments): without a fetchable url/fileId
                // the agent would only ever see this image's name and size.
                upScope.launch {
                    runCatching { Backend.uploadFileWithProgress(meta.name, mime ?: "image/jpeg", bytes, purpose = "agent-source") { _, _ -> } }
                        .getOrNull()?.let { up -> stampSourceUpload(src, up.url, up.fileId, mime); save() }
                }
            } else {
                val text = bytes.decodeToString().take(10_000)
                addSource(
                    JSONObject()
                        .put("title", meta.name)
                        .put("type", "file")
                        .put("content", text)
                        .put("size", bytes.size)
                )
            }
        }.onFailure {
            Toast.makeText(ctx, al("ما قدرنا نقرأ هالملف.", "Couldn't read that file."), Toast.LENGTH_SHORT).show()
        }
    }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let { u -> readUri(u, false) } }
    val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let { u -> readUri(u, true) } }

    Column(modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp)) {
        // Header banner + 4 add action pills
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(bannerBg)
                .border(1.dp, borderCol, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.MenuBook, null, tint = W.ink, modifier = Modifier.size(18.dp))
                Text(
                    al("مصادر المشروع", "Project sources"),
                    color = W.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Text(
                al(
                    "أي ملف، صورة، شعار، رابط، أو موجز بترفعُه هون بيقرأه وكيل ناجي تلقائياً وهو عم يشتغل على مشروعك.",
                    "Any file, image, logo, link, or brief you add here is read automatically by Naje Agent while building your project."
                ),
                color = W.muted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssistChip({ docPicker.launch("text/*") }, { Text(al("ارفع ملف", "Upload doc"), fontSize = 12.sp) }, leadingIcon = { Icon(Icons.Outlined.Description, null, Modifier.size(16.dp)) })
                AssistChip({ imgPicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, { Text(al("صورة أو شعار", "Logo / image"), fontSize = 12.sp) }, leadingIcon = { Icon(Icons.Outlined.Image, null, Modifier.size(16.dp)) })
                AssistChip({ adding = "link" }, { Text(al("ضِف رابط", "Add link"), fontSize = 12.sp) }, leadingIcon = { Icon(Icons.Outlined.Link, null, Modifier.size(16.dp)) })
                AssistChip({ adding = "text" }, { Text(al("اكتب موجز", "Write brief"), fontSize = 12.sp) }, leadingIcon = { Icon(Icons.Outlined.EditNote, null, Modifier.size(16.dp)) })
            }
        }

        // Inline Link / Brief form
        adding?.let { kind ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, borderCol, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (kind == "link") al("ضِف رابط مرجعي", "Add reference link") else al("اكتب موجز لمشروعك", "Write project brief"),
                        color = W.ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton({ adding = null }, Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.Close, al("إلغاء", "Cancel"), tint = W.muted, modifier = Modifier.size(16.dp))
                    }
                }
                Field(title, { title = it }, al("عنوان المصدر", "Source title"))
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (kind == "link") "https://..." else al("تفاصيل المشروع، الألوان، الجمهور…", "Details, colors, target audience…")) },
                    minLines = if (kind == "link") 1 else 3,
                    shape = RoundedCornerShape(12.dp),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ adding = null }, shape = RoundedCornerShape(12.dp)) {
                        Text(al("إلغاء", "Cancel"))
                    }
                    Button(
                        onClick = {
                            if (title.isBlank()) {
                                Toast.makeText(ctx, al("اكتب عنوان للمصدر أول شي", "Enter a title first"), Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            addSource(
                                if (kind == "link") JSONObject().put("title", title.trim()).put("type", "link").put("url", body.trim()).put("content", body.trim())
                                else JSONObject().put("title", title.trim()).put("type", "text").put("content", body.trim())
                            )
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(W.ink, W.inverse),
                    ) {
                        Text(al("احفظ المصدر", "Save source"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Sources list / empty state
        if (sources.isEmpty()) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(bannerBg.copy(alpha = 0.6f))
                    .border(1.dp, borderCol, RoundedCornerShape(22.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.MenuBook, null, tint = W.muted.copy(alpha = 0.55f), modifier = Modifier.size(40.dp))
                    Text(al("لسا ما ضفت مصادر", "No sources yet"), color = W.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        al(
                            "ارفع شعارك، صور منتجاتك، ملف PDF، أو اكتب موجز سريع عشان يعتمد عليه ناجي.",
                            "Upload your logo, product photos, a doc, or write a quick brief so Naje builds from it."
                        ),
                        color = W.muted,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = { docPicker.launch("text/*") },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(W.ink, W.inverse),
                    ) {
                        Icon(Icons.Outlined.UploadFile, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(al("ارفع أول مصدر", "Upload first source"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                items(sources.toList(), key = { it.optString("id").ifBlank { it.hashCode().toString() } }) { src ->
                    val type = src.optString("type", "file")
                    val prev = src.optString("previewUrl").takeIf { it.isNotBlank() }
                    val url = src.optString("url").takeIf { it.isNotBlank() }
                    val content = src.optString("content").takeIf { it.isNotBlank() }
                    val addedAt = src.optLong("addedAt")

                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, borderCol, RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (dark) Color(0xFF064E3B).copy(alpha = 0.4f) else Color(0xFFECFDF5)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    when (type) {
                                        "image" -> Icons.Outlined.Image
                                        "link" -> Icons.Outlined.Link
                                        "text" -> Icons.Outlined.Notes
                                        else -> Icons.Outlined.Description
                                    },
                                    contentDescription = null,
                                    tint = Color(0xFF059669),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(src.optString("title"), color = W.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    when (type) {
                                        "image" -> al("صورة / شعار", "Image / logo")
                                        "link" -> al("رابط", "Link")
                                        "text" -> al("موجز نصي", "Text brief")
                                        else -> al("ملف", "File")
                                    },
                                    color = W.muted,
                                    fontSize = 11.sp,
                                )
                            }
                            IconButton({ sources.remove(src); save() }, Modifier.size(32.dp)) {
                                Icon(Icons.Outlined.DeleteOutline, al("حذف المصدر", "Delete source"), tint = W.muted, modifier = Modifier.size(18.dp))
                            }
                        }

                        if (prev != null) {
                            AsyncImage(
                                imageModel(prev),
                                contentDescription = src.optString("title"),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(W.zinc100),
                                contentScale = ContentScale.Crop,
                            )
                        }

                        if (content != null && content != url) {
                            Text(
                                content.take(220).replace('\n', ' '),
                                color = W.muted,
                                fontSize = 11.5.sp,
                                lineHeight = 17.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bannerBg)
                                    .padding(10.dp),
                            )
                        }

                        if (url != null) {
                            Text(
                                url,
                                color = Color(0xFF0284C7),
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable {
                                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                },
                            )
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (addedAt > 0) fmtTime(addedAt) else "", color = W.muted, fontSize = 10.5.sp)
                            Text(al("مصدر معتمد", "Trusted"), color = Color(0xFF059669), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Bottom CTA bar: Launch chat with these sources (NajeAgent.tsx:2976-2993)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(W.ink)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        al("عندك ${sources.size} مصادر جاهزة", "${sources.size} sources ready"),
                        color = W.inverse,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        al("ناجي بيقرأها ويبلّش يبني عليها", "Naje will read them and build from them"),
                        color = W.inverse.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
                Button(
                    onClick = {
                        val titles = sources.map { it.optString("title") }.filter { it.isNotBlank() }.joinToString(if (Lang.en) ", " else "، ")
                        val prompt = if (Lang.en) "Analyze my attached sources ($titles) and build the project deliverables from them."
                        else "حلّل مصادري المرفقة ($titles) وبلّش نفّذ المشروع بناءً عليها."
                        onLaunchWithSources(prompt)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(W.inverse, W.ink),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(al("ابدأ بهالمصادر", "Launch"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Full Results grid & category filters + Artifact Preview Modal (1:1 port of NajeAgent.tsx TAB 2, lines 2533-2748 & 3001-3281). */
@Composable
fun AgentResultsTabView(
    artifacts: List<AgentArtifactItem>,
    preview: Boolean,
    onToggleFav: (AgentArtifactItem) -> Unit,
    onGoChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val cardBg = if (dark) Color(0xFF131620) else Color.White
    val borderCol = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)

    var filter by remember { mutableStateOf("all") }
    var selected by remember { mutableStateOf<AgentArtifactItem?>(null) }

    val filters = listOf(
        "all" to al("الكل", "All"),
        "brand" to al("الهوية والشعار", "Brand & Logo"),
        "ads" to al("إعلانات", "Ads"),
        "video" to al("فيديو", "Video"),
        "audio" to al("صوت", "Audio"),
        "code" to al("أنظمة وأكواد", "Code"),
        "docs" to al("مستندات", "Docs"),
    )
    val filtered = remember(artifacts, filter) { filterAgentArtifacts(artifacts, filter) }

    Column(modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp)) {
        // Header + horizontal filter chips
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = W.ink, modifier = Modifier.size(18.dp))
                Text(al("معرض النتائج والمخرجات", "Results & Deliverables"), color = W.ink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                filters.forEach { (id, label) ->
                    val on = filter == id
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) W.ink else cardBg)
                            .border(1.dp, if (on) W.ink else borderCol, RoundedCornerShape(12.dp))
                            .clickable { filter = id }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(label, color = if (on) W.inverse else W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (dark) Color(0xFF11131A) else Color(0xFFF8F8FA))
                    .border(1.dp, borderCol, RoundedCornerShape(22.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.Layers, null, tint = W.muted.copy(alpha = 0.55f), modifier = Modifier.size(40.dp))
                    Text(
                        if (artifacts.isEmpty()) al("لسا ما في نتائج", "No results yet") else al("ما في نتائج بهالتصنيف", "No results in this category"),
                        color = W.ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        al(
                            "اطلب من وكيل ناجي بالدردشة يبنيلك هوية، موقع، فيديو، أو حملة، وكل المخرجات بتتجمّع هون تلقائياً.",
                            "Ask Naje Agent in Chat to create a brand, site, video, or campaign — all deliverables aggregate here automatically."
                        ),
                        color = W.muted,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = onGoChat,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(W.ink, W.inverse),
                    ) {
                        Icon(Icons.Outlined.ChatBubbleOutline, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(al("ابدأ مهمة بالدردشة", "Start in Chat"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            val rows = remember(filtered) { filtered.chunked(2) }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(rows) { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { art ->
                            AgentArtifactCard(
                                art = art,
                                onClick = { selected = art },
                                onToggleFav = { onToggleFav(art) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    selected?.let { art ->
        AgentArtifactPreviewDialog(art = art, preview = preview) { selected = null }
    }
}

@Composable
private fun AgentArtifactCard(
    art: AgentArtifactItem,
    onClick: () -> Unit,
    onToggleFav: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = IsDark
    val cardBg = if (dark) Color(0xFF15171E) else Color.White
    val borderCol = if (dark) Color(0xFF27272A) else Color(0xFFE4E4E7)

    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(1.dp, borderCol, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                when (art.type) {
                    "code_project" -> Icons.Outlined.Code
                    "image" -> Icons.Outlined.Image
                    "video" -> Icons.Outlined.Movie
                    "audio" -> Icons.Outlined.VolumeUp
                    "brand_palette" -> Icons.Outlined.Palette
                    "social_campaign" -> Icons.Outlined.Share
                    "grounding_search" -> Icons.Outlined.MenuBook
                    else -> Icons.Outlined.Description
                },
                contentDescription = null,
                tint = when (art.type) {
                    "code_project" -> Color(0xFF2563EB)
                    "video" -> Color(0xFFDB2777)
                    "audio" -> Color(0xFF059669)
                    "brand_palette" -> Color(0xFFD97706)
                    "social_campaign" -> Color(0xFF0891B2)
                    "grounding_search" -> Color(0xFFD97706)
                    else -> W.ink
                },
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                art.title,
                color = W.ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleFav),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (art.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                    contentDescription = al("تثبيت", "Pin"),
                    tint = if (art.isFavorite) Color(0xFFF59E0B) else W.muted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        // Visual body per artifact type
        when (art.type) {
            "image" -> if (!art.url.isNullOrBlank()) {
                AsyncImage(
                    imageModel(art.url),
                    contentDescription = art.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(W.zinc100),
                    contentScale = ContentScale.Crop,
                )
            }
            "video" -> if (!art.url.isNullOrBlank()) Box(
                Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF09090B)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.PlayCircleOutline, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    Text(al("اضغط للمشاهدة", "Tap to play"), color = Color.White.copy(alpha = 0.8f), fontSize = 10.5.sp)
                }
            } else Box(
                Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (dark) Color(0xFF1F222C) else Color(0xFFF4F4F5)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.HourglassTop, null, tint = W.muted, modifier = Modifier.size(24.dp))
                    Text(al("الفيديو قيد التجهيز…", "Video processing…"), color = W.muted, fontSize = 10.5.sp)
                }
            }
            "audio" -> Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (dark) Color(0xFF064E3B).copy(alpha = 0.3f) else Color(0xFFECFDF5))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(art.data?.optString("trackTitle").orEmpty().ifBlank { art.title }, color = W.ink, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(art.data?.optString("genre").orEmpty().ifBlank {
                    if (art.url.isNullOrBlank()) al("قيد التجهيز…", "Processing…") else al("ملف صوتي جاهز", "Ready to listen")
                }, color = W.muted, fontSize = 10.sp, maxLines = 1)
            }
            "brand_palette" -> {
                val pal = art.data?.optJSONObject("palette") ?: art.data?.optJSONObject("colorPalette")
                val hexes = buildList {
                    if (pal != null) {
                        val keys = pal.keys()
                        while (keys.hasNext() && size < 5) {
                            val v = pal.optString(keys.next())
                            if (v.startsWith("#")) add(v)
                        }
                    }
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (dark) Color(0xFF1F222C) else Color(0xFFF4F4F5))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (hexes.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            hexes.forEach { hx ->
                                Box(Modifier.weight(1f).height(24.dp).clip(RoundedCornerShape(6.dp)).background(parseHexOr(hx, W.ink)))
                            }
                        }
                    }
                    Text(art.data?.optString("name").orEmpty().ifBlank { al("لوحة الألوان", "Color palette") }, color = W.muted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            "code_project" -> Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (dark) Color(0xFF1F222C) else Color(0xFFF4F4F5))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val cnt = art.files?.length() ?: 1
                Text(al("$cnt ملفات كود", "$cnt code files"), color = W.ink, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Text(al("جاهز للمعاينة", "Ready to preview"), color = W.muted, fontSize = 10.sp)
            }
            "social_campaign" -> Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (dark) Color(0xFF164E63).copy(alpha = 0.25f) else Color(0xFFECFEFF))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val posts = art.data?.optJSONArray("posts")
                val headline = posts?.optJSONObject(0)?.optString("headline").orEmpty()
                Text(al("حملة نشر متكاملة", "Social campaign"), color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(headline.ifBlank { al("${posts?.length() ?: 4} منشورات", "${posts?.length() ?: 4} posts") }, color = W.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            "grounding_search" -> Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (dark) Color(0xFF78350F).copy(alpha = 0.25f) else Color(0xFFFFFBEB))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(al("تقرير بحث", "Research report"), color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(al("${art.sources?.length() ?: 0} مصادر موثقة", "${art.sources?.length() ?: 0} cited sources"), color = W.muted, fontSize = 10.sp)
            }
            else -> Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (dark) Color(0xFF1E1B4B).copy(alpha = 0.3f) else Color(0xFFEEF2FF))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(art.downloadFilename ?: al("مستند جاهز", "Document ready"), color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(fmtTime(art.createdAt), color = W.muted, fontSize = 10.sp, maxLines = 1)
            Text(al("معاينة", "Preview"), color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun parseHexOr(raw: String?, fallback: Color): Color {
    val s = raw?.trim()?.removePrefix("#").orEmpty()
    val hex = when (s.length) {
        3 -> "${s[0]}${s[0]}${s[1]}${s[1]}${s[2]}${s[2]}"
        6 -> s
        else -> return fallback
    }
    val v = hex.toLongOrNull(16) ?: return fallback
    return Color(0xFF000000 or v)
}

/** Full Artifact Preview Modal (1:1 port of NajeAgent.tsx lines 3001-3281). */
@Composable
private fun AgentArtifactPreviewDialog(art: AgentArtifactItem, preview: Boolean, dismiss: () -> Unit) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val dark = IsDark
    var codeTab by remember(art.id) { mutableStateOf("preview") }
    var activeFile by remember(art.id) { mutableIntStateOf(0) }

    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(if (dark) Color(0xFF0C0D12) else Color.White)
                .systemBarsPadding()
        ) {
            // Top bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(dismiss) { Icon(Icons.Outlined.Close, al("إغلاق", "Close"), tint = W.ink) }
                Text(
                    art.title,
                    color = W.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                art.url?.takeIf { it.startsWith("http") }?.let { url ->
                    IconButton({ download(ctx, url) }) { Icon(Icons.Outlined.Download, al("تحميل", "Download"), tint = W.ink) }
                    IconButton({ runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }) {
                        Icon(Icons.Outlined.OpenInNew, al("فتح", "Open"), tint = W.ink)
                    }
                }
            }
            NajeDivider()

            Box(Modifier.weight(1f).fillMaxWidth().padding(14.dp)) {
                when (art.type) {
                    "image" -> if (!art.url.isNullOrBlank()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AsyncImage(
                                imageModel(art.url),
                                contentDescription = art.title,
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Fit,
                            )
                        }
                    }
                    "video" -> if (!art.url.isNullOrBlank()) {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                            InlineVideo(art.url)
                        }
                    } else {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Outlined.HourglassTop, null, tint = W.muted, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(al("الفيديو قيد التجهيز…", "Video is still processing…"), color = W.muted, fontSize = 13.sp)
                        }
                    }
                    "audio" -> Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Spacer(Modifier.height(16.dp))
                        Icon(Icons.Outlined.VolumeUp, null, tint = Color(0xFF059669), modifier = Modifier.size(44.dp))
                        Text(art.title, color = W.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        if (!art.url.isNullOrBlank()) InlineAudio(art.url)
                        art.data?.let { d ->
                            val spec = d.optString("sonicBrandingAudioSpec").ifBlank { d.optString("script") }
                            if (spec.isNotBlank()) Text(spec, color = W.muted, fontSize = 13.sp, lineHeight = 20.sp)
                        }
                    }
                    "brand_palette" -> Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(al("دليل الألوان والهوية", "Brand palette guide"), color = W.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        val pal = art.data?.optJSONObject("palette") ?: art.data?.optJSONObject("colorPalette")
                        if (pal != null) {
                            val entries = buildList {
                                val ks = pal.keys()
                                while (ks.hasNext()) { val k = ks.next(); add(k to pal.optString(k)) }
                            }
                            entries.chunked(2).forEach { pair ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    pair.forEach { (k, hex) ->
                                        Column(
                                            Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (dark) Color(0xFF18181B) else Color(0xFFF4F4F5))
                                                .clickable {
                                                    clip.setText(AnnotatedString(hex))
                                                    Toast.makeText(ctx, al("اننسخ $hex", "Copied $hex"), Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Box(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(10.dp)).background(parseHexOr(hex, W.ink)))
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(k, color = W.muted, fontSize = 11.sp)
                                                Text(hex, color = W.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                            }
                                        }
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        art.data?.opt("typography")?.toString()?.takeIf { it.isNotBlank() && it != "null" }?.let { typo ->
                            Text(al("الخطوط", "Typography"), color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(typo, color = W.muted, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                    }
                    "code_project" -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(codeTab == "preview", { codeTab = "preview" }, { Text(al("معاينة حية", "Live preview")) })
                            FilterChip(codeTab == "code", { codeTab = "code" }, { Text(al("تصفّح الكود (${art.files?.length() ?: 0})", "Code (${art.files?.length() ?: 0})")) })
                            val pUrl = art.data?.optString("previewUrl").orEmpty()
                            if (pUrl.startsWith("http") && !preview) {
                                AssistChip({
                                    BuildView.url = pUrl
                                    BuildView.tab = "preview"
                                    dismiss()
                                }, { Text(al("افتح بالمعاينة", "Open in Preview")) })
                            }
                        }
                        if (codeTab == "preview") {
                            val html = art.data?.optString("previewHtml").orEmpty().ifBlank {
                                (0 until (art.files?.length() ?: 0))
                                    .mapNotNull { art.files?.optJSONObject(it) }
                                    .firstOrNull { it.optString("path").endsWith(".html", true) }
                                    ?.optString("content").orEmpty()
                            }
                            if (html.isNotBlank()) HtmlView(html, Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(14.dp)))
                            else Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text(al("ما في معاينة HTML مرفقة — شوف تبويب الكود.", "No inline HTML preview — check the Code tab."), color = W.muted)
                            }
                        } else {
                            val filesArr = art.files ?: JSONArray()
                            if (filesArr.length() == 0) {
                                Text(al("ما في ملفات مرفقة.", "No code files attached."), color = W.muted)
                            } else {
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for (i in 0 until filesArr.length()) {
                                        val path = filesArr.optJSONObject(i)?.optString("path").orEmpty().ifBlank { "file_$i" }
                                        FilterChip(activeFile == i, { activeFile = i }, { Text(path, fontSize = 11.sp, fontFamily = FontFamily.Monospace) })
                                    }
                                }
                                val content = filesArr.optJSONObject(activeFile.coerceIn(0, filesArr.length() - 1))?.optString("content").orEmpty()
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF0D1117))
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        content.take(24_000),
                                        color = Color(0xFFE5E7EB),
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()),
                                    )
                                }
                            }
                        }
                    }
                    "social_campaign" -> Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val posts = art.data?.optJSONArray("posts") ?: JSONArray()
                        for (i in 0 until posts.length()) {
                            val p = posts.optJSONObject(i) ?: continue
                            val copy = p.optString("copy")
                            val tags = p.optJSONArray("suggestedHashtags")?.let { arr -> (0 until arr.length()).map { arr.optString(it) } }.orEmpty()
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (dark) Color(0xFF18181B) else Color(0xFFF8F8FA))
                                    .border(1.dp, W.line, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(p.optString("platform"), color = Color(0xFF4F46E5), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    IconButton({
                                        clip.setText(AnnotatedString("$copy\n\n${tags.joinToString(" ")}".trim()))
                                        Toast.makeText(ctx, al("اننسخ المنشور", "Post copied"), Toast.LENGTH_SHORT).show()
                                    }, Modifier.size(28.dp)) {
                                        Icon(Icons.Outlined.ContentCopy, al("نسخ", "Copy"), tint = W.muted, modifier = Modifier.size(16.dp))
                                    }
                                }
                                p.optString("headline").takeIf { it.isNotBlank() }?.let { Text(it, color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                                Text(copy, color = W.ink, fontSize = 12.5.sp, lineHeight = 19.sp)
                                if (tags.isNotEmpty()) Text(tags.joinToString(" "), color = W.muted, fontSize = 11.sp)
                            }
                        }
                    }
                    "grounding_search" -> Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val report = art.data?.optString("reportMarkdown").orEmpty().ifBlank { art.data?.optString("analysis").orEmpty() }
                        Text(report.ifBlank { al("ما في نص مرفق.", "No text attached.") }, color = W.ink, fontSize = 13.5.sp, lineHeight = 21.sp)
                        val srcs = art.sources
                        if (srcs != null && srcs.length() > 0) {
                            Text(al("المصادر المستشهد فيها:", "Cited sources:"), color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            for (i in 0 until srcs.length()) {
                                val s = srcs.optJSONObject(i) ?: continue
                                val uri = s.optString("uri")
                                Text(
                                    "• " + s.optString("title").ifBlank { uri },
                                    color = Color(0xFF4F46E5),
                                    fontSize = 12.sp,
                                    modifier = Modifier.clickable {
                                        if (uri.startsWith("http")) runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri))) }
                                    },
                                )
                            }
                        }
                    }
                    else -> {
                        val slides = art.data?.optJSONArray("slides")
                        if (slides != null && slides.length() > 0) {
                            DeckPreview(title = art.title, slides = slides, theme = art.data.optJSONObject("theme"))
                        } else {
                            val bodyText = art.data?.optString("content").orEmpty()
                                .ifBlank { art.data?.optString("text").orEmpty() }
                                .ifBlank { art.data?.optString("textBody").orEmpty() }
                                .ifBlank { art.data?.optString("markdown").orEmpty() }
                                .ifBlank { art.data?.optString("summary").orEmpty() }
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(bodyText.ifBlank { al("المستند جاهز.", "Document is ready.") }, color = W.ink, fontSize = 13.5.sp, lineHeight = 21.sp)
                                if (bodyText.isNotBlank()) {
                                    OutlinedButton({
                                        clip.setText(AnnotatedString(bodyText))
                                        Toast.makeText(ctx, al("اننسخ المحتوى", "Copied"), Toast.LENGTH_SHORT).show()
                                    }, shape = RoundedCornerShape(12.dp)) {
                                        Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(al("انسخ النص", "Copy text"))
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

/** NajeAgent "sources" modal sheet (kept for PreviewFlags.sub == "sources" and bottom-sheet callers). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentSourcesSheet(
    sources: androidx.compose.runtime.snapshots.SnapshotStateList<JSONObject>,
    save: () -> Unit,
    dismiss: () -> Unit,
    onLaunchWithSources: ((String) -> Unit)? = null,
) {
    val ctx = LocalContext.current
    var adding by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    val upScope = rememberCoroutineScope()
    fun add(o: JSONObject) {
        sources.add(0, o.put("id", "src_${System.currentTimeMillis()}_${(Math.random() * 1e6).toInt().toString(36)}").put("addedAt", System.currentTimeMillis()))
        save()
        adding = null
        title = ""
        body = ""
    }
    fun read(u: Uri, image: Boolean) {
        runCatching {
            val cr = ctx.contentResolver
            val meta = uriMeta(cr, u, if (image) "image.jpg" else "file")
            val mime = runCatching { cr.getType(u) }.getOrNull()
            val bytes = readCapped(cr, u, 12 * 1024 * 1024, meta.size)
            if (image) {
                val localUrl = saveSourceImageLocally(ctx, bytes, meta.name)
                val src = JSONObject().put("title", meta.name).put("type", "image")
                    .put("content", a(ctx, "refImage").replace("{{name}}", meta.name).replace("{{size}}", "%.1f".format(java.util.Locale.US, bytes.size / 1024.0)))
                    .put("size", bytes.size)
                    .apply {
                        localUrl?.let { put("previewUrl", it) }
                        if (!mime.isNullOrBlank()) put("mimeType", mime)
                    }
                add(src)
                // Real media upload (same contract as chat attachments): without a fetchable url/fileId
                // the agent would only ever see this image's name and size.
                upScope.launch {
                    runCatching { Backend.uploadFileWithProgress(meta.name, mime ?: "image/jpeg", bytes, purpose = "agent-source") { _, _ -> } }
                        .getOrNull()?.let { up -> stampSourceUpload(src, up.url, up.fileId, mime); save() }
                }
            } else {
                add(JSONObject().put("title", meta.name).put("type", "file").put("content", bytes.decodeToString().take(10000)).put("size", bytes.size))
            }
        }
    }
    val doc = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let { u -> read(u, false) } }
    val img = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let { u -> read(u, true) } }
    ModalBottomSheet(dismiss, containerColor = Bar) {
        Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState())) {
            Text(a(ctx, "sourcesTitle", tr(R.string.ag_sources)), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip({ doc.launch("text/*") }, { Text(a(ctx, "uploadDoc")) }, leadingIcon = { Icon(Icons.Outlined.Description, null, Modifier.size(18.dp)) })
                AssistChip({ img.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, { Text(a(ctx, "uploadLogo")) }, leadingIcon = { Icon(Icons.Outlined.Image, null, Modifier.size(18.dp)) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip({ adding = "link" }, { Text(a(ctx, "addLink")) }, leadingIcon = { Icon(Icons.Outlined.Link, null, Modifier.size(18.dp)) })
                AssistChip({ adding = "text" }, { Text(a(ctx, "writeBrief")) }, leadingIcon = { Icon(Icons.Outlined.EditNote, null, Modifier.size(18.dp)) })
            }
            adding?.let { t ->
                Column(Modifier.padding(top = 14.dp)) {
                    Field(title, { title = it }, a(ctx, "sourceTitlePh"))
                    OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(if (t == "link") "URL" else a(ctx, "briefPh")) }, minLines = if (t == "link") 1 else 4, shape = RoundedCornerShape(12.dp))
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton({ adding = null }, shape = RoundedCornerShape(24.dp)) { Text(tr(R.string.s_eed790a8)) }
                        Button(
                            {
                                if (title.isBlank()) return@Button
                                add(
                                    if (t == "link") JSONObject().put("title", title.trim()).put("type", "link").put("url", body.trim()).put("content", body.trim())
                                    else JSONObject().put("title", title.trim()).put("type", "text").put("content", body.trim())
                                )
                            },
                            Modifier.weight(1f), shape = RoundedCornerShape(24.dp), colors = ButtonDefaults.buttonColors(Ink, MaterialTheme.colorScheme.background)
                        ) { Text(a(ctx, "saveSource"), fontWeight = FontWeight.Bold) }
                    }
                }
            }
            NajeDivider(Modifier.padding(vertical = 14.dp))
            if (sources.isEmpty()) Text(a(ctx, "noSources", tr(R.string.ag_empty)), color = Muted)
            sources.toList().forEach { s ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(when (s.optString("type")) { "image" -> Icons.Outlined.Image; "link" -> Icons.Outlined.Link; "text" -> Icons.Outlined.Notes; else -> Icons.Outlined.Description }, null, tint = Muted, modifier = Modifier.size(22.dp))
                    Column(Modifier.padding(start = 14.dp).weight(1f)) {
                        Text(s.optString("title"), color = Ink, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(s.optString("url").ifEmpty { s.optString("content") }.take(90).replace('\n', ' '), color = Muted, fontSize = 12.sp, maxLines = 1)
                    }
                    IconButton({ sources.remove(s); save() }) { Icon(Icons.Outlined.Close, a(ctx, "deleteSource"), tint = Muted) }
                }
            }
            if (sources.isNotEmpty() && onLaunchWithSources != null) {
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        val titles = sources.map { it.optString("title") }.filter { it.isNotBlank() }.joinToString(if (Lang.en) ", " else "، ")
                        dismiss()
                        onLaunchWithSources(if (Lang.en) "Analyze my attached sources ($titles) and build the project deliverables." else "حلّل مصادري المرفقة ($titles) وبلّش نفّذ المشروع بناءً عليها.")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(W.ink, W.inverse),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(al("ابدأ بهالمصادر (${sources.size})", "Launch with sources (${sources.size})"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Agent memory modal: naje_agent_memory/{uid}.lessonsLearned + scoped chat brandContext (same doc + fields as lib/agentMemory.ts & NajeAgent.tsx:3286). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentMemorySheet(preview: Boolean, dismiss: () -> Unit, brandContext: JSONObject? = null) {
    val scope = rememberCoroutineScope()
    var lessons by remember { mutableStateOf<List<JSONObject>?>(if (preview) listOf(JSONObject().put("id", "l1").put("lesson", tr(R.string.ag_sample_lesson)).put("context", "manual")) else null) }
    var input by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        if (!preview) lessons = runCatching {
            ((runCatching { JSONObject(Backend.get("/api/agent/memory")).optJSONObject("memory") }.getOrNull()
                ?: Backend.fsGet("naje_agent_memory", Backend.uid!!)).optJSONArray("lessonsLearned") ?: JSONArray())
                .let { arr -> (0 until arr.length()).map { arr.getJSONObject(it) } }
        }.getOrDefault(emptyList())
    }
    fun save(next: List<JSONObject>) {
        lessons = next
        if (!preview) scope.launch {
            runCatching {
                Backend.call("/api/agent/memory", JSONObject().put("memory", JSONObject().put("userId", Backend.uid).put("lessonsLearned", JSONArray(next))))
            }.recoverCatching {
                Backend.fsPatch("naje_agent_memory", Backend.uid!!, JSONObject().put("userId", Backend.uid).put("lessonsLearned", JSONArray(next)).put("updatedAt", System.currentTimeMillis()))
            }
        }
    }
    ModalBottomSheet(dismiss, containerColor = Bar) {
        Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState())) {
            Text(tr(R.string.ag_memory), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text(tr(R.string.ag_memory_sub), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
            val bName = brandContext?.optString("brandName").orEmpty()
            if (bName.isNotBlank()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Raised)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(al("هوية هالمحادثة بس", "Current chat brand context"), color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(
                        listOf(bName, brandContext?.optString("industry").orEmpty()).filter { it.isNotBlank() }.joinToString(" · "),
                        color = Ink,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    brandContext?.optString("tone")?.takeIf { it.isNotBlank() }?.let {
                        Text(al("النبرة: $it", "Tone: $it"), color = Muted, fontSize = 12.sp)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text(tr(R.string.ag_lesson_ph), maxLines = 2) }, shape = RoundedCornerShape(12.dp))
                IconButton({
                    if (input.isNotBlank()) {
                        save(listOf(JSONObject().put("id", "lesson_${System.currentTimeMillis()}").put("context", "manual").put("lesson", input.trim()).put("createdAt", System.currentTimeMillis())) + lessons.orEmpty())
                        input = ""
                    }
                }) { Icon(Icons.Outlined.Add, null, tint = Ink) }
            }
            when {
                lessons == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { NajeThinking() }
                lessons!!.isEmpty() -> Text(tr(R.string.ag_no_lessons), color = Muted, modifier = Modifier.padding(top = 16.dp))
                else -> lessons!!.forEach { l ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
                        Text("—", color = Muted, modifier = Modifier.padding(end = 10.dp))
                        Text(l.optString("lesson"), color = Ink, modifier = Modifier.weight(1f))
                        IconButton({ save(lessons!!.filter { it.optString("id") != l.optString("id") }) }, Modifier.size(28.dp)) {
                            Icon(Icons.Outlined.Close, null, tint = Muted, modifier = Modifier.size(16.dp))
                        }
                    }
                    NajeDivider()
                }
            }
        }
    }
}

/** Drawer section: missions the server is still running for this user (survive app close). Tap → reopen its chat. */
@Composable
fun BackgroundRuns(preview: Boolean, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    var runs by remember {
        mutableStateOf<List<JSONObject>>(
            if (preview && PreviewFlags.screen == "history") listOf(
                JSONObject().put("_id", "p1").put("title", tr(R.string.bg_sample)).put("status", "executing").put("steps", JSONArray().put(JSONObject().put("status", "completed")).put(JSONObject().put("status", "running")).put(JSONObject())),
                JSONObject().put("_id", "p2").put("title", if (Lang.en) "Ad ready" else "الإعلان جاهز").put("status", "completed").put("chatId", "c1").put("steps", JSONArray().put(JSONObject().put("status", "completed")))
            ) else emptyList()
        )
    }
    var seen by remember { mutableStateOf(Prefs.seenCompletedRuns(ctx)) }
    LaunchedEffect(Unit) {
        if (!preview) while (true) {
            val all = runCatching { Backend.fsQuery("autonoma_missions", mapOf("ownerId" to (Backend.uid ?: return@LaunchedEffect)), 40) }.getOrDefault(emptyList())
            // Owner 11-20: zombie "executing" missions (their app run died) showed forever as «الخطوة ٣ من ٣» — settle them.
            all.forEach { settleStaleMission(it) }
            val active = all.filter { it.optString("status") in listOf("executing", "paused", "needs_input") }
            val unreadDone = all.filter { it.optString("status") == "completed" && it.optString("_id") !in seen }
            RunsDot.has = unreadDone.isNotEmpty()
            runs = (active + unreadDone).sortedByDescending { it.optLong("updatedAt") }.take(3)
            kotlinx.coroutines.delay(8000)
        }
    }
    if (runs.isEmpty()) return
    runs.take(5).forEach { r ->
        val st = r.optJSONArray("steps") ?: JSONArray()
        val done = (0 until st.length()).count { st.getJSONObject(it).optString("status") == "completed" }
        val completed = r.optString("status") == "completed"
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                val id = r.optString("_id")
                if (completed && id.isNotBlank()) {
                    Prefs.markRunSeen(ctx, id)
                    seen = Prefs.seenCompletedRuns(ctx)
                }
                r.optString("chatId").takeIf { it.isNotBlank() }?.let(onOpen)
            }.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (r.optString("status") == "executing") NajeThinking(14.dp)
            else if (completed) Icon(Icons.Outlined.CheckCircle, null, Modifier.size(14.dp), tint = Ink)
            else Icon(Icons.Outlined.PauseCircle, null, Modifier.size(14.dp), tint = Muted)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(r.optString("title"), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (completed) (if (Lang.en) "Ready — tap to open" else "جاهز — اضغط للفتح")
                    else r.optString("liveStatus").ifBlank { tr(R.string.bg_step, (done + 1).coerceAtMost(st.length().coerceAtLeast(1)), st.length().coerceAtLeast(1)) },
                    fontSize = 11.sp,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (completed) Box(Modifier.size(8.dp).clip(CircleShape).background(Vermilion))
        }
    }
}

/** Pure settle decision for a mission doc: the terminal status when the run is stale, null otherwise.
 *  "Stale" means still executing with no heartbeat write for 20 min. */
fun staleMissionTarget(d: JSONObject, now: Long = System.currentTimeMillis()): String? {
    if (d.optString("status") != "executing") return null
    val upd = d.optLong("updatedAt").takeIf { it > 0 } ?: d.optLong("createdAt").takeIf { it > 0 } ?: return null
    if (now - upd <= 20 * 60_000L) return null
    val ws = d.optJSONArray("steps") ?: JSONArray()
    val allDone = ws.length() > 0 && (0 until ws.length()).all { ws.optJSONObject(it)?.optString("status") == "completed" }
    return if (allDone) "completed" else "failed"
}

/** Only an app-driven Build mission ("platform": "android", or a blank legacy doc) may be settled here;
 *  server/web-driven missions are never failed by this client. "Executing" with no write for 20 min means
 *  that run died: reconcile with the server first (a mission the server kept alive must not be failed
 *  locally), then settle on the server, and only mutate the local doc when that write succeeds.
 *  Returns true if it changed. */
suspend fun settleStaleMission(d: JSONObject, now: Long = System.currentTimeMillis()): Boolean {
    if (d.optString("status") != "executing") return false
    val platform = d.optString("platform")
    if (platform.isNotBlank() && platform != "android") return false
    val id = d.optString("_id").ifBlank { d.optString("id") }
    val fresh = if (id.isNotBlank()) runCatching { Backend.fsGet("autonoma_missions", id) }.getOrNull() else null
    val doc = fresh ?: d
    if (fresh != null) {
        d.put("status", doc.optString("status"))
        d.put("updatedAt", doc.optLong("updatedAt"))
        doc.optJSONArray("steps")?.let { d.put("steps", it) }
    }
    val st = staleMissionTarget(doc, now) ?: return false
    if (id.isBlank()) { d.put("status", st); d.put("updatedAt", now); return true }
    val ok = runCatching { Backend.fsPatch("autonoma_missions", id, JSONObject().put("status", st).put("updatedAt", now)); true }.getOrDefault(false)
    if (!ok) return false
    d.put("status", st)
    d.put("updatedAt", now)
    return true
}
