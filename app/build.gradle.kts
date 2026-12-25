import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.GradleException
import org.w3c.dom.Element
plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose"); id("io.github.takahirom.roborazzi") }
val hasGoogleServicesJson = file("google-services.json").isFile ||
  file("src").walkTopDown().maxDepth(2).any { it.isFile && it.name == "google-services.json" }
if (hasGoogleServicesJson) {
  apply(plugin = "com.google.gms.google-services")
}
// A shared Gradle home can cap the Gradle daemon below what this module's large Compose files need
// during codegen. Extra properties take precedence, so compile in a Kotlin daemon with its own heap.
extra["kotlin.compiler.execution.strategy"] = "daemon"
extra["kotlin.daemon.jvmargs"] = "-Xmx5g"
// The real google-services.json is gitignored and provisioned per-environment.
// When it is absent (clean checkout, CI without secrets), generate a clearly-dummy
// placeholder so the Google Services plugin can run for debug builds and unit tests.
// Release/production runs must still provision the real file; Firebase calls made
// with the placeholder will fail at runtime by design.
val providePlaceholderGoogleServices by tasks.registering {
  group = "build"
  description = "Writes a dummy app/google-services.json when no real one is present (never overwrites)."
  doLast {
    val candidates = listOf(
      file("src/debug/google-services.json"),
      file("src/release/google-services.json"),
      file("src/main/google-services.json"),
      file("google-services.json"),
    )
    if (candidates.none { it.isFile }) {
      file("google-services.json").writeText(
        """
        {
          "project_info": {"project_number": "0", "project_id": "naje-local-placeholder", "storage_bucket": "naje-local-placeholder.appspot.com"},
          "client": [{
            "client_info": {"mobilesdk_app_id": "1:0:android:0000000000000000000000", "android_client_info": {"package_name": "com.qelva.naje"}},
            "oauth_client": [
              {"client_id": "LOCAL_PLACEHOLDER_DO_NOT_USE", "client_type": 1, "android_info": {"package_name": "com.qelva.naje", "certificate_hash": "0000000000000000000000000000000000000000"}},
              {"client_id": "LOCAL_PLACEHOLDER_DO_NOT_USE", "client_type": 3}
            ],
            "api_key": [{"current_key": "LOCAL_PLACEHOLDER_DO_NOT_USE"}],
            "services": {"appinvite_service": {"other_platform_oauth_client": []}}
          }],
          "configuration_version": "1"
        }
        """.trimIndent(),
      )
      logger.warn("WARNING: no google-services.json found; wrote a LOCAL_PLACEHOLDER so the build can proceed. Firebase features will not work until the real file is provisioned.")
    }
  }
}
tasks.matching { it.name.matches(Regex("process.*GoogleServices")) }.configureEach {
  dependsOn(providePlaceholderGoogleServices)
}
val lp = Properties().apply { rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }
android {
  namespace = "com.qelva.naje"; compileSdk = 36
  defaultConfig {
    applicationId = "com.qelva.naje"; minSdk = 26; targetSdk = 36; versionCode = 245; versionName = "2.0.0.45"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    // FIREBASE_API_KEY is a public client key, not a secret — but a blank one means a broken
    // auth/notification setup. Warn loudly in every build; refuse release builds without it.
    // The value is never logged.
    val firebaseKey = lp.getProperty("firebaseApiKey").orEmpty()
    if (firebaseKey.isBlank()) {
      logger.warn("FIREBASE_API_KEY is missing (local.properties: firebaseApiKey). Firebase features will fail at runtime.")
      if (gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) }) {
        throw GradleException("FIREBASE_API_KEY is missing (local.properties: firebaseApiKey): refusing release build with a blank Firebase key.")
      }
    }
    buildConfigField("String", "FIREBASE_API_KEY", "\"${firebaseKey.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
    buildConfigField("String", "API_BASE", "\"https://naje-ai.qelvaai.com\"")
    if (!hasGoogleServicesJson) {
      resValue("string", "default_web_client_id", "")
    }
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
  androidTestImplementation(platform("androidx.compose:compose-bom:2025.06.01"))
  androidTestImplementation("androidx.compose.ui:ui-test-junit4")
  androidTestImplementation("androidx.test.ext:junit:1.1.5")
  androidTestImplementation("androidx.test:runner:1.5.2")
  androidTestImplementation("androidx.test:monitor:1.7.2")
  androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
  androidTestImplementation("androidx.test.espresso:espresso-idling-resource:3.6.1")
  androidTestImplementation("junit:junit:4.13.2")
  constraints {
    androidTestImplementation("org.jetbrains.kotlin:kotlin-stdlib-jdk7:1.9.20")
    androidTestImplementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8:1.9.20")
    androidTestImplementation("com.google.android.gms:play-services-fido:21.0.0")
    androidTestImplementation("com.google.android.datatransport:transport-api:3.1.0")
    androidTestImplementation("com.google.code.findbugs:jsr305:3.0.2")
  }
  implementation(platform("androidx.compose:compose-bom:2025.06.01"))
  implementation("androidx.profileinstaller:profileinstaller:1.4.1")
  implementation("androidx.camera:camera-camera2:1.4.2"); implementation("androidx.camera:camera-lifecycle:1.4.2"); implementation("androidx.camera:camera-view:1.4.2") // f25 camera call // f7: installs src/main/baseline-prof.txt at install time
  implementation("androidx.compose.material3:material3")
  implementation("androidx.compose.ui:ui-tooling-preview")
  implementation("androidx.compose.material:material-icons-extended")
  implementation("androidx.activity:activity-compose:1.9.3")
  implementation("androidx.core:core-splashscreen:1.0.1")
  implementation("io.coil-kt:coil-compose:2.7.0")
  // Animated WebP «مساعدك» previews (see AssistantRobotWebP.kt).
  implementation("io.coil-kt:coil-gif:2.7.0")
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

val checkVendorStrings by tasks.registering {
  group = "verification"
  description = "Fails if user-visible strings XML or non-admin Kotlin UI contain AI model/vendor names (P12-10)."
  val overrideResDir = providers.gradleProperty("vendorGuardResDir")
  val overrideKotlinDir = providers.gradleProperty("vendorGuardKotlinDir")
  val defaultResDir = file("src/main/res")
  val defaultKotlinDir = file("src/main/java/com/qelva/naje")
  doLast {
    val resDir = if (overrideResDir.isPresent) file(overrideResDir.get()) else defaultResDir
    val kotlinDir = if (overrideKotlinDir.isPresent) file(overrideKotlinDir.get()) else defaultKotlinDir

    val bannedVendorRe = Regex(
      """(?:\b(?:gemini|gpt(?:-\d[\w.-]*)?|openai|chatgpt|claude|anthropic|llama|mistral|deepseek|nvidia|nim|kimi|nemotron|grok|(?-i:Imagen)|veo|flux|elevenlabs|vertex(?:\s+ai)?|palm|bard|perplexity|cohere|midjourney|sora|dall-?e|qwen|sonnet|opus|haiku|google\s+ai(?:\s+studio)?|google\s+cloud|google\s+grounding|google\s+adk|google)\b|جيميني|جيمناي|أوبن\s*إيه\s*آي|كلود|غروك|جروك|شات\s*جي\s*بي\s*تي|محرك\s*بحث\s*جوجل|جوجل\s*كلاود|جوجل\s*إيه\s*آي)""",
      RegexOption.IGNORE_CASE,
    )
    val allowedPlatformGoogleRe = Regex(
      """(?:Google\s+Play|Google\s+Workspace|Google\s+Drive|Google\s+Docs|Google\s+Sheets|Google\s+Slides|Google\s+Forms|Google\s+Keep(?:/Note)?|Google\s+OAuth|Google\s+Connectors?|Google\s*/\s*Drive|Open\s+in\s+Google|Continue\s+with\s+Google|No\s+Google\s+account|Connect\s+your\s+Google\s+account|Continuar\s+con\s+Google|cuenta\s+de\s+Google|Continuer\s+avec\s+Google|compte\s+Google|Google\s+ile\s+devam\s+et|Google\s+hesab[ıi]|موصلات\s+Google|فتح\s+في\s+Google|حساب\s+Google|باستخدام\s+Google|مع\s+Google|Continuar\s+com\s+o\s+Google|conta\s+Google|Mit\s+Google\s+fortfahren|Google-Konto|Google-Play|使用\s*Google\s*继续|Google\s*账户|Google\s*で続ける|Google\s*アカウント|Google\s*से\s*जारी\s*रखें|Google\s*खाता)""",
      RegexOption.IGNORE_CASE,
    )
    val adminFileRe = Regex("""^Admin.*\.kt$""")
    val scrubberFiles = setOf("L10n.kt", "BotEvents.kt", "Dictation.kt", "AiStudio.kt", "Campaign.kt")
    val internalWireIds = setOf("veo", "veo-lite", "veo-pro", "veo-ultra", "veo-3.1", "veo-3.1-lite", "gemini-2.5", "google", "google-workspace", "google_workspace")
    val allowedLiteralsByFile = mapOf(
      "BuildSettingsSeo.kt" to setOf(
        "Google search preview",
        "معاينة نتيجة جوجل",
        "Optimize appearance in Google and social media",
      ),
      "WebChat.kt" to setOf("An auth form with a Google button."),
    )
    val stringLitRe = Regex(""""([^"\\]*(?:\\.[^"\\]*)*)"""")
    val debugLogCallRe = Regex("""\b(?:Log\.[dvie]|dlog|println)\s*\(""")
    // A url is a technical token: strip it, then scan the prose around it — never skip the literal.
    val urlRe = Regex("""https?://\S+""")
    // Technical wire tokens: stripped before scanning, never exempt a whole literal.
    val technicalTokenRe = Regex("""com\.google\.|googleapis\.com|play-services|android\.permission\.|cloud\.google\.com|googleusercontent\.com""")
    // Scrub/blocklist definitions must name vendor terms to catch them — never user-visible.
    val blocklistStartRe = Regex("""^\s*(?:private\s+|internal\s+)?val\s+(?:BLOCKED_\w+|GROUNDING_\w+)\s*=\s*(?:listOf|setOf)\(""")
    // Scrub/denylist regexes named *_RE, *VENDOR*, *PROVIDER* or *SCRUB* (e.g. VENDOR_OR_TECH, SERVER_PROVIDER_REGEX, VENDOR_IN_ERROR).
    val scrubReStartRe = Regex("""\bval\s+\w*(?:_RE|VENDOR|PROVIDER|SCRUB)\w*\s*=\s*Regex\s*\(""")
    // Same declaration split across lines: val NAME = then Regex(...) on the next line.
    val scrubReDeclOnlyRe = Regex("""\bval\s+\w*(?:_RE|VENDOR|PROVIDER|SCRUB)\w*\s*=\s*$""")

    // Net quote-aware parenthesis depth of a snippet (regex patterns are self-balanced,
    // so parens inside their strings never corrupt the balance).
    fun parenDepth(s: String): Int {
      var d = 0
      var inS = false
      var i = 0
      while (i < s.length) {
        val c = s[i]
        if (inS) {
          if (c == '\\') i++
          else if (c == '"') inS = false
        } else when (c) {
          '"' -> inS = true
          '(' -> d++
          ')' -> d--
        }
        i++
      }
      return d
    }

    fun findBanned(text: String): String? =
      bannedVendorRe.find(allowedPlatformGoogleRe.replace(text, ""))?.value

    // Removes the argument list of the first Log./dlog/println call on a line (quote-aware balanced
    // parens), so logcat-only messages stay exempt without hiding a co-located UI literal.
    fun stripLogCallArgs(code: String): String {
      val m = debugLogCallRe.find(code) ?: return code
      var depth = 0
      var inStr = false
      var i = m.range.last // index of '('
      while (i < code.length) {
        val c = code[i]
        if (inStr) {
          if (c == '\\') i++
          else if (c == '"') inStr = false
        } else when (c) {
          '"' -> inStr = true
          '(' -> depth++
          ')' -> { depth--; if (depth == 0) return code.substring(0, m.range.first) + code.substring(i + 1) }
        }
        i++
      }
      return code.substring(0, m.range.first)
    }

    val violations = mutableListOf<String>()
    val dbf = DocumentBuilderFactory.newInstance()

    // 1. Scan Android string XML resources
    if (resDir.isDirectory) {
      val xmlFiles = resDir.walkTopDown()
        .filter { it.isFile && it.name.startsWith("strings") && it.extension == "xml" }
        .sortedBy { it.path }
        .toList()
      for (xmlFile in xmlFiles) {
        val doc = dbf.newDocumentBuilder().parse(xmlFile)
        val children = doc.documentElement.childNodes
        for (i in 0 until children.length) {
          val el = children.item(i) as? Element ?: continue
          val name = el.getAttribute("name").trim()
          if (name.startsWith("admin_")) continue
          when (el.tagName) {
            "string" -> {
              // Ordinary words in their own language, not model names:
              // Spanish "imagen"/"llama", French "flux".
              val rawText = el.textContent.orEmpty()
              val text = when (xmlFile.parentFile.name) {
                "values-es" -> rawText.replace(Regex("(?i)\\b(?:imagen|llama)\\b"), "")
                "values-fr" -> rawText.replace(Regex("(?i)\\bflux\\b"), "")
                else -> rawText
              }
              findBanned(text)?.let { hit ->
                violations += "${xmlFile.parentFile.name}/${xmlFile.name} <string name=\"$name\">: banned vendor/model term '$hit'"
              }
            }
            "string-array", "plurals" -> {
              val items = el.getElementsByTagName("item")
              for (j in 0 until items.length) {
                val text = items.item(j).textContent.orEmpty()
                findBanned(text)?.let { hit ->
                  violations += "${xmlFile.parentFile.name}/${xmlFile.name} <${el.tagName} name=\"$name\">: banned vendor/model term '$hit'"
                }
              }
            }
          }
        }
      }
    }

    // 2. Scan non-admin Kotlin Compose UI string literals
    if (kotlinDir.isDirectory) {
      val ktFiles = kotlinDir.walkTopDown()
        .filter { it.isFile && it.extension == "kt" }
        .sortedBy { it.path }
        .toList()
      for (ktFile in ktFiles) {
        val fname = ktFile.name
        if (adminFileRe.matches(fname)) continue
        // Generated i18n dictionaries: translations verified vendor-free by the
        // language workers; Spanish "imagen"/"llama" are ordinary words there.
        if (fname.startsWith("I18nDict")) continue
        val fileAllowed = allowedLiteralsByFile[fname].orEmpty()
        var inBlockComment = false
        val lines = ktFile.readLines()
        var inBlocklist = false
        var inScrubRe = false
        var scrubDepth = 0
        for (idx in lines.indices) {
          val rawLine = lines[idx]
          val lineno = idx + 1
          if (rawLine.contains("vendor-guard-allow: admin")) continue
          var line = rawLine
          if (inBlockComment) {
            val endIdx = line.indexOf("*/")
            if (endIdx >= 0) {
              line = line.substring(endIdx + 2)
              inBlockComment = false
            } else {
              continue
            }
          }
          while (line.contains("/*")) {
            val startIdx = line.indexOf("/*")
            val endIdx = line.indexOf("*/", startIdx + 2)
            if (endIdx >= 0) {
              line = line.substring(0, startIdx) + line.substring(endIdx + 2)
            } else {
              line = line.substring(0, startIdx)
              inBlockComment = true
              break
            }
          }
          val code = line.replace(Regex("""(?<!:)//.*$"""), "")
          if (inBlocklist) {
            if (code.trim() == ")") inBlocklist = false
            continue
          }
          if (blocklistStartRe.containsMatchIn(code)) { inBlocklist = true; continue }
          if (inScrubRe) {
            scrubDepth += parenDepth(code)
            if (scrubDepth <= 0) inScrubRe = false
            continue
          }
          if (scrubReDeclOnlyRe.containsMatchIn(code)) { inScrubRe = true; scrubDepth = 0; continue }
          if (inScrubRe && scrubDepth == 0 && code.trimStart().startsWith("Regex(")) {
            scrubDepth = parenDepth(code.substring(code.indexOf("Regex(") + 5))
            if (scrubDepth <= 0) inScrubRe = false
            continue
          }
          val scrubStart = scrubReStartRe.find(code)
          if (scrubStart != null) {
            scrubDepth = parenDepth(code.substring(scrubStart.range.last))
            if (scrubDepth > 0) inScrubRe = true
            continue
          }
          val isScrubber = fname in scrubberFiles && (
            code.contains("Regex(") ||
              code.contains("to \"Naje") ||
              code.contains("to \"ناجي\"") ||
              code.contains("SCRUB") ||
              code.contains("BRAND") ||
              code.contains("(?i)") ||
              code.contains("(?:") ||
              code.contains("naje_adk_computer_agent") ||
              code.contains("speech\\.googleapis")
            )
          if (isScrubber) continue
          // Logcat-only text stays exempt, but a UI literal sharing the line must not hide behind it.
          val scannableCode = stripLogCallArgs(code)
          for (m in stringLitRe.findAll(scannableCode)) {
            val lit = m.groupValues[1]
            if (lit in fileAllowed) continue
            if (lit.lowercase() in internalWireIds) continue
            if (lit.startsWith("/api/")) continue
            val scannable = technicalTokenRe.replace(urlRe.replace(lit, ""), "")
            if (scannable.isBlank()) continue
            findBanned(scannable)?.let { hit ->
              violations += "$fname:$lineno: banned vendor/model term '$hit' in \"${lit.take(100)}\""
            }
          }
        }
      }
    }

    if (violations.isNotEmpty()) {
      throw GradleException(
        "Vendor/model strings guard FAILED (P12-10):\n" + violations.joinToString("\n") { "  - $it" }
      )
    }
    logger.lifecycle("checkVendorStrings PASSED (user-visible strings & non-admin Kotlin UI clean).")
  }
}

val checkI18nCoverage by tasks.registering(Exec::class) {
  group = "verification"
  description = "Fails on missing i18n keys/placeholders/dictionary entries or uncovered Arabic UI literals (10 languages + system default)."
  workingDir = rootProject.projectDir
  commandLine("python3", "tools/i18n_coverage.py")
}

val checkNajeGuards by tasks.registering {
  group = "verification"
  description = "Runs all Naje Bot security & copy guards (manifest permissions + vendor strings + i18n coverage)."
  dependsOn(checkManifestPermissions, checkVendorStrings, checkI18nCoverage)
}

tasks.matching { it.name == "check" }.configureEach {
  dependsOn(checkVendorStrings)
}
