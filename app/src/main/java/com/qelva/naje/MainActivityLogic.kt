package com.qelva.naje

import org.json.JSONObject

/**
 * Pure, UI-free helpers behind the MainActivity fixes (dec3-fix/android-MainActivity-151).
 * Kept free of tr()/Lang/Compose so unit tests can cover them on the JVM.
 */

/** Debug-only launch extras. Release builds must behave as if no extras were passed. */
fun resolveStartArgs(
    preview: Boolean,
    screen: String?,
    studio: String?,
    draft: String?,
    dark: Boolean?,
    chatType: String?,
): StartArgs = if (preview) StartArgs(screen, studio, draft.orEmpty(), dark, chatType) else StartArgs()

/** A remote chat document id: "_id" first, "id" as fallback, null when neither is usable. */
fun historyDocId(o: JSONObject): String? =
    o.optString("_id").ifBlank { o.optString("id") }.takeIf { it.isNotBlank() }

/** Remote-first history merge without duplicate keys (LazyColumn keys must be unique). */
fun mergeHistoryRows(
    remote: List<Triple<String, String, Long>>,
    local: List<Triple<String, String, Long>>,
): List<Triple<String, String, Long>> =
    (remote + local).distinctBy { it.first }.sortedByDescending { it.third }

/**
 * Gift-code input normalisation: uppercase Latin, keep letters/digits and dashes,
 * drop spaces and anything else, cap the length. Never force an XXXX-XXXX shape:
 * longer server codes (bulk codes, prefixed codes) must survive intact.
 */
fun normalizeRedeemCode(raw: String): String =
    raw.uppercase().filter { it.isLetterOrDigit() || it == '-' }.trim('-').take(32)

/** Minimum legal age for onboarding. 13+ (parental-consent / store-policy floor). */
const val MIN_ONBOARDING_AGE = 13
const val MAX_ONBOARDING_AGE = 120
fun isOnboardingAgeValid(n: Int?): Boolean = n != null && n in MIN_ONBOARDING_AGE..MAX_ONBOARDING_AGE

/** Immutable notification row so Compose list diffing sees a new value on read/unread flips. */
data class NotifItem(
    val id: String,
    val title: String,
    val message: String,
    val read: Boolean,
    val time: Long,
    val approvalId: String,
    val botId: String?,
    val link: String,
)

fun JSONObject.toNotifItem(): NotifItem = NotifItem(
    id = optString("_id").ifBlank { optString("id") },
    title = optString("title"),
    message = optString("message"),
    read = optBoolean("read"),
    time = optLong("time", optLong("createdAt")),
    approvalId = optString("approvalId").ifBlank { optString("approval_id") },
    botId = optString("botId").ifBlank { null },
    link = optString("link").ifBlank { optString("url") },
)

fun notifItemsOf(docs: List<JSONObject>): List<NotifItem> =
    docs.map { it.toNotifItem() }.sortedByDescending { it.time }

/** Pure state flip; the caller performs the single Firestore patch for [id]. */
fun markNotifRead(items: List<NotifItem>, id: String): List<NotifItem> {
    if (id.isBlank() || items.none { it.id == id && !it.read }) return items
    return items.map { if (it.id == id) it.copy(read = true) else it }
}

fun markAllNotifRead(items: List<NotifItem>): List<NotifItem> {
    if (items.none { !it.read }) return items
    return items.map { if (it.read) it else it.copy(read = true) }
}
