package com.qelva.naje

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Launcher icon preview: adaptive layers under circle / squircle masks, themed (monochrome) variant, and the splash mark. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35], qualifiers = "w400dp-h500dp-xxhdpi")
class IconShot {
    @get:Rule val rule = createComposeRule()
    @Test fun icon() {
        rule.setContent {
            Column(Modifier.fillMaxSize().background(Color(0xFFE8E8E8)).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    for (shape in listOf(CircleShape, RoundedCornerShape(30.dp))) Box(Modifier.size(108.dp).clip(shape)) {
                        Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.fillMaxSize()); Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize()) }
                    Box(Modifier.size(108.dp).clip(CircleShape).background(Color(0xFF2E3A2F))) {   // themed icon example
                        Image(painterResource(R.drawable.ic_launcher_monochrome), null, Modifier.fillMaxSize(), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFFCFE6C9))) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(150.dp).background(Color.White), contentAlignment = Alignment.Center) { Image(painterResource(R.drawable.ic_splash_ring_light), null, Modifier.size(140.dp)) }
                    Box(Modifier.size(150.dp).background(Color(0xFF100E0C)), contentAlignment = Alignment.Center) { Image(painterResource(R.drawable.ic_splash_ring_dark), null, Modifier.size(140.dp), colorFilter = null) }
                }
                Text("adaptive (circle, squircle) · monochrome · ring splash", fontSize = 12.sp, color = Color.DarkGray)
            }
        }
        rule.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("/workspace/naje-android/screens/36-launcher-icon.png")
    }

    @Test fun launcherResourcesResolve() {
        val resources = RuntimeEnvironment.getApplication().resources
        assertNotNull(resources.getDrawable(R.mipmap.ic_launcher, null))
        assertNotNull(resources.getDrawable(R.mipmap.ic_launcher_round, null))
        assertNotNull(resources.getDrawable(R.drawable.ic_launcher_background, null))
        assertNotNull(resources.getDrawable(R.drawable.ic_launcher_foreground, null))
        assertNotNull(resources.getDrawable(R.drawable.ic_launcher_monochrome, null))
        assertNotNull(resources.getDrawable(R.drawable.ic_tile_naje, null))
        assertNotNull(resources.getDrawable(R.drawable.ic_splash_ring_light, null))
        assertNotNull(resources.getDrawable(R.drawable.ic_splash_ring_dark, null))
        assertNotNull(resources.getDrawable(R.drawable.naje_n_ring_dark, null))
        assertNotNull(resources.getDrawable(R.drawable.naje_n_ring_light, null))
        assertNotNull(resources.getDrawable(R.drawable.naje_n_white, null))
        assertNotNull(resources.getDrawable(R.drawable.naje_n_black, null))
        assertNotNull(BitmapFactory.decodeResource(resources, R.drawable.ic_stat_naje))
    }
}
