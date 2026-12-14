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
            .put("m", JSONArray(it.media)).put("p", it.proposal ?: JSONObject.NULL).apply { if (it.routeCards.isNotEmpty()) put("rc", routeCardsToJson(it.routeCards)) }) }
        all.put(id, JSONObject().put("title", title).put("at", System.currentTimeMillis()).put("msgs", arr))
        p(c).edit().putString("chats", all.toString()).apply()
        msgs.flatMap { it.media }.forEach { addFile(c, it, title) }
    }
    fun chats(c: Context): List<Triple<String, String, Long>> { val all = JSONObject(p(c).getString("chats", "{}")!!)
        return all.keys().asSequence().map { k -> val o = all.getJSONObject(k); Triple(k, o.optString("title"), o.optLong("at")) }.sortedByDescending { it.third }.toList() }
    fun deleteChat(c: Context, id: String) { val all = JSONObject(p(c).getString("chats", "{}")!!); all.remove(id); p(c).edit().putString("chats", all.toString()).apply() }
    fun renameChat(c: Context, id: String, title: String) { val all = JSONObject(p(c).getString("chats", "{}")!!); all.optJSONObject(id)?.put("title", title) ?: return; p(c).edit().putString("chats", all.toString()).apply() }
    fun load(c: Context, id: String): List<Msg> { val o = JSONObject(p(c).getString("chats", "{}")!!).optJSONObject(id) ?: return emptyList()
        val a = o.getJSONArray("msgs"); return (0 until a.length()).map { a.getJSONObject(it) }.map { m ->
            Msg(m.getString("r"), m.getString("t"), m.optString("k"), media = (0 until m.getJSONArray("m").length()).map { i -> m.getJSONArray("m").getString(i) },
                proposal = m.optJSONObject("p"), routeCards = routeCardsFromJson(m.optJSONArray("rc"))) } }
    fun addFile(c: Context, url: String, from: String) { val a = JSONArray(p(c).getString("files", "[]")!!)
        for (i in 0 until a.length()) if (a.getJSONObject(i).getString("u") == url) return
        a.put(JSONObject().put("u", url).put("f", from).put("at", System.currentTimeMillis())); p(c).edit().putString("files", a.toString()).apply() }
    fun files(c: Context): List<Triple<String, String, Long>> { val a = JSONArray(p(c).getString("files", "[]")!!)
        return (0 until a.length()).map { a.getJSONObject(it) }.map { Triple(it.getString("u"), it.optString("f"), it.optLong("at")) }.sortedByDescending { it.third } }
    /** Sign-out wipe: device chats + produced files only. Theme and device prefs stay. */
    fun clearUserData(c: Context) { p(c).edit().remove("chats").remove("files").apply() }
    fun theme(c: Context) = p(c).getString("theme", "light")  /* owner t411u: light (pure white) by default */!!
    fun setTheme(c: Context, v: String) = p(c).edit().putString("theme", v).apply()
}

/** Last chats and a short copy of each thread, so the list and an open chat still read with no network. */
data class CachedChat(val id: String, val title: String, val at: Long, val type: String, val pin: Boolean, val archived: Boolean = false)

object ChatCache {
    private fun p(c: Context) = c.getSharedPreferences("naje_threads", Context.MODE_PRIVATE)
    private const val KEEP_CHATS = 12
    private const val KEEP_MSGS = 30

    fun putIndex(c: Context, remote: List<JSONObject>) {
        val a = JSONArray()
        remote.take(20).forEach { o ->
            val id = o.optString("_id")
            if (id.isBlank()) return@forEach
            a.put(JSONObject().put("id", id).put("title", o.optString("title").take(80))
                .put("at", o.optLong("updatedAt", o.optLong("createdAt"))).put("type", o.optString("type", "text")).put("pin", o.optBoolean("isPinned"))
                .put("archived", o.optBoolean("isArchived")))
        }
        p(c).edit().putString("index", a.toString()).apply()
    }

    fun index(c: Context): List<CachedChat> = runCatching {
        val a = JSONArray(p(c).getString("index", "[]"))
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id"); if (id.isBlank()) return@mapNotNull null
            CachedChat(id, o.optString("title"), o.optLong("at"), o.optString("type", "text"), o.optBoolean("pin"), o.optBoolean("archived"))
        }
    }.getOrDefault(emptyList())

    fun putThread(c: Context, chatId: String, type: String, title: String, msgs: List<Msg>) {
        if (chatId.isBlank()) return
        val body = msgs.filter { it.kind != "note" && it.kind != "progress" }.takeLast(KEEP_MSGS)
        if (body.isEmpty()) return
        val a = JSONArray()
        body.forEach { m ->
            val media = JSONArray()
            m.media.filter { it.startsWith("http") }.take(4).forEach { media.put(it) }
            a.put(JSONObject().put("r", m.role).put("t", m.text.take(2000)).put("k", m.kind).put("m", media)
                .apply { if (m.routeCards.isNotEmpty()) put("rc", routeCardsToJson(m.routeCards)) })
        }
        val ids = runCatching { JSONArray(p(c).getString("ids", "[]") ?: "[]") }.getOrDefault(JSONArray())
        val next = JSONArray()
        val seen = HashSet<String>()
        fun addId(id: String) { if (id.isNotBlank() && seen.add(id) && next.length() < KEEP_CHATS) next.put(id) }
        addId(chatId)
        for (i in 0 until ids.length()) addId(ids.optString(i))
        val idx = runCatching { JSONArray(p(c).getString("index", "[]")) }.getOrDefault(JSONArray())
        var found = false
        for (i in 0 until idx.length()) {
            val o = idx.optJSONObject(i) ?: continue
            if (o.optString("id") == chatId) {
                o.put("at", System.currentTimeMillis())
                if (title.isNotBlank()) o.put("title", title.take(80))
                if (type.isNotBlank()) o.put("type", type)
                found = true
            }
        }
        if (!found) idx.put(JSONObject().put("id", chatId).put("title", title.take(80)).put("at", System.currentTimeMillis()).put("type", type.ifBlank { "text" }).put("pin", false))
        while (idx.length() > 20) {
            var oldest = 0; var oldestAt = Long.MAX_VALUE
            for (i in 0 until idx.length()) {
                val at = idx.optJSONObject(i)?.optLong("at") ?: 0L
                if (at < oldestAt) { oldestAt = at; oldest = i }
            }
            idx.remove(oldest)
        }
        val ed = p(c).edit().putString("ids", next.toString()).putString("m_$chatId", a.toString()).putString("index", idx.toString())
        val keep = (0 until next.length()).map { next.optString(it) }.toSet()
        for (i in 0 until ids.length()) { val old = ids.optString(i); if (old !in keep) ed.remove("m_$old") }
        ed.apply()
    }

    /** Forget a deleted chat: index row and cached thread. */
    fun drop(c: Context, chatId: String) {
        val idx = runCatching { JSONArray(p(c).getString("index", "[]")) }.getOrDefault(JSONArray()); val out = JSONArray()
        for (i in 0 until idx.length()) { val o = idx.optJSONObject(i) ?: continue; if (o.optString("id") != chatId) out.put(o) }
        val ids = runCatching { JSONArray(p(c).getString("ids", "[]")) }.getOrDefault(JSONArray()); val keep = JSONArray()
        for (i in 0 until ids.length()) ids.optString(i).takeIf { it != chatId }?.let { keep.put(it) }
        p(c).edit().putString("index", out.toString()).putString("ids", keep.toString()).remove("m_$chatId").apply()
    }
    fun rename(c: Context, chatId: String, title: String) {
        val idx = runCatching { JSONArray(p(c).getString("index", "[]")) }.getOrDefault(JSONArray())
        for (i in 0 until idx.length()) idx.optJSONObject(i)?.takeIf { it.optString("id") == chatId }?.put("title", title.take(80))
        p(c).edit().putString("index", idx.toString()).apply()
    }

    fun setArchived(c: Context, chatId: String, archived: Boolean) {
        val idx = runCatching { JSONArray(p(c).getString("index", "[]")) }.getOrDefault(JSONArray())
        for (i in 0 until idx.length()) idx.optJSONObject(i)?.takeIf { it.optString("id") == chatId }?.put("archived", archived)
        p(c).edit().putString("index", idx.toString()).apply()
    }

    /** Sign-out wipe: cached index + cached threads of the previous account. */
    fun clear(c: Context) { c.getSharedPreferences("naje_threads", Context.MODE_PRIVATE).edit().clear().apply() }

    fun thread(c: Context, chatId: String): List<Msg> = runCatching {
        val raw = p(c).getString("m_$chatId", null) ?: return emptyList()
        val a = JSONArray(raw)
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val mediaArr = o.optJSONArray("m")
            val media = if (mediaArr == null) emptyList() else (0 until mediaArr.length()).map { mediaArr.optString(it) }.filter { it.isNotBlank() }
            Msg(o.optString("r", "assistant"), o.optString("t"), o.optString("k").ifBlank { if (o.optString("r") == "user") "user" else "reply" },
                media = media, routeCards = routeCardsFromJson(o.optJSONArray("rc")))
        }
    }.getOrDefault(emptyList())
}


/** In-app toggles that override or gate system behaviour (DETAILS settings §149–150). */
object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("naje", Context.MODE_PRIVATE)
    fun reduceMotion(c: Context) = p(c).getBoolean("reduce_motion", false)
    fun setReduceMotion(c: Context, v: Boolean) = p(c).edit().putBoolean("reduce_motion", v).apply()
    fun haptics(c: Context) = p(c).getBoolean("haptics", true)
    fun setHaptics(c: Context, v: Boolean) = p(c).edit().putBoolean("haptics", v).apply()
    /** App text scale (0.85–1.5). Multiplies the system font scale. */
    fun textScale(c: Context) = AppScale.nearest(p(c).getFloat("text_scale", 1f))
    fun setTextScale(c: Context, v: Float) = p(c).edit().putFloat("text_scale", AppScale.nearest(v)).apply()
    /** Code-block line wrap. Stored for the chat reader; not applied in this change. */
    fun codeWrap(c: Context) = p(c).getBoolean("code_wrap", false)
    fun setCodeWrap(c: Context, v: Boolean) = p(c).edit().putBoolean("code_wrap", v).apply()
    fun appLock(c: Context) = p(c).getBoolean("app_lock", false)
    fun setAppLock(c: Context, v: Boolean) = p(c).edit().putBoolean("app_lock", v).apply()
    fun hideRecents(c: Context) = p(c).getBoolean("hide_recents", false)
    fun setHideRecents(c: Context, v: Boolean) = p(c).edit().putBoolean("hide_recents", v).apply()
    /** Local Naje-memory switch. No server setting exists, so this is not sent. */
    fun najeMemory(c: Context) = p(c).getBoolean("naje_memory", true)
    fun setNajeMemory(c: Context, v: Boolean) = p(c).edit().putBoolean("naje_memory", v).apply()
    /** Runtime mirrors so non-Compose call sites (Haptic) stay cheap. */
    @JvmField var reduceMotionOn = false
    @JvmField var hapticsOn = true
    fun hydrate(c: Context) {
        reduceMotionOn = reduceMotion(c)
        hapticsOn = haptics(c)
        AppScale.hydrate(c)
        AppLock.hydrate(c)
        PrivacyControls.hydrate(c)
        migrateLegacyBuildRecords(c)
    }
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
    /** Sign-out wipe: purchase receipt, onboarding marker and per-day flags of the previous account. */
    fun clearUserData(c: Context) {
        p(c).edit().remove("last_purchase").remove("low_bal_day").remove("najeCall").remove("onboarded").apply()
    }
    fun drawerStudios(c: Context): List<String> = (p(c).getString("drawer_studios", "") ?: "").split(',').filter { it.isNotBlank() }
    fun addDrawerStudio(c: Context, id: String) {
        val cur = drawerStudios(c).toMutableList(); if (id !in cur) cur.add(id)
        p(c).edit().putString("drawer_studios", cur.joinToString(",")).apply()
    }
    fun seenCompletedRuns(c: Context): Set<String> = p(c).getStringSet("seen_runs", emptySet()) ?: emptySet()
    fun markRunSeen(c: Context, id: String) {
        val s = seenCompletedRuns(c).toMutableSet(); s.add(id); p(c).edit().putStringSet("seen_runs", s).apply()
    }
    /**
     * One-time migration from the old merged "agent" + build_mode preference into distinct studio ids:
     * legacy build_mode == "dev" -> "developer", else -> "build".
     */
    fun migrateLegacyBuildRecords(c: Context) {
        val sp = p(c)
        if (sp.getBoolean("migrated_nov27_split_v1", false)) return
        val legacyMode = sp.getString("build_mode", null)
        val migratedStudio = if (legacyMode == "dev") "developer" else "build"

        // 1. Migrate LastChat snapshot (naje_last_chat)
        val lc = c.applicationContext.getSharedPreferences("naje_last_chat", Context.MODE_PRIVATE)
        if (lc.getBoolean("saved", false)) {
            val sid = lc.getString("studioId", null)
            val ty = lc.getString("type", null)
            val nextSid = when (sid) {
                "dev", "najeDeveloper", "naje-developer" -> "developer"
                "agent" -> migratedStudio
                "ui", "ui-design" -> "uidesign"
                else -> sid
            }
            val nextTy = when (ty) {
                "dev", "najeDeveloper", "naje-developer" -> "developer"
                "ui", "ui-design" -> "uidesign"
                else -> ty
            }
            lc.edit().apply {
                if (nextSid != null) putString("studioId", nextSid)
                if (nextTy != null) putString("type", nextTy)
            }.apply()
        }

        // 2. Migrate cached chat index (naje_threads)
        runCatching {
            val th = c.getSharedPreferences("naje_threads", Context.MODE_PRIVATE)
            val idx = JSONArray(th.getString("index", "[]") ?: "[]")
            var changed = false
            for (i in 0 until idx.length()) {
                val o = idx.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val t = o.optString("type")
                val title = o.optString("title")
                val next = when {
                    t in listOf("dev", "najeDeveloper", "naje-developer") -> "developer"
                    t in listOf("naje-build", "najeBuild") -> "build"
                    t == "ui" || t == "ui-design" -> "uidesign"
                    t == "agent" && (title.startsWith("ناجي بيلد") || title.startsWith("Naje Build") || BuildPub.pidOf(c, id) != null) -> "build"
                    t == "agent" && legacyMode == "dev" && (title.startsWith("ناجي المطوّر") || title.startsWith("Naje Developer")) -> "developer"
                    else -> t
                }
                if (next != t) { o.put("type", next); changed = true }
            }
            if (changed) th.edit().putString("index", idx.toString()).apply()
        }

        // 3. Migrate recent_studio and drop legacy build_mode key
        val recent = sp.getString("recent_studio", null)
        sp.edit().apply {
            when (recent) {
                "dev", "najeDeveloper" -> putString("recent_studio", "developer")
                "agent" -> putString("recent_studio", migratedStudio)
            }
            remove("build_mode")
            putBoolean("migrated_nov27_split_v1", true)
        }.apply()
    }
    fun greetingDay(c: Context) = p(c).getString("greet_day", "") ?: ""
    fun setGreetingDay(c: Context, d: String) = p(c).edit().putString("greet_day", d).apply()
    fun welcomeGiftSeen(c: Context) = p(c).getBoolean("welcome_gift", false)
    fun setWelcomeGiftSeen(c: Context) = p(c).edit().putBoolean("welcome_gift", true).apply()
    fun firstTrySeen(c: Context) = p(c).getBoolean("first_try", false)
    fun setFirstTrySeen(c: Context) = p(c).edit().putBoolean("first_try", true).apply()
}



