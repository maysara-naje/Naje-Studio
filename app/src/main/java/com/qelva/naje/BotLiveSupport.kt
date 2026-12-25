package com.qelva.naje

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.min

internal data class FitMappedPoint(val x1000: Int, val y1000: Int)

internal data class BotMachineAcquire(
    val machineId: String,
    val sessionId: String,
    val vncPath: String?,
    val url: String,
)

internal class BotLiveSessionRef {
    var botId: String = ""
    var machineId: String = ""
    var sessionId: String = ""
    var acquired: Boolean = false

    fun mark(botId: String, acquire: BotMachineAcquire) {
        this.botId = botId
        machineId = acquire.machineId
        sessionId = acquire.sessionId
        acquired = true
    }

    fun stopOnce() {
        if (!acquired) return
        acquired = false
        BotSessionCloser.releaseAsync(botId, machineId, sessionId)
    }
}

internal object BotSessionCloser {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun releaseAsync(botId: String, machineId: String, sessionId: String) {
        if (botId.isBlank()) return
        scope.launch {
            runCatching { Bots.releaseMachine(botId, machineId, sessionId) }
            // Empty body stops the caller's own session (POST /api/computer/stop).
            runCatching { Bots.computerStop(sessionId) }
        }
    }
}

internal fun bitmapSampleSize(width: Int, height: Int, maxEdge: Int): Int {
    if (maxEdge <= 0 || width <= 0 || height <= 0) return 1
    var sample = 1
    val edge = maxOf(width, height)
    while (edge / sample > maxEdge) sample *= 2
    return sample.coerceAtLeast(1)
}

internal fun mapFitTouchToScreen(
    touchX: Float,
    touchY: Float,
    boxW: Float,
    boxH: Float,
    imageW: Float,
    imageH: Float,
): FitMappedPoint? {
    if (boxW <= 0f || boxH <= 0f || imageW <= 0f || imageH <= 0f) return null
    val scale = min(boxW / imageW, boxH / imageH)
    if (scale <= 0f) return null
    val drawW = imageW * scale
    val drawH = imageH * scale
    val offX = (boxW - drawW) / 2f
    val offY = (boxH - drawH) / 2f
    if (touchX < offX || touchY < offY || touchX > offX + drawW || touchY > offY + drawH) return null
    val nx = ((touchX - offX) / drawW).coerceIn(0f, 1f)
    val ny = ((touchY - offY) / drawH).coerceIn(0f, 1f)
    return FitMappedPoint(
        x1000 = (nx * 1000f).toInt().coerceIn(0, 1000),
        y1000 = (ny * 1000f).toInt().coerceIn(0, 1000),
    )
}

internal fun botTaskPollDelayMs(hasActiveTask: Boolean, failStreak: Int): Long {
    if (failStreak > 0) {
        val shift = (failStreak - 1).coerceIn(0, 4)
        return (2_000L shl shift).coerceAtMost(30_000L)
    }
    // 1s while a task runs: the assistant's reply (starting with the live
    // welcome message) is persisted as it streams, so the text visibly
    // grows in front of the user instead of landing in one block.
    return if (hasActiveTask) 1_000L else 12_000L
}

internal fun computerScreenPollDelayMs(control: Boolean, failStreak: Int): Long {
    if (failStreak > 0) {
        val shift = (failStreak - 1).coerceIn(0, 4)
        return (4_000L shl shift).coerceAtMost(30_000L)
    }
    return if (control) 2_000L else 7_000L
}

internal fun hasActiveBotTask(tasks: List<BotTask>): Boolean =
    tasks.any { it.status == "running" || it.status == "needs_permission" }

internal fun mergeBotTasks(server: List<BotTask>, prev: List<BotTask>): List<BotTask> {
    val local = prev.filter { it.id.startsWith("local_") && server.none { s -> s.goal == it.goal } }
    return local + server
}

internal fun botTaskVisualKey(t: BotTask): String =
    listOf(
        t.id,
        t.status,
        t.goal,
        t.note,
        t.summary,
        t.shot,
        t.createdAt.toString(),
        t.steps.size.toString(),
        t.permission?.action.orEmpty(),
        t.permission?.intent.orEmpty(),
        t.usageCharged?.toString().orEmpty(),
        t.links.size.toString(),
        // D7: reaction changes must refresh the thread on poll.
        t.userReactions.joinToString(",") { "${it.emoji}:${it.count}:${it.mine}" },
        t.assistantReactions.joinToString(",") { "${it.emoji}:${it.count}:${it.mine}" },
        // D9: card changes (progress, workers, approval state) refresh on poll.
        t.cards.joinToString(",") {
            "${it.dedupeKey}:${it.status}:${it.progressPercent}:${it.runningCount}/${it.workerCount}:${it.verified}"
        },
    ).joinToString("\u001f")

internal fun botTasksUnchanged(a: List<BotTask>, b: List<BotTask>): Boolean {
    if (a.size != b.size) return false
    for (i in a.indices) if (botTaskVisualKey(a[i]) != botTaskVisualKey(b[i])) return false
    return true
}

internal fun parseBotMachineAcquire(r: JSONObject): BotMachineAcquire {
    fun pick(vararg keys: String): String {
        for (k in keys) {
            val v = r.optString(k).takeIf { it.isNotBlank() && it != "null" }
            if (v != null) return v
        }
        return ""
    }
    val machineObj = r.optJSONObject("machine")
    val sessionObj = r.optJSONObject("session")
    val machineId = pick("machineId", "machine_id").ifBlank {
        machineObj?.optString("id")?.takeIf { it.isNotBlank() && it != "null" }.orEmpty()
    }
    val sessionId = pick("sessionId", "session_id").ifBlank {
        sessionObj?.optString("id")?.takeIf { it.isNotBlank() && it != "null" }.orEmpty()
    }
    val vncPath = r.optString("vncPath").takeIf { it.isNotBlank() && it != "null" }
    val url = pick("url")
    return BotMachineAcquire(machineId = machineId, sessionId = sessionId, vncPath = vncPath, url = url)
}

internal fun isAllowedNovncNav(url: String): Boolean {
    val u = runCatching { java.net.URI(url.trim()) }.getOrNull() ?: return false
    val scheme = u.scheme?.lowercase().orEmpty()
    if (scheme == "about") return true
    if (scheme != "https" && scheme != "http") return false
    return u.host.equals("appassets.androidplatform.net", ignoreCase = true)
}

internal fun botMediaShotKey(id: String, index: Int, shotLen: Int): String =
    "$index#${id.ifBlank { "shot" }}#$shotLen"

@Composable
internal fun rememberDecodedShot(raw: String, maxEdge: Int): ImageBitmap? {
    val bmp by produceState(initialValue = null as ImageBitmap?, key1 = raw, key2 = maxEdge) {
        value = if (raw.isBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) { decodeBase64Bitmap(raw, maxEdge) }
        }
    }
    return bmp
}
