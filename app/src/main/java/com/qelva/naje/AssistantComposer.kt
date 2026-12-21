package com.qelva.naje

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// ── Assistant chat composer (owner reference, 2026-12-21) ─────────────────────
// Flat floating pill when idle → expands into a rounded box while focused or
// holding text/attachments. Physical layout (matches the reference in Arabic):
// «+» on the RIGHT, mic + solid action button (live-voice waveform ↔ send ↑)
// on the LEFT. «+» opens a 3-row popover: كاميرا / معرض الصور / الملفات.

/** Composer shape: single-row pill vs. expanded rounded box. */
internal enum class AssistantComposerShape { PILL, EXPANDED }

/** Solid action button content. */
internal enum class AssistantComposerAction { LIVE_VOICE, SEND }

/** Typing activity reported to the 3D assistant robot. */
internal enum class AssistantComposerTyping(val id: String) { IDLE("idle"), TYPING("typing"), PAUSED("paused") }

/** Popover rows, top → bottom. */
internal enum class AssistantAttachOption(val ar: String, val en: String) {
    CAMERA("كاميرا", "Camera"),
    GALLERY("معرض الصور", "Photo Gallery"),
    FILES("الملفات", "Files"),
}

internal fun assistantComposerPlaceholder(name: String, english: Boolean = Lang.en): String {
    val n = name.trim()
    return if (english) (if (n.isEmpty()) "Ask your assistant" else "Ask $n")
    else (if (n.isEmpty()) "اسأل مساعدك" else "اسأل $n")
}

internal fun assistantComposerShape(focused: Boolean, text: String, hasAttachments: Boolean): AssistantComposerShape =
    if (focused || text.isNotBlank() || hasAttachments) AssistantComposerShape.EXPANDED else AssistantComposerShape.PILL

internal fun assistantComposerAction(text: String, hasAttachments: Boolean): AssistantComposerAction =
    if (text.isNotBlank() || hasAttachments) AssistantComposerAction.SEND else AssistantComposerAction.LIVE_VOICE

/** Pause window after the last keystroke before typing counts as paused (robot looks at the user). */
internal const val ASSISTANT_COMPOSER_PAUSE_MS = 800L

internal fun resolveAssistantComposerTyping(
    text: String,
    lastEditMs: Long,
    nowMs: Long,
    pauseMs: Long = ASSISTANT_COMPOSER_PAUSE_MS,
): AssistantComposerTyping {
    if (text.isBlank()) return AssistantComposerTyping.IDLE
    if (lastEditMs <= 0L) return AssistantComposerTyping.PAUSED
    val since = nowMs - lastEditMs
    return if (since in 0 until pauseMs) AssistantComposerTyping.TYPING else AssistantComposerTyping.PAUSED
}

/** Plain document outline with a folded corner (reference «الملفات» icon). */
private val LuFilePlain: ImageVector by lazy {
    lu("file-plain", "M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z", "M14 2v4a2 2 0 0 0 2 2h4")
}

private fun cb(ar: String, en: String) = if (Lang.en) en else ar

internal object AssistantComposerTags {
    const val ROOT = "assistant_composer"
    const val FIELD = "assistant_composer_field"
    const val PLUS = "assistant_composer_plus"
    const val MIC = "assistant_composer_mic"
    const val ACTION = "assistant_composer_action"
    const val POPOVER = "assistant_composer_popover"
    fun option(o: AssistantAttachOption) = "assistant_composer_option_" + o.name.lowercase()
}

private object AssistantComposerColors {
    val fill @Composable get() = if (IsDark) Color(0xFF212121) else Color.White
    val button @Composable get() = if (IsDark) Color(0xFF2F2F2F) else Color(0xFFF2F2F2)
    val popover @Composable get() = if (IsDark) Color(0xFF2A2A2A) else Color.White
    val border @Composable get() = if (IsDark) Color(0xFF3A3A3A) else Color.Transparent
    val solid @Composable get() = if (IsDark) Color.White else Color.Black
    val onSolid @Composable get() = if (IsDark) Color.Black else Color.White
    val glyph @Composable get() = if (IsDark) Color.White else Color(0xFF111111)
    val placeholder @Composable get() = if (IsDark) Color(0xFF8E8E8E) else Color(0xFF9A9A9A)
    val ink @Composable get() = if (IsDark) Color.White else Color(0xFF111111)
}

private val ComposerButtonSize = 40.dp
private val ComposerInset = 8.dp
private val ComposerGap = 8.dp

/**
 * Assistant chat composer.
 *
 * [onTypingStateChange] reports idle / typing / paused so the 3D robot can peek at the
 * composer while the user types and look at the user when typing pauses.
 */
@Composable
internal fun AssistantComposer(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSend: () -> Unit,
    onMic: () -> Unit,
    modifier: Modifier = Modifier,
    micActive: Boolean = false,
    onLiveVoice: (() -> Unit)? = null,
    onCamera: (() -> Unit)? = null,
    onGallery: (() -> Unit)? = null,
    onFiles: (() -> Unit)? = null,
    attachments: List<ComposerAttachmentItem> = emptyList(),
    onRemoveAttachment: (Int) -> Unit = {},
    onFocusChanged: (Boolean) -> Unit = {},
    onTypingStateChange: (AssistantComposerTyping) -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val hasAttachments = attachments.isNotEmpty()
    val shape = assistantComposerShape(focused, value, hasAttachments)
    val action = assistantComposerAction(value, hasAttachments)
    val expanded = shape == AssistantComposerShape.EXPANDED
    val hasMenu = onCamera != null || onGallery != null || onFiles != null

    // Typing activity → robot.
    var lastEditMs by remember { mutableLongStateOf(0L) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var seenValue by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (value != seenValue) {
            seenValue = value
            lastEditMs = if (value.isBlank()) 0L else System.currentTimeMillis()
        }
        nowMs = System.currentTimeMillis()
    }
    LaunchedEffect(value.isBlank()) {
        while (value.isNotBlank()) {
            delay(150L)
            nowMs = System.currentTimeMillis()
        }
    }
    val typingState = resolveAssistantComposerTyping(value, lastEditMs, nowMs)
    LaunchedEffect(typingState) { onTypingStateChange(typingState) }

    val progress by animateFloatAsState(if (expanded) 1f else 0f, tween(220), label = "composerExpand")
    val radius by animateDpAsState(28.dp, tween(220), label = "composerRadius")
    val dark = IsDark
    val boxShape = RoundedCornerShape(radius)
    val borderColor = AssistantComposerColors.border

    val density = LocalDensity.current
    val fieldScroll = rememberScrollState()

    Box(modifier.fillMaxWidth().testTag(AssistantComposerTags.ROOT)) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(
                    if (dark) Modifier else Modifier.shadow(
                        elevation = 12.dp,
                        shape = boxShape,
                        clip = false,
                        ambientColor = Color(0x14000000),
                        spotColor = Color(0x1F000000),
                    ),
                )
                .clip(boxShape)
                .background(AssistantComposerColors.fill)
                .then(if (dark) Modifier.border(1.dp, borderColor, boxShape) else Modifier),
        ) {
            if (hasAttachments) {
                Spacer(Modifier.height(6.dp))
                NajeComposerAttachmentTray(
                    items = attachments,
                    onRemove = onRemoveAttachment,
                    removeLabel = cb("إزالة", "Remove"),
                )
            }
            Layout(
                modifier = Modifier.fillMaxWidth(),
                content = {
                    // Field
                    Box(
                        Modifier
                            .layoutId("field")
                            .heightIn(min = ComposerButtonSize, max = 160.dp)
                            .verticalScroll(fieldScroll),
                        contentAlignment = if (expanded) Alignment.TopStart else Alignment.CenterStart,
                    ) {
                        CompositionLocalProvider(
                            LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl,
                        ) {
                            BasicTextField(
                                value = value,
                                onValueChange = onValueChange,
                                textStyle = TextStyle(color = AssistantComposerColors.ink, fontSize = 18.sp, lineHeight = 26.sp),
                                cursorBrush = SolidColor(AssistantComposerColors.ink),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged {
                                        if (focused != it.isFocused) {
                                            focused = it.isFocused
                                            onFocusChanged(it.isFocused)
                                        }
                                    }
                                    .testTag(AssistantComposerTags.FIELD),
                                decorationBox = { inner ->
                                    Box(Modifier.fillMaxWidth()) {
                                        if (value.isEmpty()) {
                                            Text(
                                                placeholder,
                                                color = AssistantComposerColors.placeholder,
                                                fontSize = 18.sp,
                                                lineHeight = 26.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        inner()
                                    }
                                },
                            )
                        }
                    }
                    // «+» / «×»
                    Box(Modifier.layoutId("plus")) {
                        val bg = AssistantComposerColors.button
                        ComposerCircle(
                            background = bg,
                            tag = AssistantComposerTags.PLUS,
                            description = if (menuOpen) cb("إغلاق", "Close") else cb("إضافة", "Add"),
                            onClick = {
                                if (hasMenu) menuOpen = !menuOpen
                            },
                        ) {
                            val plusTurn by animateFloatAsState(if (menuOpen) 45f else 0f, tween(180), label = "plusTurn")
                            Icon(
                                LuPlus,
                                null,
                                tint = AssistantComposerColors.glyph,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer { rotationZ = plusTurn },
                            )
                        }
                        if (menuOpen) {
                            val gap = with(density) { 10.dp.roundToPx() }
                            Popup(
                                popupPositionProvider = remember(gap) { AboveEndPositionProvider(gap) },
                                onDismissRequest = { menuOpen = false },
                                properties = PopupProperties(focusable = true),
                            ) {
                                AssistantAttachPopover(
                                    onPick = { option ->
                                        menuOpen = false
                                        when (option) {
                                            AssistantAttachOption.CAMERA -> onCamera?.invoke()
                                            AssistantAttachOption.GALLERY -> onGallery?.invoke()
                                            AssistantAttachOption.FILES -> onFiles?.invoke()
                                        }
                                    },
                                )
                            }
                        }
                    }
                    // Mic (dictation)
                    Box(Modifier.layoutId("mic")) {
                        ComposerCircle(
                            background = if (micActive) Color(0xFFEF4444) else AssistantComposerColors.button,
                            tag = AssistantComposerTags.MIC,
                            description = cb("إملاء صوتي", "Voice dictation"),
                            onClick = onMic,
                        ) {
                            Icon(
                                LuMic,
                                null,
                                tint = if (micActive) Color.White else AssistantComposerColors.glyph,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                    // Solid: live voice waveform ↔ send
                    Box(Modifier.layoutId("action")) {
                        ComposerCircle(
                            background = AssistantComposerColors.solid,
                            tag = AssistantComposerTags.ACTION,
                            description = if (action == AssistantComposerAction.SEND) cb("إرسال", "Send") else cb("صوت مباشر", "Live voice"),
                            onClick = {
                                if (action == AssistantComposerAction.SEND) onSend()
                                else (onLiveVoice ?: { LiveCall.open = true }).invoke()
                            },
                        ) {
                            AnimatedContent(
                                targetState = action,
                                transitionSpec = {
                                    (fadeIn(tween(160)) + scaleIn(tween(160), initialScale = 0.6f)) togetherWith
                                        (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.6f))
                                },
                                label = "composerAction",
                            ) { a ->
                                if (a == AssistantComposerAction.SEND) {
                                    Icon(LuArrowUpBold, null, tint = AssistantComposerColors.onSolid, modifier = Modifier.size(21.dp))
                                } else {
                                    Icon(NajeCallWave, null, tint = AssistantComposerColors.onSolid, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                },
            ) { measurables, constraints ->
                val w = constraints.maxWidth
                val inset = ComposerInset.roundToPx()
                val gap = ComposerGap.roundToPx()
                val btn = ComposerButtonSize.roundToPx()
                // Tight top padding: the text sits at the top of the expanded card (no empty gap above it).
                val topPad = 12.dp.roundToPx()
                val sidePad = 18.dp.roundToPx()
                val textToButtons = 22.dp.roundToPx()
                val p = progress

                val buttonC = Constraints.fixed(btn, btn)
                val plus = measurables.first { it.layoutId == "plus" }.measure(Constraints(maxWidth = w, maxHeight = constraints.maxHeight))
                val mic = measurables.first { it.layoutId == "mic" }.measure(buttonC)
                val act = measurables.first { it.layoutId == "action" }.measure(buttonC)

                // Collapsed: field sits between mic and «+». Expanded: field spans the top.
                val collapsedFieldX = inset + btn + gap + btn + gap
                val collapsedFieldW = (w - inset - btn - gap - collapsedFieldX).coerceAtLeast(0)
                val expandedFieldX = sidePad
                val expandedFieldW = (w - sidePad * 2).coerceAtLeast(0)
                val fieldX = lerpI(collapsedFieldX, expandedFieldX, p)
                val fieldW = lerpI(collapsedFieldW, expandedFieldW, p)
                val field = measurables.first { it.layoutId == "field" }.measure(
                    Constraints(minWidth = fieldW, maxWidth = fieldW, minHeight = btn, maxHeight = 160.dp.roundToPx()),
                )

                val collapsedH = inset * 2 + btn
                val expandedH = topPad + field.height + textToButtons + btn + inset + (if (hasAttachments) 0 else 0)
                val h = lerpI(collapsedH, expandedH, p)

                layout(w, h) {
                    // Buttons row: anchored to the bottom.
                    val btnY = h - inset - btn
                    // Physical positions: action + mic on the LEFT, «+» on the RIGHT.
                    act.place(inset, btnY)
                    mic.place(inset + btn + gap, btnY)
                    plus.place(w - inset - plus.width, btnY + (btn - plus.height) / 2)

                    val collapsedFieldY = (h - field.height) / 2
                    val expandedFieldY = topPad
                    field.place(fieldX, lerpI(collapsedFieldY, expandedFieldY, p))
                }
            }
        }
    }
}

private fun lerpI(a: Int, b: Int, t: Float): Int = (a + (b - a) * t).roundToInt()

@Composable
private fun ComposerCircle(
    background: Color,
    tag: String,
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val bg by animateColorAsState(background, tween(160), label = "circleBg")
    Box(
        Modifier
            .size(ComposerButtonSize)
            .pressScale(.92f)
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .semantics { contentDescription = description }
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Places the popover above its anchor, right edges aligned (the «+» side). */
private class AboveEndPositionProvider(private val gapPx: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = (anchorBounds.right - popupContentSize.width).coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val y = (anchorBounds.top - gapPx - popupContentSize.height).coerceAtLeast(0)
        return IntOffset(x, y)
    }
}

@Composable
internal fun AssistantAttachPopover(onPick: (AssistantAttachOption) -> Unit) {
    val dark = IsDark
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .width(188.dp)
            .then(
                if (dark) Modifier else Modifier.shadow(
                    elevation = 14.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color(0x14000000),
                    spotColor = Color(0x24000000),
                ),
            )
            .clip(shape)
            .background(AssistantComposerColors.popover)
            .then(if (dark) Modifier.border(1.dp, Color(0xFF3A3A3A), shape) else Modifier)
            .padding(vertical = 10.dp)
            .testTag(AssistantComposerTags.POPOVER),
    ) {
        AssistantAttachOption.entries.forEach { option ->
            val icon: ImageVector = when (option) {
                AssistantAttachOption.CAMERA -> LuCamera
                AssistantAttachOption.GALLERY -> LuImage
                AssistantAttachOption.FILES -> LuFilePlain
            }
            // RTL row: icon at the right, label to its left (reference). English mirrors.
            CompositionLocalProvider(LocalLayoutDirection provides if (Lang.en) LayoutDirection.Ltr else LayoutDirection.Rtl) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clickable { onPick(option) }
                        .padding(horizontal = 22.dp)
                        .testTag(AssistantComposerTags.option(option)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Icon(icon, null, tint = AssistantComposerColors.ink, modifier = Modifier.size(24.dp))
                    Text(
                        if (Lang.en) option.en else option.ar,
                        color = AssistantComposerColors.ink,
                        fontSize = 19.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
