package com.qelva.naje

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
 * settings. RTL end: new-chat button + ⋮ flat dropdown (إعادة التسمية،
 * البحث في الدردشة، إعدادات المساعد).
 * No name label around the avatar. Flat W theme only — dark #000 canvas,
 * #212121/#2F2F2F surfaces, #3A3A3A borders; light white. No glass,
 * gradients, shadows or glow. Start/end alignment only, so RTL mirrors.
 *
 * Compatibility: the original callbacks keep working. The optional
 * callbacks (onOpenDrawer / onOpenSettings / onRename) fall back to the
 * closest existing action when not supplied; BotChat wires the real ones.
 */
@Composable
internal fun BotChatHeader(
    bot: Bot,
    running: Boolean,
    onBack: () -> Unit,
    /** Kept for call-site compatibility; the header has no new-chat button (one continuous assistant chat). */
    @Suppress("UNUSED_PARAMETER")
    onNewChat: () -> Unit,
    onSearch: () -> Unit,
    typing: Boolean = false,
    typingState: RobotTypingState? = null,
    onOpenDrawer: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    /** Kept for call-site compatibility; activity is shown in-flow as a typing bubble, never as an overlapping header pill. */
    @Suppress("UNUSED_PARAMETER")
    activity: AssistantActivityPill? = null,
) {
    var menu by remember { mutableStateOf(false) }
    val openSettings = onOpenSettings ?: onBack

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
                if (onOpenDrawer != null) (if (Lang.rtl) LuPanelRight else LuPanelLeft) else Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = null,
                tint = W.ink,
                modifier = Modifier.size(20.dp),
            )
        }

        // Center: floating 3D robot/spaceship (GLB, no extra frame) with the
        // name badge underneath.
        Box(Modifier.align(Alignment.TopCenter).padding(top = 3.dp)) {
            AssistantSpaceship(
                bot = bot,
                running = running,
                typing = typing,
                typingState = typingState,
                onClick = openSettings,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            // Small white name badge under the robot (owner reference).
            // No activity pill here: it floated over the chat text.
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = 48.dp)
                    .floatingPill()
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

        // RTL end: one floating pill holding the edit button and the ⋮ menu, as in
        // the owner's reference (start side keeps the single circular drawer button).
        Box(Modifier.align(Alignment.TopEnd).offset(y = 2.dp)) {
            Row(
                Modifier.floatingPill().height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(40.dp).clickable(role = Role.Button, onClick = openSettings)
                        .semantics { contentDescription = Loc.pick("تعديل المساعد", "Edit assistant") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LuPencil, contentDescription = null, tint = W.ink, modifier = Modifier.size(18.dp))
                }
                Box(
                    Modifier.size(40.dp).clickable(role = Role.Button, onClick = { menu = true })
                        .semantics { contentDescription = Loc.pick("خيارات إضافية", "More options") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(LuEllipsisVertical, contentDescription = null, tint = W.ink, modifier = Modifier.size(20.dp))
                }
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
                                AssistantMenuAction.RENAME -> (onRename ?: openSettings)()
                                AssistantMenuAction.SEARCH -> onSearch()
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
    AssistantMenuAction.RENAME -> LuPencil
    AssistantMenuAction.SEARCH -> LuSearch
    AssistantMenuAction.SETTINGS -> LuSettings
}

/** Unified floating button (owner shape): 40dp light-grey circle, no border. */
@Composable
private fun FlatBarButton(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .floatingCircle()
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
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = Loc.pick("إعدادات المساعد", "Assistant settings")
            },
        contentAlignment = Alignment.Center,
    ) {
        // Fixed face rendered from the same model: the live WebView scene
        // confirmed a first frame yet left the header slot blank on the
        // owner's phone, so the header face must always paint (same fix
        // as the create-assistant screen). No WebView in the header.
        AssistantRobotAnimated(
            variant = AssistantVariant.resolve(bot.variant, bot.color, IsDark),
            size = 48.dp,
        )
    }
}
