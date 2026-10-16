import fs from 'fs'; import { ai } from './h.mjs';
const k = fs.readFileSync('/workspace/naje-android/app/src/main/java/com/qelva/naje/Api.kt','utf8');
const sys = k.slice(k.indexOf('val sys = """')+13, k.indexOf('"""', k.indexOf('val sys = """')+13));
const cases = JSON.parse(fs.readFileSync(process.argv[2]||'cases.json','utf8'));
let ok=0;
for (const [p, want] of cases) {
  const r = await ai.models.generateContent({ model:'gemini-3.5-flash-lite', contents:[{role:'user',parts:[{text: sys + '\n\nطلب المستخدم:\n' + p}]}], config:{maxOutputTokens:300} });
  const m = (r.text||'').match(/\{[\s\S]*\}/); let j={}; try{ j=JSON.parse(m[0]) }catch{}
  const tool = j.tool==='chat'?'text':j.tool; const react = (j.react||'').trim();
  const got = react ? 'react' : tool; const pass = got===want; ok+=pass;
  console.log((pass?'OK  ':'BAD ')+want.padEnd(8)+got.padEnd(8)+(react||'')+'  '+p);
}
console.log(`${ok}/${cases.length}`);
