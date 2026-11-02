package com.qelva.naje

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/** Live steps of the current run, fed from the stream events. Minimal stand-in: the original file was missing from c426be4. */
object WorkLive {
    var open by mutableStateOf(false)
    val steps = mutableStateListOf<String>()
    fun begin() { steps.clear(); open = false }
    fun ingest(ev: JSONObject) {
        val s = listOf("label", "title", "step", "status", "activity").firstNotNullOfOrNull { k -> ev.optString(k).takeIf { it.isNotBlank() } } ?: return
        if (steps.lastOrNull() != s) { steps.add(s.take(120)); if (steps.size > 40) steps.removeAt(0) }
    }
    fun chatHint(): String = steps.takeLast(3).takeIf { it.isNotEmpty() }?.joinToString("، ")?.let { (if (Lang.en) ". Progress: " else ". وصل لهون: ") + it } ?: ""
}
