package com.qelva.naje

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Small on-device store: conversations + produced files (so History/Files work offline too). */
object Local {
    private fun p(c: Context) = c.getSharedPreferences("naje", Context.MODE_PRIVATE)
    fun saveChat(c: Context, id: String, title: String, msgs: List<Msg>) {
        val all = JSONObject(p(c).getString("chats", "{}")!!)
        val arr = JSONArray(); msgs.filter { it.kind != "progress" }.forEach { arr.put(JSONObject().put("r", it.role).put("t", it.text).put("k", it.kind)
            .put("m", JSONArray(it.media)).put("p", it.proposal ?: JSONObject.NULL)) }
        all.put(id, JSONObject().put("title", title).put("at", System.currentTimeMillis()).put("msgs", arr))
        p(c).edit().putString("chats", all.toString()).apply()
        msgs.flatMap { it.media }.forEach { addFile(c, it, title) }
    }
    fun chats(c: Context): List<Triple<String, String, Long>> { val all = JSONObject(p(c).getString("chats", "{}")!!)
        return all.keys().asSequence().map { k -> val o = all.getJSONObject(k); Triple(k, o.optString("title"), o.optLong("at")) }.sortedByDescending { it.third }.toList() }
    fun load(c: Context, id: String): List<Msg> { val o = JSONObject(p(c).getString("chats", "{}")!!).optJSONObject(id) ?: return emptyList()
        val a = o.getJSONArray("msgs"); return (0 until a.length()).map { a.getJSONObject(it) }.map { m ->
            Msg(m.getString("r"), m.getString("t"), m.optString("k"), media = (0 until m.getJSONArray("m").length()).map { i -> m.getJSONArray("m").getString(i) },
                proposal = m.optJSONObject("p")) } }
    fun addFile(c: Context, url: String, from: String) { val a = JSONArray(p(c).getString("files", "[]")!!)
        for (i in 0 until a.length()) if (a.getJSONObject(i).getString("u") == url) return
        a.put(JSONObject().put("u", url).put("f", from).put("at", System.currentTimeMillis())); p(c).edit().putString("files", a.toString()).apply() }
    fun files(c: Context): List<Triple<String, String, Long>> { val a = JSONArray(p(c).getString("files", "[]")!!)
        return (0 until a.length()).map { a.getJSONObject(it) }.map { Triple(it.getString("u"), it.optString("f"), it.optLong("at")) }.sortedByDescending { it.third } }
    fun theme(c: Context) = p(c).getString("theme", "light")  /* owner t411u: light (pure white) by default */!!
    fun setTheme(c: Context, v: String) = p(c).edit().putString("theme", v).apply()
}


/** In-app toggles that override or gate system behaviour (DETAILS settings §149–150). */
object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("naje", Context.MODE_PRIVATE)
    fun reduceMotion(c: Context) = p(c).getBoolean("reduce_motion", false)
    fun setReduceMotion(c: Context, v: Boolean) = p(c).edit().putBoolean("reduce_motion", v).apply()
    fun haptics(c: Context) = p(c).getBoolean("haptics", true)
    fun setHaptics(c: Context, v: Boolean) = p(c).edit().putBoolean("haptics", v).apply()
    /** Runtime mirrors so non-Compose call sites (Haptic) stay cheap. */
    @JvmField var reduceMotionOn = false
    @JvmField var hapticsOn = true
    fun hydrate(c: Context) { reduceMotionOn = reduceMotion(c); hapticsOn = haptics(c) }
    fun livePersona(c: Context) = p(c).getString("live_persona", "assistant") ?: "assistant"
    fun setLivePersona(c: Context, v: String) = p(c).edit().putString("live_persona", v).apply()
    fun lastChatType(c: Context) = p(c).getString("last_chat_type", "text") ?: "text"
    fun setLastChatType(c: Context, t: String) = p(c).edit().putString("last_chat_type", t).apply()
    fun feedbackReasons(c: Context): Set<String> = p(c).getStringSet("fb_reasons", emptySet()) ?: emptySet()
    fun setFeedbackReasons(c: Context, r: Set<String>) = p(c).edit().putStringSet("fb_reasons", r).apply()
    fun tempCoachSeen(c: Context) = p(c).getBoolean("temp_coach", false)
    fun setTempCoachSeen(c: Context) = p(c).edit().putBoolean("temp_coach", true).apply()
    fun studioListScroll(c: Context) = p(c).getInt("studio_scroll", 0)
    fun setStudioListScroll(c: Context, v: Int) = p(c).edit().putInt("studio_scroll", v).apply()
    fun recentStudio(c: Context) = p(c).getString("recent_studio", null)
    fun setRecentStudio(c: Context, id: String) = p(c).edit().putString("recent_studio", id).apply()
    fun setLastPurchase(c: Context, productId: String, points: Int, at: Long) =
        p(c).edit().putString("last_purchase", "$productId|$points|$at").apply()
    /** productId, points, epochMillis — or null if never purchased on this device. */
    fun lastPurchase(c: Context): Triple<String, Int, Long>? {
        val raw = p(c).getString("last_purchase", null) ?: return null
        val parts = raw.split("|"); if (parts.size < 3) return null
        return Triple(parts[0], parts[1].toIntOrNull() ?: 0, parts[2].toLongOrNull() ?: 0L)
    }
    fun lowBalWarnedDay(c: Context) = p(c).getString("low_bal_day", "") ?: ""
    fun setLowBalWarnedDay(c: Context, day: String) = p(c).edit().putString("low_bal_day", day).apply()
    fun drawerStudios(c: Context): List<String> = (p(c).getString("drawer_studios", "") ?: "").split(',').filter { it.isNotBlank() }
    fun addDrawerStudio(c: Context, id: String) {
        val cur = drawerStudios(c).toMutableList(); if (id !in cur) cur.add(id)
        p(c).edit().putString("drawer_studios", cur.joinToString(",")).apply()
    }
    fun seenCompletedRuns(c: Context): Set<String> = p(c).getStringSet("seen_runs", emptySet()) ?: emptySet()
    fun markRunSeen(c: Context, id: String) {
        val s = seenCompletedRuns(c).toMutableSet(); s.add(id); p(c).edit().putStringSet("seen_runs", s).apply()
    }
    /** Naje Build inner tab: "agent" (Build) or "dev" (Code). One door in the hub. */
    fun buildMode(c: Context) = p(c).getString("build_mode", "agent") ?: "agent"
    fun setBuildMode(c: Context, id: String) = p(c).edit().putString("build_mode", id).apply()
    fun greetingDay(c: Context) = p(c).getString("greet_day", "") ?: ""
    fun setGreetingDay(c: Context, d: String) = p(c).edit().putString("greet_day", d).apply()
    fun welcomeGiftSeen(c: Context) = p(c).getBoolean("welcome_gift", false)
    fun setWelcomeGiftSeen(c: Context) = p(c).edit().putBoolean("welcome_gift", true).apply()
    fun firstTrySeen(c: Context) = p(c).getBoolean("first_try", false)
    fun setFirstTrySeen(c: Context) = p(c).edit().putBoolean("first_try", true).apply()
}



