package com.qelva.naje

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h900dp-xxhdpi")
class NajeRouteCardsTest {
    @get:Rule val rule = createComposeRule()

    @Test fun rendersArabicDarkBuildAndBrandCardsAndOpensOnTap() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        L10n.apply(ctx, "ar")
        val prevBuild = Caps.build
        Caps.build = true
        val opened = mutableListOf<NajeRouteCard>()
        try {
            rule.setContent {
                MaterialTheme(colorScheme = DarkC) {
                    NajeRouteCards(
                        cards = listOf(
                            NajeRouteCard("naje_build", "بدي موقع لمطعم", "c1"),
                            NajeRouteCard("naje_brand", "بدي لوغو لمحلي", "c2"),
                        ),
                        onOpen = { opened.add(it) },
                    )
                }
            }
            rule.waitForIdle()
            rule.onNode(hasText("ناجي بيلد")).assertIsDisplayed()
            rule.onNode(hasText("افتح ناجي بيلد")).assertIsDisplayed().performClick()
            rule.onNode(hasText("ناجي براند")).assertIsDisplayed()
            rule.onNode(hasText("افتح ناجي براند")).assertIsDisplayed().performClick()
            assertEquals(listOf("naje_build", "naje_brand"), opened.map { it.type })
            assertEquals("بدي موقع لمطعم", opened[0].prefill)
            assertEquals("بدي لوغو لمحلي", opened[1].prefill)
        } finally {
            Caps.build = prevBuild
        }
    }

    @Test fun hidesBuildCardWhenCapabilityIsOffAndIgnoresUnknownTypes() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        L10n.apply(ctx, "en")
        val prevBuild = Caps.build
        Caps.build = false
        try {
            rule.setContent {
                MaterialTheme(colorScheme = LightC) {
                    NajeRouteCards(
                        cards = listOf(
                            NajeRouteCard("naje_build", "build site", "c1"),
                            NajeRouteCard("unknown_card", "ignore", "c2"),
                            NajeRouteCard("naje_brand", "logo for cafe", "c3"),
                        ),
                        onOpen = {},
                    )
                }
            }
            rule.waitForIdle()
            rule.onNode(hasText("Naje Build")).assertDoesNotExist()
            rule.onNode(hasText("Naje Brand")).assertIsDisplayed()
            rule.onNode(hasText("Open Naje Brand")).assertIsDisplayed()
        } finally {
            Caps.build = prevBuild
        }
    }

    @Test fun rendersParamsChipAndOpensChangeSheet() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        L10n.apply(ctx, "en")
        val route = NajeRoute(
            v = 1, turnId = "rt_ui", intent = "image", confidence = 0.94,
            source = "router", handoff = true, needsSearch = false, thinking = null,
            asksCapabilities = false,
            image = RouteImage("generate", "ultra", "4K", "16:9", false, 1),
            video = null, voice = null, file = null, cards = emptyList(),
        )
        var regenerated = false
        rule.setContent {
            MaterialTheme(colorScheme = DarkC) {
                NajeRouteParamsChip(
                    info = RouteTurnInfo(route, "sunset over sea"),
                    busy = false,
                    onRegenerate = { _, _, _ -> regenerated = true },
                )
            }
        }
        rule.waitForIdle()
        rule.onNode(hasText("Imagine Ultra · 4K · 16:9")).assertIsDisplayed()
        rule.onNode(hasContentDescription("Imagine Ultra · 4K · 16:9", substring = true))
            .assertIsDisplayed()
            .performClick()
        rule.waitForIdle()
        rule.onNode(hasText("Change settings")).assertIsDisplayed()
        rule.onNode(hasText("Regenerate with these settings"))
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(regenerated)
    }
}
