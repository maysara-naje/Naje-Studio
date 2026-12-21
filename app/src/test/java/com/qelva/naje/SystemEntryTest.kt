package com.qelva.naje

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SystemEntryTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun reset() {
        ShareIntake.pending.value = null
        ShareIntake.armedToken = 0L
        SystemEntry.route.value = null
        SystemEntry.cameraEpoch = 0
        SystemEntry.memoryEpoch = 0
        DeepLink.pending.value = null
        File(ctx.cacheDir, "shared").deleteRecursively()
    }

    @Test fun shareTextBecomesDraftAndDoesNotSend() {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "مرحبا يا ناجي")
        val draft = ShareIntake.ingest(ctx, intent)
        assertEquals("مرحبا يا ناجي", draft?.text)
        assertTrue(draft?.files.orEmpty().isEmpty())
        assertFalse(ShareIntake.sendsAutomatically)
        SystemEntry.consume(ctx, intent)
        assertEquals("chat", SystemEntry.route.value?.kind)
        assertEquals("مرحبا يا ناجي", SystemEntry.route.value?.draft)
        assertNull(DeepLink.pending.value)
    }

    @Test fun shareClipTextWhenExtraMissing() {
        val clip = ClipData.newPlainText("t", "من الحافظة")
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
        intent.clipData = clip
        assertEquals("من الحافظة", ShareIntake.draftText(intent))
    }

    @Test fun shareImageCopiesIntoCacheAndSkipsOversize() {
        val small = File(ctx.cacheDir, "pic.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val big = File(ctx.cacheDir, "big.jpg")
        java.io.RandomAccessFile(big, "rw").use { it.setLength(ShareIntake.MAX_BYTES + 1) }
        val intent = Intent(Intent.ACTION_SEND).setType("image/*")
            .putExtra(Intent.EXTRA_STREAM, Uri.fromFile(small))
            .putExtra(Intent.EXTRA_TEXT, "صورة")
        val one = ShareIntake.ingest(ctx, intent)
        assertEquals("صورة", one?.text)
        assertEquals(1, one?.files?.size)
        val copied = File(ctx.cacheDir, "shared").walkTopDown().filter { it.isFile }.toList()
        assertEquals(1, copied.size)
        assertEquals(4, copied[0].length())

        reset()
        val huge = Intent(Intent.ACTION_SEND).setType("image/*").putExtra(Intent.EXTRA_STREAM, Uri.fromFile(big))
        assertNull(ShareIntake.ingest(ctx, huge))
        assertTrue(File(ctx.cacheDir, "shared").walkTopDown().none { it.isFile })
    }

    @Test fun shareMultipleKeepsSixAndIgnoresPlainView() {
        val uris = ArrayList<Uri>()
        repeat(8) { i ->
            val f = File(ctx.cacheDir, "f$i.txt").apply { writeText("x$i") }
            uris.add(Uri.fromFile(f))
        }
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).setType("text/plain")
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            .putExtra(Intent.EXTRA_TEXT, "مجموعة")
        val draft = ShareIntake.ingest(ctx, intent)
        assertEquals(6, draft?.files?.size)
        assertEquals(ShareIntake.MAX_FILES, File(ctx.cacheDir, "shared").walkTopDown().count { it.isFile })
        assertNull(ShareIntake.ingest(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("naje://chat"))))
    }

    @Test fun deepLinksRouteKnownHostsAndLeaveApprovalsAlone() {
        assertEquals("chat", SystemEntry.classify("naje://chat")?.kind)
        assertEquals("chat", SystemEntry.classify("naje://chat?new=1")?.kind)
        assertEquals("open-text", SystemEntry.classify("naje://chat?chat=abc")?.kind)
        assertEquals("abc", SystemEntry.classify("naje://chat?chat=abc")?.chatId)
        assertEquals("image", SystemEntry.classify("naje://chat?chat=abc&type=image")?.chatType)
        assertEquals("voice", SystemEntry.classify("naje://voice")?.kind)
        assertEquals("camera", SystemEntry.classify("naje://chat?camera=1", "camera")?.kind)
        assertEquals("imagine", SystemEntry.classify("naje://imagine")?.kind)
        assertEquals("settings", SystemEntry.classify("naje://settings")?.kind)
        assertEquals("memory", SystemEntry.classify("naje://memory")?.kind)
        assertEquals("bot", SystemEntry.classify("naje://bot")?.kind)
        assertNull(SystemEntry.classify("naje://bot/approvals/apr_901?botId=bot_a"))
        assertEquals("studio", SystemEntry.classify("naje://build")?.kind)
        assertEquals("build", SystemEntry.classify("naje://build")?.studio)
        assertEquals("https://naje-ai.qelvaai.com/build", SystemEntry.classify("naje://build")?.deepLink)
        assertEquals("studio", SystemEntry.classify("naje://agent?chat=c9")?.kind)
        assertTrue(SystemEntry.classify("naje://agent?chat=c9")?.deepLink.orEmpty().contains("chat=c9"))
        assertEquals("developer", SystemEntry.classify("naje://developer")?.studio)
        assertEquals("home", SystemEntry.classify("naje://nope")?.kind)
        assertEquals("chat", SystemEntry.classify("https://naje-ai.qelvaai.com/chat")?.kind)
        assertEquals("open-text", SystemEntry.classify("https://naje-ai.qelvaai.com/chat/c99")?.kind)
        assertEquals("c99", SystemEntry.classify("https://naje-ai.qelvaai.com/chat/c99")?.chatId)
        assertEquals("open-text", SystemEntry.classify("https://naje-ai.qelvaai.com/chat?chat=c2")?.kind)
        assertEquals("ignore", SystemEntry.classify("https://naje-ai.qelvaai.com/pricing")?.kind)
        assertEquals("ignore", SystemEntry.classify("https://naje-ai.qelvaai.com/chatty")?.kind)
        assertEquals("ignore", SystemEntry.classify("https://naje-ai.qelvaai.com/chats")?.kind)
        assertEquals("chat", SystemEntry.classify("https://naje-ai.qelvaai.com/chat/")?.kind)
        assertEquals("ignore", SystemEntry.classify("https://evil.example/chat")?.kind)
        assertNull(SystemEntry.classify(null, null))
        assertEquals("voice", SystemEntry.assistKind(true))
        assertEquals("focus", SystemEntry.assistKind(false))
    }

    @Test fun najeMeAppLinksRouteCorrectly() {
        assertEquals("home", SystemEntry.classify("https://naje.me/")?.kind)
        assertEquals("home", SystemEntry.classify("https://naje.me")?.kind)
        assertEquals("home", SystemEntry.classify("https://www.naje.me/")?.kind)
        assertEquals("home", SystemEntry.classify("https://www.naje.me")?.kind)
        assertEquals("chat", SystemEntry.classify("https://naje.me/chat")?.kind)
        assertEquals("open-text", SystemEntry.classify("https://naje.me/chat/c101")?.kind)
        assertEquals("c101", SystemEntry.classify("https://naje.me/chat/c101")?.chatId)
        assertEquals("open-text", SystemEntry.classify("https://www.naje.me/chat/c202")?.kind)
        assertEquals("c202", SystemEntry.classify("https://www.naje.me/chat/c202")?.chatId)
        assertEquals("ignore", SystemEntry.classify("https://some-site.naje.me/")?.kind)
        assertEquals("ignore", SystemEntry.classify("https://my-app.naje.me/chat")?.kind)

        // Cold start or onNewIntent consume with VIEW intent
        val homeIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://naje.me/"))
        SystemEntry.consume(ctx, homeIntent)
        assertEquals("home", SystemEntry.route.value?.kind)

        val chatIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://naje.me/chat/c303"))
        SystemEntry.consume(ctx, chatIntent)
        assertEquals("open-text", SystemEntry.route.value?.kind)
        assertEquals("c303", SystemEntry.route.value?.chatId)
    }

    @Test fun consumeRewritesStudioLinksAndDoesNotStealMissions() {
        val build = Intent(Intent.ACTION_VIEW, Uri.parse("naje://build"))
        build.putExtra("naje_link", "naje://build")
        SystemEntry.consume(ctx, build)
        assertEquals("https://naje-ai.qelvaai.com/build", DeepLink.pending.value)
        assertNull(SystemEntry.route.value)

        DeepLink.pending.value = "https://naje-ai.qelvaai.com/build?mission=m1"
        SystemEntry.consume(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://evil.example/chat")))
        assertEquals("https://naje-ai.qelvaai.com/build?mission=m1", DeepLink.pending.value)

        SystemEntry.consume(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("naje://voice")).putExtra("screen", "voice"))
        assertEquals("voice", SystemEntry.route.value?.kind)
        assertNull(DeepLink.pending.value)
    }

    @Test fun assistExtraOpensVoiceOnlyWhenMicAlreadyGranted() {
        val intent = Intent(Intent.ACTION_ASSIST).putExtra("screen", "chat").putExtra("assist", "1")
        SystemEntry.consume(ctx, intent)
        assertEquals("focus", SystemEntry.route.value?.kind)
        assertFalse(ShareIntake.sendsAutomatically)
    }

    @Test fun chatIdKeepsOriginalCase() {
        assertEquals("AbC123XyZ", SystemEntry.classify("https://naje-ai.qelvaai.com/chat/AbC123XyZ")?.chatId)
        assertEquals("open-text", SystemEntry.classify("https://naje-ai.qelvaai.com/chat/AbC123XyZ")?.kind)
        assertEquals("AbC123XyZ", SystemEntry.classify("naje://chat/AbC123XyZ")?.chatId)
        assertEquals("AbC123XyZ", SystemEntry.classify("naje://chat?chat=AbC123XyZ")?.chatId)
        // Head matching stays case-insensitive while the id keeps its case.
        assertEquals("open-text", SystemEntry.classify("https://naje-ai.qelvaai.com/CHAT/AbC123")?.kind)
        assertEquals("AbC123", SystemEntry.classify("https://naje-ai.qelvaai.com/CHAT/AbC123")?.chatId)
    }

    @Test fun nonHierarchicalAndForeignSchemesAreIgnored() {
        assertEquals("ignore", SystemEntry.classify("naje:chat")?.kind)
        assertEquals("ignore", SystemEntry.classify("mailto:someone@example.com")?.kind)
        assertEquals("ignore", SystemEntry.classify("tel:+123456")?.kind)
        assertEquals("ignore", SystemEntry.classify("content://media/external/images/1")?.kind)
        assertEquals("ignore", SystemEntry.classify("ftp://files.example/x")?.kind)
        assertNull(BotApprovalDeepLink.parseLink("naje:chat"))
        assertNull(BotApprovalDeepLink.parseLink("mailto:someone@example.com"))
    }

    @Test fun screenNewAndChatWithoutLinkOpenChat() {
        assertEquals("chat", SystemEntry.classify(null, "new")?.kind)
        assertEquals("chat", SystemEntry.classify(null, "chat")?.kind)
        assertEquals("chat", SystemEntry.classify("naje://chat?new=1", "new")?.kind)
        assertNull(SystemEntry.classify(null, null))
        assertNull(SystemEntry.classify(null, ""))
    }

    @Test fun chatLinkRoundTripsIdsWithArabicAndSymbols() {
        val id = "chat/abc&مرحبا?1"
        val link = SystemEntry.chatLink(id, "build")
        val routed = SystemEntry.classify(link)
        assertEquals("open-text", routed?.kind)
        assertEquals(id, routed?.chatId)
        assertEquals("build", routed?.chatType)
    }

    @Test fun aSecondShareKeepsEarlierCopiesReadable() {
        fun share(name: String): ShareDraft? {
            val f = File(ctx.cacheDir, name).apply { writeBytes(byteArrayOf(1, 2, 3)) }
            return ShareIntake.ingest(ctx, Intent(Intent.ACTION_SEND).setType("image/*").putExtra(Intent.EXTRA_STREAM, Uri.fromFile(f)))
        }
        assertNotNull(share("one.jpg"))
        val before = File(ctx.cacheDir, "shared").listFiles()!!.filter { it.isDirectory }.map { it.name }.toSet()
        assertEquals(1, before.size)
        assertNotNull(share("two.jpg"))
        val after = File(ctx.cacheDir, "shared").listFiles()!!.filter { it.isDirectory }.map { it.name }.toSet()
        assertTrue(after.containsAll(before))
    }

    @Test fun shareFoldersArePrunedToTheRecentFew() {
        repeat(ShareIntake.KEPT_SHARE_DIRS + 3) { i ->
            val f = File(ctx.cacheDir, "p$i.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            ShareIntake.ingest(ctx, Intent(Intent.ACTION_SEND).setType("image/*").putExtra(Intent.EXTRA_STREAM, Uri.fromFile(f)))
        }
        val dirs = File(ctx.cacheDir, "shared").listFiles()!!.count { it.isDirectory }
        assertEquals(ShareIntake.KEPT_SHARE_DIRS, dirs)
    }
}
