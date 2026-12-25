package com.qelva.naje

import android.content.Intent
import android.net.Uri
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BotConnectorDeepLinkTest {

    @Test fun buildLinkRoundTripsThroughParseLink() {
        val link = BotConnectorDeepLink.buildLink("mail", true, "تم ربط البريد.", "Mail connected.")
        val ret = BotConnectorDeepLink.parseLink(link)
        assertNotNull(ret)
        assertEquals("mail", ret!!.connectorId)
        assertTrue(ret.success)
        assertEquals("تم ربط البريد.", ret.messageAr)
        assertEquals("Mail connected.", ret.messageEn)
    }

    @Test fun errorStatusParsesAsFailure() {
        val ret = BotConnectorDeepLink.parseLink("naje://bot/connectors?connectorId=calendar&status=error&messageAr=انتهت+الصلاحية")
        assertNotNull(ret)
        assertEquals("calendar", ret!!.connectorId)
        assertFalse(ret.success)
    }

    @Test fun httpsCallbackFormParses() {
        val ret = BotConnectorDeepLink.parseLink(
            "https://naje-ai.qelvaai.com/bot/connectors?connectorId=drive&status=connected",
        )
        assertNotNull(ret)
        assertEquals("drive", ret!!.connectorId)
        assertTrue(ret.success)
        assertTrue(ret.messageAr.isNotBlank())
        assertTrue(ret.messageEn.isNotBlank())
    }

    @Test fun serverOAuthReturnLinkParses() {
        // Canonical server return: naje://oauth/callback?connector=…&status=…
        val ok = BotConnectorDeepLink.parseLink(
            "naje://oauth/callback?connector=google-workspace&status=connected",
        )
        assertNotNull(ok)
        assertEquals("google-workspace", ok!!.connectorId)
        assertTrue(ok.success)

        val err = BotConnectorDeepLink.parseLink(
            "naje://oauth/callback?connector=google-workspace&status=error&error=access_denied",
        )
        assertNotNull(err)
        assertEquals("google-workspace", err!!.connectorId)
        assertFalse(err.success)
    }

    @Test fun nonConnectorLinksAreIgnored() {
        assertNull(BotConnectorDeepLink.parseLink(null))
        assertNull(BotConnectorDeepLink.parseLink(""))
        assertNull(BotConnectorDeepLink.parseLink("naje://chat?chat=abc"))
        assertNull(BotConnectorDeepLink.parseLink("naje://bot/connectors"))
        assertNull(BotConnectorDeepLink.parseLink("https://example.com/other"))
    }

    @Test fun parseIntentReadsExtrasAndViewData() {
        val viaExtra = BotConnectorDeepLink.parseIntent(
            Intent().putExtra("naje_link", "naje://bot/connectors?connectorId=slack&status=connected"),
        )
        assertNotNull(viaExtra)
        assertEquals("slack", viaExtra!!.connectorId)
        assertTrue(viaExtra.success)

        val viaData = BotConnectorDeepLink.parseIntent(
            Intent(Intent.ACTION_VIEW, Uri.parse("naje://bot/connectors?connectorId=notion&status=failed")),
        )
        assertNotNull(viaData)
        assertEquals("notion", viaData!!.connectorId)
        assertFalse(viaData.success)

        assertNull(BotConnectorDeepLink.parseIntent(null))
        assertNull(BotConnectorDeepLink.parseIntent(Intent()))
    }

    @Test fun connectResultParsingToleratesShapes() {
        val withUrl = parseBotConnectorConnectResult(
            JSONObject("""{"authUrl":"https://provider.example/o","connector":{"id":"mail","status":"connected"}}"""),
            "mail",
        )
        assertEquals("https://provider.example/o", withUrl.authUrl)
        assertEquals(BotConnectorStatus.CONNECTED, withUrl.connector?.status)
        val bare = parseBotConnectorConnectResult(JSONObject("""{"ok":true}"""), "drive")
        assertNull(bare.authUrl)
        assertNull(bare.connector)
    }

    @Test fun connectorSearchHelpersStayConsistent() {
        val connectors = sampleBotConnectors()
        assertTrue(connectorMatchesQuery(connectors.first { it.isWorkspace }, "تقويم"))
        val filtered = filterBotConnectors(connectors, BotConnectorFilter.NEEDS_AUTH, "")
        assertTrue(filtered.none { it.status == BotConnectorStatus.CONNECTED })
        val updated = upsertBotConnectorsForTest(connectors)
        assertEquals(connectors.size, updated.size)
    }

    private fun upsertBotConnectorsForTest(connectors: List<BotConnector>): List<BotConnector> {
        val first = connectors.first()
        return upsertBotConnector(connectors, first.copy(accountLabel = "tester@example.com"))
    }
}
