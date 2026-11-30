package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/**
 * Server "insufficient_balance" (t424u): every feature is priced from its real cost and refused/stopped
 * when the Firebase balance can't cover it. Same shape on every route:
 *  code, estimate_points, balance_points, approximate, feature, stopped, spent_points, kept, message_ar, message_en, action.
 * Found at the top level of a 402, inside {error:{…}} (/v1), as SSE `insufficientBalance`, brand job `insufficient`,
 * build `insufficient_balance`, bot `task.insufficient` and the Live `low_balance` event.
 */
data class Insufficient(
    val estimate: Double, val balance: Double, val approximate: Boolean,
    val stopped: Boolean, val spent: Double, val kept: String?, val feature: String?,
    val messageAr: String, val messageEn: String,
) {
    val message: String get() = if (Lang.en) messageEn.ifBlank { fallbackEn() } else messageAr.ifBlank { fallbackAr() }
    private fun fallbackAr() = if (stopped)
        "وقّفت المهمة لأنو رصيدك خلص. صرفنا ${fmtPts(spent)} نقطة وحفظنا الشغل اللي خلص لهلأ. باقي المهمة بدها تقريباً ${fmtPts(estimate)} نقطة، ورصيدك ${fmtPts(balance)} نقطة. اشحن رصيدك وكمّل من مكان ما وقفنا."
    else
        "ما عندك رصيد يكفي. التكلفة الحالية للمهمة تقريباً ${fmtPts(estimate)} نقطة، ورصيدك ${fmtPts(balance)} نقطة."
    private fun fallbackEn() = if (stopped)
        "Stopped: your balance ran out. ${fmtPts(spent)} points were spent and the work so far is saved. The rest needs about ${fmtPts(estimate)} points; your balance is ${fmtPts(balance)}."
    else
        "Not enough balance. This task costs about ${fmtPts(estimate)} points and your balance is ${fmtPts(balance)} points."

    companion object {
        const val CODE = "insufficient_balance"
        fun fmtPts(v: Double): String {
            if (!v.isFinite()) return "0"
            if (v == Math.floor(v) && kotlin.math.abs(v) < 9e15) return v.toLong().toString()
            return String.format(java.util.Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
        }

        /** Points fields: a missing, non-numeric, non-finite or negative value is shown as zero, never as NaN/Infinity. */
        private fun pts(o: JSONObject, k: String): Double =
            o.optDouble(k, 0.0).takeIf { it.isFinite() && it > 0.0 } ?: 0.0

        private fun one(o: JSONObject?): Insufficient? {
            if (o == null) return null
            if (o.optString("code") != CODE && !(o.has("estimate_points") && o.has("balance_points"))) return null
            return Insufficient(
                pts(o, "estimate_points"),
                pts(o, "balance_points"),
                o.optBoolean("approximate", true), o.optBoolean("stopped", false),
                pts(o, "spent_points"),
                o.optString("kept").ifBlank { null }, o.optString("feature").ifBlank { null },
                o.optString("message_ar"), o.optString("message_en"),
            )
        }

        /** Looks in every place the server puts the payload. */
        fun parse(o: JSONObject?): Insufficient? {
            if (o == null) return null
            one(o)?.let { return it }
            for (k in listOf("error", "insufficientBalance", "insufficient_balance", "insufficient", "payload")) one(o.optJSONObject(k))?.let { return it }
            for (k in listOf("task", "result", "job", "data")) o.optJSONObject(k)?.let { inner -> parse(inner)?.let { return it } }
            return null
        }
        fun parse(text: String?): Insufficient? = if (text.isNullOrBlank()) null else runCatching { parse(JSONObject(text)) }.getOrNull()
        fun of(e: Throwable?): Insufficient? = (e as? ApiError)?.insufficient
    }
}

/** Model-message style card: the server's message with real numbers + «اشحن رصيدك» → the packs sheet. */
@Composable fun InsufficientCard(ins: Insufficient, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Raised).padding(14.dp)) {
        Text(ins.message, color = Ink, style = MaterialTheme.typography.bodyLarge)
        Button({ PayGate.reason = ins; PayGate.show = true }, Modifier.padding(top = 10.dp).heightIn(min = 44.dp)) {
            Text(if (Lang.en) "Top up" else "اشحن رصيدك")
        }
    }
}

/** Header inside the packs sheet when it was opened by a refusal or a stop. */
@Composable fun InsufficientNote(ins: Insufficient) {
    Text(ins.message, color = Ink, style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(12.dp)).background(Raised).padding(12.dp))
}

/** A chat message that renders as [InsufficientCard]; text keeps the raw payload so the numbers survive. */
fun Insufficient.toMsg(): Msg = Msg("assistant", JSONObject().put("code", Insufficient.CODE).put("estimate_points", estimate).put("balance_points", balance)
    .put("approximate", approximate).put("stopped", stopped).put("spent_points", spent).put("kept", kept ?: "").put("feature", feature ?: "")
    .put("message_ar", messageAr).put("message_en", messageEn).toString(), kind = "insufficient")

/** GC-044: Pending insufficient_balance payload captured from `/api/naje-live-turn` so WebChatScreen can append an InsufficientCard when the call overlay closes. */
object LiveCallInsufficient {
    private val pending = java.util.concurrent.atomic.AtomicReference<Insufficient?>(null)
    fun set(ins: Insufficient?) { pending.set(ins) }
    fun take(): Insufficient? = pending.getAndSet(null)
    fun clear() { pending.set(null) }
}
