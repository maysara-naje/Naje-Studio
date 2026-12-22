package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

internal const val CREATIVE_PRO_PREFS = "creative_ai_pro_v1"
internal const val CREATIVE_PRO_ACTIVATION_KEY = "creative_pro_activation_code"
internal const val CREATIVE_BACKUP_MAX_BYTES = 8 * 1024 * 1024

internal data class AdminCodeItem(
    val code: String,
    val name: String,
    val limit: Int,
    val usage: Int,
    val features: String,
)

internal fun isMagicCreativeActivation(code: String): Boolean {
    val v = code.trim()
    return v.equals("NAJE_AUTHENTICATED", ignoreCase = true) ||
        v.equals("naje_authenticated", ignoreCase = true)
}

internal fun sanitizeCreativeActivationCode(stored: String): String {
    val v = stored.trim()
    if (v.isEmpty() || isMagicCreativeActivation(v)) return ""
    return v
}

internal fun applyCreativeActivationCode(body: JSONObject, code: String): JSONObject {
    val clean = sanitizeCreativeActivationCode(code)
    if (clean.isNotBlank()) body.put("activationCode", clean)
    else body.remove("activationCode")
    return body
}

internal fun loadVerifiedCreativeActivationCode(ctx: android.content.Context): String =
    sanitizeCreativeActivationCode(
        ctx.getSharedPreferences(CREATIVE_PRO_PREFS, android.content.Context.MODE_PRIVATE)
            .getString(CREATIVE_PRO_ACTIVATION_KEY, "")
            .orEmpty(),
    )

internal fun creativelyGalleryItemKey(id: String, index: Int, tab: String): String =
    "${tab}#${index}#${id.ifBlank { "d" }}"

internal fun redeemCodePrefix(name: String): String {
    val cleaned = name.trim().uppercase().replace(Regex("[^A-Z0-9]"), "").take(8)
    return cleaned.ifBlank { "NAJE" }
}

/** Body for POST /api/admin/bulk-codes (server.ts: count, points, maxUsage, prefix). */
internal fun bulkCodesCreateBody(name: String, maxUsage: Int, points: Int = 100): JSONObject =
    JSONObject()
        .put("count", 1)
        .put("points", points.coerceAtLeast(1))
        .put("maxUsage", maxUsage.coerceAtLeast(1))
        .put("prefix", redeemCodePrefix(name))

internal fun parseAdminCodeItem(o: JSONObject): AdminCodeItem? {
    val code = o.optString("code").ifBlank { o.optString("id") }.trim()
    if (code.isBlank() || code == "null") return null
    val limit = when {
        o.has("maxUsage") && !o.isNull("maxUsage") -> o.optInt("maxUsage")
        o.has("limit") && !o.isNull("limit") -> o.optInt("limit")
        o.has("maxUses") && !o.isNull("maxUses") -> o.optInt("maxUses")
        else -> 10
    }.coerceAtLeast(1)
    val usage = when {
        o.has("usageCount") && !o.isNull("usageCount") -> o.optInt("usageCount")
        o.has("usage") && !o.isNull("usage") -> o.optInt("usage")
        o.has("uses") && !o.isNull("uses") -> o.optInt("uses")
        o.has("used") && !o.isNull("used") -> when (val rawUsed = o.opt("used")) {
            is Boolean -> if (rawUsed) 1 else 0
            is Number -> rawUsed.toInt()
            else -> o.optInt("used")
        }
        else -> 0
    }.coerceAtLeast(0)
    val points = o.optInt("points", 0)
    val features = o.optString("features").ifBlank { o.optString("feature") }.ifBlank {
        if (points > 0) "points:$points" else "all"
    }
    val name = o.optString("name").ifBlank { o.optString("label") }.ifBlank {
        o.optString("batchId").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
    }.ifBlank { if (points > 0) "$points pts" else "Subscriber" }
    return AdminCodeItem(
        code = code,
        name = name,
        limit = limit,
        usage = usage,
        features = features,
    )
}

internal fun parseAdminCodeItems(raw: String): List<AdminCodeItem> {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed == "null") return emptyList()
    val arr = when {
        trimmed.startsWith("[") -> JSONArray(trimmed)
        else -> {
            val o = JSONObject(trimmed)
            o.optJSONArray("codes")
                ?: o.optJSONArray("items")
                ?: o.optJSONArray("data")
                ?: JSONArray()
        }
    }
    return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { parseAdminCodeItem(it) } }
}

internal fun writeUtf8OrThrow(out: OutputStream?, raw: String) {
    val stream = out ?: throw IllegalStateException("cannot open output stream")
    stream.use { it.write(raw.toByteArray(Charsets.UTF_8)) }
}

internal fun readCappedBytes(input: InputStream, maxBytes: Int = CREATIVE_BACKUP_MAX_BYTES): ByteArray {
    val buf = ByteArrayOutputStream()
    val tmp = ByteArray(16 * 1024)
    var total = 0
    while (true) {
        val n = input.read(tmp)
        if (n < 0) break
        total += n
        if (total > maxBytes) throw IllegalArgumentException("backup too large")
        buf.write(tmp, 0, n)
    }
    return buf.toByteArray()
}

internal fun parseCreativeSessionsBackup(bytes: ByteArray, maxBytes: Int = CREATIVE_BACKUP_MAX_BYTES): JSONArray {
    if (bytes.size > maxBytes) throw IllegalArgumentException("backup too large")
    val raw = bytes.toString(Charsets.UTF_8)
    val arr = JSONArray(raw)
    if (arr.length() <= 0) throw IllegalArgumentException("empty")
    return arr
}

internal object CreativeAdminApi {
    /** Real list lives on GET /api/admin/system-data (requireAdmin). GET /api/admin/bulk-codes is not mounted. */
    suspend fun listCodes(): List<AdminCodeItem> =
        parseAdminCodeItems(Backend.get("/api/admin/system-data"))

    suspend fun createCode(name: String, limit: Int): AdminCodeItem {
        val res = Backend.call("/api/admin/bulk-codes", bulkCodesCreateBody(name, limit))
        return parseAdminCodeItems(res.toString()).firstOrNull()
            ?: parseAdminCodeItem(res)
            ?: error("server did not return a code")
    }

    /** Web admin deletes via Firestore; this worktree cannot add a DELETE route. */
    suspend fun deleteCode(code: String) {
        if (code.isBlank()) return
        error("server has no delete route for redeem codes")
    }
}

internal fun messageForRedeemResult(res: JSONObject, en: Boolean): String {
    val msg = res.optString("message").takeIf { it.isNotBlank() && it != "null" }
    if (msg != null) return msg
    val added = res.optDouble("addedPoints").takeIf {
        res.has("addedPoints") && !res.isNull("addedPoints") && !it.isNaN() && it > 0.0
    }
    if (added != null) {
        val n = if (added % 1.0 == 0.0) added.toInt().toString() else added.toString()
        return Loc.pick("تم قبول الكود. انضافت $n نقطة.", "Code accepted. $n points added.", en)
    }
    if (res.optBoolean("ok", true) || res.optBoolean("redeemed", false)) {
        return Loc.pick("تم قبول الكود.", "Code accepted.", en)
    }
    return Loc.pick("ما قدرنا نستخدم هاد الكود.", "Could not redeem this code.", en)
}
