// Exports every data list/config the web app defines (as listed in INVENTORY.json + src/data) into app/src/main/assets/web/*.json.
// Run: cd /workspace/naje-qv && node_modules/.bin/tsx /workspace/naje-android/tools/export_web_data.ts
import * as fs from 'fs'; import * as path from 'path';
const WEB='/workspace/naje-qv/', OUT='/workspace/naje-android/app/src/main/assets/web/';
const inv=JSON.parse(fs.readFileSync('/workspace/naje-android/INVENTORY.json','utf8'));
const files=new Set<string>(inv.data_lists.map((x:any)=>x.file).filter((f:string)=>f.endsWith('.ts')));
const walk=(d:string)=>fs.readdirSync(WEB+d,{withFileTypes:true}).forEach(e=>{const p=d+'/'+e.name; if(e.isDirectory())walk(p); else if(p.endsWith('.ts'))files.add(p);});
walk('src/data');
['src/lib/chatTypeConfig.ts','src/lib/modelRegistry.ts','src/lib/voiceCatalog.ts','src/lib/featureAccess.ts','src/lib/themes.ts','src/lib/formConfigs.ts','src/lib/creativelyDesigns.ts'].forEach(f=>fs.existsSync(WEB+f)&&files.add(f));
const clean=(v:any,depth=0):any=>{ if(depth>12)return undefined; if(v==null||['string','number','boolean'].includes(typeof v))return v;
  if(typeof v==='function'||typeof v==='symbol')return undefined;
  if(Array.isArray(v))return v.map(x=>clean(x,depth+1)).filter(x=>x!==undefined);
  if(v instanceof Map)return Object.fromEntries([...v].map(([k,x])=>[String(k),clean(x,depth+1)]));
  if(v instanceof Set)return [...v].map(x=>clean(x,depth+1));
  if(typeof v==='object'){ if(v.$$typeof)return undefined; const o:any={}; for(const k of Object.keys(v)){const c=clean(v[k],depth+1); if(c!==undefined)o[k]=c;} return o;} return undefined; };
(async()=>{ fs.mkdirSync(OUT,{recursive:true}); const index:any={};
 for(const f of [...files].sort()){ try{ const m:any=await import(WEB+f); const o:any={};
   for(const [k,v] of Object.entries(m)){ if(typeof v==='function')continue; const c=clean(v); if(c!==undefined&&JSON.stringify(c).length>2)o[k]=c; }
   if(!Object.keys(o).length)continue; const name=f.replace(/^src\//,'').replace(/\.ts$/,'').replace(/\//g,'__')+'.json';
   fs.writeFileSync(OUT+name,JSON.stringify(o)); index[f]={file:name,exports:Object.keys(o)};
 }catch(e:any){ index[f]={error:String(e.message||e).slice(0,120)}; } }
 // flattened web i18n (locales + overlays) so native screens use the site's exact copy by key
 const flat=(o:any,p='',r:any={})=>{for(const k in o){const v=o[k];const kk=p?p+'.'+k:k; if(v&&typeof v==='object')flat(v,kk,r); else if(typeof v==='string')r[kk]=v;}return r;};
 for(const lg of ['ar','en']){ const r:any=flat((await import(WEB+'src/i18n/locales/'+lg+'.ts'))[lg]);
   for(const f of fs.readdirSync(WEB+'src/i18n/overlays')){ if(['types.ts','index.ts'].includes(f))continue; const m:any=await import(WEB+'src/i18n/overlays/'+f);
     for(const e of Object.values(m)){const pk:any=e; if(pk&&pk[lg]) Object.assign(r,flat(pk[lg]));}}
   fs.writeFileSync(OUT+'i18n_'+lg+'.json',JSON.stringify(r)); }
 fs.writeFileSync(OUT+'_index.json',JSON.stringify(index,null,1));
 const ok=Object.values(index).filter((x:any)=>x.file).length; console.log('exported',ok,'of',files.size);
 process.exit(0);
})();
