package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject

/**
 * Unified Naje Bot event stream contract (P01-03), unified task model (P01-04),
 * Arabic error classification (P01-09), SSE incremental parser, and reconnect deduplicator.
 *
 * All user-visible strings are Arabic-first and stripped of any underlying vendor/model names.
 */

private val BOT_VENDOR_REGEX = Regex(
    """(?<![\w/._=-])(?:Google\s+Cloud|Google\s+AI(?:\s+Studio)?|Vertex(?:\s+AI)?|Gemini(?:\s+\d+(?:\.\d+)?)?(?:\s+(?:Pro|Flash|Lite|Ultra|Nano|Omni))?|OpenAI|ChatGPT|GPT-\d\w*|Claude(?:\s+\d+(?:\.\d+)?)?|Anthropic|Grok(?:\s+Assistant)?|xAI|Llama(?:\s+\d\w*)?|Mistral|DeepSeek|NVIDIA|NIM|Nemotron|Kimi|Qwen|Perplexity|Cohere|Imagen(?:\s+\d+(?:\.\d+)?)?(?:\s+Pro)?|Veo(?:\s+\d+(?:\.\d+)?)?|Sora|Flux|Midjourney|ElevenLabs|Chirp|Google|جيميني|جيمناي|أوبن\s*إيه\s*آي|كلود|غروك|جروك)(?![\w/_=-]|\.\w)""",
    RegexOption.IGNORE_CASE,
)

/**
 * Assembles streamed SSE text deltas for display: deltas are stored raw (see [BotEvent.TextDelta])
 * and vendor names + whitespace are scrubbed exactly once over the full accumulated string.
 */
fun assembleBotStreamText(deltas: List<String>): String = sanitizeBotCopy(deltas.joinToString(""))

/** Scrubs vendor/model names from any user-visible bot text (delegates to app-wide [brand] + extra guard). */
fun sanitizeBotCopy(raw: String?): String {
    val s = raw?.trim().orEmpty()
    if (s.isEmpty()) return ""
    val step1 = brand(s)
    val step2 = BOT_VENDOR_REGEX.replace(step1) { m ->
        val v = m.value
        if (v.any { it in '\u0600'..'\u06FF' }) "ناجي" else "Naje"
    }
    // Unified «مساعدك»: server copy that still says "Naje Bot" is shown with the assistant wording.
    val step3 = step2.replace("ناجي بوت", "مساعدك").replace(Regex("""(?i)\bNaje[ _-]?Bots?\b"""), "Assistant")
    return step3.replace(Regex("""[ \t]{2,}"""), " ").trim()
}

// ── Unified Task Model (P01-04) ──────────────────────────────────────────────

enum class BotTaskStatus(val wire: String) {
    QUEUED("QUEUED"),
    RUNNING("RUNNING"),
    WAITING_APPROVAL("WAITING_APPROVAL"),
    SUCCEEDED("SUCCEEDED"),
    FAILED("FAILED"),
    CANCELLED("CANCELLED");

    val isTerminal: Boolean get() = this == SUCCEEDED || this == FAILED || this == CANCELLED
    val isActive: Boolean get() = this == QUEUED || this == RUNNING || this == WAITING_APPROVAL

    fun labelAr(): String = when (this) {
        QUEUED -> "في الانتظار"
        RUNNING -> "قيد التنفيذ"
        WAITING_APPROVAL -> "بانتظار موافقتك"
        SUCCEEDED -> "مكتملة"
        FAILED -> "تعذّر الإكمال"
        CANCELLED -> "متوقفة"
    }

    fun labelEn(): String = when (this) {
        QUEUED -> "Queued"
        RUNNING -> "Running"
        WAITING_APPROVAL -> "Waiting approval"
        SUCCEEDED -> "Completed"
        FAILED -> "Failed"
        CANCELLED -> "Cancelled"
    }

    companion object {
        fun fromWire(raw: String?): BotTaskStatus = when (raw?.trim()?.uppercase()) {
            "QUEUED", "PENDING", "SCHEDULED" -> QUEUED
            "RUNNING", "IN_PROGRESS", "ACTIVE", "STARTED", "EXECUTING" -> RUNNING
            "WAITING_APPROVAL", "WAITING", "APPROVAL_NEEDED", "NEEDS_APPROVAL", "AWAITING_APPROVAL", "PAUSED" -> WAITING_APPROVAL
            "SUCCEEDED", "COMPLETED", "DONE", "FINISHED", "SUCCESS" -> SUCCEEDED
            "FAILED", "ERROR", "EXPIRED", "TIMED_OUT" -> FAILED
            "CANCELLED", "CANCELED", "STOPPED", "ABORTED" -> CANCELLED
            else -> QUEUED
        }
    }
}

data class BotTaskStepProgress(
    val id: String,
    val title: String,
    val toolName: String? = null,
    val status: String = "running", // running | done | failed | waiting
    val detail: String? = null,
)

data class BotUnifiedTask(
    val id: String,
    val uid: String = "",
    val botId: String = "",
    val kind: String = "bot",
    val title: String = "",
    val status: BotTaskStatus = BotTaskStatus.QUEUED,
    val progress: Int = 0,
    val currentStep: String = "",
    val currentTool: String = "",
    val steps: List<BotTaskStepProgress> = emptyList(),
    val errorCode: String? = null,
    val errorAr: String? = null,
    val nextStepAr: String? = null,
    val errorEn: String? = null,
    val nextStepEn: String? = null,
    val resumeToken: String? = null,
    val approvalReasonAr: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val source: String = "bot_tasks",
    val parentTaskId: String? = null,
    val statusLineAr: String = "",
    val statusLineEn: String = "",
    val isSubagent: Boolean = false,
    val budgetExceeded: Boolean = false,
    val stepsCompleted: Int? = null,
    val maxSteps: Int? = null,
    val summaryAr: String = "",
    val hasTranscript: Boolean = false,
    val todos: List<BotTodoItem> = emptyList(),
) {
    val canCancel: Boolean get() = status.isActive
    val canResume: Boolean get() = status == BotTaskStatus.FAILED || status == BotTaskStatus.CANCELLED ||
        (!resumeToken.isNullOrBlank() && status != BotTaskStatus.RUNNING && status != BotTaskStatus.SUCCEEDED)

    fun displayTitle(en: Boolean = !Lang.rtl): String {
        val clean = sanitizeBotCopy(title)
        if (clean.isNotBlank()) return clean
        return when (kind.lowercase()) {
            "computer", "browser", "shell" -> Loc.pick("مهمة كمبيوتر ناجي", "Naje Computer task", en)
            "research", "deep_research" -> Loc.pick("بحث عميق", "Deep research", en)
            "build" -> Loc.pick("مهمة بناء", "Build task", en)
            "brand", "studio", "image", "video" -> Loc.pick("مهمة استوديو", "Studio task", en)
            "routine" -> Loc.pick("روتين مجدول", "Scheduled routine", en)
            else -> Loc.pick("مهمة مساعدك", "Assistant task", en)
        }
    }
}

// ── Arabic Error Classification (P01-09) ─────────────────────────────────────

data class BotArabicError(
    val code: String,
    val messageAr: String,
    val nextStepAr: String,
    val messageEn: String,
    val nextStepEn: String,
    val retryable: Boolean = true,
) {
    fun message(en: Boolean = !Lang.rtl): String = Loc.pick(messageAr, messageEn, en)
    fun nextStep(en: Boolean = !Lang.rtl): String = Loc.pick(nextStepAr, nextStepEn, en)
}

object BotArabicErrors {

    private val CATALOG: Map<String, BotArabicError> = listOf(
        BotArabicError(
            code = "timeout",
            messageAr = "انتهت المهلة قبل ما تكمّل الخطوة.",
            nextStepAr = "اضغط «استئناف» للمتابعة من نفس النقطة.",
            messageEn = Loc.en("The step timed out before finishing."),
            nextStepEn = "Tap Resume to continue from this point.",
            retryable = true,
        ),
        BotArabicError(
            code = "insufficient_credits",
            messageAr = "رصيد النقاط ما بيكفي لإكمال المهمة.",
            nextStepAr = "اشحن رصيدك من الإعدادات ثم اضغط «استئناف».",
            messageEn = Loc.en("Not enough points to finish this task."),
            nextStepEn = "Top up your balance in Settings, then tap Resume.",
            retryable = true,
        ),
        BotArabicError(
            code = "provider_quota",
            messageAr = "في ضغط مؤقت على الخدمة الآن.",
            nextStepAr = "استنّ شوي وجرّب «استئناف» بعد لحظات.",
            messageEn = Loc.en("The service is temporarily busy."),
            nextStepEn = "Wait a moment and tap Resume.",
            retryable = true,
        ),
        BotArabicError(
            code = "rate_limited",
            messageAr = "وصلت طلبات كتيرة بوقت قصير.",
            nextStepAr = "هدّي شوي وجرّب مرة ثانية خلال دقيقة.",
            messageEn = Loc.en("Too many requests in a short time."),
            nextStepEn = "Please wait a moment and try again.",
            retryable = true,
        ),
        BotArabicError(
            code = "build_failed",
            messageAr = "تعذّر البناء بسبب خطأ برمجي.",
            nextStepAr = "اضغط «استئناف» ليحاول المساعد إصلاح الخطأ تلقائياً.",
            messageEn = Loc.en("Build failed due to a code error."),
            nextStepEn = "Tap Resume so the assistant can attempt an automatic fix.",
            retryable = true,
        ),
        BotArabicError(
            code = "forbidden",
            messageAr = "هذه العملية غير مسموحة ضمن الصلاحيات الحالية.",
            nextStepAr = "راجع صلاحيات المساعد أو اطلب المهمة بطريقة مختلفة.",
            messageEn = Loc.en("This action is not permitted with current permissions."),
            nextStepEn = "Check assistant permissions or try a different approach.",
            retryable = false,
        ),
        BotArabicError(
            code = "unauthenticated",
            messageAr = "انتهت جلسة الدخول الخاصة بك.",
            nextStepAr = "سجّل دخولك مرة ثانية ثم أعد المحاولة.",
            messageEn = Loc.en("Your sign-in session expired."),
            nextStepEn = "Sign in again and retry.",
            retryable = false,
        ),
        BotArabicError(
            code = "network_error",
            messageAr = "انقطع الاتصال بالإنترنت أثناء التشغيل.",
            nextStepAr = "تأكد من اتصالك بالشبكة ثم اضغط «استئناف».",
            messageEn = Loc.en("Connection was interrupted while running."),
            nextStepEn = "Check your internet connection and tap Resume.",
            retryable = true,
        ),
        BotArabicError(
            code = "endpoint_missing",
            messageAr = "هذه الميزة قريباً على حسابك.",
            nextStepAr = "رح تتفعّل تلقائياً فور جاهزيتها على الخادم.",
            messageEn = Loc.en("This feature is coming soon."),
            nextStepEn = "It will activate automatically once available.",
            retryable = false,
        ),
        BotArabicError(
            code = "invalid_response",
            messageAr = "رجع الخادم رداً غير صالح.",
            nextStepAr = "حدّث القائمة وتحقق قبل إعادة المحاولة.",
            messageEn = Loc.en("The server returned an invalid response."),
            nextStepEn = "Refresh and verify before retrying.",
            retryable = false,
        ),
        BotArabicError(
            code = "tool_not_found",
            messageAr = "الأداة المطلوبة غير متوفرة حالياً.",
            nextStepAr = "جرّب إعادة صياغة الطلب أو استخدم أداة بديلة.",
            messageEn = Loc.en("The requested tool is not available right now."),
            nextStepEn = "Try rephrasing your request or using another tool.",
            retryable = false,
        ),
        BotArabicError(
            code = "tool_failed",
            messageAr = "تعذّر تنفيذ إحدى الأدوات أثناء المهمة.",
            nextStepAr = "اضغط «استئناف» لإعادة محاولة هذه الخطوة.",
            messageEn = Loc.en("A tool failed while running this task."),
            nextStepEn = "Tap Resume to retry this step.",
            retryable = true,
        ),
        BotArabicError(
            code = "approval_denied",
            messageAr = "تم رفض الموافقة على تنفيذ الخطوة.",
            nextStepAr = "يمكنك تعديل الطلب وإرساله من جديد.",
            messageEn = Loc.en("Approval was declined for this step."),
            nextStepEn = "You can adjust the request and send it again.",
            retryable = false,
        ),
        BotArabicError(
            code = "approval_expired",
            messageAr = "انتهت مهلة الموافقة قبل الرد.",
            nextStepAr = "اضغط «استئناف» لطلب موافقة جديدة والمتابعة.",
            messageEn = Loc.en("The approval request expired before a response."),
            nextStepEn = "Tap Resume to request a fresh approval.",
            retryable = true,
        ),
        BotArabicError(
            code = "cancelled",
            messageAr = "تم إيقاف المهمة بناءً على طلبك.",
            nextStepAr = "يمكنك الضغط على «استئناف» متى أردت.",
            messageEn = Loc.en("The task was stopped as requested."),
            nextStepEn = "You can tap Resume whenever you want.",
            retryable = true,
        ),
        BotArabicError(
            code = "computer_unavailable",
            messageAr = "كمبيوتر ناجي غير جاهز في هذه اللحظة.",
            nextStepAr = "انتظر ثوانٍ قليلة ثم اضغط «استئناف» لإيقاظه.",
            messageEn = Loc.en("Naje Computer is not ready right now."),
            nextStepEn = "Wait a few seconds and tap Resume to wake it.",
            retryable = true,
        ),
        BotArabicError(
            code = "quota_queued",
            messageAr = "الكمبيوتر القوي بالدور حالياً بسبب ضغط الموارد.",
            nextStepAr = "حجزنا لك مكانك بالدور وسيبدأ الجهاز تلقائياً فور توفر الموارد.",
            messageEn = Loc.en("Heavy computer is currently in queue due to regional capacity."),
            nextStepEn = "Your spot is reserved and the machine will start automatically.",
            retryable = true,
        ),
        BotArabicError(
            code = "budget_soft_stop",
            messageAr = "وصلت إلى ١٠٠٪ من حد باقة المساعد لهذه الفترة.",
            nextStepAr = "افتح الباقات للترقية أو راجع شاشة الاستخدام.",
            messageEn = "You've reached 100% of your assistant plan budget for this period.",
            nextStepEn = "Open Plans to upgrade or review your Usage screen.",
            retryable = false,
        ),
        BotArabicError(
            code = "computer_held",
            messageAr = "الشاشة تحت تحكمك الآن فتوقّف المساعد بانتظارك.",
            nextStepAr = "رجّع السيطرة للمساعد ليكمّل الخطوات.",
            messageEn = Loc.en("You currently hold screen control, so the assistant paused."),
            nextStepEn = "Hand control back to the assistant to continue.",
            retryable = true,
        ),
        BotArabicError(
            code = "invalid_input",
            messageAr = "البيانات المطلوبة غير مكتملة أو غير صالحة.",
            nextStepAr = "تأكد من تفاصيل الطلب وجرّب مرة ثانية.",
            messageEn = Loc.en("The request details are incomplete or invalid."),
            nextStepEn = "Check the details and try again.",
            retryable = false,
        ),
        BotArabicError(
            code = "payload_too_large",
            messageAr = "حجم الملف أو البيانات أكبر من الحد المسموح.",
            nextStepAr = "قلّل حجم الملف أو قسّم الطلب لخطوات أصغر.",
            messageEn = Loc.en("The file or payload exceeds the size limit."),
            nextStepEn = "Use a smaller file or split the request.",
            retryable = false,
        ),
        BotArabicError(
            code = "conflict",
            messageAr = "في تشغيل آخر شغّال حالياً لنفس المهمة.",
            nextStepAr = "استنّ يخلص التشغيل الحالي ثم أعد المحاولة.",
            messageEn = Loc.en("Another run is already in progress for this task."),
            nextStepEn = "Wait for the current run to finish, then retry.",
            retryable = true,
        ),
        BotArabicError(
            code = "service_unavailable",
            messageAr = "الخدمة متوقفة مؤقتاً للصيانة أو التحديث.",
            nextStepAr = "جرّب «استئناف» بعد قليل.",
            messageEn = Loc.en("The service is temporarily unavailable."),
            nextStepEn = "Try Resume again shortly.",
            retryable = true,
        ),
        BotArabicError(
            code = "unknown",
            messageAr = "تعذّر إكمال المهمة حالياً.",
            nextStepAr = "اضغط «استئناف» للمحاولة مرة ثانية.",
            messageEn = Loc.en("Could not complete the task right now."),
            nextStepEn = "Tap Resume to try again.",
            retryable = true,
        ),
    ).associateBy { it.code }

    val allCodes: Set<String> get() = CATALOG.keys

    fun byCode(code: String?): BotArabicError? {
        val norm = code?.trim()?.lowercase()?.replace('-', '_') ?: return null
        return CATALOG[norm] ?: when (norm) {
            "insufficient_balance", "payment_required", "no_credits" -> CATALOG["insufficient_credits"]
            "quota_exceeded", "resource_exhausted", "overloaded" -> CATALOG["provider_quota"]
            "too_many_requests", "in_flight" -> CATALOG["rate_limited"]
            "timed_out", "deadline_exceeded", "etimedout" -> CATALOG["timeout"]
            "unauthorized", "auth_required", "token_expired" -> CATALOG["unauthenticated"]
            "permission_denied", "policy_denied", "ssrf_blocked" -> CATALOG["forbidden"]
            "not_found", "bots_offline", "not_implemented" -> CATALOG["endpoint_missing"]
            "canceled" -> CATALOG["cancelled"]
            else -> null
        }
    }

    /** Classifies raw failure text into a failure code (timeout wins over credit wording, matching server failureClass.ts). */
    fun classifyCode(raw: String?, httpCode: Int? = null): String {
        val text = raw.orEmpty()
        val lower = text.lowercase()

        if (lower.contains("timeout") || lower.contains("etimedout") || lower.contains("deadline") || text.contains("مهلة")) {
            return "timeout"
        }
        if (httpCode == 402 || lower.contains("balance") || text.contains("رصيد") || Regex("""insufficient[\s_-]*credits\b""").containsMatchIn(lower)) {
            return "insufficient_credits"
        }
        if (httpCode == 401 || lower.contains("unauth") || lower.contains("token expired") || text.contains("جلسة")) {
            return "unauthenticated"
        }
        if (httpCode == 403 || lower.contains("permission") || lower.contains("ssrf") || lower.contains("forbidden") || text.contains("محظور") || text.contains("غير مسموح")) {
            return "forbidden"
        }
        if (httpCode == 404 || httpCode == 405 || httpCode == 501 || lower.contains("bots_offline")) {
            return "endpoint_missing"
        }
        if (httpCode == 409 || lower.contains("conflict") || lower.contains("already running") || lower.contains("in_flight")) {
            return "conflict"
        }
        if (httpCode == 413 || lower.contains("too large") || lower.contains("payload")) {
            return "payload_too_large"
        }
        if (lower.contains("quota") || lower.contains("resource_exhausted")) {
            return "provider_quota"
        }
        if (httpCode == 429 || Regex("""(?:^|[^0-9])429(?:[^0-9]|$)""").containsMatchIn(lower) || lower.contains("rate limit")) {
            return "rate_limited"
        }
        if (httpCode == 503 || lower.contains("service unavailable") || lower.contains("maintenance")) {
            return "service_unavailable"
        }
        if (lower.contains("compile") || lower.contains("syntax") || text.contains("بناء")) {
            return "build_failed"
        }
        if (lower.contains("computer") && (lower.contains("held") || text.contains("تحكم"))) {
            return "computer_held"
        }
        if (lower.contains("computer") || lower.contains("sandbox") || lower.contains("machine")) {
            return "computer_unavailable"
        }
        if (lower.contains("approval") && lower.contains("denied")) {
            return "approval_denied"
        }
        if (lower.contains("approval") && lower.contains("expir")) {
            return "approval_expired"
        }
        if (lower.contains("cancel") || text.contains("إلغاء") || text.contains("إيقاف")) {
            return "cancelled"
        }
        if (lower.contains("network") || lower.contains("connect") || lower.contains("offline") || lower.contains("socket") || lower.contains("dns") || lower.contains("unknownhost")) {
            return "network_error"
        }
        if (lower.contains("tool") && lower.contains("not found")) {
            return "tool_not_found"
        }
        if (lower.contains("tool")) {
            return "tool_failed"
        }
        if (httpCode == 400 || lower.contains("invalid") || lower.contains("bad request")) {
            return "invalid_input"
        }
        return "unknown"
    }

    fun resolve(
        code: String? = null,
        rawMessage: String? = null,
        serverErrorAr: String? = null,
        serverHintAr: String? = null,
        httpCode: Int? = null,
    ): BotArabicError {
        val base = byCode(code) ?: CATALOG[classifyCode(rawMessage, httpCode)] ?: CATALOG.getValue("unknown")
        val cleanServerAr = sanitizeBotCopy(serverErrorAr)
        val cleanHintAr = sanitizeBotCopy(serverHintAr)
        return base.copy(
            messageAr = cleanServerAr.ifBlank { base.messageAr },
            nextStepAr = cleanHintAr.ifBlank { base.nextStepAr },
        )
    }
}

// ── Event Stream Contract (P01-03) ───────────────────────────────────────────

enum class BotEventType(val wire: String) {
    STEP_START("step.start"),
    STEP_END("step.end"),
    TOOL_CALL("tool.call"),
    TOOL_RESULT("tool.result"),
    APPROVAL_NEEDED("approval.needed"),
    FORM_NEEDED("form.needed"),
    TASK_UPDATE("task.update"),
    TODO_UPDATE("todo.update"),
    MEMORY_SUGGESTION("memory.suggestion"),
    PAGE_UPDATED("page.updated"),
    ARTIFACT_READY("artifact.ready"),
    TEXT_DELTA("text.delta"),
    ERROR("error"),
    UNKNOWN("unknown");

    companion object {
        fun fromWire(raw: String?): BotEventType = when (raw?.trim()?.lowercase()) {
            "step.start", "step_start" -> STEP_START
            "step.end", "step_end" -> STEP_END
            "tool.call", "tool_call" -> TOOL_CALL
            "tool.result", "tool_result" -> TOOL_RESULT
            "approval.needed", "approval_needed" -> APPROVAL_NEEDED
            "form.needed", "form_needed", "secure_form.needed", "secure_form" -> FORM_NEEDED
            "task.update", "task_update" -> TASK_UPDATE
            "todo.update", "todo_update", "todo.write", "todo_write", "todos.update", "todos" -> TODO_UPDATE
            "memory.suggestion", "memory_suggestion", "memory.suggestions", "memory_suggestions", "memory.extract" -> MEMORY_SUGGESTION
            "page.updated", "page_updated", "page.created", "page_created", "page.saved", "page_saved" -> PAGE_UPDATED
            "artifact.ready", "artifact_ready", "artifact.created", "artifact_created", "artifact.updated", "artifact_updated" -> ARTIFACT_READY
            "text.delta", "text_delta" -> TEXT_DELTA
            "error" -> ERROR
            else -> UNKNOWN
        }
    }
}

sealed class BotEvent {
    abstract val type: BotEventType
    abstract val eventId: String?
    abstract val botId: String?
    abstract val taskId: String?
    abstract val timestampMs: Long?

    data class StepStart(
        override val eventId: String?,
        override val botId: String?,
        override val taskId: String?,
        override val timestampMs: Long?,
        val stepId: String,
        val title: String,
        val index: Int? = null,
        val total: Int? = null,
    ) : BotEvent() {
        override val type: BotEventType = BotEventType.STEP_START
    }

    data class StepEnd(
        override val eventId: String?,
        override val botId: String?,
        override val taskId: String?,
        override val timestampMs: Long?,
        val stepId: String,
        val title: String,
        val ok: Boolean = true,
        val summary: String = "",
    ) : BotEvent() {
        override val type: BotEventType = BotEventType.STEP_END
    }

    data class ToolCall(
        override val eventId: String?,
        override val botId: String?,
        override val taskId: String?,
        override val timestampMs: Long?,
        val callId: String,
        val toolName: String,
        val kind: String = "",
        val intent: String = "",
    ) : BotEvent() {
        override val type: BotEventType = BotEventType.TOOL_CALL
    }

    data class ToolResult(
        override val eventId: String?,
        override val botId: String?,
        override val taskId: String?,
        override val timestampMs: Long?,
        val callId: String,
        val toolName: String,
        val ok: Boolean = true,
        val summary: String = "",
        val error: BotArabicError? = null,
    ) : BotEvent() {
        override val type: BotEventType = BotEventType.TOOL_RESULT
    }

    data class ApprovalNeeded(
        override val eventId: String?,
        override val botId: String?,
        override val taskId: String?,
        override val timestampMs: Long?,
        val approvalId: String,
        val toolName: String,
        val action: String,
        val reasonAr: String,
        val approval: BotApprovalRequest? = null,
    ) : BotEvent() {
        override val type: BotEventType = BotEventType.APPROVAL_NEEDED
    }

    data class FormNeeded(
        override val eventId: String?,
        override val botId: String?,
        override val taskId: String?,
        override val timestampMs: Long?,
        val form: BotSecureFormRequest,
    ) : BotEvent() {
        override val type: BotEventType = BotEventType.FORM_NEEDED
    }

    data class TaskUpdate(
        override val eventId: String?,
        override val botId: String?,
        override val taskId: String?,
        override val timestampMs: Long?,
        val task: BotUnifiedTask,
        /** True when the raw payload carried an explicit status/state field (see [parseBotUnifiedTaskDetailed]). */
        val hasStatus: Boolean = false,
    ) : BotEvent() {
        override val type: BotEventType = BotEventType.TASK_UPDATE
    }

    data class TodoUpdate(
        override val eventId: String?,
        override val botId: String?,
        override val taskId: String?,
        override val timestampMs: Long?,
        val conversationId: String? = null,
        val todos: List<BotTodoItem>,
        val replace: Boolean = true,
    ) : BotEvent() {
        override val type: BotEventType = BotEventType.TODO_UPDATE
    }

    data class MemorySuggestionEvent(
        override val eventId: String?,
        override val botId: String?,
        override val taskId: String?,
        override val timestampMs: Long?,
        val conversationId: String? = null,
        val suggestions: List<BotMemorySuggestion>,
    ) : BotEvent() {
        override val type: BotEventType = BotEventType.MEMORY_SUGGESTION
    }

    data class PageUpdated(
        override val eventId: String?,
        override val botId: String?,
        override val taskId: String?,
        override val timestampMs: Long?,
        val page: BotPageDocument,
    ) : BotEvent() {
        override val type: BotEventType = BotEventType.PAGE_UPDATED
    }

    data class ArtifactReady(
        override val eventId: String?,
        override val botId: String?,
        override val taskId: String?,
        override val timestampMs: Long?,
        val artifact: BotArtifactDocument,
    ) : BotEvent() {
        override val type: BotEventType = BotEventType.ARTIFACT_READY
    }

    data class TextDelta(
        override val eventId: String?,
        override val botId: String?,
        override val taskId: String?,
        override val timestampMs: Long?,
        val delta: String,
        val replace: Boolean = false,
    ) : BotEvent() {
        override val type: BotEventType = BotEventType.TEXT_DELTA
    }

    data class ErrorEvent(
        override val eventId: String?,
        override val botId: String?,
        override val taskId: String?,
        override val timestampMs: Long?,
        val error: BotArabicError,
    ) : BotEvent() {
        override val type: BotEventType = BotEventType.ERROR
    }

    data class Unknown(
        override val eventId: String?,
        override val botId: String?,
        override val taskId: String?,
        override val timestampMs: Long?,
        val wireType: String,
        val rawJson: String = "",
    ) : BotEvent() {
        override val type: BotEventType = BotEventType.UNKNOWN
    }
}

// ── Incremental SSE Frame Parser ─────────────────────────────────────────────

data class BotSseFrame(
    val id: String?,
    val event: String?,
    val data: String,
    val retryMs: Long? = null,
)

/**
 * Spec-compliant incremental Server-Sent Events parser.
 * - Supports LF and CRLF line endings
 * - Ignores comment lines (`: ...`)
 * - Concatenates multiple `data:` lines with `\n`
 * - Tracks sticky [lastEventId] across frames (ignoring `id` containing NUL)
 * - Parses `retry:` directives in milliseconds
 */
class BotSseParser {
    var lastEventId: String? = null
        private set
    var retryMs: Long? = null
        private set

    private var currentEvent: String? = null
    private var hasExplicitId = false
    private var explicitId: String? = null
    private val dataLines = mutableListOf<String>()

    /** Feeds one line (without trailing `\r`/`\n`, or with trailing `\r`). Returns a frame when a blank line dispatches an event. */
    fun feedLine(rawLine: String): BotSseFrame? {
        val line = rawLine.removeSuffix("\r")
        if (line.isEmpty()) {
            return dispatch()
        }
        // Comment / heartbeat line
        if (line.startsWith(":")) return null

        val colon = line.indexOf(':')
        val field: String
        val value: String
        if (colon < 0) {
            field = line
            value = ""
        } else {
            field = line.substring(0, colon)
            val after = line.substring(colon + 1)
            value = if (after.startsWith(" ")) after.substring(1) else after
        }

        when (field) {
            "event" -> currentEvent = value
            "data" -> dataLines.add(value)
            "id" -> {
                if (!value.contains('\u0000')) {
                    hasExplicitId = true
                    explicitId = value.ifEmpty { null }
                    lastEventId = explicitId
                }
            }
            "retry" -> {
                value.trim().toLongOrNull()?.takeIf { it >= 0L }?.let { retryMs = it }
            }
        }
        return null
    }

    /** Flushes any buffered event at EOF. */
    fun flush(): BotSseFrame? = dispatch()

    /** Convenience helper to parse a full text block into SSE frames. */
    fun parseAll(text: String): List<BotSseFrame> {
        val out = mutableListOf<BotSseFrame>()
        val normalized = text.replace("\r\n", "\n").replace("\r", "\n")
        for (line in normalized.split('\n')) {
            feedLine(line)?.let { out.add(it) }
        }
        flush()?.let { out.add(it) }
        return out
    }

    private fun dispatch(): BotSseFrame? {
        if (dataLines.isEmpty()) {
            currentEvent = null
            hasExplicitId = false
            explicitId = null
            return null
        }
        val payload = dataLines.joinToString("\n")
        val evName = currentEvent
        // The sticky lastEventId is for the `Last-Event-ID` reconnect header only — it must never
        // leak into frames without an explicit `id:`, or the deduper drops every id-less frame.
        val frameId = if (hasExplicitId) explicitId else null
        dataLines.clear()
        currentEvent = null
        hasExplicitId = false
        explicitId = null
        return BotSseFrame(id = frameId, event = evName, data = payload, retryMs = retryMs)
    }
}

// ── Reconnect Event Deduplicator ─────────────────────────────────────────────

/**
 * Deduplicates SSE events across reconnects using `Last-Event-ID`.
 * Handles both monotonically increasing numeric IDs (e.g. `"1"`, `"2"`, `"42"`)
 * and opaque string IDs via a bounded insertion-ordered set.
 */
class BotEventDeduper(
    private val maxTrackedIds: Int = 512,
    initialLastEventId: String? = null,
) {
    private val seenIds = LinkedHashSet<String>()
    private var highestNumericId: Long? = null

    var lastEventId: String? = initialLastEventId?.takeIf { it.isNotBlank() }
        private set

    init {
        lastEventId?.let { id ->
            seenIds.add(id)
            highestNumericId = id.toLongOrNull()
        }
    }

    /** Returns `true` if this event should be processed, `false` if it is a duplicate or stale replay. */
    fun accept(event: BotEvent): Boolean = acceptId(event.eventId)

    /** Returns `true` if [eventId] has not been seen yet (or is null/blank). */
    fun acceptId(eventId: String?): Boolean {
        val id = eventId?.trim()?.takeIf { it.isNotEmpty() } ?: return true
        if (seenIds.contains(id)) return false

        val numeric = id.toLongOrNull()
        val prevNum = highestNumericId
        if (numeric != null && prevNum != null && numeric <= prevNum) {
            return false
        }

        if (numeric != null) {
            highestNumericId = if (prevNum == null) numeric else maxOf(prevNum, numeric)
        }
        seenIds.add(id)
        while (seenIds.size > maxTrackedIds.coerceAtLeast(1)) {
            val oldest = seenIds.iterator().next()
            seenIds.remove(oldest)
        }
        lastEventId = id
        return true
    }

    fun reset(initialLastEventId: String? = null) {
        seenIds.clear()
        highestNumericId = null
        lastEventId = initialLastEventId?.takeIf { it.isNotBlank() }
        lastEventId?.let {
            seenIds.add(it)
            highestNumericId = it.toLongOrNull()
        }
    }
}

// ── JSON Parsing for Tasks & Events ──────────────────────────────────────────

private fun JSONObject.str(vararg keys: String): String {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            val v = optString(k).trim()
            if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
        }
    }
    return ""
}

/** Untrimmed variant for streamed text chunks, where leading/trailing spaces are content. */
private fun JSONObject.rawStr(vararg keys: String): String {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            val v = opt(k)
            if (v is String && v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
        }
    }
    return ""
}

private fun JSONObject.numLong(vararg keys: String): Long? {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            val raw = opt(k)
            when (raw) {
                is Number -> return raw.toLong()
                is String -> raw.trim().toLongOrNull()?.let { return it }
            }
        }
    }
    return null
}

private fun JSONObject.numInt(vararg keys: String): Int? {
    for (k in keys) {
        if (has(k) && !isNull(k)) {
            val raw = opt(k)
            when (raw) {
                is Number -> return raw.toInt()
                is String -> raw.trim().toIntOrNull()?.let { return it }
            }
        }
    }
    return null
}

/** Parse result that also reports which optional fields were explicitly present in the payload. */
internal data class UnifiedTaskParse(
    val task: BotUnifiedTask?,
    val hasStatus: Boolean,
)

fun parseBotUnifiedTask(json: JSONObject): BotUnifiedTask? = parseBotUnifiedTaskDetailed(json).task

internal fun parseBotUnifiedTaskDetailed(json: JSONObject): UnifiedTaskParse {
    val id = json.str("id", "taskId", "task_id", "_id")
    if (id.isEmpty()) return UnifiedTaskParse(null, false)

    val hasStatus = (json.has("status") && !json.isNull("status") && json.optString("status").isNotBlank()) ||
        (json.has("state") && !json.isNull("state") && json.optString("state").isNotBlank())
    val status = BotTaskStatus.fromWire(json.str("status", "state"))
    val progress = (json.numInt("progress", "percent", "pct") ?: when (status) {
        BotTaskStatus.SUCCEEDED -> 100
        else -> 0
    }).coerceIn(0, 100)

    val stepsArr: JSONArray? = json.optJSONArray("steps")
    val steps = buildList {
        if (stepsArr != null) {
            for (i in 0 until stepsArr.length()) {
                val s = stepsArr.optJSONObject(i) ?: continue
                val sid = s.str("id", "stepId").ifBlank { "step_$i" }
                val stitle = sanitizeBotCopy(s.str("title", "label", "intent", "action", "toolName"))
                val tool = s.str("toolName", "tool", "action").takeIf { it.isNotBlank() }
                val sstatus = s.str("status").ifBlank { if (s.optBoolean("ok", true)) "done" else "failed" }
                val detail = sanitizeBotCopy(s.str("summary", "detail", "output")).takeIf { it.isNotBlank() }
                if (stitle.isNotBlank() || tool != null) {
                    add(BotTaskStepProgress(sid, stitle.ifBlank { localizeBotToolName(tool.orEmpty(), en = false) }, tool, sstatus, detail))
                }
            }
        }
    }

    val rawErrObj = json.optJSONObject("error")
    val errCode = json.str("errorCode", "error_code", "failureClass", "failure_class")
        .ifBlank { rawErrObj?.str("code").orEmpty() }
        .ifBlank { null }
    val rawErrMsg = json.str("errorMessage", "error_message")
        .ifBlank { if (rawErrObj != null) rawErrObj.str("message", "error") else json.str("error") }
        .ifBlank { null }
    val rawErrAr = json.str("errorAr", "error_ar", "userMessage")
        .ifBlank { rawErrObj?.str("messageAr", "errorAr", "userMessage").orEmpty() }
        .ifBlank { null }
    val rawHintAr = json.str("nextStepAr", "next_step_ar", "hintAr", "hint_ar")
        .ifBlank { rawErrObj?.str("nextStepAr", "hintAr", "nextStep").orEmpty() }
        .ifBlank { null }

    val resolvedErr = if (status == BotTaskStatus.FAILED || rawErrAr != null || errCode != null || rawErrMsg != null) {
        BotArabicErrors.resolve(
            code = errCode,
            rawMessage = rawErrMsg,
            serverErrorAr = rawErrAr,
            serverHintAr = rawHintAr,
        )
    } else null

    val rawKind = json.str("subagentKind", "subagent_kind", "role")
        .ifBlank { json.str("kind", "type") }
        .ifBlank { "bot" }
    val parentTaskId = json.str("parentTaskId", "parent_task_id", "managerTaskId", "manager_task_id")
        .ifBlank { null }
    val statusLineAr = sanitizeBotCopy(
        json.str("statusLineAr", "status_line_ar", "statusLine", "status_line", "arabicStatus", "statusAr"),
    )
    val statusLineEn = sanitizeBotCopy(json.str("statusLineEn", "status_line_en"))
    val budgetObj = json.optJSONObject("budget")
    val stepsCompleted = json.numInt("stepsCompleted", "steps_completed", "stepCount")
        ?: budgetObj?.numInt("usedSteps", "stepsUsed", "completedSteps")
    val maxSteps = json.numInt("maxSteps", "max_steps")
        ?: budgetObj?.numInt("maxSteps", "stepLimit")
    val budgetExceeded = json.optBoolean("budgetExceeded", false) ||
        json.optBoolean("budget_exceeded", false) ||
        json.optBoolean("partialResult", false) ||
        json.optBoolean("partial_result", false) ||
        json.optBoolean("partial", false) ||
        (budgetObj?.optBoolean("exceeded", false) == true)
    val summaryAr = sanitizeBotCopy(
        json.str("summaryAr", "summary_ar", "summary", "resultSummary", "partialSummary"),
    )
    val isSubagent = json.optBoolean("isSubagent", false) ||
        json.optBoolean("is_subagent", false) ||
        parentTaskId != null ||
        json.str("subagentKind", "subagent_kind").isNotBlank() ||
        rawKind.lowercase() in BOT_SUBAGENT_WIRE_KINDS
    val hasTranscript = json.optBoolean("hasTranscript", json.optBoolean("has_transcript", false)) ||
        (json.numInt("transcriptCount", "transcript_count") ?: 0) > 0 ||
        isSubagent

    return UnifiedTaskParse(
        BotUnifiedTask(
        id = id,
        uid = json.str("uid", "ownerId", "userId"),
        botId = json.str("botId", "bot_id"),
        kind = rawKind,
        title = sanitizeBotCopy(json.str("title", "brief", "goal", "name", "prompt")),
        status = status,
        progress = progress,
        currentStep = sanitizeBotCopy(json.str("currentStep", "current_step", "stepTitle", "stepLabel", "activeStep"))
            .ifBlank { statusLineAr },
        currentTool = json.str("currentTool", "current_tool", "activeTool", "toolName"),
        steps = steps,
        errorCode = resolvedErr?.code,
        errorAr = resolvedErr?.messageAr,
        nextStepAr = resolvedErr?.nextStepAr,
        errorEn = resolvedErr?.messageEn,
        nextStepEn = resolvedErr?.nextStepEn,
        resumeToken = json.str("resumeToken", "resume_token").ifBlank { null },
        approvalReasonAr = sanitizeBotCopy(json.str("approvalReasonAr", "approval_reason_ar")).ifBlank { null },
        createdAt = json.numLong("createdAt", "created_at", "startedAt", "started_at") ?: 0L,
        updatedAt = json.numLong("updatedAt", "updated_at") ?: 0L,
        source = json.str("source").ifBlank { "bot_tasks" },
        parentTaskId = parentTaskId,
        statusLineAr = statusLineAr,
        statusLineEn = statusLineEn,
        isSubagent = isSubagent,
        budgetExceeded = budgetExceeded,
        stepsCompleted = stepsCompleted,
        maxSteps = maxSteps,
        summaryAr = summaryAr,
        hasTranscript = hasTranscript,
        todos = parseBotTodoList(json),
        ),
        hasStatus = hasStatus,
    )
}

internal val BOT_SUBAGENT_WIRE_KINDS = setOf(
    "subagent",
    "executor",
    "computeruse",
    "computer_use",
    "computer-use",
    "knowledge",
    "research",
    "deep_research",
    "deep-research",
    "build",
    "builder",
    "studio",
    "critic",
)

/** Parses one SSE frame into a typed [BotEvent], or returns `null` for `[DONE]` / unparseable frames. */
fun parseBotEvent(frame: BotSseFrame): BotEvent? {
    val trimmed = frame.data.trim()
    if (trimmed.isEmpty() || trimmed == "[DONE]") return null
    val json = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null

    // Generic SSE dispatch names carry no event semantics — fall through to the JSON payload type.
    val wireType = frame.event?.takeIf {
        it.isNotBlank() && !it.equals("message", ignoreCase = true) && !it.equals("ping", ignoreCase = true)
    } ?: json.str("type", "event", "kind")
    val type = BotEventType.fromWire(wireType)
    val eventId = frame.id?.takeIf { it.isNotBlank() }
        ?: json.str("eventId", "event_id", "seq").ifBlank {
            // Only fall back to json.id when it isn't a task payload's own id
            if (type != BotEventType.TASK_UPDATE) json.str("id").ifBlank { null } else null
        }
    val botId = json.str("botId", "bot_id").ifBlank { null }
    val taskId = json.str("taskId", "task_id").ifBlank {
        json.optJSONObject("task")?.str("id", "taskId", "task_id")?.ifBlank { null }
    }
    val ts = json.numLong("timestamp", "ts", "at", "timestampMs")

    return when (type) {
        BotEventType.STEP_START -> BotEvent.StepStart(
            eventId = eventId,
            botId = botId,
            taskId = taskId,
            timestampMs = ts,
            stepId = json.str("stepId", "step_id", "id").ifBlank { "step" },
            title = sanitizeBotCopy(json.str("title", "label", "name", "step")),
            index = json.numInt("index", "stepIndex"),
            total = json.numInt("total", "totalSteps"),
        )

        BotEventType.STEP_END -> BotEvent.StepEnd(
            eventId = eventId,
            botId = botId,
            taskId = taskId,
            timestampMs = ts,
            stepId = json.str("stepId", "step_id", "id").ifBlank { "step" },
            title = sanitizeBotCopy(json.str("title", "label", "name", "step")),
            ok = json.optBoolean("ok", !json.optBoolean("failed", false)),
            summary = sanitizeBotCopy(json.str("summary", "message", "output")),
        )

        BotEventType.TOOL_CALL -> BotEvent.ToolCall(
            eventId = eventId,
            botId = botId,
            taskId = taskId,
            timestampMs = ts,
            callId = json.str("callId", "call_id", "id").ifBlank { "call" },
            toolName = json.str("toolName", "tool", "name"),
            kind = json.str("toolKind", "kind"),
            intent = sanitizeBotCopy(json.str("intent", "label", "summary")),
        )

        BotEventType.TOOL_RESULT -> {
            val ok = json.optBoolean("ok", json.str("error", "errorAr").isEmpty())
            val err = if (!ok) {
                BotArabicErrors.resolve(
                    code = json.str("errorCode", "code", "failureClass").ifBlank { null },
                    rawMessage = json.str("error", "message").ifBlank { null },
                    serverErrorAr = json.str("errorAr", "messageAr").ifBlank { null },
                    serverHintAr = json.str("nextStepAr", "hintAr").ifBlank { null },
                )
            } else null
            BotEvent.ToolResult(
                eventId = eventId,
                botId = botId,
                taskId = taskId,
                timestampMs = ts,
                callId = json.str("callId", "call_id", "id").ifBlank { "call" },
                toolName = json.str("toolName", "tool", "name"),
                ok = ok,
                summary = sanitizeBotCopy(json.str("summary", "output", "message")),
                error = err,
            )
        }

        BotEventType.APPROVAL_NEEDED -> {
            val approvalObj = json.optJSONObject("approval") ?: json.optJSONObject("data") ?: json
            val parsedApproval = parseBotApprovalRequest(approvalObj, fallbackBotId = botId, fallbackTaskId = taskId)
            BotEvent.ApprovalNeeded(
                eventId = eventId,
                botId = botId,
                taskId = taskId,
                timestampMs = ts,
                approvalId = json.str("approvalId", "approval_id", "id").ifBlank { parsedApproval?.id.orEmpty() },
                toolName = json.str("toolName", "tool", "action").ifBlank { parsedApproval?.toolName.orEmpty() },
                action = sanitizeBotCopy(json.str("action", "intent", "summary")).ifBlank { parsedApproval?.summary(en = false).orEmpty() },
                reasonAr = sanitizeBotCopy(json.str("reasonAr", "messageAr", "reason", "intent"))
                    .ifBlank { parsedApproval?.reason(en = false).orEmpty() }
                    .ifBlank { "يحتاج المساعد لموافقتك قبل متابعة هذه الخطوة." },
                approval = parsedApproval,
            )
        }

        BotEventType.FORM_NEEDED -> {
            val formObj = json.optJSONObject("form") ?: json.optJSONObject("data") ?: json
            val parsed = parseBotSecureFormRequest(formObj, fallbackBotId = botId, fallbackTaskId = taskId)
                ?: return null
            BotEvent.FormNeeded(
                eventId = eventId,
                botId = botId ?: parsed.botId.ifBlank { null },
                taskId = taskId ?: parsed.taskId.ifBlank { null },
                timestampMs = ts,
                form = parsed,
            )
        }

        BotEventType.TASK_UPDATE -> {
            val dataObj = json.optJSONObject("data")
            val taskJson = json.optJSONObject("task") ?: dataObj?.optJSONObject("task") ?: json
            val directTodos = parseBotTodoList(json).ifEmpty { dataObj?.let { parseBotTodoList(it) }.orEmpty() }
            val detailed = parseBotUnifiedTaskDetailed(taskJson)
            val parsed = detailed.task
            if (parsed != null) {
                val withTodos = if (parsed.todos.isNotEmpty() || directTodos.isEmpty()) parsed else parsed.copy(todos = directTodos)
                BotEvent.TaskUpdate(
                    eventId = eventId,
                    botId = botId ?: withTodos.botId.ifBlank { null },
                    taskId = taskId ?: withTodos.id,
                    timestampMs = ts,
                    task = withTodos,
                    hasStatus = detailed.hasStatus,
                )
            } else if (directTodos.isNotEmpty()) {
                // `task.update` event carrying only conversation todos (per P04-08 / bot-s06).
                val isSingleUpdate = json.optJSONObject("todo") != null || dataObj?.optJSONObject("todo") != null
                BotEvent.TodoUpdate(
                    eventId = eventId,
                    botId = botId,
                    taskId = taskId,
                    timestampMs = ts,
                    conversationId = json.str("conversationId", "conversation_id", "chatId")
                        .ifBlank { dataObj?.str("conversationId", "conversation_id", "chatId").orEmpty() }
                        .ifBlank { null },
                    todos = directTodos,
                    replace = !isSingleUpdate && json.optBoolean("replace", true),
                )
            } else {
                return null
            }
        }

        BotEventType.TODO_UPDATE -> {
            val dataObj = json.optJSONObject("data")
            val todos = parseBotTodoList(json).ifEmpty { dataObj?.let { parseBotTodoList(it) }.orEmpty() }
            val isSingleUpdate = (json.optJSONObject("todo") != null || dataObj?.optJSONObject("todo") != null) &&
                json.optJSONArray("todos") == null && dataObj?.optJSONArray("todos") == null
            BotEvent.TodoUpdate(
                eventId = eventId,
                botId = botId,
                taskId = taskId,
                timestampMs = ts,
                conversationId = json.str("conversationId", "conversation_id", "chatId")
                    .ifBlank { dataObj?.str("conversationId", "conversation_id", "chatId").orEmpty() }
                    .ifBlank { null },
                todos = todos,
                replace = !isSingleUpdate && json.optBoolean("replace", true),
            )
        }

        BotEventType.MEMORY_SUGGESTION -> {
            val dataObj = json.optJSONObject("data")
            val sugs = parseBotMemorySuggestionList(json).ifEmpty { dataObj?.let { parseBotMemorySuggestionList(it) }.orEmpty() }
            BotEvent.MemorySuggestionEvent(
                eventId = eventId,
                botId = botId,
                taskId = taskId,
                timestampMs = ts,
                conversationId = json.str("conversationId", "conversation_id", "chatId")
                    .ifBlank { dataObj?.str("conversationId", "conversation_id", "chatId").orEmpty() }
                    .ifBlank { null },
                suggestions = sugs,
            )
        }

        BotEventType.PAGE_UPDATED -> {
            val dataObj = json.optJSONObject("data")
            val pageDoc = parseBotPageDocument(json) ?: dataObj?.let { parseBotPageDocument(it) } ?: return null
            BotEvent.PageUpdated(
                eventId = eventId,
                botId = botId ?: pageDoc.botId.ifBlank { null },
                taskId = taskId,
                timestampMs = ts,
                page = pageDoc,
            )
        }

        BotEventType.ARTIFACT_READY -> {
            val dataObj = json.optJSONObject("data")
            val artDoc = parseBotArtifactDocument(json) ?: dataObj?.let { parseBotArtifactDocument(it) } ?: return null
            BotEvent.ArtifactReady(
                eventId = eventId,
                botId = botId ?: artDoc.botId.ifBlank { null },
                taskId = taskId,
                timestampMs = ts,
                artifact = artDoc,
            )
        }

        BotEventType.TEXT_DELTA -> BotEvent.TextDelta(
            eventId = eventId,
            botId = botId,
            taskId = taskId,
            timestampMs = ts,
            // Raw chunk: never trim/collapse per-delta (it eats inter-chunk spaces and splits
            // vendor names across chunks). Scrub once via assembleBotStreamText() at display time.
            delta = json.rawStr("delta", "text", "content"),
            replace = json.optBoolean("replace", false),
        )

        BotEventType.ERROR -> {
            val errObj = json.optJSONObject("error")
            val resolved = BotArabicErrors.resolve(
                code = json.str("code", "errorCode", "failureClass").ifBlank { errObj?.str("code").orEmpty() }.ifBlank { null },
                rawMessage = (errObj?.str("message") ?: json.str("message", "error")).ifBlank { null },
                serverErrorAr = json.str("errorAr", "messageAr", "userMessage").ifBlank { errObj?.str("messageAr", "errorAr").orEmpty() }.ifBlank { null },
                serverHintAr = json.str("nextStepAr", "hintAr").ifBlank { errObj?.str("nextStepAr", "hintAr").orEmpty() }.ifBlank { null },
            )
            BotEvent.ErrorEvent(
                eventId = eventId,
                botId = botId,
                taskId = taskId,
                timestampMs = ts,
                error = resolved,
            )
        }

        BotEventType.UNKNOWN -> BotEvent.Unknown(
            eventId = eventId,
            botId = botId,
            taskId = taskId,
            timestampMs = ts,
            wireType = wireType,
            rawJson = trimmed,
        )
    }
}

/** Friendly Arabic/English label for internal bot tool names. */
fun localizeBotToolName(toolName: String, en: Boolean = !Lang.rtl): String {
    val clean = toolName.trim().lowercase()
    if (clean.isEmpty()) return ""
    return when (clean) {
        "shell", "exec", "run_command" -> Loc.pick("الطرفية", "Terminal", en)
        "files", "read_file", "write_file", "list_files" -> Loc.pick("الملفات", "Files", en)
        "browser", "browse", "open_url", "click", "type", "capture_screen" -> Loc.pick("المتصفح", "Browser", en)
        "web_search", "search", "deep_research" -> Loc.pick("بحث الويب", "Web search", en)
        "memory_save", "save_memory", "memory_recall" -> Loc.pick("الذاكرة", "Memory", en)
        "find_skill", "read_skill" -> Loc.pick("المهارات", "Skills", en)
        "schedule_routine" -> Loc.pick("روتين مجدول", "Routine", en)
        "handoff", "subagent" -> Loc.pick("مساعد فرعي", "Sub-assistant", en)
        "save_page", "page_write", "page_edit" -> Loc.pick("صفحات ناجي", "Pages", en)
        "artifact_write", "create_artifact", "compose_artifact" -> Loc.pick("مخرج تفاعلي", "Artifact", en)
        "todo_write", "todo_update" -> Loc.pick("قائمة المهام", "Task list", en)
        "studio_image", "generate_image", "image" -> Loc.pick("توليد صور", "Image generation", en)
        "studio_video", "generate_video", "video" -> Loc.pick("توليد فيديو", "Video generation", en)
        "studio_brand", "brand" -> Loc.pick("الهوية والبراند", "Brand identity", en)
        "studio_voice", "speech" -> Loc.pick("توليد صوت", "Audio generation", en)
        "studio_build", "build_publish", "build_unpublish" -> Loc.pick("ناجي بيلد", "Naje Build", en)
        "mail.send_message" -> Loc.pick("إرسال بريد", "Send email", en)
        "cloud_browser_signup" -> Loc.pick("تسجيل في موقع", "Site sign-up", en)
        "vault_fill" -> Loc.pick("الخزنة", "Vault", en)
        "python", "run_sandbox_code" -> Loc.pick("تشغيل كود", "Run code", en)
        else -> when {
            clean.startsWith("mail.") -> Loc.pick("البريد", "Email", en)
            clean.startsWith("calendar.") -> Loc.pick("التقويم", "Calendar", en)
            clean.startsWith("docs.") -> Loc.pick("المستندات", "Documents", en)
            clean.startsWith("sheets.") -> Loc.pick("الجداول", "Sheets", en)
            clean.startsWith("slides.") -> Loc.pick("العروض", "Slides", en)
            clean.startsWith("tasks.") -> Loc.pick("المهام", "Tasks", en)
            clean.startsWith("drive") -> Loc.pick("درايف", "Drive", en)
            clean.startsWith("github") -> Loc.pick("GitHub", "GitHub", en)
            clean.startsWith("slack") -> Loc.pick("Slack", "Slack", en)
            clean.startsWith("notion") -> Loc.pick("Notion", "Notion", en)
            clean.startsWith("contacts.") -> Loc.pick("جهات الاتصال", "Contacts", en)
            // Never leak a raw tool id («request approval») to the user.
            else -> Loc.pick("إجراء", "Action", en)
        }
    }
}

/** Pure reducer that folds a [BotEvent] into the current map of tasks by taskId. */
fun reduceBotEvent(
    current: Map<String, BotUnifiedTask>,
    event: BotEvent,
): Map<String, BotUnifiedTask> {
    if (event is BotEvent.TaskUpdate) {
        val prev = current[event.task.id]
        // A partial update carries only the fields the server sent: never let absent fields
        // clobber live state (RUNNING must not fall back to QUEUED, resumeToken must survive).
        val mergedStatus = if (event.hasStatus) event.task.status else prev?.status ?: event.task.status
        val mergedSteps = if (event.task.steps.isNotEmpty()) event.task.steps else prev?.steps.orEmpty()
        val failed = mergedStatus == BotTaskStatus.FAILED
        val merged = event.task.copy(
            status = mergedStatus,
            progress = maxOf(event.task.progress, prev?.progress ?: 0),
            title = event.task.title.ifBlank { prev?.title.orEmpty() },
            currentStep = event.task.currentStep.ifBlank { prev?.currentStep.orEmpty() },
            currentTool = event.task.currentTool.ifBlank { if (mergedStatus == BotTaskStatus.RUNNING) prev?.currentTool.orEmpty() else "" },
            steps = mergedSteps,
            parentTaskId = event.task.parentTaskId ?: prev?.parentTaskId,
            statusLineAr = event.task.statusLineAr.ifBlank { prev?.statusLineAr.orEmpty() },
            statusLineEn = event.task.statusLineEn.ifBlank { prev?.statusLineEn.orEmpty() },
            isSubagent = event.task.isSubagent || (prev?.isSubagent == true),
            budgetExceeded = event.task.budgetExceeded || (prev?.budgetExceeded == true),
            stepsCompleted = event.task.stepsCompleted ?: prev?.stepsCompleted,
            maxSteps = event.task.maxSteps ?: prev?.maxSteps,
            summaryAr = event.task.summaryAr.ifBlank { prev?.summaryAr.orEmpty() },
            hasTranscript = event.task.hasTranscript || (prev?.hasTranscript == true),
            todos = if (event.task.todos.isNotEmpty()) event.task.todos else prev?.todos.orEmpty(),
            resumeToken = event.task.resumeToken ?: prev?.resumeToken,
            approvalReasonAr = event.task.approvalReasonAr
                ?: prev?.approvalReasonAr.takeIf { mergedStatus == BotTaskStatus.WAITING_APPROVAL },
            errorCode = event.task.errorCode ?: prev?.errorCode.takeIf { failed },
            errorAr = event.task.errorAr ?: prev?.errorAr.takeIf { failed },
            nextStepAr = event.task.nextStepAr ?: prev?.nextStepAr.takeIf { failed },
            errorEn = event.task.errorEn ?: prev?.errorEn.takeIf { failed },
            nextStepEn = event.task.nextStepEn ?: prev?.nextStepEn.takeIf { failed },
            createdAt = event.task.createdAt.takeIf { it > 0 } ?: prev?.createdAt ?: 0L,
            updatedAt = event.task.updatedAt.takeIf { it > 0 } ?: prev?.updatedAt ?: 0L,
        )
        return current + (merged.id to merged)
    }

    val tid = event.taskId?.takeIf { it.isNotBlank() } ?: return current
    val existing = current[tid] ?: BotUnifiedTask(
        id = tid,
        botId = event.botId.orEmpty(),
        status = BotTaskStatus.RUNNING,
        updatedAt = event.timestampMs ?: System.currentTimeMillis(),
    )

    val updated = when (event) {
        is BotEvent.StepStart -> {
            val stepTitle = event.title.ifBlank { existing.currentStep }
            val pct = if (event.index != null && event.total != null && event.total > 0) {
                (((event.index).coerceAtLeast(0).toFloat() / event.total.toFloat()) * 100f).toInt().coerceIn(5, 95)
            } else existing.progress
            val step = BotTaskStepProgress(id = event.stepId, title = stepTitle, status = "running")
            val nextSteps = existing.steps.filterNot { it.id == event.stepId } + step
            existing.copy(
                status = BotTaskStatus.RUNNING,
                currentStep = stepTitle,
                progress = maxOf(existing.progress, pct),
                steps = nextSteps.takeLast(8),
                errorCode = null,
                errorAr = null,
                nextStepAr = null,
                updatedAt = event.timestampMs ?: System.currentTimeMillis(),
            )
        }

        is BotEvent.StepEnd -> {
            val nextSteps = existing.steps.map { s ->
                if (s.id == event.stepId) s.copy(status = if (event.ok) "done" else "failed", detail = event.summary.ifBlank { s.detail })
                else s
            }
            existing.copy(
                steps = nextSteps,
                currentTool = "",
                updatedAt = event.timestampMs ?: System.currentTimeMillis(),
            )
        }

        is BotEvent.ToolCall -> {
            val label = event.intent.ifBlank { localizeBotToolName(event.toolName, en = false) }
            val step = BotTaskStepProgress(id = event.callId, title = label, toolName = event.toolName, status = "running")
            val nextSteps = existing.steps.filterNot { it.id == event.callId } + step
            existing.copy(
                status = BotTaskStatus.RUNNING,
                currentTool = event.toolName,
                currentStep = event.intent.ifBlank { existing.currentStep },
                steps = nextSteps.takeLast(8),
                updatedAt = event.timestampMs ?: System.currentTimeMillis(),
            )
        }

        is BotEvent.ToolResult -> {
            val nextSteps = existing.steps.map { s ->
                if (s.id == event.callId) s.copy(status = if (event.ok) "done" else "failed", detail = event.summary.ifBlank { event.error?.messageAr ?: s.detail })
                else s
            }
            existing.copy(
                currentTool = if (existing.currentTool == event.toolName) "" else existing.currentTool,
                steps = nextSteps,
                errorCode = event.error?.code ?: existing.errorCode,
                errorAr = event.error?.messageAr ?: existing.errorAr,
                nextStepAr = event.error?.nextStepAr ?: existing.nextStepAr,
                errorEn = event.error?.messageEn ?: existing.errorEn,
                nextStepEn = event.error?.nextStepEn ?: existing.nextStepEn,
                updatedAt = event.timestampMs ?: System.currentTimeMillis(),
            )
        }

        is BotEvent.ApprovalNeeded -> existing.copy(
            status = BotTaskStatus.WAITING_APPROVAL,
            currentTool = event.toolName.ifBlank { existing.currentTool },
            approvalReasonAr = event.reasonAr,
            updatedAt = event.timestampMs ?: System.currentTimeMillis(),
        )

        is BotEvent.FormNeeded -> existing.copy(
            status = BotTaskStatus.WAITING_APPROVAL,
            approvalReasonAr = event.form.reason(en = false)
                .ifBlank { "يحتاج المساعد لإدخال بيانات سرّية عبر النموذج الآمن." },
            updatedAt = event.timestampMs ?: System.currentTimeMillis(),
        )

        is BotEvent.ErrorEvent -> existing.copy(
            status = BotTaskStatus.FAILED,
            currentTool = "",
            errorCode = event.error.code,
            errorAr = event.error.messageAr,
            nextStepAr = event.error.nextStepAr,
            errorEn = event.error.messageEn,
            nextStepEn = event.error.nextStepEn,
            updatedAt = event.timestampMs ?: System.currentTimeMillis(),
        )

        is BotEvent.TextDelta, is BotEvent.Unknown, is BotEvent.TaskUpdate, is BotEvent.TodoUpdate, is BotEvent.MemorySuggestionEvent, is BotEvent.PageUpdated, is BotEvent.ArtifactReady -> existing
    }
    return current + (tid to updated)
}
