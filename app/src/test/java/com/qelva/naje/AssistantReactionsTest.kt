package com.qelva.naje

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * D7 (Refs #85): pure reaction model — grouping, web toggle semantics
 * (same emoji clears, another replaces), tolerant server parsing, and
 * optimistic rollback. No network, no Compose.
 */
@RunWith(RobolectricTestRunner::class)
class AssistantReactionsTest {

    // ── Picker / normalization ───────────────────────────────────────────

    @Test
    fun pickerStartsWithRequiredFive() {
        assertEquals(
            listOf("👍", "❤️", "🎉", "✅", "😂"),
            REACTION_PICKER_EMOJI.take(5),
        )
    }

    @Test
    fun normalizeRejectsWordsAndBlanks() {
        assertEquals("👍", normalizeReactionEmoji(" 👍 "))
        assertNull(normalizeReactionEmoji(""))
        assertNull(normalizeReactionEmoji(null))
        assertNull(normalizeReactionEmoji("null"))
        assertNull(normalizeReactionEmoji("hello"))
        assertNull(normalizeReactionEmoji("a1"))
    }

    // ── Grouping ─────────────────────────────────────────────────────────

    @Test
    fun groupingMergesCountsAndMine() {
        val grouped = groupReactions(
            listOf(
                MessageReaction("👍", 2, mine = false),
                MessageReaction("❤️", 1, mine = true),
                MessageReaction("👍", 3, mine = true),
                MessageReaction("🎉", 0, mine = false),
                MessageReaction("word", 5, mine = false),
            ),
        )
        assertEquals(
            listOf(
                MessageReaction("👍", 5, mine = true),
                MessageReaction("❤️", 1, mine = true),
            ),
            grouped,
        )
    }

    @Test
    fun groupingTreatsVariationSelectorsAsSameEmoji() {
        val grouped = groupReactions(
            listOf(MessageReaction("❤", 1), MessageReaction("❤️", 2, mine = true)),
        )
        assertEquals(1, grouped.size)
        assertEquals(3, grouped[0].count)
        assertTrue(grouped[0].mine)
    }

    // ── Toggle semantics (web: same clears, different replaces) ─────────

    @Test
    fun toggleAddsNewReaction() {
        assertEquals(
            listOf(MessageReaction("👍", 1, mine = true)),
            toggleReaction(emptyList(), "👍"),
        )
    }

    @Test
    fun toggleSameEmojiClearsOnlyMine() {
        val current = listOf(MessageReaction("👍", 3, mine = true))
        assertEquals(
            listOf(MessageReaction("👍", 2, mine = false)),
            toggleReaction(current, "👍"),
        )
        assertEquals(
            emptyList<MessageReaction>(),
            toggleReaction(listOf(MessageReaction("👍", 1, mine = true)), "👍"),
        )
    }

    @Test
    fun toggleDifferentEmojiReplacesMine() {
        val current = listOf(
            MessageReaction("👍", 2, mine = true),
            MessageReaction("🎉", 1, mine = false),
        )
        assertEquals(
            listOf(
                MessageReaction("👍", 1, mine = false),
                MessageReaction("🎉", 2, mine = true),
            ),
            toggleReaction(current, "🎉"),
        )
    }

    @Test
    fun toggleJoinsExistingEmoji() {
        val current = listOf(MessageReaction("😂", 4, mine = false))
        assertEquals(
            listOf(MessageReaction("😂", 5, mine = true)),
            toggleReaction(current, "😂"),
        )
    }

    @Test
    fun toggleInvalidEmojiIsNoOp() {
        val current = listOf(MessageReaction("👍", 1, mine = true))
        assertEquals(current, toggleReaction(current, "hello"))
    }

    // ── Optimistic rollback ──────────────────────────────────────────────

    @Test
    fun rollbackRestoresPrevious() {
        val previous = listOf(MessageReaction("👍", 2, mine = false))
        val toggle = optimisticToggle(previous, "❤️")
        assertEquals(previous, toggle.previous)
        assertEquals(previous, rollbackToggle(toggle.optimistic, toggle))
    }

    @Test
    fun rollbackDoesNotClobberNewerValue() {
        val toggle = optimisticToggle(emptyList(), "👍")
        val newer = listOf(MessageReaction("🎉", 1, mine = true))
        assertEquals(newer, rollbackToggle(newer, toggle))
    }

    @Test
    fun routeMissingCodes() {
        assertTrue(isReactionsRouteMissing(404))
        assertTrue(isReactionsRouteMissing(405))
        assertTrue(isReactionsRouteMissing(501))
        assertFalse(isReactionsRouteMissing(500))
        assertFalse(isReactionsRouteMissing(null))
    }

    // ── Parser: tolerated shapes ─────────────────────────────────────────

    @Test
    fun parseArrayOfObjects() {
        val parsed = parseReactionsValue(
            JSONArray("""[{"emoji":"👍","count":3,"mine":true},{"emoji":"❤️","count":1}]"""),
        )
        assertEquals(
            listOf(
                MessageReaction("👍", 3, mine = true),
                MessageReaction("❤️", 1, mine = false),
            ),
            parsed,
        )
    }

    @Test
    fun parseArrayOfStringsAndUsers() {
        assertEquals(
            listOf(MessageReaction("👍"), MessageReaction("🎉")),
            parseReactionsValue(JSONArray("""["👍","🎉","junk"]""")),
        )
        val withUsers = parseReactionsValue(
            JSONArray("""[{"emoji":"😂","users":["u1","me","u2"]}]"""),
        )
        assertEquals(listOf(MessageReaction("😂", 3, mine = true)), withUsers)
    }

    @Test
    fun parseMapShapes() {
        assertEquals(
            listOf(
                MessageReaction("👍", 2, mine = false),
                MessageReaction("❤️", 1, mine = true),
            ),
            parseReactionsValue(JSONObject("""{"👍":2,"❤️":true}""")),
        )
        assertEquals(
            listOf(MessageReaction("🎉", 4, mine = true)),
            parseReactionsValue(JSONObject("""{"🎉":{"count":4,"mine":true}}""")),
        )
    }

    @Test
    fun parseSingularAndAbsent() {
        assertEquals(listOf(MessageReaction("👍")), parseReactionsValue("👍"))
        assertEquals(emptyList<MessageReaction>(), parseReactionsValue(null))
        assertEquals(emptyList<MessageReaction>(), parseReactionsValue(""))
        assertEquals(emptyList<MessageReaction>(), parseReactionsValue(JSONObject()))
    }

    // ── Parser: task split ───────────────────────────────────────────────

    @Test
    fun oldTaskWithoutReactionsParsesEmpty() {
        val (user, assistant) = parseTaskReactions(
            JSONObject("""{"id":"t1","goal":"hi","status":"completed","note":"done"}"""),
        )
        assertTrue(user.isEmpty())
        assertTrue(assistant.isEmpty())
    }

    @Test
    fun explicitPerTargetKeys() {
        val (user, assistant) = parseTaskReactions(
            JSONObject(
                """{"userReactions":[{"emoji":"👍","count":1,"mine":true}],
                    "assistantReactions":[{"emoji":"🎉","count":2}]}""",
            ),
        )
        assertEquals(listOf(MessageReaction("👍", 1, mine = true)), user)
        assertEquals(listOf(MessageReaction("🎉", 2, mine = false)), assistant)
    }

    @Test
    fun reactionsContainerMapSplitsTargets() {
        val (user, assistant) = parseTaskReactions(
            JSONObject("""{"reactions":{"user":{"👍":1},"assistant":{"❤️":2}}}"""),
        )
        assertEquals(listOf(MessageReaction("👍", 1)), user)
        assertEquals(listOf(MessageReaction("❤️", 2)), assistant)
    }

    @Test
    fun reactionsArrayItemsCarryTarget() {
        val (user, assistant) = parseTaskReactions(
            JSONObject(
                """{"reactions":[
                    {"emoji":"👍","target":"user","count":1,"mine":true},
                    {"emoji":"✅","target":"assistant","count":1,"mine":true},
                    {"emoji":"😂","count":5}]}""",
            ),
        )
        assertEquals(listOf(MessageReaction("👍", 1, mine = true)), user)
        assertEquals(
            listOf(
                MessageReaction("✅", 1, mine = true),
                MessageReaction("😂", 5, mine = false),
            ),
            assistant,
        )
    }

    @Test
    fun bareReactionsBelongToAssistantAndSingularToUser() {
        val (_, assistant) = parseTaskReactions(
            JSONObject("""{"reactions":[{"emoji":"🔥","count":1,"mine":true}]}"""),
        )
        assertEquals(listOf(MessageReaction("🔥", 1, mine = true)), assistant)

        // Converse-style: the assistant reacted to the user's message.
        val (user, _) = parseTaskReactions(JSONObject("""{"reaction":"🙏"}"""))
        assertEquals(listOf(MessageReaction("🙏", 1, mine = false)), user)
    }

    @Test
    fun myReactionMarksMineOnAssistant() {
        val (_, assistant) = parseTaskReactions(
            JSONObject(
                """{"reactions":[{"emoji":"👍","count":3}],"myReaction":"👍"}""",
            ),
        )
        assertEquals(listOf(MessageReaction("👍", 3, mine = true)), assistant)

        val (_, added) = parseTaskReactions(JSONObject("""{"myReaction":"🎉"}"""))
        assertEquals(listOf(MessageReaction("🎉", 1, mine = true)), added)
    }

    // ── Parser: toggle response ──────────────────────────────────────────

    @Test
    fun responseWithoutReactionDataIsNull() {
        assertNull(parseReactionResponse(JSONObject("""{"ok":true}"""), ReactionTarget.ASSISTANT))
    }

    @Test
    fun responseExtractsTargetList() {
        val json = JSONObject(
            """{"reactions":{"user":{"👍":1},"assistant":{"❤️":2}}}""",
        )
        assertEquals(
            listOf(MessageReaction("👍", 1)),
            parseReactionResponse(json, ReactionTarget.USER),
        )
        assertEquals(
            listOf(MessageReaction("❤️", 2)),
            parseReactionResponse(json, ReactionTarget.ASSISTANT),
        )
        // Explicit empty list is authoritative (reaction cleared server-side).
        assertEquals(
            emptyList<MessageReaction>(),
            parseReactionResponse(
                JSONObject("""{"assistantReactions":[]}"""),
                ReactionTarget.ASSISTANT,
            ),
        )
    }

    @Test
    fun botTaskParserCarriesReactionsAndOldTasksStayEmpty() {
        val task = JSONObject(
            """{"id":"t9","goal":"g","status":"completed","note":"n",
                "assistantReactions":[{"emoji":"✅","count":1,"mine":true}]}""",
        ).toBotTask()
        assertTrue(task.userReactions.isEmpty())
        assertEquals(listOf(MessageReaction("✅", 1, mine = true)), task.assistantReactions)

        val old = JSONObject("""{"id":"t1","goal":"g","status":"completed"}""").toBotTask()
        assertTrue(old.userReactions.isEmpty() && old.assistantReactions.isEmpty())
    }
}
