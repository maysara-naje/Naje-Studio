/*
 * Naje assistant robot 3D stage (Android, offline).
 *
 * Loads the real musaidak-robot.glb (EXT_meshopt_compression + KHR_mesh_quantization +
 * KHR_materials_variants) with the bundled GLTFLoader / MeshoptDecoder, drives the 15 eye
 * morph targets on Eye_L / Eye_R, and choreographs dock / flight behaviour.
 *
 * Roles (window.__NAJE_ROBOT_ROLE):
 *   'dock'   - the small WebView inside the header spaceship: whole robot seated; when the
 *              robot flies out (overlay flight) only the empty cradle stays.
 *   'flight' - transparent full-screen overlay: draws only the Core while it is out.
 *   'solo'   - small standalone preview (creation / settings): whole robot, reacts to taps.
 *
 * Bridge from Kotlin: window.NajeRobot.setState(json), setLayout(json), pause(), resume().
 * Bridge to Kotlin: NajeRobotBridge.onTap(kind), onReady(kind), onError(msg), onFlightVisible(bool).
 */
(function () {
  'use strict';
  var ROLE = window.__NAJE_ROBOT_ROLE || 'dock';
  var bridge = window.NajeRobotBridge || null;
  function call(name, arg) { try { if (bridge && bridge[name]) bridge[name](arg); } catch (e) {} }

  var EYE_TARGETS = ['GazeLeft', 'GazeRight', 'GazeUp', 'GazeDown', 'ReadRTLStart', 'ReadRTLEnd',
    'Blink', 'Focus', 'Thinking', 'Happy', 'Sad', 'Angry', 'Affection', 'Surprise', 'Playful'];

  /* The owner's full expression vocabulary (v3 model): one shape key each, in
     guide order, on all six morph meshes. The server picks one and the scene
     sets exactly that key to 1 with the rest at 0 - the single-control rule. */
  var EXPRESSION_TARGETS = ['GazeLeft', 'GazeRight', 'GazeUp', 'GazeDown', 'ReadRTLStart', 'ReadRTLEnd',
    'Blink', 'Focus', 'Thinking', 'Happy', 'Sad', 'Angry', 'Affection', 'Surprise', 'Playful', 'Hearts',
    'BrokenHeart', 'Tears', 'TearWell', 'StarEyes', 'Sparkle', 'XEyes', 'Dizzy', 'Confusion', 'Curious',
    'Sleepy', 'Asleep', 'WinkLeft', 'WinkRight', 'Squint', 'Laughing', 'Crying', 'Shocked', 'Scared',
    'Determined', 'Smug', 'Bored', 'Relieved', 'Nervous', 'Embarrassed', 'Disappointed', 'Suspicious',
    'Excited', 'Melting', 'Flame', 'Swirl', 'Annoyed', 'Grateful', 'HeartWink', 'Loading'];
  /* Drops are zero-area at rest and only grow for these two expressions. */
  var DROP_EXPRESSIONS = { Tears: 1, Crying: 1 };
  var exprKey = null;        // resolved expression name, or null for the mood system
  var exprMeshes = [];       // the six morph meshes (eyes, icons, drops)
  var exprW = 0;             // smoothed weight of the chosen key

  function resolveExpression(raw) {
    if (typeof raw !== 'string' || !raw) return null;
    var key = raw.replace(/[^A-Za-z]/g, '').toLowerCase();
    for (var i = 0; i < EXPRESSION_TARGETS.length; i++) {
      if (EXPRESSION_TARGETS[i].toLowerCase() === key) return EXPRESSION_TARGETS[i];
    }
    return null;  // unknown names never drive a wrong face
  }

  var state = window.__NAJE_ROBOT_STATE || { mode: 'idle', typing: 'idle', variant: 'white-gold' };
  var layout = window.__NAJE_ROBOT_LAYOUT || null;
  var reduced = !!state.reducedMotion;
  var paused = false, raf = 0, last = 0;
  var modelReady = false, usingModel = false; var firstFrameSent = false;

  // ── Renderer / scene ────────────────────────────────────────────────────
  var renderer;
  try {
    renderer = new THREE.WebGLRenderer({ alpha: true, antialias: true, powerPreference: 'low-power' });
  } catch (e) { call('onError', 'webgl'); return; }
  renderer.setClearColor(0x000000, 0);
  if ('outputColorSpace' in renderer && THREE.SRGBColorSpace) renderer.outputColorSpace = THREE.SRGBColorSpace;
  var lowEnd = (navigator.hardwareConcurrency || 8) <= 4 || (navigator.deviceMemory || 8) <= 3;
  function dpr() { return Math.min(window.devicePixelRatio || 1, 1.25); }
  function viewW() { return window.innerWidth || (ROLE === 'flight' ? 360 : 52); }
  function viewH() { return window.innerHeight || (ROLE === 'flight' ? 640 : 52); }
  function sizeRenderer() { var k = Math.min(dpr(), 420 / Math.max(viewW(), viewH(), 1)); renderer.setSize(Math.max(1, Math.round(viewW() * k)), Math.max(1, Math.round(viewH() * k)), false); }
  sizeRenderer();
  renderer.domElement.style.width = '100%';
  renderer.domElement.style.height = '100%';
  document.body.appendChild(renderer.domElement);

  var scene = new THREE.Scene();
  scene.add(new THREE.HemisphereLight(0xfff9f0, 0xc8c4be, 2.2));
  var dir = new THREE.DirectionalLight(0xffffff, 1.35); dir.position.set(1.8, 3.2, 3.5); scene.add(dir);

  // Dock / solo camera: same framing as the web dock camera (fov 31).
  var dockCamera = new THREE.PerspectiveCamera(31, 1, 0.05, 40);
  // Flight camera: orthographic in CSS px, y down.
  var flightCamera = new THREE.OrthographicCamera(0, 1, 0, -1, -50, 50);
  function sizeCameras() {
    dockCamera.aspect = viewW() / Math.max(1, viewH());
    dockCamera.updateProjectionMatrix();
    flightCamera.left = 0; flightCamera.right = viewW(); flightCamera.top = 0; flightCamera.bottom = -viewH();
    flightCamera.updateProjectionMatrix();
  }
  sizeCameras();
  window.addEventListener('resize', function () { sizeRenderer(); sizeCameras(); if (reduced || paused) drawOnce(); });

  // ── Procedural fallback (only used if the GLB cannot load) ───────────────
  var proc = null, procEyes = [];
  function buildProcedural() {
    var g = new THREE.Group();
    var bodyMat = new THREE.MeshStandardMaterial({ color: state.body || '#f0ece6', roughness: 0.35, metalness: 0.08 });
    var accentMat = new THREE.MeshStandardMaterial({ color: state.accent || '#e08c1f', roughness: 0.3, metalness: 0.15, emissive: state.accent || '#e08c1f', emissiveIntensity: 0.35 });
    var faceMat = new THREE.MeshStandardMaterial({ color: 0x101014, roughness: 0.25, metalness: 0.1 });
    var body = new THREE.Mesh(THREE.CapsuleGeometry ? new THREE.CapsuleGeometry(0.62, 0.55, 6, 20) : new THREE.SphereGeometry(0.72, 28, 22), bodyMat);
    g.add(body);
    var face = new THREE.Mesh(new THREE.SphereGeometry(0.5, 24, 18), faceMat);
    face.scale.set(1.02, 0.78, 0.55); face.position.set(0, 0.18, 0.42); g.add(face);
    [-0.2, 0.2].forEach(function (x) {
      var e = new THREE.Mesh(new THREE.SphereGeometry(0.085, 16, 12), accentMat);
      e.position.set(x, 0.22, 0.86); g.add(e); procEyes.push(e);
    });
    var cradle = new THREE.Mesh(new THREE.TorusGeometry(0.8, 0.09, 10, 36, Math.PI),
      new THREE.MeshStandardMaterial({ color: 0xd9d4cc, roughness: 0.45, metalness: 0.2 }));
    cradle.rotation.z = Math.PI; cradle.position.y = -0.72; cradle.name = 'procCradle'; g.add(cradle);
    g.userData.bodyMat = bodyMat; g.userData.accentMat = accentMat; g.userData.cradle = cradle;
    return g;
  }

  // ── GLB model ───────────────────────────────────────────────────────────
  var gltf = null, core = null, cradle = null, eyeMeshes = [];
  var coreHome = null, coreCenter = new THREE.Vector3();
  var orient = new THREE.Group();   // rotates the Core around its own centre while flying
  var mover = new THREE.Group();    // positions / scales the Core on the flight overlay
  var wholeCenter = new THREE.Vector3();

  function collectEyes(root) {
    root.traverse(function (o) {
      if (o.isMesh && o.morphTargetDictionary && o.morphTargetInfluences) {
        if (o.name === 'Eye_L' || o.name === 'Eye_R' || /^Eye[ _][LR]/.test(o.name)) eyeMeshes.push(o);
        if (/^(Eye|Icon|Drop)[ _][LR]$/.test(o.name)) exprMeshes.push(o);
      }
    });
  }

  /** Single control: the chosen key to 1, every other expression key to 0. */
  function writeExpression(target, dt) {
    if (!exprMeshes.length) return;
    var a = 1 - Math.exp(-dt * 1000 / 90);
    exprW += (target - exprW) * a;
    var isDrop = exprKey && DROP_EXPRESSIONS[exprKey];
    for (var i = 0; i < exprMeshes.length; i++) {
      var mesh = exprMeshes[i];
      var isDropMesh = /^Drop/.test(mesh.name);
      // Degenerate drop meshes stay untouched unless their expression is live.
      if (isDropMesh && !isDrop) continue;
      var d = mesh.morphTargetDictionary, inf = mesh.morphTargetInfluences;
      if (!d || !inf) continue;
      for (var k = 0; k < EXPRESSION_TARGETS.length; k++) {
        var name = EXPRESSION_TARGETS[k];
        var idx = d[name];
        if (idx === undefined || idx >= inf.length) continue;
        inf[idx] = name === exprKey ? exprW : 0;
      }
    }
  }

  function applyVariant(id) {
    if (!gltf || !gltf.functions || !gltf.functions.selectVariant || !id) return Promise.resolve();
    try {
      return Promise.resolve(gltf.functions.selectVariant(gltf.scene, id)).then(function () {
        // Eye materials are swapped by the variant; keep them glowing.
        eyeMeshes.forEach(function (m) { if (m.material && 'emissiveIntensity' in m.material) m.userData.baseGlow = m.material.emissiveIntensity; });
      }).catch(function () {});
    } catch (e) { return Promise.resolve(); }
  }

  function onModel(g) {
    gltf = g;
    core = g.scene.getObjectByName('Core');
    cradle = g.scene.getObjectByName('Cradle');
    if (!core || !cradle) { onModelFail(); return; }
    collectEyes(core);
    scene.add(g.scene);
    g.scene.updateMatrixWorld(true);
    new THREE.Box3().setFromObject(g.scene, true).getCenter(wholeCenter);
    dockCamera.position.copy(wholeCenter).add(new THREE.Vector3(0, 0.64, 4.42));
    dockCamera.lookAt(wholeCenter);
    coreHome = { p: core.position.clone(), q: core.quaternion.clone(), s: core.scale.clone() };
    new THREE.Box3().setFromObject(core, true).getCenter(coreCenter);
    if (ROLE === 'flight') {
      orient.add(core);
      core.position.copy(coreHome.p).sub(coreCenter);
      mover.add(orient);
      scene.add(mover);
      cradle.visible = false;
    }
    usingModel = true;
    applyVariant(state.variant).then(function () {
      modelReady = true;
      if (reduced || paused) drawOnce(); else poke();
    });
  }

  function onModelFail() {
    if (usingModel || proc) return;
    proc = buildProcedural();
    scene.add(proc);
    wholeCenter.set(0, 0, 0);
    dockCamera.position.set(0, 0.5, 4.3); dockCamera.lookAt(0, 0, 0);
    modelReady = true;
    if (reduced || paused) drawOnce(); else poke();
  }

  var modelUrl = window.__NAJE_ROBOT_MODEL_URL || null;
  if (modelUrl && THREE.GLTFLoader) {
    try {
      var loader = new THREE.GLTFLoader();
      var start = function () {
        loader.setMeshoptDecoder(THREE.MeshoptDecoder);
        if (THREE.GLTFMaterialsVariantsExtension) {
          loader.register(function (parser) { return new THREE.GLTFMaterialsVariantsExtension(parser); });
        }
        loader.load(modelUrl, onModel, undefined, function () { onModelFail(); });
      };
      start();
      // If the model has not arrived shortly, show the procedural robot
      // instead of leaving the slot blank (static N) forever.
      setTimeout(function () { if (!modelReady) onModelFail(); }, 6000);
    } catch (e) { onModelFail(); }
  } else { onModelFail(); }

  // ── Eyes ────────────────────────────────────────────────────────────────
  var eyeW = {}; EYE_TARGETS.forEach(function (n) { eyeW[n] = 0; });
  var blinkStart = -1, blinkDouble = false, nextBlinkAt = 1800 + Math.random() * 2500;
  var glance = { x: 0, y: 0, until: 0, nextAt: 3000 };
  var reactionEye = null, reactionEyeUntil = 0;

  function blinkAmount(now) {
    if (reduced) return 0;
    if (blinkStart < 0 && now >= nextBlinkAt) {
      blinkStart = now;
      blinkDouble = Math.random() < 0.22;
    }
    if (blinkStart < 0) return 0;
    var dur = 150, gap = 110;
    var t = now - blinkStart;
    var one = function (u) { return u < 0 || u > dur ? 0 : Math.sin((u / dur) * Math.PI); };
    var v = one(t);
    if (blinkDouble) v = Math.max(v, one(t - dur - gap));
    var total = blinkDouble ? dur * 2 + gap : dur;
    if (t > total) {
      blinkStart = -1;
      nextBlinkAt = now + 2500 + Math.random() * 3000;
      v = 0;
    }
    return v;
  }

  function scanWeights(p, out) {
    var ss = function (t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); };
    if (p <= 0.14) out.ReadRTLStart += 1;
    else if (p < 0.5) { var a = ss((p - 0.14) / 0.36); out.ReadRTLStart += 1 - a; out.GazeDown += a; }
    else if (p < 0.86) { var b = ss((p - 0.5) / 0.36); out.GazeDown += 1 - b; out.ReadRTLEnd += b; }
    else out.ReadRTLEnd += 1;
  }

  /** expression weights for a mood name. */
  function moodWeights(mood, now, out) {
    switch (mood) {
      case 'happy': out.Happy += 1; break;
      case 'curious': out.Playful += 0.35; out.Focus += 0.25; break;
      case 'thinking': out.Thinking += 0.8; out.Focus += 0.2; break;
      case 'focus': out.Focus += 0.7; out.Thinking += 0.2; break;
      case 'surprised': out.Surprise += 1; break;
      case 'startled': out.Surprise += 0.8; out.Sad += 0.1; break;
      case 'playful': out.Playful += 1; break;
      case 'love': out.Affection += 1; break;
      case 'sleepy': out.GazeDown += 0.35; out.Sad += 0.1; break;
      case 'shy': out.Affection += 0.5; out.GazeDown += 0.4; break;
      default: break;
    }
  }

  function computeEyes(now, ctx) {
    var out = {}; EYE_TARGETS.forEach(function (n) { out[n] = 0; });
    var mood = ctx.mood;
    if (now < reactionEyeUntil && reactionEye) mood = reactionEye;
    moodWeights(mood, now, out);
    // Idle glance-around (not while scanning / reacting).
    if (!ctx.scan && !(now < reactionEyeUntil) && !reduced) {
      if (now >= glance.nextAt) {
        glance.x = (Math.random() * 2 - 1) * 0.8; glance.y = (Math.random() - 0.5) * 0.5;
        glance.until = now + 700 + Math.random() * 600;
        glance.nextAt = glance.until + 2500 + Math.random() * 3500;
      }
      if (now < glance.until && (mood === 'neutral' || mood === 'curious')) {
        if (glance.x > 0) out.GazeRight += glance.x * 0.5; else out.GazeLeft += -glance.x * 0.5;
        if (glance.y > 0) out.GazeUp += glance.y * 0.5; else out.GazeDown += -glance.y * 0.5;
      }
    }
    if (ctx.gazeX) { if (ctx.gazeX > 0) out.GazeRight += ctx.gazeX * 0.6; else out.GazeLeft += -ctx.gazeX * 0.6; }
    if (ctx.scan !== null && ctx.scan !== undefined) scanWeights(ctx.scan, out);
    var sum = 0; EYE_TARGETS.forEach(function (n) { if (n !== 'Blink') sum += out[n]; });
    if (sum > 1) EYE_TARGETS.forEach(function (n) { if (n !== 'Blink') out[n] /= sum; });
    var blink = blinkAmount(now);
    if (mood === 'sleepy') blink = Math.max(0.58, blink);
    if (blink > 0) { EYE_TARGETS.forEach(function (n) { if (n !== 'Blink') out[n] *= 1 - blink; }); out.Blink = blink; }
    return out;
  }

  function writeEyes(target, dt) {
    // An explicit server expression is the whole face: no blink, no glance,
    // no mood layer competing with it.
    if (exprKey) { writeExpression(1, dt); return; }
    if (exprW > 0.01) writeExpression(0, dt);   // fade a released expression out
    var a = 1 - Math.exp(-dt * 1000 / 65);
    EYE_TARGETS.forEach(function (n) { eyeW[n] += (target[n] - eyeW[n]) * a; });
    if (usingModel) {
      for (var i = 0; i < eyeMeshes.length; i++) {
        var d = eyeMeshes[i].morphTargetDictionary, inf = eyeMeshes[i].morphTargetInfluences;
        EYE_TARGETS.forEach(function (n) { var k = d[n]; if (k !== undefined && k < inf.length) inf[k] = eyeW[n]; });
      }
    } else if (proc) {
      var open = 1 - eyeW.Blink;
      var happy = eyeW.Happy + eyeW.Affection;
      procEyes.forEach(function (e, idx) {
        e.scale.y = Math.max(0.08, open * (1 - happy * 0.55) * (1 + eyeW.Surprise * 0.4));
        e.scale.x = 1 + eyeW.Surprise * 0.3;
        var gx = (eyeW.GazeRight + eyeW.ReadRTLEnd - eyeW.GazeLeft - eyeW.ReadRTLStart) * 0.06;
        e.position.x = (idx === 0 ? -0.2 : 0.2) + gx;
      });
    }
    // Thinking: gentle glow pulse on the eye material.
    if (usingModel) {
      var pulse = eyeW.Thinking > 0.05 ? 1 + Math.sin(performance.now() / 260) * 0.25 * eyeW.Thinking : 1;
      eyeMeshes.forEach(function (m) {
        if (m.material && 'emissiveIntensity' in m.material) {
          if (m.userData.baseGlow === undefined) m.userData.baseGlow = m.material.emissiveIntensity;
          m.material.emissiveIntensity = m.userData.baseGlow * pulse;
        }
      });
    }
  }

  // ── Reactions (tap choreography) ────────────────────────────────────────
  var reaction = null; // {kind, start, dur}
  var REACTION_MS = { flee: 1700, spin: 1100, flip: 1200, wiggle: 1000, peek: 1800, celebrate: 1500, shy: 1400 };
  var lastReactSeq = state.reactSeq || 0;
  var lastCelebrateSeq = state.celebrateSeq || 0;

  function startReaction(kind, now) {
    if (reduced) return;
    reaction = { kind: kind, start: now, dur: REACTION_MS[kind] || 1200 };
    if (kind === 'flee' || kind === 'shy') { reactionEye = 'startled'; reactionEyeUntil = now + 420; }
    else if (kind === 'peek') { reactionEye = 'curious'; reactionEyeUntil = now + reaction.dur; }
    else { reactionEye = 'happy'; reactionEyeUntil = now + reaction.dur; }
    setTimeout(function () {
      if (reaction && (reaction.kind === 'flee' || reaction.kind === 'shy')) {
        reactionEye = 'playful'; reactionEyeUntil = reaction.start + reaction.dur;
      }
    }, 440);
  }

  // ── Choreography state ─────────────────────────────────────────────────
  var pos = { x: 0, y: 0 };        // flight position, CSS px (Core centre)
  var flightScale = 1;            // px per model unit
  var phase = 'seated';           // seated | lift | out | ret
  var phaseStart = 0, fromPos = { x: 0, y: 0 };
  var yaw = 0, pitch = 0, roll = 0;
  var modeStart = performance.now();
  var lastMode = state.mode;
  var flightVisibleSent = null;
  var roamSeed = Math.random() * 100;
  var lastFlightPos = null;

  function dockPose() {
    if (layout && layout.dock) return layout.dock;
    return { x: viewW() / 2, y: 36, s: 26 };
  }
  function area() {
    var a = layout && layout.area;
    if (a) return a;
    return { left: 8, top: 72, right: viewW() - 8, bottom: viewH() - 96 };
  }
  function clamp(v, lo, hi) { return v < lo ? lo : v > hi ? hi : v; }

  /** Where the flying Core wants to be for the current mode. */
  function modeTarget(now) {
    var d = dockPose();
    var a = area();
    var s = (layout && layout.flightUnit) || 30; // px per model unit for ~44dp body
    var rtl = !!(layout && layout.rtl);
    var half = s * 0.9;
    var m = state.mode;
    if (m === 'typing' || m === 'paused') {
      var ratio = m === 'typing' ? (rtl ? 0.56 : 0.48) : 0.5;
      var left = layout && layout.composer ? layout.composer.left : a.left;
      var width = layout && layout.composer ? layout.composer.width : (a.right - a.left);
      return { x: clamp(left + width * ratio, a.left + half, a.right - half), y: clamp(a.bottom - half + 2, a.top + half, a.bottom - half), s: s };
    }
    if (m === 'working' || m === 'roaming') {
      // Gentle roaming loop inside the safe area (busy: stays visibly out).
      var t = (now - modeStart) / 1000 + roamSeed;
      var cx = (a.left + a.right) / 2, cy = (a.top + a.bottom) / 2;
      var rx = Math.max(0, (a.right - a.left) / 2 - half), ry = Math.max(0, (a.bottom - a.top) / 2 - half);
      return { x: cx + Math.sin(t * 0.37) * rx * 0.82, y: cy + Math.sin(t * 0.23 + 1.3) * ry * 0.7, s: s };
    }
    if (m === 'celebrate') {
      return { x: clamp(d.x, a.left + half, a.right - half), y: clamp(d.y + half * 2.4, a.top + half, a.bottom - half), s: s };
    }
    // idle / sleepy / anything docked: target is the dock itself.
    return { x: d.x, y: d.y, s: d.s / 0.9 };
  }

  function isOutMode() {
    var m = state.mode;
    return m === 'typing' || m === 'paused' || m === 'working' || m === 'roaming' || m === 'celebrate';
  }

  function lerp(a, b, t) { return a + (b - a) * t; }
  function ease(u) { u = clamp(u, 0, 1); return u * u * (3 - 2 * u); }

  // ── Frame ──────────────────────────────────────────────────────────────
  var flightShown = false;

  function step(now) {
    raf = 0;
    if (paused || document.hidden) return;
    if (!modelReady) { schedule(); return; }
    var rawDt = last ? (now - last) / 1000 : 0.016;
    last = now;
    var dt = Math.min(0.05, rawDt);
    if (step.lastRender && now - step.lastRender < 1000 / 30 - 1) { schedule(); return; }
    step.lastRender = now;

    if (state.mode !== lastMode) { modeStart = now; lastMode = state.mode; }
    if ((state.reactSeq || 0) !== lastReactSeq) { lastReactSeq = state.reactSeq || 0; startReaction(state.react || 'flee', now); }
    if ((state.celebrateSeq || 0) !== lastCelebrateSeq) { lastCelebrateSeq = state.celebrateSeq || 0; startReaction('celebrate', now); }
    if (reaction && now - reaction.start > reaction.dur) reaction = null;

    var out = isOutMode() || (reaction && phase !== 'seated');
    if (ROLE === 'flight') frameFlight(now, dt);
    else frameDock(now, dt);
    if (!reduced) schedule();
  }

  function frameDock(now, dt) {
    var wantOut = isOutMode();
    var overlayFlight = ROLE === 'dock' && !!state.flightHost;
    var showCore;
    if (ROLE === 'solo') {
      showCore = true;
      // Solo preview: lift slightly out of the cradle while "working"/typing previews.
    } else {
      showCore = !(overlayFlight && (wantOut || phase === 'ret' || phase === 'lift'));
    }
    if (usingModel) {
      cradle.visible = true;
      core.visible = showCore;
      orient.rotation.set(0, 0, 0);
      mover.position.set(0, 0, 0); mover.scale.set(1, 1, 1);
      // Keep the Core inside orient; restore identity transforms for the seated render.
      orient.position.set(0, 0, 0);
    } else if (proc) {
      proc.userData.cradle.visible = true;
      proc.visible = true;
    }
    // Seated life: breathing, tiny sway, occasional curious tilt.
    var t = now / 1000;
    var bob = reduced ? 0 : Math.sin(t * 1.6) * 0.025;
    var tilt = 0;
    if (!reduced && state.mode !== 'sleepy') tilt = Math.sin(t * 0.45) * 0.05;
    var reactRot = 0, reactY = 0, reactScale = 1;
    if (reaction && ROLE === 'solo') {
      var u = (now - reaction.start) / reaction.dur;
      if (reaction.kind === 'spin') reactRot = ease(u) * Math.PI * 2;
      else if (reaction.kind === 'wiggle' || reaction.kind === 'celebrate') reactRot = Math.sin(u * Math.PI * 6) * 0.22 * (1 - u);
      else if (reaction.kind === 'flip') reactY = -Math.sin(u * Math.PI) * 0.25;
      if (reaction.kind === 'celebrate') reactY = -Math.abs(Math.sin(u * Math.PI * 2)) * 0.18;
      reactScale = 1 + Math.sin(u * Math.PI) * 0.06;
    }
    if (usingModel) {
      core.position.copy(coreHome.p); core.position.y += bob + reactY;
      core.rotation.set(state.mode === 'sleepy' ? 0.1 : 0, reactRot, tilt);
      core.scale.copy(coreHome.s).multiplyScalar(reactScale);
      // Solo previews: lift the Core slightly out of the cradle while it is busy/peeking.
      if (ROLE === 'solo' && isOutMode()) core.position.y += 0.28;
    } else if (proc) {
      proc.position.set(0, bob + reactY, 0);
      proc.rotation.set(state.mode === 'sleepy' ? 0.1 : 0, reactRot, tilt);
    }
    if (ROLE === 'solo' && proc) proc.userData.cradle.visible = true;

    var mood = seatedMood();
    var eyes = computeEyes(now, { mood: mood, scan: null });
    writeEyes(eyes, dt);
    renderer.render(scene, dockCamera);
    if (modelReady && !firstFrameSent) { firstFrameSent = true; call('onReady', 'frame'); }
  }

  function seatedMood() {
    var m = state.mode;
    if (m === 'sleepy') return 'sleepy';
    if (m === 'working') return 'thinking';
    if (m === 'typing') return 'curious';
    if (m === 'paused') return 'curious';
    if (m === 'celebrate') return 'happy';
    return 'neutral';
  }

  function frameFlight(now, dt) {
    var wantOut = isOutMode();
    var d = dockPose();
    if (wantOut && (phase === 'seated' || phase === 'ret')) {
      phase = 'lift'; phaseStart = now; fromPos = { x: d.x, y: d.y };
    } else if (!wantOut && (phase === 'out' || phase === 'lift')) {
      phase = 'ret'; phaseStart = now; fromPos = { x: pos.x, y: pos.y };
    }
    var tgt = modeTarget(now);
    flightScale = tgt.s;
    var visible = true;
    if (phase === 'lift') {
      var u = clamp((now - phaseStart) / 420, 0, 1);
      var e = ease(u);
      pos.x = lerp(fromPos.x, tgt.x, e);
      pos.y = lerp(fromPos.y, tgt.y, e) - Math.sin(u * Math.PI) * 18;
      flightScale = lerp(d.s / 0.9, tgt.s, e);
      if (u >= 1) phase = 'out';
    } else if (phase === 'ret') {
      var u2 = clamp((now - phaseStart) / 650, 0, 1);
      var e2 = ease(u2);
      pos.x = lerp(fromPos.x, d.x, e2);
      pos.y = lerp(fromPos.y, d.y, e2) - Math.sin(u2 * Math.PI) * 17;
      flightScale = lerp(tgt.s, d.s / 0.9, e2);
      if (u2 >= 1) { phase = 'seated'; }
    } else if (phase === 'out') {
      var a = 1 - Math.exp(-dt * 1000 / 110);
      pos.x = lerp(pos.x, tgt.x, a);
      pos.y = lerp(pos.y, tgt.y, a);
    } else {
      visible = false;
      pos.x = d.x; pos.y = d.y;
    }

    // Reaction offsets
    var rx = 0, ry = 0, rYaw = 0, rRoll = 0, rPitch = 0, sx = 1, sy = 1;
    var hideForPeek = false;
    if (reaction && visible && !reduced) {
      var u3 = clamp((now - reaction.start) / reaction.dur, 0, 1);
      switch (reaction.kind) {
        case 'flee': case 'shy': {
          var dirSign = pos.x > viewW() / 2 ? -1 : 1;
          var k = Math.sin(Math.min(1, u3 * 1.6) * Math.PI);
          rx = dirSign * k * (reaction.kind === 'shy' ? 46 : 90);
          ry = -k * 30;
          rRoll = dirSign * k * 0.5;
          if (u3 > 0.62) { // peek back curiously
            rYaw = -dirSign * 0.25 * Math.sin((u3 - 0.62) / 0.38 * Math.PI);
          }
          break;
        }
        case 'spin': rYaw = ease(u3) * Math.PI * 2; ry = -Math.sin(u3 * Math.PI) * 14; break;
        case 'flip': rPitch = -ease(u3) * Math.PI * 2; ry = -Math.sin(u3 * Math.PI) * 26; break;
        case 'wiggle': rRoll = Math.sin(u3 * Math.PI * 6) * 0.28 * (1 - u3); break;
        case 'celebrate': ry = -Math.abs(Math.sin(u3 * Math.PI * 3)) * 22 * (1 - u3 * 0.5); rYaw = Math.sin(u3 * Math.PI * 2) * 0.3; sy = 1 + Math.sin(u3 * Math.PI) * 0.08; break;
        case 'peek': {
          // duck down then peek back up
          var p = u3 < 0.45 ? u3 / 0.45 : 1 - (u3 - 0.45) / 0.55;
          ry = p * 34; rRoll = Math.sin(u3 * Math.PI) * 0.2;
          break;
        }
      }
    }

    var t = now / 1000;
    var bob = reduced ? 0 : Math.sin(t * 1.7) * 1.6;
    var m = state.mode;

    // Head pose
    var scan = null;
    var targetYaw = 0, targetPitch = 0, targetRoll = 0;
    if (phase !== 'seated') {
      if (m === 'typing' && phase === 'out') {
        scan = ((now - modeStart) % 2800) / 2800; // full left→right→left cycle
        var tri = scan < 0.5 ? scan * 2 : 2 - scan * 2; // 0..1..0
        var sw = Math.sin(tri * Math.PI - Math.PI / 2); // -1..1..-1 smooth
        targetYaw = sw * 0.42;
        targetPitch = 0.3;
        scan = tri; // morph scan follows the same sweep
        targetRoll = sw * 0.06;
      } else if (m === 'paused') {
        targetYaw = 0; targetPitch = -0.04; // look straight at the user
      } else if (m === 'working') {
        targetYaw = Math.sin(t * 0.6) * 0.12; targetPitch = 0.06;
        targetRoll = Math.sin(t * 0.9) * 0.05;
      } else {
        targetRoll = Math.sin(t * 0.8) * 0.04;
      }
      if (phase === 'lift' || phase === 'ret') { targetPitch = 0; }
    }
    var pa = 1 - Math.exp(-dt * 1000 / 90);
    yaw = lerp(yaw, targetYaw + rYaw, pa);
    pitch = lerp(pitch, targetPitch + rPitch, pa);
    roll = lerp(roll, targetRoll + rRoll, pa);

    var mood;
    if (m === 'typing') mood = 'curious';
    else if (m === 'paused') mood = 'curious';
    else if (m === 'working') mood = 'thinking';
    else if (m === 'celebrate') mood = 'happy';
    else mood = 'neutral';
    var eyes = computeEyes(now, { mood: mood, scan: scan });
    writeEyes(eyes, dt);

    if (usingModel) {
      cradle.visible = false;
      core.visible = visible;
      mover.visible = visible;
      orient.rotation.set(pitch, yaw, roll);
      orient.position.set(0, 0, 0);
      orient.scale.set(1, 1, 1);
      mover.position.set(pos.x + rx, -(pos.y + ry + bob), 0);
      mover.scale.set(flightScale * sx, flightScale * sy, flightScale);
    } else if (proc) {
      proc.visible = visible;
      proc.userData.cradle.visible = false;
      proc.position.set(pos.x + rx, -(pos.y + ry + bob), 0);
      proc.rotation.set(pitch, yaw, roll);
      proc.scale.set(flightScale * 0.8 * sx, flightScale * 0.8 * sy, flightScale * 0.8);
    }
    renderer.setScissorTest(false);
    renderer.clear();
    if (visible) renderer.render(scene, flightCamera);
    flightShown = visible;
    if (flightVisibleSent !== visible) { flightVisibleSent = visible; call('onFlightVisible', visible); }
  }

  function schedule() {
    if (!raf && !paused && !document.hidden) raf = requestAnimationFrame(step);
  }
  function poke() { if (reduced) { drawOnce(); return; } last = 0; schedule(); }
  function drawOnce() {
    if (!modelReady) return;
    var now = performance.now();
    last = 0;
    if (ROLE === 'flight') frameFlight(now, 0.016); else frameDock(now, 0.016);
  }

  window.NajeRobot = {
    setState: function (next) {
      var prevVariant = state.variant;
      state = next || state;
      reduced = !!state.reducedMotion;
      exprKey = resolveExpression(state.exprKey);
      if (state.variant && state.variant !== prevVariant && usingModel) {
        applyVariant(state.variant).then(function () { if (reduced || paused) drawOnce(); });
      }
      if (proc && state.body) { proc.userData.bodyMat.color.set(state.body); proc.userData.accentMat.color.set(state.accent); proc.userData.accentMat.emissive.set(state.accent); }
      if (reduced) drawOnce(); else poke();
    },
    setLayout: function (next) { layout = next || layout; if (reduced || paused) drawOnce(); else poke(); },
    pause: function () { paused = true; if (raf) cancelAnimationFrame(raf); raf = 0; last = 0; },
    resume: function () { paused = false; last = 0; if (reduced) drawOnce(); else schedule(); },
    debug: function () { return { role: ROLE, phase: phase, pos: pos, mode: state.mode, model: usingModel, eyes: eyeW, reaction: reaction && reaction.kind, yaw: yaw }; }
  };

  // Tap handling: single tap / double tap reported to Kotlin, which picks the reaction.
  var lastTapAt = 0, tapTimer = 0, taps = 0;
  function hitFlight(x, y) {
    if (!flightShown) return false;
    var r = flightScale * 0.95 + 10;
    var dx = x - pos.x, dy = y - pos.y;
    return dx * dx + dy * dy <= r * r;
  }
  function onDown(ev) {
    if (ROLE === 'flight' || ROLE === 'solo' || ROLE === 'dock') {
      var now = performance.now();
      if (now - lastTapAt < 300) {
        clearTimeout(tapTimer); taps = 0; lastTapAt = 0;
        call('onTap', 'double');
      } else {
        lastTapAt = now;
        clearTimeout(tapTimer);
        tapTimer = setTimeout(function () { call('onTap', 'single'); }, 300);
      }
    }
  }
  renderer.domElement.addEventListener('pointerdown', onDown);
  // Report the flight pose so the Android overlay can pass touches through
  // everywhere except on the flying robot (CSS px).
  var lastPose = '';
  function reportPose() {
    if (ROLE !== 'flight') return;
    var r = flightShown ? flightScale * 0.95 + 10 : 0;
    var key = Math.round(pos.x) + ',' + Math.round(pos.y) + ',' + Math.round(r);
    if (key !== lastPose) {
      lastPose = key;
      try { if (bridge && bridge.onPose) bridge.onPose(pos.x, pos.y, r, flightShown); } catch (e) {}
    }
  }
  setInterval(reportPose, 80);
  window.__najeRobotHit = hitFlight;
  window.__najeRobotTap = onDown;

  document.addEventListener('visibilitychange', function () {
    if (document.hidden) window.NajeRobot.pause(); else window.NajeRobot.resume();
  });
  renderer.domElement.addEventListener('webglcontextlost', function (e) { e.preventDefault(); if (raf) cancelAnimationFrame(raf); raf = 0; });
  renderer.domElement.addEventListener('webglcontextrestored', function () { poke(); });

  schedule();
})();
