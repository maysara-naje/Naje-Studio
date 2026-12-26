package com.qelva.naje

import androidx.compose.ui.graphics.Color

/*
 * The old bot-avatar path (the blob mascot, its shape table and its picker) is
 * gone: the assistant avatar is the robot everywhere now (AssistantRobotWebP).
 * What is left here is the accent palette the bot record stores and the hex
 * helper every screen uses to turn it into a colour.
 */
/** One stored accent: the hex the bot record keeps, and the names the picker shows. */
data class BotColor(val hex: String, val ar: String, val en: String)

val BOT_PALETTE = listOf(
    BotColor("#777777", "رمادي", "Grey"),
    BotColor("#3f3f46", "فحمي", "Charcoal"),
    BotColor("#2563eb", "أزرق", "Blue"),
    BotColor("#0ea5e9", "سماوي", "Sky"),
    BotColor("#14b8a6", "فيروزي", "Teal"),
    BotColor("#10b981", "زمرّدي", "Emerald"),
    BotColor("#65a30d", "زيتوني", "Olive"),
    BotColor("#f59e0b", "كهرماني", "Amber"),
    BotColor("#d96548", "قرميدي", "Terracotta"),
    BotColor("#f43f5e", "وردي", "Rose"),
    BotColor("#8b5cf6", "بنفسجي", "Violet"),
)

fun botColor(h: String) = runCatching { Color(android.graphics.Color.parseColor(h)) }.getOrDefault(Color(0xFF777777))
