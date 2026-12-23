package com.qelva.naje

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Glass-styled, Arabic-first RTL task cards and experimental Naje Bot sheet (P01-03, P01-04, P01-09).
 * - Shows live step/tool progress, friendly Arabic errors + next-step hints, and cancel/resume actions.
 * - Shows an explicit Arabic «قريباً» state whenever server bot endpoints are not deployed yet.
 * - Never displays model or vendor names.
 */

private fun bt(ar: String, en: String): String = Loc.pick(ar, en)

/**
 * The actionable approval for an `ApprovalNeeded` stream event, or null when the event
 * carries no usable server id. Never fabricate an `apr_<millis>` id: deciding on one
 * always 404s, leaves the real approval pending, and collides on `key()` within one ms.
 */
internal fun actionableApproval(event: BotEvent.ApprovalNeeded): BotApprovalRequest? =
    event.approval ?: event.approvalId.takeIf { it.isNotBlank() }?.let {
        BotApprovalRequest(
            id = it,
            botId = event.botId.orEmpty(),
            taskId = event.taskId.orEmpty(),
            toolName = event.toolName,
            summaryAr = event.action.ifBlank { event.reasonAr },
            reasonAr = event.reasonAr,
        )
    }

/**
 * A single-task action (cancel/resume/approve/deny) that hits an undeployed endpoint
 * must surface a local banner — never flip the screen-wide comingSoon flag, which would
 * hide every live task behind the «قريباً» card.
 */
internal fun comingSoonBanner(r: BotApiResult.ComingSoon): BotArabicError = BotArabicError(
    code = "endpoint_missing",
    messageAr = r.messageAr.ifBlank { "هذه الميزة قريباً على حسابك." },
    nextStepAr = "رح تتفعّل تلقائياً فور جاهزيتها على الخادم.",
    messageEn = r.messageEn.ifBlank { Loc.en("This feature is coming soon.") },
    nextStepEn = "It will activate automatically once available.",
    retryable = false,
)

@Composable
fun BotTaskCard(
    task: BotUnifiedTask,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    onCancel: (() -> Unit)? = null,
    onResume: (() -> Unit)? = null,
) {
    val en = !Lang.rtl
    val statusColor = when (task.status) {
        BotTaskStatus.RUNNING -> W.live
        BotTaskStatus.WAITING_APPROVAL -> W.amber
        BotTaskStatus.SUCCEEDED -> W.emerald
        BotTaskStatus.FAILED -> W.rose
        BotTaskStatus.QUEUED, BotTaskStatus.CANCELLED -> W.muted
    }

    val pulseAlpha = if (task.status == BotTaskStatus.RUNNING) {
        val inf = rememberInfiniteTransition(label = "botTaskPulse")
        inf.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "botTaskDotAlpha",
        ).value
    } else 1f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 8.dp)
            .animateContentSize()
            .padding(14.dp),
    ) {
        // ── Header: status indicator + task title + status pill ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(statusColor),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sanitizeBotCopy(task.displayTitle(en)),
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (task.progress in 1..99 && task.status.isActive) {
                    Text(
                        text = bt("التقدم ${task.progress}%", "Progress ${task.progress}%"),
                        color = W.muted,
                        fontSize = 11.sp,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(statusColor.copy(alpha = if (IsDark) 0.18f else 0.11f))
                    .border(1.dp, statusColor.copy(alpha = 0.32f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = Loc.pick(task.status.labelAr(), task.status.labelEn()),
                    color = statusColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }

        // ── Progress bar while active ──
        if (task.status.isActive) {
            Spacer(Modifier.height(10.dp))
            if (task.progress > 0) {
                val animProgress by animateFloatAsState(
                    targetValue = (task.progress / 100f).coerceIn(0f, 1f),
                    animationSpec = tween(260),
                    label = "botTaskProgress",
                )
                LinearProgressIndicator(
                    progress = { animProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = statusColor,
                    trackColor = W.zinc100,
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = statusColor,
                    trackColor = W.zinc100,
                )
            }
        }

        // ── Step & Tool progress well ──
        val hasStepInfo = task.currentStep.isNotBlank() || task.currentTool.isNotBlank() || task.steps.isNotEmpty()
        if (hasStepInfo) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .najeGlass(radius = 12.dp, lift = 0.dp, variant = NajeGlassVariant.WELL)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (task.currentTool.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Build,
                            contentDescription = null,
                            tint = W.muted,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = bt("الأداة: ", "Tool: ") + localizeBotToolName(task.currentTool, en),
                            color = Ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (task.currentStep.isNotBlank()) {
                    Text(
                        text = sanitizeBotCopy(task.currentStep),
                        color = if (task.currentTool.isNotBlank()) W.muted else Ink,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val visibleSteps = task.steps.takeLast(4)
                if (visibleSteps.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        visibleSteps.forEach { step ->
                            BotStepProgressRow(step = step, en = en)
                        }
                    }
                }
            }
        }

        // ── Approval banner when waiting for user confirmation ──
        if (task.status == BotTaskStatus.WAITING_APPROVAL) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(W.amber.copy(alpha = if (IsDark) 0.16f else 0.10f))
                    .border(1.dp, W.amber.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = W.amber700,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = sanitizeBotCopy(task.approvalReasonAr).takeIf { it.isNotBlank() }
                        ?: bt("المهمة بانتظار موافقتك قبل المتابعة.", "This task needs your approval before continuing."),
                    color = Ink,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }

        // ── Friendly Arabic error block (P01-09) ──
        val errorMessage = sanitizeBotCopy(Loc.pickOrNull(task.errorAr, task.errorEn ?: task.errorAr))
        val nextStepHint = sanitizeBotCopy(Loc.pickOrNull(task.nextStepAr, task.nextStepEn ?: task.nextStepAr))
        if (task.status == BotTaskStatus.FAILED || errorMessage.isNotBlank()) {
            val resolvedFallback = BotArabicErrors.resolve(code = task.errorCode)
            val shownError = errorMessage.ifBlank { resolvedFallback.message(en) }
            val shownHint = nextStepHint.ifBlank { resolvedFallback.nextStep(en) }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(W.rose.copy(alpha = if (IsDark) 0.15f else 0.08f))
                    .border(1.dp, W.rose.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = W.rose,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = shownError,
                        color = Ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 19.sp,
                    )
                    if (shownHint.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = shownHint,
                            color = W.muted,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            }
        }

        // ── Cancel / Resume action row ──
        val showCancel = task.canCancel && onCancel != null
        val showResume = task.canResume && onResume != null
        if (showCancel || showResume) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showResume) {
                    BotActionPill(
                        label = if (busy) "…" else bt("استئناف", "Resume"),
                        icon = Icons.Outlined.PlayArrow,
                        primary = true,
                        danger = false,
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        onClick = onResume!!,
                    )
                }
                if (showCancel) {
                    BotActionPill(
                        label = if (busy) "…" else bt("إيقاف", "Cancel"),
                        icon = Icons.Outlined.StopCircle,
                        primary = false,
                        danger = true,
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        onClick = onCancel!!,
                    )
                }
            }
        }
    }
}

@Composable
private fun BotStepProgressRow(step: BotTaskStepProgress, en: Boolean) {
    val (icon, tint) = when (step.status.lowercase()) {
        "done", "completed", "succeeded" -> Icons.Outlined.CheckCircle to W.emerald
        "failed", "error" -> Icons.Outlined.Cancel to W.rose
        "waiting", "approval" -> Icons.Outlined.PauseCircle to W.amber
        else -> Icons.Outlined.Sync to W.live
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = sanitizeBotCopy(step.title.ifBlank { step.toolName?.let { localizeBotToolName(it, en) }.orEmpty() }),
            color = Ink,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        step.toolName?.takeIf { it.isNotBlank() }?.let { tool ->
            Spacer(Modifier.width(6.dp))
            Text(
                text = localizeBotToolName(tool, en),
                color = W.muted,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BotActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    primary: Boolean,
    danger: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = when {
        primary -> W.ink
        danger -> W.rose.copy(alpha = if (IsDark) 0.16f else 0.10f)
        else -> W.zinc100
    }
    val fg = when {
        primary -> W.inverse
        danger -> W.rose
        else -> Ink
    }
    val borderColor = when {
        primary -> Color.Transparent
        danger -> W.rose.copy(alpha = 0.35f)
        else -> W.line
    }
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/** Graceful Arabic «قريباً» glass card shown whenever a bot endpoint is not yet live on the server. */
@Composable
fun BotComingSoonCard(
    modifier: Modifier = Modifier,
    messageAr: String? = null,
    messageEn: String? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 8.dp)
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(W.zinc100),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = bt("قريباً", "Coming soon"),
            color = Ink,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (!Lang.rtl) {
                sanitizeBotCopy(messageEn).ifBlank { Loc.en("Your Assistant live tasks are rolling out gradually and will appear here soon.") }
            } else {
                sanitizeBotCopy(messageAr).ifBlank { "مهام مساعدك المباشرة قريباً، ورح تتفعّل على حسابك فور جاهزيتها." }
            },
            color = W.muted,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

/**
 * Experimental entry sheet opened from Settings → «ناجي بوت (تجريبي)».
 * Hidden unless the server reports at least one `NAJE_BOT_*` flag enabled for the user.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotBetaSheet(
    preview: Boolean = false,
    botId: String? = null,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var tasksById by remember { mutableStateOf<Map<String, BotUnifiedTask>>(emptyMap()) }
    var subagentsById by remember { mutableStateOf<Map<String, BotSubagentRun>>(emptyMap()) }
    var todos by remember { mutableStateOf(if (preview) sampleBotTodos() else emptyList()) }
    var streamSuggestions by remember { mutableStateOf<List<BotMemorySuggestion>>(emptyList()) }
    var activeSecureForms by remember { mutableStateOf<List<BotSecureFormRequest>>(emptyList()) }
    var activeApprovals by remember { mutableStateOf<List<BotApprovalRequest>>(emptyList()) }
    var busyApprovalIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var taskFilter by remember { mutableStateOf(BotTaskFilter.ALL) }
    var loading by remember { mutableStateOf(!preview) }
    var comingSoon by remember { mutableStateOf(false) }
    var comingSoonMsg by remember { mutableStateOf<Pair<String, String>?>(null) }
    var bannerError by remember { mutableStateOf<BotArabicError?>(null) }
    var streamState by remember { mutableStateOf(if (preview) "preview" else "connecting") }
    var busyTaskIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var computerControlsOpen by remember { mutableStateOf(false) }
    var memorySheetOpen by remember { mutableStateOf(false) }
    var tasksSheetOpen by remember { mutableStateOf(false) }
    var skillsSheetOpen by remember { mutableStateOf(false) }
    var routinesSheetOpen by remember { mutableStateOf(false) }
    var connectorsSheetOpen by remember { mutableStateOf(false) }
    var vaultSheetOpen by remember { mutableStateOf(false) }
    var approvalsSheetOpen by remember { mutableStateOf(false) }
    var channelsSheetTab by remember { mutableStateOf<BotChannelsTab?>(null) }
    var pagesSheetTab by remember { mutableStateOf<BotPagesLibraryTab?>(null) }
    var usageSheetOpen by remember { mutableStateOf(false) }
    var streamPages by remember { mutableStateOf<List<BotPageDocument>>(emptyList()) }
    var streamArtifacts by remember { mutableStateOf<List<BotArtifactDocument>>(emptyList()) }

    fun loadTasks() {
        if (preview) return
        scope.launch {
            loading = true
            bannerError = null
            try {
                when (val res = BotApi.listTasks(botId = botId)) {
                    is BotApiResult.Success -> {
                        comingSoon = false
                        // Merge, newest-wins: a full replace would wipe live SSE
                        // updates collected by the LaunchedEffect below.
                        tasksById = mergeBotTasksPreferNewer(tasksById, res.data)
                        val derivedSubs = res.data.mapNotNull { it.toSubagentRunOrNull() }
                        if (derivedSubs.isNotEmpty()) {
                            subagentsById = mergeSubagentRuns(subagentsById, derivedSubs)
                        }
                    }
                    is BotApiResult.ComingSoon -> {
                        comingSoon = true
                        comingSoonMsg = res.messageAr to res.messageEn
                    }
                    is BotApiResult.Error -> {
                        bannerError = res.error
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                bannerError = BotArabicErrors.resolve(code = null, rawMessage = e.message)
            }
            loading = false
        }
    }

    LaunchedEffect(botId, preview) {
        if (preview) return@LaunchedEffect
        loadTasks()
        if (BotFeatureFlags.todosEnabled) {
            launch {
                when (val res = BotApi.listTodos(botId = botId)) {
                    is BotApiResult.Success -> if (res.data.isNotEmpty() && todos.isEmpty()) todos = res.data
                    else -> Unit
                }
            }
        }
        try {
            BotApi.streamEvents(botId = botId)
                .catch { e ->
                    streamState = "offline"
                    if (bannerError == null) bannerError = BotArabicErrors.resolve(code = null, rawMessage = e.message)
                }
                .collect { sig ->
            when (sig) {
                is BotStreamSignal.Connected -> {
                    streamState = "connected"
                    bannerError = null
                }
                is BotStreamSignal.Event -> {
                    BotComputerUseFeed.ingestBotEvent(sig.event)
                    tasksById = reduceBotEvent(tasksById, sig.event)
                    subagentsById = reduceSubagentEvent(subagentsById, sig.event)
                    todos = reduceBotTodoEvent(todos, sig.event)
                    if (sig.event is BotEvent.MemorySuggestionEvent && sig.event.suggestions.isNotEmpty()) {
                        streamSuggestions = streamSuggestions + sig.event.suggestions
                    }
                    if (sig.event is BotEvent.FormNeeded) {
                        val incoming = sig.event.form
                        activeSecureForms = activeSecureForms.filterNot { it.formId == incoming.formId } + incoming
                    }
                    if (sig.event is BotEvent.ApprovalNeeded) {
                        val incoming = actionableApproval(sig.event) ?: return@collect
                        activeApprovals = upsertBotApproval(activeApprovals, incoming)
                        BotApprovalBadge.update(activeApprovals)
                    }
                    if (sig.event is BotEvent.PageUpdated) {
                        val incoming = sig.event.page
                        streamPages = listOf(incoming) + streamPages.filterNot { it.id == incoming.id }
                    }
                    if (sig.event is BotEvent.ArtifactReady) {
                        val incoming = sig.event.artifact
                        streamArtifacts = listOf(incoming) + streamArtifacts.filterNot { it.id == incoming.id }
                    }
                }
                is BotStreamSignal.Reconnecting -> {
                    streamState = "reconnecting"
                }
                is BotStreamSignal.ComingSoon -> {
                    streamState = "coming_soon"
                    if (tasksById.isEmpty()) {
                        comingSoon = true
                        comingSoonMsg = sig.messageAr to sig.messageEn
                    }
                }
                is BotStreamSignal.Closed -> {
                    streamState = "closed"
                }
                is BotStreamSignal.Failure -> {
                    streamState = "offline"
                    if (sig.terminal && tasksById.isEmpty()) bannerError = sig.error
                }
            }
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            streamState = "offline"
            if (bannerError == null) bannerError = BotArabicErrors.resolve(code = null, rawMessage = e.message)
        }
    }

    val sortedTasks = remember(tasksById, subagentsById) {
        val hideSubIds = if (BotFeatureFlags.subagentsEnabled) subagentsById.keys else emptySet()
        tasksById.values
            .filterNot { it.id in hideSubIds }
            .sortedWith(
                compareByDescending<BotUnifiedTask> { it.status.isActive }
                    .thenByDescending { maxOf(it.updatedAt, it.createdAt) },
            )
    }
    val taskCounts = remember(sortedTasks) { countBotTasksByFilter(sortedTasks) }
    val filteredTasks = remember(sortedTasks, taskFilter) { filterBotTasks(sortedTasks, taskFilter) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── Sheet header ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bt("مساعدك (تجريبي)", "Assistant (Beta)"),
                        color = Ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = bt("متابعة مهام المساعد وبث الأحداث المباشر", "Live assistant tasks & event stream"),
                        color = W.muted,
                        fontSize = 12.sp,
                    )
                }
                val (badgeLabel, badgeColor) = when (streamState) {
                    "connected" -> bt("متصل", "Live") to W.emerald
                    "reconnecting" -> bt("يعيد الاتصال…", "Reconnecting…") to W.amber
                    "coming_soon" -> bt("قريباً", "Soon") to W.muted
                    "preview" -> bt("معاينة", "Preview") to W.muted
                    else -> bt("جاري الاتصال…", "Connecting…") to W.muted
                }
                Text(
                    text = badgeLabel,
                    color = badgeColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(badgeColor.copy(alpha = if (IsDark) 0.18f else 0.10f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = { loadTasks() }, enabled = !loading && !preview) {
                    Icon(Icons.Outlined.Refresh, contentDescription = bt("تحديث", "Refresh"), tint = Ink)
                }
            }

            if (loading && sortedTasks.isEmpty() && !comingSoon) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = W.zinc100)
            }

            if (BotFeatureFlags.computerControlsEnabled) {
                BotComputerSummaryRow(
                    preview = preview,
                    onOpenControls = { computerControlsOpen = true },
                )
            }

            if (BotFeatureFlags.memoryEnabled || preview) {
                BotMemoryEntryBanner(onOpen = { memorySheetOpen = true })
                BotMemorySuggestionsHost(
                    streamSuggestions = streamSuggestions,
                    botId = botId,
                    preview = preview,
                )
            }

            if (BotFeatureFlags.skillsEnabled || preview) {
                BotSkillsEntryBanner(onOpen = { skillsSheetOpen = true })
            }

            if (BotFeatureFlags.routinesEnabled || preview) {
                BotRoutinesEntryBanner(onOpen = { routinesSheetOpen = true })
            }

            if (BotFeatureFlags.connectorsEnabled || preview) {
                BotConnectorsEntryBanner(onOpen = { connectorsSheetOpen = true }, preview = preview)
            }

            if (BotFeatureFlags.vaultEnabled || preview) {
                BotVaultEntryBanner(onOpen = { vaultSheetOpen = true })
                activeSecureForms.forEach { formReq ->
                    key(formReq.formId) {
                        BotSecureFormCard(
                            request = formReq,
                            preview = preview,
                            onSubmitted = { activeSecureForms = activeSecureForms.filterNot { it.formId == formReq.formId } },
                            onCancelled = { activeSecureForms = activeSecureForms.filterNot { it.formId == formReq.formId } },
                        )
                    }
                }
            }

            if (BotFeatureFlags.approvalsEnabled || preview) {
                BotApprovalsEntryBanner(onOpen = { approvalsSheetOpen = true }, preview = preview)
                activeApprovals.filter { it.status.isPending }.forEach { req ->
                    key(req.id) {
                        val isBusy = req.id in busyApprovalIds
                        BotApprovalCard(
                            approval = req,
                            busy = isBusy,
                            onApprove = { editedDraft ->
                                if (isBusy) return@BotApprovalCard
                                if (preview) {
                                    activeApprovals = upsertBotApproval(activeApprovals, req.copy(status = BotApprovalStatus.APPROVED, draft = editedDraft ?: req.draft))
                                    return@BotApprovalCard
                                }
                                busyApprovalIds = busyApprovalIds + req.id
                                scope.launch {
                                    when (val r = BotApi.decideApproval(req.id, BotApprovalDecision.APPROVE, editedDraft)) {
                                        is BotApiResult.Success -> {
                                            val updated = r.data ?: req.copy(status = BotApprovalStatus.APPROVED, draft = editedDraft ?: req.draft)
                                            activeApprovals = upsertBotApproval(activeApprovals, updated)
                                            BotApprovalBadge.update(activeApprovals)
                                        }
                                        is BotApiResult.ComingSoon -> bannerError = comingSoonBanner(r)
                                        is BotApiResult.Error -> bannerError = r.error
                                    }
                                    busyApprovalIds = busyApprovalIds - req.id
                                }
                            },
                            onDeny = {
                                if (isBusy) return@BotApprovalCard
                                if (preview) {
                                    activeApprovals = upsertBotApproval(activeApprovals, req.copy(status = BotApprovalStatus.DENIED))
                                    return@BotApprovalCard
                                }
                                busyApprovalIds = busyApprovalIds + req.id
                                scope.launch {
                                    when (val r = BotApi.decideApproval(req.id, BotApprovalDecision.DENY)) {
                                        is BotApiResult.Success -> {
                                            val updated = r.data ?: req.copy(status = BotApprovalStatus.DENIED)
                                            activeApprovals = upsertBotApproval(activeApprovals, updated)
                                            BotApprovalBadge.update(activeApprovals)
                                        }
                                        is BotApiResult.ComingSoon -> bannerError = comingSoonBanner(r)
                                        is BotApiResult.Error -> bannerError = r.error
                                    }
                                    busyApprovalIds = busyApprovalIds - req.id
                                }
                            },
                        )
                    }
                }
            }

            if (BotFeatureFlags.channelsHubEnabled || preview) {
                BotChannelsEntryBanner(onOpen = { channelsSheetTab = it }, preview = preview)
            }

            if (BotFeatureFlags.pagesHubEnabled || preview) {
                BotPagesEntryBanner(onOpen = { pagesSheetTab = it }, preview = preview)
                streamPages.take(3).forEach { pg ->
                    BotInlinePageCard(
                        title = pg.displayTitle(!Lang.rtl),
                        subtitle = pg.summarySnippet(!Lang.rtl),
                        shared = pg.share.shared,
                        onOpen = { Viewer.openPage(pageId = pg.id, initial = pg, preview = preview) },
                    )
                }
                streamArtifacts.take(3).forEach { art ->
                    BotInlineArtifactCard(
                        artifact = art,
                        onOpen = { Viewer.openArtifact(artifactId = art.id, initial = art, preview = preview) },
                    )
                }
            }

            if (BotFeatureFlags.billingHubEnabled || preview) {
                BotUsageEntryBanner(onOpen = { usageSheetOpen = true })
            }

            if ((BotFeatureFlags.todosEnabled || preview) && todos.isNotEmpty()) {
                BotTodosPanel(todos = todos)
            }

            if (BotFeatureFlags.subagentsEnabled || preview) {
                BotSubagentsPanel(
                    streamSubagents = subagentsById,
                    preview = preview,
                    botId = botId,
                    onSubagentUpdated = { updated ->
                        subagentsById = subagentsById + (updated.id to updated)
                    },
                    onError = { err -> bannerError = err },
                )
            }

            if ((BotFeatureFlags.tasksScreenEnabled || preview) && !comingSoon) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BotTaskFilter.entries.forEach { f ->
                            BotFilterPill(
                                label = "${f.label(!Lang.rtl)} (${taskCounts[f] ?: 0})",
                                selected = taskFilter == f,
                                accent = f.accentColor(),
                                onClick = { taskFilter = f },
                            )
                        }
                    }
                    TextButton(
                        onClick = { tasksSheetOpen = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(bt("الكل", "Full view"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            bannerError?.let { err ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(W.rose.copy(alpha = if (IsDark) 0.15f else 0.08f))
                        .border(1.dp, W.rose.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = W.rose, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(err.message(!Lang.rtl), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(err.nextStep(!Lang.rtl), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }

            when {
                comingSoon -> {
                    BotComingSoonCard(
                        messageAr = comingSoonMsg?.first,
                        messageEn = comingSoonMsg?.second,
                    )
                }
                !loading && filteredTasks.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .najeGlass(radius = 18.dp, lift = 6.dp)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Outlined.TaskAlt, contentDescription = null, tint = W.muted, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (sortedTasks.isEmpty()) bt("لا توجد مهام حالياً", "No tasks yet")
                            else bt("لا توجد مهام في هذا الفلتر", "No tasks match this filter"),
                            color = Ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = bt("أي مهمة يبدأها مساعدك بتظهر هنا لحظة بلحظة.", "Any task started by Assistant will appear here live."),
                            color = W.muted,
                            fontSize = 12.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
                else -> {
                    filteredTasks.forEach { task ->
                        val isBusy = task.id in busyTaskIds
                        BotTaskCard(
                            task = task,
                            busy = isBusy,
                            onCancel = if (task.canCancel) {
                                {
                                    if (!preview && !isBusy) {
                                        busyTaskIds = busyTaskIds + task.id
                                        scope.launch {
                                            when (val r = BotApi.cancelTask(task.id)) {
                                                is BotApiResult.Success -> {
                                                    val updated = r.data ?: task.copy(status = BotTaskStatus.CANCELLED)
                                                    tasksById = tasksById + (task.id to updated)
                                                }
                                                is BotApiResult.ComingSoon -> bannerError = comingSoonBanner(r)
                                                is BotApiResult.Error -> bannerError = r.error
                                            }
                                            busyTaskIds = busyTaskIds - task.id
                                        }
                                    }
                                }
                            } else null,
                            onResume = if (task.canResume) {
                                {
                                    if (!preview && !isBusy) {
                                        busyTaskIds = busyTaskIds + task.id
                                        scope.launch {
                                            when (val r = BotApi.resumeTask(task.id, task.resumeToken)) {
                                                is BotApiResult.Success -> {
                                                    val updated = r.data ?: task.copy(status = BotTaskStatus.RUNNING, errorAr = null, errorCode = null)
                                                    tasksById = tasksById + (task.id to updated)
                                                }
                                                is BotApiResult.ComingSoon -> bannerError = comingSoonBanner(r)
                                                is BotApiResult.Error -> bannerError = r.error
                                            }
                                            busyTaskIds = busyTaskIds - task.id
                                        }
                                    }
                                }
                            } else null,
                        )
                    }
                }
            }
        }
    }

    if (computerControlsOpen && BotFeatureFlags.computerControlsEnabled) {
        BotComputerControlsSheet(
            preview = preview,
            onDismiss = { computerControlsOpen = false },
        )
    }
    if (memorySheetOpen && (BotFeatureFlags.memoryEnabled || preview)) {
        BotMemoryScreenSheet(
            preview = preview,
            botId = botId,
            onDismiss = { memorySheetOpen = false },
        )
    }
    if (tasksSheetOpen && (BotFeatureFlags.tasksScreenEnabled || preview)) {
        BotTasksScreenSheet(
            preview = preview,
            botId = botId,
            initialFilter = taskFilter,
            onDismiss = { tasksSheetOpen = false },
        )
    }
    if (skillsSheetOpen && (BotFeatureFlags.skillsEnabled || preview)) {
        BotSkillsCatalogSheet(
            preview = preview,
            botId = botId,
            onDismiss = { skillsSheetOpen = false },
        )
    }
    if (routinesSheetOpen && (BotFeatureFlags.routinesEnabled || preview)) {
        BotRoutinesScreenSheet(
            preview = preview,
            botId = botId,
            onDismiss = { routinesSheetOpen = false },
        )
    }
    if (connectorsSheetOpen && (BotFeatureFlags.connectorsEnabled || preview)) {
        BotConnectorsScreenSheet(
            preview = preview,
            onDismiss = { connectorsSheetOpen = false },
        )
    }
    if (vaultSheetOpen && (BotFeatureFlags.vaultEnabled || preview)) {
        BotVaultScreenSheet(
            preview = preview,
            onDismiss = { vaultSheetOpen = false },
        )
    }
    if (approvalsSheetOpen && (BotFeatureFlags.approvalsEnabled || preview)) {
        BotApprovalsScreenSheet(
            preview = preview,
            botId = botId,
            onDismiss = { approvalsSheetOpen = false },
        )
    }
    channelsSheetTab?.let { tab ->
        if (BotFeatureFlags.channelsHubEnabled || preview) {
            BotChannelsScreenSheet(
                preview = preview,
                botId = botId,
                initialTab = tab,
                onDismiss = { channelsSheetTab = null },
            )
        }
    }
    pagesSheetTab?.let { tab ->
        if (BotFeatureFlags.pagesHubEnabled || preview) {
            BotPagesLibrarySheet(
                preview = preview,
                botId = botId,
                initialTab = tab,
                onDismiss = { pagesSheetTab = null },
            )
        }
    }
    if (usageSheetOpen && (BotFeatureFlags.billingHubEnabled || preview)) {
        BotUsageScreenSheet(
            preview = preview,
            botId = botId,
            onDismiss = { usageSheetOpen = false },
        )
    }
}
