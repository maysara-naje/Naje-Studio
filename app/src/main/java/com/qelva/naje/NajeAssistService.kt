package com.qelva.naje

import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService

/** Default-assistant role. The session only opens the chat. It never reads the screen and never records. */
class NajeAssistService : VoiceInteractionService()

class NajeAssistSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession = NajeAssistSession(this)
}

class NajeAssistSession(context: android.content.Context) : VoiceInteractionSession(context) {
    override fun onCreate() {
        super.onCreate()
        // This session never reads the screen: do not capture screenshots or the assist structure.
        setDisabledShowContext(SHOW_WITH_ASSIST or SHOW_WITH_SCREENSHOT)
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val launch = AssistLaunch.intent(context)
        // The framework path carries the assistant BAL exemption; fall back to a plain
        // start only if the device rejects it. Either way the session is done afterwards.
        runCatching { startAssistantActivity(launch) }
            .recoverCatching { context.startActivity(launch) }
        finish()
    }
}

/** Intent that opens the app chat for an assist invocation. Kept pure so tests can pin it. */
object AssistLaunch {
    fun intent(ctx: android.content.Context): Intent =
        Intent(ctx, MainActivity::class.java).apply {
            action = Intent.ACTION_ASSIST
            putExtra("screen", "chat")
            putExtra("assist", "1")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
}
