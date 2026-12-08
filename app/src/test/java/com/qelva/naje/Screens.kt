package com.qelva.naje

import androidx.compose.ui.test.junit4.createComposeRule
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.ui.test.onRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
class Screens(private val name: String, private val args: StartArgs) {
    @get:Rule val rule = createComposeRule()
    companion object {
        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun data(): List<Array<Any>> {
            val l = mutableListOf<Array<Any>>(
                arrayOf("01-login", StartArgs("login")), arrayOf("01-login-dark", StartArgs("login", dark = true)), arrayOf("01-login-email", StartArgs("login-email")), arrayOf("01-login-f1-brush-drawing", StartArgs("login", draft = "1.2")), arrayOf("01-login-f2-frame-to-wave", StartArgs("login", draft = "8.6")), arrayOf("01-login-f3-wave-dark", StartArgs("login", draft = "15.2", dark = true)),
                arrayOf("02-chat-empty", StartArgs("chat")), arrayOf("03-chat-typed", StartArgs("chat", draft = "حللي ملف المبيعات وطلّعلي تقرير PDF")),
                arrayOf("04-chat-quote", StartArgs("quote")), arrayOf("04-chat-quote-dark", StartArgs("quote", dark = true)),
                arrayOf("05-studios", StartArgs("studios")), arrayOf("05-studios-dark", StartArgs("studios", dark = true)),
                arrayOf("06-history-drawer", StartArgs("history")), arrayOf("08-store-plans", StartArgs("store")), arrayOf("07-files", StartArgs("files")),
                arrayOf("08-credits", StartArgs("credits")), arrayOf("09-settings", StartArgs("settings")), arrayOf("09-settings-dark", StartArgs("settings", dark = true)))
            CHAT_TYPES.forEach { l.add(arrayOf("12-chat-${it.id}-empty", StartArgs("chat", chatType = it.id))); l.add(arrayOf("13-chat-${it.id}-settings", StartArgs("chatsettings", chatType = it.id))) }
            l.add(arrayOf("14-chat-text-reply", StartArgs("chatreply", chatType = "text"))); l.add(arrayOf("14-chat-text-reply-dark", StartArgs("chatreply", chatType = "text", dark = true)))
            STUDIOS.forEach { l.add(arrayOf("10-studio-${it.id}", StartArgs("studios", it.id))) }
            listOf("agent", "imagine").forEach { l.add(arrayOf("11-studio-$it-dark", StartArgs("studios", it, dark = true))) }
            listOf("terms", "onboarding", "notifications", "paywall").forEachIndexed { i, n -> l.add(arrayOf("${15 + i}-$n", StartArgs(n))); l.add(arrayOf("${15 + i}-$n-dark", StartArgs(n, dark = true))) }
            l.add(arrayOf("23-general-model-routed", StartArgs("routed"))); l.add(arrayOf("24-ui-versions", StartArgs("versions", chatType = "ui"))); l.add(arrayOf("25-project-memory", StartArgs("memory", "projects"))); l.add(arrayOf("26-studio-prompt-clarify", StartArgs("studios", "prompt"))); l.add(arrayOf("27-image-edit-actions", StartArgs("imageedit", chatType = "image"))); l.add(arrayOf("28-image-inpaint", StartArgs("inpaint", chatType = "image"))); l.add(arrayOf("29-chat-feedback", StartArgs("feedback"))); l.add(arrayOf("30-image-templates", StartArgs("templates", chatType = "image"))); l.add(arrayOf("31-video-templates", StartArgs("templates", chatType = "video"))); l.add(arrayOf("32-image-textrisk", StartArgs("textrisk", chatType = "image"))); l.add(arrayOf("33-ui-preview", StartArgs("uipreview", chatType = "ui"))); l.add(arrayOf("21-email-verify", StartArgs("verify"))); l.add(arrayOf("22-studio-ad-video", StartArgs("studios", "ad")))
            l.add(arrayOf("bb1-avatar-picker", StartArgs("bot-new"))); l.add(arrayOf("bb2-bot-list", StartArgs("history", draft = "bots"))); listOf("home" to "", "upload" to "upload", "edit-region" to "edit", "versions" to "versions", "compare" to "compare").forEachIndexed { i, (n, d) -> l.add(arrayOf("bb${3 + i}-brand-$n", StartArgs("studios", "brand", d))) }
            l.add(arrayOf("20-general-video-redirect", StartArgs("videoredirect")))
            l.add(arrayOf("19-chat-attach", StartArgs("attach", draft = "لخّصلي هالملف")))
            l.add(arrayOf("06-history-drawer-dark", StartArgs("history", dark = true)))
            l.add(arrayOf("37-chat-actions", StartArgs("chatactions"))); l.add(arrayOf("43-work-trace", StartArgs("trace"))); l.add(arrayOf("44-reply-rich", StartArgs("rich"))); l.add(arrayOf("45-ad-pro", StartArgs("studios", "ad", "pro"))); l.add(arrayOf("45-ad-scenes", StartArgs("studios", "ad", "scenes"))); l.add(arrayOf("49-source-library", StartArgs("studios", "source", "library"))); l.add(arrayOf("50-dev-files", StartArgs("studios", "dev", "files"))); l.add(arrayOf("50-dev-file-open", StartArgs("studios", "dev", "files-open"))); l.add(arrayOf("51-pricing", StartArgs("settings", draft = "pricing"))); l.add(arrayOf("45-ad-dna", StartArgs("studios", "ad", "dna"))); l.add(arrayOf("53-bot-new", StartArgs("bot-new"))); l.add(arrayOf("54-bot-chat", StartArgs("bot"))); l.add(arrayOf("55-bot-computer", StartArgs("bot", draft = "computer"))); l.add(arrayOf("56-bot-live-acquiring", StartArgs("bot", draft = "live-acquiring"))); l.add(arrayOf("56-bot-live", StartArgs("bot", draft = "live"))); l.add(arrayOf("54-bot-chat-dark", StartArgs("bot", dark = true))); l.add(arrayOf("46-cv-photo", StartArgs("studios", "cv", "photo"))); l.add(arrayOf("47-ident-plan", StartArgs("studios", "ident", "plan"))); l.add(arrayOf("48-dev-skills", StartArgs("studios", "dev", "skills"))); l.add(arrayOf("48-dev-skills-validate", StartArgs("studios", "dev", "skills-validate"))); l.add(arrayOf("44-reply-rich-dark", StartArgs("rich", dark = true))); l.add(arrayOf("43-work-trace-dark", StartArgs("trace", dark = true))); listOf("reply", "react", "steer", "react-only").forEach { l.add(arrayOf("42-chat-$it", StartArgs(it))) }; listOf("sources", "memory").forEach { l.add(arrayOf("41-agent-$it", StartArgs("studios", "agent", draft = it))) }; l.add(arrayOf("40-profile-password", StartArgs("settings", draft = "password"))); l.add(arrayOf("39-project-detail", StartArgs("studios", "projects", draft = "detail"))); listOf("hero", "coach", "paper").forEach { l.add(arrayOf("38-cv-$it", StartArgs("studios", "cv", draft = it))) }; l.add(arrayOf("34-thinking", StartArgs("thinking"))); l.add(arrayOf("34-thinking-dark", StartArgs("thinking", dark = true)))
            l.add(arrayOf("35-image-generating", StartArgs("thinking", chatType = "image"))); l.add(arrayOf("35-video-generating-dark", StartArgs("thinking", chatType = "video", dark = true))); l.add(arrayOf("76-video-segments", StartArgs("thinking", chatType = "video", draft = "seg"))); l.add(arrayOf("76-video-segments-dark", StartArgs("thinking", chatType = "video", dark = true, draft = "seg"))); l.add(arrayOf("35-voice-generating", StartArgs("thinking", chatType = "voice")))
            listOf("image", "video").forEach { t -> l.add(arrayOf("57-$t-styles", StartArgs("chat", chatType = t))); (if (t == "image") listOf("model", "quality", "aspect") else listOf("model", "quality", "duration", "aspect")).forEach { k -> l.add(arrayOf("58-$t-$k", StartArgs("chat", chatType = t, draft = "pop-$k"))) } }
            l.add(arrayOf("59-deck-generated", StartArgs("deck", chatType = "image"))); l.add(arrayOf("59-deck-uploaded", StartArgs("deck-user", chatType = "image"))); l.add(arrayOf("59-deck-generated-dark", StartArgs("deck", chatType = "image", dark = true)))
            listOf("" to "1-brief", "pro" to "2-direction", "beats" to "3-uploads-beats", "scenes" to "4-scenes", "dna" to "5-dna", "produce" to "6-produce").forEach { (d, n) -> l.add(arrayOf("61-ad-$n", StartArgs("studios", "ad", d))) }; l.add(arrayOf("61-ad-1-brief-dark", StartArgs("studios", "ad", "", dark = true))); l.add(arrayOf("61-ad-6-produce-dark", StartArgs("studios", "ad", "produce", dark = true)))
            listOf("0", "0.11", "0.22", "0.33", "0.45", "0.58", "0.72", "0.86", "1").forEachIndexed { i, f -> l.add(arrayOf("63-ad-${i + 1}", StartArgs("studios", "ad", "f$f"))) }; l.add(arrayOf("63-ad-1-dark", StartArgs("studios", "ad", "f0", dark = true)))
            listOf("logo", "identity", "video_ad").forEach { m -> l.add(arrayOf("64-creatively-$m", StartArgs("studios", "creative", m))) }; l.add(arrayOf("64-creatively-logo-dark", StartArgs("studios", "creative", "logo", dark = true)))
            l.add(arrayOf("65-chats-sheet", StartArgs("chats"))); l.add(arrayOf("65-chats-sheet-dark", StartArgs("chats", dark = true))); l.add(arrayOf("66-text-starters", StartArgs("chat", chatType = "text"))); l.add(arrayOf("70-msg-menu", StartArgs("msgmenu", chatType = "text"))); l.add(arrayOf("71-msg-cost", StartArgs("msgcost", chatType = "text"))); l.add(arrayOf("72-conv-sheet", StartArgs("convsheet", chatType = "text"))); l.add(arrayOf("73-chat-text-reply-dark-new", StartArgs("msgmenu", chatType = "text", dark = true)))
            listOf(1800, 2600, 3400, 4200).forEach { o -> l.add(arrayOf("67-settings-spend-$o", StartArgs("settings", draft = "spend:$o"))) }; l.add(arrayOf("63-ad-add-sheet", StartArgs("studios", "ad", "fadd")))
            l.add(arrayOf("68-image-low-balance", StartArgs("chat", chatType = "image", draft = "lowbal")))
            l.add(arrayOf("62-agent-gate-core", StartArgs("studios", "agent", "gate")))
            l.add(arrayOf("60-creatively-dark", StartArgs("studios", "creative", dark = true))); l.add(arrayOf("60-creatively", StartArgs("studios", "creative"))); l.add(arrayOf("60-creatively-form", StartArgs("studios", "creative", "identity@form"))); l.add(arrayOf("60-creatively-form-dark", StartArgs("studios", "creative", "identity@form", dark = true)))
            l.add(arrayOf("70-motion-frames", StartArgs("motion"))); l.add(arrayOf("70-motion-frames-dark", StartArgs("motion", dark = true)))
            l.add(arrayOf("73-blocks", StartArgs("blocks"))); l.add(arrayOf("73-blocks-dark", StartArgs("blocks", dark = true)))
            l.add(arrayOf("74-live-call", StartArgs("live"))); l.add(arrayOf("77-live-persona", StartArgs("live", draft = "pick"))); l.add(arrayOf("74-live-call-dark", StartArgs("live", dark = true)))
            l.add(arrayOf("75-live-door", StartArgs("live-door"))); l.add(arrayOf("75-live-door-dark", StartArgs("live-door", dark = true)))
            l.add(arrayOf("54-bot-user-bar", StartArgs("bot", draft = "bot-user-bar"))); l.add(arrayOf("10-studio-build-bar", StartArgs("studios", "build", "bar"))); l.add(arrayOf("10-studio-developer-bar", StartArgs("studios", "developer", "bar")))
            l.add(arrayOf("72-offline", StartArgs("offline"))); l.add(arrayOf("72-offline-dark", StartArgs("offline", dark = true)))
            listOf("studio", "asking", "ready", "sent", "gallery", "gallery-b").forEach { n -> l.add(arrayOf("bc-brand-$n", StartArgs("studios", "brand", n))) }; l.add(arrayOf("bc-brand-studio-dark", StartArgs("studios", "brand", "studio", dark = true)))
                        l.add(arrayOf("71-temp-chat", StartArgs("temp"))); l.add(arrayOf("71-temp-chat-dark", StartArgs("temp", dark = true)))
            // Dark audit set: every Arabic light screen again in dark
            l.toList().filter { (it[1] as StartArgs).dark != true && !(it[0] as String).contains("dark") }.forEach { l.add(arrayOf("D-" + it[0], (it[1] as StartArgs).copy(dark = true))) }
            // English (LTR) set: mirror every Arabic screen
            val ar = l.toList()
            ar.forEach { (n, a) -> l.add(arrayOf("en-$n", a)) }
            val only = System.getenv("SHOTS")?.takeIf { it.isNotBlank() }?.let { Regex(it) }
            return if (only == null) l else l.filter { only.matches(it[0] as String) }
        }
    }
    @Test fun shot() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, if (name.startsWith("en-")) "en" else "ar")
        rule.setContent { NajeRoot(true, args) }
        rule.waitForIdle()
        rule.waitForIdle(); Thread.sleep(300); rule.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage((System.getenv("SHOTS_DIR") ?: "/workspace/naje-android/screens") + "/$name.png")
    }
}
