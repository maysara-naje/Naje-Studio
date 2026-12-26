package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** D2 + GLB: robot mode resolution, typing/pause bridge, tap reactions, GLB asset + variants. */
class AssistantRobotLogicTest {

    private val now = 1_000_000L

    @Test
    fun workingKeepsRobotOutOfShip() {
        val mode = resolveRobotMode(RobotInputs(working = true, lastActiveMs = now), now)
        assertEquals(RobotMode.WORKING, mode)
        assertTrue(mode.outOfShip)
        // Even in the background / reduced motion, work keeps it out.
        assertEquals(
            RobotMode.WORKING,
            resolveRobotMode(RobotInputs(working = true, foreground = false), now),
        )
        assertEquals(
            RobotMode.WORKING,
            resolveRobotMode(RobotInputs(working = true, reducedMotion = true), now),
        )
    }

    @Test
    fun typingPeekWinsOverWorking() {
        assertEquals(
            RobotMode.TYPING_PEEK,
            resolveRobotMode(RobotInputs(typing = true, working = true, lastActiveMs = now), now),
        )
        assertEquals(
            RobotMode.TYPING_PEEK,
            resolveRobotMode(RobotInputs(typingState = RobotTypingState.TYPING, working = true), now),
        )
    }

    @Test
    fun idleDocksInSpaceshipAndNeverRoamsOut() {
        assertEquals(RobotMode.IDLE, resolveRobotMode(RobotInputs(lastActiveMs = now), now))
        // No work, no reply, no typing: stays docked even after the old roam delay.
        val later = resolveRobotMode(RobotInputs(lastActiveMs = now - ROBOT_ROAM_AFTER_MS), now)
        assertEquals(RobotMode.IDLE, later)
        assertFalse(later.outOfShip)
        assertEquals(
            RobotMode.SLEEPY,
            resolveRobotMode(RobotInputs(lastActiveMs = now - ROBOT_SLEEPY_AFTER_MS), now),
        )
        assertFalse(RobotMode.SLEEPY.outOfShip)
        assertFalse(RobotMode.IDLE.outOfShip)
    }

    @Test
    fun pausedTypingStaysOutAndLooksAtUser() {
        val mode = resolveRobotMode(RobotInputs(typingState = RobotTypingState.PAUSED), now)
        assertEquals(RobotMode.TYPING_PAUSED, mode)
        assertEquals("paused", mode.id)
        assertTrue(mode.outOfShip)
        assertEquals(RobotExpression.CURIOUS, RobotExpression.forMode(mode))
        // Paused text wins over background work so the gaze at the user is visible.
        assertEquals(
            RobotMode.TYPING_PAUSED,
            resolveRobotMode(RobotInputs(typingState = RobotTypingState.PAUSED, working = true), now),
        )
    }

    @Test
    fun celebrationAfterWorkIsBriefAndOutOfShip() {
        val mode = resolveRobotMode(RobotInputs(celebrating = true), now)
        assertEquals(RobotMode.CELEBRATE, mode)
        assertTrue(mode.outOfShip)
        assertEquals(RobotExpression.HAPPY, RobotExpression.forMode(mode))
    }

    @Test
    fun typingStateFollowsKeystrokesAndPauseDebounce() {
        assertEquals(RobotTypingState.IDLE, resolveRobotTypingState("", now, now))
        assertEquals(RobotTypingState.IDLE, resolveRobotTypingState("   ", now, now))
        assertEquals(RobotTypingState.TYPING, resolveRobotTypingState("مرحب", now - 100, now))
        assertEquals(RobotTypingState.TYPING, resolveRobotTypingState("hello", now - (ROBOT_TYPING_PAUSE_MS - 1), now))
        assertEquals(RobotTypingState.PAUSED, resolveRobotTypingState("hello", now - ROBOT_TYPING_PAUSE_MS, now))
        assertEquals(RobotTypingState.PAUSED, resolveRobotTypingState("hello", now - 5_000, now))
        assertEquals(RobotTypingState.PAUSED, resolveRobotTypingState("hello", 0L, now))
        assertTrue(ROBOT_TYPING_PAUSE_MS in 700L..900L)
        assertEquals("typing", RobotTypingState.TYPING.id)
        assertEquals("paused", RobotTypingState.PAUSED.id)
        assertEquals("idle", RobotTypingState.IDLE.id)
    }

    @Test
    fun reducedMotionCollapsesPlayfulModes() {
        assertEquals(
            RobotMode.IDLE,
            resolveRobotMode(
                RobotInputs(reducedMotion = true, touchedAtMs = now, lastActiveMs = now - ROBOT_SLEEPY_AFTER_MS),
                now,
            ),
        )
    }

    @Test
    fun expressionsFollowMode() {
        assertEquals(RobotExpression.STARTLED, RobotExpression.forMode(RobotMode.FLEE))
        assertEquals(RobotExpression.SLEEPY, RobotExpression.forMode(RobotMode.SLEEPY))
        assertEquals(RobotExpression.CURIOUS, RobotExpression.forMode(RobotMode.ROAMING))
        assertEquals(RobotExpression.FOCUS, RobotExpression.forMode(RobotMode.WORKING))
        val bounced = RobotMotionState(bounced = true)
        assertEquals(RobotExpression.SURPRISED, robotExpressionFor(RobotMode.ROAMING, bounced))
        assertEquals(RobotExpression.STARTLED, robotExpressionFor(RobotMode.FLEE, bounced))
    }

    @Test
    fun tapReactionsAreVariedAndSmart() {
        assertEquals(RobotTapReaction.CELEBRATE, robotReactionForTap("double", 1))
        assertEquals(RobotTapReaction.FLEE, robotReactionForTap("single", 1))
        assertEquals(RobotTapReaction.SPIN, robotReactionForTap("single", 2))
        assertEquals(RobotTapReaction.PEEK, robotReactionForTap("single", 3))
        assertEquals(RobotTapReaction.PEEK, robotReactionForTap("single", 6))
        // Burst counting: quick repeats accumulate, a late tap starts over.
        assertEquals(1, robotTapBurstCount(0, 0L, now))
        assertEquals(2, robotTapBurstCount(1, now - 500, now))
        assertEquals(3, robotTapBurstCount(2, now - 500, now))
        assertEquals(1, robotTapBurstCount(3, now - ROBOT_TAP_BURST_MS - 1, now))
    }

    @Test
    fun waypointsWrapAndFleePicksFarthest() {
        assertEquals(robotWaypoint(0), robotWaypoint(ROBOT_WAYPOINTS.size))
        assertEquals(robotWaypoint(ROBOT_WAYPOINTS.size - 1), robotWaypoint(-1))
        val flee = robotFleeTarget(RobotWaypoint(0.55f, -0.35f))
        assertTrue(flee != RobotWaypoint(0.55f, -0.35f))
    }

    @Test
    fun motionStepMovesTowardTargetAndAdvancesWaypoint() {
        var state = RobotMotionState()
        repeat(30) { state = stepRobotMotion(state, robotWaypoint(1), dtMs = 50) }
        assertTrue(state.x > 0.2f)
        assertTrue(state.x <= 0.8f && state.y >= -0.8f)
        val arrived = stepRobotMotion(
            RobotMotionState(x = 0.55f, y = -0.35f, waypointIndex = 1),
            robotWaypoint(1),
            dtMs = 16,
        )
        assertEquals(2, arrived.waypointIndex)
    }

    @Test
    fun wallBounceReflectsSquashesAndFlips() {
        val hit = stepRobotMotion(
            RobotMotionState(x = 0.79f, y = 0f, vx = 2f, vy = 0f, facing = 1f, flip = 1f),
            RobotWaypoint(0.8f, 0f),
            dtMs = 100,
            bounds = 0.8f,
        )
        assertTrue(hit.bounced)
        assertEquals(1f, hit.squash, 0.001f)
        assertTrue(hit.vx < 0f)
        assertTrue(hit.x <= 0.8f)
        assertEquals(0f, hit.flip, 0.001f)
    }

    @Test
    fun hugeFrameGapCannotTeleport() {
        val state = stepRobotMotion(RobotMotionState(), RobotWaypoint(0.8f, 0.8f), dtMs = 60_000)
        assertTrue(kotlin.math.abs(state.x) <= 0.8f)
        assertTrue(kotlin.math.abs(state.y) <= 0.8f)
    }

    @Test
    fun stateJsonCarriesModeVariantTypingAndReactions() {
        val variant = AssistantVariant.parse("black-teal")!!
        val json = robotStateJson(
            RobotMode.TYPING_PAUSED, variant, reducedMotion = false, motionScale = 0.5f,
            typingState = RobotTypingState.PAUSED, flightHost = true,
            reactSeq = 3, react = RobotTapReaction.SPIN,
        )
        assertTrue(json.contains("\"mode\":\"paused\""))
        assertTrue(json.contains("\"typing\":\"paused\""))
        assertTrue(json.contains("\"variant\":\"black-teal\""))
        assertTrue(json.contains("\"accent\":\"#14B8A6\""))
        assertTrue(json.contains("\"outOfShip\":true"))
        assertTrue(json.contains("\"motionScale\":0.5"))
        assertTrue(json.contains("\"flightHost\":true"))
        assertTrue(json.contains("\"reactSeq\":3"))
        assertTrue(json.contains("\"react\":\"spin\""))
        val calm = robotStateJson(RobotMode.IDLE, AssistantVariant.DEFAULT, reducedMotion = true)
        assertTrue(calm.contains("\"reducedMotion\":true"))
        assertTrue(calm.contains("\"outOfShip\":false"))
        assertTrue(calm.contains("\"typing\":\"idle\""))
    }

    @Test
    fun allTwentyVariantsMapToGlbVariantNames() {
        assertEquals(20, ROBOT_GLB_VARIANTS.size)
        assertEquals(20, ROBOT_GLB_VARIANTS.toSet().size)
        for (id in ROBOT_GLB_VARIANTS) {
            assertEquals(id, robotGlbVariantName(id))
            assertEquals(id, AssistantVariant.parse(id)!!.id)
        }
        assertEquals("white-gold", robotGlbVariantName(null))
        assertEquals("white-gold", robotGlbVariantName("unknown"))
        assertEquals("black-teal", robotGlbVariantName(" Black-Teal "))
    }

    @Test
    fun bundledGlbCarriesTheFiftyExpressionsAndEveryBodyVariant() {
        val file = File("src/main/assets/" + ROBOT_MODEL_ASSET)
        assertTrue("GLB missing: " + file.absolutePath, file.isFile)
        val bytes = file.readBytes()
        assertTrue(bytes.size > 100_000)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x46546C67, buf.int) // 'glTF'
        assertEquals(2, buf.int)
        assertEquals(bytes.size, buf.int)
        val jsonLen = buf.int
        assertEquals(0x4E4F534A, buf.int) // 'JSON'
        val json = String(bytes, 20, jsonLen, Charsets.UTF_8)
        // v3 model (owner delivery 2026-12-26): uncompressed glTF with the 50
        // expression shape keys on six morph meshes, and the 20 body variants.
        assertTrue(json.contains("KHR_materials_variants"))
        assertTrue(json.contains("\"name\":\"Cradle\""))
        for (mesh in listOf("Eye_L", "Eye_R", "Icon_L", "Icon_R", "Drop_L", "Drop_R")) {
            assertTrue("missing morph mesh " + mesh, json.contains("\"name\":\"" + mesh + "\""))
        }
        // Every one of the fifty names the scene and the server agree on.
        for (t in listOf(
            "GazeLeft", "GazeRight", "GazeUp", "GazeDown", "ReadRTLStart", "ReadRTLEnd", "Blink", "Focus",
            "Thinking", "Happy", "Sad", "Angry", "Affection", "Surprise", "Playful", "Hearts", "BrokenHeart",
            "Tears", "TearWell", "StarEyes", "Sparkle", "XEyes", "Dizzy", "Confusion", "Curious", "Sleepy",
            "Asleep", "WinkLeft", "WinkRight", "Squint", "Laughing", "Crying", "Shocked", "Scared",
            "Determined", "Smug", "Bored", "Relieved", "Nervous", "Embarrassed", "Disappointed", "Suspicious",
            "Excited", "Melting", "Flame", "Swirl", "Annoyed", "Grateful", "HeartWink", "Loading",
        )) {
            assertTrue("missing expression target " + t, json.contains("\"" + t + "\""))
        }
        for (v in ROBOT_GLB_VARIANTS) {
            assertTrue("missing variant " + v, json.contains("\"name\":\"" + v + "\""))
        }
    }

    @Test
    fun offlineRuntimeShipsGltfLoaderMeshoptAndVariants() {
        val three = File("src/main/assets/" + ROBOT_THREE_ASSET).readText()
        assertTrue(three.contains("GLTFLoader"))
        assertTrue(three.contains("MeshoptDecoder") || three.contains("meshopt"))
        assertTrue(three.contains("KHR_materials_variants"))
        val scene = File("src/main/assets/" + ROBOT_SCENE_ASSET).readText()
        assertTrue(scene.contains("selectVariant"))
        assertTrue(scene.contains("morphTargetInfluences"))
        assertTrue(scene.contains("'paused'"))
        assertFalse(three.contains("https://cdn"))
        assertFalse(scene.contains("https://"))
    }

    @Test
    fun assetInterceptorOnlyServesTheBundledModel() {
        assertEquals(ROBOT_MODEL_ASSET, robotAssetForRequest("robot.invalid", "/models/musaidak-robot.glb"))
        assertNull(robotAssetForRequest("robot.invalid", "/models/other.glb"))
        assertNull(robotAssetForRequest("evil.example", "/models/musaidak-robot.glb"))
        assertNull(robotAssetForRequest(null, null))
    }

    @Test
    fun hostPageInjectsOfflineRuntimeSceneRoleAndModelUrl() {
        val page = buildAssistantRobotPage(
            threeJs = "window.THREE={};var x='</script>';",
            initialStateJson = robotStateJson(RobotMode.IDLE, AssistantVariant.DEFAULT, false),
            modelAvailable = false,
            sceneJs = "/*scene*/",
        )
        assertTrue(page.contains("__NAJE_ROBOT_ROLE=\"solo\""))
        assertTrue(page.contains("<\\/script>"))
        assertTrue(page.contains("var x='<\\/script>'"))
        assertTrue(page.contains("window.__NAJE_ROBOT_MODEL_URL=null"))
        assertTrue(page.contains("/*scene*/"))
        val withModel = buildAssistantRobotPage("window.THREE={};", "{}", modelAvailable = true, role = RobotSceneRole.FLIGHT)
        assertTrue(withModel.contains(ROBOT_MODEL_URL))
        assertTrue(withModel.contains("__NAJE_ROBOT_ROLE=\"flight\""))
    }

    @Test
    fun flightLayoutJsonPlacesDockAndComposerInCssPx() {
        val json = robotFlightLayoutJson(
            dockCxPx = 540f, dockCyPx = 100f, dockWidthPx = 130f,
            composerLeftPx = 30f, composerTopPx = 1900f, composerWidthPx = 1000f,
            overlayLeftPx = 0f, overlayTopPx = 0f, overlayWidthPx = 1080f, overlayHeightPx = 2200f,
            density = 2.5f, rtl = true, headerBottomPx = 180f,
        )
        assertTrue(json.contains("\"dock\":{\"x\":216.0,\"y\":40.0"))
        assertTrue(json.contains("\"bottom\":756.0"))
        assertTrue(json.contains("\"rtl\":true"))
        assertTrue(json.contains("\"flightUnit\":24.86"))
    }

    @Test
    fun typingGlidesCompactRobotDownAboveComposerAndReturnsWhenIdle() {
        // Composer typing state drives the mode: keystrokes -> peek, pause -> look at user, empty -> dock.
        assertEquals(RobotMode.TYPING_PEEK, resolveRobotMode(RobotInputs(typingState = resolveRobotTypingState("مرحب", now - 100, now)), now))
        assertEquals(RobotMode.TYPING_PAUSED, resolveRobotMode(RobotInputs(typingState = resolveRobotTypingState("مرحب", now - 2_000, now)), now))
        assertEquals(RobotMode.IDLE, resolveRobotMode(RobotInputs(typingState = resolveRobotTypingState("", now - 100, now)), now))
        assertTrue(RobotMode.TYPING_PEEK.outOfShip)
        assertTrue(RobotMode.TYPING_PAUSED.outOfShip)

        // Layout: safe-area bottom sits just above the real composer top, and the flying body is compact (~44dp).
        val density = 2.5f
        val json = robotFlightLayoutJson(
            dockCxPx = 540f, dockCyPx = 100f, dockWidthPx = 125f,
            composerLeftPx = 30f, composerTopPx = 1900f, composerWidthPx = 1000f,
            overlayLeftPx = 0f, overlayTopPx = 0f, overlayWidthPx = 1080f, overlayHeightPx = 2200f,
            density = density, rtl = true, headerBottomPx = 180f,
        )
        assertTrue(json.contains("\"bottom\":" + String.format(java.util.Locale.US, "%.1f", (1900f - 4f * density) / density)))
        assertTrue(json.contains("\"composer\":{\"left\":12.0,\"width\":400.0}"))
        val unit = Regex("\"flightUnit\":([0-9.]+)").find(json)!!.groupValues[1].toFloat()
        val bodyDp = unit * 1.77f
        assertTrue("flying body $bodyDp dp must be compact 40-46dp", bodyDp in 40f..46f)

        // Scene: typing / paused targets are placed right above the composer (area bottom), idle returns to the dock.
        val scene = File("src/main/assets/" + ROBOT_SCENE_ASSET).readText()
        assertTrue(scene.contains("if (m === 'typing' || m === 'paused')"))
        assertTrue(scene.contains("y: clamp(a.bottom - half + 2, a.top + half, a.bottom - half)"))
        assertTrue(scene.contains("phase = 'ret'"))

        // Host wiring: composer bounds + composer text feed the flight overlay.
        val bots = File("src/main/java/com/qelva/naje/Bots.kt").readText()
        assertTrue(bots.contains("robotStage.composerBounds = it.boundsInWindow()"))
        assertTrue(bots.contains("resolveRobotTypingState(input, lastComposerEditMs, robotNowMs)"))
        assertTrue(bots.contains("typingState = robotTypingState"))
    }
}
