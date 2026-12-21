package com.qelva.naje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** D2: robot mode resolution, waypoints, flip/wall-bounce, scene payload. Pure logic. */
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
    fun typingPeekAndFleePriorities() {
        assertEquals(
            RobotMode.TYPING_PEEK,
            resolveRobotMode(RobotInputs(typing = true, working = true, lastActiveMs = now), now),
        )
        assertEquals(
            RobotMode.FLEE,
            resolveRobotMode(
                RobotInputs(typing = true, working = true, touchedAtMs = now - 100, lastActiveMs = now),
                now,
            ),
        )
        // Flee expires back to the underlying activity.
        assertEquals(
            RobotMode.WORKING,
            resolveRobotMode(
                RobotInputs(working = true, touchedAtMs = now - ROBOT_FLEE_MS, lastActiveMs = now),
                now,
            ),
        )
    }

    @Test
    fun idleRoamsThenSleeps() {
        assertEquals(RobotMode.IDLE, resolveRobotMode(RobotInputs(lastActiveMs = now), now))
        assertEquals(
            RobotMode.ROAMING,
            resolveRobotMode(RobotInputs(lastActiveMs = now - ROBOT_ROAM_AFTER_MS), now),
        )
        assertEquals(
            RobotMode.SLEEPY,
            resolveRobotMode(RobotInputs(lastActiveMs = now - ROBOT_SLEEPY_AFTER_MS), now),
        )
        assertFalse(RobotMode.SLEEPY.outOfShip)
        assertFalse(RobotMode.IDLE.outOfShip)
        assertTrue(RobotMode.ROAMING.outOfShip)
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
    fun stateJsonCarriesModeVariantAndMotionFlags() {
        val variant = AssistantVariant.parse("black-teal")!!
        val json = robotStateJson(RobotMode.WORKING, variant, reducedMotion = false, motionScale = 0.5f)
        assertTrue(json.contains("\"mode\":\"working\""))
        assertTrue(json.contains("\"variant\":\"black-teal\""))
        assertTrue(json.contains("\"accent\":\"#14B8A6\""))
        assertTrue(json.contains("\"outOfShip\":true"))
        assertTrue(json.contains("\"motionScale\":0.5"))
        val calm = robotStateJson(RobotMode.IDLE, AssistantVariant.DEFAULT, reducedMotion = true)
        assertTrue(calm.contains("\"reducedMotion\":true"))
        assertTrue(calm.contains("\"outOfShip\":false"))
    }

    @Test
    fun hostPageInjectsThreeAndEscapesScriptClose() {
        val page = buildAssistantRobotPage(
            threeJs = "window.THREE={};var x='</script>';",
            initialStateJson = robotStateJson(RobotMode.IDLE, AssistantVariant.DEFAULT, false),
            modelAvailable = false,
        )
        assertTrue(page.contains("NajeRobot"))
        assertTrue(page.contains("<\\/script>"))
        assertTrue(page.contains("var modelUrl=null"))
        val withModel = buildAssistantRobotPage("window.THREE={};", "{}", modelAvailable = true)
        assertTrue(withModel.contains("robot.invalid/models/musaidak-robot.glb"))
    }
}
