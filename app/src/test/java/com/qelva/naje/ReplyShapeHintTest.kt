package com.qelva.naje

import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/**
 * The first text turn must not upload a reply-shape catalog.
 * Widget, craft, and rich-reply protocols load on the server when the model calls find_capability.
 */
class ReplyShapeHintTest {
    @Test
    fun chatSourcesDoNotAppendReplyShapeHint() {
        val srcRoot = listOf(
            File("src/main/java/com/qelva/naje"),
            File("app/src/main/java/com/qelva/naje"),
        ).first { it.exists() }
        val web = File(srcRoot, "WebChat.kt").readText()
        val blocks = File(srcRoot, "Blocks.kt").readText()
        assertFalse("WebChat must not append ReplyShape", web.contains("ReplyShape"))
        assertFalse("WebChat must not embed the reply-shape catalog", web.contains("Reply shape"))
        assertFalse("Blocks must not keep the client reply-shape catalog", blocks.contains("object ReplyShape"))
        assertFalse(blocks.contains("const val HINT"))
    }
}
