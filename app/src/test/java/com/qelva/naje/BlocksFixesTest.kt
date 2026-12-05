package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BlocksFixesTest {
    private fun form(vararg fields: JSONObject) = JSONArray(fields.toList())

    private fun field(id: String?, label: String, required: Boolean) =
        JSONObject().put("label", label).put("required", required)
            .also { if (id != null) it.put("id", id) }

    @Test fun askFieldIdUsesExplicitIdOrPositionalFallback() {
        assertEquals("name", askFieldId(JSONObject().put("id", "name"), 0))
        assertEquals("f0", askFieldId(JSONObject().put("label", "x"), 0))
        assertEquals("f2", askFieldId(JSONObject().put("label", "x"), 2))
        assertEquals("f0", askFieldId(null, 0))
    }

    @Test fun askFormMissingRequiredIdLessFieldIsAnswerable() {
        val fields = form(field(null, "العمر", true))
        assertTrue(askFormMissing(fields, emptyMap()))
        assertFalse(askFormMissing(fields, mapOf("f0" to "٢٠")))
    }

    @Test fun askFormMissingMixedFields() {
        val fields = form(
            field("name", "الاسم", true),
            field(null, "ملاحظة", false),
        )
        assertTrue(askFormMissing(fields, emptyMap()))
        assertTrue(askFormMissing(fields, mapOf("f1" to "x")))
        assertFalse(askFormMissing(fields, mapOf("name" to "ناجي")))
        assertFalse(askFormMissing(fields, mapOf("name" to "ناجي", "f1" to "hi")))
    }

    private fun quiz(vararg qs: JSONObject) = JSONArray(qs.toList())

    private fun q(text: String, vararg options: String, answer: Int) =
        JSONObject().put("q", text)
            .put("options", JSONArray(options.toList()))
            .put("answer", answer)

    @Test fun quizAnswerIndexPrefersAnswerThenIndexThenZero() {
        assertEquals(2, quizAnswerIndex(JSONObject().put("answer", 2).put("answer_index", 0)))
        assertEquals(1, quizAnswerIndex(JSONObject().put("answer_index", 1)))
        assertEquals(0, quizAnswerIndex(JSONObject()))
        assertEquals(0, quizAnswerIndex(null))
    }

    @Test fun quizMistakesListsOnlyWrongWithResolvedText() {
        val qs = quiz(
            q("عاصمة الأردن؟", "عمّان", "إربد", "العقبة", answer = 0),
            q("2+2؟", "3", "4", "5", answer = 1),
        )
        val mistakes = quizMistakes(qs, mapOf(0 to 2, 1 to 1))
        assertEquals(1, mistakes.size)
        assertEquals(1, mistakes[0].number)
        assertEquals("عاصمة الأردن؟", mistakes[0].question)
        assertEquals("العقبة", mistakes[0].yours)
        assertEquals("عمّان", mistakes[0].correct)
    }

    @Test fun quizMistakesEmptyWhenAllCorrect() {
        val qs = quiz(q("2+2؟", "3", "4", answer = 1))
        assertTrue(quizMistakes(qs, mapOf(0 to 1)).isEmpty())
    }

    @Test fun quizMistakesCapsEntries() {
        val qs = quiz(*(0 until 12).map { q("س$it", "أ", "ب", answer = 0) }.toTypedArray())
        val answers = (0 until 12).associateWith { 1 }
        assertEquals(10, quizMistakes(qs, answers).size)
        assertEquals(2, quizMistakes(qs, answers, max = 2).size)
    }

    @Test fun quizReviewMessageHasScoreAndMistakeDetails() {
        val qs = quiz(
            q("عاصمة الأردن؟", "عمّان", "إربد", answer = 0),
            q("2+2؟", "3", "4", answer = 1),
        )
        val ar = quizReviewMessage(qs, mapOf(0 to 1, 1 to 1), score = 1, en = false)
        assertTrue(ar.contains("(1/2)"))
        assertTrue(ar.contains("عاصمة الأردن؟"))
        assertTrue(ar.contains("إجابتي: إربد"))
        assertTrue(ar.contains("الصحيحة: عمّان"))
        assertFalse(ar.contains("2+2؟"))
        val en = quizReviewMessage(qs, mapOf(0 to 1, 1 to 1), score = 1, en = true)
        assertTrue(en.contains("(1/2)"))
        assertTrue(en.contains("my answer:"))
        assertTrue(en.contains("correct:"))
    }

    @Test fun quizReviewMessageAllCorrectMentionsNoMistakes() {
        val qs = quiz(q("2+2؟", "3", "4", answer = 1))
        assertTrue(quizReviewMessage(qs, mapOf(0 to 1), score = 1, en = false).contains("صحيحة"))
        assertTrue(quizReviewMessage(qs, mapOf(0 to 1), score = 1, en = true).contains("everything right"))
    }

    @Test fun stageInlineFreshOnlyAfterResetSinceLastClose() {
        assertFalse(stageInlineFresh(reset = 0, syncAtReset = 0, closeSync = 0))
        assertTrue(stageInlineFresh(reset = 1, syncAtReset = 0, closeSync = 0))
        assertFalse(stageInlineFresh(reset = 1, syncAtReset = 0, closeSync = 1))
        assertTrue(stageInlineFresh(reset = 2, syncAtReset = 1, closeSync = 1))
    }

    @Test fun stageFullFreshOnlyWhenResetAfterDialogOpened() {
        assertFalse(stageFullFresh(reset = 1, resetAtOpen = 1))
        assertTrue(stageFullFresh(reset = 2, resetAtOpen = 1))
        assertFalse(stageFullFresh(reset = 0, resetAtOpen = 0))
    }
}
