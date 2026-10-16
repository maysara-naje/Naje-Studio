package com.qelva.naje

import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Runs the web's cvDocxXml through Rhino on the JVM and writes the docx parts for validation. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class DocxTest {
    @Test fun docx() { val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val cv = CvJs.obj(ctx, "demoCv")
        val xml = CvJs.str(ctx, "cvDocxXml", cv); java.io.File("/tmp/docxt/document.xml").writeText(xml) }
    @Test fun omni() { val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val st = AdPro().apply { pick["cameraMotion"] = "cinematic_pan"; pick["marketingGoal"] = "showcase"; aspect = "9:16" }
        java.io.File("/tmp/docxt/omni.txt").writeText(composeAdPrompt(ctx, "إعلان لعطر ورد", "hero_product", st, 10)) }
}
