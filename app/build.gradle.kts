import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.GradleException
import org.w3c.dom.Element
plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose"); id("io.github.takahirom.roborazzi"); id("com.google.gms.google-services") }
val lp = Properties().apply { rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }
android {
  namespace = "com.qelva.naje"; compileSdk = 36
  defaultConfig {
    applicationId = "com.qelva.naje"; minSdk = 26; targetSdk = 36; versionCode = 220; versionName = "2.0.0.20"
    buildConfigField("String", "FIREBASE_API_KEY", "\"${lp.getProperty("firebaseApiKey", "")}\"")
    buildConfigField("String", "API_BASE", "\"https://naje-ai.qelvaai.com\"")
  }
  val ks = Properties().apply { rootProject.file("keystore/keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }
  signingConfigs { create("release") { if (ks.isNotEmpty()) { storeFile = file(ks.getProperty("storeFile")); storePassword = ks.getProperty("storePassword"); keyAlias = ks.getProperty("keyAlias"); keyPassword = ks.getProperty("keyPassword") } } }
  buildTypes { release { isMinifyEnabled = true; isShrinkResources = true; isDebuggable = false; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro"); signingConfig = signingConfigs.getByName("release") } }
  buildFeatures { compose = true; buildConfig = true }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  kotlinOptions { jvmTarget = "17" }
  testOptions { unitTests { isIncludeAndroidResources = true; all { it.systemProperty("robolectric.pixelCopyRenderMode", "hardware") } } }
}
dependencies {
  testImplementation("junit:junit:4.13.2")
  testImplementation("org.robolectric:robolectric:4.14.1")
  testImplementation("io.github.takahirom.roborazzi:roborazzi:1.40.1")
  testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.40.1")
  testImplementation("androidx.compose.ui:ui-test-junit4")
  debugImplementation("androidx.compose.ui:ui-test-manifest")
  implementation(platform("androidx.compose:compose-bom:2025.06.01"))
  implementation("androidx.profileinstaller:profileinstaller:1.4.1")
  implementation("androidx.camera:camera-camera2:1.4.2"); implementation("androidx.camera:camera-lifecycle:1.4.2"); implementation("androidx.camera:camera-view:1.4.2") // f25 camera call // f7: installs src/main/baseline-prof.txt at install time
  implementation("androidx.compose.material3:material3")
  implementation("androidx.compose.material:material-icons-extended")
  implementation("androidx.activity:activity-compose:1.9.3")
  implementation("androidx.core:core-splashscreen:1.0.1")
  implementation("io.coil-kt:coil-compose:2.7.0")
  implementation("androidx.media3:media3-exoplayer:1.4.1"); implementation("androidx.media3:media3-ui:1.4.1")
  implementation("com.google.firebase:firebase-auth:23.1.0")
  implementation("com.google.firebase:firebase-messaging:24.1.0")
    implementation("androidx.webkit:webkit:1.12.1")
  implementation("androidx.credentials:credentials:1.3.0")
  implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
  implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
  implementation("com.google.android.gms:play-services-auth:21.2.0")
  implementation("com.squareup.okhttp3:okhttp:4.12.0")
  implementation("org.mozilla:rhino:1.7.15")
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
  implementation("com.android.billingclient:billing-ktx:8.0.0")
}

// ── Naje Security & Copy Guards (P08-09) ─────────────────────────────────────
val checkManifestPermissions by tasks.registering {
  group = "verification"
  description = "Fails if any AndroidManifest declares forbidden SMS/Call/CallLog/Contacts/Location permissions (P08-09)."
  val overrideManifestPath = providers.gradleProperty("permissionGuardManifest")
  val srcDir = file("src")
  doLast {
    val ownerDecisionRequired = setOf(
      "android.permission.READ_SMS",
      "android.permission.SEND_SMS",
      "android.permission.RECEIVE_SMS",
      "android.permission.RECEIVE_MMS",
      "android.permission.RECEIVE_WAP_PUSH",
      "android.permission.CALL_PHONE",
      "android.permission.READ_CALL_LOG",
      "android.permission.WRITE_CALL_LOG",
      "android.permission.PROCESS_OUTGOING_CALLS",
      "android.permission.ANSWER_PHONE_CALLS",
      "android.permission.READ_PHONE_NUMBERS",
      "android.permission.READ_PHONE_STATE",
    )
    val botLaneForbidden = setOf(
      "android.permission.READ_CONTACTS",
      "android.permission.WRITE_CONTACTS",
      "android.permission.ACCESS_FINE_LOCATION",
      "android.permission.ACCESS_COARSE_LOCATION",
      "android.permission.ACCESS_BACKGROUND_LOCATION",
    )
    val manifests = if (overrideManifestPath.isPresent) {
      listOf(file(overrideManifestPath.get()))
    } else {
      srcDir.listFiles()
        ?.map { it.resolve("AndroidManifest.xml") }
        ?.filter { it.isFile }
        ?.sortedBy { it.path }
        ?: emptyList()
    }
    if (manifests.isEmpty()) {
      throw GradleException("checkManifestPermissions: no AndroidManifest.xml files found to inspect.")
    }
    val dbf = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
    val androidNs = "http://schemas.android.com/apk/res/android"
    val violations = mutableListOf<String>()
    for (manifest in manifests) {
      if (!manifest.isFile) {
        violations += "Manifest not found: ${manifest.path}"
        continue
      }
      val doc = dbf.newDocumentBuilder().parse(manifest)
      for (tag in listOf("uses-permission", "uses-permission-sdk-23")) {
        val nodes = doc.getElementsByTagName(tag)
        for (i in 0 until nodes.length) {
          val el = nodes.item(i) as? Element ?: continue
          val perm = el.getAttributeNS(androidNs, "name").ifBlank { el.getAttribute("android:name") }.trim()
          if (perm in ownerDecisionRequired) {
            violations += "${manifest.path}: forbidden permission $perm (owner written decision required — P08-09)"
          } else if (perm in botLaneForbidden) {
            violations += "${manifest.path}: forbidden dangerous permission $perm (blocked by Bot lane privacy policy)"
          }
        }
      }
    }
    if (violations.isNotEmpty()) {
      throw GradleException(
        "Manifest permission guard FAILED (P08-09):\n" + violations.joinToString("\n") { "  - $it" }
      )
    }
    logger.lifecycle("checkManifestPermissions PASSED (${manifests.size} manifest(s) checked).")
  }
}

tasks.matching { it.name == "check" }.configureEach {
  dependsOn(checkManifestPermissions)
}
