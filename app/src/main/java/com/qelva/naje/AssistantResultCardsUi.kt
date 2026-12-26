package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

/*
 * D9 (Refs #85): flat RTL-safe renderer for AssistantResultCard.
 * W colours only, no gradients/glass/shadows; gold marks the selected
 * publish option only. All actions leave through AssistantCardAction so
 * the chat host owns the real API calls (see AssistantResultCards.kt).
 */

private fun rc(ar: String, en: String): String = Loc.pick(ar, en)

/** Gold used only for the selected publish-domain option. */
private val ResultCardGold = Color(0xFFC9A227)

@Composable
fun AssistantResultCards(
    cards: List<AssistantResultCard>,
    onAction: (AssistantCardAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (cards.isEmpty()) return
    CompositionLocalProvider(
        LocalLayoutDirection provides Lang.layoutDirection,
    ) {
        Column(
            modifier = modifier.fillMaxWidth().widthIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            cards.forEach { card -> AssistantResultCardView(card, onAction) }
        }
    }
}

@Composable
private fun AssistantResultCardView(
    card: AssistantResultCard,
    onAction: (AssistantCardAction) -> Unit,
) {
    when (card.kind) {
        AssistantCardKind.SUBAGENTS -> SubagentsPill(card, onAction)
        AssistantCardKind.SECRET -> SecretCardBody(card, onAction)
        AssistantCardKind.BUILD_PROGRESS -> CardShell(card, LuHammer) {
            val pct = card.progressPercent
            if (pct != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = W.ink,
                        trackColor = W.line,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "$pct%",
                        color = W.ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
            if (card.steps.isNotEmpty()) {
                val done = card.doneSteps ?: 0
                card.steps.forEachIndexed { index, step ->
                    val isDone = index < done
                    val isCurrent = index == done && card.status.lowercase() in setOf("running", "building", "working", "")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (isDone) LuCheck else LuBox,
                            contentDescription = null,
                            tint = if (isDone || isCurrent) W.ink else W.muted,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            sanitizeBotCopy(step),
                            color = if (isDone || isCurrent) W.ink else W.muted,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            StatusLine(card)
        }
        AssistantCardKind.BUILD_PREVIEW -> CardShell(card, LuEye) {
            CardThumbnail(card)
            if (card.url.isNotEmpty()) {
                UrlLine(card.url)
                ActionRow {
                    PrimaryAction(rc("افتح المعاينة", "Open preview")) {
                        onAction(AssistantCardAction.OpenUrl(card.url))
                    }
                    SecondaryAction(rc("نسخ الرابط", "Copy link")) {
                        onAction(AssistantCardAction.CopyText(card.url))
                    }
                }
            }
        }
        AssistantCardKind.PUBLISH_CHOICE -> CardShell(card, LuGlobe) {
            var chosen by remember(card.dedupeKey) {
                mutableStateOf(card.options.firstOrNull { it.selected }?.id ?: "naje.me")
            }
            card.options.forEach { option ->
                val selected = option.id == chosen
                val label = when (option.id) {
                    "custom" -> rc("نطاقي الخاص", "My own domain")
                    else -> option.label.ifBlank { option.id }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) W.card else W.elevated)
                        .border(
                            1.dp,
                            if (selected) ResultCardGold else W.line,
                            RoundedCornerShape(10.dp),
                        )
                        .clickable(role = Role.RadioButton) { chosen = option.id }
                        .semantics {
                            contentDescription = label
                            role = Role.RadioButton
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .border(1.dp, if (selected) ResultCardGold else W.muted, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(ResultCardGold))
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            label,
                            color = W.ink,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val hint = when {
                            option.url.isNotEmpty() -> option.url.removePrefix("https://")
                            option.id == "custom" -> rc(
                                "اربط نطاق بتملكه من إعدادات النشر",
                                "Connect a domain you own from publish settings",
                            )
                            card.slug.isNotEmpty() -> "${card.slug}.${option.id}"
                            else -> ""
                        }
                        if (hint.isNotEmpty()) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    hint,
                                    color = W.muted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
            ActionRow {
                PrimaryAction(rc("انشر", "Publish")) {
                    onAction(AssistantCardAction.PublishChoice(card, chosen))
                }
            }
        }
        AssistantCardKind.PUBLISHED_LINK -> CardShell(card, LuLink) {
            CardThumbnail(card)
            if (card.url.isNotEmpty()) {
                UrlLine(card.url)
                ActionRow {
                    PrimaryAction(rc("افتح", "Open")) {
                        onAction(AssistantCardAction.OpenUrl(card.url))
                    }
                    SecondaryAction(rc("نسخ", "Copy")) {
                        onAction(AssistantCardAction.CopyText(card.url))
                    }
                }
            }
            if (card.alternateUrl.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        rc("الرابط البديل:", "Alternate link:"),
                        color = W.muted,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.width(6.dp))
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            card.alternateUrl.removePrefix("https://"),
                            color = W.ink,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clickable { onAction(AssistantCardAction.OpenUrl(card.alternateUrl)) }
                                .padding(vertical = 4.dp),
                        )
                    }
                    SecondaryAction(rc("نسخ", "Copy")) {
                        onAction(AssistantCardAction.CopyText(card.alternateUrl))
                    }
                }
            }
        }
        AssistantCardKind.DOMAIN_RECORDS -> CardShell(card, LuGlobe) {
            if (card.domain.isNotEmpty()) UrlLine("https://${card.domain}")
            card.records.forEach { record ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(W.elevated)
                        .border(1.dp, W.line, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            record.type,
                            color = W.ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                        )
                        Spacer(Modifier.width(8.dp))
                        record.ok?.let { ok ->
                            Text(
                                if (ok) rc("مضبوط", "Looks right") else rc("لسا ما ظهر", "Not seen yet"),
                                color = if (ok) W.emerald else W.amber700,
                                fontSize = 12.sp,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        SecondaryAction(rc("نسخ القيمة", "Copy value")) {
                            onAction(AssistantCardAction.CopyText(record.value))
                        }
                    }
                    DnsFieldLine(rc("الاسم", "Name"), record.name)
                    DnsFieldLine(rc("القيمة", "Value"), record.value)
                }
            }
            when (card.verified) {
                true -> Text(
                    rc("النطاق موثّق وجاهز.", "Domain verified and ready."),
                    color = W.emerald,
                    fontSize = 13.sp,
                )
                false -> Text(
                    rc(
                        "ضيف السجلات عند مزوّد النطاق، بعدين تحقّق. الانتشار ممكن ياخد شوية وقت.",
                        "Add the records at your domain provider, then verify. Propagation can take a while.",
                    ),
                    color = W.muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
                null -> Unit
            }
            if (card.verified != true) {
                ActionRow {
                    PrimaryAction(rc("تحقّق", "Verify")) {
                        onAction(AssistantCardAction.VerifyDomain(card))
                    }
                }
            }
        }
        AssistantCardKind.QUESTION -> CardShell(card, LuMessageSquare) {
            var answered by remember(card.dedupeKey) { mutableStateOf<String?>(null) }
            card.choices.forEach { choice ->
                val picked = answered == choice
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (picked) NajeAccent.color else W.zinc100)
                        .clickable(enabled = answered == null) {
                            answered = choice
                            onAction(AssistantCardAction.AnswerQuestion(card, choice))
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                ) {
                    Text(
                        sanitizeBotCopy(choice),
                        color = if (picked) NajeAccent.onColor else W.ink,
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        AssistantCardKind.CONNECTOR -> CardShell(card, LuPlug) {
            if (card.isWorkspaceConnectorCard) {
                // Opens the one Workspace sheet with the requested service
                // pre-checked; the user picks exactly what they need.
                Text(
                    rc("اختار إلي بتحتاجه", "Pick what you need"),
                    color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                )
                val requested = card.requestedWorkspaceServices
                    .mapNotNull { BotWorkspaceServices.spec(it) }
                if (requested.isNotEmpty()) {
                    Text(
                        requested.joinToString(rc("، ", ", ")) { Loc.pick(it.nameAr, it.nameEn) },
                        color = W.muted, fontSize = 12.sp, lineHeight = 18.sp,
                    )
                }
            } else if (card.subtitle.isBlank()) {
                Text(
                    rc(
                        "اربط حسابك ليستخدمه مساعدك كأداة، وتقدر تفصله أي وقت من إضافاتك.",
                        "Connect your account so your assistant can use it as a tool; disconnect anytime from Your add-ons.",
                    ),
                    color = W.muted, fontSize = 12.sp, lineHeight = 18.sp,
                )
            }
            ActionRow {
                PrimaryAction(rc("اربط", "Connect")) {
                    onAction(AssistantCardAction.OpenConnectors(card))
                }
            }
        }
        AssistantCardKind.APPROVAL -> CardShell(card, LuShieldCheck) {
            var decided by remember(card.dedupeKey) { mutableStateOf<Boolean?>(null) }
            card.costPoints?.takeIf { it > 0 }?.let { cost ->
                Box(
                    Modifier.clip(RoundedCornerShape(20.dp)).background(W.zinc100)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        rc(
                            "الكلفة: ${fmtNajePoints(cost)} نقطة",
                            "Cost: ${fmtNajePoints(cost)} points",
                        ),
                        color = W.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            when {
                decided != null -> Text(
                    if (decided == true) rc("تمت الموافقة.", "Approved.")
                    else rc("تم الرفض.", "Declined."),
                    color = W.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                )
                card.approvalActionable -> Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.weight(1f)) {
                        PrimaryAction(rc("موافق", "Approve"), Modifier.fillMaxWidth()) {
                            decided = true
                            onAction(AssistantCardAction.ApprovalDecision(card, approve = true))
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        SecondaryAction(rc("ارفض", "Deny"), Modifier.fillMaxWidth()) {
                            decided = false
                            onAction(AssistantCardAction.ApprovalDecision(card, approve = false))
                        }
                    }
                }
                card.status.isNotEmpty() -> Text(
                    when (card.status.lowercase()) {
                        "approved", "allow", "allowed", "accepted", "sent", "executed" ->
                            rc("تمت الموافقة.", "Approved.")
                        "denied", "deny", "rejected", "declined", "cancelled", "canceled" ->
                            rc("تم الرفض.", "Declined.")
                        "expired", "timed_out", "timeout" ->
                            rc("انتهت مهلة الموافقة.", "This approval expired.")
                        else -> rc("حالة غير معروفة.", "Unknown status.")
                    },
                    color = W.muted, fontSize = 13.sp,
                )
            }
        }
        AssistantCardKind.BRAND_RESULT, AssistantCardKind.MOTION_RESULT,
        AssistantCardKind.IMAGINE_RESULT, AssistantCardKind.AUDIO_RESULT,
        -> CardShell(
            card,
            when (card.kind) {
                AssistantCardKind.BRAND_RESULT -> LuPalette
                AssistantCardKind.MOTION_RESULT -> LuFilm
                AssistantCardKind.AUDIO_RESULT -> LuVolume2
                else -> LuImage
            },
        ) {
            CardThumbnail(card)
            if (card.url.isNotEmpty()) {
                ActionRow {
                    PrimaryAction(
                        when (card.kind) {
                            AssistantCardKind.AUDIO_RESULT -> rc("تشغيل الصوت", "Play audio")
                            AssistantCardKind.MOTION_RESULT -> rc("افتح الفيديو", "Open video")
                            AssistantCardKind.BRAND_RESULT -> rc("افتح الهوية", "Open brand kit")
                            else -> rc("افتح الصورة", "Open image")
                        },
                    ) { onAction(AssistantCardAction.OpenUrl(card.url)) }
                    SecondaryAction(rc("نسخ الرابط", "Copy link")) {
                        onAction(AssistantCardAction.CopyText(card.url))
                    }
                }
            }
        }
    }
}

/**
 * Background sub-agents status pill: running count + live status lines,
 * expandable worker rows with per-worker cancel. Reuses the same worker
 * shape/cancel endpoint as BotSubagents (BotApi.cancelSubagent).
 */
@Composable
private fun SubagentsPill(
    card: AssistantResultCard,
    onAction: (AssistantCardAction) -> Unit,
) {
    var expanded by remember(card.dedupeKey) { mutableStateOf(false) }
    val running = card.runningCount
    val total = card.workerCount
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(W.groupedCard)
            .border(1.dp, W.line.copy(alpha = .6f), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(
                    if (card.workers.isNotEmpty()) {
                        Modifier.clickable(role = Role.Button) { expanded = !expanded }
                    } else {
                        Modifier
                    },
                )
                .semantics {
                    contentDescription = rc(
                        "مساعدون فرعيون: $running شغّالين من $total",
                        "Sub-assistants: $running running of $total",
                    )
                }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (running > 0) W.emerald else W.muted),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    running > 0 -> rc(
                        "$running مساعد فرعي شغّال هلأ",
                        if (running == 1) "1 sub-assistant working now" else "$running sub-assistants working now",
                    )
                    total > 0 -> rc("المساعدون الفرعيون خلّصوا", "Sub-assistants finished")
                    else -> rc("مساعدون فرعيون", "Sub-assistants")
                },
                color = W.ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (card.workers.isNotEmpty()) {
                Icon(
                    if (expanded) LuChevronDown else LuChevronLeft,
                    contentDescription = null,
                    tint = W.muted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        // Live status: first running worker's line, always visible.
        card.workers.firstOrNull { it.isRunning && it.statusLine.isNotBlank() }?.let { live ->
            Text(
                sanitizeBotCopy(live.statusLine),
                color = W.muted,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (expanded) {
            card.workers.forEach { worker ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (worker.isRunning) W.emerald else W.muted),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            sanitizeBotCopy(worker.title).ifBlank {
                                rc("مساعد فرعي", "Sub-assistant")
                            },
                            color = W.ink,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val line = sanitizeBotCopy(worker.statusLine).ifBlank {
                            workerStatusLabel(worker.status)
                        }
                        if (line.isNotBlank()) {
                            Text(
                                line,
                                color = W.muted,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    worker.progressPercent?.let { pct ->
                        Text(
                            "$pct%",
                            color = W.muted,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    if (worker.canCancel) {
                        SecondaryAction(rc("إيقاف", "Cancel")) {
                            onAction(AssistantCardAction.CancelWorker(card, worker))
                        }
                    }
                }
            }
        }
    }
}

private fun workerStatusLabel(status: String): String = when (status.lowercase()) {
    "running", "working", "active" -> rc("شغّال…", "Working…")
    "queued", "pending" -> rc("بالانتظار…", "Queued…")
    "waiting_approval" -> rc("بانتظار موافقتك", "Waiting for your approval")
    "succeeded", "completed", "done", "success" -> rc("خلّص", "Done")
    "failed", "error" -> rc("تعثّر", "Failed")
    "cancelled", "canceled" -> rc("تم الإيقاف", "Stopped")
    else -> ""
}

@Composable
private fun CardShell(
    card: AssistantResultCard,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val title = sanitizeBotCopy(card.title).ifBlank { defaultCardTitle(card.kind) }
    val subtitle = sanitizeBotCopy(card.subtitle)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(W.elevated)
            .border(1.dp, W.line, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(W.card)
                    .border(1.dp, W.line, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = W.ink, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                title,
                color = W.ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        if (subtitle.isNotBlank() && subtitle != title) {
            Text(
                subtitle,
                color = W.muted,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
        content()
    }
}

private fun defaultCardTitle(kind: AssistantCardKind): String = when (kind) {
    AssistantCardKind.BUILD_PROGRESS -> rc("عم يبني تطبيقك", "Building your app")
    AssistantCardKind.BUILD_PREVIEW -> rc("معاينة البناء", "Build preview")
    AssistantCardKind.PUBLISH_CHOICE -> rc("وين بدك تنشر؟", "Where should it publish?")
    AssistantCardKind.PUBLISHED_LINK -> rc("تم النشر", "Published")
    AssistantCardKind.DOMAIN_RECORDS -> rc("سجلات النطاق", "Domain records")
    AssistantCardKind.APPROVAL -> rc("مطلوب موافقتك", "Your approval is needed")
    AssistantCardKind.BRAND_RESULT -> rc("هويتك البصرية جاهزة", "Your brand kit is ready")
    AssistantCardKind.MOTION_RESULT -> rc("الفيديو جاهز", "Your video is ready")
    AssistantCardKind.IMAGINE_RESULT -> rc("الصورة جاهزة", "Your image is ready")
    AssistantCardKind.AUDIO_RESULT -> rc("الصوت جاهز", "Your audio is ready")
    AssistantCardKind.SUBAGENTS -> rc("مساعدون فرعيون", "Sub-assistants")
    AssistantCardKind.QUESTION -> rc("سؤال من مساعدك", "A question from your assistant")
    AssistantCardKind.CONNECTOR -> rc("اربط حسابك", "Connect your account")
    AssistantCardKind.SECRET -> rc("محتاج معلومة محمية", "I need something private")
}

@Composable
private fun StatusLine(card: AssistantResultCard) {
    val label = when (card.status.lowercase()) {
        "running", "building", "working", "in_progress" -> rc("لسا شغّال…", "Still working…")
        "queued", "pending" -> rc("بالانتظار…", "Queued…")
        "completed", "succeeded", "done", "success", "ready" -> rc("خلّص", "Done")
        "failed", "error" -> rc("تعثّر البناء", "The build hit a problem")
        "cancelled", "canceled" -> rc("تم الإيقاف", "Stopped")
        else -> ""
    }
    if (label.isNotEmpty()) {
        Text(label, color = W.muted, fontSize = 12.sp)
    }
}

@Composable
private fun CardThumbnail(card: AssistantResultCard) {
    val imageUrl = card.thumbnailUrl.ifBlank {
        if (card.kind == AssistantCardKind.IMAGINE_RESULT ||
            card.kind == AssistantCardKind.BRAND_RESULT
        ) {
            card.url
        } else {
            ""
        }
    }
    if (imageUrl.isEmpty()) return
    AsyncImage(
        model = imageUrl,
        contentDescription = sanitizeBotCopy(card.title).ifBlank { null },
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 220.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(W.card)
            .border(1.dp, W.line, RoundedCornerShape(10.dp)),
    )
}

@Composable
private fun UrlLine(url: String) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            url.removePrefix("https://"),
            color = W.muted,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DnsFieldLine(label: String, value: String) {
    if (value.isBlank()) return
    Row(verticalAlignment = Alignment.Top) {
        Text(label, color = W.muted, fontSize = 12.sp, modifier = Modifier.width(52.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                value,
                color = W.ink,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Start,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ActionRow(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun PrimaryAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(NajeAccent.color)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label; role = Role.Button }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = NajeAccent.onColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SecondaryAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(W.card)
            .border(1.dp, W.line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label; role = Role.Button }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

/**
 * Secret card: the only place a password, API key, address or one-time code is
 * ever typed. The values live in this composable's own state, are masked on
 * screen, and leave through [AssistantCardAction.SubmitSecret] straight to the
 * vault (or the one-time-code route) - never into the chat text.
 */
@Composable
private fun SecretCardBody(card: AssistantResultCard, onAction: (AssistantCardAction) -> Unit) {
    val fields = card.secretFields.ifEmpty { listOf("password") }
    val values = remember(card.dedupeKey) { mutableStateMapOf<String, String>() }
    var sent by remember(card.dedupeKey) { mutableStateOf(false) }
    val masked = fields.filter { it == "password" || it == "apikey" || it == "otp" }.toSet()
    val ready = fields.all { !values[it].isNullOrBlank() }
    CardShell(card, LuLock) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // CardShell already prints a server-sent subtitle; only add the
            // explanation when the server sent none.
            if (card.subtitle.isBlank()) {
                Text(
                    text = rc(
                        "عبّيها من الكرت — بتوصل للخزنة مباشرة وما بتنكتب في المحادثة.",
                        "Fill it in the card - it goes straight to the vault and is never written into the chat.",
                    ),
                    color = W.muted,
                    fontSize = 12.sp,
                )
            }
            fields.forEach { field ->
                OutlinedTextField(
                    value = values[field].orEmpty(),
                    onValueChange = { if (!sent) values[field] = it },
                    label = { Text(secretFieldLabel(field), fontSize = 12.sp) },
                    singleLine = true,
                    enabled = !sent,
                    visualTransformation = if (field in masked) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (field == "otp") KeyboardType.NumberPassword else KeyboardType.Text,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (ready && !sent) W.ink else W.zinc100)
                    .clickable(enabled = ready && !sent, role = Role.Button) {
                        onAction(
                            AssistantCardAction.SubmitSecret(
                                card = card,
                                values = fields.associateWith { values[it].orEmpty() },
                            ),
                        )
                        sent = true
                        values.clear()
                    }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (sent) rc("انحفظت بأمان", "Saved securely") else rc("حفظ بأمان", "Save securely"),
                    color = if (ready && !sent) W.canvas else W.muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** Arabic-first label for one secret field kind. */
private fun secretFieldLabel(field: String): String = when (field) {
    "password" -> rc("كلمة السر", "Password")
    "username" -> rc("اسم المستخدم", "Username")
    "apikey" -> rc("مفتاح API", "API key")
    "address" -> rc("العنوان", "Address")
    "city" -> rc("المدينة", "City")
    "country" -> rc("الدولة", "Country")
    "otp" -> rc("الكود العابر", "One-time code")
    else -> field
}
