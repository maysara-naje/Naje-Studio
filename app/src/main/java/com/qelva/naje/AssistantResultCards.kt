package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject

/*
 * D9 (Refs #85): assistant result cards for Build/publish and studios.
 *
 * Web contract status (verified against the local naje-qv mirror,
 * 2026-12-21): the #119 card type names from the issue — `build_progress`,
 * `build_preview`, `publish_choice`, `published_link`, `domain_records` —
 * do NOT exist anywhere in that mirror's `src/` (searched exact names and
 * camelCase/alternate spellings: buildProgress only appears as an unrelated
 * builder field, publishChoice/publishedLink/domainRecords/interactiveCard
 * have zero hits). There is no unified assistant-card envelope on the web
 * side yet. What the mirror DOES establish, and what this parser aligns to:
 *  - Custom-domain records (`src/api/buildPublish.ts` domainOut):
 *    `{ object: 'build.domain', domain, verified, txt_ok, point_ok,
 *       records: [{ type: 'CNAME'|'TXT', name, value }], ssl }`, verified
 *    via `POST /build/projects/:pid/domain/verify` (Android: /v1/...).
 *    Publish itself is `POST /build/projects/:pid/publish { slug }` with a
 *    single server publish domain; a per-publish `domain` choice field is
 *    NOT in the mirror (dual-domain is D1/B13 work), so the publish-choice
 *    callback forwards it best-effort and only reports server success.
 *  - Approvals (`src/lib/bot/approvals/types.ts` ApprovalPublicView):
 *    `{ id, botId, taskId, tool, kind, target, summary, details, cost,
 *       status: pending|approved|denied|expired, decision }`, decided via
 *    the existing BotApi.decideApproval (`POST /api/bot/approvals/:id`).
 *  - Sub-agents (`src/components/najeBot/SubagentsPanel.tsx`):
 *    `{ taskId, kind, titleAr, status, progress, statusLineAr,
 *       cancellable }`, cancelled via `POST /api/bot/subagents/:id/cancel`
 *    (existing BotApi.cancelSubagent). No status "pill" component exists
 *    on web; the pill here is the Android rendering of that same shape.
 *  - Route cards (`src/lib/najeRoute.ts`): `{ id, type: naje_build|
 *    naje_brand|naje_imagine|naje_video|naje_voice|naje_telegram,
 *    prefill }` — already rendered by NajeRouteCards in the main chat;
 *    deliberately NOT re-parsed here.
 *  - No brand/motion/imagine/audio result-card shapes exist in the mirror;
 *    media cards below accept the generic link/result shapes the Android
 *    task payload already carries (`links: [{ url, kind, title }]`).
 *
 * So this is a tolerant forward-compatible parser: it accepts the #119
 * names plus reasonable aliases/nesting, ignores unknown cards, and never
 * breaks old tasks (absent fields => no cards). When #119 lands on the
 * server, only alias additions should be needed here.
 */

enum class AssistantCardKind(val wire: String) {
    BUILD_PROGRESS("build_progress"),
    BUILD_PREVIEW("build_preview"),
    PUBLISH_CHOICE("publish_choice"),
    PUBLISHED_LINK("published_link"),
    DOMAIN_RECORDS("domain_records"),
    APPROVAL("approval"),
    BRAND_RESULT("brand_result"),
    MOTION_RESULT("motion_result"),
    IMAGINE_RESULT("imagine_result"),
    AUDIO_RESULT("audio_result"),
    SUBAGENTS("subagents"),
    QUESTION("question"),
    CONNECTOR("connector"),
    /** Secure field card: a secret is typed here, never into the chat. */
    SECRET("secret.card"),
}

/** One DNS record row of a domain_records card (web domainOut shape). */
data class AssistantDnsRecord(
    val type: String,
    val name: String,
    val value: String,
    /** Per-record verification when the server reports it (txt_ok/point_ok). */
    val ok: Boolean? = null,
)

/** One publish-domain option of a publish_choice card. */
data class AssistantPublishOption(
    /** "naje.me" | "qelva.site" | "custom" (or a server-provided id). */
    val id: String,
    val label: String = "",
    val url: String = "",
    val selected: Boolean = false,
)

/** One background worker row of a subagents status card/pill. */
data class AssistantWorker(
    val id: String,
    val title: String = "",
    val status: String = "",
    val progressPercent: Int? = null,
    val statusLine: String = "",
    val cancellable: Boolean = false,
) {
    val isRunning: Boolean
        get() = status.lowercase() in setOf("running", "queued", "pending", "working", "active", "waiting_approval")

    val canCancel: Boolean get() = cancellable && isRunning && id.isNotBlank()
}

/**
 * Pure assistant result-card model. Every field is optional beyond [kind]
 * so partial/legacy payloads still render something honest.
 */
data class AssistantResultCard(
    val kind: AssistantCardKind,
    val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val status: String = "",
    val progressPercent: Int? = null,
    val steps: List<String> = emptyList(),
    val doneSteps: Int? = null,
    val url: String = "",
    val alternateUrl: String = "",
    val thumbnailUrl: String = "",
    val projectId: String = "",
    val slug: String = "",
    val domain: String = "",
    val options: List<AssistantPublishOption> = emptyList(),
    val records: List<AssistantDnsRecord> = emptyList(),
    val verified: Boolean? = null,
    val approvalId: String = "",
    val costPoints: Double? = null,
    val workers: List<AssistantWorker> = emptyList(),
    val runningWorkers: Int? = null,
    val totalWorkers: Int? = null,
    /** Question-card choices (server-sent labels; tapping sends the label). */
    val choices: List<String> = emptyList(),
    /** Connector-card target id/name when the server names one. */
    val connectorId: String = "",
    /** Workspace service(s) the assistant needs (gmail/drive/docs/…), pre-checked in the sheet. */
    val connectorServices: List<String> = emptyList(),
    /** Secret card: which fields to collect (password/username/apikey/address/otp). */
    val secretFields: List<String> = emptyList(),
    /** Secret card: where a persistent value belongs in the vault ('login' | 'personal'). */
    val vaultKind: String = "",
    /** Secret card: the site the secret is for, when the server names one. */
    val site: String = "",
) {
    /** Workers actually running: explicit list wins, else the server count. */
    val runningCount: Int
        get() = if (workers.isNotEmpty()) workers.count { it.isRunning } else (runningWorkers ?: 0)

    val workerCount: Int
        get() = if (workers.isNotEmpty()) workers.size else (totalWorkers ?: runningWorkers ?: 0)

    /** Approval buttons only for an explicitly pending (or unstated) card. */
    val approvalActionable: Boolean
        get() = kind == AssistantCardKind.APPROVAL &&
            status.lowercase() in setOf("", "pending", "waiting", "waiting_approval", "open", "requested")

    /**
     * Workspace services this card asks to link, resolved from the explicit
     * service list and from a service named as the connector itself
     * (e.g. `connectorId: "gmail"`). Empty for non-Workspace cards.
     */
    val requestedWorkspaceServices: List<String>
        get() = BotWorkspaceServices.sanitize(
            connectorServices + listOfNotNull(BotWorkspaceServices.canonicalId(connectorId)),
        )

    /** True when the card targets the Workspace connector or one of its services. */
    val isWorkspaceConnectorCard: Boolean
        get() = kind == AssistantCardKind.CONNECTOR &&
            (BotWorkspaceServices.isConnectorId(connectorId) || requestedWorkspaceServices.isNotEmpty())

    /** Stable dedupe key across the several places a card can appear. */
    val dedupeKey: String
        get() = listOf(kind.wire, id, approvalId, url, domain, title).joinToString("|")
}

/** The five kinds of secret a card may collect, in the order the server sent them. */
private val SECRET_FIELD_KEYS = setOf("password", "username", "apikey", "address", "city", "country", "otp")

/** Known secret fields of a secret card; unknown names are dropped, never guessed. */
private fun parseSecretFields(scopes: List<JSONObject>): List<String> {
    val arr = scopes.array("fields", "secretFields", "secret_fields") ?: return emptyList()
    val out = mutableListOf<String>()
    for (i in 0 until arr.length()) {
        val key = arr.optString(i).trim().lowercase().replace("-", "").replace("_", "")
        val normalized = when (key) {
            "password", "passcode" -> "password"
            "username", "user" -> "username"
            "apikey", "token", "secretkey" -> "apikey"
            "address", "shippingaddress" -> "address"
            "city", "town" -> "city"
            "country", "state" -> "country"
            "otp", "code", "verificationcode", "onetimecode" -> "otp"
            else -> ""
        }
        if (normalized.isNotEmpty() && normalized in SECRET_FIELD_KEYS && normalized !in out) out += normalized
    }
    return out
}

/** Actions a rendered card can emit; the chat host wires them to real APIs. */
sealed class AssistantCardAction {
    data class OpenUrl(val url: String) : AssistantCardAction()
    data class CopyText(val text: String) : AssistantCardAction()

    /**
     * Publish-domain choice. [optionId] is naje.me | qelva.site | custom.
     * Host contract: with [projectId]+[slug] it may call the existing
     * publish endpoint (the `domain` field is not yet confirmed server-side,
     * so success must come from the server response, never assumed);
     * "custom" and missing project data degrade to guidance, not fake success.
     */
    data class PublishChoice(
        val card: AssistantResultCard,
        val optionId: String,
    ) : AssistantCardAction()

    /**
     * Domain verification. Host contract: with [AssistantResultCard.projectId]
     * call `POST /v1/build/projects/:id/domain/verify` (confirmed endpoint)
     * and report the returned verified flag; without it, guidance only.
     */
    data class VerifyDomain(val card: AssistantResultCard) : AssistantCardAction()

    /**
     * Approve/deny. Host contract: with an approvalId use
     * BotApi.decideApproval; without one, fall back to the task permission
     * decision when the task is waiting for permission; otherwise guidance.
     */
    data class ApprovalDecision(val card: AssistantResultCard, val approve: Boolean) : AssistantCardAction()

    /** Cancel one background worker via BotApi.cancelSubagent. */
    data class CancelWorker(val card: AssistantResultCard, val worker: AssistantWorker) : AssistantCardAction()

    /** Question-card answer: host sends [text] as the user's real reply. */
    data class AnswerQuestion(val card: AssistantResultCard, val text: String) : AssistantCardAction()

    /** Connector card: host opens the real connectors sheet to link/manage. */
    data class OpenConnectors(val card: AssistantResultCard) : AssistantCardAction()

    /**
     * A secret typed into a secret card. The values go straight to the vault (or
     * to the one-time-code route); they are never written into the chat.
     */
    data class SubmitSecret(val card: AssistantResultCard, val values: Map<String, String>) : AssistantCardAction()
}

// ── Kind normalization ───────────────────────────────────────────────────────

private val CARD_KIND_ALIASES: Map<String, AssistantCardKind> = mapOf(
    "build_progress" to AssistantCardKind.BUILD_PROGRESS,
    "buildprogress" to AssistantCardKind.BUILD_PROGRESS,
    "build_status" to AssistantCardKind.BUILD_PROGRESS,
    "build" to AssistantCardKind.BUILD_PROGRESS,
    "build_preview" to AssistantCardKind.BUILD_PREVIEW,
    "buildpreview" to AssistantCardKind.BUILD_PREVIEW,
    "preview" to AssistantCardKind.BUILD_PREVIEW,
    "site_preview" to AssistantCardKind.BUILD_PREVIEW,
    "app_preview" to AssistantCardKind.BUILD_PREVIEW,
    "publish_choice" to AssistantCardKind.PUBLISH_CHOICE,
    "publishchoice" to AssistantCardKind.PUBLISH_CHOICE,
    "publish_options" to AssistantCardKind.PUBLISH_CHOICE,
    "publish_domain" to AssistantCardKind.PUBLISH_CHOICE,
    "domain_choice" to AssistantCardKind.PUBLISH_CHOICE,
    "published_link" to AssistantCardKind.PUBLISHED_LINK,
    "publishedlink" to AssistantCardKind.PUBLISHED_LINK,
    "published" to AssistantCardKind.PUBLISHED_LINK,
    "publish_result" to AssistantCardKind.PUBLISHED_LINK,
    "site_link" to AssistantCardKind.PUBLISHED_LINK,
    "domain_records" to AssistantCardKind.DOMAIN_RECORDS,
    "domainrecords" to AssistantCardKind.DOMAIN_RECORDS,
    "build.domain" to AssistantCardKind.DOMAIN_RECORDS,
    "custom_domain" to AssistantCardKind.DOMAIN_RECORDS,
    "dns_records" to AssistantCardKind.DOMAIN_RECORDS,
    "domain" to AssistantCardKind.DOMAIN_RECORDS,
    "secret.card" to AssistantCardKind.SECRET,
    "secret_card" to AssistantCardKind.SECRET,
    "secret" to AssistantCardKind.SECRET,
    "secret_fields" to AssistantCardKind.SECRET,
    "approval" to AssistantCardKind.APPROVAL,
    "approval_card" to AssistantCardKind.APPROVAL,
    "approval_request" to AssistantCardKind.APPROVAL,
    "bot.approval" to AssistantCardKind.APPROVAL,
    "brand_result" to AssistantCardKind.BRAND_RESULT,
    "brand" to AssistantCardKind.BRAND_RESULT,
    "brand_kit" to AssistantCardKind.BRAND_RESULT,
    "logo_result" to AssistantCardKind.BRAND_RESULT,
    "motion_result" to AssistantCardKind.MOTION_RESULT,
    "motion" to AssistantCardKind.MOTION_RESULT,
    "video_result" to AssistantCardKind.MOTION_RESULT,
    "video" to AssistantCardKind.MOTION_RESULT,
    "imagine_result" to AssistantCardKind.IMAGINE_RESULT,
    "imagine" to AssistantCardKind.IMAGINE_RESULT,
    "image_result" to AssistantCardKind.IMAGINE_RESULT,
    "image" to AssistantCardKind.IMAGINE_RESULT,
    "audio_result" to AssistantCardKind.AUDIO_RESULT,
    "audio" to AssistantCardKind.AUDIO_RESULT,
    "voice_result" to AssistantCardKind.AUDIO_RESULT,
    "subagents" to AssistantCardKind.SUBAGENTS,
    "sub_agents" to AssistantCardKind.SUBAGENTS,
    "subagents_status" to AssistantCardKind.SUBAGENTS,
    "subagent_status" to AssistantCardKind.SUBAGENTS,
    "workers" to AssistantCardKind.SUBAGENTS,
    "background_agents" to AssistantCardKind.SUBAGENTS,
    "question" to AssistantCardKind.QUESTION,
    "question_card" to AssistantCardKind.QUESTION,
    "ask_user" to AssistantCardKind.QUESTION,
    "choice" to AssistantCardKind.QUESTION,
    "connector" to AssistantCardKind.CONNECTOR,
    "connector_card" to AssistantCardKind.CONNECTOR,
    "connect" to AssistantCardKind.CONNECTOR,
)

/** Normalize a raw card type/kind/object string; null = not a result card. */
fun normalizeAssistantCardKind(raw: String?): AssistantCardKind? {
    val key = raw?.trim()?.lowercase()?.replace('-', '_').orEmpty()
    if (key.isEmpty()) return null
    return CARD_KIND_ALIASES[key] ?: CARD_KIND_ALIASES[key.replace("_", "")]
}

/**
 * Alternate publish-domain URL: swaps the naje.me / qelva.site suffix of a
 * published site URL. Returns "" when the URL is not on either domain.
 */
fun alternatePublishUrl(url: String): String {
    val clean = url.trim()
    val hostEnd = clean.indexOf('/', startIndex = clean.indexOf("://").let { if (it < 0) 0 else it + 3 })
    val head = if (hostEnd < 0) clean else clean.substring(0, hostEnd)
    val tail = if (hostEnd < 0) "" else clean.substring(hostEnd)
    return when {
        head.endsWith(".naje.me", ignoreCase = true) ->
            head.dropLast(".naje.me".length) + ".qelva.site" + tail
        head.endsWith(".qelva.site", ignoreCase = true) ->
            head.dropLast(".qelva.site".length) + ".naje.me" + tail
        else -> ""
    }
}

/** Default publish options (naje.me first, per D1/D9), URLs from the slug. */
fun defaultPublishOptions(slug: String, selectedId: String = ""): List<AssistantPublishOption> {
    val s = slug.trim().lowercase()
    fun siteUrl(domain: String) = if (s.isNotEmpty()) "https://$s.$domain" else ""
    return listOf(
        AssistantPublishOption("naje.me", "naje.me", siteUrl("naje.me"), selectedId == "naje.me"),
        AssistantPublishOption("qelva.site", "qelva.site", siteUrl("qelva.site"), selectedId == "qelva.site"),
        AssistantPublishOption("custom", "", "", selectedId == "custom"),
    )
}

// ── Tolerant JSON reading ────────────────────────────────────────────────────

/** Nested containers a card payload may hide inside, outermost first. */
private fun JSONObject.cardScopes(): List<JSONObject> {
    val scopes = mutableListOf(this)
    for (key in listOf("payload", "data", "card", "result", "approval", "domain", "build", "publish")) {
        optJSONObject(key)?.let { scopes += it }
    }
    return scopes
}

private fun List<JSONObject>.str(vararg keys: String): String {
    for (scope in this) for (key in keys) {
        if (scope.has(key) && !scope.isNull(key)) {
            val v = scope.optString(key).trim()
            if (v.isNotEmpty() && v != "null") return v
        }
    }
    return ""
}

private fun List<JSONObject>.boolOrNull(vararg keys: String): Boolean? {
    for (scope in this) for (key in keys) {
        if (scope.has(key) && !scope.isNull(key)) {
            val raw = scope.opt(key)
            when (raw) {
                is Boolean -> return raw
                is String -> when (raw.trim().lowercase()) {
                    "true", "1", "yes" -> return true
                    "false", "0", "no" -> return false
                }
                is Number -> return raw.toInt() != 0
            }
        }
    }
    return null
}

private fun List<JSONObject>.doubleOrNull(vararg keys: String): Double? {
    for (scope in this) for (key in keys) {
        if (scope.has(key) && !scope.isNull(key)) {
            val v = scope.optDouble(key, Double.NaN)
            if (!v.isNaN()) return v
            scope.optString(key).trim().toDoubleOrNull()?.let { return it }
        }
    }
    return null
}

private fun List<JSONObject>.array(vararg keys: String): JSONArray? {
    for (scope in this) for (key in keys) {
        scope.optJSONArray(key)?.let { return it }
    }
    return null
}

private fun List<JSONObject>.obj(vararg keys: String): JSONObject? {
    for (scope in this) for (key in keys) {
        scope.optJSONObject(key)?.let { return it }
    }
    return null
}

/**
 * Requested Workspace service(s) on a connector card. Accepts `service` /
 * `neededService` / `requestedService` (string) and `services` /
 * `requestedServices` / `neededServices` (array of ids or `{id}` objects).
 * Only known Workspace services survive, in catalog order.
 */
private fun parseConnectorServices(scopes: List<JSONObject>): List<String> {
    val raw = mutableListOf<String>()
    val single = scopes.str(
        "service", "neededService", "needed_service", "requestedService", "requested_service",
        "serviceId", "service_id",
    )
    if (single.isNotEmpty()) raw += single
    val preselected = scopes.array("preselectedServices", "preselected_services", "requestedServices", "requested_services", "neededServices", "needed_services")
    // The full `services` catalog lists every service; only fall back to it
    // when nothing was preselected/requested.
    val arr = preselected ?: if (single.isEmpty()) scopes.array("services") else null
    if (arr != null) {
        for (i in 0 until arr.length()) {
            when (val item = arr.opt(i)) {
                is String -> raw += item
                is JSONObject -> listOf(item).str("id", "service", "key", "name")
                    .takeIf { it.isNotEmpty() }?.let { raw += it }
            }
        }
    }
    return BotWorkspaceServices.sanitize(raw)
}

/** Only https links are openable from a card; anything else is dropped. */
internal fun safeCardUrl(raw: String): String {
    val v = raw.trim()
    return if (v.startsWith("https://", ignoreCase = true) && v.length > 8) v else ""
}

/**
 * Progress percent from tolerant shapes: explicit percent fields are 0–100;
 * a bare `progress`/`fraction` ≤ 1 is a fraction, > 1 is already a percent.
 * Falls back to done/total step counts when present.
 */
internal fun parseCardProgress(scopes: List<JSONObject>, doneSteps: Int?, totalSteps: Int): Int? {
    scopes.doubleOrNull("progressPercent", "progress_percent", "percent", "percentage")
        ?.let { return it.toInt().coerceIn(0, 100) }
    scopes.doubleOrNull("progress", "fraction", "ratio")?.let { v ->
        val pct = if (v in 0.0..1.0) v * 100 else v
        return pct.toInt().coerceIn(0, 100)
    }
    if (doneSteps != null && totalSteps > 0) {
        return (doneSteps * 100 / totalSteps).coerceIn(0, 100)
    }
    return null
}

private fun parseCardSteps(scopes: List<JSONObject>): Pair<List<String>, Int?> {
    val arr = scopes.array("steps", "stages", "phases") ?: return emptyList<String>() to null
    val titles = mutableListOf<String>()
    var done = 0
    var sawDoneFlag = false
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i)
        if (obj != null) {
            val title = listOf(obj).str("title", "label", "name", "text", "intent")
            if (title.isNotEmpty()) titles += title.take(120)
            val status = listOf(obj).str("status", "state").lowercase()
            val ok = listOf(obj).boolOrNull("done", "ok", "completed")
            if (ok != null || status.isNotEmpty()) {
                sawDoneFlag = true
                if (ok == true || status in setOf("done", "completed", "succeeded", "success")) done++
            }
        } else {
            arr.optString(i).trim().takeIf { it.isNotEmpty() && it != "null" }
                ?.let { titles += it.take(120) }
        }
        if (titles.size >= 12) break
    }
    val explicitDone = scopes.doubleOrNull("doneSteps", "done_steps", "completedSteps", "currentStep")
        ?.toInt()?.coerceAtLeast(0)
    return titles to (explicitDone ?: if (sawDoneFlag) done else null)
}

private fun parsePublishOptions(
    scopes: List<JSONObject>,
    slug: String,
): List<AssistantPublishOption> {
    val selected = scopes.str("selectedDomain", "selected_domain", "selected", "domain", "choice")
        .lowercase()
    val arr = scopes.array("options", "domains", "choices")
    if (arr == null || arr.length() == 0) return defaultPublishOptions(slug, selected)
    val out = mutableListOf<AssistantPublishOption>()
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i)
        val rawId = if (obj != null) {
            listOf(obj).str("id", "domain", "value", "name", "label")
        } else {
            arr.optString(i).trim()
        }
        val id = when (rawId.lowercase()) {
            "naje.me", "naje", ".naje.me" -> "naje.me"
            "qelva.site", "qelva", ".qelva.site" -> "qelva.site"
            "custom", "custom_domain", "own_domain" -> "custom"
            else -> rawId.lowercase()
        }
        if (id.isEmpty() || out.any { it.id == id }) continue
        val label = if (obj != null) listOf(obj).str("label", "title", "name") else ""
        val url = if (obj != null) safeCardUrl(listOf(obj).str("url", "link", "href")) else ""
        val isSelected = (obj != null && listOf(obj).boolOrNull("selected", "isSelected") == true) ||
            id == selected
        out += AssistantPublishOption(id, label, url, isSelected)
    }
    // Always offer the three D9 choices even if the server sent a subset.
    for (fallback in defaultPublishOptions(slug, selected)) {
        if (out.none { it.id == fallback.id }) out += fallback
    }
    return out.take(6)
}

private fun parseDnsRecords(scopes: List<JSONObject>): List<AssistantDnsRecord> {
    val arr = scopes.array("records", "dnsRecords", "dns_records", "dns") ?: return emptyList()
    val txtOk = scopes.boolOrNull("txt_ok", "txtOk")
    val pointOk = scopes.boolOrNull("point_ok", "pointOk")
    val out = mutableListOf<AssistantDnsRecord>()
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val s = listOf(obj)
        val type = s.str("type", "recordType", "kind").uppercase().ifBlank { "CNAME" }
        val name = s.str("name", "host", "hostname")
        val value = s.str("value", "target", "content", "data")
        if (name.isEmpty() && value.isEmpty()) continue
        val ok = s.boolOrNull("ok", "verified", "valid")
            ?: when (type) {
                "TXT" -> txtOk
                "CNAME", "A", "AAAA" -> pointOk
                else -> null
            }
        out += AssistantDnsRecord(type.take(10), name.take(253), value.take(512), ok)
        if (out.size >= 8) break
    }
    return out
}

private fun parseWorkers(scopes: List<JSONObject>): List<AssistantWorker> {
    val arr = scopes.array("workers", "subagents", "subAgents", "agents", "runs", "items")
        ?: return emptyList()
    val out = mutableListOf<AssistantWorker>()
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val s = listOf(obj)
        val id = s.str("taskId", "id", "subagentId", "runId")
        val title = s.str("titleAr", "title", "name", "label", "summaryAr")
        val status = s.str("status", "state")
        if (id.isEmpty() && title.isEmpty() && status.isEmpty()) continue
        val progress = parseCardProgress(s, null, 0)
        out += AssistantWorker(
            id = id.take(128),
            title = title.take(120),
            status = status.lowercase().take(32),
            progressPercent = progress,
            statusLine = s.str("statusLineAr", "statusLine", "status_line", "line").take(160),
            // Web shape: explicit cancellable; absent => cancellable while running.
            cancellable = s.boolOrNull("cancellable", "canCancel") ?: true,
        )
        if (out.size >= 12) break
    }
    return out
}

/**
 * Parse one card object. Returns null for unknown kinds and for cards with
 * nothing renderable, so unknown server cards degrade to plain text.
 */
fun parseAssistantCard(json: JSONObject): AssistantResultCard? {
    val scopes = json.cardScopes()
    val kind = normalizeAssistantCardKind(
        scopes.str("type", "kind", "cardType", "card_type", "object"),
    ) ?: return null

    val slug = scopes.str("slug", "siteSlug", "appSlug").lowercase().take(64)
    val domain = scopes.str("domain", "customDomain", "hostname", "host")
        .takeUnless { it.startsWith("{") || it.startsWith("[") }.orEmpty()
        .removePrefix("https://").removePrefix("http://").substringBefore('/')
        .lowercase().take(253)
    var url = safeCardUrl(
        scopes.str(
            "url", "link", "href", "openUrl", "open_url", "previewUrl", "preview_url",
            "publishedUrl", "siteUrl", "videoUrl", "imageUrl", "audioUrl", "downloadUrl", "src",
        ),
    )
    if (url.isEmpty() && kind == AssistantCardKind.PUBLISHED_LINK && slug.isNotEmpty()) {
        url = "https://$slug.naje.me"
    }
    if (url.isEmpty() && kind == AssistantCardKind.DOMAIN_RECORDS && domain.isNotEmpty()) {
        url = "https://$domain"
    }
    var alternate = safeCardUrl(
        scopes.str("alternateUrl", "alternate_url", "altUrl", "fallbackUrl", "fallback_url", "secondaryUrl"),
    )
    if (alternate.isEmpty() && kind == AssistantCardKind.PUBLISHED_LINK) {
        alternate = alternatePublishUrl(url)
    }
    if (alternate == url) alternate = ""

    val (steps, doneSteps) = parseCardSteps(scopes)
    val workers = if (kind == AssistantCardKind.SUBAGENTS) parseWorkers(scopes) else emptyList()
    val records = if (kind == AssistantCardKind.DOMAIN_RECORDS) parseDnsRecords(scopes) else emptyList()
    val options = if (kind == AssistantCardKind.PUBLISH_CHOICE) {
        parsePublishOptions(scopes, slug)
    } else {
        emptyList()
    }

    val costObj = scopes.obj("cost")
    val cost = scopes.doubleOrNull("costPoints", "cost_points", "points")
        ?: costObj?.let { listOf(it).doubleOrNull("points", "charged", "amount") }

    val card = AssistantResultCard(
        kind = kind,
        id = scopes.str("id", "cardId", "card_id").take(128),
        title = scopes.str("title", "titleAr", "name", "heading", "summary", "summaryAr", "label").take(160),
        subtitle = scopes.str(
            "subtitle", "description", "details", "reason", "reasonAr", "body", "bodyAr", "text", "statusLineAr",
        ).take(400),
        status = scopes.str("status", "state", "phase").lowercase().take(32),
        progressPercent = parseCardProgress(scopes, doneSteps, steps.size),
        steps = steps,
        doneSteps = doneSteps,
        url = url,
        alternateUrl = alternate,
        thumbnailUrl = safeCardUrl(
            scopes.str("thumbnailUrl", "thumbnail", "poster", "coverUrl", "cover_url", "image", "thumb"),
        ),
        projectId = scopes.str("projectId", "project_id", "pid").take(128),
        slug = slug,
        domain = if (kind == AssistantCardKind.DOMAIN_RECORDS) domain else "",
        options = options,
        records = records,
        verified = scopes.boolOrNull("verified", "isVerified"),
        approvalId = if (kind == AssistantCardKind.APPROVAL) {
            scopes.str("approvalId", "approval_id", "id").take(128)
        } else {
            ""
        },
        costPoints = cost?.takeIf { it >= 0 },
        workers = workers,
        choices = if (kind == AssistantCardKind.QUESTION) parseChoices(scopes) else emptyList(),
        secretFields = if (kind == AssistantCardKind.SECRET) parseSecretFields(scopes) else emptyList(),
        vaultKind = if (kind == AssistantCardKind.SECRET) {
            scopes.str("vaultKind", "vault_kind", "vault").lowercase().take(16)
        } else {
            ""
        },
        site = if (kind == AssistantCardKind.SECRET) scopes.str("site", "website", "host").take(120) else "",
        connectorId = if (kind == AssistantCardKind.CONNECTOR) {
            scopes.str("connectorId", "connector_id", "connector", "provider").take(64)
        } else {
            ""
        },
        connectorServices = if (kind == AssistantCardKind.CONNECTOR) {
            parseConnectorServices(scopes)
        } else {
            emptyList()
        },
        runningWorkers = scopes.doubleOrNull(
            "runningWorkers", "running_workers", "runningCount", "activeCount", "active",
        )?.toInt()?.coerceAtLeast(0),
        totalWorkers = scopes.doubleOrNull("totalWorkers", "total_workers", "totalCount", "count")
            ?.toInt()?.coerceAtLeast(0),
    )

    // Nothing renderable => drop (the surrounding text still shows).
    val renderable = when (kind) {
        AssistantCardKind.BUILD_PROGRESS ->
            card.progressPercent != null || card.steps.isNotEmpty() || card.title.isNotEmpty() || card.status.isNotEmpty()
        AssistantCardKind.BUILD_PREVIEW, AssistantCardKind.PUBLISHED_LINK ->
            card.url.isNotEmpty() || card.title.isNotEmpty()
        AssistantCardKind.PUBLISH_CHOICE -> true // options always defaulted
        AssistantCardKind.DOMAIN_RECORDS -> card.records.isNotEmpty() || card.domain.isNotEmpty()
        AssistantCardKind.APPROVAL -> card.title.isNotEmpty() || card.approvalId.isNotEmpty()
        AssistantCardKind.BRAND_RESULT, AssistantCardKind.MOTION_RESULT,
        AssistantCardKind.IMAGINE_RESULT, AssistantCardKind.AUDIO_RESULT ->
            card.url.isNotEmpty() || card.thumbnailUrl.isNotEmpty() || card.title.isNotEmpty()
        AssistantCardKind.SUBAGENTS ->
            card.workers.isNotEmpty() || (card.runningWorkers ?: 0) > 0 || (card.totalWorkers ?: 0) > 0
        AssistantCardKind.QUESTION -> card.choices.isNotEmpty() && card.title.isNotEmpty()
        AssistantCardKind.CONNECTOR ->
            card.title.isNotEmpty() || card.connectorId.isNotEmpty() || card.connectorServices.isNotEmpty()
        // A secret card is renderable only when it actually asks for a field:
        // an empty one would be a card with nothing to fill in.
        AssistantCardKind.SECRET -> card.secretFields.isNotEmpty()
    }
    return if (renderable) card else null
}

private fun collectCardsFromArray(arr: JSONArray?, into: MutableList<AssistantResultCard>) {
    if (arr == null) return
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        // Content-part shape: { type: "card", card: { type: "build_preview", … } }
        val nested = obj.optJSONObject("card")
        val parsed = parseAssistantCard(obj) ?: nested?.let { parseAssistantCard(it) }
        if (parsed != null) into += parsed
    }
}

/**
 * All result cards carried by an assistant task/message JSON, in display
 * order, deduped and capped. Sources, in order:
 *  1. explicit `cards` / `resultCards` / `result_cards` arrays,
 *  2. a single `card` / `resultCard` object,
 *  3. message `parts` / `content` arrays,
 *  4. per-step `card` objects (or steps that are themselves cards),
 *  5. a `domain` object in the web domainOut shape,
 *  6. an `approval` object in the ApprovalPublicView shape,
 *  7. a `subagents` / `workers` array on the task,
 *  8. result `links` whose kind is a studio result (brand/motion/video/
 *     imagine) — plain image/audio/file links keep their existing rendering.
 * Old tasks without any of these return an empty list.
 */
fun parseAssistantCards(json: JSONObject): List<AssistantResultCard> {
    val out = mutableListOf<AssistantResultCard>()
    val scopes = listOf(json)

    collectCardsFromArray(scopes.array("cards", "resultCards", "result_cards"), out)
    scopes.obj("card", "resultCard", "result_card")?.let { parseAssistantCard(it)?.let(out::add) }
    collectCardsFromArray(scopes.array("parts", "content"), out)

    val steps = json.optJSONArray("steps")
    if (steps != null) {
        for (i in 0 until steps.length()) {
            val step = steps.optJSONObject(i) ?: continue
            step.optJSONObject("card")?.let { parseAssistantCard(it)?.let(out::add) }
            // A step that explicitly declares itself a card. Only cardType
            // counts here: a step's own kind/type describes the tool, and
            // must never turn an ordinary step into a result card.
            val stepKind = normalizeAssistantCardKind(
                listOf(step).str("cardType", "card_type"),
            )
            if (stepKind != null) {
                val withType = JSONObject(step.toString()).put("type", stepKind.wire)
                parseAssistantCard(withType)?.let(out::add)
            }
        }
    }

    json.optJSONObject("domain")?.let { domainObj ->
        if (domainObj.has("records") || domainObj.has("verified")) {
            val withType = JSONObject(domainObj.toString()).put("type", "domain_records")
            parseAssistantCard(withType)?.let(out::add)
        }
    }
    json.optJSONObject("approval")?.let { approvalObj ->
        val withType = JSONObject(approvalObj.toString()).put("type", "approval")
        parseAssistantCard(withType)?.let(out::add)
    }
    val workersArr = scopes.array("subagents", "subAgents", "workers")
    if (workersArr != null && workersArr.length() > 0) {
        parseAssistantCard(
            JSONObject().put("type", "subagents").put("workers", workersArr),
        )?.let(out::add)
    }

    val links = json.optJSONArray("links")
    if (links != null) {
        for (i in 0 until links.length()) {
            val link = links.optJSONObject(i) ?: continue
            val linkKind = link.optString("kind").trim().lowercase()
            // A plain "image" result link keeps the existing rich image rendering;
            // only explicit imagine results (imagine / image_result) become cards.
            if (linkKind == "image") continue
            val kind = normalizeAssistantCardKind(linkKind)
            // Only studio results become cards; image/audio/file links are
            // already rendered richly by the existing link view.
            if (kind == AssistantCardKind.BRAND_RESULT ||
                kind == AssistantCardKind.MOTION_RESULT ||
                kind == AssistantCardKind.IMAGINE_RESULT
            ) {
                val withType = JSONObject(link.toString()).put("type", kind.wire)
                parseAssistantCard(withType)?.let(out::add)
            }
        }
    }

    return out.distinctBy { it.dedupeKey }.take(8)
}

/** Question choices: array of strings or {label/text/value} objects. */
private fun parseChoices(scopes: List<JSONObject>): List<String> {
    for (scope in scopes) {
        for (key in listOf("choices", "options", "answers", "buttons")) {
            val arr = scope.optJSONArray(key) ?: continue
            val out = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val item = arr.opt(i)
                val label = when (item) {
                    is String -> item
                    is JSONObject -> listOf("label", "text", "value", "title", "labelAr")
                        .firstNotNullOfOrNull { k -> item.optString(k).takeIf { it.isNotBlank() } } ?: ""
                    else -> ""
                }.trim().take(80)
                if (label.isNotEmpty() && label !in out) out += label
                if (out.size >= 6) break
            }
            if (out.isNotEmpty()) return out
        }
    }
    return emptyList()
}
