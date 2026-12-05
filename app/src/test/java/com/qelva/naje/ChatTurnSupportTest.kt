package com.qelva.naje

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChatTurnSupportTest {

    @Test
    fun jobCancellationIsDetectedAndRethrown() {
        val cancel = CancellationException("stopped")
        assertTrue(cancel.isJobCancellation())
        try {
            cancel.rethrowIfJobCancelled()
            fail("expected rethrow")
        } catch (e: CancellationException) {
            assertEquals("stopped", e.message)
        }
        val timeout = kotlinx.coroutines.runBlocking {
            runCatching {
                kotlinx.coroutines.withTimeout(1) { kotlinx.coroutines.delay(50) }
            }.exceptionOrNull()
        }
        assertTrue(timeout is TimeoutCancellationException)
        assertFalse(timeout!!.isJobCancellation())
        timeout.rethrowIfJobCancelled()
    }

    @Test
    fun runCatchingCancellableRethrowsJobCancelAndCapturesTimeout() {
        try {
            runCatchingCancellable<Unit> { throw CancellationException("user-stop") }
            fail("expected rethrow")
        } catch (e: CancellationException) {
            assertEquals("user-stop", e.message)
        }
        val timed = runCatchingCancellable<Unit> {
            kotlinx.coroutines.runBlocking {
                kotlinx.coroutines.withTimeout(1) { kotlinx.coroutines.delay(50) }
            }
        }
        assertTrue(timed.isFailure)
        assertTrue(timed.exceptionOrNull() is TimeoutCancellationException)
        assertEquals(7, runCatchingCancellable { 7 }.getOrNull())
        assertTrue(runCatchingCancellable<Unit> { error("boom") }.isFailure)
    }

    @Test
    fun pathAndUrlEncodingRejectTraversal() {
        assertEquals("photo.png", sanitizeArtifactFileName("../../shared_prefs/photo.png"))
        assertEquals("notes.pdf", sanitizeArtifactFileName("..\\..\\notes.pdf"))
        assertEquals("naje-file.pdf", sanitizeArtifactFileName(".."))
        assertEquals("naje-file.pdf", sanitizeArtifactFileName("///"))
        assertEquals("hello_world.txt", sanitizeArtifactFileName("hello world.txt"))
        assertEquals("naje-file.pdf", sanitizeArtifactFileName("   "))
        assertTrue(sanitizeArtifactFileName("a".repeat(200)).length <= 120)

        val dir = File.createTempFile("naje-docs", "dir").apply {
            delete()
            mkdirs()
        }
        try {
            val ok = resolveSafeFile(dir, "report.pdf")
            assertTrue(ok.canonicalPath.startsWith(dir.canonicalPath + File.separator))
            assertEquals("report.pdf", ok.name)
            val escaped = resolveSafeFile(dir, "../../shared_prefs/evil.xml")
            assertEquals("evil.xml", escaped.name)
            assertTrue(escaped.canonicalPath.startsWith(dir.canonicalPath + File.separator))
        } finally {
            dir.deleteRecursively()
        }

        assertEquals("/api/artifacts/abc%2F..%2Fdef", artifactDownloadPath("abc/../def"))
        assertEquals("/api/agent/missions/m%201/cancel", agentMissionCancelPath("m 1"))
        assertEquals("/api/bot/approvals/apr_1", agentApprovalHttpPath("apr_1"))
    }

    @Test
    fun attachmentPayloadKeepsUrlFileIdAndTextSnippet() {
        val text = Attachment(
            name = "notes.md",
            mime = "text/markdown",
            bytes = "hello body".toByteArray(),
            uploadedUrl = "https://cdn.example/notes.md",
            fileId = "file_1",
        )
        val src = attachmentAsSource(text, "fallback")
        assertEquals("notes.md", src.getString("title"))
        assertEquals("file", src.getString("type"))
        assertEquals("text/markdown", src.getString("mimeType"))
        assertEquals("https://cdn.example/notes.md", src.getString("url"))
        assertEquals("file_1", src.getString("fileId"))
        assertEquals("hello body", src.getString("snippet"))

        val img = Attachment(
            name = "shot.png",
            mime = "image/png",
            bytes = ByteArray(4),
            uploadedUrl = "https://cdn.example/shot.png",
            fileId = "file_2",
        )
        val imgSrc = attachmentAsSource(img, "shot.png · image/png · 0 KB")
        assertEquals("image", imgSrc.getString("type"))
        assertEquals("https://cdn.example/shot.png", imgSrc.getString("snippet"))
        assertEquals("https://cdn.example/shot.png", imgSrc.getString("url"))

        val note = attachmentMemoryNote(img)
        assertNotNull(note)
        assertTrue(note!!.contains("https://cdn.example/shot.png"))
        assertTrue(note.contains("file_2"))
    }

    @Test
    fun developerChatImagesCapAtFourAndSkipNonImages() {
        fun img(n: String) = Attachment(n, "image/jpeg", byteArrayOf(1, 2, 3))
        fun pdf(n: String) = Attachment(n, "application/pdf", byteArrayOf(9), uploadedUrl = "https://cdn.example/$n", fileId = "id-$n")
        val pending = listOf(pdf("a.pdf"), img("1.jpg"), img("2.jpg"), img("3.jpg"), img("4.jpg"), img("5.jpg"))
        val images = developerChatImages(pending, max = 4)
        assertEquals(4, images.length())
        assertTrue(images.getString(0).startsWith("data:image/jpeg;base64,"))
        val notes = developerChatFileNotes(pending)
        assertTrue(notes.contains("a.pdf"))
        assertTrue(notes.contains("https://cdn.example/a.pdf"))
        assertFalse(notes.contains("1.jpg"))
    }

    @Test
    fun billingActionOpensPayGateForInsufficientAnd402() {
        val ins = Insufficient.parse(
            JSONObject()
                .put("code", Insufficient.CODE)
                .put("estimate_points", 12)
                .put("balance_points", 1)
                .put("message_ar", "رصيدك ما بكفي")
                .put("message_en", "Not enough points"),
        )
        assertNotNull(ins)
        val fromIns = chatBillingAction(ApiError(ins!!.message, 402, Insufficient.CODE, insufficient = ins))
        assertNotNull(fromIns.insufficient)
        assertEquals(12.0, fromIns.insufficient!!.estimate, 0.01)

        val locked = chatBillingAction(ApiError("feature_locked", 403))
        assertTrue(locked.locked)
        assertNull(locked.insufficient)

        val other = chatBillingAction(ApiError("nope", 500))
        assertFalse(other.locked)
        assertNull(other.insufficient)
    }

    @Test
    fun auditRetrySumsBothAttemptsAndSkipsDuplicates() {
        val first = JSONObject().put("pointsDeducted", 4.5)
        val retry = JSONObject().put("pointsDeducted", 3.0)
        assertEquals(7.5, sumAuditRetryPoints(first, retry), 0.001)
        val dup = JSONObject().put("pointsDeducted", 4.5).put("duplicate", true)
        assertEquals(3.0, sumAuditRetryPoints(dup, retry), 0.001)
        assertEquals(0.0, pointsDeductedFromTool(JSONObject()), 0.0)
        assertEquals(0.0, pointsDeductedFromTool(JSONObject().put("pointsDeducted", 0)), 0.0)
    }

    @Test
    fun jsonStringListSkipsBlanksAndSteerPatchAppends() {
        val arr = JSONArray().put("one").put("").put("two")
        assertEquals(listOf("one", "two"), jsonStringList(arr))
        val patch = persistSteerPatch(null, "كبّر العنوان", at = 42L)
        assertEquals(42L, patch.getLong("updatedAt"))
        assertEquals("كبّر العنوان", patch.getJSONArray("steer").getJSONObject(0).getString("text"))
        val again = persistSteerPatch(patch.getJSONArray("steer"), "second", at = 99L)
        assertEquals(2, again.getJSONArray("steer").length())
    }

    @Test
    fun approvalDecisionMapsToBotAllowAlwaysDeny() {
        assertEquals("allow", agentApprovalDecisionWire(AgentApprovalChoice.ONCE))
        assertEquals("allow_always", agentApprovalDecisionWire(AgentApprovalChoice.PROJECT))
        assertEquals("deny", agentApprovalDecisionWire(AgentApprovalChoice.DENY))
        assertEquals("allow_always", agentApprovalDecisionBody(AgentApprovalChoice.PROJECT).getString("decision"))
    }

    @Test
    fun drainHeldJoinsPendingLines() {
        assertEquals("a\nb", drainHeldText(listOf("a", "b")))
        assertEquals("", drainHeldText(emptyList()))
    }

    @Test
    fun userFacingTextScrubsVendorNames() {
        val raw = "Gemini 2.5 failed at Vertex AI"
        val cleaned = userFacingText(raw)
        assertFalse(cleaned.contains("Gemini", ignoreCase = false))
        assertFalse(cleaned.contains("Vertex"))
        assertTrue(cleaned.contains("Naje"))
    }

    @Test
    fun compactSourcesKeepsUrlFileIdAndMime() {
        val src = listOf(
            JSONObject()
                .put("title", "shot.png")
                .put("type", "image")
                .put("url", "https://cdn.example/shot.png")
                .put("fileId", "file_9")
                .put("mimeType", "image/png")
                .put("content", ""),
        )
        val o = compactSources(src, "media").getJSONObject(0)
        assertEquals("https://cdn.example/shot.png", o.getString("url"))
        assertEquals("file_9", o.getString("fileId"))
        assertEquals("image/png", o.getString("mimeType"))
        assertEquals("image", o.getString("type"))
    }

    @Test
    fun buildPlanStepsSkipsMalformedRows() {
        val stepsJ = JSONArray()
            .put("not-an-object")
            .put(
                JSONObject()
                    .put("title", "بناء الموقع")
                    .put("tools", JSONArray().put("bad").put(JSONObject().put("name", "fullstack_engineer").put("title", "بناء"))),
            )
        val (w, list) = buildPlanSteps(stepsJ, { i -> "خطوة $i" }, "أداة")
        assertEquals(1, list.size)
        assertEquals("بناء الموقع", list[0].title)
        assertEquals(listOf("بناء"), list[0].tools)
        val tcs = w.getJSONObject(0).getJSONArray("toolCalls")
        assertEquals(1, tcs.length())
        assertEquals("fullstack_engineer", tcs.getJSONObject(0).getString("name"))
    }

    @Test
    fun turnProposalAndClarifyRepliesAreOptional() {
        val empty = JSONObject()
        assertNull(turnProposal(empty))
        assertTrue(clarifyQuickReplies(empty).isEmpty())
        val r = JSONObject()
            .put("proposal", JSONObject().put("missionTitle", "موقع"))
            .put("suggestedQuickReplies", JSONArray().put("نعم").put("").put("لا"))
        assertEquals("موقع", turnProposal(r)!!.getString("missionTitle"))
        assertEquals(listOf("نعم", "لا"), clarifyQuickReplies(r))
    }

    @Test
    fun retryableNetworkErrorOnlyForTransportFailures() {
        assertTrue(isRetryableNetworkError(ApiError("net", -1)))
        assertFalse(isRetryableNetworkError(ApiError("denied", 401)))
        assertFalse(isRetryableNetworkError(ApiError("balance", 402, Insufficient.CODE)))
        assertFalse(isRetryableNetworkError(ApiError("server says no")))
        assertFalse(isRetryableNetworkError(ApiError("boom", 500)))
        assertTrue(isRetryableNetworkError(java.net.SocketTimeoutException("timed out")))
        assertTrue(isRetryableNetworkError(java.io.IOException("reset")))
        assertFalse(isRetryableNetworkError(CancellationException("user-stop")))
        assertFalse(isRetryableNetworkError(RuntimeException("boom")))
        val timed = kotlinx.coroutines.runBlocking {
            runCatching { kotlinx.coroutines.withTimeout(1) { kotlinx.coroutines.delay(50) } }.exceptionOrNull()
        }
        assertTrue(timed is TimeoutCancellationException)
        assertTrue(isRetryableNetworkError(timed!!))
    }

    @Test
    fun drainSteerConsumesOnceAcrossBothQueues() {
        val steer = mutableListOf("a", "b")
        val held = mutableListOf("a", "b")
        assertEquals(listOf("a", "b"), drainSteer(steer, held))
        assertTrue(steer.isEmpty())
        assertTrue(held.isEmpty())
        assertEquals(emptyList<String>(), drainSteer(steer, held))
        val steer2 = mutableListOf("x")
        val held2 = mutableListOf("x", "keep")
        assertEquals(listOf("x"), drainSteer(steer2, held2))
        assertEquals(listOf("keep"), held2)
    }

    @Test
    fun converseTurnOnlyForPlainFirstAttemptShortChat() {
        assertTrue(shouldUseConverseTurn(null, true, 3, 40, false))
        assertTrue(shouldUseConverseTurn(null, true, 2, 160, false))
        assertFalse(shouldUseConverseTurn("build", true, 3, 40, false))
        assertFalse(shouldUseConverseTurn("agent", true, 3, 40, false))
        assertFalse(shouldUseConverseTurn("developer", true, 3, 40, false))
        assertFalse(shouldUseConverseTurn("source", true, 3, 40, false))
        assertFalse(shouldUseConverseTurn(null, true, 3, 40, true))
        assertFalse(shouldUseConverseTurn(null, false, 3, 40, false))
        assertFalse(shouldUseConverseTurn(null, true, 1, 40, false))
        assertFalse(shouldUseConverseTurn(null, true, 3, 161, false))
    }

    @Test
    fun agentPlanModeNeverAutoExecutes() {
        assertEquals("plan_first", agentIntentForMode("خطة", true, true, "خطة", "تنفيذ"))
        assertEquals("plan_first", agentIntentForMode("Plan", true, true, "Plan", "Execute"))
        assertEquals("execute", agentIntentForMode("تنفيذ", true, true, "خطة", "تنفيذ"))
        assertEquals("execute", agentIntentForMode("Execute", true, false, "Plan", "Execute"))
        assertEquals("plan_first", agentIntentForMode("Execute", false, false, "Plan", "Execute"))
        assertEquals("converse", agentIntentForMode("محادثة", true, true, "خطة", "تنفيذ"))
        assertFalse(agentAutoExec(true, "خطة", "تنفيذ"))
        assertFalse(agentAutoExec(true, "Plan", "Execute"))
        assertTrue(agentAutoExec(true, "تنفيذ", "تنفيذ"))
        assertTrue(agentAutoExec(true, "Execute", "Execute"))
        assertFalse(agentAutoExec(false, "Execute", "Execute"))
    }

    @Test
    fun missionProgressKeyTracksUpdatedAtAndDoneSteps() {
        fun doc(at: Long, vararg status: String): JSONObject {
            val steps = JSONArray()
            status.forEach { steps.put(JSONObject().put("status", it)) }
            return JSONObject().put("updatedAt", at).put("steps", steps)
        }
        assertEquals(1000L to 1, missionProgressKey(doc(1000, "completed", "running")))
        assertEquals(1000L to 2, missionProgressKey(doc(1000, "completed", "completed")))
        assertEquals(2000L to 1, missionProgressKey(doc(2000, "completed", "running")))
    }

    @Test
    fun remoteMessageKnownMatchesByIdThenText() {
        val ids = setOf("m1")
        val texts = setOf("hello")
        assertTrue(isRemoteMessageKnown(ids, texts, "m1", "assistant", "other"))
        assertTrue(isRemoteMessageKnown(ids, texts, null, "assistant", "  hello  "))
        assertFalse(isRemoteMessageKnown(ids, texts, null, "assistant", "new reply"))
        assertFalse(isRemoteMessageKnown(ids, texts, null, "user", "hello"))
        assertFalse(isRemoteMessageKnown(ids, texts, null, "assistant", ""))
    }

    @Test
    fun buildViewUrlNeverWipedByNull() {
        assertEquals("https://live.example", nextBuildViewUrl("https://live.example", null, null, null))
        assertEquals("https://new.example", nextBuildViewUrl("https://live.example", "https://new.example", null, null))
        assertEquals("https://p.example", nextBuildViewUrl(null, null, "https://p.example", null))
        assertEquals("https://naje.qelva.site", nextBuildViewUrl(null, null, null, "https://naje.qelva.site"))
        assertNull(nextBuildViewUrl(null, null, null, null))
        assertEquals("https://live.example", nextBuildViewUrl("https://live.example", "", "  ", null))
    }

    @Test
    fun composerStopFaceAndReady() {
        assertEquals("stop", composerFace(false, false, true))
        assertEquals("talk", composerFace(true, false, false))
        assertEquals("go", composerFace(false, true, false))
        assertEquals("idle", composerFace(false, false, false))
        assertTrue(composerReady(true, false, false))
        assertFalse(composerReady(true, false, true))
        assertFalse(composerReady(true, true, false))
        assertFalse(composerReady(false, false, false))
    }

    @Test
    fun tagRemoteIdStoresOnMatchOnly() {
        val msgs = mutableListOf(Msg("user", "hi"), Msg("assistant", "hello"))
        assertTrue(tagRemoteId(msgs, msgs[0].id, "srv-1"))
        assertEquals("srv-1", msgs[0].remoteId)
        assertFalse(tagRemoteId(msgs, 12345L, "srv-x"))
        assertFalse(tagRemoteId(msgs, msgs[1].id, null))
        assertFalse(tagRemoteId(msgs, msgs[1].id, ""))
        assertNull(msgs[1].remoteId)
    }

    @Test
    fun buildFilePayloadPrefersUploadedReference() {
        val withUrl = buildFilePayload("a.pdf", "application/pdf", "https://cdn/a.pdf", "file_1", "data:...big...")
        assertEquals("https://cdn/a.pdf", withUrl.getString("url"))
        assertEquals("file_1", withUrl.getString("fileId"))
        assertFalse(withUrl.has("data"))
        val bare = buildFilePayload("b.txt", "text/plain", null, null, "data:text/plain;base64,xx")
        assertEquals("data:text/plain;base64,xx", bare.getString("data"))
    }

    @Test
    fun attachmentPrefersCachedExcerpt() {
        val a = Attachment("n.md", "text/markdown", "live body".toByteArray(), excerpt = "cached note")
        assertEquals("cached note", attachmentMemoryNote(a))
        assertEquals("cached note", attachmentAsSource(a, "fallback").getString("snippet"))
    }

    @Test
    fun resolveUniqueFileNeverOverwrites() {
        val dir = File.createTempFile("naje-uniq", "dir").apply { delete(); mkdirs() }
        try {
            val first = resolveUniqueFile(dir, "report.pdf")
            assertEquals("report.pdf", first.name)
            first.writeText("v1")
            val second = resolveUniqueFile(dir, "report.pdf")
            assertEquals("report-1.pdf", second.name)
            assertTrue(second.canonicalPath.startsWith(dir.canonicalPath + File.separator))
            second.writeText("v2")
            assertEquals("v1", File(dir, "report.pdf").readText())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun missionStepFromJsonUsesOptAndMapsStatus() {
        val running = missionStepFromJson(
            JSONObject()
                .put("title", "بناء")
                .put("status", "in_progress")
                .put(
                    "toolCalls",
                    JSONArray().put(JSONObject().put("title", "fullstack_engineer").put("output", "ok")),
                ),
        )
        assertEquals("running", running.status)
        assertEquals("ok", running.output)
        val skip = missionStepFromJson(JSONObject().put("title", "x").put("toolCalls", JSONArray().put("nope")))
        assertEquals("pending", skip.status)
        assertTrue(skip.tools.none { it.isNotBlank() } || skip.tools.all { it.isEmpty() })
    }
}
