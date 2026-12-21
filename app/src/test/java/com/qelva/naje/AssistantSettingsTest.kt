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

/** D6/D8/D10 pure logic: proactive, computer spec/rate/plan lock, vault, telegram entry. */
@RunWith(RobolectricTestRunner::class)
class AssistantSettingsTest {

    // ── Proactive (D6) ──

    @Test
    fun proactiveDefaultsMorningEight() {
        val s = AssistantProactiveSettings()
        assertFalse(s.morningEnabled)
        assertEquals("08:00", s.morningTime)
        assertFalse(s.eveningEnabled)
        assertFalse(s.updatesEnabled)
    }

    @Test
    fun proactivePayloadRoundTrip() {
        val s = AssistantProactiveSettings(
            morningEnabled = true,
            morningTime = "08:00",
            eveningEnabled = true,
            eveningTime = "21:30",
            updatesEnabled = true,
        )
        val body = buildAssistantProactivePayload(s)
        assertTrue(body.getBoolean("morningEnabled"))
        assertEquals("08:00", body.getString("morningTime"))
        assertEquals(s, parseAssistantProactiveSettings(body))
    }

    @Test
    fun proactiveParseAcceptsWrappedAndSnakeCase() {
        val json = JSONObject()
            .put(
                "proactive",
                JSONObject()
                    .put("morning_enabled", true)
                    .put("morning_time", "7:05")
                    .put("evening", JSONObject().put("enabled", true).put("time", "20:00"))
                    .put("updates", "on"),
            )
        val s = parseAssistantProactiveSettings(json)
        assertTrue(s.morningEnabled)
        assertEquals("07:05", s.morningTime)
        assertTrue(s.eveningEnabled)
        assertTrue(s.updatesEnabled)
    }

    @Test
    fun proactiveParseFallsBackOnGarbage() {
        val s = parseAssistantProactiveSettings(JSONObject().put("morningTime", "99:99"))
        assertEquals("08:00", s.morningTime)
        assertEquals("08:00", normalizeProactiveTime(null, "08:00"))
        assertEquals("20:00", normalizeProactiveTime("evening", "20:00"))
    }

    @Test
    fun proactivePatchCarriesOnlyChanges() {
        val before = AssistantProactiveSettings()
        val after = before.withMorning(true).withUpdates(true)
        val patch = buildAssistantProactivePatch(before, after)
        assertTrue(patch.getBoolean("morningEnabled"))
        assertTrue(patch.getBoolean("updatesEnabled"))
        assertFalse(patch.has("eveningEnabled"))
        assertFalse(patch.has("morningTime"))
        assertEquals(0, buildAssistantProactivePatch(before, before).length())
    }

    // ── Computer spec / rate / plan lock (D8) ──

    @Test
    fun computerSpecDefaultsAndOptions() {
        assertEquals(listOf(2, 4, 8), AssistantComputerSpec.VCPU_OPTIONS)
        assertEquals(listOf(4, 8, 16), AssistantComputerSpec.RAM_OPTIONS_GIB)
        assertEquals(listOf(5, 20, 50), AssistantComputerSpec.STORAGE_OPTIONS_GIB)
        assertEquals(AssistantComputerSpec(2, 4, 20), AssistantComputerSpec.DEFAULT)
    }

    @Test
    fun computerSpecNormalizesToAllowedOptions() {
        assertEquals(
            // Ties (3 -> 2|4, 6 -> 4|8) snap to the smaller option, per the normalized() doc.
            AssistantComputerSpec(2, 4, 20),
            AssistantComputerSpec(3, 6, 35).normalized(),
        )
        assertEquals(
            AssistantComputerSpec(2, 4, 5),
            AssistantComputerSpec(1, 1, 1).normalized(),
        )
        assertEquals(
            AssistantComputerSpec(8, 16, 50),
            AssistantComputerSpec(64, 64, 500).normalized(),
        )
    }

    @Test
    fun computerSettingsLockedOnFreeUnlockedOnPaid() {
        assertTrue(computerSpecLocked(rank = 0, isAdmin = false))
        assertFalse(isPaidPlanForComputer(rank = 0, isAdmin = false))
        for (rank in 1..4) {
            assertTrue(isPaidPlanForComputer(rank = rank, isAdmin = false))
            assertFalse(computerSpecLocked(rank = rank, isAdmin = false))
        }
        assertTrue(isPaidPlanForComputer(rank = 0, isAdmin = true))
    }

    @Test
    fun computerRateNeverInvented() {
        assertEquals("السعر يُحسب من الخادم", formatComputerRate(null, en = false))
        assertEquals("Rate calculated by the server", formatComputerRate(null, en = true))
        assertEquals("Rate calculated by the server", formatComputerRate(0.0, en = true))
        assertEquals("Rate calculated by the server", formatComputerRate(Double.NaN, en = true))
        assertEquals("3 points/min", formatComputerRate(3.0, en = true))
        assertEquals("2.5 نقطة/دقيقة", formatComputerRate(2.5, en = false))
    }

    @Test
    fun proposeCardParsesAndAppliesOnlyOnConfirm() {
        val json = JSONObject()
            .put("type", "propose_computer_spec_change")
            .put("current", JSONObject().put("vCpu", 2).put("ramGiB", 4).put("storageGiB", 20))
            .put("proposed", JSONObject().put("vcpu", 8).put("ram_gib", 16).put("storage_gib", 50))
            .put("ratePointsPerMinute", 12.5)
        val change = parseProposeComputerSpecChange(json)!!
        assertEquals(AssistantComputerSpec(2, 4, 20), change.current)
        assertEquals(AssistantComputerSpec(8, 16, 50), change.proposed)
        assertEquals(12.5, change.proposedRatePointsPerMinute!!, 0.001)
        assertFalse(change.isNoOp)
        assertEquals(change.proposed, resolveComputerSpecChange(change, confirmed = true))
        assertEquals(change.current, resolveComputerSpecChange(change, confirmed = false))
    }

    @Test
    fun proposeCardRejectsOtherToolsAndMissingSpec() {
        assertNull(
            parseProposeComputerSpecChange(
                JSONObject().put("type", "something_else")
                    .put("proposed", JSONObject().put("vCpu", 4)),
            ),
        )
        assertNull(parseProposeComputerSpecChange(JSONObject().put("type", "propose_computer_spec_change")))
        val flat = parseProposeComputerSpecChange(
            JSONObject().put("tool", "propose_computer_spec_change").put("vCpu", 4).put("ramGiB", 8),
        )!!
        assertEquals(AssistantComputerSpec(4, 8, 20), flat.proposed)
        assertEquals(AssistantComputerSpec.DEFAULT, flat.current)
        assertNull(flat.proposedRatePointsPerMinute)
    }

    // ── Vault categories / search / authenticator / bindings (D6) ──

    private fun vaultItems() = listOf(
        BotVaultItem(
            id = "l1", kind = BotVaultItemKind.LOGIN, label = "Billing",
            site = "billing.example.com", username = "a@example.com",
            hasPassword = true, hasAuthenticatorKey = true,
            websites = listOf("billing.example.com", "example.com"),
        ),
        BotVaultItem(id = "c1", kind = BotVaultItemKind.CARD, label = "Work", cardBrand = "Visa", cardLast4 = "4242"),
        BotVaultItem(id = "a1", kind = BotVaultItemKind.ADDRESS, label = "Office", city = "Hebron"),
        BotVaultItem(id = "p1", kind = BotVaultItemKind.CONTACT, label = "Accountant", contactEmail = "t@example.com"),
    )

    @Test
    fun vaultCategoriesGroupPersonalInfo() {
        val items = vaultItems()
        assertEquals(
            listOf("l1"),
            filterBotVaultItemsByCategory(items, BotVaultCategory.LOGINS, "").map { it.id },
        )
        assertEquals(
            listOf("c1"),
            filterBotVaultItemsByCategory(items, BotVaultCategory.CARDS, "").map { it.id },
        )
        assertEquals(
            setOf("a1", "p1"),
            filterBotVaultItemsByCategory(items, BotVaultCategory.PERSONAL_INFO, "").map { it.id }.toSet(),
        )
        assertEquals(4, filterBotVaultItemsByCategory(items, null, "").size)
        val counts = countBotVaultItemsByCategory(items)
        assertEquals(1, counts[BotVaultCategory.LOGINS])
        assertEquals(2, counts[BotVaultCategory.PERSONAL_INFO])
        assertEquals(BotVaultCategory.PERSONAL_INFO, BotVaultCategory.of(BotVaultItemKind.CONTACT))
    }

    @Test
    fun vaultSearchMatchesWebsiteBindings() {
        val items = vaultItems()
        assertEquals(
            listOf("l1"),
            filterBotVaultItemsByCategory(items, BotVaultCategory.LOGINS, "example.com").map { it.id },
        )
        assertTrue(filterBotVaultItemsByCategory(items, BotVaultCategory.CARDS, "example.com").isEmpty())
    }

    @Test
    fun vaultWebsitesNormalizeAndParse() {
        assertEquals(
            listOf("example.com", "billing.example.com"),
            normalizeVaultWebsites(
                listOf("https://billing.example.com/login", "EXAMPLE.com", ""),
                site = "example.com",
            ),
        )
        assertEquals(
            listOf("a.com", "b.com"),
            parseVaultWebsitesInput("a.com\nb.com, a.com"),
        )
        val parsed = parseVaultWebsites(
            JSONObject()
                .put("site", "example.com")
                .put(
                    "websites",
                    JSONArray()
                        .put("app.example.com")
                        .put(JSONObject().put("host", "admin.example.com")),
                ),
        )
        assertEquals(listOf("example.com", "app.example.com", "admin.example.com"), parsed)
    }

    @Test
    fun vaultDraftPayloadCarriesAuthenticatorAndBindings() {
        val draft = BotVaultItemDraft(
            kind = BotVaultItemKind.LOGIN,
            label = "Billing",
            site = "example.com",
            username = "a@example.com",
            password = "secret",
            authenticatorKey = "JBSW Y3DP EBLW JBSW Y3DP EBLW",
            websites = listOf("app.example.com"),
        )
        assertTrue(validateBotVaultDraft(draft).valid)
        val body = buildBotVaultDraftPayload(draft)
        assertEquals("JBSWY3DPEBLWJBSWY3DPEBLW", body.getString("authenticatorKey"))
        val sites = body.getJSONArray("websites")
        assertEquals("example.com", sites.getString(0))
        assertEquals("app.example.com", sites.getString(1))
        // Secrets stay out of toString.
        assertFalse(draft.toString().contains("secret"))
        assertFalse(draft.toString().contains("JBSW"))
    }

    @Test
    fun vaultValidationRejectsBadAuthenticatorAndRawPan() {
        val badKey = BotVaultItemDraft(
            kind = BotVaultItemKind.LOGIN, site = "example.com",
            username = "a@example.com", password = "secret",
            authenticatorKey = "not-a-key!!",
        )
        assertFalse(isValidAuthenticatorKey("not-a-key!!"))
        assertTrue(isValidAuthenticatorKey(""))
        assertTrue(isValidAuthenticatorKey("JBSWY3DPEBLWJBSWY3DPEBLW"))
        assertFalse(validateBotVaultDraft(badKey).valid)
        val pan = BotVaultItemDraft(
            kind = BotVaultItemKind.CARD, label = "4242424242424242",
            cardBrand = "Visa", cardLast4 = "4242", tokenRef = "tok_x",
        )
        assertTrue(containsRawCardPan("4242424242424242"))
        assertFalse(validateBotVaultDraft(pan).valid)
    }

    @Test
    fun vaultParserKeepsAuthenticatorPresenceOnly() {
        val item = parseBotVaultItem(
            JSONObject()
                .put("id", "l9")
                .put("kind", "login")
                .put("site", "example.com")
                .put("username", "a@example.com")
                .put("authenticatorKey", "JBSWY3DPEBLW")
                .put("websites", JSONArray().put("app.example.com")),
        )!!
        assertTrue(item.hasAuthenticatorKey)
        assertEquals(listOf("example.com", "app.example.com"), item.websites)
        assertFalse(item.toString().contains("JBSWY3DPEBLW"))
    }

    // ── Telegram entry (D10) ──

    @Test
    fun telegramLinkingLivesInAssistantChannelsOnly() {
        assertEquals(
            TelegramEntryDecision.SHOW_LINK_FLOW,
            telegramEntryDecision(TelegramEntrySurface.ASSISTANT_CHANNELS),
        )
        assertEquals(
            TelegramEntryDecision.REDIRECT_TO_ASSISTANT_CHANNELS,
            telegramEntryDecision(TelegramEntrySurface.GENERAL_APP_SETTINGS),
        )
        assertEquals(
            TelegramEntryDecision.KEEP_AS_IS,
            telegramEntryDecision(TelegramEntrySurface.IN_CHAT_CARD),
        )
    }

    @Test
    fun telegramStatusLabelReflectsLinkState() {
        assertEquals("Telegram", telegramStatusLabel(null, en = true))
        assertEquals("Telegram · not linked", telegramStatusLabel(emptyList(), en = true))
        val linked = BotChannelAccount(
            id = "t1",
            channel = BotChannelKind.TELEGRAM,
            status = BotChannelStatus.CONNECTED,
            identityVerified = true,
        )
        assertEquals("Telegram · linked", telegramStatusLabel(listOf(linked), en = true))
        assertEquals("تيليجرام · مرتبط", telegramStatusLabel(listOf(linked), en = false))
        val pending = linked.copy(identityVerified = false, status = BotChannelStatus.AWAITING_IDENTITY)
        assertEquals(
            "Telegram · awaiting verification",
            telegramStatusLabel(listOf(pending), en = true),
        )
    }
}
