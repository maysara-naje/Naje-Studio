package com.qelva.naje

/*
 * Live 2–3 word activity pill under the assistant's 3D robot (floating header).
 *
 * Pure mapper from REAL assistant state to a short label: the polled task list
 * (GET /api/bots/:id/tasks) — task status, the tool running right now
 * (`activeTool`, written by the server at tool start and cleared when the step
 * is recorded), recorded steps, and background agents (`backgroundAgent`).
 * Nothing is random; when nothing runs the pill is hidden (null). Labels never
 * contain vendor/model names. Mirrors src/lib/najeBot/assistantActivityPill.ts.
 */

enum class AssistantActivityKind { THINKING, WAITING, SEARCH, RESEARCH, CODE, BROWSER, STUDIO, BUILD, FILES, MAIL, MEMORY, AGENTS, WRAPPING, WORKING }

data class AssistantActivityPill(val kind: AssistantActivityKind, val ar: String, val en: String) {
    val label: String get() = if (Lang.en) en else ar
}

private fun pillOf(kind: AssistantActivityKind): AssistantActivityPill = when (kind) {
    AssistantActivityKind.THINKING -> AssistantActivityPill(kind, "يفكر في طلبك", "Thinking now")
    AssistantActivityKind.WAITING -> AssistantActivityPill(kind, "بانتظار تأكيدك", "Waiting for you")
    AssistantActivityKind.SEARCH -> AssistantActivityPill(kind, "يبحث في الويب", "Searching web")
    AssistantActivityKind.RESEARCH -> AssistantActivityPill(kind, "يبحث بعمق الآن", "Researching now")
    AssistantActivityKind.CODE -> AssistantActivityPill(kind, "يشغّل الكود الآن", "Running code")
    AssistantActivityKind.BROWSER -> AssistantActivityPill(kind, "يتصفح الصفحة الآن", "Browsing page")
    AssistantActivityKind.STUDIO -> AssistantActivityPill(kind, "يصمم لك الآن", "Creating now")
    AssistantActivityKind.BUILD -> AssistantActivityPill(kind, "يبني لك الآن", "Building now")
    AssistantActivityKind.FILES -> AssistantActivityPill(kind, "يجهز الملفات الآن", "Preparing files")
    AssistantActivityKind.MAIL -> AssistantActivityPill(kind, "يتابع بريدك الآن", "Checking mail")
    AssistantActivityKind.MEMORY -> AssistantActivityPill(kind, "يحفظ في ذاكرته", "Saving memory")
    AssistantActivityKind.AGENTS -> AssistantActivityPill(kind, "يشغّل الوكلاء الآن", "Starting agents")
    AssistantActivityKind.WRAPPING -> AssistantActivityPill(kind, "يجهّز النتيجة الآن", "Wrapping up")
    AssistantActivityKind.WORKING -> AssistantActivityPill(kind, "يعمل على طلبك", "Working now")
}

internal fun arabicDigitsOf(n: Int): String {
    val digits = "٠١٢٣٤٥٦٧٨٩"
    return n.coerceAtLeast(0).toString().map { digits[it - '0'] }.joinToString("")
}

/** Map one real tool name to an activity kind (null = unknown/empty tool). */
internal fun assistantActivityKindForTool(tool: String?): AssistantActivityKind? {
    val t = tool?.trim()?.lowercase().orEmpty()
    if (t.isEmpty()) return null
    return when {
        t == "web_search" || t == "web_fetch" -> AssistantActivityKind.SEARCH
        t == "deep_research" -> AssistantActivityKind.RESEARCH
        t == "run_sandbox_code" || t == "python" || t == "shell" || t == "run_terminal" -> AssistantActivityKind.CODE
        t == "browser" || t == "click" || t == "click_at" || t == "desktop" || t == "capture_screen" ||
            t == "cloud_browser_signup" || t == "naje_adk_computer_agent" || t.startsWith("vault_") -> AssistantActivityKind.BROWSER
        t.startsWith("studio_") || t == "generate_image" || t == "generate_video" -> AssistantActivityKind.STUDIO
        t.startsWith("build_") || t == "list_build_projects" || t == "list_published_sites" -> AssistantActivityKind.BUILD
        t == "files" || t == "read_file" || t == "write_file" || t == "list_files" || t == "make_dir" ||
            t == "remove_path" || t == "page_write" || t == "page_edit" || t == "save_page" ||
            t.startsWith("generate_") || t.startsWith("drive") || t.startsWith("docs.") || t.startsWith("sheets.") ||
            t.startsWith("slides.") || t.startsWith("notion.") -> AssistantActivityKind.FILES
        t.startsWith("mail.") || t.startsWith("calendar.") || t.startsWith("contacts.") -> AssistantActivityKind.MAIL
        t == "save_memory" || t.startsWith("knowledge_") -> AssistantActivityKind.MEMORY
        t == "spawn_background_agent" || t == "dispatch_subagent" || t == "handoff" || t == "check_background_agents" -> AssistantActivityKind.AGENTS
        else -> AssistantActivityKind.WORKING
    }
}

private fun isActiveTask(t: BotTask) = t.status == "running" || t.status == "needs_permission"

private fun taskActivityKind(t: BotTask): AssistantActivityKind = when {
    t.status == "needs_permission" -> AssistantActivityKind.WAITING
    !t.activeTool.isNullOrBlank() -> assistantActivityKindForTool(t.activeTool) ?: AssistantActivityKind.WORKING
    // Steps are recorded when a tool finishes; between tools (or while the final
    // reply is written) the assistant is thinking / wrapping up.
    t.steps.isEmpty() -> AssistantActivityKind.THINKING
    else -> AssistantActivityKind.WRAPPING
}

/** Resolve the pill for the current assistant state; null = completely idle (hidden). */
internal fun resolveAssistantActivityPill(tasks: List<BotTask>): AssistantActivityPill? {
    val active = tasks.filter(::isActiveTask)
    if (active.isEmpty()) return null
    val foreground = active.filter { !it.backgroundAgent }
    val background = active.filter { it.backgroundAgent }

    foreground.firstOrNull()?.let { return pillOf(taskActivityKind(it)) }

    if (background.size >= 2) {
        val n = background.size
        return AssistantActivityPill(AssistantActivityKind.AGENTS, "${arabicDigitsOf(n)} وكلاء يعملون", "$n agents working")
    }
    val bg = background.firstOrNull() ?: return null
    if (bg.status == "needs_permission") return pillOf(AssistantActivityKind.WAITING)
    if (!bg.activeTool.isNullOrBlank()) return pillOf(assistantActivityKindForTool(bg.activeTool) ?: AssistantActivityKind.WORKING)
    return AssistantActivityPill(AssistantActivityKind.AGENTS, "وكيل يعمل بالخلفية", "Agent working")
}

/** Every fixed label the pill can show (for tests). */
internal fun allAssistantActivityPillLabels(): List<String> {
    val out = mutableListOf<String>()
    AssistantActivityKind.values().forEach { k -> pillOf(k).let { out += it.ar; out += it.en } }
    out += "وكيل يعمل بالخلفية"; out += "Agent working"
    for (n in 2..5) { out += "${arabicDigitsOf(n)} وكلاء يعملون"; out += "$n agents working" }
    return out
}
