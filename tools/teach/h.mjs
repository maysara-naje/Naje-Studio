import fs from 'fs'; import os from 'os';
import { GoogleGenAI } from '/workspace/naje-qv/node_modules/@google/genai/dist/node/index.mjs';
const sa = JSON.parse(fs.readFileSync(os.homedir()+'/.naje/sa.json','utf8'));
process.env.GOOGLE_APPLICATION_CREDENTIALS = os.homedir()+'/.naje/sa.json';
const src = fs.readFileSync('/workspace/naje-qv/server.ts','utf8');
function lit(start){ const i=src.indexOf(start); let j=src.indexOf('`',i)+1, d=0, out='';
  for(;;){ const c=src[j]; if(c==='\\'){out+=src[j+1];j+=2;continue} if(c==='$'&&src[j+1]==='{'){let k=j+2,n=1;while(n){if(src[k]=='{')n++;if(src[k]=='}')n--;k++} out+='\u0000'+src.slice(j+2,k-1)+'\u0000'; j=k; continue} if(c==='`')break; out+=c; j++ } return out }
const ID = lit('const NAJE_CORE_IDENTITY =').replace(/\u0000[^\u0000]*\u0000/g,'');
export const SYS = lit('      let systemInstruction = `${NAJE_CORE_IDENTITY}').replace('\u0000NAJE_CORE_IDENTITY\u0000', ID).replace(/\u0000[^\u0000]*\u0000/g,'');
export const ai = new GoogleGenAI({ vertexai:true, project: sa.project_id, location:'global' });
export async function ask(prompt, sys=SYS, model='gemini-3.5-flash-lite'){ const r = await ai.models.generateContent({ model, contents:[{role:'user',parts:[{text:prompt}]}], config:{ systemInstruction: sys, maxOutputTokens: 4096 } }); return r.text||'' }
if (process.argv[1]?.endsWith('h.mjs') && process.argv[2]) console.log(await ask(process.argv.slice(2).join(' ')));
