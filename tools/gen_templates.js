// Generates Templates.kt + assets/templates/* from naje-qv (Chat.tsx imageTemplates + data/videoStyleTemplates.ts).
// Sections are located by marker search (never by fixed line numbers) and parsed with a
// small literal parser below — web sources are only ever parsed, never executed
// (dynamic code execution at build time is forbidden). Any parse/coverage failure
// exits non-zero with a reason.
// Env overrides: NAJE_QV (web checkout root), NAJE_ANDROID (android repo root).
const fs = require('fs'); const path = require('path');
const QV = process.env.NAJE_QV || '/workspace/naje-qv/';
const ANDROID = process.env.NAJE_ANDROID || path.resolve(__dirname, '..');
const SRC = path.join(QV, 'src/');
function fail(msg) { console.error('gen_templates FAILED: ' + msg); process.exit(1); }

// ---- bracket/string-aware scanner -------------------------------------------
function extractBracketed(src, openIdx) {
  // openIdx: index of '['. Returns {text, end} with strings/comments skipped.
  let d = 0, i = openIdx, q = null, esc = false, lineC = false, blockC = false;
  while (i < src.length) {
    const c = src[i], nx = src[i + 1];
    if (lineC) { if (c === '\n') lineC = false; i++; continue; }
    if (blockC) { if (c === '*' && nx === '/') { blockC = false; i += 2; continue; } i++; continue; }
    if (q) {
      if (esc) esc = false;
      else if (c === '\\') esc = true;
      else if (c === q) q = null;
      i++; continue;
    }
    if (c === '/' && nx === '/') { lineC = true; i += 2; continue; }
    if (c === '/' && nx === '*') { blockC = true; i += 2; continue; }
    if (c === "'" || c === '"' || c === '`') { q = c; i++; continue; }
    if (c === '[') d++;
    else if (c === ']') { d--; if (d === 0) return { text: src.slice(openIdx, i + 1), end: i + 1 }; }
    i++;
  }
  return null;
}
function findArrayLiteral(src, anchorRe, what) {
  const a = src.search(anchorRe);
  if (a < 0) fail('marker not found: ' + what);
  const b = src.indexOf('= [', a);
  if (b < 0) fail("'= [' not found after marker: " + what);
  // NOTE: indexOf('= [',..) skips the 'any[]' in `const imageTemplates: any[] = [` on purpose:
  // the array starts at '='. A bare indexOf('[') would stop inside the type annotation.
  const r = extractBracketed(src, b + 2);
  if (!r) fail('unbalanced brackets in ' + what);
  return r.text;
}
function extractConstString(src, name) {
  const re = new RegExp('const\\s+' + name + '\\s*=\\s*`((?:[^`\\\\]|\\\\.)*)`');
  const m = src.match(re);
  if (!m) fail('const string not found: ' + name);
  return m[1].replace(/\\`/g, '`').replace(/\\\$/g, '$').trim();
}

// ---- minimal literal parser (objects/arrays/strings/bool/number/null) -------
function parseLiteral(text) {
  let i = 0;
  const err = (m) => { throw new Error(m + ' at offset ' + i + ' near ' + JSON.stringify(text.slice(Math.max(0, i - 40), i + 40))); };
  function ws() {
    for (;;) {
      while (i < text.length && /\s/.test(text[i])) i++;
      if (text[i] === '/' && text[i + 1] === '/') { while (i < text.length && text[i] !== '\n') i++; continue; }
      if (text[i] === '/' && text[i + 1] === '*') { i += 2; while (i < text.length && !(text[i] === '*' && text[i + 1] === '/')) i++; i += 2; continue; }
      return;
    }
  }
  function parseStr() {
    const q = text[i]; i++; let s = '';
    while (i < text.length) {
      const c = text[i];
      if (c === '\\') {
        const e = text[i + 1];
        if (e === 'n') s += '\n';
        else if (e === 't') s += '\t';
        else if (e === 'r') s += '\r';
        else if (e === 'u' && /^[0-9a-fA-F]{4}/.test(text.slice(i + 2, i + 6))) { s += String.fromCharCode(parseInt(text.slice(i + 2, i + 6), 16)); i += 6; continue; }
        else s += (e === '\n' ? '' : (e ?? ''));
        i += 2; continue;
      }
      if (c === q) { i++; return s; }
      if ((q !== '`' && c === '\n') || i >= text.length) err('unterminated string');
      s += c; i++;
    }
    err('unterminated string');
  }
  function parseVal() {
    ws();
    const c = text[i];
    if (c === '{') return parseObj();
    if (c === '[') return parseArr();
    if (c === "'" || c === '"' || c === '`') return parseStr();
    if (text.startsWith('true', i)) { i += 4; return true; }
    if (text.startsWith('false', i)) { i += 5; return false; }
    if (text.startsWith('null', i)) { i += 4; return null; }
    if (text.startsWith('undefined', i)) { i += 9; return undefined; }
    const m = /^-?\d+(\.\d+)?([eE][+-]?\d+)?/.exec(text.slice(i));
    if (m) { i += m[0].length; return Number(m[0]); }
    err('unexpected token');
  }
  function parseKey() {
    ws();
    if (text[i] === "'" || text[i] === '"') return parseStr();
    const m = /^[A-Za-z_$][\w$]*/.exec(text.slice(i));
    if (!m) err('bad object key');
    i += m[0].length; return m[0];
  }
  function parseObj() {
    const o = {}; i++; // {
    for (;;) {
      ws();
      if (text[i] === '}') { i++; return o; }
      const k = parseKey(); ws();
      if (text[i] !== ':') err("expected ':'");
      i++; o[k] = parseVal(); ws();
      if (text[i] === ',') { i++; continue; }
      if (text[i] === '}') { i++; return o; }
      err("expected ',' or '}'");
    }
  }
  function parseArr() {
    const a = []; i++; // [
    for (;;) {
      ws();
      if (text[i] === ']') { i++; return a; }
      a.push(parseVal()); ws();
      if (text[i] === ',') { i++; continue; }
      if (text[i] === ']') { i++; return a; }
      err("expected ',' or ']'");
    }
  }
  ws();
  const v = parseVal(); ws();
  if (i !== text.length) err('trailing characters');
  return v;
}

const chat = fs.readFileSync(path.join(SRC, 'pages/Chat.tsx'), 'utf8');
const ctx = {
  IDENTITY_LOCK: extractConstString(chat, 'IDENTITY_LOCK'),
  QUALITY_ANCHOR: extractConstString(chat, 'QUALITY_ANCHOR'),
  NEGATIVE_DIRECTIVES: extractConstString(chat, 'NEGATIVE_DIRECTIVES'),
};
for (const [k, v] of Object.entries(ctx)) if (!v) fail('empty const string: ' + k);
const IMG = parseLiteral(findArrayLiteral(chat, /const\s+imageTemplates\s*:[^=]*=/, 'imageTemplates'));
const vsrc = fs.readFileSync(path.join(SRC, 'data/videoStyleTemplates.ts'), 'utf8');
const VID = parseLiteral(findArrayLiteral(vsrc, /VIDEO_STYLE_TEMPLATES[^=]*=/, 'VIDEO_STYLE_TEMPLATES'));
if (!Array.isArray(IMG) || IMG.length === 0) fail('imageTemplates parsed empty');
if (!Array.isArray(VID) || VID.length === 0) fail('videoStyleTemplates parsed empty');
for (const [n, arr, req] of [['image', IMG, ['id', 'name', 'desc', 'image', 'prompt']], ['video', VID, ['id', 'name', 'desc', 'prompt']]]) {
  const ids = new Set();
  arr.forEach((t, ix) => {
    for (const f of req) if (typeof t[f] !== 'string' || !t[f]) fail(`${n}[${ix}] missing ${f}`);
    if (ids.has(t.id)) fail(`${n} duplicate id: ${t.id}`);
    ids.add(t.id);
  });
}
const thumbs = {};
for (const f of ['imageThumbnails', 'videoThumbnails', 'infographicThumbnails']) {
  const s = fs.readFileSync(path.join(SRC, 'data/templateThumbnails', f + '.ts'), 'utf8');
  for (const m of s.matchAll(/"([^"]+)":\s*"data:image\/(\w+);base64,([^"]+)"/g)) thumbs[m[1]] = [m[2], m[3]];
}
const tplDir = path.join(ANDROID, 'app/src/main/assets/templates');
fs.mkdirSync(tplDir, { recursive: true });
let n = 0;
for (const [k, [ext, b]] of Object.entries(thumbs)) { fs.writeFileSync(path.join(tplDir, k + '.' + ext), Buffer.from(b, 'base64')); n++; }
const q = s => JSON.stringify(String(s ?? '')).replace(/\$/g, '\\$');
let out = 'package com.qelva.naje\n\n// Generated by tools/gen_templates.js from naje-qv (pages/Chat.tsx imageTemplates + data/videoStyleTemplates.ts). Do not edit.\n';
out += 'data class Tmpl(val id: String, val name: String, val desc: String, val thumb: String?, val prompt: String, val requiresPhoto: Boolean = false)\n';
out += `const val IDENTITY_LOCK = ${q(ctx.IDENTITY_LOCK.trim())}\nconst val QUALITY_ANCHOR = ${q(ctx.QUALITY_ANCHOR.trim())}\nconst val NEGATIVE_DIRECTIVES = ${q(ctx.NEGATIVE_DIRECTIVES.trim())}\n`;
const key = p => (p || '').replace(/^\/?templates\//, '').replace(/\.webp$/, '');
const th = t => thumbs[key(t.image)] ? q('templates/' + key(t.image) + '.' + thumbs[key(t.image)][0]) : 'null';
out += 'val IMAGE_TEMPLATES = listOf(\n' + IMG.map(t => `  Tmpl(${q(t.id)}, ${q(t.name)}, ${q(t.desc)}, ${th(t)}, ${q(t.prompt)}, ${!!t.requiresPhoto})`).join(',\n') + ')\n';
out += 'val VIDEO_TEMPLATES = listOf(\n' + VID.map(t => `  Tmpl(${q(t.id)}, ${q(t.name)}, ${q(t.desc)}, ${th(t)}, ${q(t.prompt)})`).join(',\n') + ')\n';
const ktPath = path.join(ANDROID, 'app/src/main/java/com/qelva/naje/Templates.kt');
fs.mkdirSync(path.dirname(ktPath), { recursive: true });
fs.writeFileSync(ktPath, out);
// ---- analytic verification: recount what was actually written ----------------
const written = fs.readFileSync(ktPath, 'utf8');
const imgBlock = written.slice(written.indexOf('IMAGE_TEMPLATES'), written.indexOf('VIDEO_TEMPLATES'));
const vidBlock = written.slice(written.indexOf('VIDEO_TEMPLATES'));
const imgCount = (imgBlock.match(/^\s*Tmpl\(/gm) || []).length;
const vidCount = (vidBlock.match(/^\s*Tmpl\(/gm) || []).length;
if (imgCount !== IMG.length) fail(`IMAGE_TEMPLATES.length ${imgCount} !== parsed ${IMG.length}`);
if (vidCount !== VID.length) fail(`VIDEO_TEMPLATES.length ${vidCount} !== parsed ${VID.length}`);
for (const t of [...IMG, ...VID]) if (!written.includes(JSON.parse(q(t.id)))) fail('id missing in output: ' + t.id);
console.log('img', IMG.length, 'vid', VID.length, 'thumbs', n, 'withThumb', IMG.filter(t => thumbs[key(t.image)]).length, VID.filter(t => thumbs[key(t.image)]).length);
