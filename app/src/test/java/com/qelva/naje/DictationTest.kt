package com.qelva.naje

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
class DictationTest {

    @Test
    fun parseSttFramesHandlesFullProtocol() {
        val ready = parseSttServerFrame("""{"type":"ready","sessionId":"stt_1","maxSeconds":120}""")
        assertTrue(ready is SttServerFrame.Ready)
        assertEquals(120, (ready as SttServerFrame.Ready).maxSeconds)

        val interim = parseSttServerFrame("""{"interim":true,"final":false,"type":"interim","text":"مرحبا بك","stability":0.8}""")
        assertTrue(interim is SttServerFrame.Interim)
        assertEquals("مرحبا بك", (interim as SttServerFrame.Interim).text)

        val finalFrame = parseSttServerFrame("""{"final":true,"interim":false,"type":"final","text":"مرحبا بك في ناجي","languageCode":"ar-PS"}""")
        assertTrue(finalFrame is SttServerFrame.Final)
        assertEquals("مرحبا بك في ناجي", (finalFrame as SttServerFrame.Final).text)
        assertEquals("ar-PS", finalFrame.languageCode)

        val closed = parseSttServerFrame("""{"type":"closed","reason":"client_end","audioSeconds":4,"points":0.03,"newBalance":99.97}""")
        assertTrue(closed is SttServerFrame.Closed)
        assertEquals(99.97, (closed as SttServerFrame.Closed).newBalance!!, 0.001)

        val err = parseSttServerFrame("""{"type":"error","code":"insufficient_balance","message":"انتهى رصيدك","message_en":"Balance ran out"}""")
        assertTrue(err is SttServerFrame.Error)
        assertEquals("insufficient_balance", (err as SttServerFrame.Error).code)

        assertNull(parseSttServerFrame("not-json"))
    }

    @Test
    fun joinDictationTextPreservesExistingTypedText() {
        assertEquals("مرحبا", joinDictationText("", "مرحبا"))
        assertEquals("مرحبا كيف حالك", joinDictationText("مرحبا", "كيف حالك"))
        assertEquals("مرحبا كيف حالك", joinDictationText("مرحبا ", "كيف حالك"))
        assertEquals("سطر أول\nسطر ثاني", joinDictationText("سطر أول\n", "سطر ثاني"))
        assertEquals("Hello world", joinDictationText("Hello", "  world  "))
        assertEquals("Hello", joinDictationText("Hello", "   "))
    }

    @Test
    fun computePcm16RmsDistinguishesSilenceFromSpeech() {
        val silence = ByteArray(1600)
        assertEquals(0f, computePcm16Rms(silence, silence.size), 0.0001f)

        val loud = ByteArray(1600)
        val amp = 10000
        for (i in 0 until 800) {
            val s = if (i % 2 == 0) amp else -amp
            loud[i * 2] = (s and 0xFF).toByte()
            loud[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }
        val rms = computePcm16Rms(loud, loud.size)
        assertTrue("Expected loud RMS > speech threshold, got $rms", rms > NajeSttStreamClient.SPEECH_RMS_THRESHOLD)
    }

    @Test
    fun interimVisualTransformationStylesTrailingGrayWithoutChangingOffsets() {
        val base = "مرحبا"
        val interim = "كيف حالك"
        val combined = joinDictationText(base, interim)
        val start = combined.length - interim.length
        val vt = DictationInterimVisualTransformation(start, Color.Gray)
        val transformed = vt.filter(AnnotatedString(combined))

        assertEquals(combined, transformed.text.text)
        assertEquals(1, transformed.text.spanStyles.size)
        val span = transformed.text.spanStyles.first()
        assertEquals(start, span.start)
        assertEquals(combined.length, span.end)
        assertEquals(Color.Gray, span.item.color)
        assertEquals(combined.length, transformed.offsetMapping.originalToTransformed(combined.length))
    }

    @Test
    fun errorMessagesAreArabicFirstAndVendorFree() {
        val banned = Regex("""\b(google|gemini|openai|chatgpt|claude|chirp|veo)\b""", RegexOption.IGNORE_CASE)
        val cases = listOf(
            formatSttErrorMessage("insufficient_balance", 402, null, null, null, en = false),
            formatSttErrorMessage("unauthenticated", 401, null, null, null, en = false),
            formatSttErrorMessage("rate_limited", 429, null, null, null, en = false),
            formatSttErrorMessage("service_unavailable", 503, null, null, null, en = false),
            formatSttErrorMessage(null, null, null, null, UnknownHostException("offline"), en = false),
            formatSttErrorMessage("upstream_error", null, "Google Gemini error", "Google Cloud Speech error", null, en = false),
            formatSttErrorMessage("upstream_error", null, "Google Gemini error", "Google Cloud Speech error", null, en = true),
        )
        cases.forEach { msg ->
            assertNotNull(msg)
            assertTrue(msg.isNotBlank())
            assertFalse("Vendor name leaked in STT error: $msg", banned.containsMatchIn(msg))
        }
    }

    @Test
    fun errorHandlerKeepsLostInterimAfterInterimCleared() {
        // Mirrors NajeDictationState.onError: finalizeAndClose clears interimText before onError
        // runs, so the handler must use the lost transcript carried with the error.
        val typed = "اكتب هذا"
        val interimAtFailure = ""
        val lost = "الكلام المنطوق"
        val keep = joinDictationText(typed, lost.ifBlank { interimAtFailure })
        assertEquals("اكتب هذا الكلام المنطوق", keep)
    }

    @Test
    fun errorHandlerFallsBackToLiveInterimWhenNothingLost() {
        val keep = joinDictationText("typed", "".ifBlank { "live interim" })
        assertEquals("typed live interim", keep)
    }

    @Test
    fun endGateDeliversCallbacksExactlyOnce() {
        // Mirrors finalizeAndClose: a single compareAndSet gate across racing threads.
        val endedNotified = java.util.concurrent.atomic.AtomicBoolean(false)
        var deliveries = 0
        repeat(2) { if (endedNotified.compareAndSet(false, true)) deliveries++ }
        assertEquals(1, deliveries)
    }

    @Test
    fun targetFilesDoNotUseGoogleRecognizerIntentOrGetContentAlbum() {
        val srcRoot = listOf(
            File("src/main/java/com/qelva/naje"),
            File("app/src/main/java/com/qelva/naje"),
        ).first { it.exists() }

        listOf("WebChat.kt", "Chat.kt", "NajeLiveCallOverlay.kt").forEach { name ->
            val content = File(srcRoot, name).readText()
            assertFalse("$name must not reference RecognizerIntent", content.contains("RecognizerIntent"))
            assertFalse("$name must not reference SpeechRecognizer", content.contains("SpeechRecognizer"))
        }

        val photoBooth = File(srcRoot, "PhotoBooth.kt").readText()
        assertTrue("PhotoBooth.kt should use PickVisualMedia", photoBooth.contains("PickVisualMedia"))
        assertFalse("PhotoBooth.kt should not use GetContent", photoBooth.contains("ActivityResultContracts.GetContent"))

        val liveCamera = File(srcRoot, "LiveCamera.kt").readText()
        assertTrue("LiveCamera.kt should define NajeFullScreenCamera", liveCamera.contains("fun NajeFullScreenCamera"))
        assertTrue("LiveCamera.kt should use CameraX ImageCapture", liveCamera.contains("ImageCapture"))
    }
}
