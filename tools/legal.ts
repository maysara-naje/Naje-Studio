import * as fs from 'fs';
import * as path from 'path';
// Extracts Terms/Privacy copy from the web pages into app/src/main/assets/legal.json.
// Every t('key') call inside the page body is collected in document order; nothing
// may be silently dropped, and a missing translation is a hard failure (never echo
// the raw key to users — Legal.kt renders these strings in the consent gate).
// Run: cd /workspace/naje-qv && node_modules/.bin/tsx /workspace/naje-android/tools/legal.ts
const QV = process.env.NAJE_QV ?? '/workspace/naje-qv/';
const ANDROID_ROOT = process.env.NAJE_ANDROID
  ?? (typeof __dirname !== 'undefined' ? path.resolve(__dirname, '..') : path.resolve('..'));
const flat = (o: any, p = '', r: any = {}) => { for (const k in o) { const v = o[k]; const kk = p ? p + '.' + k : k; if (v && typeof v === 'object') flat(v, kk, r); else if (typeof v === 'string') r[kk] = v; } return r; };
// Nearest enclosing element for the [tag, text] shape Legal.kt renders.
const TAG_RE = /<(h1|h2|h3|h4|p|li|span|a|button|div|ol|ul|section)[\s>]/g;
function tagAt(src: string, idx: number): string {
  let tag = 'p'; TAG_RE.lastIndex = 0;
  let m: RegExpExecArray | null;
  while ((m = TAG_RE.exec(src)) !== null && m.index < idx) tag = m[1];
  return tag;
}
async function main() {
  const L: any = { ar: {}, en: {} };
  L.ar = flat((await import(path.join(QV, 'src/i18n/locales/ar.ts'))).ar);
  L.en = flat((await import(path.join(QV, 'src/i18n/locales/en.ts'))).en);
  for (const f of fs.readdirSync(path.join(QV, 'src/i18n/overlays'))) {
    if (['types.ts', 'index.ts'].includes(f)) continue;
    const m: any = await import(path.join(QV, 'src/i18n/overlays/', f));
    for (const e of Object.values(m)) { const p: any = e; for (const lg of ['ar', 'en']) if (p && p[lg]) Object.assign(L[lg], flat(p[lg])); }
  }
  const out: any = {};
  for (const [name, file] of [['terms', 'TermsOfService'], ['privacy', 'PrivacyPolicy']]) {
    const src = fs.readFileSync(path.join(QV, `src/pages/${file}.tsx`), 'utf8');
    // All translation keys in document order — including t('k', {...}), {cond && t('k')},
    // and keys nested in non-text wrappers (Link/span/strong). Never narrow this to
    // "pure" <p>{t('k')}</p> elements: that silently drops paragraphs.
    const keys = [...src.matchAll(/\bt\(\s*['"]([^'"]+)['"]/g)].map(m => ({ k: m[1], at: m.index ?? 0 }));
    const totalCalls = (src.match(/\bt\(/g) || []).length;
    if (keys.length < totalCalls) {
      console.error(`legal coverage FAILED for ${file}: extracted ${keys.length} keys but found ${totalCalls} t( calls`);
      process.exit(1);
    }
    if (keys.length === 0) { console.error(`legal coverage FAILED for ${file}: no t() keys found`); process.exit(1); }
    for (const lg of ['ar', 'en']) {
      out[lg] = out[lg] || {};
      out[lg][name] = keys.map(({ k, at }) => {
        const v = L[lg][k] ?? L.en[k];
        if (!v) { console.error('missing legal key', lg, k); process.exit(1); }
        return [tagAt(src, at), v];
      });
    }
    console.error(`${file}: ${keys.length} keys`);
  }
  const outDir = path.join(ANDROID_ROOT, 'app/src/main/assets');
  fs.mkdirSync(outDir, { recursive: true });
  fs.writeFileSync(path.join(outDir, 'legal.json'), JSON.stringify(out, null, 1));
  console.log('legal.json', out.ar.terms.length, out.ar.privacy.length);
}
main();
