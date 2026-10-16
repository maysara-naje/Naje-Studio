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
            l.add(arrayOf("20-general-video-redirect", StartArgs("videoredirect")))
            l.add(arrayOf("19-chat-attach", StartArgs("attach", draft = "لخّصلي هالملف")))
            l.add(arrayOf("06-history-drawer-dark", StartArgs("history", dark = true)))
            l.add(arrayOf("37-chat-actions", StartArgs("chatactions"))); l.add(arrayOf("43-work-trace", StartArgs("trace"))); l.add(arrayOf("44-reply-rich", StartArgs("rich"))); l.add(arrayOf("45-ad-pro", StartArgs("studios", "ad", "pro"))); l.add(arrayOf("45-ad-scenes", StartArgs("studios", "ad", "scenes"))); l.add(arrayOf("49-source-library", StartArgs("studios", "source", "library"))); l.add(arrayOf("50-dev-files", StartArgs("studios", "dev", "files"))); l.add(arrayOf("50-dev-file-open", StartArgs("studios", "dev", "files-open"))); l.add(arrayOf("51-pricing", StartArgs("settings", draft = "pricing"))); l.add(arrayOf("45-ad-dna", StartArgs("studios", "ad", "dna"))); l.add(arrayOf("53-bot-new", StartArgs("bot-new"))); l.add(arrayOf("54-bot-chat", StartArgs("bot"))); l.add(arrayOf("55-bot-computer", StartArgs("bot", draft = "computer"))); l.add(arrayOf("56-bot-live-acquiring", StartArgs("bot", draft = "live-acquiring"))); l.add(arrayOf("56-bot-live", StartArgs("bot", draft = "live"))); l.add(arrayOf("54-bot-chat-dark", StartArgs("bot", dark = true))); l.add(arrayOf("46-cv-photo", StartArgs("studios", "cv", "photo"))); l.add(arrayOf("47-ident-plan", StartArgs("studios", "ident", "plan"))); l.add(arrayOf("48-dev-skills", StartArgs("studios", "dev", "skills"))); l.add(arrayOf("48-dev-skills-validate", StartArgs("studios", "dev", "skills-validate"))); l.add(arrayOf("44-reply-rich-dark", StartArgs("rich", dark = true))); l.add(arrayOf("43-work-trace-dark", StartArgs("trace", dark = true))); listOf("reply", "react", "steer").forEach { l.add(arrayOf("42-chat-$it", StartArgs(it))) }; listOf("sources", "memory").forEach { l.add(arrayOf("41-agent-$it", StartArgs("studios", "agent", draft = it))) }; l.add(arrayOf("40-profile-password", StartArgs("settings", draft = "password"))); l.add(arrayOf("39-project-detail", StartArgs("studios", "projects", draft = "detail"))); listOf("hero", "coach", "paper").forEach { l.add(arrayOf("38-cv-$it", StartArgs("studios", "cv", draft = it))) }; l.add(arrayOf("34-thinking", StartArgs("thinking"))); l.add(arrayOf("34-thinking-dark", StartArgs("thinking", dark = true)))
            l.add(arrayOf("35-image-generating", StartArgs("thinking", chatType = "image"))); l.add(arrayOf("35-video-generating-dark", StartArgs("thinking", chatType = "video", dark = true))); l.add(arrayOf("35-voice-generating", StartArgs("thinking", chatType = "voice")))
            // English (LTR) set: mirror every Arabic screen
            val ar = l.toList()
            ar.forEach { (n, a) -> l.add(arrayOf("en-$n", a)) }
            return l
        }
    }
    @Test fun shot() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        L10n.apply(ctx, if (name.startsWith("en-")) "en" else "ar")
        rule.setContent { NajeRoot(true, args) }
        rule.waitForIdle()
        rule.waitForIdle(); Thread.sleep(300); rule.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("/workspace/naje-android/screens/$name.png")
    }
}
