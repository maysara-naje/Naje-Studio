package com.qelva.naje

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Naje Bot connectors screen (P07-03 catalog, P07-02 OAuth return, P07-10 per-tool consent, P07-11 health badge).
 *
 * - Glass style (`Modifier.najeGlass`), Arabic-first RTL, English toggle (`!Lang.rtl`).
 * - Entry hidden unless the server reports a `NAJE_BOT_*` flag; any missing endpoint shows an Arabic «قريباً»
 *   state — never a crash.
 * - Tokens never touch the device: the server keeps them (encrypted). The app only opens the provider's
 *   sign-in page and receives a status deep link back.
 * - All dynamic copy passes through [sanitizeBotCopy] so no model/vendor names reach the user.
 */

private fun bc(ar: String, en: String): String = Loc.pick(ar, en)

// ── Status (P07-03 / P07-11) ─────────────────────────────────────────────────

enum class BotConnectorStatus(val wire: String) {
    CONNECTED("connected"),
    NEEDS_AUTH("needs_auth"),
    ERROR("error"),
    COMING_SOON("coming_soon");

    /** Badge copy. Arabic labels match the plan wording: متصل / بده ربط / خطأ. */
    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        CONNECTED -> Loc.pick("متصل", "Connected", en)
        NEEDS_AUTH -> Loc.pick("بده ربط", "Needs sign-in", en)
        ERROR -> Loc.pick("خطأ", "Error", en)
        COMING_SOON -> Loc.pick("قريباً", "Coming soon", en)
    }

    /** Sort weight: problems first so the red badge is never buried. */
    internal val sortRank: Int
        get() = when (this) {
            ERROR -> 0
            CONNECTED -> 1
            NEEDS_AUTH -> 2
            COMING_SOON -> 3
        }

    companion object {
        private val CONNECTED_WIRES = setOf("connected", "active", "ok", "healthy", "linked", "ready", "authorized")
        private val ERROR_WIRES = setOf(
            "error", "failed", "failure", "expired", "token_expired", "unhealthy", "invalid", "invalid_grant",
            "needs_reauth", "reauth", "reauth_required", "auth_error", "degraded", "refresh_failed",
        )
        private val SOON_WIRES = setOf("coming_soon", "soon", "unavailable", "not_enabled", "disabled")

        fun fromWire(raw: String?, connectedFlag: Boolean? = null): BotConnectorStatus {
            val norm = raw?.trim()?.lowercase()?.replace('-', '_')?.replace(' ', '_').orEmpty()
            return when {
                norm in CONNECTED_WIRES -> CONNECTED
                norm in ERROR_WIRES -> ERROR
                norm in SOON_WIRES -> COMING_SOON
                norm.isEmpty() && connectedFlag == true -> CONNECTED
                else -> NEEDS_AUTH
            }
        }
    }
}

// ── Per-tool consent policy (P07-10) ────────────────────────────────────────

enum class BotToolPolicy(val wire: String) {
    ALLOW("allow"),
    ASK("ask"),
    DENY("deny");

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        ALLOW -> Loc.pick("اسمح", "Allow", en)
        ASK -> Loc.pick("اسألني", "Ask", en)
        DENY -> Loc.pick("امنع", "Deny", en)
    }

    fun hint(en: Boolean = !Lang.rtl): String = when (this) {
        ALLOW -> Loc.pick("المساعد بيستخدم الأداة بدون ما يسألك.", "The assistant uses this tool without asking.", en)
        ASK -> Loc.pick("المساعد بيسألك قبل كل استخدام.", "The assistant asks you before every use.", en)
        DENY -> Loc.pick("المساعد ما بيقدر يستخدم هالأداة أبداً.", "The assistant can never use this tool.", en)
    }

    companion object {
        fun fromWire(raw: String?, fallback: BotToolPolicy = ASK): BotToolPolicy {
            return when (raw?.trim()?.lowercase()) {
                "allow", "allowed", "always", "auto", "on", "yes" -> ALLOW
                "ask", "prompt", "confirm", "approval", "approve" -> ASK
                "deny", "denied", "block", "blocked", "never", "off", "no" -> DENY
                else -> fallback
            }
        }
    }
}

// ── Models ───────────────────────────────────────────────────────────────────

data class BotConnectorTool(
    val name: String,
    val titleAr: String,
    val titleEn: String,
    val descriptionAr: String = "",
    val descriptionEn: String = "",
    /** True when the tool changes something outside (send, create, comment…). */
    val write: Boolean = false,
    val policy: BotToolPolicy = if (write) BotToolPolicy.ASK else BotToolPolicy.ALLOW,
) {
    fun title(en: Boolean = !Lang.rtl): String =
        sanitizeBotCopy(Loc.pick(titleAr, titleEn, en)).ifBlank { name }

    fun description(en: Boolean = !Lang.rtl): String =
        sanitizeBotCopy(Loc.pick(descriptionAr, descriptionEn, en))
}

/** One selectable service inside a multi-service connector (Google Workspace). */
data class BotConnectorService(
    val id: String,
    val status: BotConnectorStatus = BotConnectorStatus.NEEDS_AUTH,
)

data class BotConnector(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val descriptionAr: String = "",
    val descriptionEn: String = "",
    val keywords: List<String> = emptyList(),
    val scopesAr: List<String> = emptyList(),
    val scopesEn: List<String> = emptyList(),
    val status: BotConnectorStatus = BotConnectorStatus.NEEDS_AUTH,
    val accountLabel: String? = null,
    val errorAr: String? = null,
    val errorEn: String? = null,
    val expiresAt: Long = 0L,
    val lastCheckedAt: Long = 0L,
    val tools: List<BotConnectorTool> = emptyList(),
    val authKind: String = "oauth",
    /** Per-service state for multi-service connectors (empty for single-service ones). */
    val services: List<BotConnectorService> = emptyList(),
) {
    val isConnected: Boolean get() = status == BotConnectorStatus.CONNECTED

    val isWorkspace: Boolean get() = id == BotWorkspaceServices.CONNECTOR_ID

    /** Services the server reports as already linked. */
    val connectedServiceIds: Set<String>
        get() = services.filter { it.status == BotConnectorStatus.CONNECTED }.map { it.id }.toSet()

    fun serviceStatus(serviceId: String): BotConnectorStatus =
        services.firstOrNull { it.id == serviceId }?.status ?: BotConnectorStatus.NEEDS_AUTH

    /** Red badge (P07-11): expired token or failing health check. */
    val needsAttention: Boolean get() = status == BotConnectorStatus.ERROR

    fun displayName(en: Boolean = !Lang.rtl): String =
        sanitizeBotCopy(Loc.pick(nameAr, nameEn, en)).ifBlank { id }

    fun displayDescription(en: Boolean = !Lang.rtl): String =
        sanitizeBotCopy(Loc.pick(descriptionAr, descriptionEn, en))

    fun displayScopes(en: Boolean = !Lang.rtl): List<String> =
        (if (en) scopesEn.ifEmpty { scopesAr } else scopesAr.ifEmpty { scopesEn })
            .map { sanitizeBotCopy(it) }
            .filter { it.isNotBlank() }

    fun displayError(en: Boolean = !Lang.rtl): String {
        val raw = if (en) errorEn?.ifBlank { null } ?: errorAr else errorAr?.ifBlank { null } ?: errorEn
        val clean = sanitizeBotCopy(raw)
        if (clean.isNotBlank()) return clean
        return Loc.pick("انتهت صلاحية الربط أو صار خطأ. اربط من جديد لتكمّل.", "The connection expired or failed. Reconnect to keep using it.", en)
    }
}

// ── Google Workspace services (one connector, pick-what-you-need) ──────────
// Server contract: connector id `google-workspace`; the catalog returns
// `services` with a status per service; connect accepts `{services:[…]}` and
// only the selected services are linked. Visible names stay generic
// (البريد/الدرايف/…) — no vendor/model names beyond the connector label.

data class BotWorkspaceServiceSpec(
    val id: String,
    val aliases: Set<String>,
    val nameAr: String,
    val nameEn: String,
    val permissionAr: String,
    val permissionEn: String,
)

object BotWorkspaceServices {
    const val CONNECTOR_ID = "google-workspace"

    val specs: List<BotWorkspaceServiceSpec> = listOf(
        BotWorkspaceServiceSpec(
            id = "gmail", aliases = setOf("gmail", "mail", "email", "google_mail", "inbox"),
            nameAr = "البريد", nameEn = "Mail",
            permissionAr = "بحث وقراءة الرسائل وكتابة مسودات. الإرسال بس بموافقتك.",
            permissionEn = "Search, read and draft emails. Sending only with your approval.",
        ),
        BotWorkspaceServiceSpec(
            id = "drive", aliases = setOf("drive", "google_drive", "gdrive", "files"),
            nameAr = "الدرايف", nameEn = "Drive",
            permissionAr = "إيجاد ملفاتك وقراءتها ورفع ملفات جديدة.",
            permissionEn = "Find and read your files, and upload new ones.",
        ),
        BotWorkspaceServiceSpec(
            id = "docs", aliases = setOf("docs", "google_docs", "documents", "document"),
            nameAr = "المستندات", nameEn = "Docs",
            permissionAr = "قراءة مستنداتك وإنشاء مستندات جديدة وتعديلها بموافقتك.",
            permissionEn = "Read your documents; create and edit them with your approval.",
        ),
        BotWorkspaceServiceSpec(
            id = "sheets", aliases = setOf("sheets", "google_sheets", "spreadsheets", "spreadsheet"),
            nameAr = "الجداول", nameEn = "Sheets",
            permissionAr = "قراءة جداولك وإنشاء جداول جديدة وتعديلها بموافقتك.",
            permissionEn = "Read your spreadsheets; create and edit them with your approval.",
        ),
        BotWorkspaceServiceSpec(
            id = "slides", aliases = setOf("slides", "google_slides", "presentations", "presentation"),
            nameAr = "العروض", nameEn = "Slides",
            permissionAr = "قراءة عروضك التقديمية وإنشاء عروض جديدة وتعديلها بموافقتك.",
            permissionEn = "Read your presentations; create and edit them with your approval.",
        ),
        BotWorkspaceServiceSpec(
            id = "calendar", aliases = setOf("calendar", "google_calendar", "gcal", "cal"),
            nameAr = "التقويم", nameEn = "Calendar",
            permissionAr = "قراءة مواعيدك واقتراح أوقات، وإنشاء موعد بموافقتك.",
            permissionEn = "Read your events, suggest times, and create events with approval.",
        ),
        BotWorkspaceServiceSpec(
            id = "contacts", aliases = setOf("contacts", "google_contacts", "people", "address_book"),
            nameAr = "جهات الاتصال", nameEn = "Contacts",
            permissionAr = "البحث بجهات اتصالك وقراءتها لتعبئة الأسماء والعناوين.",
            permissionEn = "Search and read your contacts to fill in names and addresses.",
        ),
        BotWorkspaceServiceSpec(
            id = "tasks", aliases = setOf("tasks", "google_tasks", "task", "todos", "to_do"),
            nameAr = "المهام", nameEn = "Tasks",
            permissionAr = "قراءة مهامك وإضافة مهام جديدة وإتمامها بموافقتك.",
            permissionEn = "Read your tasks; add and complete them with your approval.",
        ),
    )

    val ids: List<String> get() = specs.map { it.id }

    /** Canonical service id for any wire spelling, or null when not a Workspace service. */
    fun canonicalId(raw: String?): String? {
        val norm = raw?.trim()?.lowercase()?.replace('-', '_')?.replace(' ', '_').orEmpty()
        if (norm.isEmpty()) return null
        return specs.firstOrNull { norm == it.id || norm in it.aliases }?.id
    }

    fun spec(id: String?): BotWorkspaceServiceSpec? =
        canonicalId(id)?.let { canonical -> specs.firstOrNull { it.id == canonical } }

    /** True when [raw] names the Workspace connector itself (not one service). */
    fun isConnectorId(raw: String?): Boolean {
        val norm = raw?.trim()?.lowercase()?.replace('-', '_')?.replace(' ', '_').orEmpty()
        return norm in setOf("google_workspace", "workspace", "google", "googleworkspace", "gworkspace")
    }

    /** Keeps only known service ids, in catalog order, deduped. */
    fun sanitize(raw: Iterable<String>): List<String> {
        val wanted = raw.mapNotNull { canonicalId(it) }.toSet()
        return ids.filter { it in wanted }
    }
}

// ── Built-in catalog: localized names, Arabic search keywords, default tools ─

data class BotConnectorSpec(
    val id: String,
    val aliases: Set<String>,
    val nameAr: String,
    val nameEn: String,
    val descriptionAr: String,
    val descriptionEn: String,
    val keywords: List<String>,
    val scopesAr: List<String>,
    val scopesEn: List<String>,
    val tools: List<BotConnectorTool>,
)

object BotConnectorCatalog {
    private fun tool(name: String, ar: String, en: String, write: Boolean = false) =
        BotConnectorTool(name = name, titleAr = ar, titleEn = en, write = write)

    val specs: List<BotConnectorSpec> = listOf(
        BotConnectorSpec(
            id = BotWorkspaceServices.CONNECTOR_ID,
            aliases = setOf("google_workspace", "workspace", "google", "googleworkspace", "gworkspace"),
            nameAr = "Google Workspace",
            nameEn = "Google Workspace",
            descriptionAr = "بريدك وملفاتك ومواعيدك بمكان واحد — اربط بس الخدمات إلي بتحتاجها.",
            descriptionEn = "Your mail, files and calendar in one place — connect only the services you need.",
            keywords = listOf(
                "بريد", "ايميل", "إيميل", "درايف", "ملفات", "مستندات", "جداول", "عروض", "تقويم",
                "مواعيد", "جهات اتصال", "مهام", "workspace", "mail", "drive", "docs", "sheets",
                "slides", "calendar", "contacts", "tasks",
            ),
            scopesAr = BotWorkspaceServices.specs.map { it.nameAr },
            scopesEn = BotWorkspaceServices.specs.map { it.nameEn },
            tools = listOf(
                tool("gmail.search", "بحث بالرسائل", "Search messages"),
                tool("gmail.send", "إرسال رسالة", "Send a message", write = true),
                tool("drive.search", "بحث بالملفات", "Search files"),
                tool("drive.create", "رفع ملف", "Upload a file", write = true),
                tool("docs.read", "قراءة مستند", "Read a document"),
                tool("docs.create", "إنشاء مستند", "Create a document", write = true),
                tool("sheets.read", "قراءة جدول", "Read a spreadsheet"),
                tool("sheets.create", "إنشاء جدول", "Create a spreadsheet", write = true),
                tool("slides.read", "قراءة عرض", "Read a presentation"),
                tool("slides.create", "إنشاء عرض", "Create a presentation", write = true),
                tool("calendar.list", "قراءة المواعيد", "List events"),
                tool("calendar.create", "إنشاء موعد", "Create an event", write = true),
                tool("contacts.search", "بحث بجهات الاتصال", "Search contacts"),
                tool("tasks.list", "قراءة المهام", "List tasks"),
                tool("tasks.create", "إضافة مهمة", "Add a task", write = true),
            ),
        ),
        BotConnectorSpec(
            id = "mail",
            aliases = setOf("mail", "email", "gmail", "google_mail", "inbox"),
            nameAr = "البريد",
            nameEn = "Mail",
            descriptionAr = "بحث وقراءة الرسائل وكتابة مسودات. الإرسال بس بموافقتك.",
            descriptionEn = Loc.en("Search, read and draft emails. Sending only with your approval."),
            keywords = listOf("بريد", "ايميل", "إيميل", "رسائل", "فاتورة", "mail", "email", "inbox"),
            scopesAr = listOf("قراءة الرسائل", "كتابة مسودات"),
            scopesEn = listOf(Loc.en("Read messages"), Loc.en("Write drafts")),
            tools = listOf(
                tool("mail.search", "بحث بالرسائل", "Search messages"),
                tool("mail.read", "قراءة رسالة", "Read a message"),
                tool("mail.draft", "كتابة مسودة", "Write a draft", write = true),
                tool("mail.send", "إرسال رسالة", "Send a message", write = true),
            ),
        ),
        BotConnectorSpec(
            id = "drive",
            aliases = setOf("drive", "google_drive", "gdrive", "docs", "google_docs", "files"),
            nameAr = "الدرايف والمستندات",
            nameEn = "Drive & Docs",
            descriptionAr = "إيجاد الملفات وقراءتها وإنشاء مستندات جديدة.",
            descriptionEn = Loc.en("Find, read and create files and documents."),
            keywords = listOf("درايف", "ملفات", "مستندات", "مستند", "drive", "docs", "files"),
            scopesAr = listOf("قراءة الملفات", "إنشاء مستندات"),
            scopesEn = listOf("Read files", "Create documents"),
            tools = listOf(
                tool("drive.search", "بحث بالملفات", "Search files"),
                tool("drive.read", "قراءة ملف", "Read a file"),
                tool("drive.create", "إنشاء مستند", "Create a document", write = true),
            ),
        ),
        BotConnectorSpec(
            id = "calendar",
            aliases = setOf("calendar", "google_calendar", "gcal", "cal"),
            nameAr = "التقويم",
            nameEn = "Calendar",
            descriptionAr = "قراءة مواعيدك واقتراح أوقات، وإنشاء موعد بموافقتك.",
            descriptionEn = Loc.en("Read your events, suggest times, and create events with approval."),
            keywords = listOf("تقويم", "مواعيد", "موعد", "اجتماع", "رزنامة", "calendar", "events", "meeting"),
            scopesAr = listOf("قراءة المواعيد", "إنشاء مواعيد"),
            scopesEn = listOf("Read events", "Create events"),
            tools = listOf(
                tool("calendar.list", "قراءة المواعيد", "List events"),
                tool("calendar.suggest", "اقتراح أوقات", "Suggest times"),
                tool("calendar.create", "إنشاء موعد", "Create an event", write = true),
            ),
        ),
        BotConnectorSpec(
            id = "github",
            aliases = setOf("github", "gh"),
            nameAr = "GitHub",
            nameEn = "GitHub",
            descriptionAr = "قراءة الـ issues والـ PRs والملفات، والتعليق بموافقتك.",
            descriptionEn = Loc.en("Read issues, PRs and files; comment with your approval."),
            keywords = listOf("جيت هب", "جيتهب", "كود", "مستودع", "github", "code", "repo", "issues"),
            scopesAr = listOf("قراءة المستودعات", "كتابة تعليقات"),
            scopesEn = listOf("Read repositories", "Write comments"),
            tools = listOf(
                tool("github.issues.read", "قراءة issues", "Read issues"),
                tool("github.pulls.read", "قراءة PRs", "Read pull requests"),
                tool("github.files.read", "قراءة ملفات", "Read files"),
                tool("github.comment", "كتابة تعليق", "Write a comment", write = true),
            ),
        ),
        BotConnectorSpec(
            id = "slack",
            aliases = setOf("slack"),
            nameAr = "Slack",
            nameEn = "Slack",
            descriptionAr = "قراءة القنوات وكتابة مسودات رسائل.",
            descriptionEn = Loc.en("Read channels and draft messages."),
            keywords = listOf("سلاك", "قنوات", "دردشة فريق", "slack", "channels"),
            scopesAr = listOf("قراءة القنوات", "كتابة مسودات"),
            scopesEn = listOf("Read channels", "Write drafts"),
            tools = listOf(
                tool("slack.channels.read", "قراءة قناة", "Read a channel"),
                tool("slack.draft", "كتابة مسودة", "Write a draft", write = true),
            ),
        ),
        BotConnectorSpec(
            id = "notion",
            aliases = setOf("notion"),
            nameAr = "Notion",
            nameEn = "Notion",
            descriptionAr = "البحث بالصفحات وقراءتها وتعديلها بموافقتك.",
            descriptionEn = Loc.en("Search and read pages; edit with your approval."),
            keywords = listOf("نوشن", "ملاحظات", "صفحات", "notion", "notes", "pages"),
            scopesAr = listOf("قراءة الصفحات", "تعديل الصفحات"),
            scopesEn = listOf("Read pages", "Edit pages"),
            tools = listOf(
                tool("notion.search", "بحث بالصفحات", "Search pages"),
                tool("notion.read", "قراءة صفحة", "Read a page"),
                tool("notion.write", "تعديل صفحة", "Edit a page", write = true),
            ),
        ),
    )

    /** Maps provider-flavoured ids (e.g. `google_calendar`) to the canonical catalog id. */
    fun canonicalId(raw: String?): String {
        val norm = raw?.trim()?.lowercase()?.replace('-', '_')?.replace(' ', '_').orEmpty()
        if (norm.isEmpty()) return ""
        return specs.firstOrNull { norm == it.id || norm in it.aliases }?.id ?: norm
    }

    fun spec(id: String?): BotConnectorSpec? {
        val canonical = canonicalId(id)
        return specs.firstOrNull { it.id == canonical }
    }

    fun toConnector(spec: BotConnectorSpec, status: BotConnectorStatus = BotConnectorStatus.NEEDS_AUTH): BotConnector =
        BotConnector(
            id = spec.id,
            nameAr = spec.nameAr,
            nameEn = spec.nameEn,
            descriptionAr = spec.descriptionAr,
            descriptionEn = spec.descriptionEn,
            keywords = spec.keywords,
            scopesAr = spec.scopesAr,
            scopesEn = spec.scopesEn,
            status = status,
            tools = spec.tools,
        )
}

// ── Parsing (server contract assumed: `GET /api/bot/connectors`) ────────────

private fun JSONObject.firstString(vararg keys: String): String? {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val v = optString(k).trim()
        if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
    }
    return null
}

private fun JSONObject.firstArray(vararg keys: String): JSONArray? {
    for (k in keys) optJSONArray(k)?.let { return it }
    return null
}

private fun JSONArray?.strings(): List<String> {
    if (this == null) return emptyList()
    return buildList {
        for (i in 0 until length()) {
            val s = optString(i).trim()
            if (s.isNotEmpty() && !s.equals("null", ignoreCase = true)) add(s)
        }
    }
}

private fun JSONObject.optEpochMs(vararg keys: String): Long {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val raw = opt(k)
        val n = when (raw) {
            is Number -> raw.toLong()
            is String -> raw.trim().toLongOrNull()
                ?: runCatching { java.time.Instant.parse(raw.trim()).toEpochMilli() }.getOrNull()
            else -> null
        } ?: continue
        if (n <= 0L) continue
        return if (n < 100_000_000_000L) n * 1000L else n
    }
    return 0L
}

internal fun parseBotConnectorTool(raw: Any?, policyOverrides: Map<String, BotToolPolicy>, defaults: List<BotConnectorTool>): BotConnectorTool? {
    return when (raw) {
        is String -> {
            val name = raw.trim().ifEmpty { return null }
            val base = defaults.firstOrNull { it.name == name }
            (base ?: BotConnectorTool(name = name, titleAr = name, titleEn = name)).let { t ->
                policyOverrides[name]?.let { t.copy(policy = it) } ?: t
            }
        }
        is JSONObject -> {
            val name = raw.firstString("name", "id", "tool", "key") ?: return null
            val base = defaults.firstOrNull { it.name == name }
            val kind = raw.optString("kind").lowercase()
            val write = when {
                raw.has("write") -> raw.optBoolean("write")
                raw.has("mutating") -> raw.optBoolean("mutating")
                raw.has("readOnly") -> !raw.optBoolean("readOnly")
                kind.isNotEmpty() -> kind == "write" || kind == "action"
                else -> base?.write ?: false
            }
            val defaultPolicy = base?.policy ?: if (write) BotToolPolicy.ASK else BotToolPolicy.ALLOW
            val policy = policyOverrides[name]
                ?: BotToolPolicy.fromWire(raw.firstString("policy", "consent", "mode", "permission"), defaultPolicy)
            BotConnectorTool(
                name = name,
                titleAr = raw.firstString("title_ar", "titleAr", "label_ar", "labelAr", "name_ar") ?: base?.titleAr
                    ?: raw.firstString("title", "label") ?: name,
                titleEn = raw.firstString("title", "title_en", "titleEn", "label", "label_en") ?: base?.titleEn ?: name,
                descriptionAr = raw.firstString("description_ar", "descriptionAr") ?: base?.descriptionAr.orEmpty(),
                descriptionEn = raw.firstString("description", "description_en", "descriptionEn") ?: base?.descriptionEn.orEmpty(),
                write = write,
                policy = policy,
            )
        }
        else -> null
    }
}

private fun parsePolicyMap(obj: JSONObject?): Map<String, BotToolPolicy> {
    if (obj == null) return emptyMap()
    val out = linkedMapOf<String, BotToolPolicy>()
    val keys = obj.keys()
    while (keys.hasNext()) {
        val k = keys.next()
        val v = obj.opt(k)
        val wire = when (v) {
            is String -> v
            is JSONObject -> v.firstString("policy", "consent", "mode")
            else -> null
        } ?: continue
        out[k] = BotToolPolicy.fromWire(wire)
    }
    return out
}

/** Parses the per-service state of a multi-service connector. Accepts an array of
 *  `{id|service|key, status|state|connected}` objects (or bare id strings) and an
 *  id→status/object/boolean map. Unknown services are dropped; order is catalog order. */
internal fun parseBotConnectorServices(obj: JSONObject): List<BotConnectorService> {
    val byId = linkedMapOf<String, BotConnectorStatus>()
    fun put(rawId: String?, status: BotConnectorStatus) {
        val id = BotWorkspaceServices.canonicalId(rawId) ?: return
        val prev = byId[id]
        // A connected report wins over a stale needs-auth one for the same service.
        if (prev == null || prev != BotConnectorStatus.CONNECTED) byId[id] = status
    }
    val arr = obj.firstArray("services", "serviceStates", "service_states")
    if (arr != null) {
        for (i in 0 until arr.length()) {
            when (val item = arr.opt(i)) {
                is String -> put(item, BotConnectorStatus.NEEDS_AUTH)
                is JSONObject -> {
                    val connectedFlag = when {
                        item.has("connected") -> item.optBoolean("connected")
                        item.has("linked") -> item.optBoolean("linked")
                        else -> null
                    }
                    put(
                        item.firstString("id", "service", "key", "name", "slug"),
                        BotConnectorStatus.fromWire(item.firstString("status", "state"), connectedFlag),
                    )
                }
            }
        }
    }
    val map = obj.optJSONObject("services")
    if (map != null) {
        val keys = map.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            when (val v = map.opt(k)) {
                is String -> put(k, BotConnectorStatus.fromWire(v))
                is Boolean -> put(k, if (v) BotConnectorStatus.CONNECTED else BotConnectorStatus.NEEDS_AUTH)
                is JSONObject -> put(
                    k,
                    BotConnectorStatus.fromWire(
                        v.firstString("status", "state"),
                        if (v.has("connected")) v.optBoolean("connected") else null,
                    ),
                )
            }
        }
    }
    return BotWorkspaceServices.ids.mapNotNull { id -> byId[id]?.let { BotConnectorService(id, it) } }
}

fun parseBotConnector(obj: JSONObject, fallbackId: String? = null): BotConnector? {
    val rawId = obj.firstString("id", "connectorId", "key", "slug", "provider") ?: fallbackId ?: return null
    val id = BotConnectorCatalog.canonicalId(rawId).ifEmpty { return null }
    val spec = BotConnectorCatalog.spec(id)

    val healthObj = obj.optJSONObject("health")
    val healthRaw = healthObj?.firstString("status", "state") ?: obj.firstString("health", "healthStatus")
    val connectedFlag = when {
        obj.has("connected") -> obj.optBoolean("connected")
        obj.has("linked") -> obj.optBoolean("linked")
        else -> null
    }
    var status = BotConnectorStatus.fromWire(obj.firstString("status", "state", "connectionStatus"), connectedFlag)
    val tokenExpired = obj.optBoolean("tokenExpired", false) || obj.optBoolean("expired", false) ||
        healthObj?.optBoolean("expired", false) == true
    if (status == BotConnectorStatus.CONNECTED &&
        (tokenExpired || (healthRaw != null && BotConnectorStatus.fromWire(healthRaw) == BotConnectorStatus.ERROR))
    ) {
        status = BotConnectorStatus.ERROR
    }
    if (obj.optBoolean("comingSoon", false) || obj.optBoolean("coming_soon", false)) status = BotConnectorStatus.COMING_SOON

    val policyOverrides = parsePolicyMap(
        obj.optJSONObject("policies") ?: obj.optJSONObject("consent") ?: obj.optJSONObject("toolPolicies"),
    )
    val defaults = spec?.tools.orEmpty()
    val toolsArr = obj.firstArray("tools", "capabilities")
    val tools = if (toolsArr != null && toolsArr.length() > 0) {
        buildList {
            for (i in 0 until toolsArr.length()) parseBotConnectorTool(toolsArr.opt(i), policyOverrides, defaults)?.let { add(it) }
        }.distinctBy { it.name }
    } else {
        defaults.map { t -> policyOverrides[t.name]?.let { t.copy(policy = it) } ?: t }
    }

    // Known connectors keep their localized names (server display names may carry provider brands).
    val nameAr = spec?.nameAr ?: obj.firstString("name_ar", "nameAr", "title_ar", "titleAr") ?: obj.firstString("name", "title") ?: id
    val nameEn = spec?.nameEn ?: obj.firstString("name", "name_en", "nameEn", "title") ?: nameAr
    val scopesAr = obj.firstArray("scopes_ar", "scopesAr", "permissions_ar", "permissionsAr").strings()
    val scopesEn = obj.firstArray("scopes_en", "scopesEn", "permissions", "permissionLabels").strings()
    val services = if (id == BotWorkspaceServices.CONNECTOR_ID) parseBotConnectorServices(obj) else emptyList()
    // Partial link: one connected service means the connector itself is connected,
    // even when the server leaves the overall status at needs-auth.
    if (status == BotConnectorStatus.NEEDS_AUTH && services.any { it.status == BotConnectorStatus.CONNECTED }) {
        status = BotConnectorStatus.CONNECTED
    } else if (status == BotConnectorStatus.NEEDS_AUTH && services.isNotEmpty() &&
        services.all { it.status == BotConnectorStatus.ERROR }
    ) {
        status = BotConnectorStatus.ERROR
    }

    return BotConnector(
        id = id,
        nameAr = nameAr,
        nameEn = nameEn,
        descriptionAr = obj.firstString("description_ar", "descriptionAr") ?: spec?.descriptionAr.orEmpty(),
        descriptionEn = obj.firstString("description", "description_en", "descriptionEn") ?: spec?.descriptionEn.orEmpty(),
        keywords = (spec?.keywords.orEmpty() + obj.optJSONArray("keywords").strings()).distinct(),
        scopesAr = scopesAr.ifEmpty { spec?.scopesAr.orEmpty() },
        scopesEn = scopesEn.ifEmpty { spec?.scopesEn.orEmpty() },
        status = status,
        accountLabel = obj.firstString("accountLabel", "account", "accountName", "login", "email"),
        errorAr = obj.firstString("error_ar", "errorAr", "message_ar", "messageAr") ?: healthObj?.firstString("message_ar", "messageAr", "errorAr"),
        errorEn = obj.firstString("error_en", "errorEn") ?: healthObj?.firstString("message", "message_en"),
        expiresAt = obj.optEpochMs("expiresAt", "expires_at", "tokenExpiresAt"),
        lastCheckedAt = healthObj?.optEpochMs("checkedAt", "lastCheckedAt") ?: obj.optEpochMs("lastCheckedAt", "checkedAt"),
        tools = tools,
        authKind = obj.firstString("authKind", "auth", "type")?.lowercase() ?: "oauth",
        services = services,
    )
}

/** Accepts `{connectors:[…]}`, `{items:[…]}`, `{data:[…]}`, a bare array, or an id→object map. */
fun parseBotConnectorList(json: JSONObject): List<BotConnector> {
    val arr = json.firstArray("connectors", "items", "data", "catalog")
    val out = mutableListOf<BotConnector>()
    if (arr != null) {
        for (i in 0 until arr.length()) {
            when (val item = arr.opt(i)) {
                is JSONObject -> parseBotConnector(item)?.let { out += it }
                is String -> BotConnectorCatalog.spec(item)?.let { out += BotConnectorCatalog.toConnector(it) }
            }
        }
    } else {
        val map = json.optJSONObject("connectors")
        if (map != null) {
            val keys = map.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map.optJSONObject(k)?.let { parseBotConnector(it, fallbackId = k) }?.let { out += it }
            }
        }
    }
    return out.distinctBy { it.id }
}

/** Parses a connect-start response: provider sign-in URL plus optional updated connector. Never throws. */
internal fun parseBotConnectorConnectResult(json: JSONObject, fallbackId: String): BotApi.BotConnectorConnectResult {
    val url = json.firstString("authUrl", "auth_url", "authorizeUrl", "authorizationUrl", "redirectUrl", "url", "loginUrl")
        ?: json.optJSONObject("auth")?.firstString("url", "authUrl")
        ?: json.optJSONObject("data")?.firstString("authUrl", "auth_url", "url")
    val connector = parseSingleBotConnector(
        json.optJSONObject("connector") ?: json.optJSONObject("item") ?: json.optJSONObject("data") ?: json,
        fallbackId = fallbackId,
    )
    return BotApi.BotConnectorConnectResult(authUrl = url?.takeIf { it.isNotBlank() }, connector = connector)
}

/** Unwraps a single-connector response (`{connector:{…}}` / `{item:{…}}` / bare object). */
fun parseSingleBotConnector(json: JSONObject, fallbackId: String? = null): BotConnector? {
    val obj = json.optJSONObject("connector") ?: json.optJSONObject("item") ?: json
    if (obj === json && obj.firstString("id", "connectorId", "key", "slug", "provider") == null &&
        !obj.has("status") && !obj.has("connected")
    ) return null
    return parseBotConnector(obj, fallbackId)
}

// ── Search & filter (P07-03: «تقويم» finds Calendar with its status) ────────

/** Arabic-aware normalization: strips tashkeel/tatweel and unifies alef, ya and ta marbuta forms. */
fun normalizeConnectorSearch(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input.lowercase()) {
        when (ch) {
            in '\u064B'..'\u0652', '\u0640', '\u0670' -> Unit
            'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
            'ى' -> sb.append('ي')
            'ة' -> sb.append('ه')
            'ؤ' -> sb.append('و')
            'ئ' -> sb.append('ي')
            else -> sb.append(ch)
        }
    }
    return sb.toString().replace(Regex("""\s+"""), " ").trim()
}

fun connectorMatchesQuery(connector: BotConnector, query: String): Boolean {
    val q = normalizeConnectorSearch(query)
    if (q.isEmpty()) return true
    val hay = normalizeConnectorSearch(
        buildString {
            append(connector.id).append(' ')
            append(connector.nameAr).append(' ').append(connector.nameEn).append(' ')
            append(connector.descriptionAr).append(' ').append(connector.descriptionEn).append(' ')
            connector.keywords.forEach { append(it).append(' ') }
            connector.scopesAr.forEach { append(it).append(' ') }
            connector.scopesEn.forEach { append(it).append(' ') }
            connector.tools.forEach { append(it.titleAr).append(' ').append(it.titleEn).append(' ') }
            connector.services.forEach { svc ->
                BotWorkspaceServices.spec(svc.id)?.let { append(it.nameAr).append(' ').append(it.nameEn).append(' ') }
            }
            append(connector.status.label(en = false)).append(' ').append(connector.status.label(en = true))
        },
    )
    return q.split(' ').filter { it.isNotBlank() }.all { token ->
        hay.contains(token) || (token.startsWith("ال") && token.length > 3 && hay.contains(token.removePrefix("ال")))
    }
}

enum class BotConnectorFilter {
    ALL, CONNECTED, NEEDS_AUTH, ERROR;

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        ALL -> Loc.pick("الكل", "All", en)
        CONNECTED -> BotConnectorStatus.CONNECTED.label(en)
        NEEDS_AUTH -> BotConnectorStatus.NEEDS_AUTH.label(en)
        ERROR -> BotConnectorStatus.ERROR.label(en)
    }

    fun matches(c: BotConnector): Boolean = when (this) {
        ALL -> true
        CONNECTED -> c.status == BotConnectorStatus.CONNECTED
        NEEDS_AUTH -> c.status == BotConnectorStatus.NEEDS_AUTH || c.status == BotConnectorStatus.COMING_SOON
        ERROR -> c.status == BotConnectorStatus.ERROR
    }
}

fun filterBotConnectors(
    connectors: List<BotConnector>,
    filter: BotConnectorFilter,
    query: String,
): List<BotConnector> = connectors
    .filter { filter.matches(it) && connectorMatchesQuery(it, query) }
    .sortedWith(compareBy<BotConnector> { it.status.sortRank }.thenBy { it.displayName(en = false) })

fun countBotConnectorsByFilter(connectors: List<BotConnector>): Map<BotConnectorFilter, Int> =
    BotConnectorFilter.entries.associateWith { f -> connectors.count { f.matches(it) } }

fun upsertBotConnector(connectors: List<BotConnector>, updated: BotConnector): List<BotConnector> {
    val idx = connectors.indexOfFirst { it.id == updated.id }
    return if (idx < 0) connectors + updated else connectors.toMutableList().also { it[idx] = updated }
}

fun sampleBotConnectors(): List<BotConnector> {
    val now = System.currentTimeMillis()
    // The server now serves mail/drive/calendar inside the one Workspace
    // connector, so the preview sample shows that single row, partially linked.
    return BotConnectorCatalog.specs
        .filter { it.id !in setOf("mail", "drive", "calendar") }
        .map { spec ->
            val base = BotConnectorCatalog.toConnector(spec)
            when (spec.id) {
                BotWorkspaceServices.CONNECTOR_ID -> base.copy(
                    status = BotConnectorStatus.CONNECTED,
                    accountLabel = "demo@example.com",
                    lastCheckedAt = now - 5 * 60_000L,
                    services = BotWorkspaceServices.ids.map { serviceId ->
                        BotConnectorService(
                            serviceId,
                            if (serviceId in setOf("gmail", "drive")) {
                                BotConnectorStatus.CONNECTED
                            } else {
                                BotConnectorStatus.NEEDS_AUTH
                            },
                        )
                    },
                )
                "github" -> base.copy(status = BotConnectorStatus.CONNECTED, accountLabel = "naje-demo", lastCheckedAt = now - 60 * 60_000L)
                "notion" -> base.copy(status = BotConnectorStatus.COMING_SOON)
                else -> base
            }
        }
}

// ── Health badge state (P07-11) ─────────────────────────────────────────────

object BotConnectorHealth {
    private const val STALE_MS = 60_000L

    /** Number of connectors with an expired token or failing health check. Drives the red badge. */
    var attentionCount by mutableStateOf(0)
        private set

    @Volatile private var updatedAtMs: Long = 0L

    fun update(connectors: List<BotConnector>) {
        attentionCount = connectors.count { it.needsAttention }
        updatedAtMs = System.currentTimeMillis()
    }

    /** Light background refresh so the entry banner can show the red badge without opening the screen. */
    suspend fun refreshIfStale() {
        if (System.currentTimeMillis() - updatedAtMs < STALE_MS) return
        updatedAtMs = System.currentTimeMillis()
        val res = BotApi.listConnectors()
        if (res is BotApiResult.Success) update(res.data)
    }
}

// ── UI helpers ──────────────────────────────────────────────────────────────

internal fun BotConnectorStatus.toneColor(): Color = when (this) {
    BotConnectorStatus.CONNECTED -> W.emerald
    BotConnectorStatus.NEEDS_AUTH -> W.amber
    BotConnectorStatus.ERROR -> W.rose500
    BotConnectorStatus.COMING_SOON -> Color(0xFF8B8B93)
}

internal fun BotConnectorFilter.accentColor(): Color = when (this) {
    BotConnectorFilter.ALL -> W.live
    BotConnectorFilter.CONNECTED -> W.emerald
    BotConnectorFilter.NEEDS_AUTH -> W.amber
    BotConnectorFilter.ERROR -> W.rose500
}

internal fun BotConnector.icon(): ImageVector = when (id) {
    BotWorkspaceServices.CONNECTOR_ID -> Icons.Outlined.Workspaces
    "mail" -> Icons.Outlined.Email
    "drive" -> Icons.Outlined.Folder
    "calendar" -> Icons.Outlined.CalendarMonth
    "github" -> Icons.Outlined.Code
    "slack" -> Icons.Outlined.Forum
    "notion" -> Icons.Outlined.Description
    else -> Icons.Outlined.Hub
}

@Composable
fun BotConnectorStatusBadge(status: BotConnectorStatus, modifier: Modifier = Modifier) {
    val tone = status.toneColor()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tone.copy(alpha = if (IsDark) 0.18f else 0.10f))
            .border(1.dp, tone.copy(alpha = 0.32f), RoundedCornerShape(999.dp))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(tone))
        Spacer(Modifier.width(5.dp))
        Text(text = status.label(!Lang.rtl), color = tone, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ── Entry banner ────────────────────────────────────────────────────────────

@Composable
fun BotConnectorsEntryBanner(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    preview: Boolean = false,
) {
    LaunchedEffect(preview) {
        if (preview) BotConnectorHealth.update(sampleBotConnectors()) else runCatching { BotConnectorHealth.refreshIfStale() }
    }
    val attention = BotConnectorHealth.attentionCount
    Row(
        modifier = modifier
            .fillMaxWidth()
            .assistantGroupCard()
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("bot_connectors_entry_banner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Box(
                modifier = Modifier
                    .size(26.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Hub, contentDescription = null, tint = Ink, modifier = Modifier.size(26.dp))
            }
            if (attention > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-3).dp)
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(W.rose500)
                        .testTag("bot_connectors_attention_dot"),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = bc("الموصّلات", "Connectors"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = if (attention > 0) {
                    bc("$attention موصّل بده إعادة ربط", "$attention connector(s) need reconnecting")
                } else {
                    bc("البريد، الدرايف، التقويم وغيرها بصلاحيات واضحة", "Mail, drive, calendar & more with clear permissions")
                },
                color = if (attention > 0) W.rose500 else W.muted,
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

// ── OAuth return (P07-02) ────────────────────────────────────────────────────
// The provider redirects back to `naje://bot/connectors?...` (scheme registered in
// the manifest). [MainActivity.takeLink] parks the result in [pending]; the sheet
// consumes it into a [BotConnectorNotice] and reloads from the server (truth).

data class BotConnectorOAuthReturn(
    val connectorId: String,
    val success: Boolean,
    val messageAr: String,
    val messageEn: String,
)

object BotConnectorDeepLink {
    val pending = mutableStateOf<BotConnectorOAuthReturn?>(null)

    fun buildLink(connectorId: String, success: Boolean, messageAr: String = "", messageEn: String = ""): String {
        val params = buildList {
            add("connectorId=${Uri.encode(connectorId)}")
            add("status=${if (success) "connected" else "error"}")
            if (messageAr.isNotBlank()) add("messageAr=${Uri.encode(messageAr)}")
            if (messageEn.isNotBlank()) add("messageEn=${Uri.encode(messageEn)}")
        }
        return "naje://bot/connectors?${params.joinToString("&")}"
    }

    fun parseLink(rawLink: String?): BotConnectorOAuthReturn? {
        val link = rawLink?.trim().orEmpty()
        if (link.isEmpty()) return null
        val uri = runCatching {
            Uri.parse(if (link.startsWith("/")) "https://naje-ai.qelvaai.com$link" else link)
        }.getOrNull() ?: return null
        val host = uri.host?.lowercase().orEmpty()
        val path = (if (host == "bot") "/bot" else "") + (uri.pathSegments.orEmpty().joinToString("/"))
        // The server's canonical Android return link is
        // `naje://oauth/callback?connector=<id>&status=connected|error`
        // (DEFAULT_ANDROID_OAUTH_RETURN_URL). It carries no "connector" path
        // segment, so accept it explicitly or the OAuth result is dropped and
        // the user lands back on the list with no outcome shown.
        val isServerOAuthReturn = host == "oauth" &&
            uri.pathSegments.orEmpty().joinToString("/").equals("callback", ignoreCase = true)
        val isConnectorPath = isServerOAuthReturn || path.contains("connector", ignoreCase = true)
        if (!isConnectorPath) return null
        val connectorId = uri.getQueryParameter("connectorId")
            ?: uri.getQueryParameter("connector_id")
            ?: uri.getQueryParameter("connector")
            ?: uri.getQueryParameter("id") ?: ""
        if (connectorId.isBlank()) return null
        val status = (uri.getQueryParameter("status") ?: uri.getQueryParameter("result") ?: uri.getQueryParameter("state") ?: uri.getQueryParameter("outcome")).orEmpty().lowercase()
        val failed = status in setOf("error", "failed", "failure", "cancelled", "canceled", "denied", "expired")
            || uri.getQueryParameter("error")?.isNotBlank() == true
            || uri.getQueryParameter("errorCode")?.isNotBlank() == true
        val success = !failed
        val messageAr = uri.getQueryParameter("messageAr") ?: uri.getQueryParameter("message_ar")
            ?: uri.getQueryParameter("message")
            ?: if (success) "تم ربط الموصّل." else "تعذّر إكمال الربط."
        val messageEn = uri.getQueryParameter("messageEn") ?: uri.getQueryParameter("message_en")
            ?: if (success) "Connector connected." else "Couldn't finish connecting."
        return BotConnectorOAuthReturn(
            connectorId = connectorId,
            success = success,
            messageAr = messageAr,
            messageEn = messageEn,
        )
    }

    fun parseIntent(intent: Intent?): BotConnectorOAuthReturn? {
        if (intent == null) return null
        val directId = intent.getStringExtra("connectorId")?.trim()?.takeIf { it.isNotEmpty() }
            ?: intent.getStringExtra("connector_id")?.trim()?.takeIf { it.isNotEmpty() }
        if (directId != null) {
            val status = (intent.getStringExtra("status") ?: intent.getStringExtra("result")).orEmpty().lowercase()
            val success = status !in setOf("error", "failed", "failure", "cancelled", "canceled", "denied")
            return BotConnectorOAuthReturn(
                connectorId = directId,
                success = success,
                messageAr = intent.getStringExtra("messageAr") ?: intent.getStringExtra("message") ?: if (success) "تم ربط الموصّل." else "تعذّر إكمال الربط.",
                messageEn = intent.getStringExtra("messageEn") ?: if (success) Loc.en("Connector connected.") else Loc.en("Couldn't finish connecting."),
            )
        }
        val candidates = listOfNotNull(
            intent.getStringExtra("naje_link"),
            intent.getStringExtra("link"),
            intent.getStringExtra("url"),
            intent.dataString,
        )
        return candidates.firstNotNullOfOrNull { parseLink(it) }
    }
}

/** Opens the provider sign-in page. Returns false when no browser could be
 *  opened (e.g. an emulator image without a browser app) so the caller can
 *  tell the user instead of silently returning to the connectors list. */
private fun openConnectorUrl(ctx: Context, url: String): Boolean {
    val clean = url.trim()
    if (clean.isEmpty()) return false
    return runCatching {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(clean)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.isSuccess
}

// ── Top-level screen sheet ──────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotConnectorsScreenSheet(
    preview: Boolean = false,
    initialFilter: BotConnectorFilter = BotConnectorFilter.ALL,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var connectors by remember { mutableStateOf(if (preview) sampleBotConnectors() else emptyList()) }
    var filter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(!preview) }
    var comingSoon by remember { mutableStateOf(false) }
    var comingSoonMsg by remember { mutableStateOf<Pair<String, String>?>(null) }
    var bannerError by remember { mutableStateOf<BotArabicError?>(null) }
    var busyIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var notice by remember { mutableStateOf<BotConnectorNotice?>(null) }
    var toolsFor by remember { mutableStateOf<BotConnector?>(null) }
    var connectSheetFor by remember { mutableStateOf<BotConnector?>(null) }

    fun applyList(list: List<BotConnector>) {
        connectors = list
        BotConnectorHealth.update(list)
    }

    fun load(silent: Boolean = false) {
        if (preview) return
        scope.launch {
            if (!silent) loading = true
            bannerError = null
            when (val res = BotApi.listConnectors()) {
                is BotApiResult.Success -> {
                    comingSoon = false
                    applyList(res.data)
                }
                is BotApiResult.ComingSoon -> {
                    comingSoon = true
                    comingSoonMsg = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> bannerError = res.error
            }
            loading = false
        }
    }

    fun doConnect(c: BotConnector, services: List<String> = emptyList()) {
        if (preview || c.id in busyIds) return
        busyIds = busyIds + c.id
        bannerError = null
        scope.launch {
            when (val r = BotApi.connectConnector(c.id, services)) {
                is BotApiResult.Success -> {
                    r.data.connector?.let { updated -> applyList(upsertBotConnector(connectors, updated)) }
                    val url = r.data.authUrl
                    if (url != null) {
                        notice = if (openConnectorUrl(ctx, url)) {
                            BotConnectorNotice(
                                "فتحنا صفحة تسجيل الدخول — كمّل الخطوات بالمتصفح ورجع.",
                                "Opened the sign-in page — finish the steps in the browser and come back.",
                                true,
                            )
                        } else {
                            BotConnectorNotice(
                                "ما قدرنا نفتح المتصفح على هاد الجهاز — جرّب من جهاز فيه متصفح أو حدّث المتصفح وحاول مرة ثانية.",
                                "Couldn't open a browser on this device — try a device with a browser, or update the browser and retry.",
                                false,
                            )
                        }
                    } else {
                        notice = BotConnectorNotice(
                            "تم بدء الربط — عم نحدّث الحالة…",
                            "Sign-in started — refreshing status…",
                            true,
                        )
                    }
                    load(silent = true)
                }
                is BotApiResult.ComingSoon -> notice = BotConnectorNotice(r.messageAr, r.messageEn, false)
                is BotApiResult.Error -> notice = BotConnectorNotice(r.error.message(false), r.error.message(true), false)
            }
            busyIds = busyIds - c.id
        }
    }

    fun doDisconnect(c: BotConnector) {
        if (preview || c.id in busyIds) return
        busyIds = busyIds + c.id
        scope.launch {
            when (val r = BotApi.disconnectConnector(c.id)) {
                is BotApiResult.Success -> {
                    notice = BotConnectorNotice("انفصل الموصّل.", "Connector disconnected.", true)
                    load(silent = true)
                }
                is BotApiResult.ComingSoon -> notice = BotConnectorNotice(r.messageAr, r.messageEn, false)
                is BotApiResult.Error -> notice = BotConnectorNotice(r.error.message(false), r.error.message(true), false)
            }
            busyIds = busyIds - c.id
        }
    }

    fun doCheckHealth(c: BotConnector) {
        if (preview || c.id in busyIds) return
        busyIds = busyIds + c.id
        scope.launch {
            when (val r = BotApi.getConnector(c.id)) {
                is BotApiResult.Success -> {
                    applyList(upsertBotConnector(connectors, r.data))
                    notice = if (r.data.status == BotConnectorStatus.CONNECTED) {
                        BotConnectorNotice("الموصّل شغّال.", "Connector is healthy.", true)
                    } else {
                        BotConnectorNotice(r.data.displayError(false), r.data.displayError(true), false)
                    }
                }
                is BotApiResult.ComingSoon -> notice = BotConnectorNotice(r.messageAr, r.messageEn, false)
                is BotApiResult.Error -> notice = BotConnectorNotice(r.error.message(false), r.error.message(true), false)
            }
            busyIds = busyIds - c.id
        }
    }

    LaunchedEffect(preview) {
        if (preview) BotConnectorHealth.update(connectors) else load()
    }

    // OAuth return (P07-02): parked by takeLink, consumed once here.
    val oauthReturn by BotConnectorDeepLink.pending
    LaunchedEffect(oauthReturn) {
        val ret = oauthReturn ?: return@LaunchedEffect
        BotConnectorDeepLink.pending.value = null
        notice = BotConnectorNotice(ret.messageAr, ret.messageEn, ret.success)
        if (!preview) load(silent = true)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = AssistantUiBg) {
        BotConnectorsContent(
            connectors = connectors,
            filter = filter,
            query = query,
            loading = loading,
            comingSoon = comingSoon,
            comingSoonMsg = comingSoonMsg,
            bannerError = bannerError,
            busyIds = busyIds,
            onFilterChange = { filter = it },
            onQueryChange = { query = it },
            onRefresh = { load() },
            onConnect = { connectSheetFor = it },
            onDisconnect = { doDisconnect(it) },
            onOpenTools = { toolsFor = it },
            onCheckHealth = { doCheckHealth(it) },
            notice = notice,
            onDismissNotice = { notice = null },
            onDismiss = onDismiss,
        )
    }
    toolsFor?.let { c -> BotConnectorToolsSheet(connector = c, onDismiss = { toolsFor = null }) }
    connectSheetFor?.let { c ->
        BotConnectorConnectSheet(
            connector = c,
            busy = c.id in busyIds,
            onContinue = { services -> connectSheetFor = null; doConnect(c, services) },
            onDismiss = { connectSheetFor = null },
        )
    }
}

// ── Pure, Compose-testable content ──────────────────────────────────────────

@Composable
fun BotConnectorsContent(
    connectors: List<BotConnector>,
    filter: BotConnectorFilter,
    query: String,
    loading: Boolean,
    comingSoon: Boolean,
    comingSoonMsg: Pair<String, String>?,
    bannerError: BotArabicError?,
    busyIds: Set<String>,
    onFilterChange: (BotConnectorFilter) -> Unit,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    onConnect: (BotConnector) -> Unit = {},
    onDisconnect: (BotConnector) -> Unit = {},
    onOpenTools: (BotConnector) -> Unit = {},
    onCheckHealth: (BotConnector) -> Unit = {},
    notice: BotConnectorNotice? = null,
    onDismissNotice: () -> Unit = {},
    onDismiss: (() -> Unit)? = null,
) {
    val counts = remember(connectors) { countBotConnectorsByFilter(connectors) }
    val visible = remember(connectors, filter, query) { filterBotConnectors(connectors, filter, query) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp)
            .testTag("bot_connectors_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AssistantCenteredHeader(
            title = bc("الموصّلات", "Connectors"),
            subtitle = bc(
                "حساباتك كأدوات للمساعد، بموافقتك وبصلاحيات واضحة",
                "Your accounts as assistant tools — with your consent and clear permissions",
            ),
            onBack = onDismiss,
            backDescription = bc("رجوع", "Back"),
        ) {
            AssistantFloatingButton(
                icon = Icons.Outlined.Refresh,
                description = bc("تحديث", "Refresh"),
                onClick = onRefresh,
                enabled = !loading,
                modifier = Modifier.testTag("bot_connectors_refresh"),
            )
        }

        notice?.let { BotConnectorNoticeRow(it, onDismiss = onDismissNotice) }

        if (!comingSoon) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().testTag("bot_connectors_search"),
                singleLine = true,
                placeholder = {
                    Text(bc("ابحث عن موصّل… مثلاً «تقويم»", "Search connectors… e.g. \"calendar\""), color = W.muted, fontSize = 13.sp)
                },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = W.muted, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = bc("مسح", "Clear"), tint = W.muted, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                shape = RoundedCornerShape(999.dp),
                colors = assistantSearchFieldColors(),
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BotConnectorFilter.entries.forEach { f ->
                    val selected = filter == f
                    val accent = f.accentColor()
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) Color(0xFF2F7CF6) else AssistantUiCard)
                            .clickable { onFilterChange(f) }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                            .testTag("bot_connector_filter_${f.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${f.label(!Lang.rtl)} (${counts[f] ?: 0})",
                            color = if (selected) Color.White else Ink,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }

        if (loading && connectors.isEmpty() && !comingSoon) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = W.zinc100)
        }

        bannerError?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(W.rose.copy(alpha = if (IsDark) 0.15f else 0.08f))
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
            comingSoon -> BotComingSoonCard(
                messageAr = comingSoonMsg?.first ?: "الموصّلات قريباً على حسابك.",
                messageEn = comingSoonMsg?.second ?: Loc.en("Connectors are coming soon to your account."),
            )
            !loading && visible.isEmpty() -> {
                Column(
                    modifier = Modifier.fillMaxWidth().assistantGroupCard().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Outlined.Hub, contentDescription = null, tint = W.muted, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (connectors.isEmpty()) bc("ما في موصّلات متاحة بعد", "No connectors available yet")
                        else bc("ما في موصّل مطابق", "No matching connector"),
                        color = Ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = bc("جرّب كلمة ثانية مثل «بريد» أو «تقويم».", "Try another word like \"mail\" or \"calendar\"."),
                        color = W.muted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            else -> visible.forEach { c ->
                BotConnectorCard(
                    connector = c,
                    busy = c.id in busyIds,
                    onConnect = { onConnect(c) },
                    onDisconnect = { onDisconnect(c) },
                    onOpenTools = { onOpenTools(c) },
                    onCheckHealth = { onCheckHealth(c) },
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = W.muted, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = bc(
                    "التوكنات محفوظة مشفّرة على خوادم ناجي وما بتنحفظ على جهازك ولا بتظهر بأي سجل.",
                    "Tokens are stored encrypted on Naje servers — never on your device or in any log.",
                ),
                color = W.muted,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

// ── Notice row (OAuth return / disconnect results) ──────────────────────────

data class BotConnectorNotice(
    val messageAr: String,
    val messageEn: String,
    val success: Boolean,
) {
    fun message(en: Boolean = !Lang.rtl): String = sanitizeBotCopy(Loc.pick(messageAr, messageEn, en))
}

@Composable
fun BotConnectorNoticeRow(notice: BotConnectorNotice, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val tone = if (notice.success) W.emerald else W.amber
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(tone.copy(alpha = if (IsDark) 0.15f else 0.09f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("bot_connectors_notice"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (notice.success) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
            contentDescription = null,
            tint = tone,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(notice.message(!Lang.rtl), color = Ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Outlined.Close, contentDescription = bc("إغلاق", "Dismiss"), tint = W.muted, modifier = Modifier.size(15.dp))
        }
    }
}

// ── Per-connector tools (P07-10 display) ───────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BotConnectorToolsSheet(connector: BotConnector, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = AssistantUiBg) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
                .testTag("bot_connector_tools_${connector.id}"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AssistantCenteredHeader(
                title = connector.displayName(!Lang.rtl),
                subtitle = connector.displayName(!Lang.rtl) + " · " +
                    bc("الأدوات والصلاحيات", "Tools & permissions"),
                onBack = onDismiss,
                backDescription = bc("رجوع", "Back"),
            ) {
                BotConnectorStatusBadge(connector.status)
            }
            if (connector.tools.isEmpty()) {
                Text(
                    text = bc("لا أدوات معلنة لهذا الموصّل بعد.", "No tools listed for this connector yet."),
                    color = W.muted,
                    fontSize = 13.sp,
                )
            } else {
                connector.tools.forEach { t ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .assistantGroupCard()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = t.title(!Lang.rtl),
                                color = Ink,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            if (t.write) {
                                RoutineMetaChip(icon = Icons.Outlined.Edit, text = bc("يغيّر", "Writes"))
                                Spacer(Modifier.width(6.dp))
                            }
                            RoutineMetaChip(icon = Icons.Outlined.Shield, text = t.policy.label(!Lang.rtl))
                        }
                        val desc = t.description(!Lang.rtl)
                        if (desc.isNotBlank()) {
                            Text(text = desc, color = W.muted, fontSize = 12.sp, lineHeight = 17.sp)
                        }
                        Text(text = t.policy.hint(!Lang.rtl), color = W.muted, fontSize = 11.5.sp)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = W.muted, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = bc(
                        "التوكنات محفوظة مشفّرة على خوادم ناجي وما بتنحفظ على جهازك.",
                        "Tokens are stored encrypted on Naje servers — never on your device.",
                    ),
                    color = W.muted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

// ── Connector card ──────────────────────────────────────────────────────────

@Composable
fun BotConnectorCard(
    connector: BotConnector,
    busy: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenTools: () -> Unit,
    onCheckHealth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tone = connector.status.toneColor()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .assistantGroupCard()
            .then(
                if (connector.needsAttention) Modifier.border(1.dp, W.rose500.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                else Modifier,
            )
            .padding(14.dp)
            .testTag("bot_connector_card_${connector.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(26.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(connector.icon(), contentDescription = null, tint = Ink, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = connector.displayName(!Lang.rtl),
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val account = sanitizeBotCopy(connector.accountLabel)
                if (account.isNotBlank() && connector.status != BotConnectorStatus.NEEDS_AUTH) {
                    Text(text = account, color = W.muted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            BotConnectorStatusBadge(connector.status, Modifier.testTag("bot_connector_status_${connector.id}"))
        }

        val desc = connector.displayDescription(!Lang.rtl)
        if (desc.isNotBlank()) {
            Text(text = desc, color = W.muted, fontSize = 12.5.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }

        if (connector.isWorkspace) {
            // One chip per service with its own state (متصل / خطأ shown, the rest plain).
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .testTag("bot_connector_services_${connector.id}"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BotWorkspaceServices.specs.forEach { svc ->
                    val svcStatus = connector.serviceStatus(svc.id)
                    val label = Loc.pick(svc.nameAr, svc.nameEn) +
                        if (svcStatus == BotConnectorStatus.CONNECTED || svcStatus == BotConnectorStatus.ERROR) {
                            " · " + svcStatus.label(!Lang.rtl)
                        } else {
                            ""
                        }
                    RoutineMetaChip(icon = workspaceServiceIcon(svc.id), text = label)
                }
            }
        } else {
            val scopes = connector.displayScopes(!Lang.rtl)
            if (scopes.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    scopes.forEach { s -> RoutineMetaChip(icon = Icons.Outlined.Shield, text = s) }
                }
            }
        }

        if (connector.needsAttention) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(W.rose500.copy(alpha = if (IsDark) 0.14f else 0.07f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = W.rose500, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(connector.displayError(!Lang.rtl), color = Ink, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }

        BotConnectorActions(
            connector = connector,
            busy = busy,
            onConnect = onConnect,
            onDisconnect = onDisconnect,
            onOpenTools = onOpenTools,
            onCheckHealth = onCheckHealth,
        )
    }
}

@Composable
internal fun BotConnectorActions(
    connector: BotConnector,
    busy: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenTools: () -> Unit,
    onCheckHealth: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (connector.status) {
            BotConnectorStatus.COMING_SOON -> RoutineActionChip(
                label = BotConnectorStatus.COMING_SOON.label(!Lang.rtl),
                icon = Icons.Outlined.Schedule,
                tint = W.muted,
                enabled = false,
                modifier = Modifier.weight(1f),
                onClick = {},
            )
            BotConnectorStatus.NEEDS_AUTH -> RoutineActionChip(
                label = if (busy) "…" else bc("ربط", "Connect"),
                icon = Icons.Outlined.Link,
                tint = W.live,
                enabled = !busy,
                modifier = Modifier.weight(1f).testTag("bot_connector_connect_${connector.id}"),
                onClick = onConnect,
            )
            BotConnectorStatus.CONNECTED, BotConnectorStatus.ERROR -> {
                if (connector.status == BotConnectorStatus.ERROR) {
                    RoutineActionChip(
                        label = if (busy) "…" else bc("أعد الربط", "Reconnect"),
                        icon = Icons.Outlined.Sync,
                        tint = W.rose500,
                        enabled = !busy,
                        modifier = Modifier.weight(1f).testTag("bot_connector_reconnect_${connector.id}"),
                        onClick = onConnect,
                    )
                } else if (connector.isWorkspace) {
                    RoutineActionChip(
                        label = if (busy) "…" else bc("الخدمات", "Services"),
                        icon = Icons.Outlined.Tune,
                        tint = W.live,
                        enabled = !busy,
                        modifier = Modifier.weight(1f).testTag("bot_connector_services_open_${connector.id}"),
                        onClick = onConnect,
                    )
                } else {
                    RoutineActionChip(
                        label = if (busy) "…" else bc("افحص", "Check"),
                        icon = Icons.Outlined.MonitorHeart,
                        tint = W.emerald,
                        enabled = !busy,
                        modifier = Modifier.weight(1f).testTag("bot_connector_check_${connector.id}"),
                        onClick = onCheckHealth,
                    )
                }
                RoutineActionChip(
                    label = bc("الأدوات", "Tools"),
                    icon = Icons.Outlined.Tune,
                    tint = Ink,
                    enabled = !busy,
                    modifier = Modifier.weight(1f).testTag("bot_connector_tools_${connector.id}"),
                    onClick = onOpenTools,
                )
                IconButton(
                    onClick = onDisconnect,
                    enabled = !busy,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("bot_connector_disconnect_${connector.id}"),
                ) {
                    Icon(Icons.Outlined.LinkOff, contentDescription = bc("افصل", "Disconnect"), tint = W.rose, modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}

// ── Connect explanation sheet (shown after tapping Connect, before sign-in) ──
// For the Workspace connector this is the one pick-what-you-need sheet: a
// checkbox per service with its permissions, select-all, and Continue links
// only the selected services. The chat/assistant card opens this same sheet
// with the requested service pre-checked (see [BotWorkspaceConnectSheet]).

internal fun workspaceServiceIcon(serviceId: String): ImageVector = when (serviceId) {
    "gmail" -> Icons.Outlined.Email
    "drive" -> Icons.Outlined.Folder
    "docs" -> Icons.Outlined.Description
    "sheets" -> Icons.Outlined.GridOn
    "slides" -> Icons.Outlined.Slideshow
    "calendar" -> Icons.Outlined.CalendarMonth
    "contacts" -> Icons.Outlined.Contacts
    "tasks" -> Icons.Outlined.Checklist
    else -> Icons.Outlined.Hub
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotConnectorConnectSheet(
    connector: BotConnector,
    busy: Boolean = false,
    /** Services pre-checked on open (the one the assistant asked for). */
    initialServices: Set<String> = emptySet(),
    /** Card entry: headline reads «اختار إلي بتحتاجه». */
    choosePrompt: Boolean = false,
    notice: BotConnectorNotice? = null,
    onContinue: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val isWorkspace = connector.isWorkspace
    // Already-linked services stay checked so Continue never silently drops them.
    var selected by remember(connector.id, initialServices) {
        mutableStateOf(connector.connectedServiceIds + BotWorkspaceServices.sanitize(initialServices))
    }
    val canContinue = !busy && (!isWorkspace || selected.isNotEmpty())
    ModalBottomSheet(
        onDismissRequest = onDismiss, containerColor = AssistantUiBg,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 28.dp)
                .testTag("bot_connector_connect_sheet_${connector.id}"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(connector.icon(), contentDescription = null, tint = Ink, modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(14.dp))
            Text(connector.displayName(!Lang.rtl), color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            val desc = connector.displayDescription(!Lang.rtl)
            if (desc.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(desc, color = W.muted, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(22.dp))
            if (isWorkspace) {
                WorkspaceServicePicker(
                    connector = connector,
                    selected = selected,
                    choosePrompt = choosePrompt,
                    enabled = !busy,
                    onToggle = { serviceId, checked ->
                        selected = if (checked) selected + serviceId else selected - serviceId
                    },
                    onSelectAll = { all ->
                        selected = if (all) BotWorkspaceServices.ids.toSet() else emptySet()
                    },
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    bc(
                        "بس الخدمات المحددة رح تنربط، وتقدر تضيف أو تفصل أي خدمة بعدين.",
                        "Only the selected services will be connected. You can add or disconnect any service later.",
                    ),
                    color = W.muted, fontSize = 12.5.sp, lineHeight = 18.sp, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
            } else {
                val scopes = connector.displayScopes(!Lang.rtl).joinToString(bc("، ", ", "))
                ConnectPoint(Icons.Outlined.AutoAwesome, bc("ارتقِ بعملك", "Level up your work"),
                    bc("سيصل مساعدك إلى ما تسمح به فقط", "Your assistant will only access what you allow") +
                        if (scopes.isNotBlank()) bc(": ", ": ") + scopes + "." else ".")
                ConnectPoint(Icons.Outlined.Tune, bc("أنت من يحدد ما يمكن أن يفعله مساعدك", "You decide what your assistant can do"),
                    bc("افتراضيًا، سيطلب مساعدك التأكيد قبل الإجراءات التي تحتاج إلى مراجعة. افصل الاتصال في أي وقت بالرجوع إلى إضافاتك.",
                       "By default, your assistant will ask for confirmation before actions that need review. Disconnect anytime from Your add-ons."))
                ConnectPoint(Icons.Outlined.Visibility, bc("تابع الأشياء", "Keep an eye on things"),
                    bc("قد يتخذ مساعدك إجراءات غير متوقعة. راقبها عن كثب.",
                       "Your assistant may take unexpected actions. Watch them closely."))
                Spacer(Modifier.height(10.dp))
            }
            HorizontalDivider(color = AssistantUiHairline)
            Spacer(Modifier.height(14.dp))
            Text(
                bc("سيتبادل مساعدك المعلومات مع ", "Your assistant will exchange information with ") +
                    connector.displayName(!Lang.rtl) +
                    bc(". للتعرف على المزيد، اطّلع على الشروط وسياسة الخصوصية لديه.",
                       ". To learn more, see its terms and privacy policy."),
                color = W.muted, fontSize = 13.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
            )
            notice?.let {
                Spacer(Modifier.height(14.dp))
                BotConnectorNoticeRow(it, onDismiss = {}, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(if (canContinue) Color(0xFFB9D6F5) else W.zinc100)
                    .clickable(enabled = canContinue) {
                        onContinue(if (isWorkspace) BotWorkspaceServices.sanitize(selected) else emptyList())
                    }
                    .padding(vertical = 16.dp)
                    .testTag("bot_connector_connect_continue_${connector.id}"),
                contentAlignment = Alignment.Center,
            ) {
                if (busy) NajeLoader(Modifier.size(22.dp), color = Ink, strokeWidth = 2.dp)
                else Text(
                    bc("متابعة", "Continue"),
                    color = if (canContinue) Ink else W.muted,
                    fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                bc("إلغاء", "Cancel"), color = Ink, fontSize = 15.sp,
                modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable { onDismiss() }
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
    }
}

/** Checkbox list of the eight Workspace services, each with its permissions. */
@Composable
private fun WorkspaceServicePicker(
    connector: BotConnector,
    selected: Set<String>,
    choosePrompt: Boolean,
    enabled: Boolean,
    onToggle: (String, Boolean) -> Unit,
    onSelectAll: (Boolean) -> Unit,
) {
    val allSelected = selected.size == BotWorkspaceServices.specs.size
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (choosePrompt) {
                bc("اختار إلي بتحتاجه", "Pick what you need")
            } else {
                bc("اختار الخدمات إلي بدك تربطها", "Choose the services to connect")
            },
            color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Row(
            modifier = Modifier.clip(RoundedCornerShape(999.dp))
                .background(AssistantUiCard)
                .border(1.dp, AssistantUiHairline, RoundedCornerShape(999.dp))
                .clickable(enabled = enabled) { onSelectAll(!allSelected) }
                .padding(horizontal = 12.dp, vertical = 7.dp)
                .testTag("bot_workspace_select_all"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (allSelected) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                contentDescription = null, tint = Ink, modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                if (allSelected) bc("إلغاء التحديد", "Clear selection") else bc("تحديد الكل", "Select all"),
                color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    Column(
        modifier = Modifier.fillMaxWidth().assistantGroupCard()
            .testTag("bot_workspace_service_picker"),
    ) {
        BotWorkspaceServices.specs.forEachIndexed { index, svc ->
            val checked = svc.id in selected
            val svcStatus = connector.serviceStatus(svc.id)
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable(enabled = enabled) { onToggle(svc.id, !checked) }
                    .padding(horizontal = 14.dp, vertical = 11.dp)
                    .testTag("bot_workspace_service_${svc.id}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(workspaceServiceIcon(svc.id), contentDescription = null, tint = Ink, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            Loc.pick(svc.nameAr, svc.nameEn),
                            color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        )
                        if (svcStatus == BotConnectorStatus.CONNECTED || svcStatus == BotConnectorStatus.ERROR) {
                            Spacer(Modifier.width(8.dp))
                            BotConnectorStatusBadge(svcStatus)
                        }
                    }
                    Text(
                        Loc.pick(svc.permissionAr, svc.permissionEn),
                        color = W.muted, fontSize = 12.5.sp, lineHeight = 17.sp,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Checkbox(
                    checked = checked,
                    onCheckedChange = { if (enabled) onToggle(svc.id, it) },
                    enabled = enabled,
                    colors = CheckboxDefaults.colors(
                        checkedColor = NajeAccent.color,
                        checkmarkColor = NajeAccent.onColor,
                        uncheckedColor = W.muted,
                    ),
                    modifier = Modifier.testTag("bot_workspace_service_check_${svc.id}"),
                )
            }
            if (index < BotWorkspaceServices.specs.lastIndex) {
                HorizontalDivider(
                    color = AssistantUiHairline,
                    modifier = Modifier.padding(start = 52.dp, end = 14.dp),
                )
            }
        }
    }
}

/**
 * Host for the Workspace sheet from the chat/assistant connector card: loads
 * the real catalog state first (so already-linked services show as متصل),
 * pre-checks [initialServices], and starts the link with only the selection.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotWorkspaceConnectSheet(
    preview: Boolean = false,
    initialServices: Set<String> = emptySet(),
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var connector by remember { mutableStateOf<BotConnector?>(null) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<BotConnectorNotice?>(null) }

    fun fallback(): BotConnector =
        BotConnectorCatalog.spec(BotWorkspaceServices.CONNECTOR_ID)
            ?.let { BotConnectorCatalog.toConnector(it) }
            ?: BotConnector(id = BotWorkspaceServices.CONNECTOR_ID, nameAr = "Google Workspace", nameEn = "Google Workspace")

    LaunchedEffect(preview) {
        if (preview) {
            connector = sampleBotConnectors().firstOrNull { it.isWorkspace } ?: fallback()
            return@LaunchedEffect
        }
        when (val res = BotApi.listConnectors()) {
            is BotApiResult.Success ->
                connector = res.data.firstOrNull { it.isWorkspace } ?: fallback()
            is BotApiResult.ComingSoon -> {
                connector = fallback()
                notice = BotConnectorNotice(res.messageAr, res.messageEn, false)
            }
            is BotApiResult.Error -> {
                connector = fallback()
                notice = BotConnectorNotice(res.error.message(false), res.error.message(true), false)
            }
        }
    }

    val current = connector
    if (current == null) {
        ModalBottomSheet(onDismissRequest = onDismiss, containerColor = AssistantUiBg) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 36.dp, top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                NajeLoader(Modifier.size(26.dp), color = Ink, strokeWidth = 2.dp)
                Spacer(Modifier.height(12.dp))
                Text(bc("عم نحمّل الخدمات…", "Loading services…"), color = W.muted, fontSize = 13.sp)
            }
        }
        return
    }

    BotConnectorConnectSheet(
        connector = current,
        busy = busy,
        initialServices = initialServices,
        choosePrompt = true,
        notice = notice,
        onContinue = { services ->
            if (preview) {
                notice = BotConnectorNotice(
                    "معاينة بس — ما بدأ ربط حقيقي.",
                    "Preview only — no real connection was started.",
                    false,
                )
            } else if (!busy) {
                busy = true
                notice = null
                scope.launch {
                    when (val r = BotApi.connectConnector(current.id, services)) {
                        is BotApiResult.Success -> {
                            r.data.connector?.let { connector = it }
                            val url = r.data.authUrl
                            if (url != null) {
                                if (openConnectorUrl(ctx, url)) {
                                    onDismiss()
                                } else {
                                    notice = BotConnectorNotice(
                                        "ما قدرنا نفتح المتصفح على هاد الجهاز — جرّب من جهاز فيه متصفح أو حدّث المتصفح وحاول مرة ثانية.",
                                        "Couldn't open a browser on this device — try a device with a browser, or update the browser and retry.",
                                        false,
                                    )
                                }
                            } else {
                                notice = BotConnectorNotice(
                                    "تم بدء الربط — كمّل الخطوات ورجع.",
                                    "Sign-in started — finish the steps and come back.",
                                    true,
                                )
                            }
                        }
                        is BotApiResult.ComingSoon ->
                            notice = BotConnectorNotice(r.messageAr, r.messageEn, false)
                        is BotApiResult.Error ->
                            notice = BotConnectorNotice(r.error.message(false), r.error.message(true), false)
                    }
                    busy = false
                }
            }
        },
        onDismiss = onDismiss,
    )
}

@Composable
private fun ConnectPoint(icon: ImageVector, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(bottom = 22.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp)
            Spacer(Modifier.height(4.dp))
            Text(body, color = W.muted, fontSize = 14.sp, lineHeight = 21.sp)
        }
    }
}
