package com.qelva.naje

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Runs the web's cvDocxXml through Rhino on the JVM and writes the docx parts for validation. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class DocxTest {
    @Test fun docx() { val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val cv = CvJs.obj(ctx, "demoCv")
        val xml = CvJs.str(ctx, "cvDocxXml", cv)
        val out = java.io.File("/tmp/docxt").apply { mkdirs() }
        val f = java.io.File(out, "document.xml").apply { writeText(xml) }
        assertTrue("empty docx xml", xml.contains("<w:document"))
        assertTrue("docx file not written", f.length() > 0) }
    @Test fun omni() { val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val st = AdPro().apply { pick["cameraMotion"] = "cinematic_pan"; pick["marketingGoal"] = "showcase"; aspect = "9:16" }
        val prompt = composeAdPrompt(ctx, "إعلان لعطر ورد", "hero_product", st, 10)
        val out = java.io.File("/tmp/docxt").apply { mkdirs() }
        val f = java.io.File(out, "omni.txt").apply { writeText(prompt) }
        assertTrue("empty omni prompt", prompt.isNotBlank())
        assertTrue("omni prompt drops brief", prompt.contains("عطر"))
        assertTrue("omni file not written", f.length() > 0) }
}
