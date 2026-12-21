package com.qelva.naje

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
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
 * D2 — the 3D «مساعدك» robot on Android.
 *
 * Host: a transparent, lazy WebView (created only while composed/visible,
 * paused with the lifecycle, destroyed on release) running the bundled
 * three-naje.min.js from assets/stage — the same runtime the stage uses.
 *
 * Model: if assets/models/musaidak-robot.glb is bundled AND the three bundle
 * exposes a GLTF loader, the scene loads it (served through
 * shouldInterceptRequest, never the network) and selects the variant by id.
 * The current three-naje bundle ships core + OrbitControls + RoomEnvironment
 * only (no GLTF loader / materials-variants extension) and the .glb binary is
 * not in this repo copy, so today the scene renders a procedural robot tinted
 * by the chosen variant — same state machine, same bridge. Bundling the .glb
 * later only needs the loader added to the bundle; no Kotlin change.
 * If the WebView/three asset is unavailable or motion is reduced, the current
 * 2D BotMark is shown instead, so the header never breaks.
 *
 * Touch: the WebView is exactly robot-sized (48–56dp); it never overlays the
 * chat, so scrolling/taps elsewhere are untouched. Accessibility gets a
 * labelled click action that triggers the same playful flee as a tap.
 */

// ── Pure state logic (unit-tested, no Android) ──────────────────────────────

/** What the robot is doing. [id] is the wire value sent to the JS scene. */
enum class RobotMode(val id: String) {
    IDLE("idle"),           // docked in the spaceship, gentle bob
    ROAMING("roaming"),     // out, drifting between waypoints
    WORKING("working"),     // out of the ship while any background work runs
    TYPING_PEEK("typing"),  // floated down, peeking at the composer
    FLEE("flee"),           // startled dart away after a tap
    SLEEPY("sleepy");       // docked, eyes nearly closed after long idle

    /** True while the robot should be out of its spaceship/cradle. */
    val outOfShip: Boolean get() = this == ROAMING || this == WORKING || this == TYPING_PEEK || this == FLEE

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
            RobotMode.FLEE -> STARTLED
            RobotMode.SLEEPY -> SLEEPY
        }
    }
}

const val ROBOT_FLEE_MS = 900L
const val ROBOT_ROAM_AFTER_MS = 6_000L
const val ROBOT_SLEEPY_AFTER_MS = 45_000L

/**
 * Inputs the host screen knows about. [working] must be true while ANY
 * background work is active (assistant tasks, build jobs, background tasks,
 * background sub-agents) so the robot stays out of the ship.
 */
data class RobotInputs(
    val working: Boolean = false,
    val typing: Boolean = false,
    val touchedAtMs: Long = 0L,
    val lastActiveMs: Long = 0L,
    val reducedMotion: Boolean = false,
    val foreground: Boolean = true,
)

/**
 * Mode resolution, highest priority first:
 * flee (just tapped) → typing peek → working (out of ship) → sleepy →
 * roaming → idle. Reduced motion / background collapses playful modes to a
 * calm docked/working pose; work still keeps the robot out of the ship.
 */
fun resolveRobotMode(inputs: RobotInputs, nowMs: Long): RobotMode {
    if (!inputs.foreground) return if (inputs.working) RobotMode.WORKING else RobotMode.IDLE
    if (inputs.touchedAtMs > 0L && nowMs - inputs.touchedAtMs in 0 until ROBOT_FLEE_MS && !inputs.reducedMotion) {
        return RobotMode.FLEE
    }
    if (inputs.typing) return RobotMode.TYPING_PEEK
    if (inputs.working) return RobotMode.WORKING
    if (inputs.reducedMotion) return RobotMode.IDLE
    val idleFor = if (inputs.lastActiveMs > 0L) nowMs - inputs.lastActiveMs else 0L
    if (idleFor >= ROBOT_SLEEPY_AFTER_MS) return RobotMode.SLEEPY
    if (idleFor >= ROBOT_ROAM_AFTER_MS) return RobotMode.ROAMING
    return RobotMode.IDLE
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
): String {
    val scale = motionScale.coerceIn(0f, 2f)
    return "{" +
        "\"mode\":\"${mode.id}\"," +
        "\"expression\":\"${RobotExpression.forMode(mode).id}\"," +
        "\"variant\":\"${variant.id}\"," +
        "\"body\":\"${variant.body.hex}\"," +
        "\"accent\":\"${variant.accent.hex}\"," +
        "\"outOfShip\":${mode.outOfShip}," +
        "\"reducedMotion\":$reducedMotion," +
        "\"motionScale\":$scale" +
        "}"
}

/** Asset path of the bundled model, when the binary is added to the repo. */
const val ROBOT_MODEL_ASSET = "models/musaidak-robot.glb"
const val ROBOT_THREE_ASSET = "stage/three-naje.min.js"

/** Host page: three runtime + procedural scene + optional GLB load. Pure. */
internal fun buildAssistantRobotPage(
    threeJs: String,
    initialStateJson: String,
    modelAvailable: Boolean,
): String {
    val safeThree = threeJs.replace("</script", "<\\/script", ignoreCase = true)
    val modelUrl = if (modelAvailable) "\"https://robot.invalid/models/musaidak-robot.glb\"" else "null"
    return "<!doctype html><html><head><meta charset=\"utf-8\">" +
        "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,user-scalable=no\">" +
        "<style>html,body{margin:0;padding:0;background:transparent;overflow:hidden;height:100%}" +
        "canvas{display:block;width:100%;height:100%;touch-action:none}</style></head><body>" +
        "<script>" + safeThree + "</script>" +
        "<script>(function(){" +
        "var state=" + initialStateJson + ";" +
        "var modelUrl=" + modelUrl + ";" +
        "var bridge=window.NajeRobotBridge||null;" +
        "function report(kind){try{if(bridge&&bridge.onReady)bridge.onReady(kind)}catch(e){}}" +
        "function fail(msg){try{if(bridge&&bridge.onError)bridge.onError(String(msg||'scene'))}catch(e){}}" +
        "if(!window.THREE){fail('three-missing');return}" +
        "var renderer;try{renderer=new THREE.WebGLRenderer({alpha:true,antialias:true,powerPreference:'low-power'})}catch(e){fail(e);return}" +
        "renderer.setClearColor(0x000000,0);" +
        "var dpr=Math.min(window.devicePixelRatio||1,2);" +
        "function size(){var w=window.innerWidth||56,h=window.innerHeight||56;renderer.setSize(w*dpr,h*dpr,false);renderer.domElement.style.width=w+'px';renderer.domElement.style.height=h+'px'}" +
        "size();addEventListener('resize',size);" +
        "document.body.appendChild(renderer.domElement);" +
        "var scene=new THREE.Scene();" +
        "scene.add(new THREE.HemisphereLight(0xfff9f0,0xc8c4be,2.2));" +
        "var dir=new THREE.DirectionalLight(0xffffff,1.35);dir.position.set(1.8,3.2,3.5);scene.add(dir);" +
        "var camera=new THREE.PerspectiveCamera(33,1,0.05,40);camera.position.set(0,0.11,4.1);camera.lookAt(0,0,0);" +
        // Procedural robot (variant-tinted); replaced by the GLB when loadable.
        "var robot=new THREE.Group();scene.add(robot);" +
        "var bodyMat=new THREE.MeshStandardMaterial({color:state.body,roughness:0.35,metalness:0.08});" +
        "var accentMat=new THREE.MeshStandardMaterial({color:state.accent,roughness:0.3,metalness:0.15,emissive:state.accent,emissiveIntensity:0.25});" +
        "var faceMat=new THREE.MeshStandardMaterial({color:0x101014,roughness:0.25,metalness:0.1});" +
        "var bodyGeo=THREE.CapsuleGeometry?new THREE.CapsuleGeometry(0.62,0.55,6,20):new THREE.SphereGeometry(0.72,28,22);" +
        "var body=new THREE.Mesh(bodyGeo,bodyMat);robot.add(body);" +
        "var face=new THREE.Mesh(new THREE.SphereGeometry(0.5,24,18),faceMat);" +
        "face.scale.set(1.02,0.78,0.55);face.position.set(0,0.18,0.42);robot.add(face);" +
        "function eye(x){var e=new THREE.Mesh(new THREE.SphereGeometry(0.085,16,12),accentMat);e.position.set(x,0.22,0.86);robot.add(e);return e}" +
        "var eyeL=eye(-0.2),eyeR=eye(0.2);" +
        "function ear(x){var e=new THREE.Mesh(new THREE.SphereGeometry(0.14,16,12),accentMat);e.position.set(x,0.28,0);robot.add(e);return e}" +
        "ear(-0.68);ear(0.68);" +
        "var antenna=new THREE.Mesh(new THREE.SphereGeometry(0.11,16,12),accentMat);antenna.position.set(0,1.02,0);robot.add(antenna);" +
        "var ring=new THREE.Mesh(new THREE.TorusGeometry(0.86,0.045,10,40),accentMat);" +
        "ring.rotation.x=Math.PI/2.35;robot.add(ring);" +
        // Spaceship cradle the robot docks into / flies out of.
        "var cradle=new THREE.Mesh(new THREE.TorusGeometry(0.78,0.09,10,36,Math.PI)," +
        "new THREE.MeshStandardMaterial({color:0x8e8e93,roughness:0.45,metalness:0.35}));" +
        "cradle.rotation.z=Math.PI;cradle.position.y=-0.72;scene.add(cradle);" +
        "var modelGroup=null;" +
        "if(modelUrl&&THREE.GLTFLoader){try{new THREE.GLTFLoader().load(modelUrl,function(gltf){" +
        "modelGroup=gltf.scene;scene.add(modelGroup);robot.visible=false;" +
        "try{if(gltf.functions&&gltf.functions.selectVariant)gltf.functions.selectVariant(gltf.scene,state.variant)}catch(e){}" +
        "report('model')},undefined,function(){report('procedural')})}catch(e){report('procedural')}}" +
        "else{report('procedural')}" +
        // Motion: waypoints/flip/squash mirror the Kotlin state concepts.
        "var waypoints=[[0,0],[0.55,-0.35],[-0.5,-0.55],[-0.6,0.25],[0.45,0.45],[0,-0.65]];" +
        "var wp=0,pos={x:0,y:0},vel={x:0,y:0},squash=0,flipT=1,facing=1,fleeUntil=0,paused=false,raf=0,last=0;" +
        "function target(now){if(state.mode==='flee'||now<fleeUntil){var best=waypoints[0],bd=-1;" +
        "for(var i=0;i<waypoints.length;i++){var dx=waypoints[i][0]-pos.x,dy=waypoints[i][1]-pos.y,d=dx*dx+dy*dy;if(d>bd){bd=d;best=waypoints[i]}}return best}" +
        "if(state.mode==='roaming'||state.mode==='working')return waypoints[wp%waypoints.length];" +
        "if(state.mode==='typing')return[0,-0.55];return[0,0]}" +
        "function frame(now){" +
        "var dt=Math.min(0.1,last?(now-last)/1000:0.016);last=now;" +
        "var speed=(state.mode==='flee'||now<fleeUntil)?2.4:0.9;" +
        "speed*=Math.max(0.1,state.motionScale||1);" +
        "var t=target(now),dx=t[0]-pos.x,dy=t[1]-pos.y,dist=Math.sqrt(dx*dx+dy*dy);" +
        "if(dist<0.05){wp++;vel.x*=0.4;vel.y*=0.4}else{var b=Math.min(1,dt*3);" +
        "vel.x+=(dx/dist*speed-vel.x)*b;vel.y+=(dy/dist*speed-vel.y)*b}" +
        "pos.x+=vel.x*dt;pos.y+=vel.y*dt;" +
        "if(pos.x>0.8||pos.x<-0.8){pos.x=Math.max(-0.8,Math.min(0.8,pos.x));vel.x*=-0.72;squash=1;flipT=0}" +
        "if(pos.y>0.8||pos.y<-0.8){pos.y=Math.max(-0.8,Math.min(0.8,pos.y));vel.y*=-0.72;squash=1;flipT=0}" +
        "if(Math.abs(vel.x)>0.05){var f=vel.x>0?1:-1;if(f!==facing){facing=f;flipT=0}}" +
        "flipT=Math.min(1,flipT+dt*2.2);squash=Math.max(0,squash-dt*4);" +
        "var bob=state.reducedMotion?0:Math.sin(now/620)*0.045;" +
        "var lift=state.outOfShip?0.34:-0.08;" +
        "var g=modelGroup||robot;" +
        "g.position.set(pos.x*0.62,pos.y*0.62+lift+bob,0);" +
        "g.rotation.y=(1-flipT)*Math.PI*facing;" +
        "g.rotation.x=state.mode==='typing'?0.29:(state.mode==='sleepy'?0.12:0);" +
        "var sq=1-squash*0.22;g.scale.set(2-sq>1.18?1.18:1+(1-sq)*0.8,sq,1);" +
        "ring.rotation.z+=dt*(state.mode==='working'?2.4:0.5);" +
        "cradle.visible=!state.outOfShip;" +
        "var eyeScaleY=state.mode==='sleepy'?0.15:(state.mode==='flee'?1.35:1);" +
        "eyeL.scale.y=eyeScaleY;eyeR.scale.y=eyeScaleY;" +
        "renderer.render(scene,camera);" +
        "if(!paused&&!state.reducedMotion)raf=requestAnimationFrame(frame)}" +
        "function drawOnce(){last=0;frame(performance.now())}" +
        "window.NajeRobot={" +
        "setState:function(next){var prev=state;state=next;" +
        "bodyMat.color.set(state.body);accentMat.color.set(state.accent);accentMat.emissive.set(state.accent);" +
        "if(state.mode==='flee'&&prev.mode!=='flee')fleeUntil=performance.now()+900;" +
        "if(state.reducedMotion)drawOnce();else if(!paused&&!raf)raf=requestAnimationFrame(frame)}," +
        "pause:function(){paused=true;if(raf)cancelAnimationFrame(raf);raf=0;last=0}," +
        "resume:function(){if(!paused)return;paused=false;last=0;if(!state.reducedMotion)raf=requestAnimationFrame(frame);else drawOnce()}" +
        "};" +
        "renderer.domElement.addEventListener('pointerdown',function(ev){ev.preventDefault();" +
        "fleeUntil=performance.now()+900;try{if(bridge&&bridge.onTap)bridge.onTap()}catch(e){}});" +
        "document.addEventListener('visibilitychange',function(){if(document.hidden)window.NajeRobot.pause();else window.NajeRobot.resume()});" +
        "if(state.reducedMotion)drawOnce();else raf=requestAnimationFrame(frame);" +
        "})();</script></body></html>"
}

// ── Android host ─────────────────────────────────────────────────────────────

private object AssistantRobotAssets {
    @Volatile private var threeJs: String? = null
    @Volatile private var threeLoaded = false
    @Volatile private var modelAvailable: Boolean? = null

    fun three(context: Context): String? {
        if (threeLoaded) return threeJs
        synchronized(this) {
            if (!threeLoaded) {
                threeJs = runCatching {
                    context.assets.open(ROBOT_THREE_ASSET).bufferedReader().use { it.readText() }
                }.getOrNull()
                threeLoaded = true
            }
        }
        return threeJs
    }

    fun hasModel(context: Context): Boolean {
        modelAvailable?.let { return it }
        val found = runCatching { context.assets.open(ROBOT_MODEL_ASSET).use { true } }.getOrDefault(false)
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

private class AssistantRobotBridge(
    private val onTap: () -> Unit,
    private val onError: () -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onTap() {
        main.post { onTap() }
    }

    @JavascriptInterface
    fun onReady(kind: String) {
        // "model" | "procedural" — informational; both render the robot.
    }

    @JavascriptInterface
    fun onError(message: String) {
        main.post { onError() }
    }
}

/**
 * The assistant robot at [size] (clamped to the spec's 48–56dp).
 *
 * [working] = any background work is active (robot stays out of the ship);
 * [typing] = composer has focus/text (robot peeks). Falls back to [BotMark]
 * with the legacy [fallbackKind]/[fallbackColor]/[fallbackSpec] when the 3D
 * host cannot run or motion is reduced. [onTap] fires after the flee starts.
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
) {
    val context = LocalContext.current
    val inspection = LocalInspectionMode.current
    val reduced = reducedMotion()
    val clampedSize = size.coerceIn(48.dp, 56.dp)
    val description = if (Lang.en) "My assistant robot" else "روبوت مساعدك"

    var touchedAt by remember { mutableLongStateOf(0L) }
    var lastActive by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var webFailed by remember { mutableStateOf(false) }
    val tapCallback by rememberUpdatedState(onTap)

    LaunchedEffect(working, typing) {
        if (working || typing) lastActive = System.currentTimeMillis()
    }
    // 1s heartbeat only drives idle→roaming→sleepy transitions; the scene
    // animates itself. Skipped entirely under reduced motion.
    LaunchedEffect(reduced) {
        if (reduced) return@LaunchedEffect
        while (true) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val mode = resolveRobotMode(
        RobotInputs(
            working = working,
            typing = typing,
            touchedAtMs = touchedAt,
            lastActiveMs = lastActive,
            reducedMotion = reduced,
            foreground = MotionClock.foreground,
        ),
        nowMs,
    )
    val motionScale = remember(context) { animatorDurationScale(context) }
    val payload = robotStateJson(mode, variant, reduced, motionScale)

    fun handleTap() {
        val now = System.currentTimeMillis()
        touchedAt = now
        lastActive = now
        nowMs = now
        tapCallback?.invoke()
    }

    val threeJs = remember(context) { if (inspection) null else AssistantRobotAssets.three(context) }
    val modelAvailable = remember(context) { AssistantRobotAssets.hasModel(context) }

    Box(
        modifier
            .size(clampedSize)
            .semantics {
                contentDescription = description
                onClick(if (Lang.en) "Play with the robot" else "العب مع الروبوت") {
                    handleTap()
                    true
                }
            },
    ) {
        if (inspection || reduced || threeJs == null || webFailed) {
            BotMark(
                fallbackKind,
                fallbackColor,
                clampedSize,
                state = when {
                    working -> "working"
                    typing -> "thinking"
                    else -> "idle"
                },
                spec = fallbackSpec,
            )
        } else {
            val lifecycleOwner = LocalLifecycleOwner.current
            var webView by remember { mutableStateOf<WebView?>(null) }
            var lastPayload by remember { mutableStateOf<String?>(null) }
            val initialPayload = remember { payload }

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

            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = false
                        @Suppress("DEPRECATION") settings.databaseEnabled = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        @Suppress("DEPRECATION") settings.allowUniversalAccessFromFileURLs = false
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false
                        contentDescription = description
                        addJavascriptInterface(
                            AssistantRobotBridge(
                                onTap = { handleTap() },
                                onError = { webFailed = true },
                            ),
                            "NajeRobotBridge",
                        )
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean = true

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): WebResourceResponse? {
                                val url = request?.url
                                // Only the bundled model may load, from assets.
                                if (url?.host == "robot.invalid" && url.path == "/models/musaidak-robot.glb") {
                                    val bytes = runCatching {
                                        ctx.assets.open(ROBOT_MODEL_ASSET).use { it.readBytes() }
                                    }.getOrNull()
                                    if (bytes != null) {
                                        return WebResourceResponse(
                                            "model/gltf-binary",
                                            null,
                                            ByteArrayInputStream(bytes),
                                        )
                                    }
                                }
                                return WebResourceResponse(
                                    "text/plain",
                                    "utf-8",
                                    ByteArrayInputStream(ByteArray(0)),
                                )
                            }

                            override fun onRenderProcessGone(
                                view: WebView,
                                detail: android.webkit.RenderProcessGoneDetail,
                            ): Boolean {
                                (view.parent as? android.view.ViewGroup)?.removeView(view)
                                view.destroy()
                                webFailed = true
                                return true
                            }
                        }
                        loadDataWithBaseURL(
                            "https://robot.invalid/",
                            buildAssistantRobotPage(threeJs, initialPayload, modelAvailable),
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
                        view.evaluateJavascript(
                            "try{window.NajeRobot&&NajeRobot.setState(JSON.parse(" +
                                JSONObject.quote(payload) + "))}catch(e){}",
                            null,
                        )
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
        }
    }
}
