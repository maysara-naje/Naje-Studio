package com.qelva.naje

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

internal data class ReportReason(val id: String, val label: String)

/** The wire value is always the stable reason id, never the translated label. */
internal fun resolveReportReasonId(picked: String, reasons: List<ReportReason>): String =
    reasons.firstOrNull { it.id == picked }?.id ?: picked

private fun reportReasons() = listOf(
    ReportReason("incorrect", tr(R.string.cp_report_reason_wrong)),
    ReportReason("harmful", tr(R.string.cp_report_reason_harmful)),
    ReportReason("unhelpful", tr(R.string.cp_report_reason_unhelpful)),
    ReportReason("technical", tr(R.string.cp_report_reason_technical)),
    ReportReason("other", tr(R.string.cp_report_reason_other)),
)

/** Offline / missing-endpoint report store. Never pretends the server received it. */
fun saveLocalReport(ctx: Context, chatId: String?, messageId: String?, reason: String, note: String?) {
    runCatching {
        val p = ctx.getSharedPreferences("naje_reports", Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(p.getString("items", "[]")) }.getOrDefault(JSONArray())
        arr.put(
            JSONObject()
                .put("chatId", chatId.orEmpty())
                .put("messageId", messageId.orEmpty())
                .put("reason", reason)
                .put("note", note.orEmpty())
                .put("at", System.currentTimeMillis())
        )
        p.edit().putString("items", arr.toString()).apply()
    }
}

/**
 * Report sheet from the message ⋯ menu. Sends {chatId, messageId, reason, note?} to the server;
 * on 404/short endpoint or a network failure the report is kept locally as «تم الحفظ».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportSheet(
    chatId: String?,
    messageId: String?,
    dismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val reasons = remember { reportReasons() }
    var picked by remember { mutableStateOf(reasons.first().id) }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun submit() {
        if (busy) return
        busy = true
        val reason = resolveReportReasonId(picked, reasons)
        scope.launch {
            val body = JSONObject()
                .put("reason", reason)
                .put("note", note.trim())
            chatId?.takeIf { it.isNotBlank() }?.let { body.put("chatId", it) }
            messageId?.takeIf { it.isNotBlank() }?.let { body.put("messageId", it) }
            val sent = runCatching { Backend.call("/api/chat/report", body).optBoolean("ok", true) }.getOrDefault(false)
            if (!sent) saveLocalReport(ctx, chatId, messageId, reason, note.trim())
            busy = false
            android.widget.Toast.makeText(
                ctx,
                if (sent) tr(R.string.cp_report_sent) else tr(R.string.cp_report_saved),
                android.widget.Toast.LENGTH_SHORT,
            ).show()
            dismiss()
        }
    }

    val shape = RoundedCornerShape(999.dp)
    ModalBottomSheet(dismiss, containerColor = Paper, dragHandle = { NajeGrabber() }) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(tr(R.string.cp_report_title), color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            reasons.forEach { r ->
                val on = r.id == picked
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (on) Raised else Paper)
                        .border(1.dp, if (on) Ink else Line, RoundedCornerShape(12.dp))
                        .clickable { picked = r.id }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.RadioButton(on, { picked = r.id })
                    Text(r.label, color = Ink, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(2.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(500) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(tr(R.string.cp_report_note), color = Muted, fontSize = 13.sp) },
                textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 14.sp),
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(dismiss, enabled = !busy) { Text(tr(R.string.cp_cancel), color = Muted) }
                TextButton({ submit() }, enabled = !busy, shape = shape) {
                    Text(tr(R.string.cp_report_send), color = Ink, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
