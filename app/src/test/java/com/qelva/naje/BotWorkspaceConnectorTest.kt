package com.qelva.naje

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Google Workspace connector: one connector, per-service state, pick-what-you-need. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BotWorkspaceConnectorTest {

    @Test fun catalogServicesParseWithPerServiceStatus() {
        val connector = parseBotConnector(
            JSONObject(
                """{"id":"google-workspace","status":"needs_auth","services":[
                    {"id":"gmail","status":"connected"},
                    {"id":"drive","status":"needs_auth"},
                    {"service":"calendar","connected":true},
                    {"id":"tasks","status":"error"},
                    {"id":"unknown-thing","status":"connected"}
                ]}""",
            ),
        )!!
        assertTrue(connector.isWorkspace)
        // Partial link promotes the overall status to connected.
        assertEquals(BotConnectorStatus.CONNECTED, connector.status)
        assertEquals(setOf("gmail", "calendar"), connector.connectedServiceIds)
        assertEquals(BotConnectorStatus.ERROR, connector.serviceStatus("tasks"))
        assertEquals(BotConnectorStatus.NEEDS_AUTH, connector.serviceStatus("docs"))
        assertEquals(listOf("gmail", "drive", "calendar", "tasks"), connector.services.map { it.id })
    }

    @Test fun servicesMapShapeParses() {
        val connector = parseBotConnector(
            JSONObject(
                """{"id":"google_workspace","services":{"gmail":"connected","sheets":true,"slides":{"status":"error"}}}""",
            ),
        )!!
        assertEquals("google-workspace", connector.id)
        assertEquals(setOf("gmail", "sheets"), connector.connectedServiceIds)
        assertEquals(BotConnectorStatus.ERROR, connector.serviceStatus("slides"))
    }

    @Test fun allServicesErroringMarksConnectorError() {
        val connector = parseBotConnector(
            JSONObject("""{"id":"google-workspace","services":[{"id":"gmail","status":"expired"}]}"""),
        )!!
        assertEquals(BotConnectorStatus.ERROR, connector.status)
    }

    @Test fun sanitizeKeepsOnlyKnownServicesInCatalogOrder() {
        assertEquals(
            listOf("gmail", "docs", "tasks"),
            BotWorkspaceServices.sanitize(listOf("tasks", "mail", "nope", "google_docs", "gmail")),
        )
        assertEquals("gmail", BotWorkspaceServices.canonicalId("Email"))
        assertEquals(null, BotWorkspaceServices.canonicalId("github"))
        assertTrue(BotWorkspaceServices.isConnectorId("google-workspace"))
        assertFalse(BotWorkspaceServices.isConnectorId("gmail"))
    }

    @Test fun connectorCardCarriesRequestedService() {
        val cards = parseAssistantCards(
            JSONObject(
                """{"cards":[{"type":"connector","connectorId":"google-workspace","service":"gmail",
                    "title":"اربط بريدك"}]}""",
            ),
        )
        assertEquals(1, cards.size)
        assertTrue(cards[0].isWorkspaceConnectorCard)
        assertEquals(listOf("gmail"), cards[0].requestedWorkspaceServices)
    }

    @Test fun connectorCardNamingAServiceResolvesToWorkspace() {
        val cards = parseAssistantCards(
            JSONObject("""{"cards":[{"type":"connector_card","connectorId":"drive","title":"اربط الدرايف"}]}"""),
        )
        assertEquals(1, cards.size)
        assertTrue(cards[0].isWorkspaceConnectorCard)
        assertEquals(listOf("drive"), cards[0].requestedWorkspaceServices)

        val other = parseAssistantCards(
            JSONObject("""{"cards":[{"type":"connector","connectorId":"github","title":"اربط"}]}"""),
        )
        assertFalse(other[0].isWorkspaceConnectorCard)
        assertTrue(other[0].requestedWorkspaceServices.isEmpty())
    }

    @Test fun sampleShowsOnePartiallyLinkedWorkspace() {
        val sample = sampleBotConnectors()
        val workspace = sample.first { it.isWorkspace }
        assertEquals(setOf("gmail", "drive"), workspace.connectedServiceIds)
        assertTrue(sample.none { it.id in setOf("mail", "drive", "calendar") })
        assertTrue(connectorMatchesQuery(workspace, "تقويم"))
        assertTrue(connectorMatchesQuery(workspace, "مهام"))
    }
}
