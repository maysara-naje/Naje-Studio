package com.qelva.naje

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class BotSkillsTest {

    @Test
    fun parseCatalogOfficialAndUserWithQuarantineAndVendorScrub() {
        val payload = JSONObject(
            """
            {
              "official": [
                {
                  "id": "official.computer",
                  "name": "computer",
                  "title_ar": "كمبيوتر ناجي",
                  "when": "عند تشغيل أوامر الطرفية بدون Gemini",
                  "tools": ["shell", "files"],
                  "enabled": true,
                  "version": 1,
                  "status": "published"
                }
              ],
              "user": [
                {
                  "id": "us_10",
                  "name": "invoice-parser",
                  "title": "تحليل الفواتير",
                  "description": "عند إرسال فاتورة أو إيصال",
                  "body": "# خطوات التحليل\n1. استخرج البنود.",
                  "enabled": true,
                  "version": 3,
                  "status": "published",
                  "history": [
                    { "version": 1, "note": "أول نسخة", "when": "فاتورة", "body": "# v1" },
                    { "version": 2, "note": "تحسين الجدول", "when": "فاتورة أو إيصال", "body": "# v2" }
                  ]
                },
                {
                  "id": "us_q1",
                  "name": "risky-skill",
                  "title": "مهارة قيد الفحص",
                  "when": "عند فحص الروابط",
                  "enabled": true,
                  "version": 1,
                  "status": "quarantined",
                  "threats": ["تعليمات غير موثوقة من OpenAI"]
                }
              ]
            }
            """.trimIndent(),
        )

        val skills = parseBotSkillList(payload)
        assertEquals(3, skills.size)

        val official = skills.first { it.id == "official.computer" }
        assertEquals(BotSkillSource.OFFICIAL, official.source)
        assertTrue(official.enabled)
        assertFalse(official.whenText.contains("Gemini", ignoreCase = true))

        val user = skills.first { it.id == "us_10" }
        assertEquals(BotSkillSource.USER, user.source)
        assertEquals(3, user.version)
        assertEquals(2, user.versions.size)
        assertEquals(2, user.versions[0].version) // sorted desc

        val quarantined = skills.first { it.id == "us_q1" }
        assertEquals(BotSkillQuarantineStatus.QUARANTINED, quarantined.quarantineStatus)
        assertFalse(quarantined.quarantineStatus.canActivate)
        // Quarantined skill cannot be enabled
        assertFalse(quarantined.enabled)
        assertFalse(quarantined.quarantineThreats.first().contains("OpenAI", ignoreCase = true))

        val counts = countBotSkillsByFilter(skills)
        assertEquals(3, counts[BotSkillCatalogFilter.ALL])
        assertEquals(1, counts[BotSkillCatalogFilter.OFFICIAL])
        assertEquals(2, counts[BotSkillCatalogFilter.USER])
        assertEquals(2, counts[BotSkillCatalogFilter.ENABLED])

        // Filter and toggle
        assertEquals(1, filterBotSkills(skills, BotSkillCatalogFilter.OFFICIAL).size)
        assertEquals(1, filterBotSkills(skills, query = "الفواتير").size)

        val toggledOff = applyBotSkillToggle(skills, "official.computer", false)
        assertFalse(toggledOff.first { it.id == "official.computer" }.enabled)
        // Attempting to enable a quarantined skill stays disabled
        val tryEnableQ = applyBotSkillToggle(skills, "us_q1", true)
        assertFalse(tryEnableQ.first { it.id == "us_q1" }.enabled)
    }

    @Test
    fun parseLegacyDiscoverRows() {
        val discoverPayload = JSONObject(
            """
            {
              "results": [
                {
                  "score": 92.5,
                  "estimatedTotalCredits": 2.0,
                  "skill": {
                    "skill": {
                      "id": "naje.official.slides",
                      "name": "Slides Builder",
                      "name_ar": "صانع الشرائح",
                      "description": "Create slide decks",
                      "description_ar": "إنشاء عروض تقديمية عربية",
                      "version": "1",
                      "namespace": "naje.official",
                      "tags": ["slides", "عروض"]
                    }
                  }
                }
              ]
            }
            """.trimIndent(),
        )
        val parsed = parseBotSkillList(discoverPayload, defaultSource = BotSkillSource.OFFICIAL)
        assertEquals(1, parsed.size)
        assertEquals("naje.official.slides", parsed[0].id)
        assertEquals("صانع الشرائح", parsed[0].displayTitle(en = false))
        assertEquals("إنشاء عروض تقديمية عربية", parsed[0].displayWhen(en = false))
        assertEquals(BotSkillSource.OFFICIAL, parsed[0].source)
    }

    @Test
    fun skillMarkdownFormatParseAndValidateRoundTrip() {
        val md = formatBotSkillMarkdown(
            name = "My Invoice Helper!",
            whenText = "عند استلام فاتورة أو إيصال مشتريات بالعربي",
            body = "# الخطوات\n1. استخرج المبلغ والعملة.\n2. اعرضها في جدول واضح.",
            tools = listOf("files", "read_skill"),
            version = 2,
            title = "مساعد الفواتير",
        )
        assertTrue(md.startsWith("---\n"))
        assertTrue(md.contains("name: my-invoice-helper"))
        assertTrue(md.contains("when:"))
        assertTrue(md.contains("tools: [files, read_skill]"))
        assertTrue(md.contains("version: 2"))

        val parsed = parseBotSkillMarkdown(md)
        assertEquals("my-invoice-helper", parsed.name)
        assertEquals("مساعد الفواتير", parsed.title)
        assertEquals("عند استلام فاتورة أو إيصال مشتريات بالعربي", parsed.whenText)
        assertEquals(listOf("files", "read_skill"), parsed.tools)
        assertEquals(2, parsed.version)
        assertTrue(parsed.body.contains("استخرج المبلغ"))

        val bad = validateBotSkillFields("a", "قصير", "قصير")
        assertFalse(bad.valid)
        assertEquals(3, bad.errorsAr.size)

        val good = validateBotSkillFields(parsed.name, parsed.whenText, parsed.body)
        assertTrue(good.valid)
    }

    @Test
    fun skillsFeatureFlagDefaultsOffAndRespectsOverrides() {
        assertFalse(BotFeatureFlags.isSkillsEnabled(emptyMap()))
        assertTrue(BotFeatureFlags.isSkillsEnabled(mapOf("NAJE_BOT_RUNTIME" to true)))
        assertFalse(BotFeatureFlags.isSkillsEnabled(mapOf("NAJE_BOT_RUNTIME" to true, "NAJE_BOT_SKILLS" to false)))
        assertTrue(BotFeatureFlags.isSkillsEnabled(mapOf("NAJE_BOT_SKILLS" to true)))
        assertTrue(BotFeatureFlags.isSkillsEnabled(mapOf("NAJE_BOT_SKILLS_CATALOG" to true)))
        assertTrue(BotFeatureFlags.isSkillsEnabled(mapOf("NAJE_BOT_SKILL_GATE" to true)))
    }

    @Test
    fun sampleSkillsCatalogHasZeroVendorNames() {
        val banned = Regex("""\b(gemini|google|openai|chatgpt|claude|anthropic|grok|veo)\b""", RegexOption.IGNORE_CASE)
        val samples = sampleBotSkillsCatalog()
        assertTrue(samples.any { it.source == BotSkillSource.OFFICIAL })
        assertTrue(samples.any { it.source == BotSkillSource.USER })
        assertTrue(samples.any { it.quarantineStatus == BotSkillQuarantineStatus.QUARANTINED })
        assertTrue(samples.any { it.versions.isNotEmpty() })
        samples.forEach { s ->
            val combined = "${s.name} ${s.title} ${s.titleAr} ${s.whenText} ${s.description} ${s.body} ${s.quarantineThreats.joinToString(" ")}"
            assertFalse("Vendor name leaked in sample skill ${s.id}", banned.containsMatchIn(combined))
        }
    }

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [34])
    fun catalogUiRendersArabicRtlAndTogglesSkill() {
        Lang.en = false
        var lastToggled: Pair<String, Boolean>? = null

        composeRule.setContent {
            var filter by remember { mutableStateOf(BotSkillCatalogFilter.ALL) }
            var items by remember { mutableStateOf(sampleBotSkillsCatalog()) }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                BotSkillsCatalogContent(
                    skills = items,
                    filter = filter,
                    query = "",
                    loading = false,
                    comingSoon = false,
                    comingSoonMsg = null,
                    bannerError = null,
                    busyIds = emptySet(),
                    onFilterChange = { filter = it },
                    onQueryChange = {},
                    onRefresh = {},
                    onCreateSkill = {},
                    onToggleSkill = { skill, next ->
                        lastToggled = skill.id to next
                        items = applyBotSkillToggle(items, skill.id, next)
                    },
                    onInspectSkill = {},
                    onAttachToChat = {},
                    onEditUserSkill = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("كتالوج المهارات").assertIsDisplayed()
        // The row sits below the header in a scrollable list: bring it into view
        // before asserting it is displayed, otherwise the assertion fails on a
        // node that exists but is outside the test viewport.
        composeRule.onNodeWithText("كمبيوتر ناجي").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bot_skill_toggle_official.computer").performScrollTo().performClick()
        assertEquals("official.computer" to false, lastToggled)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [34])
    fun versionsCardConfirmsAndTriggersRollback() {
        Lang.en = false
        var rolledBackTo: Int? = null
        val versions = listOf(
            BotSkillVersion(version = 2, note = "تحديث أخير", current = true),
            BotSkillVersion(version = 1, note = "أول نسخة", whenText = "متى تشتغل", body = "# جسم"),
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    BotSkillVersionsCard(
                        currentVersion = 2,
                        versions = versions,
                        onRollback = { rolledBackTo = it.version },
                    )
                }
            }
        }

        composeRule.onNodeWithText("الإصدارات والاسترجاع").assertIsDisplayed()
        composeRule.onNodeWithTag("skill_rollback_btn_1").performClick()
        composeRule.onNodeWithText("استرجاع الآن").performClick()
        assertEquals(1, rolledBackTo)
    }
}
