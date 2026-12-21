package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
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
 * robot inside (48–56dp, AssistantRobot); tapping the ship opens assistant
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
    onNewChat: () -> Unit,
    onProfile: () -> Unit,
    onSearch: () -> Unit,
    onShare: () -> Unit,
    typing: Boolean = false,
    typingState: RobotTypingState? = null,
    onOpenDrawer: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
) {
    var menu by remember { mutableStateOf(false) }
    val openSettings = onOpenSettings ?: onProfile

    Box(
        Modifier.fillMaxWidth().height(72.dp).zIndex(2f)
            .background(W.canvas)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        // RTL start: sidebar/drawer button (back arrow only as legacy fallback)
        FlatBarButton(
            modifier = Modifier.align(Alignment.CenterStart),
            description = if (onOpenDrawer != null) {
                if (Lang.en) "Open sidebar" else "فتح القائمة الجانبية"
            } else {
                if (Lang.en) "Back" else "رجوع"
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

        // Center: floating spaceship with the robot docked inside.
        AssistantSpaceship(
            bot = bot,
            running = running,
            typing = typing,
            typingState = typingState,
            onClick = openSettings,
            modifier = Modifier.align(Alignment.Center),
        )

        // RTL end: new chat + ⋮ menu
        Row(
            Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FlatBarButton(
                description = if (Lang.en) "New chat" else "محادثة جديدة",
                onClick = onNewChat,
            ) {
                Icon(Icons.Outlined.EditNote, contentDescription = null, tint = W.ink, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(4.dp))
            Box {
                FlatBarButton(
                    description = if (Lang.en) "More options" else "خيارات إضافية",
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
 * The spaceship: a simple flat capsule hull with two fins and a keel line,
 * robot docked in the middle at 52dp. Whole ship is one tap target that
 * opens assistant settings; the robot's own tap (playful flee) still fires
 * first via AssistantRobot's onTap, which we forward to the same action.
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
    val shipShape = RoundedCornerShape(50)
    Box(
        modifier
            .width(104.dp)
            .height(60.dp)
            .semantics {
                contentDescription = if (Lang.en) "Assistant settings" else "إعدادات المساعد"
            },
        contentAlignment = Alignment.Center,
    ) {
        // Fins (start/end so they mirror in RTL)
        Box(
            Modifier.align(Alignment.CenterStart).offset(x = 2.dp, y = 10.dp)
                .size(width = 18.dp, height = 10.dp)
                .clip(RoundedCornerShape(50)).background(W.card).border(1.dp, W.line, RoundedCornerShape(50)),
        )
        Box(
            Modifier.align(Alignment.CenterEnd).offset(x = (-2).dp, y = 10.dp)
                .size(width = 18.dp, height = 10.dp)
                .clip(RoundedCornerShape(50)).background(W.card).border(1.dp, W.line, RoundedCornerShape(50)),
        )
        // Hull
        Box(
            Modifier.width(84.dp).height(56.dp)
                .clip(shipShape)
                .background(W.elevated)
                .border(1.dp, W.line, shipShape)
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            AssistantRobot(
                variant = AssistantVariant.resolve(bot.variant, bot.color, IsDark),
                size = 52.dp,
                working = running,
                typing = typing,
                typingState = typingState,
                fallbackKind = bot.avatar,
                fallbackColor = bot.color,
                fallbackSpec = bot.avatarSpec,
                onTap = onClick,
            )
        }
        // Keel line under the hull
        Box(
            Modifier.align(Alignment.BottomCenter).width(36.dp).height(3.dp)
                .clip(RoundedCornerShape(50)).background(W.line),
        )
    }
}
