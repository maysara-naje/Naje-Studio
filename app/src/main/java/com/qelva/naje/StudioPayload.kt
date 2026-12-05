package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject

/**
 * Structured `studio` object posted on POST /v1/brand/brief when the user presses «توليد»
 * in the Brand-chat embedded Creatively form. Image bytes travel separately in `attachments`
 * (matched by `name` + `role`); this object only describes choices and image roles.
 *
 * Shape is documented in /workspace/naje-brand-studio-payload.md (v = 1).
 */
fun buildStudioPayload(
    mode: String,
    entityType: String,
    lang: String,
    prompt: String,
    modelTier: String,
    logoFormat: String,
    identityFormat: String,
    logoName: String,
    traits: List<String>,
    otherTrait: String,
    fieldsConfig: JSONArray?,
    values: Map<String, Any>,
    labelOf: (JSONObject) -> String,
    images: List<Pair<String, String>>,
): JSONObject {
    val o = JSONObject().put("v", 1).put("source", "creatively")
        .put("mode", mode).put("entity_type", entityType).put("lang", lang)
        .put("prompt", prompt).put("model_tier", modelTier)
    if (mode == "logo") o.put("logo_format", logoFormat)
    if (mode == "identity") o.put("identity_format", identityFormat)
    if (mode == "brand_kit") o.put("identity_format", "brand_kit")
    if (logoName.isNotBlank()) o.put("logo_name", logoName)
    if (traits.isNotEmpty()) o.put("traits", JSONArray(traits))
    if (otherTrait.isNotBlank()) o.put("other_trait", otherTrait)

    val fo = JSONObject(); val ids = JSONObject(); val labels = JSONArray()
    if (fieldsConfig != null) (0 until fieldsConfig.length()).forEach { i ->
        val f = fieldsConfig.optJSONObject(i) ?: return@forEach
        val id = f.optString("id")
        val v = values[id]
        val shown = when {
            v == null -> null
            v is List<*> -> v.takeIf { it.isNotEmpty() }?.joinToString("، ")
            v is JSONArray -> (0 until v.length()).map { v.optString(it) }.takeIf { it.isNotEmpty() }?.joinToString("، ")
            v is Number || v is Boolean -> v.toString()
            else -> (v as? String)?.takeIf { it.isNotBlank() }
        } ?: return@forEach
        val raw = v ?: return@forEach
        val resolved = resolveFieldValue(f, raw, labelOf)
        fo.put(id, if (raw is List<*>) JSONArray(raw) else raw)
        ids.put(id, resolved)
        val row = JSONObject().put("id", id).put("label", labelOf(f)).put("value", shown)
        if (resolved !is JSONArray && resolved.toString() != shown) row.put("option_id", resolved)
        if (resolved is JSONArray) row.put("option_ids", resolved)
        labels.put(row)
    }
    o.put("fields", fo).put("field_ids", ids).put("field_labels", labels)
    o.put("images", JSONArray(images.map { (nm, role) -> JSONObject().put("name", nm).put("role", role) }))
    enrichStudioMeta(o, ids)
    return o
}

/** Map a displayed radio/multi value back to its stable option `id` when the form stored the localised label. */
internal fun resolveFieldValue(field: JSONObject, value: Any, labelOf: (JSONObject) -> String): Any {
    val opts = field.optJSONArray("options") ?: return if (value is List<*>) JSONArray(value) else value
    fun idOf(raw: String): String {
        for (i in 0 until opts.length()) {
            val o = opts.optJSONObject(i) ?: continue
            if (o.optString("id") == raw || labelOf(o) == raw || o.optString("labelAr") == raw || o.optString("labelEn") == raw)
                return o.optString("id").ifBlank { raw }
        }
        return raw
    }
    return when (value) {
        is List<*> -> JSONArray(value.map { idOf(it.toString()) })
        is JSONArray -> JSONArray((0 until value.length()).map { idOf(value.optString(it)) })
        else -> idOf(value.toString())
    }
}

/** First non-blank string for [key]: plain strings as-is, JSONArray yields its first non-blank element. */
private fun JSONObject.firstText(key: String): String = when (val v = opt(key)) {
    is JSONArray -> (0 until v.length()).map { v.optString(it) }.firstOrNull { it.isNotBlank() && it != "null" }.orEmpty()
    is String -> v.takeIf { it.isNotBlank() && it != "null" }.orEmpty()
    null, JSONObject.NULL -> ""
    else -> v.toString().takeIf { it.isNotBlank() && it != "null" }.orEmpty()
}
private fun JSONObject.firstText(vararg keys: String): String =
    keys.firstNotNullOfOrNull { k -> firstText(k).takeIf { it.isNotEmpty() } }.orEmpty()

/** Convenience top-level style / colours / size / aspect, derived from known Creatively field ids and the picked format. */
internal fun enrichStudioMeta(o: JSONObject, fieldIds: JSONObject) {
    val styleKey = listOf("designStyle", "identityStyle", "visualStyle", "designVibe", "logoNature").firstOrNull { k ->
        val raw = fieldIds.opt(k)
        fieldIds.has(k) && raw != null && raw != JSONObject.NULL && raw.toString().isNotBlank() && raw.toString() != "null"
    }
    if (styleKey != null) when (val raw = fieldIds.opt(styleKey)) {
        is JSONArray -> if (raw.length() > 0) o.put("style", raw)
        else -> raw?.toString()?.takeIf { it.isNotBlank() && it != "null" }?.let { o.put("style", it) }
    }

    val colors = JSONObject()
    fun putColor(key: String, vararg ids: String) {
        for (id in ids) when (val v = fieldIds.opt(id)) {
            is JSONArray -> if (v.length() > 0) { colors.put(key, v); return }
            is String -> if (v.isNotBlank() && v != "null") { colors.put(key, v); return }
            null, JSONObject.NULL -> {}
            else -> v.toString().takeIf { it.isNotBlank() && it != "null" }?.let { colors.put(key, it); return }
        }
    }
    putColor("preferred", "preferredColors")
    putColor("identity", "identityColors", "channelColors")
    putColor("primary", "primaryColors")
    putColor("forbidden", "forbiddenColors")
    if (colors.length() > 0) o.put("colors", colors)

    val sizeId = fieldIds.firstText("designSizes", "billboardSize")
    if (sizeId.isNotEmpty()) o.put("size", sizeId)
    val aspectId = fieldIds.firstText("aspectRatio")

    val canvas = studioCanvas(o.optString("mode"), o.optString("logo_format"), o.optString("identity_format"), sizeId, aspectId)
    canvas?.let { (aspect, w, h) ->
        o.put("aspect", aspect)
        if (w != null) o.put("width", w)
        if (h != null) o.put("height", h)
    }
}

/**
 * Known canvases for Creatively formats / size chips. Unknown combinations return null:
 * the server should then size from the brief (usage → canvas), not invent a square.
 */
internal fun studioCanvas(mode: String, logoFormat: String, identityFormat: String, sizeId: String, aspectId: String): Triple<String, Int?, Int?>? {
    fun px(aspect: String, w: Int, h: Int) = Triple(aspect, w, h)
    when (sizeId) {
        "square" -> return px("1:1", 1080, 1080)
        "portrait" -> return px("4:5", 1080, 1350)
        "story" -> return px("9:16", 1080, 1920)
        "wide_3x1" -> return Triple("3:1", null, null)
        "std_2x1" -> return Triple("2:1", null, null)
        "street_4x3" -> return Triple("4:3", null, null)
        "stand_1_2x1_8" -> return Triple("2:3", null, null)
    }
    when (aspectId) {
        "16_9", "16:9" -> return Triple("16:9", null, null)
        "9_16", "9:16" -> return Triple("9:16", null, null)
    }
    return when {
        mode == "logo" && logoFormat == "app_icon" -> px("1:1", 1024, 1024)
        mode == "logo" && logoFormat == "default" -> px("1:1", 1024, 1024)
        mode == "logo" && logoFormat == "billboard" -> null
        identityFormat == "story" -> px("9:16", 1080, 1920)
        identityFormat == "youtube_thumbnail" -> px("16:9", 1280, 720)
        identityFormat == "youtube_cover" -> px("16:9", 2560, 1440)
        identityFormat == "whatsapp_channel" -> px("16:9", 1920, 1080)
        identityFormat == "business_card" -> px("7:4", 1050, 600)
        identityFormat == "horizontal_logo" -> px("4:1", 1600, 400)
        identityFormat == "social_post" -> px("1:1", 1080, 1080) // default if the size chip was left on the first option
        else -> null
    }
}
