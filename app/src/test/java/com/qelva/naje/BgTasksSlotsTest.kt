package com.qelva.naje

import android.os.Looper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BgTasksSlotsTest {

    private fun idle() {
        runCatching { Shadows.shadowOf(Looper.getMainLooper()).idle() }
    }

    @After fun cleanup() {
        BgTasks.items.removeAll { it.id.startsWith("t73-") }
        WorkLive.drop("t73-orphan-finish")
        WorkLive.drop("t73-orphan-update")
        WorkLive.drop("t73-restart")
        PreviewFlags.sub = ""
        idle()
    }

    @Test fun finishWithoutEntryDropsOrphanSlotInsteadOfLeaking() {
        WorkLive.appendOn("t73-orphan-finish", "stale log line")
        idle()
        assertEquals("stale log line", WorkLive.logOf("t73-orphan-finish").trim())
        // No BgTasks entry exists for this id (begin without start, or item removed
        // without drop): finish must release the slot rather than leak it.
        BgTasks.finish("t73-orphan-finish", "done")
        idle()
        assertEquals("", WorkLive.logOf("t73-orphan-finish"))
    }

    @Test fun restartKeepsLiveSlotInsteadOfDroppingIt() {
        PreviewFlags.sub = "bg-t73"
        BgTasks.start("t73-restart", "cv", "request text")
        idle()
        WorkLive.appendOn("t73-restart", "live log line")
        idle()
        // Restart of the same id (rerun during the previous finish grace window):
        // the live log must survive — dropping here would wipe the rerun's log.
        BgTasks.start("t73-restart", "cv", "request text")
        idle()
        assertTrue(WorkLive.logOf("t73-restart").contains("live log line"))
        assertEquals("running", BgTasks.items.first { it.id == "t73-restart" }.status)
    }

    @Test fun updateOnMissingEntryDoesNotCreateTaskButKeepsLogPathSafe() {
        // update() with no entry is a no-op for items; the line still lands in the
        // per-id slot (same as production streaming before start) without crashing.
        BgTasks.update("t73-orphan-update", listOf("stream line"))
        idle()
        assertTrue(BgTasks.items.none { it.id == "t73-orphan-update" })
        assertTrue(WorkLive.logOf("t73-orphan-update").contains("stream line"))
    }
}
