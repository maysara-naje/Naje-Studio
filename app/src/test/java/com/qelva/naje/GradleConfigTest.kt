package com.qelva.naje

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The declared compileSdk must be officially supported by the declared AGP.
 * Masking the mismatch with `android.suppressUnsupportedCompileSdk` hides real
 * aapt2/R8 behavior changes and mutes new-SDK lint (Android 16 / SDK 36 needs AGP 8.9+).
 */
class GradleConfigTest {
    private fun repoRoot(): File {
        val markers = listOf("settings.gradle.kts", "build.gradle.kts", "gradle.properties")
        return listOf(File("."), File(".."))
            .firstOrNull { d -> markers.all { File(d, it).isFile } }
            ?: error("repo root not found from " + File(".").absolutePath)
    }

    private fun agpAtLeast(version: String, major: Int, minor: Int): Boolean {
        val parts = version.trim().split('.').map { it.toIntOrNull() ?: 0 }
        val gotMaj = parts.getOrElse(0) { 0 }
        val gotMin = parts.getOrElse(1) { 0 }
        return gotMaj > major || (gotMaj == major && gotMin >= minor)
    }

    @Test fun noSuppressUnsupportedCompileSdk() {
        val props = File(repoRoot(), "gradle.properties").readText()
        val masked = props.lines().any {
            val t = it.trim()
            !t.startsWith("#") && t.startsWith("android.suppressUnsupportedCompileSdk")
        }
        assertFalse("gradle.properties must not mask an AGP/compileSdk mismatch", masked)
    }

    @Test fun agpOfficiallySupportsCompileSdk36() {
        val build = File(repoRoot(), "build.gradle.kts").readText()
        val m = Regex("""com\.android\.application[^"\n]*["']\s*\)?\s*version\s*["']([\d.]+)""").find(build)
            ?: error("AGP version not found in root build.gradle.kts")
        assertTrue(
            "AGP ${m.groupValues[1]} does not officially support compileSdk 36 (needs 8.9+)",
            agpAtLeast(m.groupValues[1], 8, 9),
        )
    }

    @Test fun compileAndTargetSdkAre36() {
        val app = File(repoRoot(), "app/build.gradle.kts").readText()
        assertTrue("compileSdk must be 36", app.contains("compileSdk = 36"))
        assertTrue("targetSdk must be 36", app.contains("targetSdk = 36"))
    }
}
