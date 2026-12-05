package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

/** Admin-only «شحن باقة لمستخدم» (owner t554u): find the user by the email their app account shows, pick a pack, credit it.
 *  Server: GET /api/admin/grant-package/lookup?email=…, POST /api/admin/grant-package {email, packId, requestId}.
 *  The server checks admin itself; this sheet is only reachable when /api/me/flags says admin. */
private data class AdminPackOpt(val id: String, val ar: String, val en: String)

/**
 * Idempotency state for one admin grant operation (op = target email + pack).
 *
 * The [requestId] is created once per op with [UUID] and REUSED across retries, so a
 * retry after a timeout-that-committed replays the same id instead of minting a new
 * one (the server dedupes on `requestId` and returns the previous result). It is
 * dropped only after a confirmed success or when the op itself changes — never per
 * tap. [grantedKey] locks the just-charged op so the Charge button cannot re-fire
 * the same operation; any fresh intent (new lookup, email edit, pack change) clears
 * the lock and the next grant mints a new id.
 */
internal class AdminGrantIdempotency {
    private var key: String = ""
    private var requestId: String = ""
    var grantedKey: String? by mutableStateOf(null)
        private set

    /** Stable id for [opKey]; same id is returned until success or op change. */
    fun requestIdFor(opKey: String): String {
        if (requestId.isEmpty() || key != opKey) {
            key = opKey
            requestId = UUID.randomUUID().toString()
        }
        return requestId
    }

    /** Confirmed success: drop the used id and lock this op against re-tap. */
    fun markSuccess(opKey: String) {
        grantedKey = opKey
        key = ""
        requestId = ""
    }

    /** Fresh user intent: unlock so a deliberate new grant can proceed with a new id. */
    fun onNewIntent() {
        grantedKey = null
    }

    fun isGranted(opKey: String): Boolean = grantedKey == opKey
}

private fun adminPacks(): List<Pair<String, List<AdminPackOpt>>> {
    val plans = (PACKAGES + SPECIALIST_PACKAGES).map { p -> AdminPackOpt("plan_${p.id}", "${p.name} · شهر · ${p.points} نقطة", "${p.name} · 1 month · ${p.points} pts") }
    val tops = TOPUPS.map { t -> AdminPackOpt("topup_${t.usd}", "${t.points} نقطة", "${t.points} points") }
    return listOf((if (Lang.en) "Monthly plans" else "الباقات الشهرية") to plans, (if (Lang.en) "Points top-up" else "شحن نقاط") to tops)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable fun AdminGrantSheet(dismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<JSONObject?>(null) }
    var pack by remember { mutableStateOf("plan_pro") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val grantSync = remember { AdminGrantIdempotency() }
    val groups = remember(Lang.en) { adminPacks() }
    val packLabel = groups.flatMap { it.second }.firstOrNull { it.id == pack }?.let { if (Lang.en) it.en else it.ar } ?: pack
    fun lookup() { val e = email.trim(); if (busy || !e.contains('@')) { if (!e.contains('@')) msg = false to (if (Lang.en) "Enter a valid email." else "اكتب إيميل صحيح."); return }
        busy = true; msg = null; found = null; grantSync.onNewIntent()
        scope.launch { runCatching { JSONObject(Backend.get("/api/admin/grant-package/lookup?email=" + java.net.URLEncoder.encode(e, "UTF-8"))) }
            .onSuccess { found = it }.onFailure { msg = false to (it.message ?: "") }; busy = false } }
    fun grant() { val u = found?.optJSONObject("user") ?: return; if (busy) return
        val opKey = "${u.optString("email")}|$pack"
        if (grantSync.isGranted(opKey)) {
            msg = true to (if (Lang.en) "Already charged for this user and pack." else "انشحن مسبقاً لهذا المستخدم وهذه الباقة.")
            return
        }
        val req = grantSync.requestIdFor(opKey)
        busy = true; msg = null
        scope.launch { runCatching { Backend.call("/api/admin/grant-package", JSONObject().put("email", u.optString("email")).put("packId", pack).put("requestId", req)) }
            .onSuccess { j -> found = JSONObject().put("user", j.optJSONObject("user") ?: u).put("wallet", j.optJSONObject("wallet") ?: JSONObject())
                grantSync.markSuccess(opKey)
                msg = true to (if (Lang.en) "Done: $packLabel for ${u.optString("email")}" else "انشحن «$packLabel» لـ ${u.optString("email")}") }
            .onFailure { msg = false to (it.message ?: "") }; busy = false } }

    ModalBottomSheet(dismiss, containerColor = Bar) { Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp).imePadding()) {
        Text(if (Lang.en) "Charge a plan to a user" else "شحن باقة لمستخدم", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(if (Lang.en) "Use the email shown in their Naje account." else "بالإيميل اللي ظاهر بحسابه بالتطبيق.", color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                OutlinedTextField(email, { email = it; found = null; msg = null; grantSync.onNewIntent() }, Modifier.weight(1f), singleLine = true, placeholder = { Text("user@gmail.com") }, shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { lookup() })) }
            Spacer(Modifier.width(8.dp))
            WPill(if (Lang.en) "Find" else "بحث", primary = false, Modifier.width(72.dp).height(48.dp)) { lookup() }
        }
        found?.let { f -> val u = f.optJSONObject("user") ?: JSONObject(); val w = f.optJSONObject("wallet") ?: JSONObject()
            val subs = w.optJSONArray("subscriptions"); val plan = (0 until (subs?.length() ?: 0)).mapNotNull { subs!!.optJSONObject(it) }.filter { it.optBoolean("active") }
                .mapNotNull { s -> (PACKAGES + SPECIALIST_PACKAGES).firstOrNull { it.id == s.optString("plan") }?.name }.joinToString("، ").ifBlank { if (Lang.en) "No plan" else "بدون باقة" }
            Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(W.zinc100).padding(12.dp)) {
                Text(u.optString("name").ifBlank { u.optString("email").substringBefore('@') }, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(u.optString("email"), color = W.muted, fontSize = 12.sp)
                Text((if (Lang.en) "Balance " else "الرصيد ") + Insufficient.fmtPts(w.optDouble("balance", 0.0)) + " · " + plan, color = W.zinc700, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)) }
            groups.forEach { (title, opts) ->
                Text(title, color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    opts.forEach { o -> val on = o.id == pack
                        Text(if (Lang.en) o.en else o.ar, Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) W.ink else W.canvas).border(1.dp, if (on) W.ink else W.line, RoundedCornerShape(12.dp))
                            .clickable { pack = o.id; grantSync.onNewIntent() }.padding(horizontal = 12.dp, vertical = 9.dp), color = if (on) W.inverse else W.ink, fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else null) } } }
            val justGranted = grantSync.isGranted("${u.optString("email")}|$pack")
            WPill(
                if (justGranted) (if (Lang.en) "Charged ✓" else "انشحن ✓")
                else if (busy) "…" else (if (Lang.en) "Charge" else "اشحن"),
                primary = true,
                Modifier.fillMaxWidth().padding(top = 16.dp).height(44.dp)
                    .alpha(if (justGranted) 0.55f else 1f),
            ) { if (!busy && !justGranted) confirm = true }
        }
        msg?.let { (ok, t) -> if (t.isNotBlank()) Text(t, color = if (ok) Ink else MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }
        if (busy && found == null) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp), color = Ink)
    } }
    if (confirm) AlertDialog({ confirm = false },
        title = { Text(if (Lang.en) "Charge this?" else "تأكيد الشحن") },
        text = { Text(if (Lang.en) "$packLabel → ${found?.optJSONObject("user")?.optString("email")}" else "«$packLabel» لـ ${found?.optJSONObject("user")?.optString("email")}") },
        confirmButton = { TextButton({ confirm = false; grant() }) { Text(if (Lang.en) "Charge" else "اشحن", color = Ink) } },
        dismissButton = { TextButton({ confirm = false }) { Text(if (Lang.en) "Cancel" else "إلغاء", color = Ink) } })
}
