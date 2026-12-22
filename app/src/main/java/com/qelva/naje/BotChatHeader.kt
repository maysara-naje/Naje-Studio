package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Reply
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

/*
 * D5 — minimal flat assistant top bar (spec §7, "Assistant Top Bar Layout").
 *
 * RTL start: sidebar/drawer button. Center: the floating spaceship with the
 * robot inside (compact 50dp, ~ the 48dp side buttons; AssistantRobot); tapping the ship opens assistant
 * settings. RTL end: new-chat button + ⋮ flat dropdown (عرض الملف الشخصي،
 * إعادة التسمية، البحث في الدردشة، مشاركة كقالب...، إعدادات المساعد).
 * No name label around the avatar. Flat W theme only — dark #000 canvas,
 * #212121/#2F2F2F surfaces, #3A3A3A borders; light white. No glass,
 * gradients, shadows or glow. Start/end alignment only, so RTL mirrors.
 *
 * Compatibility: the original callbacks keep working. The new optional
 * callbacks (onOpenDrawer / onOpenSettings / onRename) fall back to the
 * closest existing action (back / profile / profile) when not supplied, so
 * old call sites never break; BotChat wires the real ones.
 */
@Composable
internal fun BotChatHeader(
    bot: Bot,
    running: Boolean,
    onBack: () -> Unit,
    /** Kept for call-site compatibility; the header has no new-chat button (one continuous assistant chat). */
    @Suppress("UNUSED_PARAMETER")
    onNewChat: () -> Unit,
    onProfile: () -> Unit,
    onSearch: () -> Unit,
    onShare: () -> Unit,
    typing: Boolean = false,
    typingState: RobotTypingState? = null,
    onOpenDrawer: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    activity: AssistantActivityPill? = null,
) {
    var menu by remember { mutableStateOf(false) }
    val openSettings = onOpenSettings ?: onProfile

    Box(
        Modifier.fillMaxWidth().height(92.dp).zIndex(2f)
            // No solid full-width bar: a soft top-edge fade lets the chat scroll
            // cleanly underneath the floating controls.
            .background(
                Brush.verticalGradient(
                    0f to W.canvas,
                    0.55f to W.canvas.copy(alpha = 0.92f),
                    1f to W.canvas.copy(alpha = 0f),
                ),
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        // RTL start: sidebar/drawer button (back arrow only as legacy fallback)
        FlatBarButton(
            modifier = Modifier.align(Alignment.TopStart).offset(y = 2.dp),
            description = if (onOpenDrawer != null) {
                Loc.pick("فتح القائمة الجانبية", "Open sidebar")
            } else {
                Loc.pick("رجوع", "Back")
            },
            onClick = onOpenDrawer ?: onBack,
        ) {
            Icon(
                if (onOpenDrawer != null) Icons.Outlined.Menu else Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = null,
                tint = W.ink,
                modifier = Modifier.size(24.dp),
            )
        }

        // Center: floating 3D robot/spaceship (GLB, no extra frame) with the
        // live 2–3 word activity pill tucked directly underneath.
        Box(Modifier.align(Alignment.TopCenter).padding(top = 3.dp)) {
            AssistantSpaceship(
                bot = bot,
                running = running,
                typing = typing,
                typingState = typingState,
                onClick = openSettings,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            if (activity != null) {
                AssistantActivityPillView(
                    activity = activity,
                    onClick = openSettings,
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = 46.dp),
                )
            } else {
                // Small white name badge under the robot (owner reference).
                Box(
                    Modifier.align(Alignment.TopCenter).offset(y = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (IsDark) W.elevated else Color.White)
                        .border(1.dp, W.line, RoundedCornerShape(50))
                        .clickable(role = Role.Button, onClick = openSettings)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        bot.name, color = W.ink, fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 140.dp),
                    )
                }
            }
        }

        // RTL end: ONE floating circular ⋮ button (symmetrical with the start button).
        Box(Modifier.align(Alignment.TopEnd).offset(y = 2.dp)) {
            FlatBarButton(
                description = Loc.pick("خيارات إضافية", "More options"),
                onClick = { menu = true },
            ) {
                Icon(Icons.Outlined.MoreVert, contentDescription = null, tint = W.ink, modifier = Modifier.size(24.dp))
            }
            DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
                modifier = Modifier
                    .background(W.elevated, RoundedCornerShape(16.dp))
                    .border(1.dp, W.line, RoundedCornerShape(16.dp))
                    .widthIn(min = 240.dp),
            ) {
                ASSISTANT_MENU_ACTIONS.forEach { action ->
                    DropdownMenuItem(
                        text = { Text(action.title, color = W.ink, fontSize = 15.sp) },
                        leadingIcon = {
                            Icon(assistantMenuIcon(action), contentDescription = null, tint = W.ink, modifier = Modifier.size(22.dp))
                        },
                        onClick = {
                            menu = false
                            when (action) {
                                AssistantMenuAction.PROFILE -> onProfile()
                                AssistantMenuAction.RENAME -> (onRename ?: onProfile)()
                                AssistantMenuAction.SEARCH -> onSearch()
                                AssistantMenuAction.SHARE_TEMPLATE -> onShare()
                                AssistantMenuAction.SETTINGS -> openSettings()
                            }
                        },
                        modifier = Modifier.height(52.dp),
                    )
                }
            }
        }
    }
}

private fun assistantMenuIcon(action: AssistantMenuAction): ImageVector = when (action) {
    AssistantMenuAction.PROFILE -> Icons.Outlined.Person
    AssistantMenuAction.RENAME -> Icons.Outlined.Edit
    AssistantMenuAction.SEARCH -> Icons.Outlined.Search
    AssistantMenuAction.SHARE_TEMPLATE -> Icons.Outlined.Reply
    AssistantMenuAction.SETTINGS -> Icons.Outlined.Settings
}

/** Flat circular bar button: W.elevated fill, 1dp W.line border, no shadow. */
@Composable
private fun FlatBarButton(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(W.elevated)
            .border(1.dp, W.line, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * The center: the real GLB 3D robot/spaceship floating cleanly with NO extra
 * hull / fins / keel frame around its cradle (owner reference). One tap target
 * that opens assistant settings; the robot's own tap still fires first via
 * AssistantRobot's onTap, which we forward to the same action.
 */
@Composable
private fun AssistantSpaceship(
    bot: Bot,
    running: Boolean,
    typing: Boolean,
    onClick: () -> Unit,
    typingState: RobotTypingState? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(50.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = Loc.pick("إعدادات المساعد", "Assistant settings")
            },
        contentAlignment = Alignment.Center,
    ) {
        AssistantRobot(
            variant = AssistantVariant.resolve(bot.variant, bot.color, IsDark),
            size = 50.dp,
            working = running,
            typing = typing,
            typingState = typingState,
            fallbackKind = bot.avatar,
            fallbackColor = bot.color,
            fallbackSpec = bot.avatarSpec,
            onTap = onClick,
        )
    }
}

/**
 * Live activity pill tucked directly under the center robot. Hidden while the
 * assistant is idle; AnimatedVisibility + animateContentSize + AnimatedContent
 * morph its size and crossfade/slide the 2–3 word label as the real activity
 * changes. Tapping it opens assistant settings.
 */
@Composable
private fun AssistantActivityPillView(
    activity: AssistantActivityPill?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Keep the last label while the exit animation plays.
    var last by remember { mutableStateOf(activity) }
    if (activity != null) last = activity
    AnimatedVisibility(
        visible = activity != null,
        modifier = modifier,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
    ) {
        val shown = last ?: return@AnimatedVisibility
        val shape = RoundedCornerShape(50)
        Box(
            Modifier
                .height(32.dp)
                .widthIn(min = 56.dp, max = 190.dp)
                .animateContentSize()
                .clip(shape)
                .background(if (IsDark) W.elevated else Color(0xFFF5F5F5))
                .border(1.dp, W.line, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = shown.label,
                transitionSpec = {
                    (fadeIn() + slideInVertically { it / 2 }) togetherWith (fadeOut() + slideOutVertically { -it / 2 })
                },
                label = "assistantActivityPill",
            ) { label ->
                Text(
                    label,
                    color = W.ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
