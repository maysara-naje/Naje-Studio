import * as fs from 'fs';
const flat=(o:any,p='',r:any={})=>{for(const k in o){const v=o[k];const kk=p?p+'.'+k:k; if(v&&typeof v==='object')flat(v,kk,r); else if(typeof v==='string')r[kk]=v;}return r;};
async function main(){
 const L:any={ar:{},en:{}};
 L.ar=flat((await import('/workspace/naje-qv/src/i18n/locales/ar.ts')).ar); L.en=flat((await import('/workspace/naje-qv/src/i18n/locales/en.ts')).en);
 for(const f of fs.readdirSync('/workspace/naje-qv/src/i18n/overlays')){ if(['types.ts','index.ts'].includes(f))continue;
  const m:any=await import('/workspace/naje-qv/src/i18n/overlays/'+f);
  for(const e of Object.values(m)){const p:any=e; for(const lg of ['ar','en']) if(p&&p[lg]) Object.assign(L[lg],flat(p[lg]));}}
 const out:any={};
 for(const [name,file] of [['terms','TermsOfService'],['privacy','PrivacyPolicy']]){
  const src=fs.readFileSync(`/workspace/naje-qv/src/pages/${file}.tsx`,'utf8');
  const items=[...src.matchAll(/<(h1|h2|h3|p|li)[^>]*>\s*\{t\('([^']+)'\)\}/g)].map(m=>[m[1],m[2]]);
  for(const lg of ['ar','en']){ out[lg]=out[lg]||{}; out[lg][name]=items.map(([tag,k])=>{let v=L[lg][k]??L.en[k]??k; return [tag,v];}); }
 }
 fs.mkdirSync('/workspace/naje-android/app/src/main/assets',{recursive:true});
 fs.writeFileSync('/workspace/naje-android/app/src/main/assets/legal.json',JSON.stringify(out,null,1));
 console.log(out.ar.terms.slice(0,3), out.en.privacy.length, JSON.stringify(out).match(/tools\.legal/g)?.length||0);
}
main();
