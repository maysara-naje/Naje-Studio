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
        val f = docxOut("document.xml").apply { writeText(xml) }
        assertTrue("empty docx xml", xml.contains("<w:document"))
        assertTrue("docx file not written", f.length() > 0) }

    @Test fun kotlinDocxBuildIsCleanAndComplete() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val cv = org.json.JSONObject()
            .put("lang", "ar")
            .put("fullName", "ليلى حسن")
            .put("headline", "مهندسة برمجيات")
            .put("city", "جدة").put("country", "السعودية")
            .put("phone", "+966500000000").put("email", "l@example.com")
            .put("linkedin", "https://linkedin.example/l").put("portfolio", "").put("github", "https://gh.example/l")
            .put("showPersonal", true).put("nationality", "سعودية")
            .put("summary", "سطر أول\u000Bسطر ثانٍ\nسطر ثالث")
            .put("experiences", org.json.JSONArray().put(
                org.json.JSONObject().put("title", "مهندسة").put("company", "").put("start", "2021").put("end", "").put("current", true).put("bullets", "بنت أنظمة"),
            ))
            .put("education", org.json.JSONArray().put(
                org.json.JSONObject().put("degreeLevel", "bachelor").put("field", "حاسب").put("school", "جامعة")
                    .put("gpa", "4.5").put("gpaScale", "5").put("year", "2020").put("showGpa", false),
            ))
            .put("skillsList", org.json.JSONArray().put(org.json.JSONObject().put("name", "Kotlin").put("level", "expert")))
            .put("languages", org.json.JSONArray().put(org.json.JSONObject().put("name", "الإنجليزية").put("level", "native")))
            .put("volunteer", "تطوع").put("military", "").put("references", "عند الطلب")
        val xml = buildCvDocxXml(ctx, cv)
        // Control chars stripped, newlines become breaks, complex-script sizing present.
        org.junit.Assert.assertFalse(xml.contains("\u000B"))
        org.junit.Assert.assertTrue(xml.contains("<w:br/>"))
        org.junit.Assert.assertTrue(xml.contains("<w:szCs"))
        org.junit.Assert.assertTrue(xml.contains("<w:bCs/>"))
        // Hidden GPA stays hidden and is translated when shown.
        org.junit.Assert.assertFalse(xml.contains("4.5"))
        org.junit.Assert.assertFalse(xml.contains("GPA"))
        // Dropped sections are back; no dangling dash for the empty company.
        org.junit.Assert.assertTrue(xml.contains("سعودية"))
        org.junit.Assert.assertTrue(xml.contains("linkedin.example"))
        org.junit.Assert.assertTrue(xml.contains("تطوع"))
        org.junit.Assert.assertTrue(xml.contains("عند الطلب"))
        org.junit.Assert.assertTrue(xml.contains("Kotlin"))
        org.junit.Assert.assertTrue(xml.contains("لغة أم"))
        org.junit.Assert.assertTrue(xml.contains("مهندسة"))
        org.junit.Assert.assertTrue(xml.contains("مهندسة  2021"))
        // Current job falls back to "الآن" without JS dependence on the company dash.
        org.junit.Assert.assertTrue(xml.contains("الآن"))
    }
    @Test fun omni() { val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val st = AdPro().apply { pick["cameraMotion"] = "cinematic_pan"; pick["marketingGoal"] = "showcase"; aspect = "9:16" }
        val prompt = composeAdPrompt(ctx, "إعلان لعطر ورد", "hero_product", st, 10)
        val f = docxOut("omni.txt").apply { writeText(prompt) }
        assertTrue("empty omni prompt", prompt.isNotBlank())
        assertTrue("omni prompt drops brief", prompt.contains("عطر"))
        assertTrue("omni file not written", f.length() > 0) }

    private fun docxOut(name: String): java.io.File {
        val dir = java.io.File("/tmp/docxt")
        check(dir.mkdirs() || dir.isDirectory) { "cannot create $dir" }
        return java.io.File(dir, name)
    }
}
