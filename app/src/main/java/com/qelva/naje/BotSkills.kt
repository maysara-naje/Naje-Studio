package com.qelva.naje

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Naje Bot Skills Catalog, SKILL.md parser/formatter, Quarantine Status, and Version Rollback UI
 * (P05-03 official + user catalog with enable/disable, P05-04 user skills + quarantine, P05-07 versions + rollback).
 *
 * - Glass style (`Modifier.najeGlass`), Arabic-first RTL, English toggle (`!Lang.rtl`).
 * - Entry hidden unless `NAJE_BOT_*` feature flags are enabled by the server; shows Arabic «قريباً»
 *   whenever any server endpoint is missing or not enabled.
 * - Never displays model or vendor names (all dynamic copy passes through [sanitizeBotCopy]).
 */

private fun bs(ar: String, en: String): String = Loc.pick(ar, en)

// ── Skills Models (P05-03, P05-04, P05-07) ───────────────────────────────────

enum class BotSkillSource(
    val wire: String,
    val labelAr: String,
    val labelEn: String,
) {
    OFFICIAL("official", "رسمية", "Official"),
    USER("user", "مهاراتي", "My skill");

    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr, labelEn, en)

    companion object {
        fun fromWire(raw: String?, fallback: BotSkillSource = OFFICIAL): BotSkillSource =
            when (raw?.trim()?.lowercase()) {
                "official", "builtin", "system", "naje", "platform" -> OFFICIAL
                "user", "custom", "personal", "private", "mine" -> USER
                else -> fallback
            }
    }
}

enum class BotSkillCatalogFilter(
    val labelAr: String,
    val labelEn: String,
) {
    ALL("الكل", "All"),
    OFFICIAL("رسمية", "Official"),
    USER("مهاراتي", "My skills"),
    ENABLED("مفعّلة", "Enabled");

    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr, labelEn, en)

    @Composable
    fun accentColor(): Color = when (this) {
        ALL -> Ink
        OFFICIAL -> W.live
        USER -> W.amber
        ENABLED -> W.emerald
    }
}

enum class BotSkillQuarantineStatus(
    val wire: String,
    val labelAr: String,
    val labelEn: String,
    val detailAr: String,
    val detailEn: String,
) {
    PUBLISHED(
        wire = "published",
        labelAr = "معتمدة",
        labelEn = "Approved",
        detailAr = "اجتازت فحص الأمان وجاهزة للاستخدام في مساعدك.",
        detailEn = "Passed security review and ready for Assistant.",
    ),
    QUARANTINED(
        wire = "quarantined",
        labelAr = "قيد الحجر",
        labelEn = Loc.en("Quarantined"),
        detailAr = "المهارة في الحجر الأمني بانتظار اجتياز الفحص قبل التفعيل.",
        detailEn = "Skill is in security quarantine awaiting review before activation.",
    ),
    REJECTED(
        wire = "rejected",
        labelAr = "مرفوضة",
        labelEn = Loc.en("Rejected"),
        detailAr = "تم رفض المهارة لعدم اجتيازها فحص الأمان أو صحة الحقول.",
        detailEn = "Skill was rejected by security or schema validation.",
    ),
    SECURITY_ISSUE(
        wire = "security_issue",
        labelAr = "ملاحظات أمان",
        labelEn = Loc.en("Security issue"),
        detailAr = "توجد ملاحظات أمان يجب مراجعتها وتصحيحها قبل التفعيل.",
        detailEn = "Security findings must be reviewed and fixed before enabling.",
    ),
    IMPORTED(
        wire = "imported",
        labelAr = "مستوردة · آمنة",
        labelEn = Loc.en("Imported · Safe"),
        detailAr = "تم استيرادها واجتياز المراجعة الأمنية.",
        detailEn = "Imported and passed initial security review.",
    ),
    DRAFT(
        wire = "draft",
        labelAr = "مسودة",
        labelEn = Loc.en("Draft"),
        detailAr = "مسودة محفوظة في حسابك.",
        detailEn = "Saved draft in your account.",
    );

    /** True when the skill is allowed to be enabled/activated without failing quarantine. */
    val canActivate: Boolean
        get() = this != QUARANTINED && this != REJECTED && this != SECURITY_ISSUE

    fun label(en: Boolean = !Lang.rtl): String = Loc.pick(labelAr, labelEn, en)
    fun detail(en: Boolean = !Lang.rtl): String = Loc.pick(detailAr, detailEn, en)

    @Composable
    fun toneColor(): Color = when (this) {
        PUBLISHED, IMPORTED -> W.emerald
        QUARANTINED -> W.amber
        REJECTED, SECURITY_ISSUE -> W.rose
        DRAFT -> W.muted
    }

    fun icon(): ImageVector = when (this) {
        PUBLISHED, IMPORTED -> Icons.Outlined.VerifiedUser
        QUARANTINED -> Icons.Outlined.HourglassTop
        REJECTED, SECURITY_ISSUE -> Icons.Outlined.GppBad
        DRAFT -> Icons.Outlined.EditNote
    }

    companion object {
        fun fromWire(raw: String?, hasIssues: Boolean = false): BotSkillQuarantineStatus {
            val norm = raw?.trim()?.lowercase().orEmpty()
            return when (norm) {
                "published", "approved", "active", "verified", "ok", "passed", "clean" ->
                    if (hasIssues) SECURITY_ISSUE else PUBLISHED
                "quarantined", "quarantine", "pending", "pending_review", "reviewing" -> QUARANTINED
                "rejected", "blocked", "denied", "revoked" -> REJECTED
                "security_issue", "unsafe", "flagged" -> SECURITY_ISSUE
                "imported" -> if (hasIssues) SECURITY_ISSUE else IMPORTED
                "draft" -> if (hasIssues) SECURITY_ISSUE else DRAFT
                else -> if (hasIssues) SECURITY_ISSUE else PUBLISHED
            }
        }
    }
}

data class BotSkillQuarantineReport(
    val status: BotSkillQuarantineStatus,
    val errors: List<String> = emptyList(),
    val threats: List<String> = emptyList(),
    val reasons: List<String> = emptyList(),
    val checkedAt: Long = 0L,
) {
    val allFindings: List<String>
        get() = (threats + errors + reasons)
            .map { sanitizeBotCopy(it) }
            .filter { it.isNotBlank() }
            .distinct()
}

data class BotSkillVersion(
    val version: Int,
    val createdAt: Long = 0L,
    val note: String = "",
    val name: String = "",
    val whenText: String = "",
    val body: String = "",
    val tools: List<String> = emptyList(),
    val current: Boolean = false,
)

data class BotCatalogSkill(
    val id: String,
    val name: String,
    val title: String,
    val titleAr: String = "",
    val whenText: String,
    val description: String = "",
    val body: String = "",
    val tools: List<String> = emptyList(),
    val source: BotSkillSource = BotSkillSource.OFFICIAL,
    val enabled: Boolean = true,
    val version: Int = 1,
    val quarantineStatus: BotSkillQuarantineStatus = BotSkillQuarantineStatus.PUBLISHED,
    val quarantineErrors: List<String> = emptyList(),
    val quarantineThreats: List<String> = emptyList(),
    val versions: List<BotSkillVersion> = emptyList(),
    val namespace: String = "",
    val tags: List<String> = emptyList(),
    val estimatedCredits: Double = 0.0,
    val updatedAt: Long = 0L,
    val rawJson: JSONObject? = null,
) {
    fun displayTitle(en: Boolean = !Lang.rtl): String {
        val raw = if (en) title.ifBlank { titleAr.ifBlank { name } }
        else titleAr.ifBlank { title.ifBlank { name } }
        return sanitizeBotCopy(raw).ifBlank { name.ifBlank { id } }
    }

    fun displayWhen(en: Boolean = !Lang.rtl): String {
        val raw = if (en) description.ifBlank { whenText } else whenText.ifBlank { description }
        return sanitizeBotCopy(raw)
    }

    fun quarantineReport(): BotSkillQuarantineReport = BotSkillQuarantineReport(
        status = quarantineStatus,
        errors = quarantineErrors,
        threats = quarantineThreats,
        checkedAt = updatedAt,
    )

    fun toSkillMarkdown(): String = formatBotSkillMarkdown(
        name = name.ifBlank { id },
        whenText = whenText.ifBlank { description },
        body = body,
        tools = tools,
        version = version,
        title = titleAr.ifBlank { title },
    )
}

// ── SkillCreator paid-flow guards (pure, unit-tested) ──────────────────────────
// `JSONObject.optDouble(key)` without a default returns `Double.NaN` when the key is
// missing, and `JSONObject.put(key, NaN)` throws `JSONException`. These helpers keep
// every points read finite so quotes never display "NaN" and requests never crash.
fun JSONObject?.optFiniteDouble(key: String, default: Double = 0.0): Double {
    if (this == null) return default
    val v = optDouble(key, Double.NaN)
    return if (v.isFinite()) v else default
}

/** Billable `max_points` for `/skills/$id/tests/run`: finite and positive, else `0.0`. */
fun skillTestsMaxPoints(quote: JSONObject?): Double =
    quote.optFiniteDouble("max_points", 0.0).takeIf { it > 0.0 } ?: 0.0

/** Merge freshly planned test cases into the skill snapshot so tab switches keep them. */
fun mergeSkillEvals(skill: JSONObject, cases: JSONArray): JSONObject =
    JSONObject(skill.toString()).put("evals", cases)

/** Merge a `/trigger/optimize` response into the skill snapshot so tab switches keep it. */
fun mergeSkillTrigger(skill: JSONObject, trigger: JSONObject): JSONObject =
    JSONObject(skill.toString()).put("trigger", trigger)

/**
 * Next `botSkills` id list for an attach/detach toggle. Attach is idempotent
 * (no duplicates); detach drops every occurrence so one stale duplicate
 * can never keep the skill linked.
 */
fun nextBotSkills(current: List<String>, id: String, attach: Boolean): List<String> =
    if (attach) (current + id).distinct() else current.filter { it != id }

/** Next `bots` array for the skill snapshot after an attach/detach toggle. */
fun nextSkillBots(current: List<String>, bot: String, attach: Boolean): List<String> =
    if (attach) (current + bot).distinct() else current.filter { it != bot }

/**
 * Whether the bot-skill `Switch` stays interactive. A quarantined skill may
 * always be detached (`currentlyOn`), only attaching is blocked.
 */
fun canToggleBotSkill(canActivate: Boolean, currentlyOn: Boolean): Boolean =
    canActivate || currentlyOn

/** `PATCH /v1/skills/$id` body for adopting a tuned trigger description (`when` wins in UI). */
fun triggerDescriptionPatch(description: String, note: String): JSONObject =
    JSONObject().put("when", description).put("description", description).put("note", note)

// ── SKILL.md Parser, Formatter & Validator (P05-01, P05-04) ──────────────────

data class BotSkillMdDoc(
    val name: String = "",
    val title: String = "",
    val whenText: String = "",
    val description: String = "",
    val tools: List<String> = emptyList(),
    val version: Int = 1,
    val body: String = "",
)

data class BotSkillValidationResult(
    val valid: Boolean,
    val errorsAr: List<String> = emptyList(),
    val errorsEn: List<String> = emptyList(),
) {
    fun errors(en: Boolean = !Lang.rtl): List<String> = Loc.pick(errorsAr, errorsEn, en)
}

/** Normalizes a skill slug (`name`) matching server `clean()` conventions. */
fun sanitizeSkillSlug(raw: String): String {
    val norm = raw.trim()
        .lowercase(Locale.ROOT)
        .replace(Regex("""[^a-z0-9\u0600-\u06FF-]+"""), "-")
        .replace(Regex("""-+"""), "-")
        .trim('-')
        .take(64)
    return norm
}

/** Parses comma/Arabic-comma/newline separated tool names into clean distinct identifiers. */
fun parseSkillToolsInput(raw: String): List<String> =
    raw.split(Regex("""[,،\n]+"""))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(24)

/** Formats a skill into canonical `SKILL.md` YAML frontmatter + Markdown body (`P05-01`). */
fun formatBotSkillMarkdown(
    name: String,
    whenText: String,
    body: String,
    tools: List<String> = emptyList(),
    version: Int = 1,
    title: String = "",
): String {
    val cleanSlug = sanitizeSkillSlug(name).ifBlank { "my-skill" }
    val cleanWhen = whenText.replace(Regex("""[\r\n]+"""), " ").trim()
    val cleanTitle = title.replace(Regex("""[\r\n]+"""), " ").trim()
    val cleanTools = tools.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val safeVersion = version.coerceAtLeast(1)

    return buildString {
        appendLine("---")
        appendLine("name: $cleanSlug")
        if (cleanTitle.isNotEmpty() && cleanTitle != cleanSlug) {
            appendLine("title: ${yamlQuoteIfNeeded(cleanTitle)}")
        }
        appendLine("when: ${yamlQuoteIfNeeded(cleanWhen)}")
        appendLine("description: ${yamlQuoteIfNeeded(cleanWhen)}")
        if (cleanTools.isNotEmpty()) {
            appendLine("tools: [${cleanTools.joinToString(", ")}]")
        }
        appendLine("version: $safeVersion")
        appendLine("---")
        appendLine()
        append(body.trim())
    }
}

private fun yamlQuoteIfNeeded(v: String): String {
    if (v.isEmpty()) return "\"\""
    val needsQuotes = v.any { it in listOf(':', '#', '"', '\'', '[', ']', '{', '}') } || v.startsWith("-")
    return if (needsQuotes) "\"${v.replace("\\", "\\\\").replace("\"", "\\\"")}\"" else v
}

/** Parses `SKILL.md` (YAML frontmatter `name`, `title`, `when`, `description`, `tools`, `version` + body). */
fun parseBotSkillMarkdown(md: String): BotSkillMdDoc {
    val cleaned = md.removePrefix("\uFEFF")
    val match = Regex("""^---\s*\r?\n([\s\S]*?)\r?\n---\s*\r?\n?([\s\S]*)$""").find(cleaned)
        ?: return BotSkillMdDoc(body = cleaned.trim())

    val frontmatter = match.groupValues[1]
    val body = match.groupValues[2].trim()

    val scalars = linkedMapOf<String, String>()
    val listValues = linkedMapOf<String, MutableList<String>>()
    var currentKey = ""

    for (rawLine in frontmatter.lines()) {
        val listItem = Regex("""^\s*-\s+(.+)$""").find(rawLine)
        if (listItem != null && currentKey.isNotEmpty()) {
            val item = listItem.groupValues[1].trim().trim('"', '\'')
            if (item.isNotEmpty()) {
                listValues.getOrPut(currentKey) { mutableListOf() }.add(item)
            }
            continue
        }
        val kv = Regex("""^([A-Za-z_][\w-]*):\s*(.*)$""").find(rawLine)
        if (kv != null) {
            currentKey = kv.groupValues[1].lowercase(Locale.ROOT)
            val rawVal = kv.groupValues[2].trim()
            if (rawVal.startsWith("[") && rawVal.endsWith("]")) {
                val items = rawVal.removePrefix("[").removeSuffix("]")
                    .split(',')
                    .map { it.trim().trim('"', '\'') }
                    .filter { it.isNotEmpty() }
                listValues.getOrPut(currentKey) { mutableListOf() }.addAll(items)
            } else {
                val stripped = rawVal.removeSurrounding("\"").removeSurrounding("'")
                    .replace(Regex("""^[>|]-?\s*$"""), "")
                scalars[currentKey] = stripped
            }
        } else if (currentKey.isNotEmpty() && rawLine.startsWith(" ") || rawLine.startsWith("\t")) {
            val prev = scalars[currentKey].orEmpty()
            scalars[currentKey] = "$prev ${rawLine.trim()}".trim()
        }
    }

    val name = scalars["name"].orEmpty()
    val title = scalars["title"].orEmpty().ifBlank { name }
    val whenText = scalars["when"].orEmpty().ifBlank { scalars["description"].orEmpty() }
    val description = scalars["description"].orEmpty().ifBlank { whenText }
    val version = scalars["version"]?.removePrefix("v")?.toIntOrNull()?.coerceAtLeast(1) ?: 1
    val tools = (listValues["tools"] ?: scalars["tools"]?.let { parseSkillToolsInput(it) }.orEmpty())
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

    return BotSkillMdDoc(
        name = name,
        title = title,
        whenText = whenText,
        description = description,
        tools = tools,
        version = version,
        body = body,
    )
}

/** Validates required `SKILL.md` fields (`name`, `when`, `body`) before saving. */
fun validateBotSkillFields(
    name: String,
    whenText: String,
    body: String,
): BotSkillValidationResult {
    val errAr = mutableListOf<String>()
    val errEn = mutableListOf<String>()

    val slug = sanitizeSkillSlug(name)
    if (slug.length < 2) {
        errAr += "اكتب معرّف المهارة (name) بحرفين على الأقل."
        errEn += "Enter a skill name (at least 2 characters)."
    }
    if (whenText.trim().length < 8) {
        errAr += "وضح متى تشتغل المهارة (when) بـ ٨ أحرف على الأقل."
        errEn += "Describe when the skill triggers (at least 8 characters)."
    }
    if (body.trim().length < 12) {
        errAr += "اكتب تعليمات المهارة (body) بـ ١٢ حرفاً على الأقل."
        errEn += "Write the skill body instructions (at least 12 characters)."
    }
    return BotSkillValidationResult(
        valid = errAr.isEmpty(),
        errorsAr = errAr,
        errorsEn = errEn,
    )
}

// ── JSON Parsing & Pure State Reducers ───────────────────────────────────────

private fun JSONObject.skStr(vararg keys: String): String {
    for (k in keys) {
        val v = optString(k, "").trim()
        if (v.isNotEmpty() && v != "null") return v
    }
    return ""
}

private fun JSONArray?.skStrList(): List<String> {
    if (this == null) return emptyList()
    return buildList {
        for (i in 0 until length()) {
            val raw = opt(i)
            val s = when (raw) {
                is JSONObject -> raw.skStr("message", "text", "name", "reason")
                else -> raw?.toString()?.trim().orEmpty()
            }
            if (s.isNotEmpty() && s != "null") add(sanitizeBotCopy(s))
        }
    }
}

fun parseBotQuarantineReport(json: JSONObject): BotSkillQuarantineReport {
    val qObj = json.optJSONObject("quarantine") ?: json
    val errors = (qObj.optJSONArray("errors") ?: json.optJSONArray("errors")).skStrList()
    val threats = (qObj.optJSONArray("threats")
        ?: qObj.optJSONArray("security_issues")
        ?: qObj.optJSONArray("securityIssues")
        ?: json.optJSONArray("security_issues")
        ?: json.optJSONArray("securityIssues")
        ?: json.optJSONArray("threats")).skStrList()
    val reasons = (qObj.optJSONArray("reasons") ?: json.optJSONArray("reasons")).skStrList()
    val rawStatus = qObj.skStr("quarantineStatus", "quarantine_status", "status")
        .ifBlank { json.skStr("quarantineStatus", "quarantine_status", "status") }
    val status = BotSkillQuarantineStatus.fromWire(rawStatus, hasIssues = errors.isNotEmpty() || threats.isNotEmpty())
    val checkedAt = qObj.optLong("checkedAt", qObj.optLong("checked_at", json.optLong("updated_at", json.optLong("updatedAt", 0L))))
    return BotSkillQuarantineReport(
        status = status,
        errors = errors,
        threats = threats,
        reasons = reasons,
        checkedAt = checkedAt,
    )
}

fun parseBotSkillVersions(json: JSONObject, currentVersion: Int = 1): List<BotSkillVersion> {
    val arr = json.optJSONArray("versions")
        ?: json.optJSONArray("history")
        ?: json.optJSONArray("items")
        ?: json.optJSONArray("data")
        ?: JSONArray()
    val out = mutableListOf<BotSkillVersion>()
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val ver = obj.optInt("version", obj.optInt("versionNumber", obj.optInt("v", 0)))
        if (ver <= 0) continue
        val dataObj = obj.optJSONObject("data")
        val note = sanitizeBotCopy(obj.skStr("note", "summary", "changelog", "message"))
        val whenText = sanitizeBotCopy(
            obj.skStr("when", "description")
                .ifBlank { dataObj?.skStr("when", "description").orEmpty() },
        )
        val body = obj.skStr("body", "instructions_markdown")
            .ifBlank { dataObj?.skStr("body", "instructions_markdown").orEmpty() }
        val name = obj.skStr("name").ifBlank { dataObj?.skStr("name").orEmpty() }
        val tools = (obj.optJSONArray("tools") ?: dataObj?.optJSONArray("tools")).skStrList()
        val at = obj.optLong("at", obj.optLong("createdAt", obj.optLong("created_at", 0L)))
        out += BotSkillVersion(
            version = ver,
            createdAt = at,
            note = note,
            name = name,
            whenText = whenText,
            body = body,
            tools = tools,
            current = ver == currentVersion || obj.optBoolean("current", false),
        )
    }
    return out
        .distinctBy { it.version }
        .sortedByDescending { it.version }
}

fun parseBotCatalogSkill(
    json: JSONObject,
    defaultSource: BotSkillSource = BotSkillSource.OFFICIAL,
): BotCatalogSkill? {
    // Support legacy `/api/skills/discover` rows shaped `{ score, estimatedTotalCredits, skill: { skill: { id, name, ... } } }`
    val nestedOuter = json.optJSONObject("skill")
    val nestedInner = nestedOuter?.optJSONObject("skill")
    val core = nestedInner ?: nestedOuter ?: json

    val id = core.skStr("id", "skillId", "skill_id").ifBlank { json.skStr("id", "skillId") }
    if (id.isBlank()) return null

    val rawSkillMd = core.skStr("skill_md", "skillMd", "instructions_markdown")
        .ifBlank { nestedOuter?.skStr("instructions_markdown", "skill_md").orEmpty() }
    val parsedMd = if (rawSkillMd.startsWith("---")) parseBotSkillMarkdown(rawSkillMd) else null

    val name = core.skStr("name").ifBlank { parsedMd?.name.orEmpty() }.ifBlank { id }
    val title = core.skStr("title", "name").ifBlank { parsedMd?.title.orEmpty() }.ifBlank { name }
    val titleAr = core.skStr("name_ar", "title_ar", "titleAr").ifBlank { title }
    val whenText = core.skStr("when", "when_ar", "trigger_when", "description_ar", "description")
        .ifBlank { parsedMd?.whenText.orEmpty() }
    val description = core.skStr("description", "description_ar", "when")
        .ifBlank { parsedMd?.description.orEmpty() }
        .ifBlank { whenText }
    val body = core.skStr("body", "instructions_markdown")
        .ifBlank { nestedOuter?.skStr("instructions_markdown").orEmpty() }
        .ifBlank { parsedMd?.body.orEmpty() }

    val tools = (core.optJSONArray("tools")
        ?: json.optJSONArray("tools")
        ?: nestedOuter?.optJSONArray("tools")).skStrList()
        .ifEmpty { parsedMd?.tools.orEmpty() }

    val ns = core.skStr("namespace")
    val inferredSource = when {
        id.startsWith("us_") || ns.startsWith("user.") -> BotSkillSource.USER
        else -> defaultSource
    }
    val source = BotSkillSource.fromWire(
        json.skStr("source", "origin", "scope").ifBlank { core.skStr("source", "origin") },
        fallback = inferredSource,
    )

    val qReport = parseBotQuarantineReport(
        if (json.has("quarantine") || json.has("security_issues") || json.has("status")) json else core,
    )
    val version = core.optInt("version", json.optInt("version", parsedMd?.version ?: 1))
        .let { if (it > 0) it else 1 }
    val versions = parseBotSkillVersions(
        if (json.has("versions") || json.has("history")) json else core,
        currentVersion = version,
    )
    val enabledDefault = qReport.status.canActivate
    val enabled = when {
        json.has("enabled") -> json.optBoolean("enabled", enabledDefault)
        core.has("enabled") -> core.optBoolean("enabled", enabledDefault)
        else -> enabledDefault
    }
    val tags = (core.optJSONArray("tags") ?: json.optJSONArray("tags")).skStrList()
    val credits = json.optDouble("estimatedTotalCredits", core.optDouble("estimatedCredits", 0.0))
        .takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0
    val updatedAt = json.optLong("updated_at", json.optLong("updatedAt", core.optLong("updated_at", core.optLong("updatedAt", 0L))))

    return BotCatalogSkill(
        id = id,
        name = sanitizeBotCopy(name),
        title = sanitizeBotCopy(title),
        titleAr = sanitizeBotCopy(titleAr),
        whenText = sanitizeBotCopy(whenText),
        description = sanitizeBotCopy(description),
        body = sanitizeBotCopy(body),
        tools = tools,
        source = source,
        enabled = enabled && qReport.status.canActivate,
        version = version,
        quarantineStatus = qReport.status,
        quarantineErrors = qReport.errors,
        quarantineThreats = qReport.threats,
        versions = versions,
        namespace = ns,
        tags = tags,
        estimatedCredits = credits,
        updatedAt = updatedAt,
        rawJson = json,
    )
}

fun parseBotSkillList(
    json: JSONObject,
    defaultSource: BotSkillSource = BotSkillSource.OFFICIAL,
): List<BotCatalogSkill> {
    val out = linkedMapOf<String, BotCatalogSkill>()
    fun ingest(arr: JSONArray?, src: BotSkillSource) {
        if (arr == null) return
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            parseBotCatalogSkill(obj, defaultSource = src)?.let { out[it.id] = it }
        }
    }
    // Support combined `{ official: [...], user: [...] }` as well as flat `{ skills/results/data/items: [...] }`
    ingest(json.optJSONArray("official"), BotSkillSource.OFFICIAL)
    ingest(json.optJSONArray("user"), BotSkillSource.USER)
    ingest(json.optJSONArray("userSkills"), BotSkillSource.USER)
    ingest(
        json.optJSONArray("skills")
            ?: json.optJSONArray("results")
            ?: json.optJSONArray("data")
            ?: json.optJSONArray("items"),
        defaultSource,
    )
    return out.values.toList()
}

fun filterBotSkills(
    items: List<BotCatalogSkill>,
    filter: BotSkillCatalogFilter = BotSkillCatalogFilter.ALL,
    query: String = "",
): List<BotCatalogSkill> {
    val q = query.trim().lowercase(Locale.ROOT)
    return items.filter { item ->
        val matchesFilter = when (filter) {
            BotSkillCatalogFilter.ALL -> true
            BotSkillCatalogFilter.OFFICIAL -> item.source == BotSkillSource.OFFICIAL
            BotSkillCatalogFilter.USER -> item.source == BotSkillSource.USER
            BotSkillCatalogFilter.ENABLED -> item.enabled
        }
        val matchesQuery = q.isEmpty() ||
            item.name.lowercase(Locale.ROOT).contains(q) ||
            item.title.lowercase(Locale.ROOT).contains(q) ||
            item.titleAr.lowercase(Locale.ROOT).contains(q) ||
            item.whenText.lowercase(Locale.ROOT).contains(q) ||
            item.description.lowercase(Locale.ROOT).contains(q) ||
            item.tags.any { it.lowercase(Locale.ROOT).contains(q) } ||
            item.tools.any { it.lowercase(Locale.ROOT).contains(q) }
        matchesFilter && matchesQuery
    }
}

fun countBotSkillsByFilter(items: List<BotCatalogSkill>): Map<BotSkillCatalogFilter, Int> = mapOf(
    BotSkillCatalogFilter.ALL to items.size,
    BotSkillCatalogFilter.OFFICIAL to items.count { it.source == BotSkillSource.OFFICIAL },
    BotSkillCatalogFilter.USER to items.count { it.source == BotSkillSource.USER },
    BotSkillCatalogFilter.ENABLED to items.count { it.enabled },
)

fun applyBotSkillToggle(
    items: List<BotCatalogSkill>,
    skillId: String,
    enabled: Boolean,
): List<BotCatalogSkill> = items.map { item ->
    if (item.id == skillId) item.copy(enabled = enabled && item.quarantineStatus.canActivate) else item
}

private fun formatSkillTimestamp(tsMs: Long, en: Boolean): String {
    if (tsMs <= 0L) return ""
    val locale = Lang.locale
    return runCatching {
        SimpleDateFormat("d MMM · HH:mm", locale).format(Date(tsMs))
    }.getOrDefault("")
}

// ── Preview-only Sample Catalog (never used for real accounts) ───────────────

fun sampleBotSkillsCatalog(): List<BotCatalogSkill> = listOf(
    BotCatalogSkill(
        id = "official.computer",
        name = "computer",
        title = "Naje Computer",
        titleAr = "كمبيوتر ناجي",
        whenText = "عند تشغيل أوامر الطرفية، إدارة الملفات، أو تصفح المواقع على كمبيوتر ناجي.",
        description = Loc.en("Use when running shell commands, managing files, or controlling the browser on Naje Computer."),
        body = "# كمبيوتر ناجي\n\n1. تحقّق من جاهزية الجهاز قبل التنفيذ.\n2. استخدم أدوات الملفات والطرفية بمهلة واضحة.\n3. لا تنفّذ أي إجراء خارجي بدون موافقة المستخدم.",
        tools = listOf("shell", "files", "browser"),
        source = BotSkillSource.OFFICIAL,
        enabled = true,
        version = 1,
        quarantineStatus = BotSkillQuarantineStatus.PUBLISHED,
        tags = listOf("كمبيوتر", "ملفات"),
        updatedAt = 1764249600000L,
    ),
    BotCatalogSkill(
        id = "official.memory",
        name = "memory",
        title = Loc.en("Structured Memory"),
        titleAr = "الذاكرة المنظّمة",
        whenText = "عند تذكّر تفضيلات المستخدم أو البحث في القرارات السابقة وحفظ حقائق جديدة.",
        description = Loc.en("Use when recalling user preferences, past decisions, or saving new facts safely."),
        body = "# الذاكرة المنظّمة\n\n1. ابحث بالذاكرة قبل طرح أسئلة مكررة.\n2. لا تحفظ كلمات السر أو البطاقات في الذاكرة — وجّهها للخزنة.",
        tools = listOf("memory_recall", "memory_save"),
        source = BotSkillSource.OFFICIAL,
        enabled = true,
        version = 1,
        quarantineStatus = BotSkillQuarantineStatus.PUBLISHED,
        tags = listOf("ذاكرة", "تفضيلات"),
        updatedAt = 1764249500000L,
    ),
    BotCatalogSkill(
        id = "official.routines",
        name = "routines",
        title = Loc.en("Routines & Reminders"),
        titleAr = "الروتينات والتذكيرات",
        whenText = "عند طلب تذكير لمرة واحدة أو مهمة مجدولة يومية أو أسبوعية بتوقيت المستخدم.",
        description = Loc.en("Use for one-shot reminders, recurring cron routines, and scheduled digests."),
        body = "# الروتينات والتذكيرات\n\n1. تأكّد من المنطقة الزمنية للمستخدم.\n2. حدّد سقف التكلفة قبل جدولة أي روتين متكرر.",
        tools = listOf("schedule_routine", "set_routine"),
        source = BotSkillSource.OFFICIAL,
        enabled = true,
        version = 1,
        quarantineStatus = BotSkillQuarantineStatus.PUBLISHED,
        tags = listOf("جدولة", "تذكير"),
        updatedAt = 1764249400000L,
    ),
    BotCatalogSkill(
        id = "official.research",
        name = "research",
        title = Loc.en("Deep Research"),
        titleAr = "ناجي بحث عميق",
        whenText = "عند طلب بحث معمّق بتقرير موثّق ومصادر مرقّمة ومقارنات دقيقة.",
        description = Loc.en("Use for deep multi-source research reports with numbered citations."),
        body = "# ناجي بحث عميق\n\n1. ضع خطة بحث واضحة.\n2. وثّق كل معلومة برقم مصدر موثوق.",
        tools = listOf("web_search", "read_page"),
        source = BotSkillSource.OFFICIAL,
        enabled = false,
        version = 1,
        quarantineStatus = BotSkillQuarantineStatus.PUBLISHED,
        tags = listOf("بحث", "تقارير"),
        updatedAt = 1764249300000L,
    ),
    BotCatalogSkill(
        id = "us_1",
        name = "restaurant-replies",
        title = Loc.en("Restaurant replies"),
        titleAr = "ردود زباين المطعم",
        whenText = "عند الرد على رسائل أو شكاوى أو أسئلة زباين المطعم على إنستغرام والواتساب.",
        description = Loc.en("Use when replying to restaurant customer messages, complaints, or menu questions."),
        body = "# ردود زباين المطعم\n\n1. اقرأ رسالة الزبون وحدّد نوعها.\n2. رد بجملتين واضحتين وودّيتين.\n3. اطلب رقم الطلب قبل أي وعد بالتوصيل.",
        tools = listOf("read_skill"),
        source = BotSkillSource.USER,
        enabled = true,
        version = 2,
        quarantineStatus = BotSkillQuarantineStatus.PUBLISHED,
        versions = listOf(
            BotSkillVersion(version = 2, createdAt = 1764249000000L, note = "تقصير الرد وإضافة شرط رقم الطلب", current = true),
            BotSkillVersion(version = 1, createdAt = 1764162600000L, note = "أول نسخة", whenText = "الرد على زباين المطعم", body = "# ردود زباين المطعم\n\n1. رد بلطف."),
        ),
        tags = listOf("خدمة عملاء"),
        updatedAt = 1764249000000L,
    ),
    BotCatalogSkill(
        id = "us_quarantined",
        name = "external-webhook-helper",
        title = Loc.en("Webhook helper"),
        titleAr = "مساعد الروابط الخارجية",
        whenText = "عند استدعاء روابط خارجية لجلب بيانات الطلبات تلقائياً.",
        description = Loc.en("Fetches external order status via custom links."),
        body = "# مساعد الروابط الخارجية\n\nتحقق من قائمة النطاقات المسموحة أولاً.",
        tools = listOf("http_fetch"),
        source = BotSkillSource.USER,
        enabled = false,
        version = 1,
        quarantineStatus = BotSkillQuarantineStatus.QUARANTINED,
        quarantineThreats = listOf("بانتظار إكمال فحص الحجر الأمني للتعليمات الخارجية."),
        updatedAt = 1764200000000L,
    ),
)

// ── Reusable Shared Components (Entry Banner, Quarantine Card, Versions Card) ─

/**
 * Compact glass RTL entry banner to open the Bot Skills Catalog.
 * Caller must gate behind [BotFeatureFlags.skillsEnabled].
 */
@Composable
fun BotSkillsEntryBanner(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 16.dp, lift = 4.dp)
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("bot_skills_entry_banner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(W.live.copy(alpha = if (IsDark) 0.18f else 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = W.live,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bs("كتالوج المهارات", "Skills catalog"),
                color = Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = bs(
                    "المهارات الرسمية ومهاراتك مع التفعيل والتعطيل",
                    "Official & user skills with enable/disable",
                ),
                color = W.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (!Lang.rtl) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft,
            contentDescription = null,
            tint = W.muted,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** Compact pill displaying a skill's quarantine/review state. */
@Composable
fun BotSkillQuarantineBadge(
    status: BotSkillQuarantineStatus,
    modifier: Modifier = Modifier,
) {
    val color = status.toneColor()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = if (IsDark) 0.18f else 0.11f))
            .border(1.dp, color.copy(alpha = 0.32f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .testTag("skill_quarantine_badge_${status.wire}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = status.icon(),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(12.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = status.label(!Lang.rtl),
            color = color,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/**
 * Glass RTL card showing full quarantine status & security findings (`P05-04`).
 * Used inside `SkillCreator.kt` and skill detail preview.
 */
@Composable
fun BotSkillQuarantineCard(
    report: BotSkillQuarantineReport,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    onRefresh: (() -> Unit)? = null,
) {
    val color = report.status.toneColor()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = if (IsDark) 0.14f else 0.08f))
            .border(1.dp, color.copy(alpha = 0.34f), RoundedCornerShape(16.dp))
            .padding(12.dp)
            .testTag("skill_quarantine_card"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = report.status.icon(),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bs("حالة الفحص والحجر: ", "Quarantine status: ") + report.status.label(!Lang.rtl),
                    color = Ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = report.status.detail(!Lang.rtl),
                    color = W.muted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                )
            }
            if (onRefresh != null) {
                IconButton(
                    onClick = onRefresh,
                    enabled = !busy,
                    modifier = Modifier.size(32.dp),
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = color)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = bs("تحديث حالة الحجر", "Refresh quarantine status"),
                            tint = color,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
        val findings = report.allFindings
        if (findings.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(W.canvas.copy(alpha = if (IsDark) 0.55f else 0.72f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                findings.forEach { item ->
                    Text(
                        text = "• $item",
                        color = Ink,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
        }
    }
}

/**
 * Glass RTL version history + changelog + one-tap rollback card (`P05-07`).
 * Used inside `SkillCreator.kt` so every saved version can be inspected and restored cleanly.
 */
@Composable
fun BotSkillVersionsCard(
    currentVersion: Int,
    versions: List<BotSkillVersion>,
    modifier: Modifier = Modifier,
    rollingBackVersion: Int? = null,
    onRollback: (BotSkillVersion) -> Unit,
) {
    var confirmTarget by remember { mutableStateOf<BotSkillVersion?>(null) }
    var expandedVersion by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 16.dp, lift = 4.dp)
            .padding(14.dp)
            .testTag("skill_versions_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = bs("الإصدارات والاسترجاع", "Versions & rollback"),
                color = Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "v$currentVersion",
                color = W.emerald,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(W.emerald.copy(alpha = if (IsDark) 0.18f else 0.12f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }

        if (versions.isEmpty()) {
            Text(
                text = bs(
                    "هذه النسخة الأولى (v$currentVersion). كل تعديل جديد يُحفظ كإصدار يمكنك الرجوع إليه بضغطة.",
                    "This is the initial version (v$currentVersion). Every save creates a version you can roll back to in one tap.",
                ),
                color = W.muted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        } else {
            versions.forEach { ver ->
                val isCurrent = ver.current || ver.version == currentVersion
                val isBusy = rollingBackVersion == ver.version
                val isExpanded = expandedVersion == ver.version
                val hasSnapshot = ver.whenText.isNotBlank() || ver.body.isNotBlank()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .najeGlass(radius = 12.dp, lift = 0.dp, variant = NajeGlassVariant.WELL)
                        .clickable(enabled = hasSnapshot) {
                            expandedVersion = if (isExpanded) null else ver.version
                        }
                        .padding(10.dp)
                        .testTag("skill_version_row_${ver.version}"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "v${ver.version}",
                            color = if (isCurrent) W.emerald else Ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ver.note.ifBlank {
                                    if (isCurrent) bs("النسخة الحالية", "Current version")
                                    else bs("نسخة محفوظة", "Saved snapshot")
                                },
                                color = Ink,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val ts = formatSkillTimestamp(ver.createdAt, !Lang.rtl)
                            if (ts.isNotBlank()) {
                                Text(text = ts, color = W.muted, fontSize = 10.5.sp)
                            }
                        }
                        if (isCurrent) {
                            Text(
                                text = bs("الحالية", "Current"),
                                color = W.emerald,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(W.emerald.copy(alpha = if (IsDark) 0.16f else 0.10f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(W.ink)
                                    .clickable(enabled = rollingBackVersion == null) { confirmTarget = ver }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                    .testTag("skill_rollback_btn_${ver.version}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 2.dp, color = W.inverse)
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Restore,
                                        contentDescription = null,
                                        tint = W.inverse,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = bs("استرجاع", "Rollback"),
                                        color = W.inverse,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = isExpanded && hasSnapshot) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(W.canvas.copy(alpha = if (IsDark) 0.55f else 0.78f))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (ver.whenText.isNotBlank()) {
                                Text(
                                    text = bs("متى تشتغل: ", "When: ") + ver.whenText,
                                    color = Ink,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                )
                            }
                            if (ver.body.isNotBlank()) {
                                Text(
                                    text = ver.body.take(400),
                                    color = W.muted,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 15.sp,
                                    maxLines = 6,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    confirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmTarget = null },
            containerColor = W.groupedBg,
            title = {
                Text(
                    text = bs("استرجاع النسخة v${target.version}؟", "Roll back to v${target.version}?"),
                    color = Ink,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = bs(
                        "رح نرجّع محتوى المهارة إلى النسخة v${target.version} مع حفظ النسخة الحالية في السجل.",
                        "This restores the skill to v${target.version} while keeping your current version in history.",
                    ),
                    color = W.zinc700,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosen = target
                        confirmTarget = null
                        onRollback(chosen)
                    },
                ) {
                    Text(bs("استرجاع الآن", "Roll back"), color = Ink, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmTarget = null }) {
                    Text(bs("إلغاء", "Cancel"), color = W.muted)
                }
            },
        )
    }
}

/** Collapsible LTR-monospace preview of generated `SKILL.md` inside an RTL glass well. */
@Composable
fun BotSkillMdPreviewBox(
    markdown: String,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
) {
    val ctx = LocalContext.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 14.dp, lift = 0.dp, variant = NajeGlassVariant.WELL)
            .animateContentSize()
            .padding(12.dp)
            .testTag("skill_md_preview_box"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = W.muted,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = bs("معاينة SKILL.md", "Preview SKILL.md"),
                color = Ink,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("SKILL.md", markdown))
                    Toast.makeText(
                        ctx,
                        bs("انتسخ ملف SKILL.md", "SKILL.md copied"),
                        Toast.LENGTH_SHORT,
                    ).show()
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(bs("نسخ", "Copy"), color = Ink, fontSize = 11.5.sp)
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = W.muted,
                modifier = Modifier.size(18.dp),
            )
        }
        AnimatedVisibility(visible = expanded) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = markdown,
                    color = Ink,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 16.sp,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(W.canvas.copy(alpha = if (IsDark) 0.65f else 0.85f))
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp),
                )
            }
        }
    }
}

// ── Full Bot Skills Catalog Sheet (P05-03, P05-04) ───────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotSkillsCatalogSheet(
    preview: Boolean = false,
    botId: String? = null,
    history: JSONArray? = null,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var skills by remember { mutableStateOf(if (preview) sampleBotSkillsCatalog() else emptyList()) }
    var filter by remember { mutableStateOf(BotSkillCatalogFilter.ALL) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(!preview) }
    var comingSoon by remember { mutableStateOf(false) }
    var comingSoonMsg by remember { mutableStateOf<Pair<String, String>?>(null) }
    var bannerError by remember { mutableStateOf<BotArabicError?>(null) }
    var busyIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var inspecting by remember { mutableStateOf<BotCatalogSkill?>(null) }

    fun loadCatalog() {
        if (preview) return
        scope.launch {
            loading = true
            bannerError = null
            when (val res = BotApi.listBotSkillsCatalog(botId = botId)) {
                is BotApiResult.Success -> {
                    comingSoon = false
                    skills = res.data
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
        if (!preview) loadCatalog()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = W.groupedBg,
        dragHandle = { NajeGrabber() },
    ) {
        BotSkillsCatalogContent(
            skills = skills,
            filter = filter,
            query = query,
            loading = loading,
            comingSoon = comingSoon,
            comingSoonMsg = comingSoonMsg,
            bannerError = bannerError,
            busyIds = busyIds,
            onFilterChange = { filter = it },
            onQueryChange = { query = it },
            onRefresh = { if (preview) Toast.makeText(ctx, bs("المعاينة محلية — التحديث من الخادم بالجلسة الحقيقية.", "Preview is local — server refresh runs in the live session."), Toast.LENGTH_SHORT).show() else loadCatalog() },
            onCreateSkill = {
                onDismiss()
                SkillCreator.show(history = history, botId = botId)
            },
            onToggleSkill = { skill, nextEnabled ->
                if (!skill.quarantineStatus.canActivate) {
                    Toast.makeText(
                        ctx,
                        bs("لا يمكن تفعيل مهارة قبل اجتياز فحص الحجر الأمني.", "Cannot enable a skill before it passes quarantine."),
                        Toast.LENGTH_SHORT,
                    ).show()
                    return@BotSkillsCatalogContent
                }
                if (preview) {
                    skills = applyBotSkillToggle(skills, skill.id, nextEnabled)
                    return@BotSkillsCatalogContent
                }
                if (skill.id in busyIds) return@BotSkillsCatalogContent
                val prev = skills
                skills = applyBotSkillToggle(skills, skill.id, nextEnabled)
                busyIds = busyIds + skill.id
                bannerError = null
                scope.launch {
                    when (val res = BotApi.setBotSkillEnabled(skill.id, nextEnabled, skill.source, botId)) {
                        is BotApiResult.Success -> {
                            skills = applyBotSkillToggle(skills, skill.id, res.data)
                        }
                        is BotApiResult.ComingSoon -> {
                            skills = prev
                            Toast.makeText(
                                ctx,
                                Loc.pick(res.messageAr, res.messageEn),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                        is BotApiResult.Error -> {
                            skills = prev
                            bannerError = res.error
                        }
                    }
                    busyIds = busyIds - skill.id
                }
            },
            onInspectSkill = { skill -> inspecting = skill },
            onAttachToChat = { skill ->
                if (!skill.quarantineStatus.canActivate) {
                    Toast.makeText(
                        ctx,
                        bs("المهارة في الحجر الأمني ولا يمكن ربطها حالياً.", "This skill is quarantined and cannot be attached yet."),
                        Toast.LENGTH_SHORT,
                    ).show()
                    return@BotSkillsCatalogContent
                }
                ActiveSkill.id = skill.id
                ActiveSkill.name = skill.displayTitle(!Lang.rtl)
                Toast.makeText(
                    ctx,
                    bs("انضافت المهارة لرسائلك الجاية", "Skill attached to your next messages"),
                    Toast.LENGTH_SHORT,
                ).show()
                onDismiss()
            },
            onEditUserSkill = { skill ->
                onDismiss()
                SkillCreator.showSkill(skill.id, history = history, botId = botId)
            },
        )
    }

    inspecting?.let { skill ->
        BotSkillInspectDialog(
            skill = skill,
            onDismiss = { inspecting = null },
            onAttach = {
                inspecting = null
                ActiveSkill.id = skill.id
                ActiveSkill.name = skill.displayTitle(!Lang.rtl)
                Toast.makeText(
                    ctx,
                    bs("انضافت المهارة لرسائلك الجاية", "Skill attached to your next messages"),
                    Toast.LENGTH_SHORT,
                ).show()
                onDismiss()
            },
            onEdit = if (skill.source == BotSkillSource.USER) {
                {
                    inspecting = null
                    onDismiss()
                    SkillCreator.showSkill(skill.id, history = history, botId = botId)
                }
            } else null,
        )
    }
}

/** Pure, Compose-testable Skills Catalog body (`P05-03`, `P05-04`). */
@Composable
fun BotSkillsCatalogContent(
    skills: List<BotCatalogSkill>,
    filter: BotSkillCatalogFilter,
    query: String,
    loading: Boolean,
    comingSoon: Boolean,
    comingSoonMsg: Pair<String, String>?,
    bannerError: BotArabicError?,
    busyIds: Set<String>,
    onFilterChange: (BotSkillCatalogFilter) -> Unit,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onCreateSkill: () -> Unit,
    onToggleSkill: (BotCatalogSkill, Boolean) -> Unit,
    onInspectSkill: (BotCatalogSkill) -> Unit,
    onAttachToChat: (BotCatalogSkill) -> Unit,
    onEditUserSkill: (BotCatalogSkill) -> Unit,
    modifier: Modifier = Modifier,
) {
    val counts = remember(skills) { countBotSkillsByFilter(skills) }
    val filtered = remember(skills, filter, query) { filterBotSkills(skills, filter, query) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp)
            .testTag("bot_skills_catalog_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ── Header ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bs("كتالوج المهارات", "Skills catalog"),
                    color = Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = bs(
                        "المهارات الرسمية ومهاراتك الخاصة — فعّل ما يناسبك",
                        "Official & personal skills — enable what you need",
                    ),
                    color = W.muted,
                    fontSize = 12.sp,
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(W.ink)
                    .clickable(onClick = onCreateSkill)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("bot_skills_create_btn"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, tint = W.inverse, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = bs("مهارة جديدة", "New skill"),
                    color = W.inverse,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            IconButton(onClick = onRefresh, enabled = !loading, modifier = Modifier.floatingCircle()) {
                Icon(Icons.Outlined.Refresh, contentDescription = bs("تحديث", "Refresh"), tint = Ink)
            }
        }

        // ── Search well ──
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bot_skills_search_input"),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = W.muted) },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = bs("مسح", "Clear"), tint = W.muted)
                    }
                }
            } else null,
            placeholder = {
                Text(
                    text = bs("ابحث في المهارات الرسمية ومهاراتك…", "Search official & user skills…"),
                    color = W.muted,
                    fontSize = 13.sp,
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = W.ink,
                unfocusedBorderColor = W.line,
            ),
        )

        // ── Filter pills with live counts ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BotSkillCatalogFilter.entries.forEach { f ->
                BotFilterPill(
                    label = "${f.label(!Lang.rtl)} (${counts[f] ?: 0})",
                    selected = filter == f,
                    accent = f.accentColor(),
                    onClick = { onFilterChange(f) },
                    modifier = Modifier.testTag("bot_skills_filter_${f.name.lowercase()}"),
                )
            }
        }

        if (loading && skills.isEmpty() && !comingSoon) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(999.dp)),
                color = Ink,
                trackColor = W.zinc100,
            )
        }

        bannerError?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(W.rose.copy(alpha = if (IsDark) 0.15f else 0.08f))
                    .border(1.dp, W.rose.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = W.rose, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(err.message(!Lang.rtl), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(err.nextStep(!Lang.rtl), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }

        when {
            comingSoon -> {
                BotComingSoonCard(
                    messageAr = comingSoonMsg?.first ?: "كتالوج مهارات مساعدك قريباً على حسابك.",
                    messageEn = comingSoonMsg?.second ?: Loc.en("Your Assistant skills catalog is coming soon."),
                )
            }
            !loading && filtered.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .najeGlass(radius = 18.dp, lift = 4.dp)
                        .padding(20.dp)
                        .testTag("bot_skills_empty_state"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = W.muted, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (skills.isEmpty()) bs("لا توجد مهارات متاحة حالياً", "No skills available yet")
                        else bs("لا توجد مهارات تطابق البحث أو الفلتر", "No skills match your search or filter"),
                        color = Ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = bs("يمكنك إنشاء مهارة جديدة بصيغة SKILL.md من صانع المهارات.", "Create a new SKILL.md skill from Skill Creator."),
                        color = W.muted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            else -> {
                filtered.forEach { skill ->
                    BotSkillCatalogCard(
                        skill = skill,
                        busy = skill.id in busyIds,
                        onToggle = { next -> onToggleSkill(skill, next) },
                        onClick = { onInspectSkill(skill) },
                        onAttach = { onAttachToChat(skill) },
                        onEdit = if (skill.source == BotSkillSource.USER) {
                            { onEditUserSkill(skill) }
                        } else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun BotSkillCatalogCard(
    skill: BotCatalogSkill,
    busy: Boolean,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    onAttach: () -> Unit,
    onEdit: (() -> Unit)?,
) {
    val sourceColor = if (skill.source == BotSkillSource.OFFICIAL) W.live else W.amber
    val canActivate = skill.quarantineStatus.canActivate

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 6.dp)
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("bot_skill_card_${skill.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = skill.source.label(!Lang.rtl),
                        color = sourceColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(sourceColor.copy(alpha = if (IsDark) 0.18f else 0.11f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                    Text(
                        text = "v${skill.version}",
                        color = W.muted,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    if (skill.source == BotSkillSource.USER || !canActivate) {
                        BotSkillQuarantineBadge(status = skill.quarantineStatus)
                    }
                }
                Text(
                    text = skill.displayTitle(!Lang.rtl),
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = skill.enabled,
                onCheckedChange = { onToggle(it) },
                enabled = !busy && canActivate,
                modifier = Modifier.testTag("bot_skill_toggle_${skill.id}"),
                colors = SwitchDefaults.colors(
                    checkedTrackColor = NajeAccent.color,
                    checkedThumbColor = NajeAccent.onColor,
                    uncheckedBorderColor = W.line,
                ),
            )
        }

        val whenSummary = skill.displayWhen(!Lang.rtl)
        if (whenSummary.isNotBlank()) {
            Text(
                text = whenSummary,
                color = W.muted,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!canActivate) {
            val warn = skill.quarantineThreats.firstOrNull()
                ?: skill.quarantineErrors.firstOrNull()
                ?: skill.quarantineStatus.detail(!Lang.rtl)
            Text(
                text = warn,
                color = skill.quarantineStatus.toneColor(),
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                skill.tools.take(4).forEach { tool ->
                    Text(
                        text = localizeBotToolName(tool, !Lang.rtl),
                        color = W.zinc700,
                        fontSize = 10.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(W.zinc100)
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
            if (onEdit != null) {
                TextButton(
                    onClick = onEdit,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(bs("تعديل", "Edit"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
            if (canActivate) {
                TextButton(
                    onClick = onAttach,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(bs("استخدام", "Use"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun BotSkillInspectDialog(
    skill: BotCatalogSkill,
    onDismiss: () -> Unit,
    onAttach: () -> Unit,
    onEdit: (() -> Unit)?,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = skill.displayTitle(!Lang.rtl),
                    color = Ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${skill.name} · v${skill.version}",
                        color = W.muted,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    BotSkillQuarantineBadge(status = skill.quarantineStatus)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (skill.source == BotSkillSource.USER || !skill.quarantineStatus.canActivate) {
                    BotSkillQuarantineCard(report = skill.quarantineReport())
                }
                if (skill.displayWhen(!Lang.rtl).isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(bs("متى تشتغل (when)", "When it triggers"), color = W.muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(skill.displayWhen(!Lang.rtl), color = Ink, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
                if (skill.tools.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(bs("الأدوات", "Tools"), color = W.muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = skill.tools.joinToString(" · ") { localizeBotToolName(it, !Lang.rtl) },
                            color = Ink,
                            fontSize = 12.5.sp,
                        )
                    }
                }
                if (skill.body.isNotBlank()) {
                    BotSkillMdPreviewBox(markdown = skill.toSkillMarkdown(), initiallyExpanded = true)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (onEdit != null) {
                    TextButton(onClick = onEdit) {
                        Text(bs("فتح بالصانع", "Open in creator"), color = Ink)
                    }
                }
                if (skill.quarantineStatus.canActivate) {
                    TextButton(onClick = onAttach) {
                        Text(bs("استخدام بالدردشة", "Use in chat"), color = Ink, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(bs("إغلاق", "Close"), color = W.muted)
            }
        },
    )
}
