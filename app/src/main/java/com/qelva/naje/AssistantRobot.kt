package com.qelva.naje

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.io.ByteArrayInputStream
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sqrt

/*
 * D2 + GLB — the real 3D «مساعدك» robot on Android.
 *
 * Host: transparent, lazy WebViews running the bundled, fully offline
 * assets/stage/robot-three.min.js (three r170 core + GLTFLoader + meshopt
 * decoder + KHR_materials_variants) and assets/stage/robot-scene.js.
 *
 * Model: assets/models/musaidak-robot.glb (the same file the website uses) is
 * served to the page through shouldInterceptRequest from app assets — never
 * the network — and the 20 colour variants are selected through the GLB's own
 * KHR_materials_variants mappings, exactly like the web. The procedural robot
 * remains only as an automatic fallback if the GLB cannot be loaded.
 *
 * Chat choreography: the header spaceship hosts the docked robot (role
 * "dock"); a transparent, touch-through overlay (role "flight") lets the Core
 * fly out of the ship: down to the composer while the user types (head/eyes
 * scan left ↔ right), turning to look straight at the user when typing
 * pauses, roaming while background work / a reply runs, and back into the
 * spaceship when everything is idle.
 */

// ── Pure state logic (unit-tested, no Android) ──────────────────────────────

/** What the robot is doing. [id] is the wire value sent to the JS scene. */
enum class RobotMode(val id: String) {
    IDLE("idle"),           // docked in the spaceship, gentle breathing
    ROAMING("roaming"),     // legacy wire value (idle no longer leaves the ship)
    WORKING("working"),     // out of the ship while background work / a reply runs
    TYPING_PEEK("typing"),  // floated down to the composer, reading left ↔ right
    TYPING_PAUSED("paused"),// still by the composer, looking straight at the user
    CELEBRATE("celebrate"), // brief happy bounce after work / a reply finishes
    FLEE("flee"),           // legacy wire value (tap reactions are sent separately)
    SLEEPY("sleepy");       // docked, eyes half closed after long idle

    /** True while the robot should be out of its spaceship/cradle. */
    val outOfShip: Boolean
        get() = this == ROAMING || this == WORKING || this == TYPING_PEEK ||
            this == TYPING_PAUSED || this == CELEBRATE || this == FLEE

    companion object {
        fun of(id: String?): RobotMode = values().firstOrNull { it.id == id?.trim()?.lowercase() } ?: IDLE
    }
}

/** Eye/face expression the scene should show for a mode (web eyes parity). */
enum class RobotExpression(val id: String) {
    NEUTRAL("neutral"), CURIOUS("curious"), SURPRISED("surprised"),
    STARTLED("startled"), HAPPY("happy"), SLEEPY("sleepy"), FOCUS("focus");

    companion object {
        fun forMode(mode: RobotMode): RobotExpression = when (mode) {
            RobotMode.IDLE -> NEUTRAL
            RobotMode.ROAMING -> CURIOUS
            RobotMode.WORKING -> FOCUS
            RobotMode.TYPING_PEEK -> CURIOUS
            RobotMode.TYPING_PAUSED -> CURIOUS
            RobotMode.CELEBRATE -> HAPPY
            RobotMode.FLEE -> STARTLED
            RobotMode.SLEEPY -> SLEEPY
        }
    }
}

const val ROBOT_FLEE_MS = 900L
const val ROBOT_ROAM_AFTER_MS = 6_000L
const val ROBOT_SLEEPY_AFTER_MS = 45_000L
/** Typing is "paused" this long after the last composer edit (700–900 ms window). */
const val ROBOT_TYPING_PAUSE_MS = 800L
/** Celebration window after background work / a reply finishes. */
const val ROBOT_CELEBRATE_MS = 1_600L
/** Repeated taps inside this window count as one burst. */
const val ROBOT_TAP_BURST_MS = 2_500L

/** Composer typing state sent to the scene: 'typing' | 'paused' | 'idle'. */
enum class RobotTypingState(val id: String) { IDLE("idle"), TYPING("typing"), PAUSED("paused") }

/**
 * Real keystroke state from the composer. Empty composer → idle; edited within
 * [ROBOT_TYPING_PAUSE_MS] → typing (scan left ↔ right); text present but no edit
 * for longer → paused (look at the user). Pure.
 */
fun resolveRobotTypingState(composerText: String, lastEditMs: Long, nowMs: Long): RobotTypingState {
    if (composerText.isBlank()) return RobotTypingState.IDLE
    if (lastEditMs <= 0L) return RobotTypingState.PAUSED
    val since = nowMs - lastEditMs
    return if (since in 0 until ROBOT_TYPING_PAUSE_MS) RobotTypingState.TYPING else RobotTypingState.PAUSED
}

/**
 * Inputs the host screen knows about. [working] must be true while ANY
 * background work or reply/streaming is active so the robot stays out of the ship.
 */
data class RobotInputs(
    val working: Boolean = false,
    val typing: Boolean = false,
    val touchedAtMs: Long = 0L,
    val lastActiveMs: Long = 0L,
    val reducedMotion: Boolean = false,
    val foreground: Boolean = true,
    val typingState: RobotTypingState? = null,
    val celebrating: Boolean = false,
)

/**
 * Mode resolution, highest priority first:
 * typing (active keystrokes → peek + scan) → paused typing (look at user) →
 * working (out of ship) → celebrate → sleepy → idle (docked).
 * With no background work, no reply and no typing the robot is docked in the
 * spaceship; it never roams away while idle. In the background it docks unless
 * work is running.
 */
fun resolveRobotMode(inputs: RobotInputs, nowMs: Long): RobotMode {
    val typingState = inputs.typingState
        ?: if (inputs.typing) RobotTypingState.TYPING else RobotTypingState.IDLE
    if (!inputs.foreground) return if (inputs.working) RobotMode.WORKING else RobotMode.IDLE
    if (typingState == RobotTypingState.TYPING) return RobotMode.TYPING_PEEK
    if (typingState == RobotTypingState.PAUSED) return RobotMode.TYPING_PAUSED
    if (inputs.working) return RobotMode.WORKING
    if (inputs.celebrating && !inputs.reducedMotion) return RobotMode.CELEBRATE
    if (inputs.reducedMotion) return RobotMode.IDLE
    val idleFor = if (inputs.lastActiveMs > 0L) nowMs - inputs.lastActiveMs else 0L
    if (idleFor >= ROBOT_SLEEPY_AFTER_MS) return RobotMode.SLEEPY
    return RobotMode.IDLE
}

/** Playful tap reactions (wire ids understood by robot-scene.js). */
enum class RobotTapReaction(val id: String) {
    FLEE("flee"), SPIN("spin"), WIGGLE("wiggle"), SHY("shy"), FLIP("flip"),
    PEEK("peek"), CELEBRATE("celebrate");
}

/**
 * Picks a varied, lightweight reaction: double-tap celebrates; the 3rd and later
 * taps of a quick burst make it duck and peek back out curiously; otherwise it
 * cycles shy dodge/flee → joyful spin → happy wiggle → mini-flip. Pure.
 */
fun robotReactionForTap(kind: String, burstCount: Int): RobotTapReaction {
    if (kind.trim().lowercase() == "double") return RobotTapReaction.CELEBRATE
    if (burstCount >= 3) return RobotTapReaction.PEEK
    return when (Math.floorMod(burstCount - 1, 4)) {
        0 -> RobotTapReaction.FLEE
        1 -> RobotTapReaction.SPIN
        2 -> RobotTapReaction.WIGGLE
        else -> RobotTapReaction.FLIP
    }
}

/** Burst counter for repeated taps. Pure. */
fun robotTapBurstCount(previousCount: Int, previousTapMs: Long, nowMs: Long): Int =
    if (previousTapMs > 0L && nowMs - previousTapMs in 0..ROBOT_TAP_BURST_MS) previousCount + 1 else 1

/** The 20 GLB colour variants (KHR_materials_variants names), web parity. */
val ROBOT_GLB_VARIANTS: List<String> = listOf("white", "black").flatMap { body ->
    listOf("gold", "green", "purple", "blue", "pink", "red", "orange", "cyan", "yellow", "teal").map { "$body-$it" }
}

/** Maps an assistant variant id onto a GLB variant name; unknown ids → white-gold. Pure. */
fun robotGlbVariantName(variantId: String?): String {
    val id = variantId?.trim()?.lowercase().orEmpty()
    return if (id in ROBOT_GLB_VARIANTS) id else "white-gold"
}

/** Normalised roaming target in [-1, 1]² view space (0,0 = dock centre). */
data class RobotWaypoint(val x: Float, val y: Float)

/** Deterministic playful circuit; index wraps. Pure. */
val ROBOT_WAYPOINTS: List<RobotWaypoint> = listOf(
    RobotWaypoint(0f, 0f),
    RobotWaypoint(0.55f, -0.35f),
    RobotWaypoint(-0.5f, -0.55f),
    RobotWaypoint(-0.6f, 0.25f),
    RobotWaypoint(0.45f, 0.45f),
    RobotWaypoint(0f, -0.65f),
)

fun robotWaypoint(index: Int): RobotWaypoint =
    ROBOT_WAYPOINTS[Math.floorMod(index, ROBOT_WAYPOINTS.size)]

/** Where a fleeing robot darts: the waypoint farthest from [from]. Pure. */
fun robotFleeTarget(from: RobotWaypoint): RobotWaypoint =
    ROBOT_WAYPOINTS.maxByOrNull { w ->
        val dx = w.x - from.x
        val dy = w.y - from.y
        dx * dx + dy * dy
    } ?: ROBOT_WAYPOINTS[0]

/**
 * Kinematic snapshot the scene consumes. [facing] is -1/+1 (flip direction),
 * [flip] 0..1 progress of a 180°/360° turn, [squash] 0..1 wall-bounce squash,
 * [bounced] true only on the step that hit a wall (surprised eyes).
 */
data class RobotMotionState(
    val x: Float = 0f,
    val y: Float = 0f,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val facing: Float = 1f,
    val flip: Float = 0f,
    val squash: Float = 0f,
    val bounced: Boolean = false,
    val waypointIndex: Int = 0,
)

/**
 * One motion step toward [target] inside square [bounds] (normalised units).
 * Reaching the target advances the waypoint; crossing a wall reflects the
 * velocity, flips facing and reports a squash + bounce. Pure and clamped so
 * a huge frame gap can never teleport the robot out of its box.
 */
fun stepRobotMotion(
    state: RobotMotionState,
    target: RobotWaypoint,
    dtMs: Long,
    bounds: Float = 0.8f,
    speed: Float = 0.9f,
): RobotMotionState {
    val dt = (dtMs.coerceIn(0L, 100L)) / 1000f
    val dx = target.x - state.x
    val dy = target.y - state.y
    val dist = sqrt(dx * dx + dy * dy)
    var waypointIndex = state.waypointIndex
    var vx = state.vx
    var vy = state.vy
    if (dist < 0.05f) {
        waypointIndex += 1
        vx *= 0.4f
        vy *= 0.4f
    } else {
        // Ease toward the target velocity instead of snapping to it.
        val wantVx = dx / dist * speed
        val wantVy = dy / dist * speed
        val blend = (dt * 3f).coerceIn(0f, 1f)
        vx += (wantVx - vx) * blend
        vy += (wantVy - vy) * blend
    }
    var x = state.x + vx * dt
    var y = state.y + vy * dt
    var bounced = false
    var squash = (state.squash - dt * 4f).coerceAtLeast(0f)
    if (x > bounds || x < -bounds) {
        x = x.coerceIn(-bounds, bounds)
        vx = -vx * 0.72f
        bounced = true
        squash = 1f
    }
    if (y > bounds || y < -bounds) {
        y = y.coerceIn(-bounds, bounds)
        vy = -vy * 0.72f
        bounced = true
        squash = 1f
    }
    val facing = if (abs(vx) > 0.05f) sign(vx) else state.facing
    val flipping = facing != state.facing || bounced
    val flip = if (flipping) 0f else (state.flip + dt * 2.2f).coerceAtMost(1f)
    return RobotMotionState(
        x = x, y = y, vx = vx, vy = vy,
        facing = facing, flip = flip, squash = squash,
        bounced = bounced, waypointIndex = waypointIndex,
    )
}

/** Expression for a motion snapshot: a wall bounce reads as surprised. Pure. */
fun robotExpressionFor(mode: RobotMode, motion: RobotMotionState): RobotExpression =
    if (motion.bounced && mode != RobotMode.FLEE) RobotExpression.SURPRISED
    else RobotExpression.forMode(mode)


/** JSON payload pushed to the scene via `NajeRobot.setState(...)`. Pure. */
fun robotStateJson(
    mode: RobotMode,
    variant: AssistantVariant,
    reducedMotion: Boolean,
    motionScale: Float = 1f,
    typingState: RobotTypingState = RobotTypingState.IDLE,
    flightHost: Boolean = false,
    reactSeq: Int = 0,
    react: RobotTapReaction = RobotTapReaction.FLEE,
    celebrateSeq: Int = 0,
    expressionKey: String = "",
): String {
    val scale = motionScale.coerceIn(0f, 2f)
    return "{" +
        "\"mode\":\"" + mode.id + "\"," +
        "\"expression\":\"" + RobotExpression.forMode(mode).id + "\"," +
        "\"typing\":\"" + typingState.id + "\"," +
        "\"variant\":\"" + robotGlbVariantName(variant.id) + "\"," +
        "\"body\":\"" + variant.body.hex + "\"," +
        "\"accent\":\"" + variant.accent.hex + "\"," +
        "\"outOfShip\":" + mode.outOfShip + "," +
        "\"reducedMotion\":" + reducedMotion + "," +
        "\"motionScale\":" + scale + "," +
        "\"flightHost\":" + flightHost + "," +
        "\"reactSeq\":" + reactSeq + "," +
        "\"react\":\"" + react.id + "\"," +
        "\"celebrateSeq\":" + celebrateSeq + "," +
        // Server-chosen expression (one of the 50 baked names); empty keeps the
        // scene's own mood system in charge.
        "\"exprKey\":\"" + expressionKey.replace("\"", "") + "\"" +
        "}"
}

/** Asset path of the bundled real 3D model (same file as the website). */
const val ROBOT_MODEL_ASSET = "models/musaidak-robot.glb"
/** Robot runtime: three r170 + GLTFLoader + meshopt decoder + KHR_materials_variants, offline. */
const val ROBOT_THREE_ASSET = "stage/robot-three.min.js"
/** Robot scene / choreography script, offline. */
const val ROBOT_SCENE_ASSET = "stage/robot-scene.js"
/** Origin used by the robot pages; every request under it is answered from assets. */
const val ROBOT_PAGE_ORIGIN = "https://robot.invalid/"
const val ROBOT_MODEL_URL = "https://robot.invalid/models/musaidak-robot.glb"

/** Scene role: dock (header ship), flight (chat overlay), solo (creation/settings preview). */
enum class RobotSceneRole(val id: String) { DOCK("dock"), FLIGHT("flight"), SOLO("solo") }

/**
 * Which bundled asset answers a robot-page request. Only the model is ever
 * fetched by the page (scripts are inlined); everything else is refused. Pure.
 */
fun robotAssetForRequest(host: String?, path: String?): String? =
    if (host == "robot.invalid" && path == "/models/musaidak-robot.glb") ROBOT_MODEL_ASSET else null

private fun escapeScript(js: String): String = js.replace("</script", "<\\/script", ignoreCase = true)

/** Host page: offline three runtime + robot scene. Pure. */
internal fun buildAssistantRobotPage(
    threeJs: String,
    initialStateJson: String,
    modelAvailable: Boolean,
    sceneJs: String = "",
    role: RobotSceneRole = RobotSceneRole.SOLO,
    initialLayoutJson: String? = null,
): String {
    val modelUrl = if (modelAvailable) "\"$ROBOT_MODEL_URL\"" else "null"
    return "<!doctype html><html><head><meta charset=\"utf-8\">" +
        "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,user-scalable=no\">" +
        "<style>html,body{margin:0;padding:0;background:transparent;overflow:hidden;height:100%;width:100%}" +
        "canvas{display:block;width:100%;height:100%;touch-action:none}</style></head><body>" +
        "<script>" + escapeScript(threeJs) + "</script>" +
        "<script>window.__NAJE_ROBOT_ROLE=\"" + role.id + "\";" +
        "window.__NAJE_ROBOT_STATE=" + initialStateJson + ";" +
        "window.__NAJE_ROBOT_LAYOUT=" + (initialLayoutJson ?: "null") + ";" +
        "window.__NAJE_ROBOT_MODEL_URL=" + modelUrl + ";</script>" +
        "<script>" + escapeScript(sceneJs) + "</script>" +
        "</body></html>"
}

// ── Android host ─────────────────────────────────────────────────────────────

private object AssistantRobotAssets {
    @Volatile private var threeJs: String? = null
    @Volatile private var sceneJs: String? = null
    @Volatile private var loaded = false
    @Volatile private var modelAvailable: Boolean? = null

    private fun load(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (!loaded) {
                threeJs = runCatching {
                    context.assets.open(ROBOT_THREE_ASSET).bufferedReader().use { it.readText() }
                }.getOrNull()
                sceneJs = runCatching {
                    context.assets.open(ROBOT_SCENE_ASSET).bufferedReader().use { it.readText() }
                }.getOrNull()
                loaded = true
            }
        }
    }

    fun three(context: Context): String? { load(context); return threeJs }
    fun scene(context: Context): String? { load(context); return sceneJs }

    fun hasModel(context: Context): Boolean {
        modelAvailable?.let { return it }
        val found = runCatching {
            context.assets.open(ROBOT_MODEL_ASSET).use { s ->
                val head = ByteArray(4)
                val n = s.read(head)
                n == 4 && head[0] == 'g'.code.toByte() && head[1] == 'l'.code.toByte() &&
                    head[2] == 'T'.code.toByte() && head[3] == 'F'.code.toByte()
            }
        }.getOrDefault(false)
        modelAvailable = found
        return found
    }
}

/** System animator duration scale (1 = normal, 0 = animations off). */
private fun animatorDurationScale(context: Context): Float = runCatching {
    android.provider.Settings.Global.getFloat(
        context.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    )
}.getOrDefault(1f)

/** Serves the bundled GLB from assets; refuses every other request (offline only). */
internal fun robotAssetResponse(context: Context, request: WebResourceRequest?): WebResourceResponse {
    val url = request?.url
    val asset = robotAssetForRequest(url?.host, url?.path)
    if (asset != null) {
        val bytes = runCatching { context.assets.open(asset).use { it.readBytes() } }.getOrNull()
        if (bytes != null) {
            return WebResourceResponse(
                "model/gltf-binary",
                null,
                200,
                "OK",
                mapOf(
                    "Access-Control-Allow-Origin" to "*",
                    "Cache-Control" to "no-store",
                    "Content-Length" to bytes.size.toString(),
                ),
                ByteArrayInputStream(bytes),
            )
        }
    }
    return WebResourceResponse(
        "text/plain",
        "utf-8",
        404,
        "Not Found",
        mapOf("Access-Control-Allow-Origin" to "*"),
        ByteArrayInputStream(ByteArray(0)),
    )
}

private class AssistantRobotBridge(
    private val onTap: (String) -> Unit,
    private val onError: () -> Unit,
    private val onReady: () -> Unit = {},
    private val onFlightVisible: (Boolean) -> Unit = {},
    private val onPose: (Float, Float, Float, Boolean) -> Unit = { _, _, _, _ -> },
) {
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onTap(kind: String) {
        main.post { onTap(kind) }
    }

    @JavascriptInterface
    fun onReady(kind: String) {
        // "model" | "procedural" — both render the robot; hide the static mark.
        main.post { onReady() }
    }

    @JavascriptInterface
    fun onError(message: String) {
        main.post { onError() }
    }

    @JavascriptInterface
    fun onFlightVisible(visible: Boolean) {
        main.post { onFlightVisible(visible) }
    }

    /** Flight pose in CSS px (≈ dp) relative to the overlay viewport. */
    @JavascriptInterface
    fun onPose(x: Float, y: Float, r: Float, visible: Boolean) {
        main.post { onPose(x, y, r, visible) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureRobotWebView(view: WebView) {
    view.settings.javaScriptEnabled = true
    view.settings.domStorageEnabled = false
    @Suppress("DEPRECATION") view.settings.databaseEnabled = false
    view.settings.allowFileAccess = false
    view.settings.allowContentAccess = false
    view.settings.javaScriptCanOpenWindowsAutomatically = false
    view.settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
    @Suppress("DEPRECATION") view.settings.allowUniversalAccessFromFileURLs = false
    view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
    view.isVerticalScrollBarEnabled = false
    view.isHorizontalScrollBarEnabled = false
}

private fun robotWebViewClient(
    context: Context,
    onGone: () -> Unit,
): WebViewClient = object : WebViewClient() {
    private var gone = false

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true

    // Never intercept the main frame: the page itself is supplied by
    // loadDataWithBaseURL, and answering it with the asset 404 killed the
    // WebView (onReceivedHttpError -> fail -> static N) before the 3D
    // scene could ever run. Only subresources (the GLB) are served here.
    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? =
        if (request?.isForMainFrame == true) null else robotAssetResponse(context, request)

    // A failed main frame must never paint the browser's own error page
    // («صفحة الويب غير متاحة» / ERR_HTTP_RESPONSE_CODE_FAILURE) over the
    // chat: hide the WebView immediately and hand over to the clean
    // static fallback. Subresource misses do not kill the robot.
    private fun fail(view: WebView?) {
        if (gone) return
        gone = true
        view?.stopLoading()
        view?.visibility = android.view.View.GONE
        onGone()
    }

    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
        if (request?.isForMainFrame == true) fail(view)
    }

    override fun onReceivedHttpError(
        view: WebView?,
        request: WebResourceRequest?,
        errorResponse: WebResourceResponse?,
    ) {
        if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 400) fail(view)
    }

    override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
        (view.parent as? android.view.ViewGroup)?.removeView(view)
        view.destroy()
        onGone()
        return true
    }
}

/** Pauses/resumes the scene with the lifecycle (no RAF while backgrounded). */
@Composable
private fun BindRobotLifecycle(webView: WebView?) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, webView) {
        val view = webView
        if (view == null) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> {
                        view.evaluateJavascript("try{window.NajeRobot&&NajeRobot.pause()}catch(e){}", null)
                        view.onPause()
                    }
                    Lifecycle.Event.ON_RESUME -> {
                        view.onResume()
                        view.evaluateJavascript("try{window.NajeRobot&&NajeRobot.resume()}catch(e){}", null)
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
    }
}

private fun pushState(view: WebView, payload: String) {
    view.evaluateJavascript(
        "try{window.NajeRobot&&NajeRobot.setState(JSON.parse(" + JSONObject.quote(payload) + "))}catch(e){}",
        null,
    )
}

private fun pushLayout(view: WebView, layout: String) {
    view.evaluateJavascript(
        "try{window.NajeRobot&&NajeRobot.setLayout(JSON.parse(" + JSONObject.quote(layout) + "))}catch(e){}",
        null,
    )
}

/**
 * Shared choreography state between the header dock robot and the chat flight
 * overlay. Provided by BotChat through [LocalAssistantRobotStage].
 */
@Stable
class AssistantRobotStage {
    /** Spaceship robot bounds in window px. */
    var dockBounds by mutableStateOf<Rect?>(null)
    /** Composer box bounds in window px. */
    var composerBounds by mutableStateOf<Rect?>(null)
    /** Overlay bounds in window px. */
    var overlayBounds by mutableStateOf<Rect?>(null)
    /** True while the flight overlay is composed and running. */
    var flightHost by mutableStateOf(false)
    /** Tap reaction relay (dock ↔ flight). */
    var reactSeq by mutableIntStateOf(0)
    var react by mutableStateOf(RobotTapReaction.FLEE)
    var tapBurst by mutableIntStateOf(0)
    var lastTapMs by mutableLongStateOf(0L)
    /** True during the celebration window after work / a reply finishes. */
    var celebrating by mutableStateOf(false)
    /** Server-chosen expression for the current turn (one of the 50 names). */
    var expression by mutableStateOf("")

    fun onTap(kind: String) {
        val now = System.currentTimeMillis()
        tapBurst = robotTapBurstCount(tapBurst, lastTapMs, now)
        lastTapMs = now
        react = robotReactionForTap(kind, tapBurst)
        reactSeq += 1
    }
}

val LocalAssistantRobotStage = staticCompositionLocalOf<AssistantRobotStage?> { null }

/**
 * Layout JSON for the flight overlay, in CSS px (dp). Pure.
 * [flightUnit] = CSS px per model unit so the flying body is ~44dp wide (compact,
 * slightly under the 50dp header dock; owner: same size or slightly smaller while moving).
 */
fun robotFlightLayoutJson(
    dockCxPx: Float,
    dockCyPx: Float,
    dockWidthPx: Float,
    composerLeftPx: Float,
    composerTopPx: Float,
    composerWidthPx: Float,
    overlayLeftPx: Float,
    overlayTopPx: Float,
    overlayWidthPx: Float,
    overlayHeightPx: Float,
    density: Float,
    rtl: Boolean,
    headerBottomPx: Float,
): String {
    val d = if (density > 0f) density else 1f
    fun f(v: Float): String = String.format(java.util.Locale.US, "%.1f", v / d)
    val dockX = dockCxPx - overlayLeftPx
    val dockY = dockCyPx - overlayTopPx
    val compTop = composerTopPx - overlayTopPx
    val top = (headerBottomPx - overlayTopPx).coerceAtLeast(0f)
    // px per model unit: core is ~1.77 units wide → ~52dp body.
    val unit = 44f / 1.77f
    val dockUnit = (dockWidthPx / d) / 1.77f
    return "{" +
        "\"dock\":{\"x\":" + f(dockX) + ",\"y\":" + f(dockY) + ",\"s\":" + String.format(java.util.Locale.US, "%.2f", dockUnit * 0.9f) + "}," +
        "\"area\":{\"left\":8.0,\"top\":" + f(top) + ",\"right\":" + f(overlayWidthPx - 8f * d) + ",\"bottom\":" + f(compTop - 4f * d) + "}," +
        "\"composer\":{\"left\":" + f(composerLeftPx - overlayLeftPx) + ",\"width\":" + f(composerWidthPx) + "}," +
        "\"flightUnit\":" + String.format(java.util.Locale.US, "%.2f", unit) + "," +
        "\"rtl\":" + rtl +
        "}"
}

/**
 * The assistant robot at [size] (clamped to 44–56dp; the header dock uses a compact 50dp).
 *
 * [working] = any background work / reply is active (robot stays out of the ship);
 * [typing] = composer has text. [typingState] carries the real keystroke state
 * ('typing' while keys land, 'paused' ~800 ms after the last one, 'idle' when empty);
 * when null it is derived from [typing]. Falls back to [BotMark] only when the 3D
 * host cannot run. [onTap] fires after the playful reaction starts.
 *
 * Inside a chat that provides [LocalAssistantRobotStage] this is the dock robot in
 * the header spaceship; otherwise it is a standalone preview (creation / settings).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AssistantRobot(
    variant: AssistantVariant,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    working: Boolean = false,
    typing: Boolean = false,
    fallbackKind: Int = 0,
    fallbackColor: String = variant.accent.hex,
    fallbackSpec: String = "",
    onTap: (() -> Unit)? = null,
    typingState: RobotTypingState? = null,
    celebrating: Boolean = false,
    /** Server-chosen expression name (one of the 50); empty = the scene's own mood. */
    expression: String = "",
) {
    val context = LocalContext.current
    val inspection = LocalInspectionMode.current
    val reduced = reducedMotion() || animatorDurationScale(context) == 0f
    // Dock/header callers pass 44-56dp; the creation screen's big logo is a
    // solo preview and may go large (the scene camera frames any square).
    val clampedSize = size.coerceIn(44.dp, 240.dp)
    val description = Loc.pick("روبوت مساعدك", "My assistant robot")
    val stage = LocalAssistantRobotStage.current
    val role = if (stage != null) RobotSceneRole.DOCK else RobotSceneRole.SOLO

    var lastActive by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var webFailed by remember { mutableStateOf(false) }
    var webReady by remember { mutableStateOf(false) }
    var localReactSeq by remember { mutableIntStateOf(0) }
    var localReact by remember { mutableStateOf(RobotTapReaction.FLEE) }
    var localBurst by remember { mutableIntStateOf(0) }
    var localLastTap by remember { mutableLongStateOf(0L) }
    val tapCallback by rememberUpdatedState(onTap)

    LaunchedEffect(working, typing) {
        if (working || typing) lastActive = System.currentTimeMillis()
    }
    // Heartbeat drives idle→sleepy and lets time-based transitions settle.
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val effectiveTyping = typingState ?: if (typing) RobotTypingState.PAUSED else RobotTypingState.IDLE
    val mode = resolveRobotMode(
        RobotInputs(
            working = working,
            typing = typing,
            lastActiveMs = lastActive,
            reducedMotion = reduced,
            foreground = MotionClock.foreground,
            typingState = effectiveTyping,
            celebrating = celebrating || stage?.celebrating == true,
        ),
        nowMs,
    )
    val motionScale = remember(context) { animatorDurationScale(context) }
    val flightHost = stage?.flightHost == true
    val payload = robotStateJson(
        mode, variant, reduced, motionScale,
        typingState = effectiveTyping,
        flightHost = flightHost,
        reactSeq = if (stage != null) stage.reactSeq else localReactSeq,
        react = if (stage != null) stage.react else localReact,
        expressionKey = stage?.expression?.ifBlank { expression } ?: expression,
    )

    fun handleTap(kind: String) {
        val now = System.currentTimeMillis()
        lastActive = now
        nowMs = now
        if (stage != null) {
            stage.onTap(kind)
        } else {
            localBurst = robotTapBurstCount(localBurst, localLastTap, now)
            localLastTap = now
            localReact = robotReactionForTap(kind, localBurst)
            localReactSeq += 1
        }
        tapCallback?.invoke()
    }

    // Asset reads (755KB JS) off the main thread; the static face covers
    // the slot until the scene's first real frame.
    var threeJs by remember { mutableStateOf<String?>(null) }
    var sceneJs by remember { mutableStateOf<String?>(null) }
    var modelAvailable by remember { mutableStateOf(false) }
    var assetsLoaded by remember { mutableStateOf(inspection) }
    LaunchedEffect(context) {
        if (!inspection) {
            val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                Triple(
                    AssistantRobotAssets.three(context),
                    AssistantRobotAssets.scene(context),
                    AssistantRobotAssets.hasModel(context),
                )
            }
            threeJs = loaded.first; sceneJs = loaded.second; modelAvailable = loaded.third
            assetsLoaded = true
        }
    }
    // Explicit failure deadline: if no first frame in 10s, keep the face.
    LaunchedEffect(assetsLoaded) {
        if (assetsLoaded && !inspection) {
            delay(10_000L)
            if (!webReady) webFailed = true
        }
    }
    val dockModifier = if (stage != null) {
        modifier.onGloballyPositioned { stage.dockBounds = it.boundsInWindow() }
    } else {
        modifier
    }

    Box(
        dockModifier
            .size(clampedSize)
            .semantics {
                contentDescription = description
                onClick(Loc.pick("العب مع الروبوت", "Play with the robot")) {
                    handleTap("single")
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (inspection || webFailed || (assetsLoaded && (threeJs == null || sceneJs == null))) {
            // Static face rendered from the same model — never a blank
            // slot and never the bare N where the assistant should be.
            AssistantRobotFace(variant = variant, size = clampedSize)
        } else if (!assetsLoaded) {
            AssistantRobotFace(variant = variant, size = clampedSize)
        } else {
            var webView by remember { mutableStateOf<WebView?>(null) }
            var lastPayload by remember { mutableStateOf<String?>(null) }
            val initialPayload = remember { payload }
            BindRobotLifecycle(webView)
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        configureRobotWebView(this)
                        contentDescription = description
                        addJavascriptInterface(
                            AssistantRobotBridge(
                                onTap = { kind -> handleTap(kind) },
                                onError = { webFailed = true },
                                onReady = { webReady = true },
                            ),
                            "NajeRobotBridge",
                        )
                        webViewClient = robotWebViewClient(ctx) { webFailed = true }
                        loadDataWithBaseURL(
                            ROBOT_PAGE_ORIGIN,
                            buildAssistantRobotPage(threeJs!!, initialPayload, modelAvailable, sceneJs!!, role),
                            "text/html",
                            "utf-8",
                            null,
                        )
                        webView = this
                    }
                },
                update = { view ->
                    if (lastPayload != payload) {
                        lastPayload = payload
                        pushState(view, payload)
                    }
                },
                onRelease = { view ->
                    view.evaluateJavascript("try{window.NajeRobot&&NajeRobot.pause()}catch(e){}", null)
                    view.stopLoading()
                    view.removeJavascriptInterface("NajeRobotBridge")
                    view.destroy()
                    if (webView === view) webView = null
                },
                modifier = Modifier.size(clampedSize),
            )
            // Static face ABOVE the WebView until the scene confirms its
            // first rendered frame (onReady 'frame'), so an unpainted
            // WebView surface can never cover it with a blank box.
            if (!webReady) {
                AssistantRobotFace(variant = variant, size = clampedSize)
            }
        }
    }
}

/** Full-screen overlay WebView that only consumes touches landing on the flying robot. */
@SuppressLint("ViewConstructor")
private class RobotFlightWebView(context: Context) : WebView(context) {
    /** Robot hit circle in view px: x, y, radius; radius <= 0 means not shown. */
    var hitX = 0f
    var hitY = 0f
    var hitR = 0f
    private var tracking = false

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val dx = ev.x - hitX
                val dy = ev.y - hitY
                tracking = hitR > 0f && dx * dx + dy * dy <= hitR * hitR
                if (!tracking) return false
            }
            else -> if (!tracking) return false
        }
        val handled = super.dispatchTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) tracking = false
        return handled
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Deliver taps to the page as pointer events; never scroll.
        return super.onTouchEvent(event)
    }
}

/**
 * Transparent chat overlay that flies the real GLB Core out of the header
 * spaceship: to the composer while typing (scan left ↔ right), facing the user
 * when typing pauses, roaming while work / a reply runs, and back into the ship
 * when idle. Touches outside the robot pass straight through to the chat.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AssistantRobotFlightOverlay(
    stage: AssistantRobotStage,
    variant: AssistantVariant,
    working: Boolean,
    typingState: RobotTypingState,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val inspection = LocalInspectionMode.current
    if (inspection) return
    val reduced = reducedMotion() || animatorDurationScale(context) == 0f
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = androidx.compose.ui.platform.LocalDensity.current.density

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var celebrateUntil by remember { mutableLongStateOf(0L) }
    var wasBusy by remember { mutableStateOf(working) }
    var webFailed by remember { mutableStateOf(false) }
    LaunchedEffect(working) {
        if (wasBusy && !working) celebrateUntil = System.currentTimeMillis() + ROBOT_CELEBRATE_MS
        wasBusy = working
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(150L)
            nowMs = System.currentTimeMillis()
        }
    }
    val celebrating = nowMs < celebrateUntil
    LaunchedEffect(celebrating) { stage.celebrating = celebrating }
    DisposableEffect(Unit) { onDispose { stage.celebrating = false } }
    val mode = resolveRobotMode(
        RobotInputs(
            working = working,
            reducedMotion = reduced,
            foreground = MotionClock.foreground,
            typingState = typingState,
            celebrating = celebrating,
            lastActiveMs = nowMs,
        ),
        nowMs,
    )
    val motionScale = remember(context) { animatorDurationScale(context) }
    val payload = robotStateJson(
        mode, variant, reduced, motionScale,
        typingState = typingState,
        flightHost = true,
        reactSeq = stage.reactSeq,
        react = stage.react,
    )

    val dock = stage.dockBounds
    val overlay = stage.overlayBounds
    val composer = stage.composerBounds
    val layout = if (dock != null && overlay != null) {
        robotFlightLayoutJson(
            dockCxPx = dock.center.x,
            dockCyPx = dock.center.y,
            dockWidthPx = dock.width,
            composerLeftPx = composer?.left ?: (overlay.left + 12f * density),
            composerTopPx = composer?.top ?: (overlay.bottom - 72f * density),
            composerWidthPx = composer?.width ?: (overlay.width - 24f * density),
            overlayLeftPx = overlay.left,
            overlayTopPx = overlay.top,
            overlayWidthPx = overlay.width,
            overlayHeightPx = overlay.height,
            density = density,
            rtl = rtl,
            headerBottomPx = dock.bottom + 8f * density,
        )
    } else null

    val threeJs = remember(context) { AssistantRobotAssets.three(context) }
    val sceneJs = remember(context) { AssistantRobotAssets.scene(context) }
    val modelAvailable = remember(context) { AssistantRobotAssets.hasModel(context) }

    DisposableEffect(Unit) {
        stage.flightHost = threeJs != null && sceneJs != null
        onDispose { stage.flightHost = false }
    }
    LaunchedEffect(webFailed) { if (webFailed) stage.flightHost = false }

    if (threeJs == null || sceneJs == null || webFailed) return

    var webView by remember { mutableStateOf<RobotFlightWebView?>(null) }
    var lastPayload by remember { mutableStateOf<String?>(null) }
    var lastLayout by remember { mutableStateOf<String?>(null) }
    val initialPayload = remember { payload }
    val initialLayout = remember { layout }
    BindRobotLifecycle(webView)

    AndroidView(
        factory = { ctx ->
            RobotFlightWebView(ctx).apply {
                configureRobotWebView(this)
                importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                val self = this
                addJavascriptInterface(
                    AssistantRobotBridge(
                        onTap = { kind -> stage.onTap(kind) },
                        onError = { webFailed = true },
                        onPose = { x, y, r, visible ->
                            val px = density
                            self.hitX = x * px
                            self.hitY = y * px
                            self.hitR = if (visible) r * px else 0f
                        },
                    ),
                    "NajeRobotBridge",
                )
                webViewClient = robotWebViewClient(ctx) { webFailed = true }
                loadDataWithBaseURL(
                    ROBOT_PAGE_ORIGIN,
                    buildAssistantRobotPage(
                        threeJs, initialPayload, modelAvailable, sceneJs, RobotSceneRole.FLIGHT, initialLayout,
                    ),
                    "text/html",
                    "utf-8",
                    null,
                )
                webView = this
            }
        },
        update = { view ->
            if (lastPayload != payload) {
                lastPayload = payload
                pushState(view, payload)
            }
            if (layout != null && lastLayout != layout) {
                lastLayout = layout
                pushLayout(view, layout)
            }
        },
        onRelease = { view ->
            view.evaluateJavascript("try{window.NajeRobot&&NajeRobot.pause()}catch(e){}", null)
            view.stopLoading()
            view.removeJavascriptInterface("NajeRobotBridge")
            view.destroy()
            if (webView === view) webView = null
        },
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { stage.overlayBounds = it.boundsInWindow() },
    )
}
