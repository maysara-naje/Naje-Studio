package com.qelva.naje

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class BotPagesTest {

    @Test
    fun p10FeatureFlagsDefaultOffAndRespectExplicitOverrides() {
        assertFalse(BotFeatureFlags.isPagesEnabled(emptyMap()))
        assertFalse(BotFeatureFlags.isArtifactsEnabled(emptyMap()))

        assertTrue(BotFeatureFlags.isPagesEnabled(mapOf("NAJE_BOT_RUNTIME" to true)))
        assertTrue(BotFeatureFlags.isArtifactsEnabled(mapOf("NAJE_BOT_RUNTIME" to true)))

        assertFalse(
            BotFeatureFlags.isPagesEnabled(
                mapOf("NAJE_BOT_RUNTIME" to true, "NAJE_BOT_PAGES" to false),
            ),
        )
        assertFalse(
            BotFeatureFlags.isArtifactsEnabled(
                mapOf("NAJE_BOT_RUNTIME" to true, "NAJE_BOT_ARTIFACTS" to false),
            ),
        )

        assertTrue(BotFeatureFlags.isPagesEnabled(mapOf("NAJE_BOT_CANVAS" to true)))
        assertTrue(BotFeatureFlags.isArtifactsEnabled(mapOf("NAJE_BOT_ARTIFACTS_UI" to true)))
    }

    @Test
    fun parseStructuredPageJsonBlocksAndShareRevokeState() {
        val json = JSONObject(
            """
            {
              "page": {
                "id": "pg_trip_1",
                "title": "خطة رحلة البتراء",
                "subtitle": "برنامج يومين متكامل",
                "botName": "مدير السفر",
                "pinned": true,
                "share": {
                  "shared": true,
                  "shareId": "shr_8x9k2p4m7q",
                  "shareUrl": "https://naje-ai.qelvaai.com/p/shr_8x9k2p4m7q"
                },
                "blocks": [
                  { "id": "b1", "type": "heading", "level": 1, "text": "اليوم الأول" },
                  { "id": "b2", "type": "text", "tone": "callout", "text": "انطلاق مبكر صباحاً" },
                  { "id": "b3", "type": "table", "caption": "التكاليف", "headers": ["البند", "السعر"], "rows": [["تذكرة", "50 JD"]] },
                  { "id": "b4", "type": "image", "url": "https://naje-ai.qelvaai.com/img/petra.jpg", "caption": "الخزنة" },
                  { "id": "b5", "type": "image", "url": "file:///etc/passwd", "alt": "blocked" },
                  { "id": "b6", "type": "map_link", "label": "البتراء", "address": "وادي موسى", "lat": 30.3285, "lng": 35.4444 },
                  { "id": "b7", "type": "checklist", "title": "التجهيز", "items": [
                    { "id": "i1", "text": "مياه شرب", "checked": true },
                    { "id": "i2", "text": "حذاء مشي", "checked": false }
                  ]},
                  { "id": "b8", "type": "artifact", "artifactId": "art_1", "title": "رسم الميزانية", "kind": "chart" }
                ]
              }
            }
            """.trimIndent(),
        )

        val doc = parseBotPageDocument(json)
        assertNotNull(doc)
        assertEquals("pg_trip_1", doc!!.id)
        assertTrue(doc.pinned)
        assertTrue(doc.share.shared)
        assertEquals("https://naje-ai.qelvaai.com/p/shr_8x9k2p4m7q", doc.share.activeShareUrl)

        // Unsafe file:// image URL must NOT become an ImageBlock
        val imageBlocks = doc.blocks.filterIsInstance<BotPageBlock.ImageBlock>()
        assertEquals(1, imageBlocks.size)
        assertEquals("https://naje-ai.qelvaai.com/img/petra.jpg", imageBlocks.first().url)

        assertEquals(1, doc.blocks.filterIsInstance<BotPageBlock.Heading>().size)
        assertEquals(1, doc.blocks.filterIsInstance<BotPageBlock.TableBlock>().size)
        assertEquals(1, doc.blocks.filterIsInstance<BotPageBlock.MapLinkBlock>().size)
        assertEquals(1, doc.blocks.filterIsInstance<BotPageBlock.ChecklistBlock>().size)
        assertEquals(1, doc.blocks.filterIsInstance<BotPageBlock.ArtifactEmbedBlock>().size)

        val mapUri = resolveSafeMapLinkUri(doc.blocks.filterIsInstance<BotPageBlock.MapLinkBlock>().first())
        assertNotNull(mapUri)
        assertTrue(mapUri!!.startsWith("geo:30.3285,35.4444"))

        // Checklist toggle
        val toggled = togglePageChecklistItem(doc, blockId = "b7", itemId = "i2", checked = true)
        val checkBlock = toggled.blocks.filterIsInstance<BotPageBlock.ChecklistBlock>().first()
        assertTrue(checkBlock.items.first { it.id == "i2" }.checked)

        // Revoked share payload clears activeShareUrl
        val revoked = parseBotPageShareState(JSONObject("""{"shared":false,"revoked":true,"shareUrl":"https://naje-ai.qelvaai.com/p/old"}"""))
        assertFalse(revoked.shared)
        assertNull(revoked.activeShareUrl)
    }

    @Test
    fun legacyMarkdownBodyParsesIntoNativeBlocks() {
        val body = """
            # تقرير أسبوعي
            ملخص سريع للأداء.
            - [x] مراجعة الطلبات
            - [ ] إرسال الفاتورة
            | البند | القيمة |
            |---|---|
            | المبيعات | 1200 |
            ---
        """.trimIndent()
        val blocks = parseLegacyBodyToBlocks(body)
        assertTrue(blocks.any { it is BotPageBlock.Heading && it.level == 1 })
        assertTrue(blocks.any { it is BotPageBlock.ChecklistBlock && it.items.size == 2 })
        assertTrue(blocks.any { it is BotPageBlock.TableBlock && it.rows.size == 1 })
        assertTrue(blocks.any { it is BotPageBlock.DividerBlock })
    }

    @Test
    fun artifactSandboxOriginAndJsGateAreStrictlyLockedDown() {
        val syntheticUrl = buildSandboxedArtifactOriginUrl("art_chart_42")
        assertEquals("https://artifact-sandbox.naje.local/artifact/art_chart_42", syntheticUrl)
        assertTrue(isAllowedArtifactSandboxOrigin(syntheticUrl))
        assertTrue(shouldEnableArtifactWebViewJs(syntheticUrl))

        assertTrue(isAllowedArtifactSandboxOrigin("https://naje-ai.qelvaai.com/api/bot/artifacts/art_42/sandbox"))
        assertTrue(shouldEnableArtifactWebViewJs("https://sandbox.qelvaai.com/artifact-sandbox/art_42"))

        // Must reject file://, content://, javascript:, data:, http://, external domains, private IPs, traversal
        val blockedUrls = listOf(
            "file:///etc/passwd",
            "file:///android_asset/index.html",
            "content://com.android.contacts/contacts",
            "javascript:alert(1)",
            "data:text/html,<script>alert(1)</script>",
            "http://artifact-sandbox.naje.local/artifact/a1",
            "https://evil.example.com/artifact/a1",
            "https://127.0.0.1/api/bot/artifacts/a1",
            "https://user:pass@artifact-sandbox.naje.local/artifact/a1",
            "https://artifact-sandbox.naje.local/artifact/../secret",
            "https://naje-ai.qelvaai.com/api/bot/vault/items",
        )
        for (u in blockedUrls) {
            assertFalse("Origin must be blocked: $u", isAllowedArtifactSandboxOrigin(u))
            assertFalse("JS must stay OFF for: $u", shouldEnableArtifactWebViewJs(u))
        }

        // Subresource filter blocks all external network & local file requests
        assertTrue(isAllowedArtifactSubresourceUrl(syntheticUrl, syntheticUrl))
        assertTrue(isAllowedArtifactSubresourceUrl("data:image/png;base64,iVBORw0KGgo=", syntheticUrl))
        assertFalse(isAllowedArtifactSubresourceUrl("https://evil.example.com/beacon.js", syntheticUrl))
        assertFalse(isAllowedArtifactSubresourceUrl("file:///sdcard/secret.txt", syntheticUrl))
        assertFalse(isAllowedArtifactSubresourceUrl("content://media/external/images/1", syntheticUrl))
    }

    @Test
    fun lockedDownArtifactHtmlInjectsCspAndStripsDangerousTags() {
        val artifact = BotArtifactDocument(
            id = "art_xss_1",
            title = "اختبار أمان",
            kind = BotArtifactKind.HTML,
            html = """
                <base href="https://evil.example.com/">
                <meta http-equiv="refresh" content="0;url=https://evil.example.com">
                <script src="https://evil.example.com/steal.js"></script>
                <iframe src="https://evil.example.com"></iframe>
                <p>محتوى آمن</p>
                <img src="file:///etc/passwd" />
            """.trimIndent(),
        )
        val built = buildLockedDownArtifactHtml(artifact, dark = false, rtl = true)
        assertTrue(built.contains("Content-Security-Policy"))
        assertTrue(built.contains("connect-src &#39;none&#39;") || built.contains("connect-src 'none'"))
        assertTrue(built.contains("dir=\"rtl\""))
        assertTrue(built.contains("محتوى آمن"))
        assertFalse(built.contains("<base"))
        assertFalse(built.contains("evil.example.com/steal.js"))
        assertFalse(built.contains("<iframe"))
        assertFalse(built.contains("file:///etc/passwd"))

        // Chart artifact builds self-contained SVG with zero external script dependencies
        val chartArtifact = BotArtifactDocument(
            id = "art_chart_1",
            title = "مبيعات الربع",
            kind = BotArtifactKind.CHART,
            chartJson = """{"type":"bar","title":"مبيعات","labels":["يناير","فبراير"],"values":[100,150]}""",
        )
        val chartHtml = buildLockedDownArtifactHtml(chartArtifact, dark = true, rtl = true)
        assertTrue(chartHtml.contains("<svg"))
        assertTrue(chartHtml.contains("يناير"))
        assertFalse(chartHtml.contains("https://"))
    }

    @Test
    fun urlExtractorsIdentifyPagesAndArtifactsOnlyOnTrustedHosts() {
        assertEquals("pg_123", extractBotPageIdFromUrl("https://naje-ai.qelvaai.com/api/bot/pages/pg_123"))
        assertEquals("shr_9k4m2x8q", extractBotPageIdFromUrl("https://naje-ai.qelvaai.com/p/shr_9k4m2x8q"))
        assertEquals("pg_local", extractBotPageIdFromUrl("naje://page/pg_local"))
        assertNull(extractBotPageIdFromUrl("https://evil.example.com/pages/pg_123"))

        assertEquals("art_77", extractBotArtifactIdFromUrl("https://naje-ai.qelvaai.com/api/bot/artifacts/art_77/sandbox"))
        assertEquals("art_99", extractBotArtifactIdFromUrl("naje://artifact/art_99"))
        assertNull(extractBotArtifactIdFromUrl("https://evil.example.com/api/bot/artifacts/art_77"))
    }

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [33])
    fun rtlPageViewerRendersBlocksAndShareRevokeControls() {
        Lang.en = false
        val page = sampleBotPages().first()
        var revokeClicked = false
        var toggledItem: Triple<String, String, Boolean>? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                BotPageViewerContent(
                    page = page,
                    loading = false,
                    shareBusy = false,
                    comingSoon = null,
                    error = null,
                    onClose = {},
                    onRefresh = {},
                    onCreateShare = {},
                    onRequestRevokeShare = { revokeClicked = true },
                    onCopyShareUrl = {},
                    onSystemShareUrl = { _, _ -> },
                    onToggleChecklist = { bId, iId, chk -> toggledItem = Triple(bId, iId, chk) },
                    onOpenMap = {},
                    onZoomImage = {},
                    onOpenArtifact = {},
                )
            }
        }

        composeRule.onNodeWithTag("bot_page_share_card").assertIsDisplayed()
        composeRule.onNodeWithTag("bot_page_revoke_btn").assertIsDisplayed().performClick()
        assertTrue(revokeClicked)
        composeRule.onNodeWithText("ملخص الرحلة").assertIsDisplayed()
        // Blocks render in a LazyColumn: the checklist is virtualized until scrolled into view.
        composeRule.onNodeWithTag("bot_page_blocks_list")
            .performScrollToNode(hasTestTag("bot_page_check_item_c2"))
        composeRule.onNodeWithTag("bot_page_check_item_c2").performClick()
        assertEquals(Triple("chk1", "c2", true), toggledItem)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [33])
    fun rtlLibrarySheetSwitchesTabsAndOpensItems() {
        Lang.en = false
        var selectedTab = BotPagesLibraryTab.PAGES
        var openedPage: BotPageDocument? = null
        var openedArtifact: BotArtifactDocument? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                BotPagesLibraryContent(
                    activeTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    pages = sampleBotPages(),
                    artifacts = sampleBotArtifacts(),
                    loading = false,
                    comingSoon = null,
                    error = null,
                    onRefresh = {},
                    onOpenPage = { openedPage = it },
                    onOpenArtifact = { openedArtifact = it },
                )
            }
        }

        composeRule.onNodeWithTag("bot_pages_tab_pages").assertIsDisplayed()
        composeRule.onNodeWithTag("bot_pages_tab_artifacts").assertIsDisplayed()
        composeRule.onNodeWithText("★ خطة رحلة عمّان · نهاية الأسبوع").assertIsDisplayed().performClick()
        assertEquals("pg_hebron_trip", openedPage?.id)
        assertNull(openedArtifact)
    }
}
